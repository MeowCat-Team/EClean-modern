package org.meowcat.eclean.common.api

import net.kyori.adventure.text.Component

/** Sends parsed Adventure components to players/command senders. */
interface MessageSender {
    fun sendPlayer(playerId: String, component: Component)
    fun sendConsole(component: Component)
    fun sendCommandSender(senderId: String, component: Component)
    fun broadcast(component: Component)

    /**
     * Render on the player's owning thread with their locale, or skip delivery if rendering returns null.
     * Locale-aware adapters should override this; the default renders in the server language.
     */
    fun sendPlayerLocalized(playerId: String, render: (String?) -> Component?) {
        render(null)?.let { sendPlayer(playerId, it) }
    }

    /** Render per player and with null locale for the console. A null component skips that recipient. */
    fun broadcastLocalized(render: (String?) -> Component?) {
        render(null)?.let(::broadcast)
    }
}
