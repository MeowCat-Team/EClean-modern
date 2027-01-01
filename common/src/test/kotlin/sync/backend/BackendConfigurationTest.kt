package sync.backend

import com.sun.net.httpserver.HttpServer
import org.meowcat.eclean.common.api.CommonLocation
import org.meowcat.eclean.common.api.ScheduledTask
import org.meowcat.eclean.common.api.Scheduler
import org.meowcat.eclean.config.ConfigBundle
import org.meowcat.eclean.config.ConfigLoader
import org.meowcat.eclean.config.ConfigurationJobs
import org.meowcat.eclean.config.ConfigurationManager
import org.meowcat.eclean.config.ConfigurationReloadResult
import org.meowcat.eclean.config.model.*
import org.meowcat.eclean.lang.LanguageManager
import org.meowcat.eclean.sync.ManagedConfig
import org.meowcat.eclean.sync.SyncOffer
import org.meowcat.eclean.sync.SyncOfferState
import org.meowcat.eclean.sync.SyncOutcome
import org.meowcat.eclean.sync.SyncReport
import org.meowcat.eclean.sync.SyncWire
import org.meowcat.eclean.sync.backend.BackendSync
import org.meowcat.eclean.sync.backend.ManagedVersion
import org.meowcat.eclean.sync.backend.SyncCache
import org.meowcat.eclean.sync.backend.SyncEndpoint
import org.meowcat.eclean.sync.backend.SyncHttp
import org.meowcat.eclean.sync.backend.SyncSource
import java.net.InetSocketAddress
import java.net.URI
import java.nio.file.Files
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.test.*

class BackendConfigurationTest {
    private val directory = Files.createTempDirectory("eclean-managed-config")
    private val cache = SyncCache(directory)
    private val source = SyncSource("https://policy.example.test", "survival")
    private val publisher = "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa"
    private val replacementPublisher = "bbbbbbbb-bbbb-4bbb-9bbb-bbbbbbbbbbbb"
    private val cacheFile = directory.resolve("sync-cache.json")
    private val profileFile = directory.resolve("config.yml")
    private val normalFile = directory.resolve("config/normal/config.yml")
    private val warnings = mutableListOf<String>()

    init {
        ConfigLoader(directory = { directory.toFile() }).initializeFreshInstall()
        writeLocal("en_us", 10)
    }

    @Test fun `managed policy survives local reload and offline startup without replacing local config`() {
        val original = Files.readString(normalFile)
        val originalSelector = Files.readString(profileFile)
        val manager = manager()
        val jobs = ConfigurationJobs(manager, DirectScheduler())
        try {
            assertEquals(SyncReport(4, publisher, SyncOutcome.APPLIED), jobs.apply(4, policy(50)))
            assertEquals(original, Files.readString(normalFile))
            assertEquals("en_us", manager.currentLanguage.language)
            assertFalse(manager.current.advanced.papi.enabled)
            assertEquals(50L, manager.current.cleanup.intervalSeconds)
            assertEquals(ConfigProfile.NORMAL, manager.currentProfile)

            // A structurally valid but out-of-range local policy value does not supersede remote policy.
            writeLocal("zh_cn", 0)
            assertIs<ConfigurationReloadResult.Applied>(jobs.reloadResult())
            assertEquals(publisher, cache.read()?.publisherId)
            assertEquals("zh_cn", manager.currentLanguage.language)
            assertEquals(50L, manager.current.cleanup.intervalSeconds)
            assertIs<ConfigurationReloadResult.Failed>(jobs.reloadResult(ConfigProfile.DEV))
            assertEquals(originalSelector, Files.readString(profileFile))
        } finally { jobs.shutdown() }

        // No HTTPS connection is needed to recover a snapshot, even if the selector was edited meanwhile.
        Files.writeString(profileFile, "profile: dev")
        val restarted = manager(configuredSource = null)
        assertEquals(4L, restarted.managedRevision)
        assertEquals(ManagedVersion(4L, publisher), restarted.managedVersion)
        assertEquals(50L, restarted.current.cleanup.intervalSeconds)
        assertEquals(ConfigProfile.NORMAL, restarted.currentProfile)
        assertEquals("zh_cn", restarted.currentLanguage.language)
        assertTrue("local_settings_retained" in warnings)
    }

