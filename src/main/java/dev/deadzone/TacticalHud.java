package dev.deadzone;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * Replaces hearts, hunger shanks and armor icons: an hp/armor panel in the bottom-left corner, food beside the hotbar.
 * Called from GuiMixin instead of vanilla Gui.renderPlayerHealth, which vanilla only calls when the player can be hurt.
 */
public final class TacticalHud {
    private static final int LABEL = 0xA0A0A0, VALUE = 0xFFFFFF, LOW_HP = 0xFF5555, LOW_FOOD = 0xFFAA00, ABSORB = 0xFFD24A;
    private static final int TRACK = Skin.TRACK, TRAIL = 0xA83232, ARMOR = 0x8FB4D9;
    private static final int PANEL_W = 128, MARGIN = 6;
    private static final ResourceLocation ICONS = new ResourceLocation("textures/gui/icons.png");

    /** Health the bar's damage trail is still showing; it drains down to real health after a hit. */
    private static float trailHp = -1;
    private static long lastFrame;
    // Per-frame strings and widths, rebuilt only when the value changes. Font widths assume the font doesn't change mid-session.
    private static String cHp, cMax, cAbs, cArmor;
    private static int cHpV, cMaxV, cMaxW, cAbsV, cArmorV, cArmorW, cArmorLabelW;

    public static void draw(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.getCameraEntity() instanceof Player p)) return;

        Font font = mc.font;
        int cx = g.guiWidth() / 2;
        int height = g.guiHeight();
        int y = height - 22;
        int half = TwoSlotHotbar.SLOTS * 10 + 1;
        int right = cx + half + 6;

        vitals(g, font, p, height);

        int food = p.getFoodData().getFoodLevel();
        stat(g, font, "food", String.valueOf(food), right, y + 2, food <= 6 ? LOW_FOOD : VALUE, false); // 6 and below: can't sprint
        int stam = Stamina.shownPercent();
        if (stam >= 0) stat(g, font, "stam", String.valueOf(stam), right, y + 12, Stamina.exhausted() ? LOW_FOOD : VALUE, false);

        airBubbles(g, p, cx + 91, height - 39);
    }

    /**
     * Bottom-left panel: big hp number over an hp bar, then armor as 10 segments of 2 points each (vanilla's armor icons).
     * Sits in the bottom 40px, under where chat starts.
     */
    private static void vitals(GuiGraphics g, Font font, Player p, int height) {
        float health = p.getHealth(), max = Math.max(1f, p.getMaxHealth());
        int x = MARGIN, top = height - MARGIN - 40, inner = PANEL_W - 10;
        Skin.hud(g, x, top, x + PANEL_W, height - MARGIN);

        // hp number at 2x, then "/ max" and any absorption small beside it
        int hpV = Mth.ceil(health), maxV = Mth.ceil(max), absorb = Mth.ceil(p.getAbsorptionAmount()), armor = p.getArmorValue();
        if (cHp == null || hpV != cHpV) { cHpV = hpV; cHp = String.valueOf(hpV); }
        if (cMax == null || maxV != cMaxV) { cMaxV = maxV; cMax = "/ " + maxV; cMaxW = font.width(cMax); }
        if (cAbs == null || absorb != cAbsV) { cAbsV = absorb; cAbs = "+" + absorb; }
        if (cArmor == null || armor != cArmorV) { cArmorV = armor; cArmor = String.valueOf(armor); cArmorW = font.width("armor " + armor); cArmorLabelW = font.width("armor "); }
        String hp = cHp;
        g.pose().pushPose();
        g.pose().translate(x + 5, top + 5, 0);
        g.pose().scale(2f, 2f, 1f);
        g.drawString(font, hp, 0, 0, hpColor(health / max));
        g.pose().popPose();
        int after = x + 5 + font.width(hp) * 2 + 4;
        g.drawString(font, cMax, after, top + 13, LABEL);
        if (absorb > 0) g.drawString(font, cAbs, after + cMaxW + 4, top + 13, ABSORB);

        // hp bar with a trail that drains after damage, about 1s to catch up
        long now = System.nanoTime();
        float dt = lastFrame == 0 ? 0 : Math.min(0.1f, (now - lastFrame) / 1e9f);
        lastFrame = now;
        if (trailHp < health || trailHp > max) trailHp = health;
        else trailHp = Math.max(health, trailHp - Math.max(max * 0.5f, (trailHp - health) * 4f) * dt);
        int barY = top + 24;
        Skin.track(g, x + 5, barY, x + 5 + inner, barY + 5);
        Skin.bar(g, x + 5, barY, x + 5 + Math.round(inner * trailHp / max), barY + 5, TRAIL);
        Skin.bar(g, x + 5, barY, x + 5 + Math.round(inner * health / max), barY + 5, hpColor(health / max));

        // armor: number, then 10 segments
        g.drawString(font, "armor ", x + 5, top + 31, LABEL);
        g.drawString(font, cArmor, x + 5 + cArmorLabelW, top + 31, armor > 0 ? VALUE : LABEL);
        int segX = x + 5 + cArmorW + 5, segW = (x + 5 + inner - segX - 9) / 10;
        for (int i = 0; i < 10; i++) {
            int sx = segX + i * (segW + 1);
            float fill = Mth.clamp((armor - i * 2) / 2f, 0f, 1f); // a half segment for an odd point
            g.fill(sx, top + 33, sx + segW, top + 37, TRACK);
            if (fill > 0) Skin.bar(g, sx, top + 33, sx + Math.round(segW * fill), top + 37, ARMOR);
        }
    }

    /** Vanilla draws air inside the same method we replace, so redraw it where Forge leaves it when food is hidden. */
    private static void airBubbles(GuiGraphics g, Player p, int rightEdge, int y) {
        int air = p.getAirSupply(), max = p.getMaxAirSupply();
        if (!p.isEyeInFluid(FluidTags.WATER) && air >= max) return;
        int full = Mth.ceil((air - 2) * 10.0 / max), popping = Mth.ceil(air * 10.0 / max) - full;
        for (int i = 0; i < full + popping; i++) g.blit(ICONS, rightEdge - i * 8 - 9, y, i < full ? 16 : 25, 18, 9, 9);
    }

    /** "label value", right-aligned to x when alignRight, else starting at x. */
    private static void stat(GuiGraphics g, Font font, String label, String value, int x, int y, int color, boolean alignRight) {
        int labelW = font.width(label + " ");
        int x0 = alignRight ? x - labelW - font.width(value) : x;
        g.drawString(font, label, x0, y, LABEL);
        g.drawString(font, value, x0 + labelW, y, color);
    }

    private TacticalHud() {}

    /** White at full health, yellow at 60%, red from 30% down. */
    static int hpColor(float f) {
        if (f <= 0.3f) return LOW_HP;
        if (f >= 1f) return VALUE;
        return f < 0.6f ? lerp(LOW_HP, 0xFFE070, (f - 0.3f) / 0.3f) : lerp(0xFFE070, VALUE, (f - 0.6f) / 0.4f);
    }

    private static int lerp(int a, int b, float t) {
        int r = (int) Mth.lerp(t, a >> 16 & 255, b >> 16 & 255), gr = (int) Mth.lerp(t, a >> 8 & 255, b >> 8 & 255), bl = (int) Mth.lerp(t, a & 255, b & 255);
        return r << 16 | gr << 8 | bl;
    }
}
