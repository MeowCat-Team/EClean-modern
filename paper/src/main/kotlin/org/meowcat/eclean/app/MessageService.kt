package org.meowcat.eclean.app

import net.kyori.adventure.text.Component
import org.bukkit.Bukkit
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import org.meowcat.eclean.command.PermissionNode
import org.meowcat.eclean.command.hasPermission
import org.meowcat.eclean.common.api.CommonCommandSender
import org.meowcat.eclean.lang.MLang
import org.meowcat.eclean.platform.captureLocale
import org.meowcat.eclean.platform.onOwnerThread
import org.meowcat.eclean.util.miniMessage
import java.util.UUID
import java.util.logging.Level

class MessageService {
    private val debuggers = java.util.concurrent.ConcurrentHashMap.newKeySet<UUID>()

    private val miniMessageTagRegex = Regex("<[^>]+>")
    private data class DebugMessage(val key: String, val args: List<Pair<String, Any?>>)
    private var lastDebugMessage: DebugMessage? = null
    private var lastDebugTime: Long = 0
    private var suppressedDebugCount: Int = 0

    fun sendKey(sender: CommandSender, key: String, vararg args: Pair<String, Any?>) {
        if (sender is Player) sender.onOwnerThread {
            if (sender.isOnline) sender.sendMessage(render(sender.captureLocale(), key, args))
        } else {
            sender.sendMessage(render(null, key, args))
        }
    }

    /** A command wrapper carries the locale that was captured on its owner thread. */
    fun sendKey(sender: CommonCommandSender, key: String, vararg args: Pair<String, Any?>) =
        sender.sendMessage(render(sender.locale, key, args))

    private fun render(locale: String?, key: String, args: Array<out Pair<String, Any?>>): Component {
        val text = MLang.forLocale(locale)
        val full = "${text["prefix"]} ${text.get(key, *args)}"
        return try { miniMessage.deserialize(full) } catch (_: Exception) { Component.text(stripMiniMessage(full)) }
    }

    fun debug(key: String, vararg args: Pair<String, Any?>) {
        if (debuggers.isEmpty() && !plugin.debug) return
        emitDebug(DebugMessage(key, args.toList()))
    }

    fun info(message: String) {
        plugin.logger.info(message)
    }

    fun warn(message: String, throwable: Throwable? = null) {
        if (throwable == null) plugin.logger.log(Level.WARNING, message)
        else plugin.logger.log(Level.WARNING, message, throwable)
    }

    fun toggleDebugger(playerId: String): Boolean {
        val id = runCatching { UUID.fromString(playerId) }.getOrNull() ?: return false
        return if (debuggers.add(id)) true else { debuggers.remove(id); false }
    }

    @Synchronized private fun emitDebug(message: DebugMessage) {
        val now = System.currentTimeMillis()
        val cooldown = org.meowcat.eclean.config.Config.current.global.debugCooldownMillis
        if (message == lastDebugMessage && now - lastDebugTime < cooldown) {
            suppressedDebugCount++
            return
        }
        val suffix = if (suppressedDebugCount > 0) " (x${suppressedDebugCount + 1})" else ""
        fun display(locale: String?): String {
            val text = MLang.forLocale(locale)
            return "${text["debug_prefix"]} ${text.get(message.key, *message.args.toTypedArray())}$suffix"
        }
        if (plugin.debug) {
            plugin.logger.info(stripMiniMessage(display(null)))
        }
        debuggers.forEach { id ->
            val player = Bukkit.getPlayer(id)
            if (player == null) debuggers.remove(id)
            else player.onOwnerThread {
                if (player.isOnline && player.hasPermission(PermissionNode.DEBUG)) {
                    player.sendMessage(miniMessage.deserialize(display(player.captureLocale())))
                } else debuggers.remove(id)
            }
        }
        lastDebugMessage = message
        lastDebugTime = now
        suppressedDebugCount = 0
    }

    private fun stripMiniMessage(text: String): String =
        text.replace(miniMessageTagRegex, "")

    private object plugin {
        val debug: Boolean get() = org.meowcat.eclean.config.Config.current.global.debug
        val logger get() = org.meowcat.eclean.PL.logger
    }
}
