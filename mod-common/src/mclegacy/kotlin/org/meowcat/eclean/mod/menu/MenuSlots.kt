package org.meowcat.eclean.mod.menu

import net.minecraft.world.Container
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.ItemStack

// Minecraft 26.1.2 through 26.3 construct slots from container, index and coordinates only.
// Display slots never accept or surrender items.

internal fun newDisplaySlot(container: Container, index: Int, x: Int, y: Int): Slot =
    object : Slot(container, index, x, y) {
        override fun mayPlace(stack: ItemStack): Boolean = false
        override fun mayPickup(player: Player): Boolean = false
    }

internal fun newInventorySlot(inventory: Inventory, index: Int, x: Int, y: Int): Slot =
    Slot(inventory, index, x, y)

internal fun newHotbarSlot(inventory: Inventory, index: Int, x: Int, y: Int): Slot =
    Slot(inventory, index, x, y)
