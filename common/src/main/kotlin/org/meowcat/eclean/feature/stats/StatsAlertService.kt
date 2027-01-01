package org.meowcat.eclean.feature.stats

import org.meowcat.eclean.common.api.MessageSender
import org.meowcat.eclean.common.api.PermissionService
import org.meowcat.eclean.common.api.Scheduler
import org.meowcat.eclean.common.api.ServerInfo
import org.meowcat.eclean.common.api.ScheduledTask
import org.meowcat.eclean.config.ConfigBundle
import org.meowcat.eclean.util.miniMessage
import org.meowcat.eclean.util.placeholder

/** Periodic entity alerts; callers supply loader-specific messages and scheduling. */
class StatsAlertService(
    private val scheduler: Scheduler,
    private val statistics: WorldStatsProvider,
    private val serverInfo: ServerInfo,
    private val permissionService: PermissionService,
    private val messageSender: MessageSender,
    private val config: () -> ConfigBundle,
    private val prefixProvider: (String?) -> String,
    private val messageProvider: (String?, String) -> String,
    private val entityName: (String) -> Any = { it },
) {
    private var task: ScheduledTask? = null
    @Volatile private var generation = 0L

    fun start(bundle: ConfigBundle = config()) {
        stop()
        val settings = bundle.cleanup
        if (!settings.alertEnabled) return
        val intervalTicks = (settings.alertCheckIntervalSeconds * 20).coerceAtLeast(20)
        task = scheduler.scheduleRepeatingGlobal(intervalTicks, intervalTicks, ::checkAlerts)
    }

    fun stop() {
        generation++
        task?.cancel()
        task = null
    }

    private fun checkAlerts() {
        val token = generation
        val settings = config().cleanup
        if (!settings.alertEnabled) return
        statistics.collectAllWorldStats { results ->
            if (token != generation || results == null) return@collectAllWorldStats
            val receivers = serverInfo.onlinePlayerIds
            results.forEach { (worldName, result) ->
                result.entityCounts
                    .filter { it.value >= settings.alertEntityThreshold }
                    .forEach { (type, count) ->
                        receivers.forEach { playerId ->
                            messageSender.sendPlayerLocalized(playerId) { locale ->
                                if (token != generation || !permissionService.hasPermission(playerId, "eclean.alerts")) {
                                    return@sendPlayerLocalized null
                                }
                                val message = messageProvider(locale, "cleanup.alert.entity").placeholder(
                                    "world" to worldName, "type" to entityName(type), "count" to count,
                                )
                                miniMessage.deserialize("${prefixProvider(locale)} $message")
                            }
                        }
                    }
            }
        }
    }
}
