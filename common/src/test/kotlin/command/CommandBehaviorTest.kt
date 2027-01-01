package command

import java.nio.file.Path
import java.util.concurrent.CompletableFuture
import kotlin.test.*
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.event.HoverEvent
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import org.meowcat.eclean.command.*
import org.meowcat.eclean.common.api.*
import org.meowcat.eclean.feature.cleanup.CleanupCommandService
import org.meowcat.eclean.feature.cleanup.CleanupContext
import org.meowcat.eclean.feature.cleanup.CleanupHistoryService
import org.meowcat.eclean.feature.cleanup.CleanupRecord
import org.meowcat.eclean.feature.stats.*
import org.meowcat.eclean.feature.trashcan.*
import org.meowcat.eclean.lang.LanguageManager
import org.meowcat.eclean.platform.execution.ChunkRef
import org.meowcat.eclean.util.placeholder

class CommandBehaviorTest {
    private val language = LanguageManager(Path.of("."), bundledLanguages = listOf("en_us", "zh_cn"))
    private fun provider(locale: String): MessageProvider {
        val templates = language.bundledSnapshot(locale).templates
        return object : MessageProvider {
            override fun get(key: String, vararg args: Pair<String, Any>) = templates.getValue(key).placeholder(*args)
        }
    }
    private val messages = provider("en_us")

    private fun components(component: Component): Sequence<Component> = sequence {
        yield(component)
        component.children().forEach { yieldAll(components(it)) }
    }

    private class Player : CommonPlayer {
        override val name = "tester"
        override val uniqueId = "test"
        override val worldName = "world"
        override val location = CommonLocation(worldName, 0.0, 64.0, 0.0)
        var permissions: Set<String>? = null
        val messages = mutableListOf<String>()
        val components = mutableListOf<Component>()
        override fun hasPermission(node: String) = permissions?.contains(node) ?: true
        override fun sendMessage(component: Component) {
            components += component
            messages += PlainTextComponentSerializer.plainText().serialize(component)
        }
    }
    private class Worlds : WorldAccess, WorldStatsProvider {
        var queried: String? = null
        var allStats = emptyList<Pair<String, WorldStatsResult>>()
        var chunkTotals = emptyList<ChunkTotal>()
        var chunkEntities = emptyList<EntityLocationDetail>()
        override fun worldNames() = listOf("world", "123")
        override fun worldExists(worldName: String) = worldName in worldNames()
        override fun getLoadedChunkRefs(worldName: String) = emptyList<ChunkRef>()
        override fun getChunk(worldName: String, ref: ChunkRef): CommonChunk? = null
        override fun collectWorldStats(worldName: String, onComplete: (WorldStatsResult?) -> Unit) {
            queried = worldName; onComplete(null)
        }
        override fun collectAllWorldStats(onComplete: (List<Pair<String, WorldStatsResult>>?) -> Unit) = onComplete(allStats)
        override fun collectChunkTotals(worldName: String?, onComplete: (List<ChunkTotal>?) -> Unit) { queried = worldName; onComplete(chunkTotals) }
        override fun collectEntityStats(worldName: String, type: String, minCount: Int, onComplete: (List<ChunkEntityCount>?) -> Unit) { queried = worldName; onComplete(emptyList()) }
        override fun collectChunkEntities(worldName: String, type: String, chunkX: Int, chunkZ: Int, onComplete: (List<EntityLocationDetail>?) -> Unit) = onComplete(chunkEntities)
        override fun isValidEntityType(type: String) = type == "COW"
    }
    private class Cleanup : CleanupCommandService {
        val calls = mutableListOf<String>()
        override fun worldExists(world: String) = world == "world"
        override fun cleanAll(sender: CommonCommandSender, dryRun: Boolean) { calls += "all/*/$dryRun" }
        override fun cleanAllInWorld(sender: CommonCommandSender, world: String, dryRun: Boolean) { calls += "all/$world/$dryRun" }
        override fun cleanEntity(sender: CommonCommandSender, world: String?, dryRun: Boolean) { calls += "entity/$world/$dryRun" }
        override fun cleanDrop(sender: CommonCommandSender, world: String?, dryRun: Boolean) { calls += "drop/$world/$dryRun" }
        override fun cleanChunk(sender: CommonCommandSender, world: String?, dryRun: Boolean) { calls += "chunk/$world/$dryRun" }
        override fun cleanTrash(sender: CommonCommandSender, dryRun: Boolean) { calls += "trash/$dryRun" }
    }

