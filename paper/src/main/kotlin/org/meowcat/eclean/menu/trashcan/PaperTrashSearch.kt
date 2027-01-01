package org.meowcat.eclean.menu.trashcan

import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.bukkit.inventory.Inventory
import org.meowcat.eclean.feature.trashcan.ItemSearch
import org.meowcat.eclean.feature.trashcan.ItemSearchCandidate
import org.meowcat.eclean.feature.trashcan.ItemSearchLanguages
import org.meowcat.eclean.feature.trashcan.ItemSearchResult
import org.meowcat.eclean.lang.MLang
import org.meowcat.eclean.platform.FoliaDetector
import org.meowcat.eclean.platform.Schedulers
import org.meowcat.eclean.platform.captureLocale
import org.meowcat.eclean.ui.UiMenu
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

internal interface PaperTrashSearchScreen {
    fun showInput(player: Player, initial: String, submit: (String) -> Unit, cancel: () -> Unit)
    fun showChoices(player: Player, heading: String, items: List<ItemSearchCandidate>, select: (ItemSearchCandidate) -> Unit,
                    retry: () -> Unit, cancel: () -> Unit)
    fun dismiss(player: Player) = Unit
    fun forget(player: Player) = Unit
    fun owns(player: Player, inventory: Inventory): Boolean = false
}

