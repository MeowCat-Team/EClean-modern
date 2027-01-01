package command

import java.nio.file.Files
import net.kyori.adventure.text.Component
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.meowcat.eclean.command.ConfigCommandHandler
import org.meowcat.eclean.common.api.CommonCommandSender
import org.meowcat.eclean.config.ConfigLoader
import org.meowcat.eclean.config.ConfigurationManager
import org.meowcat.eclean.config.model.ConfigProfile
import org.meowcat.eclean.lang.LanguageManager

class ConfigCommandHandlerTest {
    private class Sender(private val allowed: Boolean) : CommonCommandSender {
        override val name = "tester"
        override fun hasPermission(node: String) = allowed && node == "eclean.command.config"
        override fun sendMessage(component: Component) = Unit
    }

    @Test fun `permission and profile selection are handled without a loader API`() {
        val directory = Files.createTempDirectory("eclean-config-command")
        val configuration = ConfigurationManager(
            ConfigLoader(directory = { directory.toFile() }), LanguageManager(directory),
            activate = {}, deactivate = {}, onLoadFailure = { throw it },
        )
        val feedback = mutableListOf<String>()
        val reloads = mutableListOf<ConfigProfile>()
        val handler = ConfigCommandHandler(
            configuration = configuration,
            worldExists = { it == "world" },
            normalPath = { "normal-path" }, devPath = { "dev-path" },
            inspect = {}, reload = reloads::add,
            feedback = { key, _ -> feedback += key },
        )
        handler.handle(Sender(false), arrayOf("config", "profile", "dev"))
        assertEquals(listOf("command.no_permission"), feedback)
        assertTrue(reloads.isEmpty())
        feedback.clear()
        handler.handle(Sender(true), arrayOf("config", "profile", "dev"))
        assertEquals(listOf(ConfigProfile.DEV), reloads)
        handler.handle(Sender(true), arrayOf("config", "effective", "missing"))
        assertEquals("command.invalid.world", feedback.single())
    }

    @Test fun `effective configuration sends prose keys separately from literal paths`() {
        val directory = Files.createTempDirectory("eclean-effective-command")
        val configuration = ConfigurationManager(
            ConfigLoader(directory = { directory.toFile() }), LanguageManager(directory),
            activate = {}, deactivate = {}, onLoadFailure = { throw it },
        )
        val feedback = mutableListOf<Pair<String, List<Pair<String, Any>>>>()
        val handler = ConfigCommandHandler(
            configuration = configuration, worldExists = { true }, normalPath = { "" }, devPath = { "" },
            inspect = {}, reload = {}, feedback = { key, args -> feedback += key to args },
        )
        handler.handle(Sender(true), arrayOf("config", "effective", "world:id"))
        assertTrue("command.config.source.enabled" to listOf(
            "field" to "enabled", "override" to "perWorld.worlds.world:id.enabled",
        ) in feedback)
        assertTrue("command.config.source.update" to listOf("field" to "update.enabled") in feedback)
        assertTrue("command.config.source.type_rules" to listOf("field" to "typeRules") in feedback)
        assertTrue("command.config.source" to listOf("field" to "intervalSeconds", "source" to "cleanup.intervalSeconds") in feedback)
    }
}
