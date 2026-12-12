package dev.offbrandidiot.adminwatch.mixin;

import dev.offbrandidiot.adminwatch.AdminWatch;
import net.minecraft.network.protocol.game.ServerboundChatCommandSignedPacket;
import net.minecraft.network.chat.LastSeenMessages;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hooks the two places where a command typed by a real player (sent from their client)
 * is executed. Commands run by mods, functions, command blocks etc. never pass through here.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerImplMixin {
    @Shadow public ServerPlayer player;

    @Inject(method = "performUnsignedChatCommand", at = @At("HEAD"))
    private void adminwatch$unsigned(String command, CallbackInfo ci) {
        adminwatch$check(command);
    }

    @Inject(method = "performSignedChatCommand", at = @At("HEAD"))
    private void adminwatch$signed(ServerboundChatCommandSignedPacket packet, LastSeenMessages lastSeen, CallbackInfo ci) {
        adminwatch$check(packet.command());
    }

    private void adminwatch$check(String command) {
        // Permission level 2+ = operator (can use cheat/admin commands)
        if (player.hasPermissions(2)) {
            AdminWatch.announce(player.server, "OP " + player.getGameProfile().getName(), command);
        }
    }
}
