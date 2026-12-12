package dev.deadzone;

import dev.deadzone.GameEvents.Tier;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What happens during a raid besides the exits: one airdrop, maybe a boss, and a running tally for the match summary
 * shown when the raid ends (extracted or dead). Kept in memory: quitting mid-raid starts a fresh tally and timers.
 */
final class RaidEvents {
    static final ResourceLocation SUMMARY = new ResourceLocation(Deadzone.MODID, "summary");
    static final ResourceLocation AIRDROP = new ResourceLocation(Deadzone.MODID, "airdrop");
    static final long NONE = Long.MIN_VALUE;

    private static final int AIRDROP_MIN = 60 * 20, AIRDROP_MAX = 150 * 20;  // ticks after the drop
    private static final int AIRDROP_DIST_MIN = 60, AIRDROP_DIST_MAX = 110;  // inside simulation distance, so it falls in view
    private static final int AIRDROP_GUARDS = 4, AIRDROP_ALERT = 96;
    private static final int BOSS_MIN = 90 * 20, BOSS_MAX = 240 * 20;
    private static final int BOSS_SQUAD = 3;

    static final class Session {
        long start, airdropAt = -1, bossAt = -1, money;
        int kills, headshots, longest, bosses;
    }

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();

    static void register() {
        ServerTickEvents.END_SERVER_TICK.register(RaidEvents::tick);
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.JOIN.register((h, s, server) -> sendAirdrop(h.player, NONE)); // no beam left over from another world
    }

    private static Session session(ServerPlayer p) {
        return SESSIONS.computeIfAbsent(p.getUUID(), id -> { Session s = new Session(); s.start = p.server.getTickCount(); return s; });
    }

    /** New raid: fresh tally, airdrop and boss timers. */
    static void start(ServerPlayer p) {
        SESSIONS.remove(p.getUUID());
        Session s = session(p);
        RandomSource r = p.getRandom();
        long now = p.server.getTickCount();
        if (Config.AIRDROPS.get()) s.airdropAt = now + AIRDROP_MIN + r.nextInt(AIRDROP_MAX - AIRDROP_MIN);
        if (r.nextDouble() < Config.BOSS_CHANCE.get()) s.bossAt = now + BOSS_MIN + r.nextInt(BOSS_MAX - BOSS_MIN);
    }

    /** Counts the kill toward this raid. Returns the raid's kill count so far, 0 outside a raid. */
    static int onKill(ServerPlayer p, Gunman g, boolean headshot) {
        if (!Extraction.inRaid(p)) return 0;
        Session s = session(p);
        s.kills++;
        if (headshot) s.headshots++;
        if (g.boss()) s.bosses++;
        s.longest = Math.max(s.longest, Math.round(p.distanceTo(g)));
        Zone.Client.kills = s.kills; // live count on the battle royale HUD line
        return s.kills;
    }

    /** Every reward that goes through Bank.reward during a raid. */
    static void onMoney(ServerPlayer p, long amount) {
        if (Extraction.inRaid(p)) session(p).money += amount;
    }

