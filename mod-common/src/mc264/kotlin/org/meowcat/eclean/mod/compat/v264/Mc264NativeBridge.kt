package org.meowcat.eclean.mod.compat.v264

import com.mojang.brigadier.arguments.ArgumentType
import com.mojang.brigadier.context.CommandContext
import com.mojang.brigadier.suggestion.SuggestionProvider
import com.mojang.brigadier.suggestion.Suggestions
import com.mojang.brigadier.suggestion.SuggestionsBuilder
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.arguments.StringArgument
import net.minecraft.commands.suggestions.ServerOnlyCustomSuggestion
import net.minecraft.commands.suggestions.SuggestionContext
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.Container
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.ItemStack
import org.meowcat.eclean.mod.compat.NativeBridge
import java.util.concurrent.CompletableFuture

internal class Mc264NativeBridge : NativeBridge {
    // 26.4 serializes the vanilla arguments/suggestions while sending the command tree.
    // The free-form input still goes through EClean's own parser.
    override fun greedyStringArgument(): ArgumentType<String> = StringArgument.Greedy.INSTANCE.toBrigadier()

    override fun commandSuggestion(
        generate: (ServerPlayer?, SuggestionsBuilder) -> CompletableFuture<Suggestions>,
    ): SuggestionProvider<CommandSourceStack> = object : ServerOnlyCustomSuggestion {
        override fun generate(
            server: MinecraftServer,
            context: CommandContext<out SuggestionContext>,
            builder: SuggestionsBuilder,
        ): CompletableFuture<Suggestions> = generate(context.source.entity() as? ServerPlayer, builder)
    }.toBrigadier()

    override fun newDisplaySlot(container: Container, index: Int, x: Int, y: Int): Slot =
        object : Slot(container, index, x, y, Slot.Section.CONTAINER) {
            override fun mayPlace(stack: ItemStack): Boolean = false
            override fun mayPickup(player: Player): Boolean = false
        }

    override fun newInventorySlot(inventory: Inventory, index: Int, x: Int, y: Int): Slot =
        Slot(inventory, index, x, y, Slot.Section.INVENTORY)

    override fun newHotbarSlot(inventory: Inventory, index: Int, x: Int, y: Int): Slot =
        Slot(inventory, index, x, y, Slot.Section.HOTBAR)
}
