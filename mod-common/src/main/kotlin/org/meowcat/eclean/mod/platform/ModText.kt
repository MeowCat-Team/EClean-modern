package org.meowcat.eclean.mod.platform

import com.mojang.serialization.JsonOps
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer
import net.minecraft.network.chat.ComponentSerialization
import net.minecraft.core.HolderLookup
import net.minecraft.server.MinecraftServer

/** Preserve translations, style, click and hover events in vanilla client messages. */
object ModText {
    fun native(component: Component, server: MinecraftServer): net.minecraft.network.chat.Component =
        native(component, server.registryAccess())

    fun native(component: Component, registries: HolderLookup.Provider): net.minecraft.network.chat.Component =
        ComponentSerialization.CODEC.parse(
            // The RegistryOps.create overload changes its JVM descriptor in 26.4; the
            // provider method is shared and delegates to the correct factory in each version.
            registries.createSerializationContext(JsonOps.INSTANCE),
            GsonComponentSerializer.gson().serializeToTree(component),
        ).getOrThrow()
}
