package org.meowcat.eclean.menu.dense

import org.bukkit.Material
import org.bukkit.Sound
import org.bukkit.enchantments.Enchantment
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemFlag
import org.meowcat.eclean.PL
import org.meowcat.eclean.command.PermissionNode
import org.meowcat.eclean.command.hasPermission
import org.meowcat.eclean.lang.MLang
import org.meowcat.eclean.ui.PageButton
import org.meowcat.eclean.ui.UiButton
import org.meowcat.eclean.ui.UiMenu
import org.meowcat.eclean.ui.buildItemStack
import org.meowcat.eclean.ui.menuSpacer

class DenseMenu(data: MutableList<EntityInfo>, internal val locale: String? = null) :
    UiMenu(PL, MLang.getFor(locale, "menu.dense.title"), 6, true) {
    private val text = MLang.forLocale(locale)
    val zone = DenseZone(this, data)
    var temp = false

    override fun isAllowed(player: Player): Boolean = player.hasPermission(PermissionNode.SHOW)

    private val prev = PageButton(
        isNext = false,
        hasPage = { zone.hasPrev },
        currentPage = { zone.page },
        totalPages = { zone.pager.totalPages },
        pageAction = { zone.prevPage() },
        refresh = { updateIcon() },
        name = text["menu.dense.prev.name"],
        lore = text["menu.dense.prev.lore"].lines(),
        text = text,
    )
    private val next = PageButton(
        isNext = true,
        hasPage = { zone.hasNext },
        currentPage = { zone.page },
        totalPages = { zone.pager.totalPages },
        pageAction = { zone.nextPage() },
        refresh = { updateIcon() },
        name = text["menu.dense.next.name"],
        lore = text["menu.dense.next.lore"].lines(),
        text = text,
    )

    init {
        val spacer = menuSpacer()
        initSlots(
            listOf(
                "         ",
                "         ",
                "         ",
                "         ",
                "         ",
                "##p#t#n##",
            )
        ) { char ->
            when (char) {
                '#' -> spacer
                'p' -> prev.button
                'n' -> next.button
                't' -> {
                    var item = createTempItem()
                    UiButton(
                        initialItem = item,
                        onClickHandler = { event ->
                            temp = !temp
                            val player = event.whoClicked as Player
                            player.playSound(player.location, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1F, 1F)
                            updateIcon()
                            true
                        },
                        updateItemHandler = {
                            item = createTempItem()
                            it.setItem(item)
                        },
                    )
                }
                else -> null
            }
        }
        addPager(zone.pager)
    }

    private fun createTempItem() = buildItemStack(
        Material.PAPER,
        1,
        text["menu.dense.temp.name"],
        text["menu.dense.temp.lore", "status" to org.meowcat.eclean.util.RichText(text["menu.dense.temp.status.$temp"])].lines(),
    ) {
        if (temp) {
            addEnchant(Enchantment.UNBREAKING, 1, true)
            addItemFlags(ItemFlag.HIDE_ENCHANTS)
        }
    }
}
