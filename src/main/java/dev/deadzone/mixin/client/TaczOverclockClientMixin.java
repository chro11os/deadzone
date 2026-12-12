package dev.deadzone.mixin.client;

import dev.deadzone.AbilityClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Overclock, client side: TaCZ fires from its own local timer, so the shorter wait has to be here too. */
@Pseudo
@Mixin(targets = "com.tacz.guns.client.gameplay.LocalPlayerShoot", remap = false)
abstract class TaczOverclockClientMixin {
    @Inject(method = {"getCoolDown", "getClientShootCoolDown"}, at = @At("RETURN"), cancellable = true, require = 0)
    private void deadzone$overclock(CallbackInfoReturnable<Long> cir) {
        if (AbilityClient.overclocked()) cir.setReturnValue((long) (cir.getReturnValue() / AbilityClient.overclockRate()));
    }
}