/** One screen/response at a time. Only a current page may reopen the inventory. */
internal class PaperTrashSearch(
    private val currentMenu: (Player) -> UiMenu?,
    private val openMenu: (UiMenu, Player) -> Unit,
    private val screenOverride: () -> PaperTrashSearchScreen?,
) {
    private class Search(val player: Player, val menu: TrashcanMenu, val screen: PaperTrashSearchScreen) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(TIMEOUT_SECONDS)
        val world = player.world.uid
    }

    private class Page(val search: Search) {
        // Read and written only on the owning player scheduler.
        var used = false
        val player get() = search.player
        val menu get() = search.menu
        val screen get() = search.screen
    }

    private val active = ConcurrentHashMap<UUID, Page>()
    private val preferredScreen: PaperTrashSearchScreen by lazy {
        // Older Paper builds do not link any of the Dialog types. Keep them in a separate class.
        try {
            Class.forName("io.papermc.paper.dialog.Dialog", false, Player::class.java.classLoader)
            DialogTrashSearchScreen
        } catch (_: ClassNotFoundException) {
            LegacyTrashSearchScreen
        }
    }

    fun begin(player: Player, menu: TrashcanMenu) {
        if (currentMenu(player) !== menu || !menu.canSearch(player)) return
        val page = Page(Search(player, menu, screenOverride() ?: preferredScreen))
        val id = player.uniqueId
        active[id] = page
        // The compass click is still dispatching; changing inventories here would be unsafe.
        Schedulers.runLaterForEntity(player, 1) {
            if (active[id] !== page) return@runLaterForEntity
            if (!player.isOnline || currentMenu(player) !== menu || player.openInventory.topInventory != menu.inventory || !menu.canSearch(player)) {
                active.remove(id, page)
                return@runLaterForEntity
            }
            player.closeInventory()
            if (active[id] === page) showInput(page, menu.searchInitial())
        }
        Schedulers.runLaterForEntity(player, TIMEOUT_TICKS) {
            val current = active[id]
            if (current?.search === page.search && active.remove(id, current)) current.screen.dismiss(player)
        }
    }

    private fun showInput(page: Page, initial: String) {
        page.screen.showInput(page.player, initial, { submitted -> respond(page) { search(page, submitted) } },
            { respond(page) { finish(page) } })
    }

    private fun search(page: Page, query: String) {
        val player = page.player
        page.screen.dismiss(player)
        val candidates = page.menu.searchCandidates()
        // Read Bukkit/store state here; loading the locale and scoring use only snapshots off-thread.
        val locale = player.captureLocale() ?: "en_us"
        Schedulers.runAsync {
            val result = ItemSearch.find(query, candidates, ItemSearchLanguages.names(locale), ItemSearchLanguages.names("en_us"))
            Schedulers.runForEntity(player) {
                if (!valid(page)) return@runForEntity
                when (result) {
                    ItemSearchResult.Empty -> showResults(page, query, "empty", emptyList())
                    ItemSearchResult.NotFound -> showResults(page, query, "not_found", emptyList())
                    is ItemSearchResult.Matches -> {
                        val single = result.items.singleOrNull()
                        if (single != null) select(page, query, single)
                        else showResults(page, query, "matches", result.items)
                    }
                    is ItemSearchResult.Suggestions -> showResults(page, query, "suggestions", result.items)
                }
            }
        }
    }

    private fun showResults(previous: Page, query: String, state: String, allItems: List<ItemSearchCandidate>) {
        val items = allItems.take(MAX_CHOICES)
        val text = MLang.forLocale(previous.player.captureLocale())
        val heading = text["$MESSAGES.$state"] + if (allItems.size > items.size) "\n" + text["$MESSAGES.limited"] else ""
        advance(previous) { page ->
            page.screen.showChoices(page.player, heading, items, { item ->
                if (item in items) respond(page) { select(page, query, item) }
            }, { respond(page) { advance(page) { showInput(it, query.takeIf { it.length <= MAX_INPUT } ?: "") } } },
                { respond(page) { finish(page) } })
        }
    }

    private fun select(page: Page, query: String, item: ItemSearchCandidate) {
        // Another player may have taken or expired this type while this screen was open.
        if (page.menu.searchCandidates().any { it.id == item.id }) finish(page, item)
        else showResults(page, query, "not_found", emptyList())
    }

    private fun advance(previous: Page, render: (Page) -> Unit) {
        val next = Page(previous.search)
        if (active.replace(previous.player.uniqueId, previous, next)) {
            previous.screen.dismiss(previous.player)
            if (active[previous.player.uniqueId] === next) render(next)
        }
    }

    private fun finish(page: Page, item: ItemSearchCandidate? = null) {
        if (!active.remove(page.player.uniqueId, page)) return
        page.screen.dismiss(page.player)
        if (item != null) page.menu.applySearchItem(item)
        openMenu(page.menu, page.player)
    }

    private fun respond(page: Page, action: () -> Unit) {
        Schedulers.runForEntity(page.player) {
            if (page.used || !valid(page)) return@runForEntity
            page.used = true
            action()
        }
    }

    private fun valid(page: Page): Boolean {
        val player = page.player
        if (active[player.uniqueId] !== page) return false
        if (player.isOnline && !player.isDead && player.world.uid == page.search.world &&
            currentMenu(player) == null && page.menu.canSearch(player) &&
            System.nanoTime() - page.search.deadline < 0) return true
        if (active.remove(player.uniqueId, page) && player.isOnline) page.screen.dismiss(player)
        return false
    }

    fun onInventoryOpen(player: Player, inventory: Inventory) {
        val page = active[player.uniqueId] ?: return
        if (!page.screen.owns(player, inventory)) active.remove(player.uniqueId, page)
    }

    fun dismiss(player: Player) {
        active.remove(player.uniqueId)?.screen?.dismiss(player)
    }

    fun forget(player: Player) {
        active.remove(player.uniqueId)?.screen?.forget(player)
    }

    fun closeAll() = drain { page ->
        Schedulers.runForEntity(page.player) {
            if (active[page.player.uniqueId] == null) page.screen.dismiss(page.player)
        }
    }

    fun shutdown() = drain { page ->
        if (!FoliaDetector.isFolia() || Bukkit.isOwnedByCurrentRegion(page.player)) page.screen.dismiss(page.player)
        else page.screen.forget(page.player)
    }

    private fun drain(handle: (Page) -> Unit) {
        active.keys.toList().forEach { id -> active.remove(id)?.let(handle) }
    }

    companion object {
        private const val TIMEOUT_SECONDS = 60L
        const val TIMEOUT_TICKS = 20L * TIMEOUT_SECONDS
        const val MAX_INPUT = ItemSearch.MAX_QUERY_LENGTH
        const val MESSAGES = "menu.trashcan.search.dialog"
        private const val MAX_CHOICES = 5
    }
}
