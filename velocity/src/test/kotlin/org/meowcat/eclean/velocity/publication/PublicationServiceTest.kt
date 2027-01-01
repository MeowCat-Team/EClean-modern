package org.meowcat.eclean.velocity.publication

import org.meowcat.eclean.sync.SyncOfferState
import org.meowcat.eclean.sync.SyncOutcome
import org.meowcat.eclean.sync.SyncReport
import org.meowcat.eclean.sync.SyncWire
import java.nio.file.Files
import java.nio.file.Path
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.concurrent.Callable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PublicationServiceTest {
    @Test
    fun `allowlists and denylists exactly match enrolled lowercase IDs`() = workspace { files ->
        val service = files.service(setOf("alpha.backup", "alpha", "beta"))
        assertEquals(SyncOfferState.UNPUBLISHED, service.offer("alpha", null).state)
        assertNull(service.offer("alpha", null).publisherId)
        assertEquals(SyncOfferState.EXCLUDED, service.offer("not-enrolled", null).state)

        val allow = service.preview()
        assertEquals(listOf("alpha"), allow.targetServerIds)
        assertEquals(listOf("alpha.backup", "beta"), allow.excludedServerIds)
        assertEquals(listOf("cleanup", "drop", "living", "chunkDensity", "trashcan", "perWorld"), allow.managedSections)
        assertNull(service.offer("alpha", null).config)
        assertEquals(1L, service.publish(allow.token).revision)
        val published = service.offer("alpha", null)
        assertNotNull(published.config)
        val publisherId = assertNotNull(published.publisherId)
        assertTrue(SyncWire.validPublisherId(publisherId))
        assertEquals(publisherId, service.offer("beta", null).publisherId)
        assertNull(service.offer("not-enrolled", null).publisherId)
        for (excluded in listOf("alpha.backup", "beta", "ALPHA", "not-enrolled")) {
            assertEquals(SyncOfferState.EXCLUDED, service.offer(excluded, null).state)
            assertNull(service.offer(excluded, null).config)
            assertNull(service.offer(excluded, null).revision)
        }

        files.write("scope.yml", "mode: denylist\nservers: [alpha]\n")
        val deny = service.preview()
        assertNotNull(service.offer("alpha", null).config) // Draft edits alone do not change eligibility.
        assertEquals(listOf("alpha.backup", "beta"), deny.targetServerIds)
        assertEquals(ChangeKind.REMOVED, deny.changes.first { it.serverId == "alpha" }.kind)
        assertEquals(2L, service.publish(deny.token).revision)
        assertEquals(SyncOfferState.EXCLUDED, service.offer("alpha", 1L).state)
        assertEquals(publisherId, service.offer("alpha", 1L).publisherId)
        assertNotNull(service.offer("alpha.backup", null).config)
        assertNotNull(service.offer("beta", null).config)

        for (bad in listOf("[Alpha]", "['alpha*']", "[unknown]", "[alpha, alpha]")) {
            files.write("scope.yml", "mode: allowlist\nservers: $bad\n")
            assertFailsWith<PublicationException> { service.preview() }
        }
        files.write("scope.yml", "mode: denylist\n")
        assertFailsWith<PublicationException> { service.preview() }
        assertFailsWith<PublicationException> { files.service(setOf("Alpha")) }
    }

    @Test
    fun `defaults then declared groups then server overlay preserve policy rule order`() = workspace { files ->
        files.write("scope.yml", """
            mode: denylist
            servers: []
            groups:
              - id: z-first
                servers: [alpha, beta]
              - id: a-second
                servers: [alpha, beta]
        """.trimIndent())
        files.write("groups/z-first.yml", """
            cleanup: {intervalSeconds: 301}
            chunkDensity:
              entityLimits:
                'Z.*': 5
                ZOMBIE: 10
        """.trimIndent())
        files.write("groups/a-second.yml", """
            cleanup: {intervalSeconds: 302}
            chunkDensity:
              entityLimits: {ZOMBIE: 15, SKELETON: 2}
        """.trimIndent())
        files.write("servers/alpha.yml", "cleanup: {intervalSeconds: 303}\n")
        val service = files.service(setOf("alpha", "beta", "gamma"))
        service.publish(service.preview().token)
        val alpha = assertNotNull(service.offer("alpha", null).config)
        val beta = assertNotNull(service.offer("beta", null).config)
        val gamma = assertNotNull(service.offer("gamma", null).config)
        assertEquals(303L, alpha.cleanup.intervalSeconds)
        assertEquals(302L, beta.cleanup.intervalSeconds)
        assertEquals(600L, gamma.cleanup.intervalSeconds)
        assertEquals(listOf("Z.*" to 5, "ZOMBIE" to 15, "SKELETON" to 2),
            alpha.chunkDensity.entityLimits.entries.map { it.key.pattern to it.value })
        val restored = assertNotNull(files.service(setOf("alpha", "beta", "gamma")).offer("alpha", null).config)
        assertEquals(listOf("Z.*", "ZOMBIE", "SKELETON"), restored.chunkDensity.entityLimits.keys.map { it.pattern })
    }

    @Test
    fun `preview uses effective config and revision and detects significant map reorder`() = workspace { files ->
        val service = files.service()
        files.write("servers/alpha.yml", "chunkDensity: { entityLimits: { 'Z.*': 5, ZOMBIE: 10 } }\n")
        val first = service.preview()
        assertNotEquals(first.token, service.preview().token)
        files.write("default.yml", "# comment and spacing do not change the decoded config\n$DEFAULTS\n")
        service.publish(first.token)
        val pending = service.preview()
        files.write("servers/alpha.yml", "chunkDensity: { entityLimits: { ZOMBIE: 10, 'Z.*': 5 } }\n")
        assertFailsWith<PublicationException> { service.publish(pending.token) }
        val changed = service.preview()
        val alpha = changed.changes.single()
        assertEquals(ChangeKind.CHANGED, alpha.kind)
        assertEquals(listOf("chunkDensity"), alpha.sections)
        assertEquals(listOf("chunkDensity.entityLimits: field order changed"), alpha.details)
        assertEquals(1L, changed.baseRevision)
        assertEquals(2L, service.publish(changed.token).revision)
        assertFailsWith<PublicationException> { service.publish(changed.token) }
    }

    @Test
    fun `confirmation tokens must be issued and expire and their store is bounded`() = workspace { files ->
        var now = NOW
        val clock = object : Clock() {
            override fun getZone() = ZoneOffset.UTC
            override fun withZone(zone: java.time.ZoneId) = this
            override fun instant() = now
        }
        val service = files.service(clock = clock)
        assertFailsWith<PublicationException> { service.publish("f".repeat(64)) }
        val first = service.preview().token
        now = now.plusSeconds(600)
        assertFailsWith<PublicationException> { service.publish(first) }
        val evicted = service.preview().token
        repeat(64) { service.preview() }
        assertFailsWith<PublicationException> { service.publish(evicted) }
        assertEquals(1L, service.publish(service.preview().token).revision)
    }

    @Test
    fun `field details prioritize operational flags and do not dump arbitrary strings`() = workspace { files ->
        val service = files.service()
        val added = service.preview().changes.single()
        assertTrue("drop.enabled: — → false" in added.details)
        assertTrue("living.enabled: — → false" in added.details)
        assertTrue("chunkDensity.enabled: — → false" in added.details)
        assertTrue("trashcan.enabled: — → false" in added.details)
        assertEquals(12, added.details.size)
        assertTrue(added.details.last().endsWith("more field changes"))
        service.publish(service.preview().token)
        files.write("servers/alpha.yml", """
            cleanup: {intervalSeconds: 321, alertEnabled: true}
            drop: {enabled: true, matchers: ['<click:run_command:/op someone>']}
            trashcan: {clearIntervalSeconds: 456}
        """.trimIndent())
        val details = service.preview().changes.single().details
        assertTrue("drop.enabled: false → true" in details)
        assertTrue("cleanup.intervalSeconds: 600 → 321" in details)
        assertTrue("cleanup.alertEnabled: false → true" in details)
        assertTrue("trashcan.clearIntervalSeconds: 600 → 456" in details)
        assertTrue("drop.matchers: (0 list entries) → (1 list entries)" in details)
        assertTrue(details.none { "<click" in it || "/op" in it || it.length > 150 })
    }

    @Test
    fun `only one concurrently submitted confirmation can consume a preview`() = workspace { files ->
        val service = files.service()
        val token = service.preview().token
        val start = CountDownLatch(1)
        val executor = Executors.newFixedThreadPool(2)
        try {
            val attempts = List(2) {
                executor.submit(Callable {
                    start.await()
                    runCatching { service.publish(token) }
                })
            }
            start.countDown()
            val results = attempts.map { it.get(10, TimeUnit.SECONDS) }
            assertEquals(1, results.count { it.isSuccess })
            assertEquals(1, results.count { it.exceptionOrNull() is PublicationException })
            assertEquals(listOf(1L), service.history().map { it.revision })
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun `rollback is a new revision using only currently published and enrolled targets`() = workspace { files ->
        val ids = setOf("alpha", "beta", "charlie", "retired")
        val initial = files.service(ids)
        files.write("scope.yml", "mode: allowlist\nservers: [alpha, charlie, retired]\n")
        files.write("default.yml", "$DEFAULTS\ncleanup: {intervalSeconds: 601}\n")
        initial.publish(initial.preview().token)
        val publisher = assertNotNull(initial.offer("alpha", null).publisherId)
        files.write("scope.yml", "mode: denylist\nservers: [charlie]\n")
        files.write("default.yml", "$DEFAULTS\ncleanup: {intervalSeconds: 602}\n")
        initial.publish(initial.preview().token)

        val service = files.service(ids - "retired" + "new-backend")
        val rollback = service.previewRollback(1L)
        assertEquals(listOf("alpha", "beta"), rollback.targetServerIds)
        assertEquals(listOf("charlie", "new-backend"), rollback.excludedServerIds)
        assertEquals(listOf(ChangeKind.CHANGED, ChangeKind.UNCHANGED), rollback.changes.map { it.kind })
        assertFailsWith<PublicationException> { service.publish(rollback.token) }
        val summary = service.rollback(1L, rollback.token)
        assertEquals(3L, summary.revision)
        assertEquals(1L, summary.rollbackOf)
        assertEquals(publisher, service.offer("alpha", 2L).publisherId)
        assertEquals(601L, service.offer("alpha", 2L).config?.cleanup?.intervalSeconds)
        assertEquals(602L, service.offer("beta", 2L).config?.cleanup?.intervalSeconds)
        for (id in setOf("charlie", "new-backend", "retired")) {
            assertEquals(SyncOfferState.EXCLUDED, service.offer(id, 2L).state)
            assertNull(service.offer(id, 2L).config)
        }
        assertFailsWith<PublicationException> { service.rollback(1L, rollback.token) }
        assertEquals(listOf(3L, 2L, 1L), files.service(ids).history().map { it.revision })
        assertEquals(publisher, files.service(ids).offer("alpha", 3L, publisher).publisherId)
        assertEquals(SyncOfferState.EXCLUDED, files.service(ids).offer("retired", 2L).state)
    }

    @Test
    fun `persisted history is bounded and failed writes never make drafts live`() = workspace { files ->
        val service = files.service(historyLimit = 2)
        Files.createDirectories(files.archive)
        assertFailsWith<PublicationException> { service.publish(service.preview().token) }
        assertEquals(SyncOfferState.UNPUBLISHED, service.offer("alpha", null).state)
        assertNull(service.offer("alpha", null).publisherId)
        assertTrue(service.history().isEmpty())
        Files.delete(files.archive)

        repeat(3) { service.publish(service.preview().token) }
        val restored = files.service(historyLimit = 2)
        assertEquals(listOf(3L, 2L), restored.history().map { it.revision })
        assertFailsWith<PublicationException> { restored.previewRollback(1L) }
        assertEquals(3L, restored.offer("alpha", null).revision)

        // Dropping an enabled flag from persisted state must not let model defaults revive it.
        Files.writeString(files.archive, Files.readString(files.archive).replaceFirst("\"enabled\":false,", ""))
        val corrupt = assertFailsWith<PublicationException> { files.service(historyLimit = 2) }
        assertNull(corrupt.cause)
    }

    @Test
    fun `missing empty or unsafe draft defaults never become publishable`() = workspace { files ->
        val service = files.service()
        Files.delete(files.draft.resolve("default.yml"))
        assertFailsWith<PublicationException> { service.preview() }
        for (bad in listOf("", "# comment", "{}", "living: {}", "$DEFAULTS\nglobal: {language: en_us}")) {
            files.write("default.yml", bad)
            assertFailsWith<PublicationException> { service.preview() }
        }
        files.write("default.yml", DEFAULTS)
        files.write("servers/alpha.yml", "drop: {}\n")
        assertFailsWith<PublicationException> { service.preview() }
        files.write("servers/alpha.yml", "cleanup: {cron: confidential-payload}\n")
        val failure = assertFailsWith<PublicationException> { service.preview() }
        assertFalse("confidential-payload" in failure.toString())
        assertNull(failure.cause)
        assertEquals(SyncOfferState.UNPUBLISHED, service.offer("alpha", null).state)
    }

    @Test
    fun `reports cannot spread raw detail and excluded backends never receive config`() = workspace { files ->
        val service = files.service()
        service.publish(service.preview().token)
        assertNull(service.status().first().lastCheckEpochMillis)
        val offer = service.offer("alpha", null)
        assertEquals(SyncOfferState.UPDATE, offer.state)
        assertNotNull(offer.config)
        val publisher = assertNotNull(offer.publisherId)

        val confidential = "could_be_a_credential"
        assertTrue(service.report("alpha", SyncReport(1L, publisher, SyncOutcome.REJECTED, confidential)))
        var alpha = service.status().first()
        assertEquals(1L, alpha.reportedRevision)
        assertEquals(SyncOutcome.REJECTED, alpha.outcome)
        assertEquals("rejected", alpha.code)
        assertEquals(NOW.toEpochMilli(), alpha.lastCheckEpochMillis)
        assertFalse(confidential in service.status().toString())
        assertTrue(service.report("alpha", SyncReport(1L, publisher, SyncOutcome.REJECTED, "config_invalid")))
        assertEquals("config_invalid", service.status().first().code)
        assertTrue(service.report("alpha", SyncReport(1L, publisher, SyncOutcome.APPLIED, confidential)))
        alpha = service.status().first()
        assertEquals(1L, alpha.appliedRevision)
        assertNull(alpha.code)
        assertEquals(SyncOfferState.UPDATE, service.offer("alpha", 1L).state)
        assertEquals(SyncOfferState.CURRENT, service.offer("alpha", 1L, publisher).state)
        assertNull(service.offer("alpha", 1L, publisher).config)

        assertFalse(service.report("beta", SyncReport(1L, publisher, SyncOutcome.APPLIED)))
        assertNull(service.offer("beta", 1L).config)
        assertNull(service.status().last().outcome)
        assertFalse(service.report("alpha", SyncReport(2L, publisher, SyncOutcome.APPLIED)))
        service.publish(service.preview().token)
        assertFalse(service.report("alpha", SyncReport(1L, publisher, SyncOutcome.REJECTED, confidential)))
        assertEquals(SyncOfferState.UPDATE, service.status().first().state)
        assertEquals(1L, service.status().first().appliedRevision)
    }

    @Test
    fun `an excluded backend reports its retained revision on the first check after restart`() = workspace { files ->
        val initial = files.service()
        initial.publish(initial.preview().token)
        val publisher = assertNotNull(initial.offer("alpha", null).publisherId)
        files.write("scope.yml", "mode: allowlist\nservers: []\n")
        initial.publish(initial.preview().token)

        val restarted = files.service()
        assertNull(restarted.status().first().appliedRevision)
        val unscoped = restarted.offer("alpha", 1L, "00000000-0000-4000-8000-000000000000")
        assertEquals(publisher, unscoped.publisherId)
        assertNull(restarted.status().first().appliedRevision)
        val excluded = restarted.offer("alpha", 1L, publisher)
        assertEquals(SyncOfferState.EXCLUDED, excluded.state)
        assertNull(excluded.revision)
        assertNull(excluded.config)
        assertEquals(1L, restarted.status().first().appliedRevision)
        assertNull(restarted.status().first().outcome)
    }

    @Test
    fun `unknown prototype archive and invalid persisted UUID do not silently become a new publisher`() = workspace { files ->
        val first = files.service()
        first.publish(first.preview().token)
        val publisher = assertNotNull(first.offer("alpha", null).publisherId)
        val archive = Files.readString(files.archive)
        for (invalid in listOf(archive.replace("\"format\":2,\"publisherId\":\"$publisher\",", "\"format\":1,"),
            archive.replace(publisher, "00000000-0000-0000-0000-000000000000"))) {
            Files.writeString(files.archive, invalid)
            assertFailsWith<PublicationException> { files.service() }
            assertEquals(invalid, Files.readString(files.archive))
        }
    }

    private fun workspace(block: (Fixture) -> Unit) {
        val path = Files.createTempDirectory("eclean-publication-test")
        try {
            val fixture = Fixture(path)
            fixture.write("scope.yml", "mode: allowlist\nservers: [alpha]\n")
            fixture.write("default.yml", DEFAULTS)
            block(fixture)
        } finally {
            path.toFile().deleteRecursively()
        }
    }

    private class Fixture(root: Path) {
        val draft: Path = root.resolve("draft")
        val archive: Path = root.resolve("published.json")

        fun write(relative: String, content: String) {
            val file = draft.resolve(relative)
            Files.createDirectories(file.parent)
            Files.writeString(file, content)
        }

        fun service(ids: Set<String> = setOf("alpha", "beta"), historyLimit: Int = 20,
            clock: Clock = Clock.fixed(NOW, ZoneOffset.UTC)): PublicationService =
            PublicationService(draft, archive, ids, historyLimit, clock)
    }

    companion object {
        private val NOW = Instant.parse("2026-06-21T12:00:00Z")
        private val DEFAULTS = """
            drop: {enabled: false}
            living: {enabled: false}
            chunkDensity: {enabled: false}
            trashcan: {enabled: false}
        """.trimIndent()
    }
}
