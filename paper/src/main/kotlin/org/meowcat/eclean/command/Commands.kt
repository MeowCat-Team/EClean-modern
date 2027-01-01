package org.meowcat.eclean.command

import org.bukkit.Bukkit
import org.bukkit.command.Command
import org.bukkit.command.CommandExecutor
import org.bukkit.command.CommandSender
import org.bukkit.command.TabCompleter
import org.bukkit.entity.EntityType
import org.bukkit.entity.Player
import org.meowcat.eclean.PL
import org.meowcat.eclean.common.api.CommonCommandSender
import org.meowcat.eclean.config.Config

object Commands : CommandExecutor, TabCompleter {
    private val dispatcher = EcleanCommandDispatcher()
    private val handlers: Map<String, (CommonCommandSender, Array<out String>) -> Unit> = mapOf(
        "debug" to { sender, _ ->
            debugCommandHandler(PaperMessageProvider(sender.locale), { Config.current },
                { newBundle -> Config.update { newBundle } },
                PL.services.messages::toggleDebugger)(sender, emptyArray())
        },
        "reload" to { sender, _ ->
            reloadCommandHandler(PaperMessageProvider(sender.locale), { PL.services.reload(sender) })(sender, emptyArray())
        },
        "config" to { sender, args -> handleConfig(sender, args) },
        "clean" to { sender, args ->
            cleanCommandHandler(PaperMessageProvider(sender.locale), PL.services.commonPlatform.cleanupCommandService)(sender, args)
        },
        "stats" to { sender, args ->
            statsCommandHandler(PaperMessageProvider(sender.locale), PL.services.commonPlatform.worldStatsProvider,
                PL.services.commonPlatform.statsMenuService)(sender, args)
        },
        "status" to { sender, args ->
            statusCommandHandler(PaperMessageProvider(sender.locale), PL.services.commonPlatform.worldStatsProvider)(sender, args)
        },
        "entity" to { sender, args ->
            entityCommandHandler(PaperMessageProvider(sender.locale), PL.services.commonPlatform.worldStatsProvider)(sender, args)
        },
        "trash" to { sender, args ->
            trashCommandHandler(PaperMessageProvider(sender.locale), PL.services.commonPlatform.trashcanService)(sender, args)
        },
        "players" to { sender, _ ->
            playersCommandHandler(PaperMessageProvider(sender.locale), PL.services.commonPlatform.playerProvider)(sender, emptyArray())
        },
        "show" to { sender, _ ->
            showCommandHandler(PaperMessageProvider(sender.locale), PL.services.commonPlatform.denseShowService)(sender, emptyArray())
        },
        "history" to { sender, args ->
            historyCommandHandler(PaperMessageProvider(sender.locale), PL.services.cleanupHistory)(sender, args)
        },
        "top" to { sender, args ->
            topCommandHandler(PaperMessageProvider(sender.locale), PL.services.commonPlatform.worldStatsProvider)(sender, args)
        },
        "tp" to { sender, args ->
            teleportCommandHandler(PaperMessageProvider(sender.locale), PL.services.commonPlatform.worldAccess,
                PL.services.commonPlatform.teleportService)(sender, args)
        },
    )

    fun register() {
        val cmd = Bukkit.getPluginCommand("eclean") ?: return
        cmd.setExecutor(this)
        cmd.tabCompleter = this
    }

    private fun handleConfig(sender: CommonCommandSender, args: Array<out String>) {
        ConfigCommandHandler(
            configuration = PL.services.configuration,
            worldExists = { Bukkit.getWorld(it) != null },
            normalPath = { PL.dataFolder.resolve("config/normal/config.yml").absolutePath },
            devPath = { PL.dataFolder.resolve("config/dev").absolutePath },
            inspect = { PL.services.inspectConfig(sender, it) },
            reload = { PL.services.reload(sender, it) },
            feedback = { key, values -> PL.services.messages.sendKey(sender, key, *values.toTypedArray()) },
        ).handle(sender, args)
    }

    override fun onCommand(sender: CommandSender, cmd: Command, label: String, args: Array<out String>): Boolean {
        val common = if (sender is Player) sender.toCommonPlayer() else sender.toCommon()
        when (val route = dispatcher.route(common, args, sender is Player)) {
            is CommandRoute.Execute -> handlers[route.name]?.invoke(common, args) ?: sendUsage(common, sender is Player)
            is CommandRoute.Usage -> route.keys.forEach { PL.services.messages.sendKey(common, it) }
        }
        return true
    }

    override fun onTabComplete(sender: CommandSender, cmd: Command, label: String, args: Array<out String>): List<String> =
        dispatcher.complete(sender.toCommon(), args, sender is Player,
            Bukkit.getWorlds().map { it.name }, EntityType.entries.map { it.name })

    private fun sendUsage(sender: CommonCommandSender, isPlayer: Boolean) {
        dispatcher.usageKeys(sender, isPlayer).forEach { PL.services.messages.sendKey(sender, it) }
    }
}
