package dev.deadzone.mixin.client;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.deadzone.ZoneMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Xaero's World Map draws its "server chunk radius" overlay in world coordinates (block offsets from the floored
 * camera) into the highlight buffer. Its HEAD is the spot to draw the battle royale zone the same way. It isn't
 * called while the map UI is hidden (F1), which suits an overlay.
 */
@Pseudo
@Mixin(targets = "xaero.map.gui.GuiMap", remap = false)
abstract class XaeroMapMixin {
    @Shadow private double scale;

    @Inject(method = "renderServerChunkRadius", at = @At("HEAD"), require = 0)
    private void deadzone$zone(CallbackInfo ci, @Local(argsOnly = true, ordinal = 2) int camX, @Local(argsOnly = true, ordinal = 3) int camZ,
                               @Local(argsOnly = true) PoseStack pose, @Local(argsOnly = true) VertexConsumer buf) {
        ZoneMap.draw(pose.last().pose(), buf, camX, camZ, scale);
    }
}
