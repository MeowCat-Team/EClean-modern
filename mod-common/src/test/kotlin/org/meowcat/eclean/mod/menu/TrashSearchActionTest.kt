package org.meowcat.eclean.mod.menu

import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.StringTag
import net.minecraft.network.chat.ClickEvent
import net.minecraft.server.dialog.action.Action
import org.meowcat.eclean.feature.trashcan.ItemSearch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class TrashSearchActionTest {
    private val token = "d47e0396-c905-4455-aa90-4c7a781a79ca"

    @Test fun `submit binds native text field into private click payload`() {
        val query = "钻石 /eclean"
        val output = click(TrashSearchAction.SUBMIT, mapOf(TrashSearchAction.QUERY_KEY to Action.ValueGetter.of(query)))
        assertEquals(TrashSearchAction.ID, output.id())
        assertEquals(TrashSearchAction.Response(token, TrashSearchAction.SUBMIT, query),
            TrashSearchAction.read(output.payload().orElseThrow()))
    }

    @Test fun `exit never sends text even with a populated input`() {
        val output = click(TrashSearchAction.CANCEL, mapOf(TrashSearchAction.QUERY_KEY to Action.ValueGetter.of("discard me")))
        val data = assertIs<CompoundTag>(output.payload().orElseThrow())
        assertNull(data.get(TrashSearchAction.QUERY_KEY))
        assertEquals(TrashSearchAction.Response(token, TrashSearchAction.CANCEL, null), TrashSearchAction.read(data))
    }

    @Test fun `invalid tag shapes and out of range button codes are rejected`() {
        assertNull(TrashSearchAction.read(StringTag.valueOf(token)))
        assertNull(TrashSearchAction.read(payload(TrashSearchAction.SUBMIT)))
        assertNull(TrashSearchAction.read(payload(TrashSearchAction.FIRST_CHOICE + TrashSearchAction.MAX_CHOICES)))
        assertNull(TrashSearchAction.read(payload(TrashSearchAction.CANCEL).apply { putString("token", "short") }))
        assertNull(TrashSearchAction.read(payload(TrashSearchAction.CANCEL).apply { putLong("action", 0L) }))
        assertNull(TrashSearchAction.read(payload(TrashSearchAction.SUBMIT).apply {
            putString(TrashSearchAction.QUERY_KEY, "a".repeat(ItemSearch.MAX_QUERY_LENGTH + 1))
        }))
        val lastChoice = TrashSearchAction.FIRST_CHOICE + TrashSearchAction.MAX_CHOICES - 1
        assertEquals(TrashSearchAction.Response(token, lastChoice, null), TrashSearchAction.read(payload(lastChoice)))
    }

    private fun click(action: Int, inputs: Map<String, Action.ValueGetter>): ClickEvent.Custom =
        assertIs<ClickEvent.Custom>(TrashSearchAction.button(token, action).createAction(inputs).orElseThrow())

    private fun payload(action: Int) = CompoundTag().apply {
        putString("token", token)
        putInt("action", action)
    }
}