    private static void tick(MinecraftServer server) {
        long now = server.getTickCount();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!Extraction.inRaid(p) || p.isSpectator()) continue;
            Session s = session(p);
            if (s.airdropAt > 0 && now >= s.airdropAt) { s.airdropAt = -1; airdrop(p); }
            if (s.bossAt > 0 && now >= s.bossAt) { s.bossAt = -1; boss(p); }
        }
    }

    // ---- Airdrop ----

    private static void airdrop(ServerPlayer p) {
        ServerLevel lvl = p.serverLevel();
        RandomSource r = lvl.random;
        double angle = r.nextDouble() * Math.PI * 2, dist = AIRDROP_DIST_MIN + r.nextDouble() * (AIRDROP_DIST_MAX - AIRDROP_DIST_MIN);
        double dx = Math.cos(angle) * dist, dz = Math.sin(angle) * dist;
        var border = lvl.getWorldBorder();
        if (Zone.active(lvl) && border.getDistanceToBorder(p.getX() + dx, p.getZ() + dz) < 16) { // outside the zone: aim at its centre instead
            dx = (border.getCenterX() - p.getX()) * 0.5; dz = (border.getCenterZ() - p.getZ()) * 0.5;
            dist = Math.sqrt(dx * dx + dz * dz);
        }
        int x = (int) (p.getX() + dx), z = (int) (p.getZ() + dz);
        lvl.getChunk(x >> 4, z >> 4);
        BlockPos ground = lvl.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));

        Tier tier = Tier.EPIC; // best of three rolls, never below epic
        for (int i = 0; i < 3; i++) { Tier t = Tier.roll(r); if (t.ordinal() > tier.ordinal()) tier = t; }
        List<net.minecraft.world.item.ItemStack> loot = GameEvents.rollLoot(lvl, tier, 2, Tier.RARE.table, GameEvents.SUPPLY_TABLE);
        LootBox box = GameEvents.placeBox(lvl, ground.getX() + 0.5, Math.min(ground.getY() + 50, lvl.getMaxBuildHeight() - 2), ground.getZ() + 0.5, tier, loot, true);
        if (box == null) return;
        box.airdropOwner = p.getUUID();

        // A soldier squad lands with it, and anyone nearby heads there.
        Zone.spawnEvent(lvl, Deadzone.SOLDIER.get(), ground.getX() + r.nextGaussian() * 6, ground.getZ() + r.nextGaussian() * 6, AIRDROP_GUARDS, null);
        for (Gunman g : lvl.getEntitiesOfClass(Gunman.class, new net.minecraft.world.phys.AABB(ground).inflate(AIRDROP_ALERT), g -> g.getTarget() == null))
            g.getNavigation().moveTo(ground.getX() + 0.5, ground.getY(), ground.getZ() + 0.5, 1.0);

        p.displayClientMessage(Component.literal("Airdrop incoming: " + (int) dist + "m " + GameEvents.direction(dx, dz) + ". Guarded.").withStyle(ChatFormatting.GOLD), true);
        p.playNotifySound(SoundEvents.BEACON_ACTIVATE, SoundSource.AMBIENT, 1f, 0.8f);
        sendAirdrop(p, ground.asLong());
    }

    /** First time the airdrop is opened (or it's gone): beam off, contract progress. */
    static void airdropLooted(ServerPlayer owner, boolean opened) {
        sendAirdrop(owner, NONE);
        if (opened) Contracts.progress(owner, Contracts.Type.AIRDROP, 1);
    }

    static void sendAirdrop(ServerPlayer p, long pos) {
        if (!ServerPlayNetworking.canSend(p, AIRDROP)) return;
        FriendlyByteBuf buf = PacketByteBufs.create();
        buf.writeLong(pos);
        ServerPlayNetworking.send(p, AIRDROP, buf);
    }

    // ---- Boss ----

    private static void boss(ServerPlayer p) {
        ServerLevel lvl = p.serverLevel();
        RandomSource r = lvl.random;
        double angle = r.nextDouble() * Math.PI * 2, dist = 40 + r.nextDouble() * 10;
        List<Gunman> squad = Zone.spawnEvent(lvl, Deadzone.SOLDIER.get(), p.getX() + Math.cos(angle) * dist, p.getZ() + Math.sin(angle) * dist, 1 + BOSS_SQUAD, p);
        if (squad.isEmpty()) return;
        Gunman boss = squad.get(0);
        boss.makeBoss();
        KillFeed.announce(p.server, boss.getDisplayName().copy().append(Component.literal(" is hunting you").withStyle(ChatFormatting.RED)));
        p.displayClientMessage(Component.literal("A boss is coming for you from the " + GameEvents.direction(Math.cos(angle), Math.sin(angle))).withStyle(ChatFormatting.DARK_RED), true);
        p.playNotifySound(SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 64f, 0.6f);
    }

    // ---- Match summary ----

    /** Raid over. rr is what was banked (negative on a loss), extraPay is money paid after the raid ended (extraction pay). */
    static void finish(ServerPlayer p, boolean extracted, long rr, long extraPay, boolean won) {
        Session s = SESSIONS.remove(p.getUUID());
        if (s == null) { s = new Session(); s.start = p.server.getTickCount(); }
        Faction.collect(p);
        if (extracted) Faction.deliver(p); // dead: it waits in `pending` until you next join or extract
        sendAirdrop(p, NONE);
        if (!ServerPlayNetworking.canSend(p, SUMMARY)) return;
        FriendlyByteBuf buf = PacketByteBufs.create();
        buf.writeBoolean(extracted);
        buf.writeLong((p.server.getTickCount() - s.start) / 20);
        buf.writeInt(s.kills).writeInt(s.headshots).writeInt(s.longest).writeInt(s.bosses);
        buf.writeLong(s.money + extraPay);
        buf.writeLong(rr);
        buf.writeBoolean(won);
        ServerPlayNetworking.send(p, SUMMARY, buf);
    }

    /**
     * Client: full-screen result after a raid, shown once any rank-up screen has finished.
     * Title slams in, then the rank icon, then the RR counts up big with ticks and a punch at the end,
     * the tier bar fills from where you were to where you are, and the raid stats come in along the bottom.
     */
    static final class Client {
        private static final long SHOW_MS = 10000, ICON_AT = 350, RR_AT = 800, RR_MS = 1100, STATS_AT = 2100, STAT_STEP = 120;
        private static boolean extracted, won, rrDone, iconDone;
        private static long seconds, money, rr, rrAfter, shownAt = Long.MIN_VALUE / 2, lastTickSound;
        private static int kills, headshots, longest, bosses;
        static long airdrop = NONE;

        static void onPacket(FriendlyByteBuf buf) {
            boolean ex = buf.readBoolean();
            long sec = buf.readLong();
            int k = buf.readInt(), h = buf.readInt(), l = buf.readInt(), b = buf.readInt();
            long m = buf.readLong(), r = buf.readLong();
            boolean w = buf.readBoolean();
            Minecraft.getInstance().execute(() -> {
                extracted = ex; won = w; seconds = sec; kills = k; headshots = h; longest = l; bosses = b; money = m; rr = r;
                rrAfter = Ranks.Client.rr; // the rank sync arrives just before this packet
                rrDone = iconDone = false;
                shownAt = Math.max(System.currentTimeMillis(), Ranks.Client.bannerEnds()) + 300;
            });
        }

        static void render(GuiGraphics g, float partialTick) {
            Minecraft mc = Minecraft.getInstance();
            long age = System.currentTimeMillis() - shownAt;
            if (mc.player == null || mc.options.hideGui || age < 0 || age > SHOW_MS) return;
            Font font = mc.font;
            int gw = g.guiWidth(), gh = g.guiHeight(), cx = gw / 2;
            float out = age > SHOW_MS - 600 ? (SHOW_MS - age) / 600f : 1;
            int accent = won ? 0xF0C040 : extracted ? 0x55D86A : 0xE04A3A;
            g.pose().pushPose();
            g.pose().translate(0, 0, 400);

            // Backdrop, with a band of the result colour behind the title.
            g.fill(0, 0, gw, gh, alpha(0.82f * Mth.clamp(age / 250f, 0, 1) * out));
            int titleY = Math.round(gh * 0.14f);
            float band = Mth.clamp(age / 300f, 0, 1);
            int bandW = Math.round(gw * band);
            g.fill(cx - bandW / 2, titleY - 8, cx + bandW / 2, titleY + 44, alpha(0.22f * out) | accent);
            g.fill(cx - bandW / 2, titleY - 8, cx + bandW / 2, titleY - 7, alpha(0.9f * out) | accent);
            g.fill(cx - bandW / 2, titleY + 43, cx + bandW / 2, titleY + 44, alpha(0.9f * out) | accent);

            // Title: slams in from double size.
            String title = won ? "WINNER" : extracted ? "EXTRACTED" : "KILLED IN ACTION";
            float tp = Mth.clamp(age / 280f, 0, 1);
            float ts = 4f * (2f - easeBack(tp));
            scaledText(g, font, title, cx, titleY + 18 - Math.round(4 * ts), ts, alpha(tp * out) | accent);
            String time = String.format(won ? "last one standing, %d:%02d in raid" : "%d:%02d in raid", seconds / 60, seconds % 60);
            g.drawString(font, time, cx - font.width(time) / 2, titleY + 50, alpha(tp * out) | 0xB0B0B0, false);

            // Rank icon, with a ring flash when it lands.
            int t = Ranks.tier(rrAfter), rankColor = t >= Ranks.TOP ? Ranks.Client.netheriteGlow() : Ranks.color(t);
            int iconY = Math.round(gh * 0.43f);
            if (age >= ICON_AT) {
                float ip = Mth.clamp((age - ICON_AT) / 350f, 0, 1);
                if (!iconDone) { iconDone = true; play(mc, SoundEvents.ARMOR_EQUIP_NETHERITE, 1f, 1f); }
                float ring = Mth.clamp((age - ICON_AT - 200) / 500f, 0, 1);
                if (ring > 0 && ring < 1) {
                    int r = Math.round(28 + ring * 60);
                    outline(g, cx - r, iconY - r, cx + r, iconY + r, 2, alpha((1 - ring) * 0.8f * out) | rankColor);
                }
                float is = 4f * (2f - easeBack(ip));
                g.pose().pushPose();
                g.pose().translate(cx, iconY, 0);
                g.pose().scale(is, is, 1);
                if (out > 0.05f) g.renderItem(Ranks.Client.ICONS[Math.min(t / 3, Ranks.Client.ICONS.length - 1)], -8, -8);
                g.pose().popPose();
            }

            // RR: counts up with ticks, then punches bigger when it lands.
            int rrY = iconY + 44;
            if (age >= RR_AT) {
                float rp = Mth.clamp((age - RR_AT) / (float) RR_MS, 0, 1);
                long shown = Math.round(rr * (1 - Math.pow(1 - rp, 3)));
                if (rp < 1 && age - lastTickSound > 55 && shown != 0) { lastTickSound = age; play(mc, SoundEvents.NOTE_BLOCK_HAT.value(), 1.4f + rp * 0.6f, 0.5f); }
                if (rp >= 1 && !rrDone) {
                    rrDone = true;
                    play(mc, rr >= 0 ? SoundEvents.PLAYER_LEVELUP : SoundEvents.ANVIL_LAND, rr >= 0 ? 1.3f : 0.7f, 0.8f);
                }
                float punch = rp >= 1 ? 1 + 0.25f * Math.max(0, 1 - (age - RR_AT - RR_MS) / 250f) : 1;
                String s = (rr >= 0 ? "+" : "-") + Math.abs(shown) + " RR";
                float in = Mth.clamp((age - RR_AT) / 150f, 0, 1) * out;
                scaledText(g, font, s, cx, rrY, 3.5f * punch, alpha(in) | (rr >= 0 ? 0x8FF0A0 : 0xFF6A5A));

                // Tier bar: fills from where you were to where you are now.
                long before = rrAfter - rr, now = Math.round(before + (rrAfter - before) * (1 - Math.pow(1 - rp, 3)));
                int nt = Ranks.tier(now), barW = 220, bx = cx - barW / 2, by = rrY + 40;
                long inTier = nt >= Ranks.TOP ? now - (long) Ranks.TOP * Ranks.RR_PER_TIER : now % Ranks.RR_PER_TIER;
                float fill = nt >= Ranks.TOP ? 1 : inTier / (float) Ranks.RR_PER_TIER;
                g.fill(bx, by, bx + barW, by + 5, alpha(0.8f * in) | 0x2B2B2B);
                g.fill(bx, by, bx + Math.round(barW * Mth.clamp(fill, 0, 1)), by + 5, alpha(in) | (nt >= Ranks.TOP ? Ranks.Client.netheriteGlow() : Ranks.color(nt)));
                String name = Ranks.name(nt), pts = inTier + " rr";
                g.drawString(font, name, bx, by + 9, alpha(in) | (nt >= Ranks.TOP ? Ranks.Client.netheriteGlow() : Ranks.color(nt)), true);
                g.drawString(font, pts, bx + barW - font.width(pts), by + 9, alpha(in) | 0xD0D0D0, true);
            }

            // Raid stats along the bottom: big value, small label.
            String[][] stats = {
                    {Integer.toString(kills), "Kills"}, {Integer.toString(headshots), "Headshots"}, {longest + " m", "Longest"},
                    {Integer.toString(bosses), "Bosses"}, {Bank.format(money), "Earned"}};
            int colW = Math.min(90, (gw - 32) / stats.length), sx = cx - colW * stats.length / 2, sy = Math.round(gh * 0.82f);
            for (int i = 0; i < stats.length; i++) {
                float si = Mth.clamp((age - STATS_AT - i * STAT_STEP) / 200f, 0, 1) * out;
                if (si <= 0) continue;
                int colX = sx + colW * i + colW / 2;
                scaledText(g, font, stats[i][0], colX, sy - Math.round((1 - si) * 6), 2f, alpha(si) | (i == 4 ? 0xE8B030 : 0xFFFFFF));
                g.drawString(font, stats[i][1], colX - font.width(stats[i][1]) / 2, sy + 20, alpha(si) | 0x909090, false);
            }
            g.pose().popPose();
        }

        private static void scaledText(GuiGraphics g, Font font, String s, int cx, int y, float scale, int color) {
            g.pose().pushPose();
            g.pose().translate(cx, y, 0);
            g.pose().scale(scale, scale, 1);
            g.drawString(font, s, -font.width(s) / 2, 0, color, true);
            g.pose().popPose();
        }

        private static void outline(GuiGraphics g, int x0, int y0, int x1, int y1, int w, int c) {
            g.fill(x0, y0, x1, y0 + w, c);
            g.fill(x0, y1 - w, x1, y1, c);
            g.fill(x0, y0 + w, x0 + w, y1 - w, c);
            g.fill(x1 - w, y0 + w, x1, y1 - w, c);
        }

        /** Ease-out-back: overshoots 1 slightly, then settles. */
        private static float easeBack(float p) { float q = p - 1; return 1 + 2.7f * q * q * q + 1.7f * q * q; }

        private static void play(Minecraft mc, net.minecraft.sounds.SoundEvent s, float pitch, float vol) {
            mc.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(s, pitch, vol));
        }

        private static int alpha(float v) { return Math.max(4, Math.round(Mth.clamp(v, 0, 1) * 255)) << 24; }
    }

    private RaidEvents() {}
}
