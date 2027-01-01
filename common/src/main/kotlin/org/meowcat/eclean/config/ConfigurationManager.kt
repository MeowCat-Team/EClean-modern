package org.meowcat.eclean.config

import com.charleskorn.kaml.Yaml
import kotlinx.serialization.SerializationStrategy
import org.meowcat.eclean.config.model.*
import org.meowcat.eclean.lang.LanguageSnapshot
import org.meowcat.eclean.sync.ManagedConfig
import org.meowcat.eclean.sync.SyncWire
import org.meowcat.eclean.sync.backend.ManagedVersion
import org.meowcat.eclean.sync.backend.SyncCache
import org.meowcat.eclean.sync.backend.SyncSnapshot
import org.meowcat.eclean.sync.backend.SyncSource

data class RuntimeConfiguration(
    val bundle: ConfigBundle,
    val profile: ConfigProfile = ConfigProfile.NORMAL,
    val language: LanguageSnapshot = LanguageSnapshot(),
    val ready: Boolean = false,
    internal val managed: ManagedConfig? = null,
    internal val managedRevision: Long = 0,
    internal val managedPublisherId: String? = null,
) {
    val revision: Long get() = bundle.revision
}

class ConfigurationManager(
    private val loader: ConfigLoader,
    private val language: org.meowcat.eclean.lang.LanguageManager,
    private val activate: (ConfigBundle) -> Unit,
    private val deactivate: () -> Unit,
    private val onLoadFailure: (Exception) -> Unit,
) {
    private val yaml = Yaml.default
    private val disabled = ConfigBundle(
        drop = DropConfig(enabled = false),
        living = LivingConfig(enabled = false),
        chunkDensity = ChunkDensityConfig(enabled = false),
        trashcan = TrashcanConfig(enabled = false),
        advanced = AdvancedConfig(
            papi = PapiAdvancedConfig(false), bStats = BStatsAdvancedConfig(false), update = UpdateAdvancedConfig(false),
        ),
    )
    private val state = ConfigurationStore(RuntimeConfiguration(disabled))
    private var syncCache: SyncCache? = null
    private var syncCacheBlocked = false
    private var syncSource: SyncSource? = null
    private var syncAccepting = false
    init { language.bindSnapshots({ state.current.language }, ::updateLanguage) }

    val current: ConfigBundle get() = state.current.bundle
    val currentProfile: ConfigProfile get() = state.current.profile
    val currentLanguage: LanguageSnapshot get() = state.current.language
    val revision: Long get() = state.current.revision
    val ready: Boolean get() = state.current.ready
    internal val managedVersion: ManagedVersion? get() = state.current.let { runtime ->
        runtime.managedPublisherId?.let { ManagedVersion(runtime.managedRevision, it) }
    }
    internal val managedRevision: Long get() = managedVersion?.revision ?: 0

    /** Diagnostics must not migrate, create files, activate services, or publish language. */
    fun inspect(): RuntimeConfiguration {
        return prepareLocal(profile = null, inspect = true)
    }

    fun prepare(profile: ConfigProfile? = null): RuntimeConfiguration = prepareLocal(profile, inspect = false)

    private fun prepareLocal(profile: ConfigProfile?, inspect: Boolean): RuntimeConfiguration {
        check(!syncCacheBlocked) { "Managed cache is invalid; use the documented local takeover to reset it" }
        val previous = state.current
        val managed = previous.managed
        val selected = profile ?: loader.readProfile(migrate = !inspect && managed == null)
        if (managed != null) requireManagedProfile(selected, previous.profile)
        if (profile != null && managed == null) loader.ensureDefaults(selected)
        val bundle = if (managed == null) loader.loadAll(selected) else loader.loadAll(selected, managed::applyTo)
        val generation = if (inspect) previous.revision else previous.revision + 1
        val localized = language.prepare(bundle.global.language, persistMissing = !inspect)
        return previous.copy(bundle = bundle.copy(revision = generation), profile = selected, language = localized, ready = true)
    }

    /** Called on the global scheduler; background parsing is serialized by the owning runtime. */
    fun commit(candidate: RuntimeConfiguration, persistProfile: Boolean = false) {
        publish(candidate) {
            if (candidate.managed != null) {
                check(!persistProfile)
                val bundle = candidate.bundle
                val snapshot = SyncSnapshot(candidate.managedRevision, checkNotNull(candidate.managedPublisherId),
                    checkNotNull(syncSource), candidate.managed, candidate.profile.id, bundle.global, bundle.advanced)
                try { checkNotNull(syncCache).write(snapshot) }
                catch (_: Exception) { throw SyncCacheWriteFailure() }
            } else if (persistProfile) loader.writeProfile(candidate.profile)
        }
    }

    private fun publish(candidate: RuntimeConfiguration, persist: () -> Unit = {}) {
        state.commit(candidate, activate = {
            if (it.ready) activate(it.bundle) else deactivate()
        }, persist = persist)
    }

    fun loadAll() {
        state.update { RuntimeConfiguration(disabled, language = language.bundledSnapshot()) }
        try { loader.initializeFreshInstall(); commit(prepare()) }
        catch (error: Exception) {
            onLoadFailure(error)
        }
    }

    /** Called before the runtime accepts requests. Insufficient cache state never implies an empty revision history. */
    internal fun loadWithSync(cache: SyncCache, useLocalOnStart: Boolean, source: SyncSource?, warn: (String) -> Unit): Boolean {
        require(!useLocalOnStart || source == null)
        syncCache = cache
        syncSource = source
        syncAccepting = source != null
        state.update { RuntimeConfiguration(disabled, language = language.bundledSnapshot()) }
        if (useLocalOnStart) {
            try {
                loader.initializeFreshInstall()
                publish(prepare()) { cache.clear() }
                return true
            } catch (_: Exception) {
                warn("local_takeover_failed")
            }
        }

        try {
            val snapshot = cache.read()
            if (snapshot != null) {
                requireManagedWorldIds(snapshot.config)
                syncSource = snapshot.source
                syncAccepting = source == snapshot.source
                val profile = ConfigProfile.fromId(snapshot.localProfile)
                val (bundle, localized) = try {
                    val selected = loader.readProfile(migrate = false)
                    requireManagedProfile(selected, profile)
                    val local = loader.loadAll(selected, snapshot.config::applyTo)
                    local to language.prepare(local.global.language, persistMissing = false)
                } catch (_: Exception) {
                    warn("local_settings_retained")
                    val local = ConfigValidator.validate(snapshot.config.applyTo(ConfigBundle(global = snapshot.localGlobal, advanced = snapshot.localAdvanced)))
                    val localized = try { language.prepare(local.global.language, persistMissing = false) }
                    catch (_: Exception) {
                        warn("local_language_fallback")
                        try { language.bundledSnapshot(local.global.language) } catch (_: Exception) { language.bundledSnapshot() }
                    }
                    local to localized
                }
                val candidate = RuntimeConfiguration(bundle.copy(revision = 1), profile, localized, true,
                    snapshot.config, snapshot.revision, snapshot.publisherId)
                // Booting from cache doesn't need to rewrite it; a read-only cache can still be used.
                publish(candidate)
                if (source != null && !syncAccepting) warn("source_changed")
                return source == null || syncAccepting
            }
        } catch (_: Exception) {
            syncCacheBlocked = true
            warn("cache_startup_failed")
            return false
        }

        loadAll()
        return true
    }

    internal fun sameManagedConfig(config: ManagedConfig): Boolean {
        val active = state.current.managed ?: return false
        // Regex uses identity equality; the JSON tree compares patterns, maps and scalar values instead.
        // Keep declaration order: chunk-density patterns can overlap, with the first match winning.
        return SyncWire.json.encodeToString(ManagedConfig.serializer(), active) ==
            SyncWire.json.encodeToString(ManagedConfig.serializer(), config)
    }

    internal fun prepareManaged(version: ManagedVersion, config: ManagedConfig): RuntimeConfiguration {
        val previous = state.current
        check(!syncCacheBlocked && syncAccepting && previous.ready && version.revision > previous.managedRevision)
        check(SyncWire.validPublisherId(version.publisherId) &&
            (previous.managedPublisherId == null || version.publisherId == previous.managedPublisherId))
        requireManagedWorldIds(config)
        val bundle = ConfigValidator.validate(config.applyTo(previous.bundle)).copy(revision = previous.revision + 1)
        return previous.copy(bundle = bundle, managed = config, managedRevision = version.revision, managedPublisherId = version.publisherId)
    }

    private fun requireManagedWorldIds(config: ManagedConfig) {
        // Validate the identifier shape, not a potentially incomplete/platform-owned list of loaded worlds.
        require(config.perWorld.worlds.keys.all { it.length in 1..255 && it.none(Char::isISOControl) })
    }

    private fun requireManagedProfile(selected: ConfigProfile, managedProfile: ConfigProfile) {
        require(selected == managedProfile) { "Cannot change local profiles while a synced policy is active; perform local takeover first" }
    }

    fun reloadAll() = commit(prepare())
    fun switchProfile(profile: ConfigProfile): ConfigProfile {
        commit(prepare(profile), persistProfile = true)
        return profile
    }

    fun replaceSnapshotForTest(bundle: ConfigBundle) { state.update { it.copy(bundle = bundle) } }
    fun update(transform: (ConfigBundle) -> ConfigBundle) { state.update { it.copy(bundle = transform(it.bundle)) } }
    fun updateLanguage(language: LanguageSnapshot) { state.update { it.copy(language = language) } }

    fun reloadFromTextForTest(
        globalText: String = "",
        cleanupText: String = "",
        dropText: String = "",
        livingText: String = "",
        chunkDensityText: String = "",
        trashcanText: String = "",
        perWorldText: String = "",
    ) {
        val previous = current
        val candidate = runCatching {
            loader.loadFromText(
                globalText = if (globalText.isBlank()) encode(previous.global, GlobalConfig.serializer()) else globalText,
                cleanupText = if (cleanupText.isBlank()) encode(previous.cleanup, CleanupConfig.serializer()) else cleanupText,
                dropText = if (dropText.isBlank()) encode(previous.drop, DropConfig.serializer()) else dropText,
                livingText = if (livingText.isBlank()) encode(previous.living, LivingConfig.serializer()) else livingText,
                chunkDensityText = if (chunkDensityText.isBlank()) encode(previous.chunkDensity, ChunkDensityConfig.serializer()) else chunkDensityText,
                trashcanText = if (trashcanText.isBlank()) encode(previous.trashcan, TrashcanConfig.serializer()) else trashcanText,
                perWorldText = if (perWorldText.isBlank()) encode(previous.perWorld, PerWorldConfig.serializer()) else perWorldText,
            )
        }.getOrElse {
            throw it
        }
        replaceSnapshotForTest(candidate)
    }


    private fun <T> encode(value: T, serializer: SerializationStrategy<T>): String = yaml.encodeToString(serializer, value)
}

internal class SyncCacheWriteFailure : IllegalStateException("Could not persist the managed configuration cache")
