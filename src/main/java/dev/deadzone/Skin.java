package dev.deadzone;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * The look shared by the lobby, every vanilla menu (mixin.client.Skin*Mixin) and the HUD. Every frame, button, panel
 * and slot is the Kenney Fantasy UI Borders tile (ui-pack-kenney, panel-016): a filled tile tinted for the body and a
 * border tile tinted for the edge, both stretched with {@link #nine}. Only meters (bars, tracks) are plain fills.
 */
public final class Skin {
    public static final int STEEL_TOP = 0xFF4C759C, STEEL_BOTTOM = 0xFF1B3047, STEEL_LINE = 0xFF5B86AD,
            ORANGE_TOP = 0xFFFFC23A, ORANGE_BOTTOM = 0xFFD9600A, OFF_TOP = 0xFF3A4048, OFF_BOTTOM = 0xFF1E2228,
            BODY = 0xE00B1117, TRACK = 0xFF10161C, GOLD = 0xFFFFC233;

    private static final ResourceLocation PANEL = new ResourceLocation(Deadzone.MODID, "textures/gui/panel.png"),
            BORDER = new ResourceLocation(Deadzone.MODID, "textures/gui/border.png");
    private static final int TILE = 48, SRC = 16, CORNER = 8; // 16px of tile corner drawn at half size

    /** Dark gradient behind menus (the Kenney sample's dark ground). */
    public static void backdrop(GuiGraphics g, int w, int h) {
        g.fillGradient(0, 0, w, h, 0xFF14202C, 0xFF05080B);
    }

    /** One tile stretched over a rectangle: corners at half size, edges and middle stretched. argb tints it. */
    static void nine(GuiGraphics g, ResourceLocation tex, int x0, int y0, int x1, int y1, int argb) {
        int w = x1 - x0, h = y1 - y0;
        if (w < 2 || h < 2) return;
        int cx = Math.min(CORNER, w / 2), cy = Math.min(CORNER, h / 2), mw = w - 2 * cx, mh = h - 2 * cy, sm = TILE - 2 * SRC;
        RenderSystem.enableBlend();
        g.setColor((argb >> 16 & 255) / 255f, (argb >> 8 & 255) / 255f, (argb & 255) / 255f, (argb >>> 24) / 255f);
        int[] xs = {x0, x0 + cx, x1 - cx}, ws = {cx, mw, cx}, us = {0, SRC, TILE - SRC}, uw = {SRC, sm, SRC};
        int[] ys = {y0, y0 + cy, y1 - cy}, hs = {cy, mh, cy};
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) {
            if (ws[i] > 0 && hs[j] > 0) g.blit(tex, xs[i], ys[j], ws[i], hs[j], us[i], us[j], uw[i], uw[j], TILE, TILE);
        }
        g.setColor(1f, 1f, 1f, 1f);
    }

    /** A frame: filled tile in `fill`, border tile in `line`. */
    public static void box(GuiGraphics g, int x0, int y0, int x1, int y1, int fill, int line) {
        nine(g, PANEL, x0, y0, x1, y1, fill);
        nine(g, BORDER, x0, y0, x1, y1, line);
    }

    /** Button: the tile in one colour (the average of top and bottom), a lighter edge, brighter when hot. */
    public static void button(GuiGraphics g, int x0, int y0, int x1, int y1, int top, int bottom, boolean hot) {
        int mid = mix(top, bottom);
        box(g, x0, y0, x1, y1, hot ? lighten(mid) : mid, lighten(lighten(top)));
    }

    /** Steel button, grey when disabled. */
    public static void button(GuiGraphics g, int x0, int y0, int x1, int y1, boolean active, boolean hot) {
        button(g, x0, y0, x1, y1, active ? STEEL_TOP : OFF_TOP, active ? STEEL_BOTTOM : OFF_BOTTOM, active && hot);
    }

    /** Dark panel for lists and windows. */
    public static void panel(GuiGraphics g, int x0, int y0, int x1, int y1) {
        box(g, x0, y0, x1, y1, BODY, STEEL_LINE);
    }

    // ---- HUD: the same tiles, translucent so the world shows through ----

    /** HUD panel: dark see-through body, steel border. */
    public static void hud(GuiGraphics g, int x0, int y0, int x1, int y1) {
        g.fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, 0xC8E8E6E1);
        g.fill(x0, y0, x1, y1, 0xE0181818);
    }

    /** Steel title strip across the top h pixels of a panel. */
    public static void hudTitle(GuiGraphics g, int x0, int y0, int x1, int h) {
        g.fill(x0, y0, x1, y0 + h, 0xE0303030);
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

    /** A 22px hotbar slot: the tile, orange edge when selected. */
    public static void slot(GuiGraphics g, int x, int y, boolean selected) {
        g.fill(x, y, x + 22, y + 22, selected ? 0xFFE8E6E1 : 0xFF6A6A6A);
        g.fill(x + 1, y + 1, x + 21, y + 21, 0xE0181818);
    }

    // ---- Container tint (SkinContainerMixin, SkinInventoryEntityMixin) ----

    /** True while a container screen's background is being drawn tinted. */
    public static boolean tinting;

    /** Steel-blue tint for the grey container textures, or back to white. */
    public static void tint(boolean on) {
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f); // containers keep the vanilla grey
    }

    static int mix(int a, int b) {
        return 0xFF000000 | ((a >> 16 & 255) + (b >> 16 & 255)) / 2 << 16 | ((a >> 8 & 255) + (b >> 8 & 255)) / 2 << 8 | ((a & 255) + (b & 255)) / 2;
    }

    static int darken(int c) {
        return c & 0xFF000000 | (c >> 16 & 255) * 3 / 5 << 16 | (c >> 8 & 255) * 3 / 5 << 8 | (c & 255) * 3 / 5;
    }

    static int lighten(int c) {
        return 0xFF000000 | Math.min(255, (c >> 16 & 255) + 28) << 16 | Math.min(255, (c >> 8 & 255) + 28) << 8 | Math.min(255, (c & 255) + 28);
    }

    private Skin() {}
}
