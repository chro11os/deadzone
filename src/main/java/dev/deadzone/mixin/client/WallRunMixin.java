package dev.deadzone.mixin.client;

import dev.deadzone.WallRun;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Priority 900 so this runs before MinehopLite's travel hook (default 1000), which cancels vanilla travel. */
@Mixin(value = LivingEntity.class, priority = 900)
abstract class WallRunMixin {
    @Inject(method = "travel", at = @At("HEAD"))
    private void deadzone$wallRun(Vec3 input, CallbackInfo ci) {
        if ((Object) this instanceof LocalPlayer p) WallRun.travel(p);
    }
}
