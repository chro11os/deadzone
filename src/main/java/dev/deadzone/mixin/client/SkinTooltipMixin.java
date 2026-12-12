package dev.deadzone.mixin.client;

import dev.deadzone.Skin;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tooltips (menus and items): the UI pack's panel tile instead of vanilla's purple frame. */
@Mixin(TooltipRenderUtil.class)
abstract class SkinTooltipMixin {
    @Inject(method = "renderTooltipBackground", at = @At("HEAD"), cancellable = true)
    private static void deadzone$tile(GuiGraphics g, int x, int y, int w, int h, int z, CallbackInfo ci) {
        Skin.box(g, x - 4, y - 4, x + w + 4, y + h + 4, 0xF00B1117, Skin.STEEL_LINE);
        ci.cancel();
    }
}