    @Test fun `only compatible positive revisions may replace a persisted revision`() {
        val manager = manager()
        val jobs = ConfigurationJobs(manager, DirectScheduler())
        try {
            assertNull(jobs.apply(0, policy(30)))
            assertEquals(SyncOutcome.APPLIED, jobs.apply(7, policy(50))?.outcome)
            val original = Files.readString(cacheFile)
            val generation = manager.revision
            // New Regex objects compare equal by wire value, not identity, including across cache round trips.
            assertEquals(SyncOutcome.APPLIED, jobs.apply(7, policy(50))?.outcome)
            assertEquals("revision_conflict", jobs.apply(7, policy(51))?.code)
            assertEquals("revision_regression", jobs.apply(6, policy(51))?.code)
            assertEquals("publisher_changed", jobs.apply(8, policy(51), replacementPublisher)?.code)
            assertEquals("publisher_changed", jobs.apply(7, policy(50), replacementPublisher)?.code)
            assertEquals("config_invalid", jobs.apply(8, policy(0))?.code)
            val invalidWorld = policy(51).copy(perWorld = PerWorldConfig(mapOf("a\nb" to PerWorldEntry())))
            assertEquals("config_invalid", jobs.apply(8, invalidWorld)?.code)
            assertEquals(generation, manager.revision)
            assertEquals(original, Files.readString(cacheFile))
            assertEquals(7L, cache.read()?.revision)
        } finally { jobs.shutdown() }

        val restarted = ConfigurationJobs(manager(), DirectScheduler())
        try { assertEquals(SyncOutcome.APPLIED, restarted.apply(7, policy(50))?.outcome) }
        finally { restarted.shutdown() }
    }

    @Test fun `same revision cannot reorder overlapping rules and a different source freezes until takeover`() {
        fun ranked(vararg rules: Pair<String, Int>) = policy(51).copy(chunkDensity = ChunkDensityConfig(
            entityLimits = rules.associate { (pattern, limit) -> Regex(pattern) to limit },
        ))
        val jobs = ConfigurationJobs(manager(), DirectScheduler())
        try {
            assertEquals(SyncOutcome.APPLIED, jobs.apply(2, ranked(".*" to 5, "cow" to 6))?.outcome)
            assertEquals("revision_conflict", jobs.apply(2, ranked("cow" to 6, ".*" to 5))?.code)
        } finally { jobs.shutdown() }

        val replacement = source.copy(serverId = "creative")
        val frozen = manager(configuredSource = replacement, startupUsable = false)
        assertTrue(frozen.ready)
        assertEquals(2L, frozen.managedRevision)
        assertEquals(51L, frozen.current.cleanup.intervalSeconds)
        assertTrue("source_changed" in warnings)
        assertEquals(source, cache.read()?.source)

        assertEquals(0L, manager(takeover = true).managedRevision)
        val afterReset = ConfigurationJobs(manager(configuredSource = replacement), DirectScheduler())
        try { assertEquals(SyncOutcome.APPLIED, afterReset.apply(1, policy(25))?.outcome) }
        finally { afterReset.shutdown() }
        assertEquals(replacement, cache.read()?.source)
    }

