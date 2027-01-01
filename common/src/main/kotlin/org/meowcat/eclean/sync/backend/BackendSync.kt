package org.meowcat.eclean.sync.backend

import org.meowcat.eclean.config.ConfigurationJobs
import org.meowcat.eclean.config.ConfigurationManager
import org.meowcat.eclean.sync.SyncOffer
import org.meowcat.eclean.sync.SyncOfferState
import org.meowcat.eclean.sync.SyncOutcome
import org.meowcat.eclean.sync.SyncReport
import java.nio.file.Path
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** One wall-clock pull at a time. Only the existing configuration owner can activate a received policy. */
class BackendSync(
    private val directory: Path,
    private val configuration: ConfigurationManager,
    private val jobs: ConfigurationJobs,
    private val warn: (String) -> Unit,
) {
    @Volatile private var stopped = false
    private var started = false
    private var shutdownTransport: (() -> Unit)? = null
    private var lastWarning: String? = null

    @Synchronized
    fun load() {
        if (stopped || started) return
        started = true
        val settings = try { SyncSettings.read(directory) }
        catch (_: MissingSyncToken) { warn("token_unavailable"); SyncStartup() }
        catch (_: Exception) { warn("settings_invalid"); SyncStartup() }

        val cacheUsable = configuration.loadWithSync(SyncCache(directory), settings.useLocalOnStart, settings.endpoint?.source, warn)
        val endpoint = settings.endpoint ?: return
        if (!cacheUsable) return
        val transport = try { SyncHttp(endpoint) } catch (_: Exception) { warn("transport_unavailable"); return }
        val worker = Executors.newSingleThreadScheduledExecutor { work ->
            Thread(work, "EClean-sync").apply { isDaemon = true }
        }
        shutdownTransport = { worker.shutdownNow(); transport.shutdown() }
        worker.scheduleWithFixedDelay({ pull(transport) }, 0, endpoint.pollSeconds, TimeUnit.SECONDS)
    }

    /** Stop scheduling owner work before interrupting a poll that might be waiting for it. */
    @Synchronized
    fun shutdown() {
        if (stopped) return
        stopped = true
        jobs.shutdown()
        shutdownTransport?.invoke()
        shutdownTransport = null
    }

    internal fun pull(transport: SyncHttp) {
        if (stopped) return
        try {
            val requested = configuration.managedVersion
            val offer = transport.pull(requested)
            if (stopped) return
            val (report, warning) = evaluate(offer, requested)
            if (stopped) return
            if (warning != null) recordWarning(warning)
            if (report != null) {
                try { transport.report(report) }
                catch (_: InterruptedException) { Thread.currentThread().interrupt(); return }
                catch (_: Exception) {
                    if (warning == null) recordWarning("report_failed")
                    return
                }
            }
            if (warning == null) lastWarning = null
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        } catch (_: InvalidSyncOffer) {
            recordWarning("offer_invalid")
        } catch (_: Exception) {
            recordWarning("pull_failed")
        }
    }

    private fun evaluate(offer: SyncOffer, requested: ManagedVersion?): Evaluation {
        val publisherId = offer.publisherId
        val revision = offer.revision
        fun rejected(code: String) = Evaluation(
            if (publisherId != null && revision != null) SyncReport(revision, publisherId, SyncOutcome.REJECTED, code) else null,
            code,
        )

        // Compare the identity before inspecting state or revision. An uninitialized replacement has no ID or
        // report target; record the mismatch locally without sending an acknowledgment from the old scope.
        if (requested != null && requested.publisherId != publisherId) return rejected("publisher_changed")
        return when (offer.state) {
            SyncOfferState.EXCLUDED, SyncOfferState.UNPUBLISHED -> Evaluation()
            SyncOfferState.UPDATE -> {
                val version = ManagedVersion(checkNotNull(revision), checkNotNull(publisherId))
                val report = jobs.applyManaged(version, checkNotNull(offer.config)).get()
                if (report != null) Evaluation(report) else rejected("offer_invalid")
            }
            SyncOfferState.CURRENT -> when {
                requested == null || checkNotNull(revision) > requested.revision -> rejected("offer_invalid")
                revision < requested.revision -> rejected("revision_regression")
                // Re-acknowledge a cached success even if the original report was lost.
                else -> Evaluation(SyncReport(revision, requested.publisherId, SyncOutcome.APPLIED))
            }
        }
    }

    private data class Evaluation(val report: SyncReport? = null, val warning: String? = report?.code)

    private fun recordWarning(code: String) {
        if (!stopped && code != lastWarning) warn(code)
        lastWarning = code
    }
}
