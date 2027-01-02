package org.meowcat.eclean.mod

import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.CommandDispatcher
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands
import net.minecraft.nbt.Tag
import net.minecraft.resources.Identifier
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.item.ItemEntity
import org.meowcat.eclean.mod.compat.NativeAbi
import org.meowcat.eclean.mod.menu.TrashSearchAction
import org.slf4j.LoggerFactory

/** Both loader entrypoints register the same events and own one runtime per running server. */
object ECleanMod {
    val logger = LoggerFactory.getLogger("EClean")
    @Volatile var active: ModRuntime? = null
        private set

    /** Both loaders invoke this after vanilla's packet owning-thread check. */
    fun handleDialogAction(player: ServerPlayer, id: Identifier, payload: Tag?): Boolean {
        if (id != TrashSearchAction.ID) return false
        active?.takeIf { it.server.isSameThread && it.server === player.level().server }
            ?.menus?.handleSearchAction(player, payload)
        return true
    }

    fun registerCommands(dispatcher: CommandDispatcher<CommandSourceStack>) {
        val native = NativeAbi.bridge
        val root = dispatcher.register(Commands.literal("eclean")
            .executes { active?.commands?.execute(it.source, "") ?: 0 }
            .then(Commands.argument("arguments", native.greedyStringArgument())
                .suggests(native.commandSuggestion { player, builder ->
                    active?.commands?.suggest(player, builder) ?: builder.buildFuture()
                })
                .executes { active?.commands?.execute(it.source, StringArgumentType.getString(it, "arguments")) ?: 0 }))
        dispatcher.register(Commands.literal("ecl").redirect(root)
            .executes { active?.commands?.execute(it.source, "") ?: 0 })
    }

    fun serverStarted(server: MinecraftServer, hooks: ModLoaderHooks) {
        check(active == null) { "EClean already owns an active server runtime" }
        active = ModRuntime(server, hooks.configDirectory.resolve("eclean"), hooks).also { it.load() }
    }

    fun serverStopping(server: MinecraftServer) {
        active?.takeIf { it.server === server }?.let { runtime ->
            try { runtime.shutdown() }
            finally { active = null }
        }
    }

    fun serverPostTick(server: MinecraftServer) {
        active?.takeIf { it.server === server }?.tick()
    }

    fun playerJoined(player: ServerPlayer) {
        active?.takeIf { it.server === player.level().server }?.temporaryReturns?.handleJoin(player)
    }

    fun playerQuit(player: ServerPlayer) {
        active?.takeIf { it.server === player.level().server }?.let { runtime ->
            runtime.temporaryReturns.handleQuit(player)
            runtime.menus.onDisconnect(player.uuid)
            runtime.debuggers.remove(player.uuid.toString())
        }
    }

    /** Called at natural item expiry on the owning server thread. */
    @JvmStatic
    fun tryRecoverDespawn(item: ItemEntity): Boolean = active?.recoverDespawn(item) ?: false

    /** Keep configured cleanup and foreground delayed work running on an empty server. */
    @JvmStatic
    fun shouldKeepTicking(server: MinecraftServer): Boolean =
        active?.takeIf { it.server === server }?.shouldKeepTicking() ?: false
}
