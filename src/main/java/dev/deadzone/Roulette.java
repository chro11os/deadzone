package dev.deadzone;

import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Red or black. A roulette table at your base: bet any amount of your balance on red or black, the wheel spins,
 * and a win pays 1:1. European wheel, so there's one green 0 that loses both bets (2.7% house edge).
 * Only works at your base (inside the safe zone) and never during a raid. The server picks the number.
 */
final class Roulette {
    static final ResourceLocation OPEN = new ResourceLocation(Deadzone.MODID, "roulette_open");
    static final ResourceLocation BET = new ResourceLocation(Deadzone.MODID, "roulette_bet");
    static final ResourceLocation RESULT = new ResourceLocation(Deadzone.MODID, "roulette_result");

    /** Pocket order around a European wheel. */
    static final int[] WHEEL = {0, 32, 15, 19, 4, 21, 2, 25, 17, 34, 6, 27, 13, 36, 11, 30, 8, 23, 10, 5, 24, 16, 33, 1,
            20, 14, 31, 9, 22, 18, 29, 7, 28, 12, 35, 3, 26};
    private static final java.util.Set<Integer> REDS = java.util.Set.of(1, 3, 5, 7, 9, 12, 14, 16, 18, 19, 21, 23, 25, 27, 30, 32, 34, 36);

    static boolean red(int n) { return REDS.contains(n); }

    static void register() {
        ServerPlayNetworking.registerGlobalReceiver(BET, (server, p, handler, buf, sender) -> {
            boolean red = buf.readBoolean();
            long amount = buf.readLong();
            server.execute(() -> bet(p, red, amount));
        });
    }

    private static boolean allowed(ServerPlayer p) {
        if (Extraction.inRaid(p)) return false;
        return Config.SAFE_ZONE_RADIUS.get() <= 0 || Extraction.inSafeZone(p, p.blockPosition());
    }

    private static void bet(ServerPlayer p, boolean red, long amount) {
        if (!allowed(p)) {
            p.displayClientMessage(Component.literal("Roulette only works at your base").withStyle(ChatFormatting.RED), true);
            return;
        }
        if (amount <= 0 || amount > Bank.balance(p)) return;
        int n = p.getRandom().nextInt(37);
        boolean won = n != 0 && red(n) == red;
        Bank.add(p, won ? amount : -amount);
        FriendlyByteBuf buf = PacketByteBufs.create();
        buf.writeVarInt(n);
        buf.writeBoolean(won);
        buf.writeLong(amount);
        ServerPlayNetworking.send(p, RESULT, buf);
    }

    static final class TableBlock extends Block {
        TableBlock(Properties props) { super(props); }

