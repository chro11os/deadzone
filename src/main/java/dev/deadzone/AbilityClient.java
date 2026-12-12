package dev.deadzone;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.function.BooleanSupplier;

/** Client side of Abilities: the loadout screen, the two ability keys and the cooldown HUD. */
public final class AbilityClient {
    private static final KeyMapping[] KEYS = new KeyMapping[2];

    private static boolean active;
    private static final int[] SKILL = new int[2], LEFT = new int[2], TOTAL = new int[2], CHARGES = new int[2];
    private static final byte[] STATE = new byte[2];

    /** Overclock is running: the gun's own fire timer and reload need to know (mixin.client.TaczOverclock*). */
    public static boolean overclocked() {
        if (!active) return false;
        for (int i = 0; i < 2; i++)
            if (SKILL[i] == Abilities.Skill.OVERCLOCK.ordinal() && STATE[i] == Abilities.ACTIVE) return true;
        return false;
    }

    /** Divide the shot wait by this while overclocked. */
    public static double overclockRate() { return Abilities.overclockRate(); }

    static void register() {
        int[] defaults = {GLFW.GLFW_KEY_Q, GLFW.GLFW_KEY_G};
        for (int i = 0; i < 2; i++)
            KEYS[i] = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.deadzone.skill" + (i + 1), InputConstants.Type.KEYSYM, defaults[i], "key.categories.deadzone"));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            for (int i = 0; i < 2; i++)
                while (KEYS[i].consumeClick())
                    if (active && ClientPlayNetworking.canSend(Abilities.USE)) {
                        FriendlyByteBuf buf = PacketByteBufs.create();
                        buf.writeVarInt(i);
                        ClientPlayNetworking.send(Abilities.USE, buf);
                    }
        });
        ClientPlayNetworking.registerGlobalReceiver(Abilities.OPEN, (client, handler, buf, sender) -> {
            int first = buf.readVarInt() - 1, second = buf.readVarInt() - 1, passive = buf.readVarInt() - 1;
            BlockPos beacon = buf.readBlockPos();
            client.execute(() -> client.setScreen(new LoadoutScreen(first, second, passive, beacon)));
        });
        ClientPlayNetworking.registerGlobalReceiver(Abilities.HUD, (client, handler, buf, sender) -> {
            boolean on = buf.readBoolean();
            int[] v = new int[10];
            if (on) {
                for (int i = 0; i < 2; i++) {
                    v[i * 5] = buf.readVarInt() - 1;
                    v[i * 5 + 1] = buf.readVarInt();
                    v[i * 5 + 2] = buf.readVarInt();
                    v[i * 5 + 3] = buf.readByte();
                    v[i * 5 + 4] = buf.readVarInt();
                }
            }
            client.execute(() -> {
                for (int i = 0; i < 2; i++) // a cooldown just ran out
                    if (on && active && LEFT[i] > 0 && v[i * 5 + 1] == 0 && TOTAL[i] > 0)
                        client.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(AbilitySounds.get("sk_ready"), 0.95f + (float) Math.random() * 0.1f, 0.6f));
                active = on;
                for (int i = 0; i < 2; i++) {
                    SKILL[i] = v[i * 5];
                    LEFT[i] = v[i * 5 + 1];
                    TOTAL[i] = v[i * 5 + 2];
                    STATE[i] = (byte) v[i * 5 + 3];
                    CHARGES[i] = v[i * 5 + 4];
                }
            });
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> active = false);
        HudRenderCallback.EVENT.register(AbilityClient::hud);
    }

    /** Pale blue edges that pulse while Avoid is on, so you can tell you are untargetable. */
    private static void avoidOverlay(GuiGraphics g, Minecraft mc) {
        int w = g.guiWidth(), h = g.guiHeight(), e = h / 3;
        int a = 0x70 + (int) (0x30 * Math.sin(mc.player.tickCount * 0.6)), hi = a << 24 | 0x9FD8FF, lo = 0x009FD8FF;
        g.fill(0, 0, w, h, 0x18CFEFFF); // faint wash over the whole screen
        g.fillGradient(0, 0, w, e, hi, lo);
        g.fillGradient(0, h - e, w, h, lo, hi);
        g.fillGradient(0, 0, e, h, hi, lo);
        g.fillGradient(w - e, 0, w, h, lo, hi);
    }

    /** Two small panels on the right, above the ammo counter: key, ability, and either the seconds left, the charges or a charge bar. */
    private static void hud(GuiGraphics g, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (!active || mc.player == null || mc.options.hideGui || mc.options.renderDebug) return;
        int w = 112, x = g.guiWidth() - w - 6;
        for (int i = 0; i < 2; i++) if (SKILL[i] == Abilities.Skill.AVOID.ordinal() && STATE[i] == Abilities.ACTIVE) avoidOverlay(g, mc);
        for (int i = 0; i < 2; i++) {
            if (SKILL[i] < 0) continue;
            int y = g.guiHeight() - 86 + i * 19;
            Skin.hud(g, x, y, x + w, y + 16);
            String key = KEYS[i].getTranslatedKeyMessage().getString();
            boolean on = STATE[i] == Abilities.ACTIVE, cooling = LEFT[i] > 0;
            int colour = cooling ? 0xFF8A949E : on ? 0xFFE8E6E1 : 0xFFFFFFFF;
            g.drawString(mc.font, key, x + 4, y + 4, 0xFFE8E6E1, true);
            String name = Abilities.Skill.values()[SKILL[i]].title;
            g.drawString(mc.font, mc.font.plainSubstrByWidth(name, w - 40), x + 16, y + 4, colour, true);
            String right = cooling ? Integer.toString((LEFT[i] + 19) / 20) : CHARGES[i] > 0 || SKILL[i] == Abilities.Skill.AVOID.ordinal() ? "x" + CHARGES[i] : "";
            g.drawString(mc.font, right, x + w - 4 - mc.font.width(right), y + 4, 0xFFB0B8C0, true);
            if (cooling && TOTAL[i] > 0) g.fill(x + 1, y + 14, x + 1 + (w - 2) * (TOTAL[i] - LEFT[i]) / TOTAL[i], y + 16, 0xFF8A949E);
        }
    }

    /** Pick two abilities and one passive, or a preset, then deploy. Closing it cancels the drop. */
    private static final class LoadoutScreen extends Screen {
        private static final int W = 440, ROW = 18, COLS = 4;
        private int first, second, passive;
        private final BlockPos beacon;
        private Button deploy;
        private int h, passiveTop, presetTop;

        LoadoutScreen(int first, int second, int passive, BlockPos beacon) {
            super(Component.literal("Loadout"));
            this.first = first;
            this.second = second;
            this.passive = passive;
            this.beacon = beacon;
        }

        private int left() { return (width - W) / 2; }

        private int top() { return (height - h) / 2; }

        private static int rows(int n, int cols) { return (n + cols - 1) / cols; }

        @Override
        protected void init() {
            int skillsTop = 22;
            passiveTop = skillsTop + rows(Abilities.Skill.values().length, COLS) * ROW + 16;
            presetTop = passiveTop + rows(Abilities.Passive.values().length, COLS) * ROW + 16;
            h = presetTop + rows(Abilities.PRESETS.size(), 5) * ROW + 36;
            int bw = (W - 16 - (COLS - 1) * 2) / COLS;
            for (Abilities.Skill s : Abilities.Skill.values()) {
                int i = s.ordinal();
                pick(left() + 8 + i % COLS * (bw + 2), top() + skillsTop + i / COLS * ROW, bw, s.title, s.about + "\n[" + s.tagLine() + "]", () -> i == first || i == second, () -> toggle(i));
            }
            for (Abilities.Passive p : Abilities.Passive.values()) {
                int i = p.ordinal();
                pick(left() + 8 + i % COLS * (bw + 2), top() + passiveTop + i / COLS * ROW, bw, p.title, p.about, () -> i == passive, () -> passive = i);
            }
            int pw = (W - 16 - 4 * 2) / 5;
            for (int k = 0; k < Abilities.PRESETS.size(); k++) {
                Abilities.Preset pre = Abilities.PRESETS.get(k);
                String tip = pre.first().title + " + " + pre.second().title + ", " + pre.passive().title;
                pick(left() + 8 + k % 5 * (pw + 2), top() + presetTop + k / 5 * ROW, pw, pre.name(), tip, () -> false, () -> {
                    first = pre.first().ordinal();
                    second = pre.second().ordinal();
                    passive = pre.passive().ordinal();
                });
            }
            deploy = addRenderableWidget(Button.builder(Component.literal("Deploy"), b -> deploy()).bounds(left() + W - 108, top() + h - 26, 100, 20).build());
        }

        private void pick(int x, int y, int w, String title, String about, BooleanSupplier selected, Runnable click) {
            Button b = new Button(x, y, w, ROW - 2, Component.literal(title), btn -> click.run(), text -> text.get()) {
                @Override
                protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
                    boolean on = selected.getAsBoolean();
                    Skin.button(g, getX(), getY(), getX() + width, getY() + height, on ? Skin.ORANGE_TOP : Skin.STEEL_TOP,
                            on ? Skin.ORANGE_BOTTOM : Skin.STEEL_BOTTOM, isHoveredOrFocused());
                    var font = Minecraft.getInstance().font;
                    String text = font.plainSubstrByWidth(getMessage().getString(), width - 4);
                    g.drawString(font, text, getX() + (width - font.width(text)) / 2, getY() + 4, 0xFFFFFFFF, true);
                }
            };
            b.setTooltip(Tooltip.create(Component.literal(about)));
            addRenderableWidget(b);
        }

        /** Picking a third ability drops the older of the two. */
        private void toggle(int i) {
            if (i == first) {
                first = second;
                second = -1;
            } else if (i == second) second = -1;
            else if (first < 0) first = i;
            else if (second < 0) second = i;
            else {
                first = second;
                second = i;
            }
        }

        private void deploy() {
            FriendlyByteBuf buf = PacketByteBufs.create();
            buf.writeVarInt(first);
            buf.writeVarInt(second);
            buf.writeVarInt(passive);
            buf.writeBlockPos(beacon);
            ClientPlayNetworking.send(Abilities.DEPLOY, buf);
            onClose();
        }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            renderBackground(g);
            Skin.panel(g, left(), top(), left() + W, top() + h);
            g.drawString(font, "Pick two abilities", left() + 8, top() + 8, 0xFFFFFFFF, true);
            g.drawString(font, "and one passive", left() + 8, top() + passiveTop - 12, 0xFFFFFFFF, true);
            g.drawString(font, "or start from a preset", left() + 8, top() + presetTop - 12, 0xFFFFFFFF, true);
            deploy.active = first >= 0 && second >= 0 && passive >= 0;
            String q = KEYS[0].getTranslatedKeyMessage().getString() + ": " + (first < 0 ? "nothing" : Abilities.Skill.values()[first].title);
            String e = KEYS[1].getTranslatedKeyMessage().getString() + ": " + (second < 0 ? "nothing" : Abilities.Skill.values()[second].title);
            g.drawString(font, q, left() + 8, top() + h - 30, 0xFFE8E6E1, true);
            g.drawString(font, e, left() + 8, top() + h - 18, 0xFFE8E6E1, true);
            super.render(g, mouseX, mouseY, partialTick);
        }

        @Override
        public boolean isPauseScreen() { return false; }
    }

    private AbilityClient() {}
}
