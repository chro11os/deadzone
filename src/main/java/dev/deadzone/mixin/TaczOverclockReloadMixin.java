package dev.deadzone.mixin;

import dev.deadzone.AbilityHooks;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Overclock: no reloading until the magazine is empty. */
@Pseudo
@Mixin(targets = "com.tacz.guns.entity.shooter.LivingEntityReload", remap = false)
abstract class TaczOverclockReloadMixin {
    @Shadow @Final private LivingEntity shooter;

    @Inject(method = "reload()V", at = @At("HEAD"), cancellable = true, require = 0)
    private void deadzone$noReload(CallbackInfo ci) {
        if (shooter != null && AbilityHooks.overclocked(shooter)) ci.cancel();
    }
}
