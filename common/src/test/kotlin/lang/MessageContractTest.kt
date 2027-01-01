package lang

import java.nio.file.Files
import kotlin.test.*
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import org.meowcat.eclean.lang.LanguageManager
import org.meowcat.eclean.util.*

class MessageContractTest {
    private val parameters = Regex("\\{([A-Za-z0-9_]+)\\}")
    private val retiredChatSearchKeys = listOf("prompt", "timeout", "cancelled", "reset", "lore")
        .map { "menu.trashcan.search.$it" }.toSet()

    @Test fun `bundled translations have identical parameter contracts and render without unresolved tokens`() {
        val manager = LanguageManager(java.nio.file.Path.of("."))
        val en = manager.bundledSnapshot("en_us").templates
        for (locale in LanguageManager.BUNDLED_LOCALES) {
            val translations = manager.bundledSnapshot(locale).templates
            for ((key, source) in en) {
                fun tokens(text: String) = parameters.findAll(text).groupingBy { it.groupValues[1] }.eachCount()
                val expected = tokens(source)
                val template = translations.getValue(key)
                assertEquals(expected, tokens(template), "$locale: $key")
                val rendered = template.placeholder(expected.keys.associateWith { "<click:run_command:/op attacker>test</click>" })
                assertFalse(parameters.containsMatchIn(rendered), "$locale: $key")
                fun inspect(node: net.kyori.adventure.text.Component) {
                    assertNull(node.clickEvent(), "Injected action in $locale: $key")
                    node.children().forEach(::inspect)
                }
                inspect(miniMessage.deserialize(rendered))
            }
        }
    }

    @Test fun `substitution is single pass and markup requires explicit trusted wrapper`() {
        val template = "<green>{a} {b}</green>"
        val value = template.placeholder("a" to "{b}", "b" to "<red>untrusted</red>")
        val plain = PlainTextComponentSerializer.plainText().serialize(miniMessage.deserialize(value))
        assertEquals("{b} <red>untrusted</red>", plain)
        assertEquals("<green><red>trusted</red> x</green>", template.placeholder("a" to RichText("<red>trusted</red>"), "b" to "x"))
    }

    @Test fun `quotes in command and hover text cannot create extra MiniMessage events`() {
        val command = "/eclean entity COW world' weird"
        val linked = miniMessage.deserialize(commandLink("<white>Cow</white>", command, "<gray>View 'world'</gray>"))
        assertEquals(command, linked.clickEvent()?.value())
        assertEquals("Cow", PlainTextComponentSerializer.plainText().serialize(linked))
    }

    @Test fun `read only language validation does not create files or publish state`() {
        val dir = Files.createTempDirectory("eclean-language-inspect")
        val manager = LanguageManager(dir)
        manager.prepare("en_us", persistMissing = false)
        assertFalse(Files.exists(dir.resolve("lang")))
        assertEquals("zh_cn", manager.currentLanguage)
    }

    @Test fun `old custom placeholder contracts fall back per key without discarding custom translations`() {
        val dir = Files.createTempDirectory("eclean-language-contract")
        Files.createDirectories(dir.resolve("lang"))
        Files.writeString(dir.resolve("lang/en_us.yml"), "command.invalid.entity_type: 'invalid'\ncommand.no_permission: 'custom denial'\n")
        val warnings = mutableListOf<String>()
        val manager = LanguageManager(dir, logger = { warnings += it })
        manager.load("en_us")
        assertEquals("custom denial", manager["command.no_permission"])
        assertTrue(manager["command.invalid.entity_type", "type" to "bad"].contains("bad"))
        assertEquals(1, warnings.size)
    }

