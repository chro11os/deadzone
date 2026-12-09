package dev.deadzone;

import com.mojang.math.Axis;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/**
 * Kill medals: special kills pop a medal under the kill emblem and pay a small bonus.
 * Bronze $10, silver $25, gold $75. Several can land on one kill; they line up side by side.
 */
final class Medals {
    static final ResourceLocation PACKET = new ResourceLocation(Deadzone.MODID, "medals");
    static final double LONGSHOT_M = 75, POINT_BLANK_M = 4;

    enum Tier {
        BRONZE(0xC7804A, 10), SILVER(0xD8DCE0, 25), GOLD(0xF5C542, 75);
        final int color, bonus;
        Tier(int color, int bonus) { this.color = color; this.bonus = bonus; }
    }

    enum Medal {
        FIRST_BLOOD("First blood", "first_blood", Tier.BRONZE),
        LONGSHOT("Longshot", "longshot", Tier.SILVER),
        POINT_BLANK("Point blank", "point_blank", Tier.BRONZE),
        AMBUSH("Ambush", "ambush", Tier.BRONZE),
        REVENGE("Revenge", "revenge", Tier.BRONZE),
        CLOSE_CALL("Close call", "close_call", Tier.SILVER),
        MID_AIR("Mid-air", "mid_air", Tier.SILVER),
        SKY_KILL("Sky kill", "sky_kill", Tier.GOLD),
        BOSS_SLAYER("Boss slayer", "boss_slayer", Tier.GOLD),
        SPREE("Killing spree", "spree", Tier.SILVER),
        UNSTOPPABLE("Unstoppable", "unstoppable", Tier.GOLD),
        GODLIKE("Godlike", "godlike", Tier.GOLD);

        final String label;
        final String icon; // file name in textures/gui/kill
        final Tier tier;
        Medal(String label, String icon, Tier tier) { this.label = label; this.icon = icon; this.tier = tier; }
    }

    /** From Ranks.onGunKill, after the raid tally has counted this kill. */
    static void onKill(ServerPlayer p, Gunman g, int raidKills) {
        List<Medal> got = new ArrayList<>();
        double dist = p.distanceTo(g);
        if (raidKills == 1 && Extraction.inRaid(p)) got.add(Medal.FIRST_BLOOD);
        if (g.boss()) got.add(Medal.BOSS_SLAYER);
        if (dist >= LONGSHOT_M) got.add(Medal.LONGSHOT);
        if (dist <= POINT_BLANK_M) got.add(Medal.POINT_BLANK);
        if (g.getTarget() != p) got.add(Medal.AMBUSH); // never knew you were there: target goals only pick you up after a hit lands
        if (p.getLastHurtByMob() == g) got.add(Medal.REVENGE);
        if (p.getHealth() <= p.getMaxHealth() * 0.25f) got.add(Medal.CLOSE_CALL);
        if (p.isFallFlying()) got.add(Medal.SKY_KILL);
        else if (!p.onGround() && !p.isInWater() && !p.onClimbable()) got.add(Medal.MID_AIR);
        if (raidKills == 5) got.add(Medal.SPREE);
        if (raidKills == 10) got.add(Medal.UNSTOPPABLE);
        if (raidKills == 20) got.add(Medal.GODLIKE);
        if (got.isEmpty()) return;

        Stats.add(p, "medals", got.size());
        Bank.reward(p, got.stream().mapToLong(m -> m.tier.bonus).sum(),
                Component.literal(got.size() == 1 ? got.get(0).label : got.size() + " medals"));
        if (!ServerPlayNetworking.canSend(p, PACKET)) return;
        FriendlyByteBuf buf = PacketByteBufs.create();
        buf.writeByte(got.size());
        for (Medal m : got) buf.writeByte(m.ordinal());
        ServerPlayNetworking.send(p, PACKET, buf);
    }

    /** Client: medals in a row under the kill emblem. Each pops in, stays 2.2s, fades. New ones queue 250ms apart. */
    static final class Client {
        private static final long LIFE = 2200, STAGGER = 250, POP = 220;
        private record Shown(Medal medal, long at, boolean[] sounded) {}
        private static final List<Shown> SHOWN = new ArrayList<>();
        private static long lastAt;

        static void onPacket(FriendlyByteBuf buf) {
            int n = buf.readByte();
            Medal[] got = new Medal[n];
            for (int i = 0; i < n; i++) got[i] = Medal.values()[Math.floorMod(buf.readByte(), Medal.values().length)];
            Minecraft.getInstance().execute(() -> {
                long now = System.currentTimeMillis();
                for (Medal m : got) {
                    lastAt = Math.max(now, lastAt + STAGGER);
                    SHOWN.add(new Shown(m, lastAt, new boolean[1]));
                }
            });
        }

        static void render(GuiGraphics g, float partialTick) {
            Minecraft mc = Minecraft.getInstance();
            long now = System.currentTimeMillis();
            SHOWN.removeIf(s -> now - s.at > LIFE);
            if (SHOWN.isEmpty() || mc.options.hideGui) return;
            List<Shown> live = SHOWN.stream().filter(s -> now >= s.at).toList();
            Font font = mc.font;
            int spacing = 58, cx = g.guiWidth() / 2, y = g.guiHeight() / 2 + 84;
            int x0 = cx - (live.size() - 1) * spacing / 2;
            for (int i = 0; i < live.size(); i++) {
                Shown s = live.get(i);
                long age = now - s.at;
                if (!s.sounded[0]) {
                    s.sounded[0] = true;
                    var sound = s.medal.tier == Tier.GOLD ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : SoundEvents.EXPERIENCE_ORB_PICKUP;
                    mc.getSoundManager().play(SimpleSoundInstance.forUI(sound, s.medal.tier == Tier.SILVER ? 1.3f : 1f, s.medal.tier == Tier.GOLD ? 0.5f : 0.8f));
                }
                float p = Mth.clamp(age / (float) POP, 0, 1), q = p - 1;
                float scale = 2f - (1 + 2.7f * q * q * q + 1.7f * q * q); // 2x down to 1x with a slight overshoot
                float fade = age > LIFE - 300 ? (LIFE - age) / 300f : 1;
                int a = Math.max(4, Math.round(Mth.clamp(fade * Math.min(1, p * 2), 0, 1) * 255)) << 24;
                int c = s.medal.tier.color;
                g.pose().pushPose();
                g.pose().translate(x0 + i * spacing, y, 0);
                g.pose().scale(scale, scale, 1);
                // Diamond plate in the tier colour, dark inside, item on top.
                g.pose().pushPose();
                g.pose().mulPose(Axis.ZP.rotationDegrees(45));
                g.fill(-12, -12, 12, 12, a | c);
                g.fill(-10, -10, 10, 10, a | 0x181818);
                g.pose().popPose();
                if (fade > 0.1f) {
                    KillIcons.draw(g, KillIcons.tex(s.medal.icon), 22, a | c);
                }
                g.pose().translate(0, 0, 200);
                String label = s.medal.label;
                g.drawString(font, label, -font.width(label) / 2, 20, a | c, true);
                g.pose().popPose();
            }
        }
    }

    private Medals() {}
}
