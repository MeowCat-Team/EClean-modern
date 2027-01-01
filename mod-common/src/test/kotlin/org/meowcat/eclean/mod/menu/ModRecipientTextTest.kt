package org.meowcat.eclean.mod.menu

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.TextComponent
import net.kyori.adventure.text.TranslatableComponent
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import org.junit.jupiter.api.io.TempDir
import org.meowcat.eclean.lang.LanguageManager
import org.meowcat.eclean.lang.LanguageSnapshot
import org.meowcat.eclean.mod.ModMessageProvider
import org.meowcat.eclean.util.RichText
import org.meowcat.eclean.util.miniMessage
import java.nio.file.Path
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class ModRecipientTextTest {
    @TempDir lateinit var directory: Path

    @Test
    fun `command providers use their captured locales even in deferred replies`() {
        val key = "command.invalid.world"
        val language = LanguageManager(directory).apply {
            publish(LanguageSnapshot("zh_cn", mapOf(key to "世界 {world}"), mapOf("en_us" to mapOf(key to "World {world}"))))
        }
        val english = ModMessageProvider(language, "en_us")
        val chinese = ModMessageProvider(language, "zh_cn")
        val console = ModMessageProvider(language, null)
        val a = CompletableFuture.supplyAsync { english.get(key, "world" to "minecraft:nether") }
        val b = CompletableFuture.supplyAsync { chinese.get(key, "world" to "minecraft:overworld") }

        assertEquals("世界 minecraft:the_end", console.get(key, "world" to "minecraft:the_end"))
        assertEquals("World minecraft:nether", a.get(5, TimeUnit.SECONDS))
        assertEquals("世界 minecraft:overworld", b.get(5, TimeUnit.SECONDS))
    }

    @Test
    fun `trash labels are independent for viewers and escape raw placeholders`() {
        val title = "menu.trashcan.search.dialog.title"
        val active = "menu.trashcan.search.dialog.active"
        val language = LanguageManager(directory).apply {
            publish(LanguageSnapshot("zh_cn", mapOf(title to "物品搜索", active to "筛选 {query}"),
                mapOf("en_us" to mapOf(title to "Item Search", active to "Filter {query}"))))
        }
        val english = ModMenuText(language, "en_us")
        val chinese = ModMenuText(language, "zh_cn")
        assertEquals("Item Search", english[title])
        assertEquals("物品搜索", chinese[title])
        val components = miniMessage.deserialize(english[active, "query" to "<red>literal"])
        assertEquals("Filter <red>literal", PlainTextComponentSerializer.plainText().serialize(components))
    }

    @Test
    fun `known entities and items keep vanilla translations with raw registry identifiers`() {
        NativeItemTestBootstrap.initialize()
        val provider = ModMessageProvider(LanguageManager(directory), "en_us")
        assertNativeTranslation(provider.entityName("minecraft:zombie"), "entity.minecraft.zombie", "minecraft:zombie")
        assertNativeTranslation(provider.itemName("minecraft:diamond"), "item.minecraft.diamond", "minecraft:diamond")
        assertEquals("<red>unknown", provider.entityName("<red>unknown"))
    }

    private fun assertNativeTranslation(value: Any, key: String, id: String) {
        val rendered = miniMessage.deserialize(assertIs<RichText>(value).markup)
        fun descendants(component: Component): Sequence<Component> =
            sequenceOf(component) + component.children().asSequence().flatMap(::descendants)
        assertEquals(key, descendants(rendered).filterIsInstance<TranslatableComponent>().single().key())
        assertEquals(" ($id)", descendants(rendered).filterIsInstance<TextComponent>().joinToString("") { it.content() })
    }
}
