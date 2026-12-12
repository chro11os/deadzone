package dev.deadzone.mixin;

import dev.deadzone.AbilityHooks;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Overclock, server side: a shorter wait between shots (the client has its own, see TaczOverclockClientMixin). */
@Pseudo
@Mixin(targets = "com.tacz.guns.entity.shooter.LivingEntityShoot", remap = false)
abstract class TaczOverclockMixin {
    @Shadow @Final private LivingEntity shooter;

    @Inject(method = {"getShootCoolDown()J", "getShootCoolDown(J)J"}, at = @At("RETURN"), cancellable = true, require = 0)
    private void deadzone$overclock(CallbackInfoReturnable<Long> cir) {
        if (shooter != null && AbilityHooks.overclocked(shooter)) cir.setReturnValue((long) (cir.getReturnValue() / AbilityHooks.overclockRate()));
    }
}
