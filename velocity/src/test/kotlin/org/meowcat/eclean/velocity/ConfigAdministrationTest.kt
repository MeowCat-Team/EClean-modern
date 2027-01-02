package org.meowcat.eclean.velocity

import org.junit.jupiter.api.io.TempDir
import org.meowcat.eclean.sync.SyncOutcome
import org.meowcat.eclean.sync.SyncReport
import org.meowcat.eclean.velocity.ConfigAction.RolloutAction
import org.meowcat.eclean.velocity.publication.PublicationException
import org.meowcat.eclean.velocity.publication.PublicationService
import org.meowcat.eclean.velocity.transport.SyncHttpSettings
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ConfigAdministrationTest {
    @TempDir
    lateinit var syncDirectory: Path

    @Test
    fun `review and publication output retain the target boundary with HTTP disabled`() {
        val draft = Files.createDirectory(syncDirectory.resolve("draft"))
        val settingsFile = syncDirectory.resolve("settings.yml")
        Files.writeString(settingsFile, "enabled: false\nbackends: {lobby: LOBBY_TOKEN, survival: SURVIVAL_TOKEN}\n")
        Files.writeString(draft.resolve("scope.yml"), "mode: allowlist\nservers: [lobby]\n")
        val defaults = checkNotNull(javaClass.getResourceAsStream("/config-sync/draft/default.yml"))
        defaults.use { Files.copy(it, draft.resolve("default.yml")) }
        val settings = SyncHttpSettings.load(settingsFile) { error("Disabled settings must not request credentials") }
        val stateFile = syncDirectory.resolve("state.json")
        val admin = ConfigAdministration(PublicationService(draft, stateFile, settings.serverIds), settings)
        val catalog = AdminMessageCatalog()
        val english = catalog.forLocale(Locale.ENGLISH)
        fun execute(action: ConfigAction) = admin.execute(action, english, "console")

        val preflight = execute(ConfigAction.Status)
        assertTrue("EClean backend pull: disabled" in preflight)
        assertTrue("Active revision: none" in preflight)

        val preview = execute(ConfigAction.Preview)
        assertTrue("Targets: lobby" in preview)
        assertTrue("Excluded enrolled backends: survival" in preview)
        assertTrue(preview.any { it.startsWith("Managed sections: ") && "trashcan" in it })
        assertTrue(preview.any { it.trimStart().startsWith("lobby: added") })
        assertFalse(Files.exists(stateFile))

        val token = preview.last().substringAfter("/eclnetwork config publish ")
        assertTrue(Regex("[0-9a-f]{64}").matches(token))
        val published = execute(ConfigAction.Publish(token))
        assertTrue(published.single().startsWith("Published revision 1 "))
        assertTrue("operator: proxy console" in published.single())
        assertTrue(published.single().endsWith("targets: lobby"))
        assertTrue(Files.isRegularFile(stateFile))
        assertTrue(execute(ConfigAction.History).any { it.startsWith("revision 1 ") })
        assertTrue(execute(ConfigAction.Status).any { it.startsWith("survival: excluded,") })
        assertFalse((published + execute(ConfigAction.History) + execute(ConfigAction.Status)).any { token in it })

        val zh = catalog.forLocale(Locale.SIMPLIFIED_CHINESE)
        val status = admin.execute(ConfigAction.Status, zh, "console")
        assertTrue("EClean 后端拉取服务：已禁用" in status)
        assertTrue("当前版本：1" in status)
        assertTrue(status.any { it.startsWith("survival：未纳入发布") })
        assertEquals("当前版本：12345", zh("status.active", 12345))
        assertEquals(execute(ConfigAction.Status), admin.execute(ConfigAction.Status, catalog.forLocale(Locale.FRENCH), "console"))

        execute(ConfigAction.Publish(confirmation(execute(ConfigAction.Preview), "publish")))
        val rollback = execute(ConfigAction.PreviewRollback(1))
        val operator = "player:00000000-0000-4000-8000-000000000001"
        val rolledBack = admin.execute(ConfigAction.Rollback(1, confirmation(rollback, "rollback 1")), english, operator).single()
        assertTrue(rolledBack.startsWith("Published revision 3 "))
        assertTrue("rollback of 1; operator: player ${operator.substringAfter(':')}" in rolledBack)
    }

    @Test
    fun `rollout views separate target stages and expose only safe diagnostics and operator audit`() {
        val fixture = fixture("lobby", "survival", "events", "unused")
        val admin = fixture.admin
        val service = fixture.service
        val catalog = AdminMessageCatalog()
        val english = catalog.forLocale(Locale.ENGLISH)
        val zh = catalog.forLocale(Locale.SIMPLIFIED_CHINESE)
        val starter = "player:00000000-0000-4000-8000-000000000001"
        val promoter = "source:00000000-0000-4000-8000-000000000002"
        fun execute(action: ConfigAction, operator: String = "console") = admin.execute(action, english, operator)

        assertEquals(listOf("No EClean rollout has been started."), execute(RolloutAction.Status))
        execute(ConfigAction.Publish(confirmation(execute(ConfigAction.Preview), "publish")))
        val servers = Files.createDirectory(fixture.draft.resolve("servers"))
        val confidential = "private-matcher-value"
        for (id in listOf("lobby", "survival")) {
            Files.writeString(servers.resolve("$id.yml"), "cleanup: {intervalSeconds: 601}\ndrop: {matchers: ['$confidential']}\n")
        }

        val canaries = setOf("lobby")
        val preview = execute(RolloutAction.Preview(canaries))
        assertTrue("Updated in this stage: lobby" in preview)
        assertTrue("Not updated in this stage: events, survival" in preview)
        assertTrue("Excluded enrolled backends: unused" in preview)
        assertTrue(preview.any { it.startsWith("  survival: changed") && it.endsWith("frozen for promotion") })
        assertTrue(preview.any { "drop.matchers: (0 list entries) → (1 list entries)" in it })
        assertTrue(preview.none { confidential in it })
        val startupToken = confirmation(preview, "rollout start lobby")
        assertTrue(preview.dropLast(1).none { startupToken in it })
        val started = execute(RolloutAction.Start(canaries, startupToken), starter)
        assertTrue(started.first().startsWith("Published revision 2 "))
        assertTrue("operator: player ${starter.substringAfter(':')}" in started.first())
        assertTrue("rollout stage: canary (started at revision 2)" in started.first())
        assertTrue(started.first().endsWith("targets: lobby"))
        assertTrue("  cleanup.intervalSeconds" in started)

        val waiting = execute(RolloutAction.Status)
        assertTrue(waiting.any { it.startsWith("lobby: waiting, target 2, applied none") })
        assertTrue(waiting.any { it.startsWith("survival: not updated in this stage, target 1, applied none") })
        assertTrue("Canaries still blocking promotion: lobby" in waiting)
        assertTrue("  cleanup.intervalSeconds" in waiting)

        val publisher = assertNotNull(service.offer("lobby", null).publisherId)
        val secretCode = "untrusted-backend-value"
        assertTrue(service.report("lobby", SyncReport(2, publisher, SyncOutcome.REJECTED, secretCode)))
        val rejected = execute(RolloutAction.Status)
        assertTrue(rejected.any { it.startsWith("lobby: rejected, target 2, applied none") && it.endsWith("[rejected]") })
        assertTrue(rejected.none { secretCode in it })
        val blockedToken = confirmation(execute(RolloutAction.PreviewPromotion), "rollout promote")
        val blocked = assertFailsWith<PublicationException> { execute(RolloutAction.Promote(blockedToken), promoter) }
        assertEquals("rollout_not_ready", blocked.reasonKey)
        assertTrue("所有灰度后端" in zh("rejection.${blocked.reasonKey}"))

        assertTrue(service.report("lobby", SyncReport(2, publisher, SyncOutcome.APPLIED)))
        assertTrue("Canaries still blocking promotion: none" in execute(RolloutAction.Status))
        val promotion = execute(RolloutAction.PreviewPromotion)
        assertTrue("Updated in this stage: survival" in promotion)
        val promotionToken = confirmation(promotion, "rollout promote")
        val promoted = execute(RolloutAction.Promote(promotionToken), promoter)
        assertTrue(promoted.first().startsWith("Published revision 3 "))
        assertTrue(promoted.first().endsWith("targets: survival"))

        val current = execute(RolloutAction.Status)
        assertTrue("Rollout stage: promoted, revision 3, operator: proxy command source ${promoter.substringAfter(':')}" in current)
        assertTrue("Canary started at revision 2 by player ${starter.substringAfter(':')}" in current)
        assertTrue(current.any { it.startsWith("lobby: applied, target 2, applied 2") })
        assertTrue(current.any { it.startsWith("survival: waiting, target 3, applied none") })
        val chineseStatus = admin.execute(RolloutAction.Status, zh, "console")
        assertTrue(chineseStatus.any { it.startsWith("灰度阶段：已扩大发布，版本 3，操作者：代理命令来源") })
        assertTrue(chineseStatus.any { it.startsWith("lobby：应用成功，目标版本 2") })
        assertTrue("<服务器1,服务器2>" in zh("command.usage-rollout"))

        val rollback = execute(RolloutAction.PreviewRollback)
        assertTrue("Updated in this stage: lobby, survival" in rollback)
        val rollbackToken = confirmation(rollback, "rollout rollback")
        val rolledBack = execute(RolloutAction.Rollback(rollbackToken))
        assertTrue(rolledBack.first().startsWith("Published revision 4 "))
        assertTrue("rollout stage: rolled back" in rolledBack.first())
        val terminal = execute(RolloutAction.Status)
        assertTrue("Rollout rollback is not available." in terminal)
        assertTrue(terminal.any { it.startsWith("lobby: waiting, target 4, applied 2") })

        val restartToken = confirmation(execute(RolloutAction.Preview(canaries)), "rollout start lobby")
        execute(RolloutAction.Start(canaries, restartToken), starter)
        val abortPreview = execute(RolloutAction.PreviewRollback)
        assertTrue(abortPreview.first().startsWith("Rollout preview: aborted"))
        assertTrue("Updated in this stage: lobby" in abortPreview)
        val abortToken = confirmation(abortPreview, "rollout rollback")
        val aborted = execute(RolloutAction.Rollback(abortToken))
        assertTrue(aborted.first().startsWith("Published revision 6 "))
        assertTrue("Rollout stage: aborted, revision 6, operator: proxy console" in execute(RolloutAction.Status))

        val history = execute(ConfigAction.History)
        assertTrue(history.any { it.startsWith("revision 4 ") && "operator: proxy console" in it })
        assertTrue(history.any { it.startsWith("revision 3 ") && promoter.substringAfter(':') in it })
        assertTrue(history.any { it.startsWith("revision 2 ") && starter.substringAfter(':') in it })
        assertTrue(history.none { it == "Changed fields (redacted):" })
        val historicalRevision = execute(ConfigAction.HistoryRevision(3))
        assertTrue(historicalRevision.first().startsWith("revision 3 at "))
        assertTrue(promoter.substringAfter(':') in historicalRevision.first())
        assertTrue(historicalRevision.first().endsWith("targets: survival"))
        assertTrue("Changed fields (redacted):" in historicalRevision)
        assertTrue("  cleanup.intervalSeconds" in historicalRevision)
        assertEquals(listOf("Revision 20 is not in the retained EClean publication history."), execute(ConfigAction.HistoryRevision(20)))
        assertEquals(listOf("保留的 EClean 发布历史中没有版本 20。"), admin.execute(ConfigAction.HistoryRevision(20), zh, "console"))

        val secrets = listOf(confidential, secretCode, startupToken, blockedToken, promotionToken, rollbackToken, restartToken, abortToken)
        for (line in started + waiting + rejected + promoted + current + rolledBack + terminal + aborted + history + historicalRevision) {
            assertTrue(secrets.none { it in line })
        }
    }

    @Test
    fun `rollout preview has one aggregate detail budget across canaries and frozen changes`() {
        val ids = (1..8).map { "server-$it" }.toTypedArray()
        val fixture = fixture(*ids)
        val english = AdminMessageCatalog().forLocale(Locale.ENGLISH)
        fun execute(action: ConfigAction) = fixture.admin.execute(action, english, "console")
        execute(ConfigAction.Publish(confirmation(execute(ConfigAction.Preview), "publish")))
        val defaults = fixture.draft.resolve("default.yml")
        Files.writeString(defaults, Files.readString(defaults).replace("enabled: false", "enabled: true") +
            "\ncleanup: {intervalSeconds: 601, alertEnabled: true, alertEntityThreshold: 123}\n")

        val preview = execute(RolloutAction.Preview(setOf("server-1")))
        assertEquals(40, preview.count { it.startsWith("    ") })
        assertTrue(preview.any { it.endsWith("additional preview lines were omitted.") })
        assertTrue(preview.any { it.startsWith("  server-8: changed") && it.endsWith("frozen for promotion") })
        confirmation(preview, "rollout start server-1")
    }

    private fun confirmation(lines: List<String>, command: String): String {
        val token = lines.last().substringAfter("/eclnetwork config $command ")
        assertTrue(Regex("[0-9a-f]{64}").matches(token))
        return token
    }

    private data class Fixture(val draft: Path, val service: PublicationService, val admin: ConfigAdministration)

    private fun fixture(vararg ids: String): Fixture {
        val draft = Files.createDirectory(syncDirectory.resolve("draft"))
        val settingsFile = syncDirectory.resolve("settings.yml")
        val tokens = ids.mapIndexed { index, id -> "$id: TEST_TOKEN_$index" }.joinToString(", ")
        Files.writeString(settingsFile, "enabled: false\nbackends: {$tokens}\n")
        Files.writeString(draft.resolve("scope.yml"), "mode: allowlist\nservers: [${ids.filterNot { it == "unused" }.joinToString(", ")}]\n")
        checkNotNull(javaClass.getResourceAsStream("/config-sync/draft/default.yml")).use { Files.copy(it, draft.resolve("default.yml")) }
        val settings = SyncHttpSettings.load(settingsFile) { error("Disabled settings must not request credentials") }
        val service = PublicationService(draft, syncDirectory.resolve("state.json"), settings.serverIds)
        return Fixture(draft, service, ConfigAdministration(service, settings))
    }
}
