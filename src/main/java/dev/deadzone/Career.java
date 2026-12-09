package dev.deadzone;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Client: personal stats screen while Tab (the player list key) is held. Single-player has no player list, so the key
 * is free. Shows the season, current / season peak / top rank, Netherite ingots (one per season finished at Netherite),
 * career stats and past seasons.
 */
final class Career {
    private static final int W = 340, H = 236;
    private static final ItemStack INGOT = new ItemStack(Items.NETHERITE_INGOT), TOTEM = new ItemStack(Items.TOTEM_OF_UNDYING);
    private static final int MEDAL_ROW = 44;
    private static long heldSince = -1;

    /** Card height: taller when there are tournament medals to show. */
    static int height() { return H + (Config.tournamentMedals().isEmpty() ? 0 : MEDAL_ROW); }

    static void render(GuiGraphics g, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null || !mc.options.keyPlayerList.isDown()) { heldSince = -1; return; }
        long now = System.currentTimeMillis();
        if (heldSince < 0) heldSince = now;
        draw(g, mc.font, mc.player.getGameProfile().getName(), Mth.clamp((now - heldSince) / 150f, 0, 1));
    }

    /** The stats card, centred. Also the lobby's Stats screen (Lobby fills Ranks.Client from the saved profile). */
    static void draw(GuiGraphics g, Font font, String playerName, float in) {
        long[] st = Ranks.Client.stats;
        int h = height(), gw = g.guiWidth(), gh = g.guiHeight(), x = (gw - W) / 2, y = (gh - h) / 2 + Math.round((1 - in) * 8);

        g.pose().pushPose();
        g.pose().translate(0, 0, 500);
        g.fill(0, 0, gw, gh, alpha(0.55f * in));
        g.fill(x, y, x + W, y + h, alpha(0.92f * in) | 0x12151A);
        g.fill(x, y, x + W, y + 2, alpha(in) | 0xE8B030);

        // Header.
        g.pose().pushPose();
        g.pose().translate(x + 10, y + 9, 0);
        g.pose().scale(1.5f, 1.5f, 1);
        String clanTag = Ranks.Client.clan.isEmpty() ? "" : "[" + Ranks.Client.clan + "] ";
        g.drawString(font, clanTag + playerName, 0, 0, alpha(in) | 0xFFFFFF, true);
        g.pose().popPose();
        String season = "Season " + Ranks.Client.season;
        g.drawString(font, season, x + W - 10 - font.width(season), y + 11, alpha(in) | 0xE8B030, true);

        // Current, season peak, top rank.
        long rr = Ranks.Client.rr;
        long seasonPeak = Math.max(rr, st[9]), top = Math.max(st[8], seasonPeak);
        int colW = (W - 20) / 3;
        rankBlock(g, font, x + 10, y + 30, colW, "Current", rr, in);
        rankBlock(g, font, x + 10 + colW, y + 30, colW, "Season peak", seasonPeak, in);
        rankBlock(g, font, x + 10 + colW * 2, y + 30, colW, "Top rank achieved", top, in);

        // Netherite ingots: one per season finished at Netherite.
        int ingots = 0;
        for (long peak : Ranks.Client.historyPeaks) if (Ranks.tier(peak) >= Ranks.TOP) ingots++;
        ingots = Config.netheriteIngots(ingots);
        int my = y + 92;
        g.fill(x + 10, my, x + W - 10, my + 34, alpha(0.6f * in) | 0x000000);
        g.drawString(font, "Netherite ingots", x + 16, my + 5, alpha(in) | 0xB0B0B0, false);
        String count = ingots == 0 ? "Finish a season at Netherite" : "x" + ingots;
        g.drawString(font, count, x + 16, my + 19, alpha(in) | (ingots == 0 ? 0x707070 : Ranks.Client.netheriteGlow()), true);
        int shown = Math.min(ingots, 10);
        for (int i = 0; i < shown; i++) {
            int ix = x + W - 14 - 22 * (shown - i), iy = my + 9;
            outline(g, ix - 2, iy - 2, ix + 18, iy + 18, alpha(in) | Ranks.Client.netheriteGlow());
            g.fill(ix - 1, iy - 1, ix + 17, iy + 17, alpha(in) | 0x1A1018);
            if (in > 0.3f) g.renderItem(INGOT, ix, iy);
        }

        // Tournament medals: totem icon and title, one row.
        var medals = Config.tournamentMedals();
        int off = 0;
        if (!medals.isEmpty()) {
            int ty = y + 130, mx = x + 16;
            g.fill(x + 10, ty, x + W - 10, ty + 40, alpha(0.6f * in) | 0x000000);
            g.drawString(font, "Tournament medals", x + 16, ty + 5, alpha(in) | 0xB0B0B0, false);
            for (String m : medals) {
                int w = 22 + font.width(m);
                if (mx + w > x + W - 16) break; // ponytail: one row only, titles past the edge are cut; wrap if you add many
                outline(g, mx - 2, ty + 16, mx + 18, ty + 36, alpha(in) | 0xE8B030);
                g.fill(mx - 1, ty + 17, mx + 17, ty + 35, alpha(in) | 0x1A1608);
                if (in > 0.3f) g.renderItem(TOTEM, mx, ty + 18);
                g.drawString(font, m, mx + 22, ty + 22, alpha(in) | 0xE8B030, true);
                mx += w + 12;
            }
            off = MEDAL_ROW;
        }

        // Career stats.
        long kills = st[0], heads = st[1], deaths = st[2], raids = st[3], extracts = st[4];
        String[][] cells = {
                {String.format("%,d", kills), "Kills"}, {String.format("%.2f", kills / (double) Math.max(1, deaths)), "K/D"},
                {kills == 0 ? "-" : Math.round(100.0 * heads / kills) + "%", "Headshots"}, {String.format("%,d", deaths), "Deaths"},
                {st[5] + " m", "Longest kill"},
                {String.format("%,d", raids), "Raids"}, {raids == 0 ? "-" : Math.round(100.0 * extracts / raids) + "%", "Extracted"},
                {String.format("%,d", st[6]), "Bosses"}, {String.format("%,d", st[7]), "Medals"}, {Bank.format(Compass.balance), "Balance"}};
        int cw = (W - 20) / 5, sy = y + 134 + off;
        for (int i = 0; i < cells.length; i++) {
            int cx = x + 10 + cw * (i % 5) + cw / 2, cy = sy + (i / 5) * 26;
            g.drawString(font, cells[i][0], cx - font.width(cells[i][0]) / 2, cy, alpha(in) | (i == 9 ? 0xE8B030 : 0xFFFFFF), true);
            g.drawString(font, cells[i][1], cx - font.width(cells[i][1]) / 2, cy + 11, alpha(in) | 0x808080, false);
        }

        // Past seasons, newest first.
        int hy = y + 190 + off;
        g.drawString(font, "Past seasons", x + 10, hy, alpha(in) | 0xB0B0B0, false);
        int n = Ranks.Client.historyPeaks.length;
        if (n == 0) g.drawString(font, "None yet", x + 10, hy + 12, alpha(in) | 0x707070, false);
        for (int i = 0; i < Math.min(n, 3); i++) {
            int idx = n - 1 - i;
            long peak = Ranks.Client.historyPeaks[idx];
            int t = Ranks.tier(peak);
            String left = "Season " + Ranks.Client.historySeasons[idx], right = Ranks.name(t) + (t >= Ranks.TOP ? "  " + (peak - (long) Ranks.TOP * Ranks.RR_PER_TIER) + " rr" : "");
            int ry = hy + 12 + i * 11;
            g.drawString(font, left, x + 10, ry, alpha(in) | 0xFFFFFF, false);
            g.drawString(font, right, x + W - 10 - font.width(right), ry, alpha(in) | (t >= Ranks.TOP ? Ranks.Client.netheriteGlow() : Ranks.color(t)), false);
        }
        g.pose().popPose();
    }

    /** Label, rank icon, rank name and RR in the tier. */
    private static void rankBlock(GuiGraphics g, Font font, int x, int y, int w, String label, long rr, float in) {
        int t = Ranks.tier(rr), cx = x + w / 2, c = t >= Ranks.TOP ? Ranks.Client.netheriteGlow() : Ranks.color(t);
        g.drawString(font, label, cx - font.width(label) / 2, y, alpha(in) | 0x909090, false);
        if (in > 0.3f) {
            g.pose().pushPose();
            g.pose().translate(cx, y + 24, 0);
            g.pose().scale(1.75f, 1.75f, 1);
            g.renderItem(Ranks.Client.ICONS[Math.min(t / 3, Ranks.Client.ICONS.length - 1)], -8, -8);
            g.pose().popPose();
        }
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        String name = Ranks.name(t);
        long inTier = t >= Ranks.TOP ? rr - (long) Ranks.TOP * Ranks.RR_PER_TIER : rr % Ranks.RR_PER_TIER;
        g.drawString(font, name, cx - font.width(name) / 2, y + 42, alpha(in) | c, true);
        String r = inTier + " rr";
        g.drawString(font, r, cx - font.width(r) / 2, y + 52, alpha(in) | 0xB0B0B0, false);
        g.pose().popPose();
    }

    private static void outline(GuiGraphics g, int x0, int y0, int x1, int y1, int c) {
        g.fill(x0, y0, x1, y0 + 1, c);
        g.fill(x0, y1 - 1, x1, y1, c);
        g.fill(x0, y0 + 1, x0 + 1, y1 - 1, c);
        g.fill(x1 - 1, y0 + 1, x1, y1 - 1, c);
    }

    private static int alpha(float v) { return Math.max(4, Math.round(Mth.clamp(v, 0, 1) * 255)) << 24; }

    private Career() {}
}
