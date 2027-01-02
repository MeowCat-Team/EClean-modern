package org.meowcat.eclean.mod.compat.legacy

import com.mojang.brigadier.arguments.ArgumentType
import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.suggestion.SuggestionProvider
import com.mojang.brigadier.suggestion.Suggestions
import com.mojang.brigadier.suggestion.SuggestionsBuilder
import net.minecraft.commands.CommandSourceStack
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.Container
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.ItemStack
import org.meowcat.eclean.mod.compat.NativeBridge
import java.util.concurrent.CompletableFuture

internal class LegacyNativeBridge : NativeBridge {
    override fun greedyStringArgument(): ArgumentType<String> = StringArgumentType.greedyString()

    override fun commandSuggestion(
        generate: (ServerPlayer?, SuggestionsBuilder) -> CompletableFuture<Suggestions>,
    ): SuggestionProvider<CommandSourceStack> =
        SuggestionProvider { context, builder -> generate(context.source.player, builder) }

    override fun newDisplaySlot(container: Container, index: Int, x: Int, y: Int): Slot =
        object : Slot(container, index, x, y) {
            override fun mayPlace(stack: ItemStack): Boolean = false
            override fun mayPickup(player: Player): Boolean = false
        }

    override fun newInventorySlot(inventory: Inventory, index: Int, x: Int, y: Int): Slot =
        Slot(inventory, index, x, y)

    override fun newHotbarSlot(inventory: Inventory, index: Int, x: Int, y: Int): Slot =
        Slot(inventory, index, x, y)
}
