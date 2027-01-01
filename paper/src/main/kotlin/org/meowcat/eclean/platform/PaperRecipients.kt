package org.meowcat.eclean.platform

import net.kyori.adventure.text.Component
import org.bukkit.Bukkit
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player

/** Read only on the sender's owner thread (e.g. during command or inventory event dispatch). */
internal fun CommandSender.captureLocale(): String? = (this as? Player)?.locale()?.toLanguageTag()

internal fun Player.isOnOwnerThread(): Boolean =
    if (FoliaDetector.isFolia()) Bukkit.isOwnedByCurrentRegion(this) else Bukkit.isPrimaryThread()

/** Do not inspect the recipient or render recipient-specific text until the entity owns the work. */
internal fun Player.onOwnerThread(action: () -> Unit) {
    if (isOnOwnerThread()) action() else Schedulers.runForEntity(this, action)
}

internal fun CommandSender.deliver(component: Component) {
    if (this is Player) onOwnerThread { if (isOnline) sendMessage(component) }
    else sendMessage(component)
}
