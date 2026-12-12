package dev.deadzone.mixin.client;

import dev.deadzone.StepUp;
import dev.deadzone.WallRun;
import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Final;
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
    @Shadow @Final private Quaternionf rotation;
    @Shadow public abstract Vec3 getPosition();
    @Shadow protected abstract void setPosition(double x, double y, double z);

    @Inject(method = "setup", at = @At("TAIL"))
    private void deadzone$smoothStep(BlockGetter level, Entity entity, boolean detached, boolean mirrored, float partialTick, CallbackInfo ci) {
        if (!detached) rotation.rotateZ(-WallRun.roll(partialTick) * Mth.DEG_TO_RAD);
        float drop = StepUp.cameraDrop(partialTick);
        if (Math.abs(drop) < 0.001f || detached) return;
        Vec3 pos = getPosition();
        setPosition(pos.x, pos.y - drop, pos.z);
    }
}
