package org.meowcat.eclean.mod

import com.mojang.brigadier.arguments.ArgumentType
import com.mojang.brigadier.context.CommandContext
import com.mojang.brigadier.suggestion.SuggestionProvider
import com.mojang.brigadier.suggestion.Suggestions
import com.mojang.brigadier.suggestion.SuggestionsBuilder
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.arguments.StringArgument
import net.minecraft.commands.suggestions.ServerOnlyCustomSuggestion
import net.minecraft.commands.suggestions.SuggestionContext
import java.util.concurrent.CompletableFuture

// Minecraft 26.4 routes command arguments through SerializableArgument and command suggestions
// through CustomSuggestion; a bare Brigadier ArgumentType or SuggestionProvider is rejected when
// the command tree is converted. StringArgument.Greedy is the serializable greedy string EClean
// parses itself, and the server-only suggestion variant asks the client to query the server.

internal fun greedyStringArgument(): ArgumentType<String> = StringArgument.Greedy.INSTANCE.toBrigadier()

internal fun commandSuggestion(
    generate: (CommandSourceStack, SuggestionsBuilder) -> CompletableFuture<Suggestions>,
): SuggestionProvider<CommandSourceStack> =
    object : ServerOnlyCustomSuggestion {
        override fun generate(
            server: net.minecraft.server.MinecraftServer,
            context: CommandContext<out SuggestionContext>,
            builder: SuggestionsBuilder,
        ): CompletableFuture<Suggestions> =
            generate(context.source as CommandSourceStack, builder)
    }.toBrigadier()
