package dev.deadzone.mixin.client;

import net.tslat.tes.api.TESHUDActivation;
import net.tslat.tes.core.hud.TESHud;
import net.tslat.tes.core.state.EntityState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The enemy health bar always shows for whatever you're aiming at, on top of the configured "damaged and nearby" rule. */
@Pseudo
@Mixin(value = TESHUDActivation.class, remap = false)
abstract class TesActivationMixin {
    @Inject(method = "test", at = @At("HEAD"), cancellable = true, require = 0)
    private void deadzone$aimed(EntityState state, CallbackInfoReturnable<Boolean> cir) {
        if (state.getEntity() == TESHud.getTargetEntity()) cir.setReturnValue(true);
    }
}
