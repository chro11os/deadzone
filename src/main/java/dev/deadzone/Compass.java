package dev.deadzone;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** PUBG-style heading strip at the top of the screen: ticks every 5°, numbers every 15°, letters on the 8 directions. */
final class Compass {
    private static final int HALF_WIDTH = 140;   // px each side of centre
    private static final float PX_PER_DEG = 2f;   // 30 px between labels so "345" fits; strip shows ±70°
    private static final int Y = 4;
    private static final String[] LETTERS = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
    /** Current raid's exit points, packed BlockPos (y unused). Sent by Extraction.sync. */
    static long[] exits = new long[0];
    /** Your money, sent by Bank.sync. Drawn right of the strip. */
    static long balance;
    private static long moneyVal;
    private static String moneyStr;
    private static int headVal;
    private static String headStr;
    private static final String[] DIST = new String[1024]; // "123m" labels, filled lazily

    static void render(GuiGraphics g, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        Font font = mc.font;
        int cx = mc.getWindow().getGuiScaledWidth() / 2;
        // Minecraft yaw: 0 = south, 180 = north. Compass bearing: 0 = north, 90 = east.
        float bearing = ((mc.player.getViewYRot(partialTick) + 180f) % 360f + 360f) % 360f;

        Skin.hud(g, cx - HALF_WIDTH, Y, cx + HALF_WIDTH, Y + 18);
        g.enableScissor(cx - HALF_WIDTH, Y, cx + HALF_WIDTH, Y + 18);
        int first = (int) Math.floor((bearing - HALF_WIDTH / PX_PER_DEG) / 5f) * 5;
        for (int deg = first; deg <= bearing + HALF_WIDTH / PX_PER_DEG; deg += 5) {
            int x = cx + Math.round((deg - bearing) * PX_PER_DEG);
            int d = Math.floorMod(deg, 360);
            if (d % 45 == 0) {
                String s = LETTERS[d / 45];
                g.drawString(font, s, x - font.width(s) / 2, Y + 2, d == 0 ? 0xFFE8B030 : 0xFFFFFFFF, true);
            } else if (d % 15 == 0) {
                String s = Integer.toString(d);
                g.drawString(font, s, x - font.width(s) / 2, Y + 2, 0xFFB0B0B0, true);
            }
            g.fill(x, Y + 12, x + 1, Y + (d % 15 == 0 ? 18 : 15), 0xC0FFFFFF);
        }
        g.disableScissor();

        // Raid exits: green marker with distance under the strip, pinned to the edge when it's off to the side.
        for (long packed : exits) marker(g, font, mc, cx, bearing, BlockPos.of(packed), 0x55FF55);
        if (RaidEvents.Client.airdrop != RaidEvents.NONE) marker(g, font, mc, cx, bearing, BlockPos.of(RaidEvents.Client.airdrop), 0xFFC033);

        // Battle royale: players left and the zone timer, plus a blue marker to the zone's centre when you're near its edge.
        String zone = Zone.Client.line();
        if (zone != null) {
            var border = mc.level.getWorldBorder();
            if (border.getDistanceToBorder(mc.player) < border.getSize() / 4)
                marker(g, font, mc, cx, bearing, BlockPos.containing(border.getCenterX(), 0, border.getCenterZ()), 0x55AAFF);
            Skin.hud(g, cx - font.width(zone) / 2 - 4, Y + 42, cx + font.width(zone) / 2 + 4, Y + 54);
            g.drawString(font, zone, cx - font.width(zone) / 2, Y + 44, 0xFFFFFFFF, true);
        }

        long shown = Roulette.Client.shownBalance(balance); // held during a roulette spin
        if (moneyStr == null || shown != moneyVal) { moneyVal = shown; moneyStr = String.format("$%,d", shown); }
        String money = moneyStr;
        Skin.hud(g, cx + HALF_WIDTH + 4, Y, cx + HALF_WIDTH + 10 + font.width(money), Y + 18);
        g.drawString(font, money, cx + HALF_WIDTH + 7, Y + 5, 0xFFE8B030, true);

        // Centre marker and exact heading underneath.
        g.fill(cx, Y + 10, cx + 1, Y + 18, 0xFFE8B030);
        int hv = Math.round(bearing) % 360;
        if (hv != headVal || headStr == null) { headVal = hv; headStr = Integer.toString(hv); }
        String h = headStr;
        g.drawString(font, h, cx - font.width(h) / 2 + 1, Y + 21, 0xFFFFFFFF, true);
    }

    /** Marker with distance under the strip, pinned to the edge when it's off to the side. */
    private static void marker(GuiGraphics g, Font font, Minecraft mc, int cx, float bearing, BlockPos e, int rgb) {
        double dx = e.getX() + 0.5 - mc.player.getX(), dz = e.getZ() + 0.5 - mc.player.getZ();
        float target = (float) Math.toDegrees(Math.atan2(dx, -dz));
        float delta = ((target - bearing) % 360f + 540f) % 360f - 180f; // -180..180
        int x = cx + Math.round(Math.max(-HALF_WIDTH, Math.min(HALF_WIDTH, delta * PX_PER_DEG)));
        int color = (Math.abs(delta * PX_PER_DEG) <= HALF_WIDTH ? 0xFF000000 : 0x99000000) | rgb;
        g.fill(x - 2, Y + 13, x + 3, Y + 18, color);
        int dist = (int) Math.round(Math.sqrt(dx * dx + dz * dz));
        String s = dist >= 0 && dist < DIST.length ? (DIST[dist] != null ? DIST[dist] : (DIST[dist] = dist + "m")) : dist + "m";
        g.drawString(font, s, x - font.width(s) / 2, Y + 31, color, true);
    }

    private Compass() {}
}
