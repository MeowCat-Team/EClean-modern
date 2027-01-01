package org.meowcat.eclean.sync

import com.charleskorn.kaml.Yaml as KotlinYaml
import com.charleskorn.kaml.YamlConfiguration
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.meowcat.eclean.config.ConfigBundle
import org.meowcat.eclean.config.ConfigValidator
import org.meowcat.eclean.config.model.ChunkDensityConfig
import org.meowcat.eclean.config.model.CleanupConfig
import org.meowcat.eclean.config.model.DropConfig
import org.meowcat.eclean.config.model.LivingConfig
import org.meowcat.eclean.config.model.PerWorldConfig
import org.meowcat.eclean.config.model.TrashcanConfig
import org.yaml.snakeyaml.LoaderOptions
import org.yaml.snakeyaml.Yaml
import org.yaml.snakeyaml.constructor.SafeConstructor

/** Explicitly excludes local credentials, language, integrations, menus and scheduler capacity. */
@Serializable
data class ManagedConfig(
    val drop: DropConfig,
    val living: LivingConfig,
    val chunkDensity: ChunkDensityConfig,
    val trashcan: TrashcanConfig,
    val cleanup: CleanupConfig = CleanupConfig(),
    val perWorld: PerWorldConfig = PerWorldConfig(),
) {
    fun applyTo(local: ConfigBundle): ConfigBundle = local.copy(
        cleanup = cleanup,
        drop = drop,
        living = living,
        chunkDensity = chunkDensity,
        trashcan = trashcan,
        perWorld = perWorld,
    )
}

object ManagedConfigCodec {
    private val strict = KotlinYaml(configuration = YamlConfiguration(strictMode = true))

    fun decode(yaml: String): ManagedConfig = overlay(yaml, emptyList())

    /** Recursively merge mappings; sequences, scalars and explicit empty nested mappings replace. */
    fun overlay(base: String, patches: List<String>): ManagedConfig {
        require(patches.size <= 32) { "At most 32 managed configuration layers are allowed" }
        val options = LoaderOptions().apply {
            isAllowDuplicateKeys = false
            maxAliasesForCollections = 0
            nestingDepthLimit = 24
            codePointLimit = SyncWire.MAX_BODY_BYTES
        }
        val yaml = Yaml(SafeConstructor(options))
        fun parse(source: String): Map<String, Any?> {
            require(source.length <= SyncWire.MAX_BODY_BYTES && source.toByteArray(Charsets.UTF_8).size <= SyncWire.MAX_BODY_BYTES) {
                "Managed configuration layer is too large"
            }
            return mapping(yaml.load<Any?>(source))
        }
        val initial = parse(base)
        for (key in listOf("drop", "living", "chunkDensity", "trashcan")) {
            require((initial[key] as? Map<*, *>)?.get("enabled") is Boolean) { "Default managed policy must specify $key.enabled" }
        }
        var merged = initial
        for (patch in patches) merged = merge(merged, parse(patch))
        // Check again after overlays so that replacing a section with {} cannot expose permissive defaults.
        for (key in listOf("drop", "living", "chunkDensity", "trashcan")) {
            require((merged[key] as? Map<*, *>)?.get("enabled") is Boolean) { "Effective managed policy must specify $key.enabled" }
        }
        val text = yaml.dump(merged)
        require(text.toByteArray(Charsets.UTF_8).size <= SyncWire.MAX_BODY_BYTES) { "Effective managed policy is too large" }
        return validate(strict.decodeFromString(ManagedConfig.serializer(), text))
    }

    private fun mapping(value: Any?): Map<String, Any?> {
        require(value is Map<*, *>) { "Managed policy must be a YAML mapping" }
        return value.entries.associateTo(LinkedHashMap()) { (key, item) ->
            require(key is String) { "Managed policy keys must be strings; quote values that look like YAML booleans/numbers" }
            key to normalize(item)
        }
    }

    private fun normalize(value: Any?): Any? = when (value) {
        is Map<*, *> -> mapping(value)
        is List<*> -> value.map(::normalize)
        is String, is Boolean, is Number, null -> value
        else -> error("Unsupported managed policy value; quote string values such as dates or numeric IDs")
    }

