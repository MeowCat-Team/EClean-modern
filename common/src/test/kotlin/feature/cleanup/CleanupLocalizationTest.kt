package feature.cleanup

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import org.meowcat.eclean.common.api.*
import org.meowcat.eclean.config.ConfigBundle
import org.meowcat.eclean.feature.cleanup.*
import org.meowcat.eclean.feature.cleanup.chunk.ChunkAlertService
import org.meowcat.eclean.feature.cleanup.chunk.ChunkDensityEntry
import org.meowcat.eclean.platform.execution.ChunkRef
import org.meowcat.eclean.service.StatusSnapshotService
import org.meowcat.eclean.util.placeholder
import kotlin.test.Test
import kotlin.test.assertEquals

class CleanupLocalizationTest {
    @Test fun `countdown and finish each render in player and server languages`() {
        val messages = PlayerMessages()
        val info = PlayerInfo(messages.locales.keys.toList())
        val service = CleanupAnnouncementService(messages, info, ::prefix, { locale, seconds ->
            when (locale) {
                "en_us" -> "Cleanup in ${seconds}s"
                "zh_cn" -> "${seconds}秒后清理"
                else -> null // A locale-only custom countdown need not exist in the server language.
            }
        }, { false }, countdownAvailable = { it == 10L })

        service.announceCountdown(9)
        assertEquals(0, messages.broadcasts)
        service.announceCountdown(10)
        service.announceFinish { locale ->
            formatCleanupSummary(CleanupSummary(drops = 1), listOf("world", "nether")) { key, args -> translate(locale, key, args) }
        }
        messages.flush()
        assertEquals(listOf(
            "console" to "Server Finished 1 drop in 2 worlds",
            "alice" to "EN Cleanup in 10s",
            "bob" to "简 10秒后清理",
            "alice" to "EN Finished 1 drop in 2 worlds",
            "bob" to "简 已在 2 个世界清理 1 个掉落物",
        ), messages.delivered)

        info.onlinePlayerIds = emptyList()
        service.announceCountdown(10)
        service.announceFinish { error("no recipients") }
        assertEquals(2, messages.broadcasts)
    }

    @Test fun `message adapters without locale support use the server-language default`() {
        val delivered = mutableListOf<String>()
        val messages = object : MessageSender {
            override fun sendPlayer(playerId: String, component: Component) { delivered += "$playerId: ${plain(component)}" }
            override fun sendConsole(component: Component) { delivered += plain(component) }
            override fun sendCommandSender(senderId: String, component: Component) = error("unused")
            override fun broadcast(component: Component) = sendConsole(component)
        }
        val service = CleanupAnnouncementService(messages, PlayerInfo(emptyList()), ::prefix, { locale, _ ->
            assertEquals(null, locale)
            "Cleanup"
        }, { true })
        service.announceCountdown(10)
        messages.sendPlayerLocalized("alice") { locale -> Component.text(prefix(locale)) }
        messages.sendPlayerLocalized("alice") { null }
        assertEquals(listOf("Server Cleanup", "alice: Server"), delivered)
    }

    @Test fun `dense alerts check permission on recipient owner and render using current locale`() {
        val messages = PlayerMessages()
        messages.locales["denied"] = "en_us"
        val permissions = object : PermissionService {
            override fun hasPermission(playerId: String, node: String): Boolean {
                assertEquals(playerId, messages.owningPlayer)
                assertEquals("eclean.alerts", node)
                return playerId != "denied"
            }
            override fun registerPermission(node: String, default: Boolean, description: String) = Unit
        }
        val alerts = ChunkAlertService(messages, PlayerInfo(messages.locales.keys.toList()), permissions, ::prefix, alertFormatProvider = { locale ->
            if (locale == "zh_cn") "{chunk} 有 {count} 个 {entity}" else "{count} {entity} in {chunk}"
        })
        alerts.alert(listOf(ChunkDensityEntry(ChunkRef("world", -1, 2), "ZOMBIE", 3)))
        assertEquals(emptyList(), messages.delivered)
        messages.locales["alice"] = "zh_cn"
        messages.locales["bob"] = "en_us"
        messages.flush()
        assertEquals(listOf(
            "alice" to "简 x: -16..-1, z: 32..47 有 3 个 ZOMBIE",
            "bob" to "EN 3 ZOMBIE in x: -16..-1, z: 32..47",
        ), messages.delivered)
    }

