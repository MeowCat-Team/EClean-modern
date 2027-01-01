package org.meowcat.eclean.velocity

import org.junit.jupiter.api.io.TempDir
import org.meowcat.eclean.velocity.publication.PublicationService
import org.meowcat.eclean.velocity.transport.SyncHttpSettings
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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
        fun execute(action: ConfigAction) = admin.execute(action, english)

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
        assertTrue(published.single().endsWith("targets: lobby"))
        assertTrue(Files.isRegularFile(stateFile))
        assertTrue(execute(ConfigAction.History).any { it.startsWith("revision 1 ") })
        assertTrue(execute(ConfigAction.Status).any { it.startsWith("survival: excluded,") })
        assertFalse((published + execute(ConfigAction.History) + execute(ConfigAction.Status)).any { token in it })

        val zh = catalog.forLocale(Locale.SIMPLIFIED_CHINESE)
        val status = admin.execute(ConfigAction.Status, zh)
        assertTrue("EClean 后端拉取服务：已禁用" in status)
        assertTrue("当前版本：1" in status)
        assertTrue(status.any { it.startsWith("survival：未纳入发布") })
        assertEquals("当前版本：12345", zh("status.active", 12345))
        assertEquals(execute(ConfigAction.Status), admin.execute(ConfigAction.Status, catalog.forLocale(Locale.FRENCH)))
    }
}
