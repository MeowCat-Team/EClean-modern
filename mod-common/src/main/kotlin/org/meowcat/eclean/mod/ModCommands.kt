package org.meowcat.eclean.mod

import com.mojang.brigadier.suggestion.Suggestions
import com.mojang.brigadier.suggestion.SuggestionsBuilder
import net.kyori.adventure.text.Component
import net.minecraft.commands.CommandSourceStack
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerPlayer
import org.meowcat.eclean.command.*
import org.meowcat.eclean.common.api.CommonCommandSender
import org.meowcat.eclean.mod.platform.ModCommandSender
import org.meowcat.eclean.mod.platform.ModCompletionSender
import org.meowcat.eclean.mod.platform.ModPlayer
import org.meowcat.eclean.mod.platform.ModWorldAccess
import org.meowcat.eclean.lang.LanguageManager
import org.meowcat.eclean.util.RichText
import org.meowcat.eclean.util.miniMessage
import java.util.concurrent.CompletableFuture
import java.util.Locale

internal fun registryId(type: String): Identifier? = Identifier.tryParse(type.lowercase(Locale.ROOT))
internal fun registryType(id: Identifier): String = ModWorldAccess.registryType(id)

internal fun modEntityName(type: String): Any = registryId(type)
    ?.takeIf(BuiltInRegistries.ENTITY_TYPE::containsKey)
    ?.let { BuiltInRegistries.ENTITY_TYPE.getValue(it) }
    ?.let { RichText(miniMessage.serialize(Component.translatable(it.descriptionId).append(Component.text(" ($type)")))) }
    ?: type

class ModMessageProvider(private val language: LanguageManager, private val locale: String?) : MessageProvider {
    override fun entityName(type: String): Any = modEntityName(type)
    override fun itemName(type: String): Any = registryId(type)
        ?.takeIf(BuiltInRegistries.ITEM::containsKey)
        ?.let { BuiltInRegistries.ITEM.getValue(it) }
        ?.let { RichText(miniMessage.serialize(Component.translatable(it.descriptionId).append(Component.text(" ($type)")))) }
        ?: type
    override fun get(key: String, vararg args: Pair<String, Any>): String = language.getFor(locale, key, *args)
}

class ModCommands(private val runtime: ModRuntime) {
    private val dispatcher = EcleanCommandDispatcher()

    private fun sender(source: CommandSourceStack): CommonCommandSender =
        source.player?.let { ModPlayer.forCommand(it, runtime.permissions) } ?: ModCommandSender(source, runtime.permissions)

    fun execute(source: CommandSourceStack, arguments: String): Int {
        val sender = sender(source)
        val args = arguments.trim().takeIf { it.isNotEmpty() }?.split(Regex("\\s+"))?.toTypedArray() ?: emptyArray()
        when (val route = dispatcher.route(sender, args, source.player != null)) {
            is CommandRoute.Execute -> executeRoute(route.name, sender, args)
            is CommandRoute.Usage -> route.keys.forEach { runtime.sendKey(sender, it) }
        }
        return 1
    }

    private fun executeRoute(name: String, sender: CommonCommandSender, args: Array<out String>) {
        // Handlers can retain the provider for async replies without consulting a live player or ThreadLocal.
        val provider = ModMessageProvider(runtime.language, sender.locale)
        when (name) {
            "debug" -> debugCommandHandler(provider, { runtime.configuration.current },
                { value -> runtime.configuration.update { value } },
                { id -> if (runtime.debuggers.remove(id)) false else { runtime.debuggers.add(id); true } })(sender, args)
            "reload" -> if (sender.hasPermission(Permissions.RELOAD)) runtime.reload(sender)
                else runtime.sendKey(sender, "command.no_permission")
            "clean" -> cleanCommandHandler(provider, runtime.cleanupCommands)(sender, args)
            "stats" -> statsCommandHandler(provider, runtime.statistics, runtime.menus)(sender, args)
            "status" -> statusCommandHandler(provider, runtime.statistics)(sender, args)
            "entity" -> {
                val canonical = Array(args.size) { index ->
                    if (index == 1) registryId(args[index])?.let(::registryType) ?: args[index] else args[index]
                }
                entityCommandHandler(provider, runtime.statistics)(sender, canonical)
            }
            "trash" -> trashCommandHandler(provider, runtime.trashcan)(sender, args)
            "players" -> playersCommandHandler(provider, runtime.players)(sender, args)
            "show" -> showCommandHandler(provider, runtime.menus)(sender, args)
            "history" -> historyCommandHandler(provider, runtime.history)(sender, args)
            "top" -> topCommandHandler(provider, runtime.statistics)(sender, args)
            "tp" -> teleportCommandHandler(provider, runtime.worlds, runtime.teleports)(sender, args)
            "config" -> ConfigCommandHandler(
                runtime.configuration, { runtime.worlds.findWorld(it) != null },
                { runtime.directory.resolve("config/normal/config.yml").toString() },
                { runtime.directory.resolve("config/dev").toString() },
                { runtime.inspect(sender, it) }, { runtime.reload(sender, it) },
                { key, values -> runtime.sendKey(sender, key, *values.toTypedArray()) },
            ).handle(sender, args)
        }
    }

    /**
     * Minecraft 26.4 supplies suggestions from a SuggestionContext instead of a
     * CommandSourceStack, so completion receives only what the catalog needs: who is asking and
     * the suggestion buffer. Command completion never sends messages, so the sender here only
     * resolves permissions.
     */
    fun suggest(player: ServerPlayer?, builder: SuggestionsBuilder): CompletableFuture<Suggestions> {
        val remaining = builder.remaining
        val args = remaining.trimStart().split(Regex("\\s+")).toTypedArray()
        val offset = Regex("\\s+").findAll(remaining).lastOrNull()?.range?.last?.plus(1) ?: 0
        val target = builder.createOffset(builder.start + offset)
        val sender = player?.let { ModPlayer(it, runtime.permissions) }
            ?: ModCompletionSender(runtime.permissions, operator = true)
        dispatcher.complete(sender, args, player != null, runtime.worlds.worldNames(),
            BuiltInRegistries.ENTITY_TYPE.keySet().map(::registryType))
            .forEach(target::suggest)
        return target.buildFuture()
    }
}
