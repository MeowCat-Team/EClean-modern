package lang

import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import org.junit.jupiter.api.io.TempDir
import org.meowcat.eclean.config.ConfigBundle
import org.meowcat.eclean.config.ConfigValidator
import org.meowcat.eclean.config.configurationDetail
import org.meowcat.eclean.config.model.DropConfig
import org.meowcat.eclean.lang.LanguageManager

class RecipientLocaleTest {
    @TempDir lateinit var directory: Path
    private val key = "menu.trashcan.title"

    @Test fun `players use their locale simultaneously while console and unknown locales use server default`() {
        val manager = LanguageManager(directory)
        manager.load("EN-US")
        val server = manager[key]
        assertEquals("en_us", manager.currentLanguage)
        assertEquals(manager.bundledSnapshot("fr_fr").templates[key], manager.getFor("fr-CA", key))
        assertEquals(manager.bundledSnapshot("es_es").templates[key], manager.getFor("es_MX", key))
        assertEquals(manager.bundledSnapshot("zh_tw").templates[key], manager.getFor("zh-Hant-HK", key))
        assertEquals(manager.bundledSnapshot("zh_tw").templates[key], manager.getFor("zh_hk", key))
        assertEquals(manager.bundledSnapshot("zh_cn").templates[key], manager.getFor("zh-hans-sg", key))
        assertNotEquals(server, manager.getFor("ja_jp", key))
        assertEquals(server, manager.getFor("it_it", key))
        assertEquals(server, manager.getFor("../zh_cn", key))
        assertEquals(server, manager.getFor(null, key))
        assertEquals(listOf("en_us.yml"), Files.list(directory.resolve("lang")).use { it.map(Path::getFileName).map(Path::toString).toList() })
    }

    @Test fun `optional custom packs override only their locale and publication is atomic`() {
        val lang = Files.createDirectories(directory.resolve("lang"))
        Files.writeString(lang.resolve("fr-FR.yml"), "$key: 'Corbeille personnalisée'\n")
        Files.writeString(lang.resolve("fr_ca.yml"), "command.no_permission: 'Refus propre au Québec'\n")
        Files.writeString(lang.resolve("it_it.yml"), "$key: 'Cestino personalizzato'\n")
        val manager = LanguageManager(directory)
        manager.load("en_us")
        assertEquals("Corbeille personnalisée", manager.getFor("fr_ca", key))
        assertEquals("Refus propre au Québec", manager.getFor("fr_ca", "command.no_permission"))
        assertEquals("Cestino personalizzato", manager.getFor("it_it", key))
        assertEquals(manager["command.no_permission"], manager.getFor("it_it", "command.no_permission"))
        Files.writeString(lang.resolve("fr-FR.yml"), "$key: 'Nouvelle corbeille'\n")
        val candidate = manager.prepare("en_us", persistMissing = false)
        assertEquals("Corbeille personnalisée", manager.getFor("fr_fr", key))
        manager.publish(candidate)
        assertEquals("Nouvelle corbeille", manager.getFor("fr_fr", key))
        assertFalse(Files.exists(lang.resolve("zh_cn.yml")))
    }

    @Test fun `malformed optional packs and invalid placeholders fall back without replacing files`() {
        val lang = Files.createDirectories(directory.resolve("lang"))
        val russian = "broken: ["
        Files.writeString(lang.resolve("ru_ru.yml"), russian)
        Files.writeString(lang.resolve("de_de.yml"), "menu.stats.title: 'invalid'\ncleanup.countdown.5: 'In 5 Sekunden'\n")
        val warnings = mutableListOf<String>()
        val manager = LanguageManager(directory, logger = warnings::add)
        manager.load("en_us")
        assertEquals(manager.bundledSnapshot("ru_ru").templates[key], manager.getFor("ru_ru", key))
        assertTrue(manager.getFor("de_de", "menu.stats.title", "world" to "overworld").contains("overworld"))
        assertTrue(manager.hasAnyTranslation("cleanup.countdown.5"))
        assertFalse(manager.hasAnyTranslation("cleanup.countdown.4"))
        assertTrue(warnings.any { "ru_ru" in it })
        assertTrue(warnings.any { "placeholder mismatch" in it })
        assertEquals(russian, Files.readString(lang.resolve("ru_ru.yml")))
        assertFailsWith<IllegalArgumentException> { manager.load("ru_ru") }
        assertEquals("en_us", manager.currentLanguage)
    }

    @Test fun `configuration reasons are localized without interpreting raw technical detail as markup`() {
        val manager = LanguageManager(directory)
        manager.load("en_us")
        val failure = assertFailsWith<IllegalArgumentException> {
            ConfigValidator.validate(ConfigBundle(drop = DropConfig(maxDistance = -5.0)))
        }
        assertTrue(configurationDetail("zh_cn", failure, manager).contains("有限的非负距离"))
        assertEquals("drop.maxDistance must be a finite, non-negative distance.", configurationDetail(null, failure, manager))
        val markup = IllegalStateException("<red>{reason}</red>")
        assertEquals(markup.message, configurationDetail("fr_fr", markup, manager))
    }
}
