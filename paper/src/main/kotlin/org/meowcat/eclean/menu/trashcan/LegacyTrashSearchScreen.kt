package org.meowcat.eclean.menu.trashcan

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextDecoration
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.inventory.ClickType
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryCloseEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.event.inventory.InventoryType
import org.bukkit.event.inventory.PrepareAnvilEvent
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.InventoryView
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.MenuType
import org.meowcat.eclean.feature.trashcan.ItemSearch
import org.meowcat.eclean.feature.trashcan.ItemSearchCandidate
import org.meowcat.eclean.lang.MLang
import org.meowcat.eclean.platform.Schedulers
import org.meowcat.eclean.platform.captureLocale
import org.meowcat.eclean.ui.menuText
import org.meowcat.eclean.util.miniMessage
import java.util.Collections
import java.util.UUID
import java.util.WeakHashMap
import java.util.concurrent.ConcurrentHashMap

/** Private inventory-based search for Paper versions before the Dialog API. */
internal object LegacyTrashSearchScreen : PaperTrashSearchScreen, Listener {
    private const val INPUT_SLOT = 0
    private const val RESULT_SLOT = 2
    private const val ANVIL_NAME_LIMIT = 50 // Vanilla measures UTF-16 code units.

    private class Session(
        val inventory: Inventory,
        val locale: String?,
        val cancel: () -> Unit,
        val action: (Int) -> (() -> Unit)?,
    ) {
        // Read and written only on the owning player's tick thread.
        var claimed = false
    }

    private val active = ConcurrentHashMap<UUID, Session>()

    // These guards outlive callbacks so forget() can retire a session from any thread without
    // removing the click/close protection from an inventory the player may still be viewing.
    private val protectedInventories = Collections.synchronizedMap(WeakHashMap<Inventory, UUID>())

    override fun showInput(player: Player, initial: String, submit: (String) -> Unit, cancel: () -> Unit) {
        val locale = player.captureLocale()
        val view = MenuType.ANVIL.builder().checkReachable(false).title(label(locale, "title")).build(player)
        val seed = initial.take(ANVIL_NAME_LIMIT).let {
            if (it.lastOrNull()?.isHighSurrogate() == true) it.dropLast(1) else it
        }
        val session = Session(view.topInventory, locale, cancel) { slot ->
            if (slot != RESULT_SLOT) null else {
                // Capture the value at click time, not after a possible subsequent rename or close.
                val query = view.renameText ?: seed
                val send: () -> Unit = { submit(query) }
                send
            }
        }
        if (open(player, session) { player.openInventory(view) }) {
            view.topInventory.setItem(INPUT_SLOT, item(Material.PAPER, Component.text(seed), label(locale, "query")))
        }
    }

    override fun showChoices(
        player: Player,
        heading: String,
        items: List<ItemSearchCandidate>,
        select: (ItemSearchCandidate) -> Unit,
        retry: () -> Unit,
        cancel: () -> Unit,
    ) {
        val choices = items.take(ItemSearch.MAX_MATCHES)
        val size = ((choices.size + 3 + 8) / 9) * 9
        val retrySlot = size - 3
        val cancelSlot = size - 1
        val locale = player.captureLocale()
        val inventory = Bukkit.createInventory(null, size, miniMessage.deserialize(menuText(heading)))
        val session = Session(inventory, locale, cancel) { slot ->
            when (slot) {
                retrySlot -> retry
                cancelSlot -> cancel
                else -> choices.getOrNull(slot)?.let { candidate -> { select(candidate) } }
            }
        }
        if (!open(player, session) { player.openInventory(inventory) }) return
        for ((slot, candidate) in choices.withIndex()) {
            val icon = Material.matchMaterial(candidate.id)?.takeIf { it.isItem && !it.isAir } ?: Material.PAPER
            inventory.setItem(slot, item(icon, Component.translatable(candidate.translationKey), Component.text(candidate.id, NamedTextColor.GRAY)))
        }
        inventory.setItem(retrySlot, item(Material.WRITABLE_BOOK, label(locale, "retry")))
        inventory.setItem(cancelSlot, item(Material.BARRIER, label(locale, "cancel")))
    }

    override fun owns(player: Player, inventory: Inventory): Boolean = protectedInventories[inventory] == player.uniqueId

