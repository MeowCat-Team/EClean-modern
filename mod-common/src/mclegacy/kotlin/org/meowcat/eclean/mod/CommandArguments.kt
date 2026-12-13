package org.meowcat.eclean.mod

import com.mojang.brigadier.arguments.ArgumentType
import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.suggestion.SuggestionProvider
import com.mojang.brigadier.suggestion.Suggestions
import com.mojang.brigadier.suggestion.SuggestionsBuilder
import net.minecraft.commands.CommandSourceStack
import net.minecraft.server.level.ServerPlayer
import java.util.concurrent.CompletableFuture

// Minecraft 26.1.2 through 26.3 accept a plain Brigadier argument type and suggestion provider
// when registering a command. EClean parses the free-form argument list itself.

internal fun greedyStringArgument(): ArgumentType<String> = StringArgumentType.greedyString()

internal fun commandSuggestion(
    generate: (ServerPlayer?, SuggestionsBuilder) -> CompletableFuture<Suggestions>,
): SuggestionProvider<CommandSourceStack> =
    SuggestionProvider { context, builder -> generate(context.source.player, builder) }
