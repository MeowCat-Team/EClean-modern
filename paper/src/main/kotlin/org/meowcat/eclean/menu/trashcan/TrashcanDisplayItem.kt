package org.meowcat.eclean.menu.trashcan

import org.bukkit.inventory.ItemStack
import org.meowcat.eclean.config.Config
import org.meowcat.eclean.feature.trashcan.TrashcanEntry
import org.meowcat.eclean.lang.MLang
import org.meowcat.eclean.lang.PaperLanguage
import org.meowcat.eclean.ui.UiDisplayable
import org.meowcat.eclean.ui.editItemMeta
import org.meowcat.eclean.util.miniMessage

class TrashcanDisplayItem(
    val entry: TrashcanEntry,
    private val text: PaperLanguage = MLang.forLocale(null),
) : UiDisplayable {
    override var needUpdate = true
    override lateinit var item: ItemStack

    override fun update() {
        item = generateItem()
        needUpdate = false
    }

    private fun generateItem() = entry.prototype.clone().editItemMeta {
        val existingLore = lore() ?: mutableListOf()
        val newLines = mutableListOf<String>().apply {
            addAll(
                text["menu.trashcan.item.lore", "amount" to entry.count]
                    .removeSuffix("\n")
                    .lines()
            )
            val remainingSeconds = entry.deadline
                .takeIf { it != Long.MAX_VALUE }
                ?.let { maxOf(0, (it - System.currentTimeMillis()) / 1000) }
            if (remainingSeconds != null && Config.current.trashcan.stacking.showRemainingTimeInLore) {
                add(text["menu.trashcan.item.expire", "expire" to org.meowcat.eclean.util.RichText(text.duration(remainingSeconds))])
            }
        }
        existingLore.addAll(newLines.map { miniMessage.deserialize(org.meowcat.eclean.ui.menuText(it)) })
        lore(existingLore)
    }.apply { amount = 1 }

    val prototype get() = entry.prototype
    val stackType get() = entry.prototype.type
}
