package dev.deadzone;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.ArrayDeque;
import java.util.Deque;

/** Client side of the kill feed: the last few kills, newest on top, in the top-right corner. Drawn from HudRenderCallback. */
final class KillFeedHud {
    private static final int MAX_LINES = 5;
    private static final long SHOW_MS = 6000, FADE_MS = 1000;

    private record Entry(Component line, long addedAt) {}

    private static final Deque<Entry> ENTRIES = new ArrayDeque<>();

    static void add(KillFeed.Kill kill) {
        ENTRIES.addFirst(new Entry(kill.line(), System.currentTimeMillis()));
        while (ENTRIES.size() > MAX_LINES) ENTRIES.removeLast();
    }

    static void render(GuiGraphics graphics, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null) return;
        int width = graphics.guiWidth();
        long now = System.currentTimeMillis();
        // Newest is first, so the oldest is last; only prune when it has expired.
        while (!ENTRIES.isEmpty() && now - ENTRIES.peekLast().addedAt > SHOW_MS) ENTRIES.removeLast();

        Font font = mc.font;
        // Vanilla draws status effect icons in this corner (two rows, 52 px); start below them when any are active.
        int y = mc.player.getActiveEffects().isEmpty() ? 6 : 58;
        for (Entry entry : ENTRIES) {
            long left = SHOW_MS - (now - entry.addedAt);
            int alpha = (int) (255 * Math.min(1f, left / (float) FADE_MS));
            if (alpha > 8) { // the font renderer treats near-zero alpha as fully opaque
                int x = width - font.width(entry.line) - 8;
                graphics.fill(x - 4, y - 3, width - 4, y + 11, (alpha * 3 / 4) << 24); // Skin.hud, fading with the line
                graphics.fill(x - 3, y - 2, width - 5, y + 10, (alpha * 2 / 3) << 24 | 0x0B1117);
                graphics.fill(x - 3, y - 2, x - 2, y + 10, (alpha * 3 / 4) << 24 | 0x5B86AD);
                graphics.drawString(font, entry.line, x, y, 0xFFFFFF | alpha << 24);
            }
            y += 13;
        }
    }

    private KillFeedHud() {}
}
