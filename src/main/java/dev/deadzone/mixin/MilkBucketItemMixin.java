package dev.deadzone.mixin;

import dev.deadzone.Bleeding;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MilkBucketItem;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Milk clears every effect; bleeding has to survive it (Forge does this with an empty curative item list). */
@Mixin(MilkBucketItem.class)
abstract class MilkBucketItemMixin {
    @Unique
    private static final ThreadLocal<MobEffectInstance> deadzone$bleeding = new ThreadLocal<>();

    @Inject(method = "finishUsingItem", at = @At("HEAD"))
    private void deadzone$rememberBleeding(ItemStack stack, Level level, LivingEntity user, CallbackInfoReturnable<ItemStack> cir) {
        MobEffectInstance bleeding = user.getEffect(Bleeding.effect());
        deadzone$bleeding.set(bleeding == null ? null : new MobEffectInstance(bleeding));
    }

    @Inject(method = "finishUsingItem", at = @At("RETURN"))
    private void deadzone$restoreBleeding(ItemStack stack, Level level, LivingEntity user, CallbackInfoReturnable<ItemStack> cir) {
        MobEffectInstance bleeding = deadzone$bleeding.get();
        deadzone$bleeding.remove();
        if (bleeding != null && !level.isClientSide) user.addEffect(bleeding);
    }
}
