package dev.deadzone;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * The 2009-client look shared by the lobby, every vanilla menu (mixin.client.Skin*Mixin) and the HUD: carbon-fibre
 * backdrop, glossy steel buttons, dark panels with steel edges.
 */
public final class Skin {
    public static final int STEEL_TOP = 0xFF4C759C, STEEL_BOTTOM = 0xFF1B3047, STEEL_LINE = 0xFF5B86AD,
            ORANGE_TOP = 0xFFFFC23A, ORANGE_BOTTOM = 0xFFD9600A, OFF_TOP = 0xFF3A4048, OFF_BOTTOM = 0xFF1E2228,
            BODY = 0xE00B1117, TRACK = 0xFF10161C, GOLD = 0xFFFFC233;

    private static final ResourceLocation CARBON = new ResourceLocation(Deadzone.MODID, "skin/carbon");
    private static boolean carbonMade;

    /** Carbon-fibre weave, tiled, with a steel-blue tint up top fading to black. The tile is made in code on first use. */
    public static void backdrop(GuiGraphics g, int w, int h) {
        if (!carbonMade) {
            carbonMade = true;
            NativeImage img = new NativeImage(128, 128, false);
            for (int x = 0; x < 128; x++) for (int y = 0; y < 128; y++) {
                boolean across = ((x / 4 + y / 4) & 1) == 0; // alternate 4px cells run across and down, like a weave
                int v = 11 + (across ? x % 4 : y % 4) * 3;
                img.setPixelRGBA(x, y, 0xFF000000 | (v + 6) << 16 | (v + 3) << 8 | v); // ABGR: a bit of blue
            }
            Minecraft.getInstance().getTextureManager().register(CARBON, new DynamicTexture(img));
        }
        for (int x = 0; x < w; x += 128) for (int y = 0; y < h; y += 128) g.blit(CARBON, x, y, 0, 0, 128, 128, 128, 128);
        g.fillGradient(0, 0, w, h, 0x40305878, 0xC0000000);
    }

    /** Glossy bevelled button: black edge, gradient fill, a lighter top half and a bright top line. */
    public static void button(GuiGraphics g, int x0, int y0, int x1, int y1, int top, int bottom, boolean hot) {
        g.fill(x0, y0, x1, y1, 0xFF000000);
        g.fillGradient(x0 + 1, y0 + 1, x1 - 1, y1 - 1, hot ? lighten(top) : top, hot ? lighten(bottom) : bottom);
        g.fill(x0 + 1, y0 + 1, x1 - 1, y0 + 1 + (y1 - y0 - 2) / 2, 0x28FFFFFF);
        g.fill(x0 + 1, y0 + 1, x1 - 1, y0 + 2, 0x80FFFFFF);
    }

    /** Steel button, grey when disabled. */
    public static void button(GuiGraphics g, int x0, int y0, int x1, int y1, boolean active, boolean hot) {
        button(g, x0, y0, x1, y1, active ? STEEL_TOP : OFF_TOP, active ? STEEL_BOTTOM : OFF_BOTTOM, active && hot);
    }

    /** Dark panel with a steel line top and bottom, for lists. */
    public static void panel(GuiGraphics g, int x0, int y0, int x1, int y1) {
        g.fill(x0, y0, x1, y1, BODY);
        g.fill(x0, y0, x1, y0 + 1, STEEL_LINE);
        g.fill(x0, y1 - 1, x1, y1, STEEL_LINE);
    }

    // ---- HUD: the same look, translucent so the world shows through ----

    /** HUD panel: thin black edge, dark see-through body, a steel line along the top. */
    public static void hud(GuiGraphics g, int x0, int y0, int x1, int y1) {
        g.fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, 0xC0000000);
        g.fill(x0, y0, x1, y1, 0xB00B1117);
        g.fill(x0, y0, x1, y0 + 1, 0xC05B86AD);
    }

    /** Steel title strip across the top h pixels of a HUD panel. */
    public static void hudTitle(GuiGraphics g, int x0, int y0, int x1, int h) {
        g.fillGradient(x0, y0, x1, y0 + h, 0xD03E6A94, 0xD01C3550);
        g.fill(x0, y0, x1, y0 + 1, 0x60FFFFFF);
    }

    /** Sunken bar track with a black edge. */
    public static void track(GuiGraphics g, int x0, int y0, int x1, int y1) {
        g.fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, 0xFF000000);
        g.fill(x0, y0, x1, y1, TRACK);
    }

    /** Glossy bar fill in an RGB colour: lighter top line, darker bottom. */
    public static void bar(GuiGraphics g, int x0, int y0, int x1, int y1, int rgb) {
        if (x1 <= x0) return;
        int c = 0xFF000000 | rgb;
        g.fillGradient(x0, y0, x1, y1, c, darken(c));
        g.fill(x0, y0, x1, y0 + 1, 0x50FFFFFF);
    }

    /** A 22px hotbar slot: steel frame, orange when selected, dark inside. */
    public static void slot(GuiGraphics g, int x, int y, boolean selected) {
        g.fill(x, y, x + 22, y + 22, 0xFF000000);
        g.fillGradient(x + 1, y + 1, x + 21, y + 21, selected ? ORANGE_TOP : STEEL_TOP, selected ? ORANGE_BOTTOM : STEEL_BOTTOM);
        g.fill(x + 2, y + 2, x + 20, y + 20, 0xE010161C);
        g.fill(x + 2, y + 2, x + 20, y + 3, 0x30FFFFFF);
    }

    // ---- Container tint (SkinContainerMixin, SkinInventoryEntityMixin) ----

    /** True while a container screen's background is being drawn tinted. */
    public static boolean tinting;

    /** Steel-blue tint for the grey container textures, or back to white. */
    public static void tint(boolean on) {
        if (on) com.mojang.blaze3d.systems.RenderSystem.setShaderColor(0.62f, 0.72f, 0.88f, 1f);
        else com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
    }

    static int darken(int c) {
        return c & 0xFF000000 | (c >> 16 & 255) * 3 / 5 << 16 | (c >> 8 & 255) * 3 / 5 << 8 | (c & 255) * 3 / 5;
    }

    static int lighten(int c) {
        return 0xFF000000 | Math.min(255, (c >> 16 & 255) + 28) << 16 | Math.min(255, (c >> 8 & 255) + 28) << 8 | Math.min(255, (c & 255) + 28);
    }

    private Skin() {}
}
