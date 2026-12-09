package dev.deadzone;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** White icon textures for the kill banner and medals (textures/gui/kill, from deadzone/tools/icons), tinted when drawn. */
final class KillIcons {
    private static final int TEX = 40; // size of the PNGs

    static ResourceLocation tex(String name) { return new ResourceLocation(Deadzone.MODID, "textures/gui/kill/" + name + ".png"); }

    /** Draws the icon centred on (0,0) of the current pose, `size` px wide, tinted by `argb` (alpha included). */
    static void draw(GuiGraphics g, ResourceLocation icon, float size, int argb) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor((argb >> 16 & 255) / 255f, (argb >> 8 & 255) / 255f, (argb & 255) / 255f, (argb >>> 24) / 255f);
        g.pose().pushPose();
        g.pose().scale(size / TEX, size / TEX, 1);
        g.blit(icon, -TEX / 2, -TEX / 2, 0, 0, TEX, TEX, TEX, TEX);
        g.pose().popPose();
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }

    /** Dark copy one pixel down-right first, so a white icon still reads on snow and sky. */
    static void drawShadowed(GuiGraphics g, ResourceLocation icon, float size, int argb) {
        g.pose().pushPose();
        g.pose().translate(1, 1, 0);
        draw(g, icon, size, (Math.round((argb >>> 24) * 0.6f) << 24));
        g.pose().popPose();
        draw(g, icon, size, argb);
    }

    private KillIcons() {}
}