    override fun dismiss(player: Player) {
        forget(player)
        val inventory: Inventory? = player.openInventory.topInventory
        if (inventory != null && clearProtectedInventory(player, inventory)) player.closeInventory()
    }

    override fun forget(player: Player) {
        active.remove(player.uniqueId)
    }

    private inline fun open(player: Player, session: Session, openInventory: () -> Unit): Boolean {
        dismiss(player)
        active[player.uniqueId] = session
        protectedInventories[session.inventory] = player.uniqueId
        var opened = false
        try {
            openInventory()
            opened = player.openInventory.topInventory == session.inventory
            if (opened && active[player.uniqueId] !== session) {
                dismiss(player)
                opened = false
            }
        } finally {
            if (!opened) {
                // If another plugin blocks InventoryOpenEvent there are no synthetic items yet.
                protectedInventories.remove(session.inventory, player.uniqueId)
                defer(player, session, session.cancel)
            }
        }
        return opened
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    fun onPrepare(event: PrepareAnvilEvent) {
        val player = event.view.player as? Player ?: return
        val inventory = event.view.topInventory
        if (!owns(player, inventory)) return

        // Replace the native repair/rename output. Paper 1.21.5/6 calls this event after the
        // native result/cost calculation, including when the text is unchanged or blank.
        val hasInput = inventory.getItem(INPUT_SLOT)?.type == Material.PAPER
        val session = active[player.uniqueId]
        event.result = if (hasInput && session != null && session.inventory == inventory) {
            item(Material.PAPER, label(session.locale, "submit"))
        } else null
        event.view.repairItemCountCost = 0
        event.view.repairCost = 0
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    fun onClick(event: InventoryClickEvent) {
        val player = event.whoClicked as? Player ?: return
        val inventory = event.view.topInventory
        if (!owns(player, inventory)) return
        val wasCancelled = event.isCancelled
        event.isCancelled = true // Includes the bottom inventory, outside, swaps, drops, and collect-to-cursor.
        if (wasCancelled || (event.click != ClickType.LEFT && event.click != ClickType.RIGHT)) return
        if (event.rawSlot !in 0 until inventory.size) return
        val session = active[player.uniqueId]?.takeIf { it.inventory == inventory } ?: return
        session.action(event.rawSlot)?.let { defer(player, session, it) }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    fun onDrag(event: InventoryDragEvent) {
        val player = event.whoClicked as? Player ?: return
        if (owns(player, event.view.topInventory)) event.isCancelled = true
    }

    @EventHandler(priority = EventPriority.LOWEST)
    fun onClose(event: InventoryCloseEvent) {
        val player = event.player as? Player ?: return
        val inventory = event.view.topInventory
        if (!clearProtectedInventory(player, inventory)) return
        val session = active[player.uniqueId]?.takeIf { it.inventory == inventory } ?: return
        if (event.reason == InventoryCloseEvent.Reason.PLAYER) defer(player, session, session.cancel)
        else active.remove(player.uniqueId, session)
    }

    private fun clearProtectedInventory(player: Player, inventory: Inventory): Boolean {
        if (!protectedInventories.remove(inventory, player.uniqueId)) return false
        // ServerPlayer fires InventoryCloseEvent before ItemCombinerMenu.removed() returns
        // its inputs to the player. Clearing slot 0 triggers preparation again, so remove
        // the guard first to stop installing outputs and wipe the result slot last.
        if (inventory.type == InventoryType.ANVIL) {
            inventory.clear(INPUT_SLOT)
            inventory.clear(1)
            inventory.clear(RESULT_SLOT)
        } else inventory.clear()
        return true
    }

    private fun defer(player: Player, session: Session, action: () -> Unit) {
        if (active[player.uniqueId] !== session || session.claimed) return
        session.claimed = true
        Schedulers.runLaterForEntity(player, 1) {
            if (active.remove(player.uniqueId, session) && player.isOnline) action()
        }
    }

    private fun label(locale: String?, key: String) = miniMessage.deserialize(menuText(MLang.getFor(locale, "${PaperTrashSearch.MESSAGES}.$key")))

    private fun item(material: Material, name: Component, lore: Component? = null) = ItemStack(material).apply {
        editMeta { meta ->
            meta.customName(name.decoration(TextDecoration.ITALIC, false))
            if (lore != null) meta.lore(listOf(lore.decoration(TextDecoration.ITALIC, false)))
        }
    }
}
