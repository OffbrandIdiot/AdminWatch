package dev.offbrandidiot.adminwatch.mixin;

import dev.offbrandidiot.adminwatch.AdminWatch;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.dedicated.DedicatedServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hooks commands typed into the server console and commands sent over RCON.
 * Both arrive on other threads, so the announcement is scheduled onto the server thread.
 */
@Mixin(DedicatedServer.class)
public abstract class DedicatedServerMixin {
    @Inject(method = "handleConsoleInput", at = @At("HEAD"))
    private void adminwatch$console(String msg, CommandSourceStack source, CallbackInfo ci) {
        if (AdminWatch.isStop(msg) && !AdminWatch.reporting.reportConsoleStop) return;
        DedicatedServer self = (DedicatedServer) (Object) this;
        self.execute(() -> AdminWatch.announce(self, "CONSOLE", msg));
    }

    @Inject(method = "runCommand", at = @At("HEAD"))
    private void adminwatch$rcon(String command, CallbackInfoReturnable<String> cir) {
        DedicatedServer self = (DedicatedServer) (Object) this;
        self.execute(() -> AdminWatch.announce(self, "RCON", command));
    }
}
