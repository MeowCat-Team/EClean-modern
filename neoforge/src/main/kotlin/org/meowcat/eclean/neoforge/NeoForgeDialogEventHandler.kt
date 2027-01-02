package org.meowcat.eclean.neoforge

import net.neoforged.bus.api.EventPriority
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.neoforge.event.entity.player.CustomClickActionEvent
import org.meowcat.eclean.mod.ECleanMod

/** Loaded only when NeoForge provides the event. Preserve its native ordering and cancellation. */
internal class NeoForgeDialogEventHandler {
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    fun onDialogResponse(event: CustomClickActionEvent) {
        val player = event.player ?: return
        if (ECleanMod.handleDialogAction(player, event.identifier, event.payload)) event.isCanceled = true
    }
}
