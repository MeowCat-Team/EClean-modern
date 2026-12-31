package org.meowcat.eclean.fabric.mixin

import net.minecraft.network.protocol.common.ServerboundCustomClickActionPacket
import net.minecraft.server.network.ServerCommonPacketListenerImpl
import net.minecraft.server.network.ServerGamePacketListenerImpl
import org.meowcat.eclean.mod.ECleanMod
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo

@Mixin(ServerCommonPacketListenerImpl::class)
abstract class DialogResponseMixin {
    @Inject(
        method = ["handleCustomClickAction"],
        at = [At(
            value = "INVOKE",
            target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(" +
                "Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;" +
                "Lnet/minecraft/network/PacketProcessor;)V",
            shift = At.Shift.AFTER,
        )],
        cancellable = true,
    )
    private fun ecleanReceiveDialogResponse(packet: ServerboundCustomClickActionPacket, callback: CallbackInfo) {
        val target: Any = this
        val connection = target as? ServerGamePacketListenerImpl ?: return
        if (ECleanMod.handleDialogAction(connection.player, packet.id(), packet.payload().orElse(null))) {
            callback.cancel()
        }
    }
}
