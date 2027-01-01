package org.meowcat.eclean.feature.cleanup.chunk

import org.meowcat.eclean.common.api.MessageSender
import org.meowcat.eclean.common.api.PermissionService
import org.meowcat.eclean.common.api.ServerInfo
import org.meowcat.eclean.platform.execution.info
import org.meowcat.eclean.util.miniMessage
import org.meowcat.eclean.util.placeholder

/**
 * Platform-agnostic dense-entity alert broadcaster.
 */
class ChunkAlertService(
    private val messageSender: MessageSender,
    private val serverInfo: ServerInfo,
    private val permissionService: PermissionService,
    private val prefixProvider: (String?) -> String,
    private val alertFormatProvider: (String?) -> String?,
    private val entityName: (String) -> Any = { it },
) {
    fun alert(entries: List<ChunkDensityEntry>) {
        if (entries.isEmpty()) return
        val receivers = serverInfo.onlinePlayerIds
        entries.forEach { entry ->
            val bounds = entry.chunk.info()
            receivers.forEach { playerId ->
                messageSender.sendPlayerLocalized(playerId) { locale ->
                    if (!permissionService.hasPermission(playerId, "eclean.alerts")) return@sendPlayerLocalized null
                    val format = alertFormatProvider(locale)?.takeUnless(String::isBlank) ?: return@sendPlayerLocalized null
                    val message = format.placeholder("chunk" to bounds, "entity" to entityName(entry.entityType), "count" to entry.amount)
                    miniMessage.deserialize("${prefixProvider(locale)} $message")
                }
            }
        }
    }
}