    @Test fun `old default menu and countdown wording upgrade while custom messages remain intact`() {
        val dir = Files.createTempDirectory("eclean-default-message-upgrade")
        Files.createDirectories(dir.resolve("lang"))
        val custom = "<aqua>Our server starts cleanup soon</aqua>"
        Files.writeString(dir.resolve("lang/en_us.yml"),
            "menu.trashcan.title: '<gold>Shared trash · Entries expire · Lost on restart</gold>'\n" +
            "cleanup.countdown.0: '<white>Cleaning in progress</white>'\n" +
            "cleanup.countdown.10: '$custom'\n")
        val manager = LanguageManager(dir)
        manager.load("en_us")
        val bundled = manager.bundledSnapshot("en_us").templates
        assertEquals(bundled["menu.trashcan.title"], manager["menu.trashcan.title"])
        assertEquals(bundled["cleanup.countdown.0"], manager["cleanup.countdown.0"])
        assertEquals(custom, manager["cleanup.countdown.10"])
    }

    @Test fun `previous defaults in both languages upgrade on reload without rewriting custom language files`() {
        for (language in listOf("zh_cn", "en_us")) {
            val dir = Files.createTempDirectory("eclean-$language-wording-upgrade")
            Files.createDirectories(dir.resolve("lang"))
            val previous = javaClass.getResourceAsStream("/lang/previous/$language.yml")!!
                .bufferedReader(Charsets.UTF_8).use { it.readText() }
            val custom = "<green>Custom reload notice</green>"
            val target = dir.resolve("lang/$language.yml")
            val defaults = org.yaml.snakeyaml.Yaml().load<Map<String, String>>(previous)
            Files.writeString(target, org.yaml.snakeyaml.Yaml().dump(defaults + ("command.reload_done" to custom)))
            val original = Files.readString(target)
            val manager = LanguageManager(dir)
            manager.load(language)
            val bundled = manager.bundledSnapshot(language).templates
            assertTrue(defaults.isNotEmpty())
            defaults.keys.filter { it != "command.reload_done" }.forEach { key ->
                // Retired chat-search keys are deliberately no longer bundled; users' old files are left intact.
                val expected = if (key in retiredChatSearchKeys) defaults.getValue(key) else bundled.getValue(key)
                assertEquals(expected, manager[key], "$language: $key")
            }
            assertEquals(bundled.getValue("menu.trashcan.search.dialog.hint"), manager["menu.trashcan.search.dialog.hint"])
            assertEquals(custom, manager["command.reload_done"])
            assertEquals(original, Files.readString(target))
            manager.reload(language)
            assertEquals(bundled["command.config.semantics"], manager["command.config.semantics"])
            assertEquals(custom, manager["command.reload_done"])
        }
    }

    @Test fun `localized command help advertises the same commands arguments and switches`() {
        val manager = LanguageManager(java.nio.file.Path.of("."))
        val en = manager.bundledSnapshot("en_us").templates
        val commands = Regex("<green>(/eclean.*?)</green>")
        val arguments = Regex("\\[([^]]+)]|<([^>]+)>")
        val switches = Regex("--[a-z]+(?:-[a-z]+)*")
        fun commandSignatures(template: String): List<String> = commands.findAll(template).map { command ->
            arguments.replace(command.groupValues[1]) { argument ->
                val value = argument.groupValues[1]
                when {
                    value == "open" || '|' in value || value.startsWith("--") -> argument.value
                    argument.value.startsWith("[") -> "[argument]"
                    else -> "<argument>"
                }
            }
        }.toList()
        for (locale in LanguageManager.BUNDLED_LOCALES) {
            val translations = manager.bundledSnapshot(locale).templates
            en.filterKeys { it.startsWith("command.usage.") }.forEach { (key, source) ->
                val text = translations.getValue(key)
                assertTrue(commandSignatures(source).isNotEmpty(), key)
                assertEquals(commandSignatures(source), commandSignatures(text), "$locale: $key")
                assertEquals(switches.findAll(source).map { it.value }.toSet(),
                    switches.findAll(text).map { it.value }.toSet(), "$locale: $key")
            }
        }
    }

}
