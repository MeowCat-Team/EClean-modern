package org.meowcat.eclean.mod.menu

import net.minecraft.core.Holder
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.IntTag
import net.minecraft.nbt.StringTag
import net.minecraft.nbt.Tag
import net.minecraft.network.chat.ClickEvent
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.server.dialog.ActionButton
import net.minecraft.server.dialog.CommonButtonData
import net.minecraft.server.dialog.CommonDialogData
import net.minecraft.server.dialog.DialogAction
import net.minecraft.server.dialog.Input
import net.minecraft.server.dialog.MultiActionDialog
import net.minecraft.server.dialog.action.Action
import net.minecraft.server.dialog.action.CustomAll
import net.minecraft.server.dialog.action.StaticAction
import net.minecraft.server.dialog.body.PlainMessage
import net.minecraft.server.dialog.input.TextInput
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import org.meowcat.eclean.feature.trashcan.ItemSearch
import org.meowcat.eclean.feature.trashcan.ItemSearchCandidate
import org.meowcat.eclean.feature.trashcan.ItemSearchLanguages
import org.meowcat.eclean.feature.trashcan.ItemSearchResult
import org.meowcat.eclean.mod.platform.ecleanLocale
import java.util.Optional
import java.util.UUID
import java.util.concurrent.TimeUnit

/** One server-thread-owned, single-use dialog stage per player. No chat or commands carry the query. */
internal class ModTrashSearch(private val manager: ModMenuManager) {
    private sealed interface Stage {
        data object Query : Stage
        data object Processing : Stage
        data class Results(val query: String, val ids: List<String>) : Stage
    }

    private class Session(
        val player: ServerPlayer,
        val screen: TrashcanScreen,
        val level: ServerLevel,
        val stage: Stage,
        val text: ModMenuText,
    ) {
        val token: String = UUID.randomUUID().toString()
        val openedAt: Long = System.nanoTime()
    }

    private val sessions = HashMap<UUID, Session>()

    fun open(player: ServerPlayer, screen: TrashcanScreen) = showQuery(player, screen, screen.searchQuery)

    fun remove(playerId: UUID) { sessions.remove(playerId) }
    fun clear() { sessions.clear() }

    fun tick() {
        if (sessions.isEmpty()) return
        val now = System.nanoTime()
        sessions.values.removeIf { !valid(it, now) }
    }

    fun respond(player: ServerPlayer, payload: Tag?) {
        val session = sessions[player.uuid] ?: return
        if (session.stage == Stage.Processing) return
        val response = TrashSearchAction.read(payload) ?: return
        if (session.player !== player || session.token != response.token) return
        if (!valid(session, System.nanoTime())) {
            remove(player.uuid)
            return
        }

        val screen = session.screen
        val stage = session.stage
        val action = response.action
        when {
            action == TrashSearchAction.CANCEL -> {
                remove(player.uuid)
                manager.openScreen(player, screen)
            }
            action == TrashSearchAction.SUBMIT && stage is Stage.Query -> {
                val query = response.query ?: return
                search(player, screen, query.trim())
            }
            action == TrashSearchAction.RETRY && stage is Stage.Results -> {
                remove(player.uuid)
                showQuery(player, screen, stage.query)
            }
            action >= TrashSearchAction.FIRST_CHOICE && stage is Stage.Results -> {
                val id = stage.ids.getOrNull(action - TrashSearchAction.FIRST_CHOICE) ?: return
                remove(player.uuid)
                applyOrRetry(player, screen, id, stage.query)
            }
        }
    }

    private fun valid(session: Session, now: Long): Boolean {
        val player = session.player
        return now - session.openedAt < SESSION_NANOS && manager.online(player) && player.isAlive &&
            player.level() === session.level && player.containerMenu === player.inventoryMenu && session.screen.allowed(player)
    }

    private fun search(player: ServerPlayer, screen: TrashcanScreen, query: String) {
        val playerId = player.uuid
        val locale = player.ecleanLocale()
        val candidates = screen.searchCandidates()
        val processing = session(player, screen, Stage.Processing)
        sessions[playerId] = processing
        // Only immutable search data crosses to the worker. Loading translations and ranking don't touch Minecraft.
        manager.scheduler.runAsync {
            val result = ItemSearch.find(query, candidates, ItemSearchLanguages.names(locale), ItemSearchLanguages.names("en_us"))
            manager.scheduler.runForEntity(playerId.toString()) completion@{
                if (sessions[playerId] !== processing) return@completion
                remove(playerId)
                if (valid(processing, System.nanoTime())) completeSearch(player, screen, query, result)
            }
        }
    }

    private fun completeSearch(player: ServerPlayer, screen: TrashcanScreen, query: String, result: ItemSearchResult) {
        when (result) {
            ItemSearchResult.Empty -> showQuery(player, screen, query, "empty")
            is ItemSearchResult.Matches -> {
                val only = result.items.singleOrNull()
                if (only != null) applyOrRetry(player, screen, only.id, query)
                else showResults(player, screen, query, "matches", result.items)
            }
            is ItemSearchResult.Suggestions -> showResults(player, screen, query, "suggestions", result.items)
            ItemSearchResult.NotFound -> showResults(player, screen, query, "not_found")
        }
    }