    private fun merge(base: Map<String, Any?>, override: Map<String, Any?>): Map<String, Any?> =
        LinkedHashMap(base).apply {
            for ((key, value) in override) {
                val previous = get(key)
                put(key, if (previous is Map<*, *> && value is Map<*, *> && value.isNotEmpty()) {
                    merge(mapping(previous), mapping(value))
                } else value)
            }
        }

    fun validate(config: ManagedConfig): ManagedConfig {
        val checked = ConfigValidator.validate(config.applyTo(ConfigBundle()))
        val normalized = config.copy(cleanup = checked.cleanup)
        require(SyncWire.json.encodeToString(ManagedConfig.serializer(), normalized).toByteArray(Charsets.UTF_8).size <=
            SyncWire.MAX_BODY_BYTES - 1024) { "Effective managed policy is too large to send" }
        return normalized
    }
}

object SyncWire {
    const val API_ROOT = "/eclean-sync/v1"
    const val MAX_BODY_BYTES = 256 * 1024
    const val MAX_REPORT_BYTES = 2048
    private val serverId = Regex("[a-z0-9][a-z0-9_.-]{0,63}")
    private val token = Regex("[A-Za-z0-9_-]{32,256}")
    private val publisherId = Regex("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}")
    private val reportCode = Regex("[a-z_]{1,32}")
    val json = Json { encodeDefaults = true }

    fun validServerId(value: String): Boolean = serverId.matches(value)
    fun validToken(value: String): Boolean = token.matches(value)
    fun validPublisherId(value: String): Boolean = publisherId.matches(value)

    fun decodeOffer(text: String): SyncOffer {
        val body = json.parseToJsonElement(text) as? JsonObject ?: throw IllegalArgumentException("Invalid offer")
        val offer = json.decodeFromJsonElement(SyncOffer.serializer(), body)
        val id = offer.publisherId
        val revision = offer.revision
        require(id == null || validPublisherId(id) && body["publisherId"] == JsonPrimitive(id))
        require(revision == null || revision > 0 && body["revision"] == JsonPrimitive(revision))
        require(body["state"] == JsonPrimitive(offer.state.name))
        when (offer.state) {
            SyncOfferState.UPDATE -> {
                val config = requireNotNull(offer.config)
                require(id != null && revision != null)
                // Publishers send full snapshots, never patches. Do not allow missing fields to revive defaults.
                require(json.encodeToJsonElement(ManagedConfig.serializer(), config) == body["config"])
            }
            SyncOfferState.CURRENT -> require(id != null && revision != null && offer.config == null)
            SyncOfferState.EXCLUDED -> require(revision == null && offer.config == null)
            SyncOfferState.UNPUBLISHED -> require(id == null && revision == null && offer.config == null)
        }
        return offer
    }

    fun decodeReport(text: String): SyncReport {
        val body = json.parseToJsonElement(text) as? JsonObject ?: throw IllegalArgumentException("Invalid report")
        val report = json.decodeFromJsonElement(SyncReport.serializer(), body)
        require(report.revision > 0 && body["revision"] == JsonPrimitive(report.revision))
        require(validPublisherId(report.publisherId) && body["publisherId"] == JsonPrimitive(report.publisherId))
        require(body["outcome"] == JsonPrimitive(report.outcome.name))
        val code = report.code
        require(code == null || report.outcome == SyncOutcome.REJECTED && code.matches(reportCode) &&
            body["code"] == JsonPrimitive(code))
        return report
    }
}

@Serializable
data class SyncOffer(
    val state: SyncOfferState,
    val revision: Long?,
    @OptIn(ExperimentalSerializationApi::class)
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val publisherId: String? = null,
    val config: ManagedConfig? = null,
)

@Serializable
enum class SyncOfferState { UPDATE, CURRENT, EXCLUDED, UNPUBLISHED }

@Serializable
data class SyncReport(val revision: Long, val publisherId: String, val outcome: SyncOutcome, val code: String? = null)

@Serializable
enum class SyncOutcome { APPLIED, REJECTED }
