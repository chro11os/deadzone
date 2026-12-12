package dev.deadzone.mixin.client;

import dev.deadzone.AbilityClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Overclock: no reloading until the magazine is empty. */
@Pseudo
@Mixin(targets = "com.tacz.guns.client.gameplay.LocalPlayerReload", remap = false)
abstract class TaczOverclockClientReloadMixin {
    @Inject(method = "reload", at = @At("HEAD"), cancellable = true, require = 0)
    private void deadzone$noReload(CallbackInfo ci) {
        if (AbilityClient.overclocked()) ci.cancel();
    }
}