    @Test fun `same authenticated origin cannot change publisher until successful disabled takeover`() {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val endpoint = SyncEndpoint(URI("http://127.0.0.1:${server.address.port}"), source.serverId, "a".repeat(32), 5)
        val offer = AtomicReference<SyncOffer>()
        val report = AtomicReference<SyncReport?>()
        val query = AtomicReference<String>()
        val path = "${SyncWire.API_ROOT}/servers/${endpoint.serverId}"
        server.createContext("$path/config") { exchange ->
            exchange.use {
                query.set(it.requestURI.rawQuery)
                val bytes = SyncWire.json.encodeToString(SyncOffer.serializer(), offer.get()).encodeToByteArray()
                it.sendResponseHeaders(200, bytes.size.toLong())
                it.responseBody.write(bytes)
            }
        }
        server.createContext("$path/report") { exchange ->
            exchange.use {
                report.set(SyncWire.decodeReport(it.requestBody.readAllBytes().decodeToString()))
                it.sendResponseHeaders(204, -1)
            }
        }
        server.start()
        val transport = SyncHttp(endpoint)
        fun poll(sync: BackendSync, next: SyncOffer): SyncReport? {
            report.set(null)
            offer.set(next)
            sync.pull(transport)
            return report.get()
        }
        try {
            val original = manager(configuredSource = endpoint.source)
            val originalSync = BackendSync(directory, original, ConfigurationJobs(original, DirectScheduler()), warnings::add)
            try {
                assertNull(poll(originalSync, SyncOffer(SyncOfferState.UNPUBLISHED, null)))
                assertNull(original.managedVersion)
                assertEquals(SyncReport(1, publisher, SyncOutcome.APPLIED),
                    poll(originalSync, SyncOffer(SyncOfferState.UPDATE, 1, publisher, policy(50))))
                assertEquals("revision=0", query.get())
            } finally { originalSync.shutdown() }

            val restarted = manager(configuredSource = endpoint.source)
            val previous = Files.readString(cacheFile)
            val restartedSync = BackendSync(directory, restarted, ConfigurationJobs(restarted, DirectScheduler()), warnings::add)
            try {
                assertEquals(SyncReport(1, publisher, SyncOutcome.APPLIED),
                    poll(restartedSync, SyncOffer(SyncOfferState.CURRENT, 1, publisher)))
                assertEquals("revision=1&publisherId=$publisher", query.get())
                for (offerState in listOf(SyncOfferState.CURRENT, SyncOfferState.UPDATE)) {
                    val config = if (offerState == SyncOfferState.UPDATE) policy(99) else null
                    assertEquals(SyncReport(1, replacementPublisher, SyncOutcome.REJECTED, "publisher_changed"),
                        poll(restartedSync, SyncOffer(offerState, 1, replacementPublisher, config)))
                }
                assertEquals(SyncReport(8, replacementPublisher, SyncOutcome.REJECTED, "publisher_changed"),
                    poll(restartedSync, SyncOffer(SyncOfferState.UPDATE, 8, replacementPublisher, policy(99))))
                assertNull(poll(restartedSync, SyncOffer(SyncOfferState.EXCLUDED, null, replacementPublisher)))
                assertNull(poll(restartedSync, SyncOffer(SyncOfferState.UNPUBLISHED, null)))
                assertEquals(1, warnings.count { it == "publisher_changed" })
                assertEquals(50L, restarted.current.cleanup.intervalSeconds)
                assertEquals(previous, Files.readString(cacheFile))
                assertEquals(ManagedVersion(1, publisher), restarted.managedVersion)
                assertNull(poll(restartedSync, SyncOffer(SyncOfferState.EXCLUDED, null, publisher)))
            } finally { restartedSync.shutdown() }

            assertNull(manager(takeover = true).managedVersion)
            assertFalse(Files.exists(cacheFile))
            val replacement = manager(configuredSource = endpoint.source)
            val replacementSync = BackendSync(directory, replacement, ConfigurationJobs(replacement, DirectScheduler()), warnings::add)
            try {
                assertEquals(SyncReport(1, replacementPublisher, SyncOutcome.APPLIED),
                    poll(replacementSync, SyncOffer(SyncOfferState.UPDATE, 1, replacementPublisher, policy(99))))
                assertEquals(99L, replacement.current.cleanup.intervalSeconds)
                assertEquals(replacementPublisher, cache.read()?.publisherId)
            } finally { replacementSync.shutdown() }
        } finally {
            transport.shutdown()
            server.stop(0)
        }
    }

    @Test fun `ID-less prototype cache cannot silently repin at its original endpoint`() {
        val jobs = ConfigurationJobs(manager(), DirectScheduler())
        try { assertEquals(SyncOutcome.APPLIED, jobs.apply(4, policy(55))?.outcome) }
        finally { jobs.shutdown() }

        val legacy = Files.readString(cacheFile).replace("\"publisherId\":\"$publisher\",", "").replace(",\"format\":2", "")
        Files.writeString(cacheFile, legacy)
        val stopped = manager(startupUsable = false)
        assertFalse(stopped.ready)
        assertNull(stopped.managedVersion)
        assertTrue("cache_startup_failed" in warnings)
        assertEquals(legacy, Files.readString(cacheFile))
        assertTrue(manager(takeover = true).ready)
        assertFalse(Files.exists(cacheFile))
    }

    @Test fun `failed activation and failed cache persistence roll back and do not advance revision`() {
        val active = mutableListOf<Long>()
        val manager = manager(activate = {
            active += it.cleanup.intervalSeconds
            check(it.cleanup.intervalSeconds != 99L)
        })
        val jobs = ConfigurationJobs(manager, DirectScheduler())
        try {
            Files.createDirectory(cacheFile)
            assertEquals("cache_write_failed", jobs.apply(1, policy(20), replacementPublisher)?.code)
            assertEquals(listOf(10L, 20L, 10L), active)
            assertNull(manager.managedVersion)
            Files.delete(cacheFile)

            assertEquals(SyncOutcome.APPLIED, jobs.apply(1, policy(50))?.outcome)
            assertEquals("activation_failed", jobs.apply(2, policy(99))?.code)
            assertEquals(listOf(50L, 99L, 50L), active.takeLast(3))
            assertEquals(1L, manager.managedRevision)
            assertEquals(1L, cache.read()?.revision)
        } finally { jobs.shutdown() }
    }

