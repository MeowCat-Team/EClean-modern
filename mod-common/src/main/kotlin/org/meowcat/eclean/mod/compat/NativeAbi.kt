package org.meowcat.eclean.mod.compat

import com.mojang.brigadier.arguments.ArgumentType
import com.mojang.brigadier.suggestion.SuggestionProvider
import com.mojang.brigadier.suggestion.Suggestions
import com.mojang.brigadier.suggestion.SuggestionsBuilder
import net.minecraft.SharedConstants
import net.minecraft.commands.CommandSourceStack
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.Container
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.inventory.Slot
import java.util.concurrent.CompletableFuture

/** The interface only mentions native types whose binary signatures are shared across the builds. */
internal interface NativeBridge {
    fun greedyStringArgument(): ArgumentType<String>
    fun commandSuggestion(
        generate: (ServerPlayer?, SuggestionsBuilder) -> CompletableFuture<Suggestions>,
    ): SuggestionProvider<CommandSourceStack>

    fun newDisplaySlot(container: Container, index: Int, x: Int, y: Int): Slot
    fun newInventorySlot(inventory: Inventory, index: Int, x: Int, y: Int): Slot
    fun newHotbarSlot(inventory: Inventory, index: Int, x: Int, y: Int): Slot
}

internal enum class NativeAbi(val bridgeClass: String) {
    LEGACY("org.meowcat.eclean.mod.compat.legacy.LegacyNativeBridge"),
    MC_26_4("org.meowcat.eclean.mod.compat.v264.Mc264NativeBridge");

    companion object {
        val bridge: NativeBridge by lazy {
            val version = SharedConstants.getCurrentVersion().name()
            val abi = forVersion(version)
            try {
                // The ABI-specific classes are compiled separately. Never link both classes from
                // the shared bytecode: an older server must not load the 26.4-only native types.
                Class.forName(abi.bridgeClass, true, NativeBridge::class.java.classLoader)
                    .asSubclass(NativeBridge::class.java).getConstructor().newInstance()
            } catch (error: ReflectiveOperationException) {
                throw IllegalStateException("EClean could not load the native bridge for Minecraft $version", error)
            } catch (error: LinkageError) {
                throw IllegalStateException("EClean's native bridge does not match Minecraft $version", error)
            }
        }

        fun forVersion(version: String): NativeAbi = when (version) {
            "26.1", "26.1.1", "26.1.2", "26.2", "26.3" -> LEGACY
            "26.4", "26.4.1" -> MC_26_4
            else -> error("EClean has no native compatibility bridge for Minecraft $version")
        }
    }
}
