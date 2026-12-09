package dev.deadzone.mixin;

import dev.deadzone.BigStacks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * TaCZ ammo sets its stack size per ammo type (from gun pack data) through its own per-stack hook instead of the
 * item's max stack size, so BigStacks can't reach it. Raise it here to maxStackSize too.
 */
@Pseudo
@Mixin(targets = "com.tacz.guns.item.AmmoItem", remap = false)
abstract class TaczAmmoStackMixin {
    @Inject(method = "tacz$getMaxStackSize", at = @At("RETURN"), cancellable = true, require = 0)
    private void deadzone$bigAmmoStacks(CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(BigStacks.raise(cir.getReturnValueI()));
    }
}
