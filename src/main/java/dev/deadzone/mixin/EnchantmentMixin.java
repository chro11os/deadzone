package dev.deadzone.mixin;

import net.minecraft.world.item.enchantment.Enchantment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Every enchantment combines with every other one: Sharpness + Smite, all the Protections, Mending + Infinity, and so on.
 * Applies to anvils and the enchanting table. Which items can take an enchantment is unchanged.
 */
@Mixin(Enchantment.class)
abstract class EnchantmentMixin {
    @Inject(method = "isCompatibleWith", at = @At("HEAD"), cancellable = true)
    private void deadzone$allCompatible(Enchantment other, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue((Object) this != other); // same enchantment still merges by level instead of stacking twice
    }
}
