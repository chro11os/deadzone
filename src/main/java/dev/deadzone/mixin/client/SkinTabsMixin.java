package dev.deadzone.mixin.client;

import dev.deadzone.Skin;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.tabs.TabNavigationBar;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** The tab strip at the top of Create World: a steel title bar with a bright line under it, instead of black and a texture. */
@Mixin(TabNavigationBar.class)
abstract class SkinTabsMixin {
    @Redirect(method = "render", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;fill(IIIII)V"))
    private void deadzone$bar(GuiGraphics g, int x0, int y0, int x1, int y1, int color) {
        g.fillGradient(x0, y0, x1, y1, 0xFF3E5F80, 0xFF16283A);
        g.fill(x0, y0, x1, y0 + 1, 0x60FFFFFF);
    }

    @Redirect(method = "render", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIFFIIII)V"))
    private void deadzone$line(GuiGraphics g, ResourceLocation tex, int x, int y, float u, float v, int w, int h, int tw, int th) {
        g.fill(x, y, x + w, y + 1, Skin.STEEL_LINE);
        g.fill(x, y + 1, x + w, y + 2, 0xFF000000);
    }
}
