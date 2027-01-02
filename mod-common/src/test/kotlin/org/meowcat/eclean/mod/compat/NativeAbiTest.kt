package org.meowcat.eclean.mod.compat

import com.mojang.brigadier.CommandDispatcher
import com.mojang.brigadier.StringReader
import com.mojang.brigadier.arguments.ArgumentType
import com.mojang.brigadier.suggestion.SuggestionProvider
import com.mojang.brigadier.tree.ArgumentCommandNode
import net.minecraft.SharedConstants
import net.minecraft.commands.CommandSourceStack
import net.minecraft.world.SimpleContainer
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import org.meowcat.eclean.mod.ECleanMod
import org.meowcat.eclean.mod.menu.NativeItemTestBootstrap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class NativeAbiTest {
    @Test
    fun `each known release selects its compatible ABI without anticipating future patches`() {
        for (version in listOf("26.1", "26.1.1", "26.1.2", "26.2", "26.3")) {
            assertEquals(NativeAbi.LEGACY, NativeAbi.forVersion(version))
        }
        for (version in listOf("26.4", "26.4.1")) {
            assertEquals(NativeAbi.MC_26_4, NativeAbi.forVersion(version))
        }
        for (version in listOf("26.4.2", "26.4-rc-1", "26.5")) {
            assertFailsWith<IllegalStateException> { NativeAbi.forVersion(version) }
        }
    }

    @Test
    fun `registered command uses a greedy argument and native suggestion serialization`() {
        NativeItemTestBootstrap.initialize()
        val dispatcher = CommandDispatcher<CommandSourceStack>()
        ECleanMod.registerCommands(dispatcher)
        val arguments = assertIs<ArgumentCommandNode<*, *>>(dispatcher.root.getChild("eclean").getChild("arguments"))
        if (runningAbi() == NativeAbi.LEGACY) {
            assertEquals("clean --preview", arguments.type.parse(StringReader("clean --preview")))
        } else {
            val argument = unwrap("net.minecraft.commands.arguments.SerializableArgument", ArgumentType::class.java, arguments.type)
            assertEquals("net.minecraft.commands.arguments.StringArgument\$Greedy", argument.javaClass.name)
            val suggestion = unwrap("net.minecraft.commands.suggestions.CustomSuggestion", SuggestionProvider::class.java,
                checkNotNull(arguments.customSuggestions))
            assertTrue(Class.forName("net.minecraft.commands.suggestions.ServerOnlyCustomSuggestion").isInstance(suggestion))
        }
    }

    @Test
    fun `native display slot does not use vanilla transfer rules`() {
        NativeItemTestBootstrap.initialize()
        val display = SimpleContainer(3)
        val icon = ItemStack(Items.PAPER)
        display.setItem(1, icon)
        val slot = NativeAbi.bridge.newDisplaySlot(display, 1, 8, 18)
        assertEquals(1, slot.containerSlot)
        assertEquals(icon, slot.item)
        assertFalse(slot.mayPlace(icon))
        // Pickup requires a real Player. Verify the display slot replaced the vanilla rule
        // rather than constructing a plain Slot that would allow the transfer.
        assertEquals(slot.javaClass, slot.javaClass.getMethod("mayPickup", Player::class.java).declaringClass)
        if (runningAbi() == NativeAbi.MC_26_4) {
            val section = Slot::class.java.getMethod("getSection").invoke(slot) as Enum<*>
            assertEquals("CONTAINER", section.name)
        }
    }

    private fun runningAbi() = NativeAbi.forVersion(SharedConstants.getCurrentVersion().name())

    private fun unwrap(owner: String, parameter: Class<*>, value: Any): Any =
        Class.forName(owner).getMethod("unwrapOrThrow", parameter).invoke(null, value)
}