    @Test fun `cleanup command summaries use sender locale including nested labels and prefix`() {
        val worlds = object : WorldAccess {
            override fun worldNames() = listOf("world", "nether")
            override fun getLoadedChunkRefs(worldName: String): List<ChunkRef> = error("unused")
            override fun getChunk(worldName: String, ref: ChunkRef): CommonChunk? = error("unused")
        }
        val scheduler = object : Scheduler {
            override fun runGlobal(task: () -> Unit) = error("unused")
            override fun runAsync(task: () -> Unit) = error("unused")
            override fun runAtRegion(location: CommonLocation, task: () -> Unit) = error("unused")
            override fun runForEntity(entityId: String, task: () -> Unit) = error("unused")
            override fun runLaterGlobal(delayTicks: Long, task: () -> Unit): ScheduledTask? = error("unused")
            override fun runLaterForEntity(entityId: String, delayTicks: Long, task: () -> Unit): ScheduledTask? = error("unused")
            override fun scheduleRepeatingGlobal(delayTicks: Long, periodTicks: Long, task: () -> Unit): ScheduledTask? = error("unused")
            override fun cancelAll() = Unit
        }
        val snapshots = StatusSnapshotService()
        val service = DefaultCleanupCommandService(
            CleanupRuntimeEnvironment(worlds, scheduler, { ConfigBundle() }, CleanupAudit(CleanupHistoryService(), snapshots), snapshots),
            PlayerInfo(listOf("alice", "bob")), worlds, { true },
            { _, _, _, done -> done(CleanupSummary(drops = 1, failed = 2)) }, { error("unused") },
            { error("unused") }, { error("unused") }, ::translate,
        )
        val replies = mutableListOf<String>()
        for (recipient in listOf("en_us", "zh_cn", null)) {
            service.cleanAll(object : CommonCommandSender {
                override val name = "sender"
                override val locale = recipient
                override fun hasPermission(node: String) = true
                override fun sendMessage(component: Component) { replies += plain(component) }
            }, dryRun = true)
        }
        assertEquals(listOf(
            "EN Preview 1 drop in 2 worlds\n2 failures",
            "简 预览：将在 2 个世界清理 1 个掉落物\n2 次失败",
            "Server Preview 1 drop in 2 worlds\n2 failures",
        ), replies)
    }

    private class PlayerInfo(override var onlinePlayerIds: List<String>) : ServerInfo {
        override val worldNames = listOf("world", "nether")
        override val onlinePlayerCount get() = onlinePlayerIds.size
    }

    private class PlayerMessages : MessageSender {
        val locales = linkedMapOf("alice" to "en_us", "bob" to "zh_cn")
        val delivered = mutableListOf<Pair<String, String>>()
        var owningPlayer: String? = null
            private set
        var broadcasts = 0
            private set
        private val pending = mutableListOf<() -> Unit>()

        fun flush() {
            pending.toList().also { pending.clear() }.forEach { it() }
        }
        override fun sendPlayer(playerId: String, component: Component) { delivered += playerId to plain(component) }
        override fun sendConsole(component: Component) = sendPlayer("console", component)
        override fun sendCommandSender(senderId: String, component: Component) = error("unused")
        override fun broadcast(component: Component) = error("unused")
        override fun sendPlayerLocalized(playerId: String, render: (String?) -> Component?) {
            pending += {
                owningPlayer = playerId
                try { render(locales[playerId])?.let { sendPlayer(playerId, it) } }
                finally { owningPlayer = null }
            }
        }
        override fun broadcastLocalized(render: (String?) -> Component?) {
            broadcasts++
            render(null)?.let(::sendConsole)
            locales.keys.forEach { sendPlayerLocalized(it, render) }
        }
    }

    companion object {
        private fun plain(component: Component) = PlainTextComponentSerializer.plainText().serialize(component)
        private fun prefix(locale: String?) = when (locale) {
            "en_us" -> "EN"
            "zh_cn" -> "简"
            else -> "Server"
        }
        private fun translate(locale: String?, key: String, args: List<Pair<String, Any?>>): String = (when (key) {
            "prefix" -> prefix(locale)
            "cleanup.scope.worlds" -> if (locale == "zh_cn") "{count} 个世界" else "{count} worlds"
            "cleanup.summary.done" -> if (locale == "zh_cn") "已在 {scope}清理 {drop} 个掉落物" else "Finished {drop} drop in {scope}"
            "cleanup.summary.preview" -> if (locale == "zh_cn") "预览：将在 {scope}清理 {drop} 个掉落物" else "Preview {drop} drop in {scope}"
            "cleanup.summary.partial" -> if (locale == "zh_cn") "{failed} 次失败" else "{failed} failures"
            else -> error("Unexpected translation: $key")
        }).placeholder(args.toMap())
    }
}
