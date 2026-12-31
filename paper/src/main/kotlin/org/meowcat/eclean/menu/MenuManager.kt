package org.meowcat.eclean.menu

import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.inventory.InventoryCloseEvent
import org.bukkit.event.inventory.InventoryOpenEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.meowcat.eclean.PL
import org.meowcat.eclean.menu.trashcan.PaperTrashSearch
import org.meowcat.eclean.menu.trashcan.PaperTrashSearchScreen
import org.meowcat.eclean.menu.trashcan.TrashcanMenu
import org.meowcat.eclean.platform.Schedulers
import org.meowcat.eclean.platform.FoliaDetector
import org.meowcat.eclean.ui.UiMenu
import java.util.concurrent.ConcurrentHashMap

object MenuManager : Listener {
    @EventHandler
    fun onJoin(event: org.bukkit.event.player.PlayerJoinEvent) {
        PL.services.temporaryReturnService.handleJoin(event.player)
    }
    private val openMenus = ConcurrentHashMap<Player, UiMenu>()
    internal var searchScreenOverride: PaperTrashSearchScreen? = null
    private val trashSearch = PaperTrashSearch(::getOpenMenu, ::openMenu) { searchScreenOverride }

    fun openMenu(menu: UiMenu, player: Player) {
        trashSearch.dismiss(player)
        val previous = openMenus.remove(player)
        if (previous != null) {
            previous.unregister()
            player.closeInventory()
        }
        openMenus[player] = menu
        menu.open(player)
    }

    fun getOpenMenu(player: Player): UiMenu? = openMenus[player]

    fun hasOpenMenus(): Boolean = openMenus.isNotEmpty()

    fun forEachOpenMenu(action: (UiMenu) -> Unit) {
        openMenus.values.toList().forEach(action)
    }

    fun refreshTrashcanMenus() {
        openMenus.entries.toList().forEach { (player, menu) ->
            if (menu is TrashcanMenu) {
                Schedulers.runForEntity(player) {
                    if (openMenus[player] !== menu || !player.isOnline) return@runForEntity
                    menu.rebuildDisplayData()
                    menu.updateIcon()
                }
            }
        }
    }

    fun closeMenus() {
        trashSearch.closeAll()
        for ((player, menu) in HashMap(openMenus)) {
            Schedulers.runForEntity(player) {
                if (!openMenus.remove(player, menu)) return@runForEntity
                if (player.openInventory.topInventory == menu.inventory) player.closeInventory()
                menu.unregister()
            }
        }
    }

    fun shutdown() {
        // onDisable cannot enqueue tasks for the now-disabled plugin. Paper invokes it on
        // the main thread; Folia only permits direct UI access for regions we currently own.
        trashSearch.shutdown()
        var unownedMenus = 0
        for ((player, menu) in HashMap(openMenus)) {
            if (!openMenus.remove(player, menu)) continue
            if (!FoliaDetector.isFolia() || Bukkit.isOwnedByCurrentRegion(player)) {
                if (player.openInventory.topInventory == menu.inventory) player.closeInventory()
            } else {
                unownedMenus++
            }
            menu.unregister()
        }
        if (unownedMenus > 0) {
            PL.logger.warning("Could not close $unownedMenus menu(s) owned by other Folia regions during disable. " +
                "Hot-unloading is unsupported; stop the server instead.")
        }
    }

    @EventHandler
    fun onPlayerQuit(event: PlayerQuitEvent) {
        trashSearch.forget(event.player)
        openMenus.remove(event.player)?.unregister()
        PL.services.temporaryReturnService.handleQuit(event.player)
    }

    internal fun beginSearch(player: Player, menu: TrashcanMenu) = trashSearch.begin(player, menu)

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onInventoryOpen(event: InventoryOpenEvent) {
        val player = event.player as? Player ?: return
        trashSearch.onInventoryOpen(player, event.inventory)
    }

    @EventHandler
    fun onInventoryClose(event: InventoryCloseEvent) {
        val player = event.player as? Player ?: return
        val menu = openMenus[player]
        if (menu != null && menu.inventory == event.inventory) {
            if (openMenus.remove(player, menu)) menu.unregister()
        }
    }
}