    @Test fun `teleport reports only the actual asynchronous outcome`() {
        for (outcome in listOf("success", "cancelled", "exception")) {
            val player = Player()
            val result = CompletableFuture<Boolean>()
            val service = object : TeleportService {
                override fun teleport(player: CommonPlayer, target: CommonLocation) = result
            }
            teleportCommandHandler(messages, Worlds(), service)(player, arrayOf("tp", "world", "1", "64", "2"))
            assertTrue(player.messages.isEmpty())
            when (outcome) {
                "success" -> result.complete(true)
                "cancelled" -> result.complete(false)
                else -> result.completeExceptionally(IllegalStateException("cancelled by plugin"))
            }
            assertEquals(1, player.messages.size)
            assertTrue(player.messages.single().contains(if (outcome == "success") "complete" else "failed", true))
        }
    }

    @Test fun `non finite and unsupported coordinates never reach the platform`() {
        val service = object : TeleportService {
            override fun teleport(player: CommonPlayer, target: CommonLocation): CompletableFuture<Boolean> = error("must not teleport")
        }
        for (coordinate in listOf("NaN", "Infinity", "-Infinity", "30000001", "1e100", "bad")) {
            val player = Player()
            teleportCommandHandler(messages, Worlds(), service)(player, arrayOf("tp", "world", coordinate, "64", "0"))
            assertEquals(1, player.messages.size)
            assertTrue(player.messages.single().contains("number", true))
        }
    }

    @Test fun `clean all accepts a world and preview in every supported position`() {
        val service = Cleanup()
        val handler = cleanCommandHandler(messages, service)
        listOf(arrayOf("clean", "all", "world", "--preview"), arrayOf("clean", "--preview", "all", "world"),
            arrayOf("clean", "all", "--preview", "world")).forEach { handler(Player(), it) }
        assertEquals(List(3) { "all/world/true" }, service.calls)
    }

    @Test fun `unknown world and unsupported trash scope are rejected without cleanup`() {
        val service = Cleanup()
        cleanCommandHandler(messages, service)(Player(), arrayOf("clean", "drop", "typo"))
        cleanCommandHandler(messages, service)(Player(), arrayOf("clean", "trash", "world"))
        assertTrue(service.calls.isEmpty())
    }

    @Test fun `top positions distinguish a numeric world from the limit`() {
        val worlds = Worlds()
        topCommandHandler(messages, worlds)(Player(), arrayOf("top", "chunk", "10", "123"))
        assertEquals("123", worlds.queried)
        worlds.queried = null
        val player = Player()
        topCommandHandler(messages, worlds)(player, arrayOf("top", "chunk", "world"))
        assertNull(worlds.queried)
        assertTrue(player.messages.single().contains("number", true))
        assertContains(player.messages.single(), "world")
    }

    @Test fun `rankings translate the headings without changing command literals`() {
        val worlds = Worlds().apply {
            allStats = listOf("world" to WorldStatsResult(mapOf("COW" to 7), 1, 0))
            chunkTotals = listOf(ChunkTotal("world", 1, 2, 7))
        }
        val player = Player()
        val handler = topCommandHandler(provider("zh_cn"), worlds)
        handler(player, arrayOf("top", "entity"))
        handler(player, arrayOf("top", "chunk"))
        assertContains(player.messages[0], "实体类型")
        assertContains(player.messages[1], "COW")
        assertContains(player.messages[2], "区块")
        assertContains(player.messages[3], "world")
    }

    @Test fun `history translates known labels while preserving and escaping record data`() {
        val history = CleanupHistoryService().apply {
            record(CleanupRecord(100, "world", 1, 0, 0, kind = "drop",
                context = CleanupContext("scheduled", startedAt = 50), incomplete = true))
            record(CleanupRecord(200, "<red>custom world</red>", 0, 0, 0, kind = "extension_kind",
                context = CleanupContext("<red>extension_source</red>", "actor-id", 190), scope = "10,12/COW"))
        }
        val player = Player()
        historyCommandHandler(provider("zh_cn"), history)(player, arrayOf("history"))
        val (_, custom, builtIn) = player.messages
        listOf("<red>extension_source</red>", "extension_kind", "<red>custom world</red>", "actor-id", "10,12/COW")
            .forEach { assertContains(custom, it) }
        listOf("定时任务", "掉落物", "未指定", "未完成").forEach { assertContains(builtIn, it) }
    }

