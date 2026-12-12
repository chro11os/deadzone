package dev.deadzone.mixin.client;

import dev.deadzone.Tacz;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * TaCZ cancels a reload whenever a sprint is requested (its LocalPlayerMixin calls this, and nothing else on the client does).
 * Sprint is held all the time here, so moving forward cancelled every shotgun reload. Shotguns keep reloading instead.
 */
@Pseudo
@Mixin(targets = "com.tacz.guns.client.gameplay.LocalPlayerReload", remap = false)
abstract class TaczShotgunSprintMixin {
    @Shadow private LocalPlayer player;

    @Inject(method = "cancelReload()V", at = @At("HEAD"), cancellable = true, require = 0)
    private void deadzone$keepShotgunReload(CallbackInfo ci) {
        if (Tacz.isShotgun(player.getMainHandItem())) ci.cancel();
    }
}
