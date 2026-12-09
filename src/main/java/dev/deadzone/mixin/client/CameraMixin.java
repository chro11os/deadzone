package dev.deadzone.mixin.client;

import dev.deadzone.StepUp;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Eases the camera up after a step instead of snapping a full block (see StepUp). First person only. */
@Mixin(Camera.class)
abstract class CameraMixin {
    @Shadow public abstract Vec3 getPosition();
    @Shadow protected abstract void setPosition(double x, double y, double z);

    @Inject(method = "setup", at = @At("TAIL"))
    private void deadzone$smoothStep(BlockGetter level, Entity entity, boolean detached, boolean mirrored, float partialTick, CallbackInfo ci) {
        float drop = StepUp.cameraDrop(partialTick);
        if (drop <= 0 || detached) return;
        Vec3 pos = getPosition();
        setPosition(pos.x, pos.y - drop, pos.z);
    }
}
