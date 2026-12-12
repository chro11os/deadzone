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
        Skin.box(g, x0 - 8, y0 - 8, x1 + 8, y1, 0xFF1F3A55, Skin.STEEL_LINE);
    }

    @Redirect(method = "render", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIFFIIII)V"))
    private void deadzone$line(GuiGraphics g, ResourceLocation tex, int x, int y, float u, float v, int w, int h, int tw, int th) {
        // the strip's own border is the line
    }
}
