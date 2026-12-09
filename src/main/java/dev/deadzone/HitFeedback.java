package dev.deadzone;

import com.mojang.math.Axis;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Apex-style hit feedback and a Valorant-style kill banner, for your own gun hits.
 * - Armored targets carry armor worth ARMOR_HP_PER_POINT per armor point. Your hits wear it down ("tink");
 *   when it runs out it breaks (crack + icon) and stops protecting them at all, like a shield going down.
 * - Unarmored or broken: flesh hits ("thwack"), headshots get their own sharper sound.
 * - Kills flash a red X on the crosshair and pop an emblem under it, with a second "confirmed" sound layered on.
 *   A streak adds pips, a label (double kill ...) and raises the kill sound's pitch.
 * Server decides what was hit (it knows armor and TaCZ's headshot flag), the client plays and draws it.
 * Sounds are from the Jomz Apex SFX pack (deadzone/tools/sfx/wav2ogg.ts). TaCZ's own hit/kill sounds are muted (TaczSoundMixin).
 */
public final class HitFeedback {
    static final ResourceLocation PACKET = new ResourceLocation(Deadzone.MODID, "hit_feedback");
    static final byte FLESH = 0, ARMOR = 1, BREAK = 2;
    /** What the hit did: just damage, downed them, or killed them. */
    static final byte HIT = 0, KNOCK = 1, KILL_HIT = 2;

    static final SoundEvent HIT_BODY = sound("hit.body"), HIT_ARMOR = sound("hit.armor"), HIT_HEAD = sound("hit.head"),
            ARMOR_BREAK = sound("armor.break"), KILL = sound("kill"), KILL_HEADSHOT = sound("kill.headshot"),
            KILL_CONFIRM = sound("kill.confirm"), KNOCK_WHIP = sound("knock");

    private static SoundEvent sound(String id) {
        ResourceLocation rl = new ResourceLocation(Deadzone.MODID, id);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, rl, SoundEvent.createVariableRangeEvent(rl));
    }

    /** Scale for every TaCZ gun sound (TaczSoundMixin), so hits stand out over gunfire. */
    public static float gunVolume() { return Config.SPEC.isLoaded() ? Config.GUN_VOLUME.get().floatValue() : 1f; }

    /** Touch the class during init so the sound events register before the registries freeze. */
    static void register() {}

    static final class Server {
        private static final UUID BROKEN = UUID.fromString("7d1c4e9a-3b2f-4c8d-a6e5-1f0b9c2d8e43");
        /** Armor left per target. Server thread only. */
        private static final Map<LivingEntity, Float> ARMOR_LEFT = new WeakHashMap<>();

        /** From TaCZ's EntityHurtByGunEvent.Post, server side. */
        static void onHit(LivingEntity attacker, Entity hurt, float amount, boolean headshot) {
            if (!(attacker instanceof ServerPlayer player) || !(hurt instanceof LivingEntity target) || target == player) return;
            float left = target instanceof Gunman g && g.downed() ? 0 : ARMOR_LEFT.computeIfAbsent(target, t -> t.getArmorValue() * Config.ENEMY_ARMOR_PER_POINT.get().floatValue());
            byte kind = FLESH;
            if (left > 0) {
                left -= amount;
                ARMOR_LEFT.put(target, Math.max(0, left));
                kind = left > 0 ? ARMOR : BREAK;
                if (kind == BREAK) {
                    strip(target, Attributes.ARMOR);
                    strip(target, Attributes.ARMOR_TOUGHNESS);
                }
            }
            send(player, kind, headshot, target instanceof Gunman g && g.knockedNow() ? KNOCK : HIT);
        }

        /** A knock that didn't come from a gun hit (knife). Gun knocks go through onHit. */
        static void onKnock(ServerPlayer player, boolean headshot) { send(player, FLESH, headshot, KNOCK); }

        /** From TaCZ's EntityKillByGunEvent, server side. */
        static void onKill(LivingEntity attacker, boolean headshot) {
            if (!(attacker instanceof ServerPlayer player)) return;
            send(player, FLESH, headshot, KILL_HIT);
            streakReward(player);
        }

        /** Kill times per player, for streak rewards. Same 6s window as the client's streak counter. */
        private static final Map<ServerPlayer, long[]> STREAK = new WeakHashMap<>(); // {last kill tick, streak}
        private static final int STREAK_TICKS = 120, SPEED_TICKS = 100;
        private static final float HEAL_PER_STREAK = 4; // double kill heals 4 HP, triple 8, quad and up 12

        /** Double kill and up: heal and a short Speed boost, both bigger the longer the streak (capped at a quad). */
        private static void streakReward(ServerPlayer p) {
            long now = p.server.getTickCount();
            long[] s = STREAK.computeIfAbsent(p, k -> new long[]{-STREAK_TICKS, 0});
            s[1] = now - s[0] < STREAK_TICKS ? s[1] + 1 : 1;
            s[0] = now;
            if (s[1] == 3) Contracts.progress(p, Contracts.Type.TRIPLE, 1);
            if (s[1] < 2) return;
            int level = (int) Math.min(s[1] - 1, 3); // 1 = double, 3 = quad and up
            p.heal(HEAL_PER_STREAK * level);
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED, SPEED_TICKS, level - 1, false, false, true));
        }

        private static void strip(LivingEntity target, Attribute attribute) {
            AttributeInstance a = target.getAttribute(attribute);
            if (a != null && a.getModifier(BROKEN) == null)
                a.addTransientModifier(new AttributeModifier(BROKEN, "deadzone armor broken", -1, AttributeModifier.Operation.MULTIPLY_TOTAL));
        }

        private static void send(ServerPlayer player, byte kind, boolean headshot, byte result) {
            if (!ServerPlayNetworking.canSend(player, PACKET)) return;
            FriendlyByteBuf buf = PacketByteBufs.create();
            buf.writeByte(kind); buf.writeBoolean(headshot); buf.writeByte(result);
            ServerPlayNetworking.send(player, PACKET, buf);
        }
    }

    /** Client half; only touched from DeadzoneClient, so its client-only imports never load on a server. */
    static final class Client {
        private static final long STREAK_MS = 6000, BANNER_MS = 1400, X_MS = 450, POP_MS = 130, BREAK_MS = 650;
        private static final float[] STREAK_PITCH = {1f, 1.122f, 1.26f, 1.335f, 1.498f}; // root, 2nd, 3rd, 4th, 5th
        private static final String[] STREAK_NAME = {"", "double kill", "triple kill", "quad kill", "rampage"};
        private static final int WHITE = 0xF2F2EE, HEAD = 0xE8483A, PLATE = 0xBFE0F5, KNOCKED = 0xF2A33A;
        private static final long MARK_MS = 220, MARK_HEAD_MS = 320, MARK_POP_MS = 60, COMBO_MS = 250;

        private static int streak, combo, markColor;
        private static long lastKill = -STREAK_MS, bannerAt = -BANNER_MS, breakAt = -BREAK_MS, markAt = -MARK_HEAD_MS;
        private static boolean bannerHead, bannerKnock, markHead, markKnock;

        static void onPacket(byte kind, boolean headshot, byte result) {
            long now = System.currentTimeMillis();
            Minecraft mc = Minecraft.getInstance();
            if (result == KILL_HIT) {
                streak = now - lastKill < STREAK_MS ? Math.min(5, streak + 1) : 1;
                lastKill = bannerAt = now;
                bannerHead = headshot;
                bannerKnock = false;
                markAt = -MARK_HEAD_MS; // the kill X takes over the crosshair
                play(mc, headshot ? KILL_HEADSHOT : KILL, STREAK_PITCH[streak - 1], 1f);
                play(mc, KILL_CONFIRM, 1f, 0.8f);
                play(mc, KNOCK_WHIP, 1f, 1f);
                return;
            }
            // Hit marker: colour says what the hit did. Quick follow-up hits spread it a little, so a spray reads as a spray.
            combo = now - markAt < COMBO_MS ? Math.min(3, combo + 1) : 0;
            markAt = now;
            markHead = headshot;
            markKnock = result == KNOCK;
            markColor = markKnock ? KNOCKED : headshot ? HEAD : kind == FLESH ? WHITE : PLATE;

            float jitter = 0.96f + mc.level.random.nextFloat() * 0.08f; // no two hits in a spray exactly alike
            switch (kind) {
                case BREAK -> { play(mc, ARMOR_BREAK, 1f, 1f); breakAt = now; }
                case ARMOR -> play(mc, headshot ? HIT_HEAD : HIT_ARMOR, jitter, 1f);
                default -> play(mc, headshot ? HIT_HEAD : HIT_BODY, jitter, 1f);
            }
            if (markKnock) { // downed: the Apex knockdown whip under the hit, and the emblem without its core
                play(mc, KNOCK_WHIP, 1f, 1f);
                bannerAt = now;
                bannerHead = headshot;
                bannerKnock = true;
            }
        }

        private static void play(Minecraft mc, SoundEvent sound, float pitch, float volume) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
        }

        static void render(GuiGraphics g, float partialTick) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.options.hideGui) return;
            long now = System.currentTimeMillis();
            float cx = g.guiWidth() / 2f, cy = g.guiHeight() / 2f;
            if (now - breakAt < BREAK_MS) drawBreak(g, cx, cy - 20, (now - breakAt) / (float) BREAK_MS);
            long markMs = markHead || markKnock ? MARK_HEAD_MS : MARK_MS;
            if (now - markAt < markMs) drawMark(g, cx, cy, now - markAt, markMs);
            if (!bannerKnock && now - bannerAt < X_MS) drawKillX(g, cx, cy, (now - bannerAt) / (float) X_MS);
            if (now - bannerAt < BANNER_MS) drawBanner(g, cx, cy + 34, now - bannerAt);
        }

        /**
         * Hit marker: four short diagonal ticks around the crosshair, gap left open so you can still aim.
         * White body, blue armor, red headshot, orange knock. Pops in slightly big, holds, fades.
         * Headshots and knocks are longer and thicker.
         */
        private static void drawMark(GuiGraphics g, float x, float y, long age, long life) {
            float t = age / (float) life;
            float pop = age < MARK_POP_MS ? 1 + 0.35f * (1 - age / (float) MARK_POP_MS) : 1;
            boolean big = markHead || markKnock;
            float gap = 3.5f + combo * 0.8f, len = big ? 6.5f : 5f, half = big ? 0.9f : 0.6f;
            int color = alpha(t < 0.4f ? 1 : (1 - t) / 0.6f) | markColor, shadow = alpha((t < 0.4f ? 1 : (1 - t) / 0.6f) * 0.5f);
            g.pose().pushPose();
            g.pose().translate(x, y, 0);
            g.pose().scale(pop, pop, 1);
            g.pose().mulPose(Axis.ZP.rotationDegrees(45));
            for (int pass = 0; pass < 2; pass++) { // dark outline first, so it reads on snow and sky
                float o = pass == 0 ? 0.5f : 0;
                int c = pass == 0 ? shadow : color;
                fillF(g, gap - o, -half - o, gap + len + o, half + o, c);
                fillF(g, -gap - len - o, -half - o, -gap + o, half + o, c);
                fillF(g, -half - o, gap - o, half + o, gap + len + o, c);
                fillF(g, -half - o, -gap - len - o, half + o, -gap + o, c);
            }
            g.pose().popPose();
        }

        /** Red X over the crosshair: snaps in oversized, settles, fades. Four arms so the crosshair stays visible in the middle. */
        private static void drawKillX(GuiGraphics g, float x, float y, float t) {
            float size = 1 + 0.6f * (1 - t) * (1 - t) * (1 - t);
            int color = alpha(t < 0.5f ? 1 : (1 - t) * 2) | (bannerHead ? HEAD : 0xD8392B);
            g.pose().pushPose();
            g.pose().translate(x, y, 0);
            g.pose().scale(size, size, 1);
            g.pose().mulPose(Axis.ZP.rotationDegrees(45));
            fillF(g, 3, -1, 10, 1, color);
            fillF(g, -10, -1, -3, 1, color);
            fillF(g, -1, 3, 1, 10, color);
            fillF(g, -1, -10, 1, -3, color);
            g.pose().popPose();
        }

        /** A plate splitting down the middle, halves drifting apart and tipping outward, shards flying. */
        private static void drawBreak(GuiGraphics g, float x, float y, float t) {
            int color = alpha(1 - t * t) | PLATE;
            float gap = 1 + t * 6, tip = t * 18;
            for (int side = -1; side <= 1; side += 2) {
                g.pose().pushPose();
                g.pose().translate(x + side * gap, y, 0);
                g.pose().mulPose(Axis.ZP.rotationDegrees(side * tip));
                // Half a shield: wide top, tapering to a point. Drawn for x < 0 and mirrored.
                halfRect(g, side, 0, -8, 7, 2, color);
                halfRect(g, side, 0, 2, 6, 5, color);
                halfRect(g, side, 0, 5, 4, 7, color);
                halfRect(g, side, 0, 7, 2, 9, color);
                g.pose().popPose();
            }
            for (int i = 0; i < 4; i++) { // shards
                float a = (float) Math.toRadians(-60 + i * 40), d = 6 + t * 16;
                float sx = x + Mth.cos(a) * d * (i < 2 ? -1 : 1), sy = y - 4 + Mth.sin(a) * d * 0.6f + t * t * 10;
                g.fill((int) sx, (int) sy, (int) sx + 2, (int) sy + 2, color);
            }
        }

        private static void halfRect(GuiGraphics g, int side, int inner, int top, int outer, int bottom, int color) {
            if (side < 0) g.fill(-outer, top, -inner, bottom, color);
            else g.fill(inner, top, outer, bottom, color);
        }

        /** Diamond emblem: outlined, solid core (red for a headshot), pips for the streak. Pops in, fades out. */
        private static void drawBanner(GuiGraphics g, float x, float y, long age) {
            float pop = age < POP_MS ? 1 + 0.7f * (1 - age / (float) POP_MS) * (1 - age / (float) POP_MS) : 1;
            float fade = age > BANNER_MS - 350 ? (BANNER_MS - age) / 350f : 1;
            int edge = alpha(fade) | (bannerKnock ? KNOCKED : WHITE), core = alpha(fade) | (bannerHead ? HEAD : WHITE);
            g.pose().pushPose();
            g.pose().translate(x, y, 0);
            g.pose().scale(pop, pop, 1);
            // The icon is the emblem: skull for a kill, cracked skull for a headshot, a knocked-out face for a downed enemy.
            KillIcons.drawShadowed(g, KillIcons.tex(bannerKnock ? "knocked" : bannerHead ? "headshot" : "kill"), 26, bannerKnock ? edge : core);
            if (bannerKnock) { // downed, not dead: no streak
                var font = Minecraft.getInstance().font;
                g.drawString(font, "knocked", -font.width("knocked") / 2, 14, edge, true);
            }
            if (!bannerKnock && streak > 1) {
                int spacing = 8, start = -(streak - 1) * spacing / 2;
                for (int i = 0; i < streak; i++) diamond(g, start + i * spacing, 16, 2.5f, 3, edge);
                String name = STREAK_NAME[streak - 1];
                g.drawString(Minecraft.getInstance().font, name, -Minecraft.getInstance().font.width(name) / 2, 24, edge, true);
            }
            g.pose().popPose();
        }

        /** Square rotated 45°, `r` from center to corner; `w` is the outline width, or >= r for solid. */
        private static void diamond(GuiGraphics g, float x, float y, float r, float w, int color) {
            float s = r / Mth.SQRT_OF_TWO;
            g.pose().pushPose();
            g.pose().translate(x, y, 0);
            g.pose().mulPose(Axis.ZP.rotationDegrees(45));
            g.pose().scale(s, s, 1); // draw in a unit square so fractional sizes stay crisp after rotation
            float k = Math.min(1, w / r);
            fillF(g, -1, -1, 1, -1 + 2 * k, color);
            fillF(g, -1, 1 - 2 * k, 1, 1, color);
            fillF(g, -1, -1 + 2 * k, -1 + 2 * k, 1 - 2 * k, color);
            fillF(g, 1 - 2 * k, -1 + 2 * k, 1, 1 - 2 * k, color);
            g.pose().popPose();
        }

        /** GuiGraphics.fill only takes ints; scale up 100x so unit-square coordinates keep their precision. */
        private static void fillF(GuiGraphics g, float x0, float y0, float x1, float y1, int color) {
            if (x1 <= x0 || y1 <= y0) return;
            g.pose().pushPose();
            g.pose().scale(0.01f, 0.01f, 1);
            g.fill(Math.round(x0 * 100), Math.round(y0 * 100), Math.round(x1 * 100), Math.round(y1 * 100), color);
            g.pose().popPose();
        }

        private static int alpha(float a) { return Math.max(4, Math.round(Mth.clamp(a, 0, 1) * 255)) << 24; }
    }

    private HitFeedback() {}
}
