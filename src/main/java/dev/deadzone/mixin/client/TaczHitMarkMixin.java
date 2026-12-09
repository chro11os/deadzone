package dev.deadzone.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hides TaCZ's one-size crosshair hit marker; HitFeedback draws its own, coloured for armor, headshots and knocks. */
@Pseudo
@Mixin(targets = "com.tacz.guns.client.event.RenderCrosshairEvent", remap = false)
abstract class TaczHitMarkMixin {
    @Inject(method = {"markHitTimestamp", "markHeadShotTimestamp"}, at = @At("HEAD"), cancellable = true, require = 0)
    private static void deadzone$hide(CallbackInfo ci) {
        ci.cancel();
    }
}
