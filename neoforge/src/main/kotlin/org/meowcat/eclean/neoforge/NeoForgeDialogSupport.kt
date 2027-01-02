package org.meowcat.eclean.neoforge

import net.neoforged.neoforge.common.NeoForge

internal object NeoForgeDialogSupport {
    private const val EVENT = "net.neoforged.neoforge.event.entity.player.CustomClickActionEvent"
    private const val LISTENER = "org.meowcat.eclean.neoforge.NeoForgeDialogEventHandler"
    private val loader = NeoForgeDialogSupport::class.java.classLoader

    val nativeFallback: Boolean = try {
        Class.forName(EVENT, false, loader)
        false
    } catch (_: ClassNotFoundException) {
        true
    }

    fun registerOptionalListener() {
        if (nativeFallback) return
        // Do not link the listener's event signature at all on older NeoForge releases.
        val listener = Class.forName(LISTENER, true, loader).getConstructor().newInstance()
        NeoForge.EVENT_BUS.register(listener)
    }
}
