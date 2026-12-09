package dev.deadzone.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * No slide fatigue. Slide! adds 20 fatigue per slide (40 for a boosted one) and has no config for it. Adding 0 instead
 * keeps every slide fully rested, so each one also gets the rested boost.
 */
@Pseudo
@Mixin(targets = "slide.core.SlideController", remap = false)
abstract class SlideFatigueMixin {
    @ModifyConstant(method = "tryStartSlide", constant = {@Constant(doubleValue = 20.0), @Constant(doubleValue = 40.0)}, require = 2)
    private static double deadzone$noFatigue(double added) {
        return 0.0;
    }
}
