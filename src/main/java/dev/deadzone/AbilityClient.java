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
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;

import java.util.function.BooleanSupplier;

/** Client side of Abilities: the loadout screen, the two skill keys, the cooldown HUD and the disguise skin. */
public final class AbilityClient {
    private static final KeyMapping[] KEYS = new KeyMapping[2];

    private static boolean active;
    private static final int[] SKILL = new int[2], LEFT = new int[2], TOTAL = new int[2];
    private static final byte[] STATE = new byte[2];
    private static int owed;
    private static ResourceLocation disguise;

    /** The skin to draw for the local player while disguised, else null (mixin.client.DisguiseSkinMixin). */
    public static ResourceLocation disguise(Object player) { return player == Minecraft.getInstance().player ? disguise : null; }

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
            int[] v = new int[9];
            if (on) {
                for (int i = 0; i < 2; i++) {
                    v[i * 4] = buf.readVarInt() - 1;
                    v[i * 4 + 1] = buf.readVarInt();
                    v[i * 4 + 2] = buf.readVarInt();
                    v[i * 4 + 3] = buf.readByte();
                }
                v[8] = buf.readVarInt();
            }
            client.execute(() -> {
                for (int i = 0; i < 2; i++) // a cooldown just ran out
                    if (on && active && LEFT[i] > 0 && v[i * 4 + 1] == 0 && TOTAL[i] > 0)
                        client.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(AbilitySounds.get("sk_ready"), 0.95f + (float) Math.random() * 0.1f, 0.6f));
                active = on;
                for (int i = 0; i < 2; i++) {
                    SKILL[i] = v[i * 4];
                    LEFT[i] = v[i * 4 + 1];
                    TOTAL[i] = v[i * 4 + 2];
                    STATE[i] = (byte) v[i * 4 + 3];
                }
                owed = v[8];
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(Abilities.DISGUISE, (client, handler, buf, sender) -> {
            if (!buf.readBoolean()) {
                client.execute(() -> disguise = null);
                return;
            }
            boolean bandit = buf.readBoolean();
            java.util.UUID id = buf.readUUID();
            String name = buf.readUtf();
            client.execute(() -> disguise = DeadzoneClient.gunmanSkin(bandit, id, name));
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            active = false;
            disguise = null;
        });
        HudRenderCallback.EVENT.register(AbilityClient::hud);
    }

    /** Two small panels on the right, above the ammo counter: key, skill, and either the seconds left or a charge bar. */
    private static void hud(GuiGraphics g, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (!active || mc.player == null || mc.options.hideGui || mc.options.renderDebug) return;
        int w = 112, x = g.guiWidth() - w - 6;
        for (int i = 0; i < 2; i++) {
            if (SKILL[i] < 0) continue;
            int y = g.guiHeight() - 86 + i * 19;
            Skin.hud(g, x, y, x + w, y + 16);
            String key = KEYS[i].getTranslatedKeyMessage().getString();
            boolean spent = STATE[i] == Abilities.SPENT, on = STATE[i] == Abilities.ACTIVE, cooling = LEFT[i] > 0;
            int colour = spent || cooling ? 0xFF8A949E : on ? Skin.ORANGE_TOP : 0xFFFFFFFF;
            g.drawString(mc.font, key, x + 4, y + 4, Skin.GOLD, true);
            String name = Abilities.Skill.values()[SKILL[i]].title;
            g.drawString(mc.font, mc.font.plainSubstrByWidth(name, w - 40), x + 16, y + 4, colour, true);
            String right = spent ? "used" : cooling ? Integer.toString((LEFT[i] + 19) / 20) : "";
            g.drawString(mc.font, right, x + w - 4 - mc.font.width(right), y + 4, 0xFFB0B8C0, true);
            if (cooling && TOTAL[i] > 0) Skin.bar(g, x + 1, y + 14, x + 1 + (w - 2) * (TOTAL[i] - LEFT[i]) / TOTAL[i], y + 16, 0x5B86AD);
        }
        if (owed > 0) g.drawString(mc.font, "Owed " + owed, x, g.guiHeight() - 97, 0xFFFF5A4A, true);
    }

    /** Pick two skills and one passive, then deploy. Closing it cancels the drop. */
    private static final class LoadoutScreen extends Screen {
        private static final int W = 360, H = 216, ROW = 18;
        private int first, second, passive;
        private final BlockPos beacon;
        private Button deploy;

        LoadoutScreen(int first, int second, int passive, BlockPos beacon) {
            super(Component.literal("Loadout"));
            this.first = first;
            this.second = second;
            this.passive = passive;
            this.beacon = beacon;
        }

        private int left() { return (width - W) / 2; }

        private int top() { return (height - H) / 2; }

        @Override
        protected void init() {
            int bw = (W - 16 - 4) / 3;
            for (Abilities.Skill s : Abilities.Skill.values()) {
                int i = s.ordinal();
                pick(left() + 8 + i % 3 * (bw + 2), top() + 22 + i / 3 * ROW, bw, s.title, s.about, () -> i == first || i == second, () -> toggle(i));
            }
            for (Abilities.Passive p : Abilities.Passive.values()) {
                int i = p.ordinal();
                pick(left() + 8 + i % 3 * (bw + 2), top() + 128 + i / 3 * ROW, bw, p.title, p.about, () -> i == passive, () -> passive = i);
            }
            deploy = addRenderableWidget(Button.builder(Component.literal("Deploy"), b -> deploy()).bounds(left() + W - 108, top() + H - 26, 100, 20).build());
        }

        private void pick(int x, int y, int w, String title, String about, BooleanSupplier selected, Runnable click) {
            Button b = new Button(x, y, w, ROW - 2, Component.literal(title), btn -> click.run(), text -> text.get()) {
                @Override
                protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
                    boolean on = selected.getAsBoolean();
                    Skin.button(g, getX(), getY(), getX() + width, getY() + height, on ? Skin.ORANGE_TOP : Skin.STEEL_TOP,
                            on ? Skin.ORANGE_BOTTOM : Skin.STEEL_BOTTOM, isHoveredOrFocused());
                    var font = Minecraft.getInstance().font;
                    g.drawString(font, getMessage(), getX() + (width - font.width(getMessage())) / 2, getY() + 4, 0xFFFFFFFF, true);
                }
            };
            b.setTooltip(Tooltip.create(Component.literal(about)));
            addRenderableWidget(b);
        }

        /** Picking a third skill drops the older of the two. */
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
            Skin.panel(g, left(), top(), left() + W, top() + H);
            g.drawString(font, "Pick two skills", left() + 8, top() + 8, 0xFFFFFFFF, true);
            g.drawString(font, "and one passive", left() + 8, top() + 117, 0xFFFFFFFF, true);
            deploy.active = first >= 0 && second >= 0 && passive >= 0;
            String q = KEYS[0].getTranslatedKeyMessage().getString() + ": " + (first < 0 ? "nothing" : Abilities.Skill.values()[first].title);
            String e = KEYS[1].getTranslatedKeyMessage().getString() + ": " + (second < 0 ? "nothing" : Abilities.Skill.values()[second].title);
            g.drawString(font, q, left() + 8, top() + H - 30, Skin.GOLD, true);
            g.drawString(font, e, left() + 8, top() + H - 18, Skin.GOLD, true);
            super.render(g, mouseX, mouseY, partialTick);
        }

        @Override
        public boolean isPauseScreen() { return false; }
    }

    private AbilityClient() {}
}
