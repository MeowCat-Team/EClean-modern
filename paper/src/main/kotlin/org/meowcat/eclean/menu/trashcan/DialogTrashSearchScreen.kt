package org.meowcat.eclean.menu.trashcan

import io.papermc.paper.dialog.Dialog
import io.papermc.paper.dialog.DialogResponseView
import io.papermc.paper.registry.data.dialog.ActionButton
import io.papermc.paper.registry.data.dialog.DialogBase
import io.papermc.paper.registry.data.dialog.action.DialogAction
import io.papermc.paper.registry.data.dialog.body.DialogBody
import io.papermc.paper.registry.data.dialog.input.DialogInput
import io.papermc.paper.registry.data.dialog.type.DialogType
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.event.ClickCallback
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.entity.Player
import org.meowcat.eclean.feature.trashcan.ItemSearchCandidate
import org.meowcat.eclean.lang.MLang
import org.meowcat.eclean.platform.captureLocale
import org.meowcat.eclean.ui.menuText
import org.meowcat.eclean.util.miniMessage
import java.time.Duration

/** Dialog types are not present on Paper 1.21.5/1.21.6. Load this backend only when supported. */
internal object DialogTrashSearchScreen : PaperTrashSearchScreen {
    private const val QUERY = "query"
    private const val PANEL_WIDTH = 280
    private val callbackOptions = ClickCallback.Options.builder().uses(1).lifetime(Duration.ofSeconds(60)).build()

    override fun showInput(player: Player, initial: String, submit: (String) -> Unit, cancel: () -> Unit) {
        val locale = player.captureLocale()
        val base = base(locale).body(listOf(DialogBody.plainMessage(text(locale, "hint"), PANEL_WIDTH))).inputs(listOf(
            DialogInput.text(QUERY, text(locale, "query")).width(PANEL_WIDTH).initial(initial)
                .maxLength(PaperTrashSearch.MAX_INPUT).build(),
        )).build()
        val search = button(player, text(locale, "submit"), 132) { response -> submit(response.getText(QUERY).orEmpty()) }
        val back = button(player, text(locale, "cancel"), 132) { cancel() }
        show(player, base, DialogType.multiAction(listOf(search), back, 1))
    }

    override fun showChoices(player: Player, heading: String, items: List<ItemSearchCandidate>, select: (ItemSearchCandidate) -> Unit,
                             retry: () -> Unit, cancel: () -> Unit) {
        val locale = player.captureLocale()
        val base = base(locale).body(listOf(DialogBody.plainMessage(miniMessage.deserialize(menuText(heading)), PANEL_WIDTH))).build()
        val buttons = items.map { item ->
            val name = Component.translatable(item.translationKey, item.id)
                .append(Component.text("  ·  ${item.id}", NamedTextColor.GRAY))
            button(player, name, PANEL_WIDTH, Component.text(item.id)) { select(item) }
        } + button(player, text(locale, "retry"), PANEL_WIDTH) { retry() }
        val back = button(player, text(locale, "cancel"), 132) { cancel() }
        show(player, base, DialogType.multiAction(buttons, back, 1))
    }

    private fun base(locale: String?) = DialogBase.builder(text(locale, "title")).canCloseWithEscape(true)
        .pause(false).afterAction(DialogBase.DialogAfterAction.CLOSE)

    private fun show(player: Player, base: DialogBase, type: DialogType) {
        player.showDialog(Dialog.create { factory -> factory.empty().base(base).type(type) })
    }

    private fun button(player: Player, label: Component, width: Int, tooltip: Component? = null,
                       action: (DialogResponseView) -> Unit): ActionButton =
        ActionButton.create(label, tooltip, width, DialogAction.customClick({ response, audience ->
            if (audience === player) action(response)
        }, callbackOptions))

    private fun text(locale: String?, key: String) = miniMessage.deserialize(menuText(MLang.getFor(locale, "${PaperTrashSearch.MESSAGES}.$key")))
}
