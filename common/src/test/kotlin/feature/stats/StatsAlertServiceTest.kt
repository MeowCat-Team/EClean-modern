package feature.stats

import kotlin.test.Test
import kotlin.test.assertEquals
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import org.meowcat.eclean.common.api.*
import org.meowcat.eclean.config.ConfigBundle
import org.meowcat.eclean.feature.stats.*

class StatsAlertServiceTest {
    private val config = ConfigBundle(cleanup = ConfigBundle().cleanup.copy(
        alertEnabled = true, alertEntityThreshold = 5, alertCheckIntervalSeconds = 1,
    ))
    private val scheduler = SchedulerProbe()
    private var answer: ((List<Pair<String, WorldStatsResult>>?) -> Unit)? = null
    private val statistics = object : WorldStatsProvider {
        override fun worldExists(worldName: String) = true
        override fun collectAllWorldStats(onComplete: (List<Pair<String, WorldStatsResult>>?) -> Unit) { answer = onComplete }
        override fun collectWorldStats(worldName: String, onComplete: (WorldStatsResult?) -> Unit) = error("unused")
        override fun collectChunkTotals(worldName: String?, onComplete: (List<ChunkTotal>?) -> Unit) = error("unused")
        override fun collectEntityStats(worldName: String, type: String, minCount: Int,
                                        onComplete: (List<ChunkEntityCount>?) -> Unit) = error("unused")
        override fun collectChunkEntities(worldName: String, type: String, chunkX: Int, chunkZ: Int,
                                          onComplete: (List<EntityLocationDetail>?) -> Unit) = error("unused")
        override fun isValidEntityType(type: String) = true
    }
    private val info = object : ServerInfo {
        override val worldNames = listOf("world")
        override val onlinePlayerIds = listOf("english", "chinese", "denied")
        override val onlinePlayerCount = onlinePlayerIds.size
    }
    private val permissions = object : PermissionService {
        override fun hasPermission(playerId: String, node: String): Boolean {
            assertEquals(playerId, scheduler.owningPlayer)
            return playerId != "denied" && node == "eclean.alerts"
        }
        override fun registerPermission(node: String, default: Boolean, description: String) = Unit
    }
    private val delivered = mutableListOf<Pair<String, String>>()
    private val messages = object : MessageSender {
        override fun sendPlayer(playerId: String, component: Component) {
            delivered += playerId to PlainTextComponentSerializer.plainText().serialize(component)
        }
        override fun sendConsole(component: Component) = Unit
        override fun sendCommandSender(senderId: String, component: Component) = Unit
        override fun broadcast(component: Component) = Unit
        override fun sendPlayerLocalized(playerId: String, render: (String?) -> Component?) {
            scheduler.runForEntity(playerId) {
                val locale = if (playerId == "chinese") "zh_cn" else "en_us"
                render(locale)?.let { sendPlayer(playerId, it) }
            }
        }
    }
    private val service = StatsAlertService(scheduler, statistics, info, permissions, messages,
        { config }, { if (it == "zh_cn") "警报" else "Alert" }, { locale, key ->
            assertEquals("cleanup.alert.entity", key)
            if (locale == "zh_cn") "{world}: {count} 个 {type}" else "{world}: {type} {count}"
        })

    @Test fun `stopped scans cannot send and active alerts use player language, threshold and permission`() {
        service.start()
        scheduler.tick()
        val stale = checkNotNull(answer)
        service.stop()
        stale(listOf("world" to WorldStatsResult(mapOf("ZOMBIE" to 9), 1, 0)))
        scheduler.flushEntities()
        assertEquals(emptyList(), delivered)

        service.start()
        scheduler.tick()
        checkNotNull(answer)(listOf("world" to WorldStatsResult(mapOf("ZOMBIE" to 6, "COW" to 4), 1, 0)))
        scheduler.flushEntities()
        assertEquals(listOf(
            "english" to "Alert world: ZOMBIE 6",
            "chinese" to "警报 world: 6 个 ZOMBIE",
        ), delivered)
    }

    @Test fun `stopping before player callback also skips queued alerts`() {
        service.start()
        scheduler.tick()
        checkNotNull(answer)(listOf("world" to WorldStatsResult(mapOf("ZOMBIE" to 9), 1, 0)))
        service.stop()
        scheduler.flushEntities()
        assertEquals(emptyList(), delivered)
    }

    private class SchedulerProbe : Scheduler {
        private var repeating: (() -> Unit)? = null
        private val entities = mutableListOf<() -> Unit>()
        var owningPlayer: String? = null
            private set
        fun tick() = checkNotNull(repeating).invoke()
        fun flushEntities() { val queued = entities.toList(); entities.clear(); queued.forEach { it() } }
        override fun runGlobal(task: () -> Unit) = task()
        override fun runAsync(task: () -> Unit) = task()
        override fun runAtRegion(location: CommonLocation, task: () -> Unit) = task()
        override fun runForEntity(entityId: String, task: () -> Unit) {
            entities += {
                owningPlayer = entityId
                try { task() } finally { owningPlayer = null }
            }
        }
        override fun runLaterGlobal(delayTicks: Long, task: () -> Unit): ScheduledTask? = null
        override fun runLaterForEntity(entityId: String, delayTicks: Long, task: () -> Unit): ScheduledTask? = null
        override fun scheduleRepeatingGlobal(delayTicks: Long, periodTicks: Long, task: () -> Unit): ScheduledTask {
            repeating = task
            return object : ScheduledTask { override fun cancel() { repeating = null } }
        }
        override fun cancelAll() = Unit
    }
}