    private fun applyOrRetry(player: ServerPlayer, screen: TrashcanScreen, id: String, query: String) {
        if (screen.applySearch(id, query)) manager.openScreen(player, screen)
        else showResults(player, screen, query, "not_found")
    }

    private fun showQuery(player: ServerPlayer, screen: TrashcanScreen, query: String, feedback: String? = null) {
        val session = session(player, screen, Stage.Query)
        val body = listOfNotNull(feedback, "hint").map { PlainMessage(label(session, it), WIDTH) }
        val input = TextInput(WIDTH, label(session, "query"), true, query, ItemSearch.MAX_QUERY_LENGTH, Optional.empty())
        show(session, body, listOf(Input(TrashSearchAction.QUERY_KEY, input)),
            listOf(button(session, label(session, "submit"), TrashSearchAction.SUBMIT)))
    }

    private fun showResults(
        player: ServerPlayer,
        screen: TrashcanScreen,
        query: String,
        heading: String,
        candidates: List<ItemSearchCandidate> = emptyList(),
    ) {
        val displayed = candidates.take(TrashSearchAction.MAX_CHOICES)
        val session = session(player, screen, Stage.Results(query, displayed.map { it.id }))
        val body = buildList {
            add(PlainMessage(label(session, heading), WIDTH))
            if (displayed.size < candidates.size) add(PlainMessage(label(session, "limited"), WIDTH))
        }
        val buttons = displayed.mapIndexed { index, candidate ->
            val name = Component.translatableWithFallback(candidate.translationKey, candidate.id.substringAfter(':').replace('_', ' '))
                .append(Component.literal(" (${candidate.id})"))
            button(session, name, TrashSearchAction.FIRST_CHOICE + index, tooltip = name)
        } + button(session, label(session, "retry"), TrashSearchAction.RETRY)
        show(session, body, emptyList(), buttons)
    }

    private fun show(session: Session, body: List<PlainMessage>, inputs: List<Input>, actions: List<ActionButton>) {
        if (!valid(session, System.nanoTime())) return
        val dialog = MultiActionDialog(
            CommonDialogData(label(session, "title"), Optional.empty(), true, false, DialogAction.CLOSE, body, inputs),
            actions,
            // Vanilla calls this same exit action when the player presses Escape.
            Optional.of(button(session, label(session, "cancel"), TrashSearchAction.CANCEL)),
            1,
        )
        sessions[session.player.uuid] = session
        session.player.openDialog(Holder.direct(dialog))
    }

    private fun session(player: ServerPlayer, screen: TrashcanScreen, stage: Stage): Session =
        Session(player, screen, player.level(), stage, manager.viewerText(player))

    private fun label(session: Session, key: String): Component =
        manager.component(session.text["menu.trashcan.search.dialog.$key"])

    private fun button(session: Session, label: Component, action: Int, tooltip: Component? = null): ActionButton =
        ActionButton(CommonButtonData(label, Optional.ofNullable(tooltip), WIDTH), Optional.of(TrashSearchAction.button(session.token, action)))

    companion object {
        private const val WIDTH = 250
        private val SESSION_NANOS = TimeUnit.MINUTES.toNanos(1)
    }
}

/** The client only sends a stage token, an action number, and (on submit) the native input field. */
internal object TrashSearchAction {
    val ID: Identifier = Identifier.fromNamespaceAndPath("eclean", "trash_search")
    const val QUERY_KEY = "query"
    const val CANCEL = 0
    const val SUBMIT = 1
    const val RETRY = 2
    const val FIRST_CHOICE = 3
    const val MAX_CHOICES = 5
    private const val TOKEN_KEY = "token"
    private const val ACTION_KEY = "action"

    data class Response(val token: String, val action: Int, val query: String?)

    fun button(token: String, action: Int): Action {
        val tag = CompoundTag().apply {
            putString(TOKEN_KEY, token)
            putInt(ACTION_KEY, action)
        }
        return if (action == SUBMIT) CustomAll(ID, Optional.of(tag))
        else StaticAction(ClickEvent.Custom(ID, Optional.of(tag)))
    }

    fun read(payload: Tag?): Response? {
        val tag = payload as? CompoundTag ?: return null
        val token = (tag.get(TOKEN_KEY) as? StringTag)?.value()?.takeIf { it.length == 36 } ?: return null
        val action = (tag.get(ACTION_KEY) as? IntTag)?.value() ?: return null
        if (action !in CANCEL until FIRST_CHOICE + MAX_CHOICES) return null
        val query = if (action == SUBMIT) {
            (tag.get(QUERY_KEY) as? StringTag)?.value()?.takeIf { it.length <= ItemSearch.MAX_QUERY_LENGTH } ?: return null
        } else null
        return Response(token, action, query)
    }
}
