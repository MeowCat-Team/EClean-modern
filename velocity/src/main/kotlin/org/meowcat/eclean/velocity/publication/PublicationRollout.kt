package org.meowcat.eclean.velocity.publication

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import org.meowcat.eclean.sync.ManagedConfig

@Serializable
enum class RolloutStage { CANARY, PROMOTED, ABORTED, ROLLED_BACK }

data class RolloutStatus(
    val stage: RolloutStage,
    val revision: Long,
    val actor: String,
    val canaries: Set<String>,
    val remaining: Set<String>,
    val awaiting: Set<String>,
    val startRevision: Long,
    val startedBy: String,
    val rollbackAvailable: Boolean,
    val backends: List<BackendStatus>,
    val changedFields: List<String>,
)

@Serializable
internal enum class PublicationAction(val stage: RolloutStage?) {
    PUBLISH(null), ROLLBACK(null), START(RolloutStage.CANARY), PROMOTE(RolloutStage.PROMOTED),
    ABORT(RolloutStage.ABORTED), ROLLOUT_ROLLBACK(RolloutStage.ROLLED_BACK),
}

@Serializable
internal data class RolloutAudit(
    val stage: RolloutStage,
    val startRevision: Long,
    val startedBy: String,
    val canaries: List<String>,
    val remaining: List<String>,
    val changedFields: List<String>,
) {
    fun affected(): List<String> = when (stage) {
        RolloutStage.CANARY, RolloutStage.ABORTED -> canaries
        RolloutStage.PROMOTED -> remaining
        RolloutStage.ROLLED_BACK -> (canaries + remaining).sorted()
    }
}

/** A retained baseline is always a real managed snapshot, not a request to use local settings. */
@Serializable
internal data class ManagedTarget(val revision: Long, val config: JsonObject)

@Serializable
internal data class RolloutState(
    val enrolledServerIds: List<String>,
    // Pending: only canaries have overwritten their baseline. Promotion captures the rest.
    val baseline: Map<String, ManagedTarget>,
    // The active canaries already hold their reviewed candidate in the current stored revision.
    val remainingConfigs: Map<String, JsonObject>,
)

@Serializable
internal data class StoredRollout(val state: RolloutState, val fingerprint: String)

private val publicationActor = Regex("(?:player|source):[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}")
internal fun validPublicationActor(actor: String): Boolean = actor == "console" || publicationActor.matches(actor)

private const val MAX_AUDIT_FIELDS = 12

/** Only compile-time schema names. Never retain values, arbitrary map keys, or diff snippets. */
@OptIn(ExperimentalSerializationApi::class)
private val auditFields = ManagedConfig.serializer().descriptor.let { root ->
    (0 until root.elementsCount).flatMap { index ->
        val section = root.getElementName(index)
        val descriptor = root.getElementDescriptor(index)
        (0 until descriptor.elementsCount).map { section to descriptor.getElementName(it) }
    }
}

internal fun rolloutChangedFields(
    before: Map<String, JsonObject>,
    after: Map<String, JsonObject>,
    affected: Collection<String>,
): List<String> = auditFields.asSequence().filter { (section, field) ->
    affected.any { id ->
        (before[id]?.get(section) as? JsonObject)?.get(field).toString() !=
            (after[id]?.get(section) as? JsonObject)?.get(field).toString()
    }
}.take(MAX_AUDIT_FIELDS).map { (section, field) -> "$section.$field" }.toList()

internal fun validRolloutFields(fields: List<String>): Boolean {
    val selected = fields.toSet()
    return fields.size in 1..MAX_AUDIT_FIELDS &&
        fields == auditFields.map { (section, field) -> "$section.$field" }.filter { it in selected }
}
