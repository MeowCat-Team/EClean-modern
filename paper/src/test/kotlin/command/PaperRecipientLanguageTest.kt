package command

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import org.bukkit.Bukkit
import org.bukkit.Material
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.meowcat.eclean.command.Commands
import org.meowcat.eclean.command.PaperMessageProvider
import org.meowcat.eclean.command.toCommon
import org.meowcat.eclean.lang.MLang
import org.meowcat.eclean.ui.menuText
import org.meowcat.eclean.util.miniMessage
import org.mockbukkit.mockbukkit.entity.PlayerMock
import plugin
import resetConfig
import server
import setupMockBukkit
import java.util.Locale
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PaperRecipientLanguageTest {
    @BeforeEach fun setup() {
        setupMockBukkit()
        resetConfig()
    }

    private fun player(locale: Locale): PlayerMock = server.addPlayer().also { it.setLocale(locale) }
    private fun plain(component: Component): String = PlainTextComponentSerializer.plainText().serialize(component)
    private fun plain(text: String): String = plain(miniMessage.deserialize(text))
    @Test fun `same denied Paper command uses each player's language`() {
        val english = player(Locale.US)
        val chinese = player(Locale.SIMPLIFIED_CHINESE)
        val command = server.getPluginCommand("eclean")!!

        for (sender in listOf(english, chinese)) {
            assertTrue(Commands.onCommand(sender, command, "eclean", arrayOf("reload")))
        }
        val englishText = plain(assertNotNull(english.nextComponentMessage()))
        val chineseText = plain(assertNotNull(chinese.nextComponentMessage()))
        assertEquals(plain(MLang.getFor("en-US", "command.no_permission")), englishText)
        assertEquals(plain(MLang.getFor("zh-CN", "command.no_permission")), chineseText)
        assertNotEquals(englishText, chineseText)
    }

    @Test fun `broadcast renders on player owner thread and console gets server language`() {
        val english = player(Locale.US)
        val chinese = player(Locale.SIMPLIFIED_CHINESE)
        val locales = mutableListOf<String?>()
        val sender = plugin.services.commonPlatform.messageSender
        CompletableFuture.runAsync {
            sender.broadcastLocalized { locale ->
                if (locale != null) assertTrue(Bukkit.isPrimaryThread(), "Player render must run on the owner thread")
                synchronized(locales) { locales += locale }
                miniMessage.deserialize(MLang.getFor(locale, "cleanup.countdown.10"))
            }
        }.get(5, TimeUnit.SECONDS)
        assertNull(english.nextComponentMessage())
        assertNull(chinese.nextComponentMessage())
        server.scheduler.performTicks(2)

        val englishText = plain(assertNotNull(english.nextComponentMessage()))
        val chineseText = plain(assertNotNull(chinese.nextComponentMessage()))
        assertEquals(plain(MLang.getFor("en-US", "cleanup.countdown.10")), englishText)
        assertEquals(plain(MLang.getFor("zh-CN", "cleanup.countdown.10")), chineseText)
        assertNotEquals(englishText, chineseText)
        assertEquals(plain(MLang["cleanup.countdown.10"]), plain(assertNotNull(server.consoleSender.nextComponentMessage())))
        assertEquals(1, locales.count { it == null })
    }

    @Test fun `async command completion keeps its captured locale even after client settings change`() {
        val player = player(Locale.US)
        val sender = player.toCommon()
        val provider = PaperMessageProvider(sender.locale)
        player.setLocale(Locale.SIMPLIFIED_CHINESE)
        val current = player.toCommon()
        assertEquals("en-US", sender.locale)
        assertEquals("zh-CN", current.locale)
        assertEquals("zh-CN", plugin.services.playerSnapshots.locale(player.uniqueId))
        assertNull(server.consoleSender.toCommon().locale)

        CompletableFuture.runAsync {
            sender.sendMessage(miniMessage.deserialize(provider.get("command.reload_done")))
        }.get(5, TimeUnit.SECONDS)
        assertNull(player.nextComponentMessage())
        server.scheduler.performTicks(2)
        assertEquals(plain(MLang.getFor("en-US", "command.reload_done")), plain(assertNotNull(player.nextComponentMessage())))
    }

    @Test fun `trashcan inventories render separate action names and page lore`() {
        val english = player(Locale.US)
        val chinese = player(Locale.SIMPLIFIED_CHINESE)
        try {
            for (sender in listOf(english, chinese)) {
                sender.addAttachment(plugin).setPermission("eclean.trash.open", true)
                plugin.services.trashcanManager.open(sender)
            }
            fun button(sender: PlayerMock, slot: Int) = assertNotNull(sender.openInventory.topInventory.getItem(slot))
            val englishSearch = button(english, 51)
            val chineseSearch = button(chinese, 51)
            assertEquals(Material.COMPASS, englishSearch.type)
            assertEquals(plain(menuText(MLang.getFor("en-US", "menu.trashcan.search.name"))), plain(englishSearch.itemMeta.displayName()!!))
            assertEquals(plain(menuText(MLang.getFor("zh-CN", "menu.trashcan.search.name"))), plain(chineseSearch.itemMeta.displayName()!!))
            assertNotEquals(englishSearch.itemMeta.displayName(), chineseSearch.itemMeta.displayName())
            assertNotEquals(button(english, 45).itemMeta.lore(), button(chinese, 45).itemMeta.lore())
        } finally {
            english.closeInventory()
            chinese.closeInventory()
        }
    }
}
