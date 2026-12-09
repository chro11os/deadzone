package dev.deadzone.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * TSLAT Entity Status damage numbers are drawn at a fixed world size, so they shrink to nothing far away.
 * Past FIXED_BEYOND blocks, scale them up with distance so they keep the size they had at that distance.
 * Target is TSLAT's own (unremapped) code; @Pseudo skips it without the mod.
 */
@Pseudo
@Mixin(targets = "net.tslat.tes.core.particle.type.TextParticle", remap = false)
abstract class TesTextParticleMixin {
    private static final float FIXED_BEYOND = 10; // blocks; closer than this they look as TSLAT draws them

    @ModifyArg(method = "render",
            at = @At(value = "INVOKE", target = "Lnet/tslat/tes/core/particle/type/TextParticle;defaultedTextRender(Lnet/minecraft/class_310;Lnet/minecraft/class_4587;Lorg/joml/Vector3f;Lorg/joml/Vector3f;FLjava/lang/Runnable;)V"),
            index = 5, require = 0)
    private Runnable deadzone$fixedSize(Minecraft mc, PoseStack pose, Vector3f prevPos, Vector3f pos, float partialTick, Runnable draw) {
        Vector3f at = prevPos.lerp(pos, partialTick, new Vector3f());
        float dist = (float) mc.gameRenderer.getMainCamera().getPosition().distanceTo(new net.minecraft.world.phys.Vec3(at.x, at.y, at.z));
        if (dist <= FIXED_BEYOND) return draw;
        float scale = dist / FIXED_BEYOND;
        return () -> { pose.scale(scale, scale, scale); draw.run(); };
    }
}
