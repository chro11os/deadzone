package dev.deadzone.mixin.client;

import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * TSLAT Entity Status damage numbers pop off in random directions and fall. Send them straight up at a steady speed
 * instead, so quick hits stack into one column. RISE_PER_TICK has to clear a line of text between shots.
 */
@Pseudo
@Mixin(targets = "net.tslat.tes.api.TESParticle$Animation$1", remap = false) // Animation.POP_OFF
abstract class TesColumnMixin {
    private static final float RISE_PER_TICK = 0.11f; // blocks; 2 ticks between auto fire shots = 0.22 apart

    @Inject(method = "getInitialVelocity", at = @At("HEAD"), cancellable = true, require = 0)
    private void deadzone$straightUp(CallbackInfoReturnable<Vector3f> cir) {
        cir.setReturnValue(new Vector3f(0, RISE_PER_TICK, 0));
    }

    /** The 0.05 it subtracts from the upward speed every tick. */
    @ModifyConstant(method = "perTickModifier", constant = @Constant(floatValue = 0.05f), require = 0)
    private float deadzone$noGravity(float gravity) {
        return 0;
    }
}