    @Test fun `local takeover deletes cache after successful activation only and corruption otherwise fails closed`() {
        val jobs = ConfigurationJobs(manager(), DirectScheduler())
        try { assertEquals(SyncOutcome.APPLIED, jobs.apply(11, policy(55))?.outcome) }
        finally { jobs.shutdown() }

        writeLocal("en_us", 0)
        assertEquals(11L, manager(takeover = true).managedRevision)
        assertTrue(Files.exists(cacheFile))
        writeLocal("en_us", 90)
        val failed = manager(takeover = true, activate = { check(it.cleanup.intervalSeconds != 90L) })
        assertEquals(11L, failed.managedRevision)
        assertEquals(55L, failed.current.cleanup.intervalSeconds)
        assertTrue(Files.exists(cacheFile))

        val takeover = manager(takeover = true, activate = { assertTrue(Files.exists(cacheFile)) })
        assertEquals(0L, takeover.managedRevision)
        assertEquals(90L, takeover.current.cleanup.intervalSeconds)
        assertFalse(Files.exists(cacheFile))

        Files.writeString(cacheFile, "invalid cache")
        val corrupt = manager(startupUsable = false)
        assertFalse(corrupt.ready)
        assertFails { corrupt.prepare() }
        assertTrue("cache_startup_failed" in warnings)
        assertEquals(90L, manager(takeover = true).current.cleanup.intervalSeconds)
        assertFalse(Files.exists(cacheFile))
    }

    @Test fun `queued global owner commit cannot activate after shutdown`() {
        val manager = manager()
        val scheduled = CompletableFuture<() -> Unit>()
        val due = CompletableFuture<Unit>()
        val scheduler = object : DirectScheduler() {
            override fun submitGlobal(task: () -> Unit): CompletableFuture<Unit> {
                scheduled.complete(task)
                return due
            }
        }
        val jobs = ConfigurationJobs(manager, scheduler)
        val offered = jobs.applyManaged(ManagedVersion(1, publisher), policy(50))
        try {
            val commit = scheduled.await()
            assertTrue(jobs.hasPendingManagedCommit)
            jobs.shutdown()
            commit()
            due.complete(Unit)
            assertEquals(0L, manager.managedRevision)
            assertFalse(Files.exists(cacheFile))
            assertTrue(offered.isDone)
        } finally { jobs.shutdown() }
    }

    private fun writeLocal(locale: String, interval: Long) = Files.writeString(normalFile,
        "global:\n  language: $locale\ncleanup:\n  intervalSeconds: $interval\nadvanced:\n  papi:\n    enabled: false\n")

    private fun manager(
        takeover: Boolean = false,
        startupUsable: Boolean = true,
        configuredSource: SyncSource? = if (takeover) null else source,
        activate: (ConfigBundle) -> Unit = {},
    ) = ConfigurationManager(
        ConfigLoader(directory = { directory.toFile() }), LanguageManager(directory),
        activate = activate, deactivate = {}, onLoadFailure = { throw it },
    ).also { assertEquals(startupUsable, it.loadWithSync(cache, takeover, configuredSource) { warning -> warnings.add(warning) }) }

    private fun policy(interval: Long) = ManagedConfig(
        cleanup = CleanupConfig(intervalSeconds = interval), drop = DropConfig(disabledWorlds = listOf(Regex("example_.*"))),
        living = LivingConfig(enabled = false), chunkDensity = ChunkDensityConfig(enabled = false), trashcan = TrashcanConfig(enabled = false),
        perWorld = PerWorldConfig(mapOf("future:dimension" to PerWorldEntry(enabled = false))),
    )

    private fun ConfigurationJobs.reloadResult(profile: ConfigProfile? = null): ConfigurationReloadResult {
        val result = CompletableFuture<ConfigurationReloadResult>()
        reload(profile) { result.complete(it) }
        return result.await()
    }

    private fun ConfigurationJobs.apply(revision: Long, config: ManagedConfig, publisherId: String = publisher) =
        applyManaged(ManagedVersion(revision, publisherId), config).await()

    private fun <T> CompletableFuture<T>.await(): T = get(5, TimeUnit.SECONDS)

    private open class DirectScheduler : Scheduler {
        override fun runGlobal(task: () -> Unit) = task()
        override fun runAsync(task: () -> Unit) = task()
        override fun runAtRegion(location: CommonLocation, task: () -> Unit) = task()
        override fun runForEntity(entityId: String, task: () -> Unit) = task()
        override fun runLaterGlobal(delayTicks: Long, task: () -> Unit): ScheduledTask? = null
        override fun runLaterForEntity(entityId: String, delayTicks: Long, task: () -> Unit): ScheduledTask? = null
        override fun scheduleRepeatingGlobal(delayTicks: Long, periodTicks: Long, task: () -> Unit): ScheduledTask? = null
        override fun cancelAll() = Unit
    }
}
