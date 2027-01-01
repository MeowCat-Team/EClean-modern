package org.meowcat.eclean.paper.adapt

import net.kyori.adventure.text.Component
import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.bukkit.event.HandlerList
import org.bukkit.event.Listener
import org.bukkit.permissions.Permission
import org.bukkit.permissions.PermissionDefault
import org.bukkit.plugin.Plugin
import org.meowcat.eclean.command.hasEcleanPermission
import org.meowcat.eclean.common.api.CommonPlayer
import org.meowcat.eclean.common.api.EventBus
import org.meowcat.eclean.common.api.MessageSender
import org.meowcat.eclean.common.api.PermissionService
import org.meowcat.eclean.common.api.PlayerProvider
import org.meowcat.eclean.common.api.ServerInfo
import org.meowcat.eclean.platform.captureLocale
import org.meowcat.eclean.platform.onOwnerThread
import java.util.UUID
import java.util.logging.Logger

/** Small Bukkit bridges used by PaperPlatform. */
class PaperServerInfo : ServerInfo {
    override val worldNames: List<String> get() = Bukkit.getWorlds().map { it.name }
    override val onlinePlayerIds: List<String> get() = Bukkit.getOnlinePlayers().map { it.uniqueId.toString() }
    override val onlinePlayerCount: Int get() = Bukkit.getOnlinePlayers().size
}

class PaperPlayerProvider(private val snapshots: () -> List<CommonPlayer>) : PlayerProvider {
    override fun onlinePlayers(): List<CommonPlayer> = snapshots()
}

class PaperEventBus(private val plugin: Plugin) : EventBus {
    override fun register(listener: Any) {
        if (listener is Listener) Bukkit.getPluginManager().registerEvents(listener, plugin)
    }
    override fun unregister(listener: Any) {
        if (listener is Listener) HandlerList.unregisterAll(listener)
    }
}

class PaperPermissionService : PermissionService {
    override fun hasPermission(playerId: String, node: String): Boolean {
        val player = runCatching { UUID.fromString(playerId) }.getOrNull()?.let { Bukkit.getPlayer(it) } ?: return false
        return player.hasEcleanPermission(node)
    }

    override fun registerPermission(node: String, default: Boolean, description: String) {
        if (Bukkit.getPluginManager().getPermission(node) != null) return
        val permissionDefault = if (default) PermissionDefault.OP else PermissionDefault.FALSE
        Bukkit.getPluginManager().addPermission(Permission(node, description, permissionDefault))
    }
}

class PaperMessageSender(private val logger: Logger = Bukkit.getLogger()) : MessageSender {
    override fun sendPlayer(playerId: String, component: Component) = sendPlayerLocalized(playerId) { component }

    override fun sendConsole(component: Component) {
        Bukkit.getConsoleSender().sendMessage(component)
    }

    override fun sendCommandSender(senderId: String, component: Component) {
        val id = runCatching { UUID.fromString(senderId) }.getOrNull()
        if (id == null) sendConsole(component) else Bukkit.getPlayer(id)?.let { sendTo(it) { component } }
    }

    override fun broadcast(component: Component) = broadcastLocalized { component }

    override fun sendPlayerLocalized(playerId: String, render: (String?) -> Component?) {
        val player = runCatching { UUID.fromString(playerId) }.getOrNull()?.let { Bukkit.getPlayer(it) } ?: return
        sendTo(player, render)
    }

    override fun broadcastLocalized(render: (String?) -> Component?) {
        attempt { render(null)?.let(::sendConsole) }
        Bukkit.getOnlinePlayers().forEach { sendTo(it, render) }
    }

    private fun sendTo(player: Player, render: (String?) -> Component?) = player.onOwnerThread {
        if (player.isOnline) attempt { render(player.captureLocale())?.let(player::sendMessage) }
    }

    private inline fun attempt(action: () -> Unit) {
        try { action() }
        catch (error: Exception) { logger.log(java.util.logging.Level.WARNING, error.toString(), error) }
    }
}
