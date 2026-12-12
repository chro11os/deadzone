package dev.deadzone;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** The card roulette: three vertical reels spin and stop one after another on what the server dealt. */
final class CardsClient {
    static void register() {
        ClientPlayNetworking.registerGlobalReceiver(Cards.DEAL, (client, handler, buf, sender) -> {
            int n = buf.readVarInt();
            List<Cards.Card> dealt = new ArrayList<>();
            for (int i = 0; i < n; i++) dealt.add(Cards.Card.values()[buf.readVarInt()]);
            client.execute(() -> client.setScreen(new Reels(dealt)));
        });
    }

    private static final class Reels extends Screen {
        private static final int CELL_H = 44, COL_W = 104, GAP = 10, ROWS = 3, LANDING = 34, LENGTH = 40;
        private static final int[] SPIN_MS = {2600, 3400, 4200};

        private final List<Cards.Card> dealt;
        private final List<List<Cards.Card>> reels = new ArrayList<>();
        private long start;
        private int lastTick;
        private Button deploy;

        Reels(List<Cards.Card> dealt) {
            super(Component.literal("Cards"));
            this.dealt = dealt;
            Random r = new Random();
            Cards.Card[] all = Cards.Card.values();
            for (Cards.Card result : dealt) {
                List<Cards.Card> reel = new ArrayList<>();
                for (int i = 0; i < LENGTH; i++) reel.add(all[r.nextInt(all.length)]);
                reel.set(LANDING, result);
                reels.add(reel);
            }
        }

        private int panelW() { return dealt.size() * COL_W + (dealt.size() - 1) * GAP + 24; }

        private int left() { return (width - panelW()) / 2; }

        private int top() { return height / 2 - 100; }

        @Override
        protected void init() {
            start = System.currentTimeMillis();
            deploy = addRenderableWidget(Button.builder(Component.literal("Deploy"), b -> {
                ClientPlayNetworking.send(Cards.GO, PacketByteBufs.create());
                onClose();
            }).bounds(width / 2 - 50, top() + 24 + ROWS * CELL_H + 52, 100, 20).build());
        }

        private float progress(int col) { return Mth.clamp((System.currentTimeMillis() - start) / (float) SPIN_MS[Math.min(col, SPIN_MS.length - 1)], 0, 1); }

        private boolean done() { return progress(dealt.size() - 1) >= 1; }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            renderBackground(g);
            int x0 = left(), y0 = top(), wy = y0 + 24;
            Skin.panel(g, x0, y0, x0 + panelW(), wy + ROWS * CELL_H + 80);
            g.drawString(font, "Your cards", x0 + 8, y0 + 8, 0xFFFFFFFF, true);
            deploy.active = done();

            for (int col = 0; col < dealt.size(); col++) {
                int cx = x0 + 12 + col * (COL_W + GAP);
                double ease = 1 - Math.pow(1 - progress(col), 4);
                double offset = ease * (LANDING - 1) * CELL_H; // the top of the first visible row; the landing cell ends in the middle row
                g.fill(cx - 1, wy - 1, cx + COL_W + 1, wy + ROWS * CELL_H + 1, 0xFF000000);
                g.enableScissor(cx, wy, cx + COL_W, wy + ROWS * CELL_H);
                int first = (int) Math.floor(offset / CELL_H);
                for (int i = first; i <= first + ROWS; i++) {
                    if (i < 0 || i >= LENGTH) continue;
                    Cards.Card c = reels.get(col).get(i);
                    int y = (int) Math.round(wy + i * CELL_H - offset);
                    int rgb = 0xFF000000 | (c.tier.color.getColor() == null ? 0xFFFFFF : c.tier.color.getColor());
                    g.fill(cx + 2, y + 2, cx + COL_W - 2, y + CELL_H - 2, 0xFF1A2128);
                    g.fill(cx + 2, y + 2, cx + 5, y + CELL_H - 2, rgb);
                    g.drawString(font, font.plainSubstrByWidth(c.title, COL_W - 16), cx + 9, y + 10, 0xFFFFFFFF, true);
                    g.drawString(font, c.tier.name().charAt(0) + c.tier.name().substring(1).toLowerCase(java.util.Locale.ROOT), cx + 9, y + 24, rgb, true);
                }
                g.disableScissor();
                int my = wy + CELL_H; // the marker around the middle row
                g.fill(cx - 3, my, cx, my + CELL_H, 0xFF000000 | Skin.GOLD);
                g.fill(cx + COL_W, my, cx + COL_W + 3, my + CELL_H, 0xFF000000 | Skin.GOLD);
                if (done()) {
                    String about = font.plainSubstrByWidth(dealt.get(col).about(), COL_W + GAP);
                    g.drawString(font, about, cx + (COL_W - font.width(about)) / 2, wy + ROWS * CELL_H + 8, 0xFFB0B8C0, true);
                }
            }
            tickSound();
            super.render(g, mouseX, mouseY, partialTick);
        }

        /** A click each time the first reel passes a row. */
        private void tickSound() {
            int row = (int) (((1 - Math.pow(1 - progress(0), 4)) * (LANDING - 1)));
            if (row == lastTick || progress(0) >= 1) return;
            lastTick = row;
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(AbilitySounds.get("ui_data"), 1f, 0.5f));
        }

        @Override
        public boolean isPauseScreen() { return false; }
    }

    private CardsClient() {}
}