    @Test fun `world status links describe their actual destination in the provided locale`() {
        val worlds = Worlds().apply {
            allStats = listOf("world" to WorldStatsResult(mapOf("COW" to 7), 1, 0))
        }
        val player = Player()
        statusCommandHandler(provider("zh_cn"), worlds)(player, arrayOf("status", "all"))
        val link = components(player.components[1]).first { it.clickEvent() != null }
        assertEquals("/eclean status world", link.clickEvent()?.value())
        val hover = assertIs<Component>(link.hoverEvent()?.takeIf { it.action() == HoverEvent.Action.SHOW_TEXT }?.value())
        assertContains(PlainTextComponentSerializer.plainText().serialize(hover), "此世界的统计")
    }

    @Test fun `entity errors distinguish unknown worlds and invalid types and fill placeholders`() {
        val worlds = Worlds()
        val handler = entityCommandHandler(messages, worlds)
        val player = Player()
        handler(player, arrayOf("entity", "COW", "typo"))
        handler(player, arrayOf("entity", "NOT_AN_ENTITY", "world"))
        assertNull(worlds.queried)
        assertTrue(player.messages[0].contains("typo"))
        assertTrue(player.messages[1].contains("NOT_AN_ENTITY"))
        assertFalse(player.messages.any { it.contains("{type}") })
    }

    @Test fun `entity coordinate details translate labels and retain teleport arguments`() {
        val worlds = Worlds().apply { chunkEntities = listOf(EntityLocationDetail(1.0, 64.0, -2.0)) }
        val player = Player()
        entityCommandHandler(provider("zh_cn"), worlds)(player, arrayOf("entity", "COW", "world", "0", "0"))
        val output = player.messages.single()
        assertContains(output, "此区块中 COW 的坐标")
        assertContains(output, "X: 1.0，Y: 64.0，Z: -2.0")
        val link = components(player.components.single()).first { it.clickEvent() != null }
        assertEquals("/eclean tp world 1.0 64.0 -2.0", link.clickEvent()?.value())
    }

    @Test fun `GUI needs world permission for another world and validates its existence`() {
        val opened = mutableListOf<String>()
        val service = object : StatsMenuService {
            override fun openStatsGui(player: CommonPlayer, worldName: String) { opened += worldName }
        }
        val player = Player().apply { permissions = setOf(Permissions.STATS_GUI) }
        val handler = statsCommandHandler(messages, Worlds(), service)
        handler(player, arrayOf("stats", "gui", "123"))
        assertTrue(opened.isEmpty())
        handler(player, arrayOf("stats", "gui", "world"))
        assertEquals(listOf("world"), opened)
        player.permissions = null
        handler(player, arrayOf("stats", "gui", "typo"))
        assertEquals(1, opened.size)
    }

    @Test fun `trash open completion has a matching parser route`() {
        var opened = 0
        val service = object : TrashcanService {
            override val enabled = true
            override fun entries() = emptyList<TrashcanEntryView>()
            override fun open(player: CommonPlayer) { opened++ }
        }
        trashCommandHandler(messages, service)(Player(), arrayOf("trash", "open"))
        assertEquals(1, opened)
    }

    @Test fun `catalog completion follows aliases positions and leaf permissions`() {
        fun complete(vararg args: String) = EcleanCommandCatalog.complete(args.toList(), { true }, true, listOf("world", "123"), listOf("COW"))
        assertTrue("world" in complete("clean", "all", ""))
        assertTrue("--preview" in complete("clean", "drop", "world", ""))
        assertTrue("world" in complete("clean", "--preview", "drop", ""))
        assertFalse("world" in complete("clean", "trash", ""))
        assertEquals(listOf("123"), complete("top", "chunk", "10", "1"))
        assertTrue("world" in complete("s", "gui", ""))
        assertTrue(EcleanCommandCatalog.complete(listOf(""), { false }, true, emptyList(), emptyList()).isEmpty())
        assertTrue(complete().isEmpty())
    }
}
