package org.meowcat.eclean.velocity.publication

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.meowcat.eclean.sync.SyncOfferState
import org.meowcat.eclean.sync.SyncOutcome
import org.meowcat.eclean.sync.SyncReport
import org.meowcat.eclean.sync.SyncWire
import java.nio.file.Files
import java.nio.file.Path
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PublicationRolloutTest {
    @Test
    fun `previewed cohort transitions avoid updates to unaffected backends and use the frozen candidate`() = workspace { files ->
        val service = files.activate()
        val publisher = files.publisher(service)
        files.candidate()
        val start = service.previewRollout(setOf("alpha"))
        assertEquals(RolloutStage.CANARY, start.rolloutStage)
        assertEquals(listOf("alpha"), start.targetServerIds)
        assertEquals(listOf("beta", "gamma"), start.untouchedServerIds)
        assertEquals(listOf("excluded"), start.excludedServerIds)
        assertEquals(listOf("alpha", "beta"), start.changes.map { it.serverId })

        val started = service.startRollout(setOf("alpha"), start.token, PLAYER)
        assertEquals(listOf("alpha"), started.targetServerIds)
        assertEquals(2L, started.revision)
        assertEquals(PLAYER, started.actor)
        assertEquals(2L, started.rolloutStartRevision)
        assertTarget(service, "alpha", 2, 701)
        assertCurrent(service, "beta", 1, publisher)
        assertCurrent(service, "gamma", 1, publisher)
        assertEquals(SyncOfferState.EXCLUDED, service.offer("excluded", null).state)
        assertFalse(service.report("alpha", SyncReport(1, publisher, SyncOutcome.APPLIED)))
        assertFalse(service.report("beta", SyncReport(2, publisher, SyncOutcome.APPLIED)))
        assertFalse(service.report("alpha", SyncReport(2, OTHER_PUBLISHER, SyncOutcome.APPLIED)))
        assertCurrent(service, "alpha", 2, publisher) // Polling as current does not count as a report.
        assertEquals(setOf("alpha"), service.rolloutStatus()?.awaiting)

        // Neither a different draft value nor an invalid/changed draft scope can replace the frozen candidate.
        files.write("servers/beta.yml", "cleanup: {intervalSeconds: 999}\n")
        files.write("scope.yml", "mode: allowlist\nservers: [excluded]\n")
        val promotion = service.previewPromotion()
        assertEquals(listOf("beta"), promotion.targetServerIds)
        assertEquals(listOf("alpha", "gamma"), promotion.untouchedServerIds)
        assertEquals(listOf("excluded"), promotion.excludedServerIds)
        assertEquals("rollout_pending", failure { service.preview() })
        assertEquals("rollout_pending", failure { service.previewRollback(1) })
        assertEquals("rollout_not_ready", failure { service.promoteRollout(promotion.token, "console") })
        assertEquals("stale_preview", failure { service.promoteRollout(service.previewRolloutRollback().token, "console") })

        assertTrue(service.report("alpha", SyncReport(2, publisher, SyncOutcome.APPLIED)))
        assertEquals(emptySet(), service.rolloutStatus()?.awaiting)
        assertTrue(service.report("alpha", SyncReport(2, publisher, SyncOutcome.REJECTED, "config_invalid")))
        val rejected = assertNotNull(service.rolloutStatus())
        assertEquals(setOf("alpha"), rejected.awaiting)
        assertEquals("config_invalid", rejected.backends.first { it.serverId == "alpha" }.code)
        assertEquals("rollout_not_ready", failure { service.promoteRollout(promotion.token, "console") })
        assertTrue(service.report("alpha", SyncReport(2, publisher, SyncOutcome.APPLIED)))
        assertFalse(service.report("alpha", SyncReport(1, publisher, SyncOutcome.REJECTED, "config_invalid")))
        val promoted = service.promoteRollout(promotion.token, "console")
        assertEquals(3L, promoted.revision)
        assertEquals(listOf("beta"), promoted.targetServerIds)
        assertEquals(PLAYER, service.rolloutStatus()?.startedBy)
        assertEquals("console", service.rolloutStatus()?.actor)
        assertEquals(RolloutStage.PROMOTED, service.rolloutStatus()?.stage)
        assertCurrent(service, "alpha", 2, publisher)
        assertTarget(service, "beta", 3, 702)
        assertCurrent(service, "gamma", 1, publisher)

        val restarted = files.service()
        assertEquals(publisher, files.publisher(restarted))
        assertEquals(listOf(3L, 2L, 1L), restarted.history().map { it.revision })
        val rollback = restarted.previewRolloutRollback()
        assertEquals(RolloutStage.ROLLED_BACK, rollback.rolloutStage)
        assertEquals(listOf("alpha", "beta"), rollback.targetServerIds)
        assertEquals(1L, rollback.rollbackOf)
        assertEquals(4L, restarted.rollbackRollout(rollback.token, PLAYER).revision)
        assertTarget(restarted, "alpha", 4, 600)
        assertTarget(restarted, "beta", 4, 600)
        assertCurrent(restarted, "gamma", 1, publisher)
        assertEquals(RolloutStage.ROLLED_BACK, files.service().rolloutStatus()?.stage)
    }

    @Test
    fun `restart needs fresh exact reports and both transitions survive one revision retention`() = workspace { files ->
        val first = files.activate(historyLimit = 1)
        val publisher = files.publisher(first)
        files.candidate()
        first.startRollout(setOf("alpha"), first.previewRollout(setOf("alpha")).token, "console")
        assertTrue(first.report("alpha", SyncReport(2, publisher, SyncOutcome.APPLIED)))
        val beforeRestart = first.previewPromotion()
        val restarted = files.service(historyLimit = 1)
        assertEquals(listOf(2L), restarted.history().map { it.revision })
        assertEquals(setOf("alpha"), restarted.rolloutStatus()?.awaiting)
        assertCurrent(restarted, "alpha", 2, publisher)
        assertEquals("stale_preview", failure { restarted.promoteRollout(beforeRestart.token, "console") })
        val afterRestart = restarted.previewPromotion()
        assertEquals("rollout_not_ready", failure { restarted.promoteRollout(afterRestart.token, "console") })
        assertTrue(restarted.report("alpha", SyncReport(2, publisher, SyncOutcome.APPLIED)))
        restarted.promoteRollout(afterRestart.token, "console")
        val promoted = files.service(historyLimit = 1)
        assertEquals(listOf(3L), promoted.history().map { it.revision })
        promoted.rollbackRollout(promoted.previewRolloutRollback().token, "console")
        assertTarget(promoted, "alpha", 4, 600)
        assertTarget(promoted, "beta", 4, 600)
        assertCurrent(promoted, "gamma", 1, publisher)
    }

    @Test
    fun `promotion requires every canary latest matching report and retains both canary targets`() = workspace { files ->
        val service = files.activate()
        val publisher = files.publisher(service)
        files.candidate()
        files.write("servers/gamma.yml", "cleanup: {intervalSeconds: 703}\n")
        val canaries = setOf("gamma", "alpha")
        service.startRollout(canaries, service.previewRollout(canaries).token, "console")
        val approval = service.previewPromotion()
        assertEquals(setOf("alpha", "gamma"), service.rolloutStatus()?.awaiting)
        assertTrue(service.report("alpha", SyncReport(2, publisher, SyncOutcome.APPLIED)))
        assertFalse(service.report("gamma", SyncReport(1, publisher, SyncOutcome.APPLIED)))
        assertEquals(setOf("gamma"), service.rolloutStatus()?.awaiting)
        assertEquals("rollout_not_ready", failure { service.promoteRollout(approval.token, "console") })
        assertTrue(service.report("gamma", SyncReport(2, publisher, SyncOutcome.APPLIED)))
        service.promoteRollout(approval.token, "console")
        assertCurrent(service, "alpha", 2, publisher)
        assertCurrent(service, "gamma", 2, publisher)
        assertTarget(service, "beta", 3, 702)
    }

    @Test
    fun `rollback during canary neutralizes an offline unconfirmed canary only`() = workspace { files ->
        val first = files.activate(historyLimit = 1)
        val publisher = files.publisher(first)
        files.candidate()
        first.startRollout(setOf("alpha"), first.previewRollout(setOf("alpha")).token, "console")
        val restarted = files.service(historyLimit = 1)
        val preview = restarted.previewRolloutRollback()
        assertEquals(RolloutStage.ABORTED, preview.rolloutStage)
        assertEquals(listOf("alpha"), preview.targetServerIds)
        assertEquals("stale_preview", failure { restarted.rollbackRollout(restarted.previewPromotion().token, "console") })
        assertEquals(3L, restarted.rollbackRollout(preview.token, "console").revision)
        assertTarget(restarted, "alpha", 3, 600)
        assertCurrent(restarted, "beta", 1, publisher)
        assertCurrent(restarted, "gamma", 1, publisher)
        assertFalse(restarted.report("alpha", SyncReport(2, publisher, SyncOutcome.APPLIED)))
        assertEquals(RolloutStage.ABORTED, restarted.rolloutStatus()?.stage)
        assertEquals("rollout_no_pending", failure { restarted.previewPromotion() })
    }

    @Test
    fun `scope canary selection and candidate mutations invalidate start before activation`() = workspace { files ->
        assertEquals("rollout_no_baseline", failure { files.service().previewRollout(setOf("alpha")) })
        val service = files.activate()
        assertEquals("rollout_invalid_canaries", failure { service.previewRollout(setOf("alpha")) }) // no changes
        files.candidate()
        for (ids in listOf(emptySet(), setOf("alpha", "beta"), setOf("gamma"), setOf("excluded"), setOf("ALPHA"))) {
            assertEquals("rollout_invalid_canaries", failure { service.previewRollout(ids) })
        }
        val start = service.previewRollout(setOf("alpha"))
        assertEquals("stale_preview", failure { service.startRollout(setOf("beta"), start.token, "console") })
        assertEquals("stale_preview", failure { service.startRollout(setOf("alpha"), service.preview().token, "console") })
        files.write("servers/beta.yml", "cleanup: {intervalSeconds: 703}\n")
        assertEquals("stale_preview", failure { service.startRollout(setOf("alpha"), start.token, "console") })
        val beforeScopeChange = service.previewRollout(setOf("alpha"))
        files.write("scope.yml", "mode: denylist\nservers: []\n")
        assertEquals("rollout_scope_changed", failure { service.startRollout(setOf("alpha"), beforeScopeChange.token, "console") })
        assertEquals(1L, service.history().single().revision)
        assertNull(service.rolloutStatus())
        assertEquals(SyncOfferState.EXCLUDED, service.offer("excluded", null).state)
    }

    @Test
    fun `changed enrollment blocks promotion and canaries must still be enrolled for a safe abort`() = workspace { files ->
        val initial = files.activate()
        val publisher = files.publisher(initial)
        files.candidate()
        initial.startRollout(setOf("alpha"), initial.previewRollout(setOf("alpha")).token, "console")

        val missingCanary = files.service(ids = IDS - "alpha")
        assertEquals(SyncOfferState.EXCLUDED, missingCanary.offer("alpha", null).state)
        assertEquals("rollout_enrollment_changed", failure { missingCanary.previewPromotion() })
        assertEquals("rollout_enrollment_changed", failure { missingCanary.previewRolloutRollback() })
        assertEquals(false, missingCanary.rolloutStatus()?.rollbackAvailable)

        val drift = files.service(ids = IDS - "beta" + "new")
        assertTrue(drift.report("alpha", SyncReport(2, publisher, SyncOutcome.APPLIED)))
        assertEquals("rollout_enrollment_changed", failure { drift.previewPromotion() })
        assertEquals(SyncOfferState.EXCLUDED, drift.offer("new", null).state)
        drift.rollbackRollout(drift.previewRolloutRollback().token, "console")
        val rejoined = files.service()
        assertTarget(rejoined, "alpha", 3, 600)
        assertCurrent(rejoined, "beta", 1, publisher)
    }

    @Test
    fun `newer normal publication prevents promoted rollout rollback`() = workspace { files ->
        val service = files.activate()
        files.candidate()
        service.startRollout(setOf("alpha"), service.previewRollout(setOf("alpha")).token, "console")
        assertTrue(service.report("alpha", SyncReport(2, files.publisher(service), SyncOutcome.APPLIED)))
        service.promoteRollout(service.previewPromotion().token, "console")
        val old = service.previewRolloutRollback()
        files.write("servers/gamma.yml", "cleanup: {intervalSeconds: 900}\n")
        val normal = service.publish(service.preview().token, PLAYER)
        assertEquals(PLAYER, normal.actor)
        assertEquals(4L, normal.revision)
        assertEquals("rollout_no_rollback", failure { service.previewRolloutRollback() })
        assertEquals("stale_preview", failure { service.rollbackRollout(old.token, "console") })
        assertEquals(false, service.rolloutStatus()?.rollbackAvailable)
        assertTarget(service, "gamma", 4, 900)
        assertEquals("rollout_no_rollback", failure { files.service().previewRolloutRollback() })
    }

    @Test
    fun `failed writes never activate a start promotion or rollback or consume approval`() = workspace { files ->
        val service = files.activate()
        val publisher = files.publisher(service)
        files.candidate()
        val start = service.previewRollout(setOf("alpha"))
        files.unwritable {
            assertFailsWith<PublicationException> { service.startRollout(setOf("alpha"), start.token, "console") }
            assertNull(service.rolloutStatus())
            assertCurrent(service, "alpha", 1, publisher)
        }
        service.startRollout(setOf("alpha"), start.token, "console")
        assertTrue(service.report("alpha", SyncReport(2, publisher, SyncOutcome.APPLIED)))
        val promotion = service.previewPromotion()
        files.unwritable {
            assertFailsWith<PublicationException> { service.promoteRollout(promotion.token, "console") }
            assertEquals(RolloutStage.CANARY, service.rolloutStatus()?.stage)
            assertCurrent(service, "beta", 1, publisher)
        }
        service.promoteRollout(promotion.token, "console")
        val rollback = service.previewRolloutRollback()
        files.unwritable {
            assertFailsWith<PublicationException> { service.rollbackRollout(rollback.token, "console") }
            assertEquals(RolloutStage.PROMOTED, service.rolloutStatus()?.stage)
            assertTarget(service, "beta", 3, 702)
        }
        service.rollbackRollout(rollback.token, "console")
        assertTarget(files.service(), "beta", 4, 600)
    }

    @Test
    fun `format two legacy archive keeps publisher and exact existing targets and invalid pending is rejected`() = workspace { files ->
        val initial = files.activate()
        initial.publish(initial.preview().token)
        val publisher = files.publisher(initial)
        val encoded = SyncWire.json.parseToJsonElement(Files.readString(files.archive)).jsonObject
        val legacyRevisions = encoded.getValue("revisions").jsonArray.map { entry ->
            JsonObject(entry.jsonObject - setOf("targetRevisions", "actor", "rollout"))
        }
        val legacy = JsonObject((encoded - "rollout") + ("revisions" to JsonArray(legacyRevisions)))
        Files.writeString(files.archive, legacy.toString())
        val loaded = files.service(historyLimit = 1)
        assertEquals(publisher, files.publisher(loaded))
        assertCurrent(loaded, "beta", 2, publisher)
        files.candidate()
        loaded.startRollout(setOf("alpha"), loaded.previewRollout(setOf("alpha")).token, "console")
        assertCurrent(loaded, "beta", 2, publisher)

        val good = Files.readString(files.archive)
        for (corrupt in listOf(good.replace("\"intervalSeconds\":702", "\"intervalSeconds\":703"),
            good.replace("\"gamma\":2", "\"gamma\":1"),
            good.replace(publisher, OTHER_PUBLISHER),
            JsonObject(SyncWire.json.parseToJsonElement(good).jsonObject - "rollout").toString())) {
            Files.writeString(files.archive, corrupt)
            val exception = assertFailsWith<PublicationException> { files.service(historyLimit = 1) }
            assertNull(exception.cause)
            assertEquals(corrupt, Files.readString(files.archive))
        }
        Files.writeString(files.archive, good)
        val valid = files.service(historyLimit = 1)
        assertEquals(publisher, files.publisher(valid))
        assertCurrent(valid, "gamma", 2, publisher)
    }

    @Test
    fun `rollout audit is bounded and allows only approved actors and field names`() = workspace { files ->
        val service = files.activate()
        files.candidate()
        val secret = "private-${"x".repeat(1000)}"
        files.write("servers/alpha.yml", """
            cleanup: {intervalSeconds: 701, alertEnabled: true, cleanWhenNoPlayers: false}
            drop:
              enabled: true
              disabledWorlds: [someworld]
              protectEnchanted: true
              protectLore: true
              protectWrittenBook: true
              matchers: [sensitive-regex]
              maxDistance: 24
              typeRules: {'$secret': {enabled: false}}
            living: {enabled: true, maxDistance: 15, protectAllay: false, protectTamed: false}
        """.trimIndent())
        val preview = service.previewRollout(setOf("alpha"))
        val error = assertFailsWith<PublicationException> { service.startRollout(setOf("alpha"), preview.token, secret) }
        assertEquals("invalid_actor", error.reasonKey)
        assertFalse(secret in error.toString())
        val start = service.startRollout(setOf("alpha"), preview.token, PLAYER)
        assertEquals(12, start.changedFields.size)
        assertTrue(start.changedFields.all { it.matches(Regex("[A-Za-z]{1,25}\\.[A-Za-z]{1,40}")) })
        assertTrue("drop.typeRules" in start.changedFields)
        assertFalse(start.changedFields.any { "private" in it || "sensitive" in it })
        assertEquals(start.changedFields, files.service().rolloutStatus()?.changedFields)
        val persisted = SyncWire.json.parseToJsonElement(Files.readString(files.archive)).jsonObject["revisions"]!!.jsonArray
            .last().jsonObject["rollout"].toString()
        assertFalse("private" in persisted || "sensitive" in persisted)
    }

    private fun failure(block: () -> Unit): String? = assertFailsWith<PublicationException>(block = block).reasonKey

    private fun assertTarget(service: PublicationService, id: String, revision: Long, interval: Long) {
        val offer = service.offer(id, null)
        assertEquals(SyncOfferState.UPDATE, offer.state, id)
        assertEquals(revision, offer.revision, id)
        assertEquals(interval, offer.config?.cleanup?.intervalSeconds, id)
    }

    private fun assertCurrent(service: PublicationService, id: String, revision: Long, publisher: String) {
        val offer = service.offer(id, revision, publisher)
        assertEquals(SyncOfferState.CURRENT, offer.state, id)
        assertEquals(revision, offer.revision, id)
        assertNull(offer.config, id)
    }

    private fun workspace(block: (Fixture) -> Unit) {
        val directory = Files.createTempDirectory("eclean-rollout-test")
        try { block(Fixture(directory)) }
        finally { directory.toFile().deleteRecursively() }
    }

    private class Fixture(root: Path) {
        private val draft = root.resolve("draft")
        val archive: Path = root.resolve("publication.json")

        init {
            write("scope.yml", "mode: allowlist\nservers: [alpha, beta, gamma]\n")
            write("default.yml", """
                drop: {enabled: false}
                living: {enabled: false}
                chunkDensity: {enabled: false}
                trashcan: {enabled: false}
            """.trimIndent())
        }

        fun activate(historyLimit: Int = 20): PublicationService = service(historyLimit).also {
            it.publish(it.preview().token)
        }

        fun candidate() {
            write("servers/alpha.yml", "cleanup: {intervalSeconds: 701}\n")
            write("servers/beta.yml", "cleanup: {intervalSeconds: 702}\n")
        }

        fun service(historyLimit: Int = 20, ids: Set<String> = IDS): PublicationService =
            PublicationService(draft, archive, ids, historyLimit, Clock.fixed(Instant.EPOCH, ZoneOffset.UTC))

        fun publisher(service: PublicationService): String = assertNotNull(service.offer("alpha", null).publisherId)

        fun write(relative: String, content: String) {
            val destination = draft.resolve(relative)
            Files.createDirectories(destination.parent)
            Files.writeString(destination, content)
        }

        fun unwritable(block: () -> Unit) {
            val previous = Files.readString(archive)
            Files.delete(archive)
            Files.createDirectory(archive)
            try { block() }
            finally {
                Files.delete(archive)
                Files.writeString(archive, previous)
            }
        }
    }

    companion object {
        private val IDS = setOf("alpha", "beta", "gamma", "excluded")
        private const val PLAYER = "player:12345678-1234-1234-1234-123456789012"
        private const val OTHER_PUBLISHER = "00000000-0000-4000-8000-000000000000"
    }
}