        @Override
        @SuppressWarnings("deprecation")
        public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
            if (!allowed(p)) p.displayClientMessage(Component.literal("Roulette only works at your base").withStyle(ChatFormatting.RED), true);
            else if (ServerPlayNetworking.canSend(p, OPEN)) ServerPlayNetworking.send(p, OPEN, PacketByteBufs.create());
            return InteractionResult.CONSUME;
        }
    }

    /** Client: the table screen. */
    static final class Client {
        private static final Deque<Integer> HISTORY = new ArrayDeque<>();
        /** Balance from before the current spin, so the HUD doesn't spoil the result. Null when not spinning. */
        private static Long heldBalance;

        static long shownBalance(long real) { return heldBalance != null ? heldBalance : real; }

        static void open() { Minecraft.getInstance().setScreen(new TableScreen()); }

        static void onResult(int n, boolean won, long amount) {
            if (Minecraft.getInstance().screen instanceof TableScreen s) s.spinTo(n, won, amount);
            else heldBalance = null;
        }

        static final class TableScreen extends Screen {
            private static final int W = 300, H = 214, CELL = 26, STRIP_H = 34;
            private static final long SPIN_MS = 4200, RESULT_MS = 3500;
            private static final int RED = 0xC8242C, BLACK = 0x1C1C1E, GREEN = 0x1E8A3C, GOLD = 0xE8B030;

            private long bet = 100;
            private boolean waiting;
            private long spinAt = -1, betAmount;
            private double offsetFrom, offsetTo, offset; // px along the strip
            private int result = -1, lastCell = Integer.MIN_VALUE;
            private boolean won, resultSounded, betRed;
            private Button redBtn, blackBtn;
            private final java.util.List<Button> chips = new java.util.ArrayList<>();

            TableScreen() { super(Component.literal("Roulette")); }

            private int left() { return (width - W) / 2; }

            private int top() { return (height - H) / 2; }

            @Override
            protected void init() {
                chips.clear();
                int x = left() + 10, y = top() + 140;
                String[] labels = {"+10", "+100", "+1K", "+10K", "1/2", "x2", "All in", "Clear"};
                int bw = (W - 20 - 7 * 3) / 8;
                for (int i = 0; i < labels.length; i++) {
                    int idx = i;
                    Button b = Button.builder(Component.literal(labels[i]), btn -> chip(idx)).bounds(x + i * (bw + 3), y, bw, 18).build();
                    chips.add(addRenderableWidget(b));
                }
                int half = (W - 20 - 6) / 2;
                redBtn = addRenderableWidget(new ColorButton(left() + 10, top() + 164, half, 30, "Red", RED, b -> place(true)));
                blackBtn = addRenderableWidget(new ColorButton(left() + 16 + half, top() + 164, half, 30, "Black", 0x3A3A3E, b -> place(false)));
            }

            private long balance() { return shownBalance(Compass.balance); }

            private void chip(int i) {
                long bal = balance();
                switch (i) {
                    case 0 -> bet += 10;
                    case 1 -> bet += 100;
                    case 2 -> bet += 1000;
                    case 3 -> bet += 10000;
                    case 4 -> bet = Math.max(1, bet / 2);
                    case 5 -> bet *= 2;
                    case 6 -> bet = bal;
                    default -> bet = 0;
                }
                bet = Math.max(0, Math.min(bet, bal));
                play(SoundEvents.UI_BUTTON_CLICK.value(), 1.2f, 0.4f);
            }

            private boolean busy() { return waiting || spinning(); }

            private boolean spinning() { return spinAt >= 0 && System.currentTimeMillis() - spinAt < SPIN_MS; }

            private void place(boolean red) {
                if (busy() || bet <= 0 || bet > balance()) return;
                heldBalance = balance();
                waiting = true;
                betRed = red;
                betAmount = bet;
                result = -1;
                FriendlyByteBuf buf = PacketByteBufs.create();
                buf.writeBoolean(red);
                buf.writeLong(bet);
                net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(BET, buf);
            }

            void spinTo(int n, boolean won, long amount) {
                waiting = false;
                this.won = won;
                int pocket = 0;
                for (int i = 0; i < WHEEL.length; i++) if (WHEEL[i] == n) pocket = i;
                double loop = (double) WHEEL.length * CELL;
                offsetFrom = offset % loop;
                // Five full turns, then land on the pocket, a little off centre so it doesn't look scripted.
                double jitter = (Math.random() - 0.5) * CELL * 0.7;
                offsetTo = loop * 5 + pocket * CELL + jitter;
                if (offsetTo <= offsetFrom) offsetTo += loop;
                spinAt = System.currentTimeMillis();
                pendingResult = n;
                resultSounded = false;
            }

            private int pendingResult = -1;

            @Override
            public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
                renderBackground(g);
                long now = System.currentTimeMillis();
                if (spinAt >= 0) {
                    float t = Mth.clamp((now - spinAt) / (float) SPIN_MS, 0, 1);
                    double ease = 1 - Math.pow(1 - t, 4);
                    offset = offsetFrom + (offsetTo - offsetFrom) * ease;
                    if (t >= 1 && !resultSounded) finishSpin();
                }
                boolean busy = busy();
                redBtn.active = blackBtn.active = !busy && bet > 0 && bet <= balance();
                for (Button b : chips) b.active = !busy;

                int x = left(), y = top(), cx = x + W / 2;
                g.fill(x, y, x + W, y + H, 0xF0101418);
                g.fill(x, y, x + W, y + 2, 0xFF000000 | GOLD);
                String title = "Red or black";
                g.drawString(font, title, cx - font.width(title) / 2, y + 8, 0xFFFFFFFF, true);

                // The strip, with a gold marker in the middle.
                int sx = x + 10, sw = W - 20, sy = y + 24;
                g.fill(sx - 1, sy - 1, sx + sw + 1, sy + STRIP_H + 1, 0xFF000000 | GOLD);
                g.enableScissor(sx, sy, sx + sw, sy + STRIP_H);
                int first = (int) Math.floor((offset - sw / 2.0) / CELL) - 1;
                for (int i = first; i <= first + sw / CELL + 3; i++) {
                    int n = WHEEL[Math.floorMod(i, WHEEL.length)];
                    int px = (int) Math.round(sx + sw / 2.0 + i * CELL - offset - CELL / 2.0);
                    int col = n == 0 ? GREEN : red(n) ? RED : BLACK;
                    g.fill(px + 1, sy, px + CELL - 1, sy + STRIP_H, 0xFF000000 | col);
                    String s = Integer.toString(n);
                    g.drawString(font, s, px + CELL / 2 - font.width(s) / 2, sy + STRIP_H / 2 - 4, 0xFFFFFFFF, true);
                }
                g.disableScissor();
                int mx = sx + sw / 2;
                g.fill(mx - 1, sy - 4, mx + 1, sy + STRIP_H + 4, 0xFF000000 | GOLD);
                tickSound();

                // Result.
                long since = spinAt < 0 ? Long.MAX_VALUE : now - spinAt - SPIN_MS;
                if (result >= 0 && since >= 0 && since < RESULT_MS) {
                    float pop = 1 + 0.3f * Math.max(0, 1 - since / 200f);
                    String name = (result == 0 ? "Green " : red(result) ? "Red " : "Black ") + result;
                    String line = won ? "You won " + Bank.format(betAmount) : "You lost " + Bank.format(betAmount);
                    int col = won ? 0x6AF07A : 0xFF5A4A;
                    g.pose().pushPose();
                    g.pose().translate(cx, y + 66, 0);
                    g.pose().scale(2f * pop, 2f * pop, 1);
                    g.drawString(font, line, -font.width(line) / 2, 0, 0xFF000000 | col, true);
                    g.pose().popPose();
                    g.drawString(font, name, cx - font.width(name) / 2, y + 90, 0xFFB0B0B0, true);
                } else if (busy) {
                    String s = (betRed ? "Red" : "Black") + " for " + Bank.format(betAmount);
                    g.drawString(font, s, cx - font.width(s) / 2, y + 72, 0xFFB0B0B0, true);
                }

                // Last results.
                int hx = x + 10, hy = y + 104;
                g.drawString(font, "Last", hx, hy + 2, 0xFF808080, false);
                int i = 0;
                for (int n : HISTORY) {
                    int bx = hx + 28 + i++ * 14;
                    g.fill(bx, hy, bx + 12, hy + 12, 0xFF000000 | (n == 0 ? GREEN : red(n) ? RED : BLACK));
                    String s = Integer.toString(n);
                    g.pose().pushPose();
                    g.pose().translate(bx + 6, hy + 3, 0);
                    g.pose().scale(0.6f, 0.6f, 1);
                    g.drawString(font, s, -font.width(s) / 2, 0, 0xFFFFFFFF, false);
                    g.pose().popPose();
                }

                // Bet and balance.
                String betText = "Bet " + Bank.format(bet), balText = "Balance " + Bank.format(balance());
                g.drawString(font, betText, x + 10, y + 124, 0xFF000000 | GOLD, true);
                g.drawString(font, balText, x + W - 10 - font.width(balText), y + 124, 0xFFD0D0D0, true);
                String foot = "Pays 1:1. Green 0 loses.";
                g.drawString(font, foot, cx - font.width(foot) / 2, y + H - 12, 0xFF707070, false);

                super.render(g, mouseX, mouseY, partialTick);
            }

            private void finishSpin() {
                resultSounded = true;
                result = pendingResult;
                heldBalance = null;
                HISTORY.addFirst(result);
                while (HISTORY.size() > 17) HISTORY.removeLast();
                if (bet > balance()) bet = balance();
                if (won) {
                    play(SoundEvents.PLAYER_LEVELUP, 1.2f, 0.9f);
                    if (betAmount >= 1000) play(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1f, 0.7f);
                } else play(SoundEvents.NOTE_BLOCK_BASS.value(), 0.6f, 1f);
            }

            /** A click every time a pocket passes the marker, rising slightly as the wheel slows. */
            private void tickSound() {
                if (!spinning()) return;
                int cell = (int) Math.floor((offset + CELL / 2.0) / CELL);
                if (cell != lastCell && lastCell != Integer.MIN_VALUE) {
                    float t = Mth.clamp((System.currentTimeMillis() - spinAt) / (float) SPIN_MS, 0, 1);
                    play(SoundEvents.NOTE_BLOCK_HAT.value(), 1.3f + 0.5f * t, 0.35f);
                }
                lastCell = cell;
            }

            @Override
            public void removed() { heldBalance = null; } // closing mid-spin just shows the real balance; the bet is already settled

            @Override
            public boolean isPauseScreen() { return false; }

            private static void play(SoundEvent s, float pitch, float vol) {
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(s, pitch, vol));
            }
        }

        /** A flat coloured button: the bet buttons. */
        static final class ColorButton extends Button {
            private final int color;

            ColorButton(int x, int y, int w, int h, String label, int color, OnPress onPress) {
                super(x, y, w, h, Component.literal(label), onPress, DEFAULT_NARRATION);
                this.color = color;
            }

            @Override
            protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
                int c = !active ? 0x404040 : isHoveredOrFocused() ? brighten(color) : color;
                g.fill(getX(), getY(), getX() + width, getY() + height, 0xFF000000 | c);
                if (isHoveredOrFocused() && active) {
                    g.fill(getX(), getY(), getX() + width, getY() + 1, 0xFFE8B030);
                    g.fill(getX(), getY() + height - 1, getX() + width, getY() + height, 0xFFE8B030);
                }
                var font = Minecraft.getInstance().font;
                g.pose().pushPose();
                g.pose().translate(getX() + width / 2f, getY() + height / 2f - 6, 0);
                g.pose().scale(1.5f, 1.5f, 1);
                String s = getMessage().getString();
                g.drawString(font, s, -font.width(s) / 2, 0, active ? 0xFFFFFFFF : 0xFF909090, true);
                g.pose().popPose();
            }

            private static int brighten(int c) {
                int r = Math.min(255, (c >> 16 & 255) + 40), gr = Math.min(255, (c >> 8 & 255) + 40), b = Math.min(255, (c & 255) + 40);
                return r << 16 | gr << 8 | b;
            }
        }
    }

    private Roulette() {}
}
