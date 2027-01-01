package org.meowcat.eclean.config

import org.meowcat.eclean.common.api.Scheduler
import org.meowcat.eclean.config.model.ConfigProfile
import org.meowcat.eclean.sync.ManagedConfig
import org.meowcat.eclean.sync.SyncOutcome
import org.meowcat.eclean.sync.SyncReport
import org.meowcat.eclean.sync.SyncWire
import org.meowcat.eclean.sync.backend.ManagedVersion
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException

sealed interface ConfigurationReloadResult {
    data class Applied(val profile: ConfigProfile?) : ConfigurationReloadResult
    data class AlreadyActive(val profile: ConfigProfile) : ConfigurationReloadResult
    data class Failed(val error: Throwable) : ConfigurationReloadResult
}

data class ConfigurationSectionChange(val section: ConfigSection, val before: String, val after: String)
data class ConfigurationInspection(
    val profile: ConfigProfile,
    val changes: List<String>,
    val sections: List<ConfigurationSectionChange>,
)

/** Serializes disk work and commits on the loader's global scheduler. */
class ConfigurationJobs(
    private val configuration: ConfigurationManager,
    private val scheduler: Scheduler,
) {
    @Volatile private var stopped = false
    @Volatile var hasPendingManagedCommit = false
        private set
    private val commitLock = Any()
    private val managedResults = ConcurrentHashMap.newKeySet<CompletableFuture<SyncReport?>>()
    private val executor = Executors.newSingleThreadExecutor { work ->
        Thread(work, "EClean-config").apply { isDaemon = true }
    }

    fun reload(profile: ConfigProfile? = null, onComplete: (ConfigurationReloadResult) -> Unit) {
        submit {
            val outcome = try {
                if (profile != null && profile == configuration.currentProfile && configuration.ready) {
                    ConfigurationReloadResult.AlreadyActive(profile)
                } else {
                    val candidate = configuration.prepare(profile)
                    scheduler.submitConfiguration {
                        synchronized(commitLock) {
                            if (!stopped) configuration.commit(candidate, persistProfile = profile != null)
                        }
                    }.join()
                    ConfigurationReloadResult.Applied(profile)
                }
            } catch (failure: Exception) {
                ConfigurationReloadResult.Failed(failure)
            }
            if (!stopped) onComplete(outcome)
        }
    }

    fun inspect(diff: Boolean, onComplete: (Result<ConfigurationInspection>) -> Unit) {
        submit {
            val result = runCatching {
                val candidate = configuration.inspect()
                if (!diff) ConfigurationInspection(candidate.profile, emptyList(), emptyList())
                else {
                    val previous = configuration.current
                    val changed = previous.diff(candidate.bundle).map { it.displayName }.toMutableList()
                    if (candidate.profile != configuration.currentProfile) changed.add("profile")
                    if (candidate.language != configuration.currentLanguage) changed.add("language")
                    val before = previous.sections()
                    val after = candidate.bundle.sections()
                    val sections = previous.diff(candidate.bundle).map { section ->
                        ConfigurationSectionChange(section, before.getValue(section), after.getValue(section))
                    }
                    ConfigurationInspection(candidate.profile, changed, sections)
                }
            }
            if (!stopped) onComplete(result)
        }
    }

    internal fun applyManaged(version: ManagedVersion, config: ManagedConfig): CompletableFuture<SyncReport?> {
        val result = CompletableFuture<SyncReport?>()
        managedResults.add(result)
        result.whenComplete { _, _ -> managedResults.remove(result) }
        if (!submit { result.complete(applyManagedOnWorker(version, config)) }) result.cancel(false)
        return result
    }

    private fun applyManagedOnWorker(version: ManagedVersion, config: ManagedConfig): SyncReport? {
        val (revision, publisherId) = version
        if (revision <= 0 || !SyncWire.validPublisherId(publisherId)) return null
        fun rejected(code: String) = SyncReport(revision, publisherId, SyncOutcome.REJECTED, code)
        val applied = SyncReport(revision, publisherId, SyncOutcome.APPLIED)
        val current = configuration.managedVersion
        if (current != null && current.publisherId != publisherId) return rejected("publisher_changed")
        val active = current?.revision ?: 0
        if (revision < active) return rejected("revision_regression")
        if (revision == active) {
            val same = try { configuration.sameManagedConfig(config) } catch (_: Exception) { false }
            return if (same) applied else rejected("revision_conflict")
        }

        val candidate = try { configuration.prepareManaged(version, config) }
        catch (_: Exception) { return rejected("config_invalid") }

        var result: SyncReport? = null
        hasPendingManagedCommit = true
        try {
            scheduler.submitConfiguration {
                synchronized(commitLock) {
                    if (!stopped) {
                        // Handle rejection here: the platform's scheduler logs escaping exceptions.
                        result = try {
                            configuration.commit(candidate)
                            applied
                        } catch (_: SyncCacheWriteFailure) { rejected("cache_write_failed") }
                        catch (_: Exception) { rejected("activation_failed") }
                    }
                }
            }.get()
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        } catch (_: Exception) {
            if (!stopped) result = rejected("activation_failed")
        } finally {
            hasPendingManagedCommit = false
        }
        return if (stopped) null else result
    }

    fun shutdown() {
        synchronized(commitLock) { stopped = true }
        executor.shutdownNow()
        managedResults.forEach { it.cancel(false) }
    }

    private fun submit(action: () -> Unit): Boolean {
        if (stopped) return false
        return try { executor.execute { if (!stopped) action() }; true }
        catch (_: RejectedExecutionException) { false }
    }
}
