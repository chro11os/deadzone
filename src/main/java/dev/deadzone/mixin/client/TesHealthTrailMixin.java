package dev.deadzone.mixin.client;

import net.minecraft.client.gui.GuiGraphics;
import net.tslat.tes.core.hud.element.BuiltinHudElements;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * TSLAT already keeps a delayed "recent damage" segment behind its health bar: it holds for a second after the last
 * hit, then drains. It is drawn in the bar's own colour, so it's invisible against the red. Draw it white instead, like
 * Apex's damage trail. The second bar drawn in renderEntityHealth is that segment (first is the empty bar, third the
 * live health).
 */
@Pseudo
@Mixin(value = BuiltinHudElements.class, remap = false)
abstract class TesHealthTrailMixin {
    @Redirect(method = "renderEntityHealth",
            at = @At(value = "INVOKE", target = "Lnet/tslat/tes/api/util/TESClientUtil;constructBarRender(Lnet/minecraft/class_332;IIIIFZF)V", ordinal = 1),
            require = 0)
    private static void deadzone$whiteTrail(GuiGraphics g, int x, int y, int width, int texY, float fill, boolean segments, float opacity) {
        int px = Math.round(fill * width);
        if (px <= 0) return;
        g.fill(x, y, x + px, y + 5, ((int) (Math.min(opacity, 1f) * 235) << 24) | 0xFFFFFF);
    }
}
