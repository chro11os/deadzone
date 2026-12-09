package dev.deadzone;

import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Competitive-style ranks: Copper 1 up to Diamond 3, 100 RR each, then Netherite, where RR starts at 0 and just keeps climbing.
 * Kills during a raid earn pending RR; extracting banks it plus a bonus, dying keeps only deathXpKept of it.
 * Kills outside a raid bank straight away. Each promotion pays cash. Shown left of the compass.
 * Enemies get a rank too (Gunman), matched to the nearest player's, and it scales their skill.
 */
final class Ranks {
    static final ResourceLocation PACKET = new ResourceLocation(Deadzone.MODID, "rank");
    private static final String[] GROUPS = {"Copper", "Iron", "Gold", "Redstone", "Emerald", "Diamond"};
    private static final int[] GROUP_COLORS = {0xC7704A, 0xD8D8D8, 0xF5C542, 0xE0443A, 0x3CCB6A, 0x5FE0E0};
    private static final int TOP_COLOR = 0xB49AA2; // netherite grey, lifted so it reads on the dark HUD
    static final int TOP = GROUPS.length * 3; // tier 18, Netherite; tiers 0-17 are the 6 groups x 3
    static final int RR_PER_TIER = 100;
    private static final int SOLDIER_RR = 10, BANDIT_RR = 6, HEADSHOT_RR = 4, EXTRACT_RR = 20, BOSS_RR = 40;
    private static final double EXTRACT_RR_PER_BLOCK = 0.005; // +10 RR at 2,000 blocks out
    /** Netherite is a grind: gains there are 15% of normal (min 1), and dying in a raid costs 15 RR. 1,000+ Netherite RR is top 1. */
    private static final double TOP_GAIN = 0.15;
    private static final long TOP_DEATH_LOSS = 15;
    private static final long CARRY_OVER = 10;                // most RR kept past a rank up
    private static final long PROMOTION_PAY = 40;             // times the new tier's number

    static int tier(long rr) { return (int) Math.min(TOP, Math.max(0, rr) / RR_PER_TIER); }

    static String name(int tier) { return tier >= TOP ? "Netherite" : GROUPS[tier / 3] + " " + (tier % 3 + 1); }

    static int color(int tier) { return tier >= TOP ? TOP_COLOR : GROUP_COLORS[tier / 3]; }

    /** "name Gold 2", the rank in its colour; used for enemy names and the kill feed. */
    static MutableComponent withBadge(Component name, int tier) {
        return name.copy().append(Component.literal(" " + name(tier)).withStyle(s -> s.withColor(color(tier))));
    }

    static int tier(ServerPlayer p) { return tier(Data.get(p.server).rr.getOrDefault(p.getUUID(), 0L)); }

    /**
     * The current season. When the saved profile is on an older one, every player's season ends on world load:
     * their season peak goes into their history (a Netherite peak is a Netherite ingot on the Tab screen), RR goes back
     * to 0 and pending RR is dropped. Career stats and the all-time top rank stay. Bump this to start the next season.
     */
    static final int SEASON = 8;

    static void register() {
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            Data d = Data.get(server);
            while (d.season < SEASON) endSeason(d);
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            sync(handler.player, false);
            seasonNotice(handler.player);
        });
    }

    /** From TaCZ's EntityKillByGunEvent, server side. Only soldiers and bandits count; higher-ranked ones are worth more. */
    static void onGunKill(LivingEntity attacker, Entity killed, boolean headshot) {
        if (!(attacker instanceof ServerPlayer p) || !(killed instanceof Gunman g)) return;
        long rr = scaled(p, (g.bandit() ? BANDIT_RR : SOLDIER_RR) + (headshot ? HEADSHOT_RR : 0) + Math.max(0, g.rank()) / 3 + (g.boss() ? BOSS_RR : 0));
        Stats.add(p, "kills", 1);
        if (headshot) Stats.add(p, "headshots", 1);
        if (g.boss()) Stats.add(p, "bosses", 1);
        Stats.max(p, "longestKill", Math.round(p.distanceTo(g)));
        Medals.onKill(p, g, RaidEvents.onKill(p, g, headshot));
        Contracts.progress(p, Contracts.Type.KILLS, 1);
        if (headshot) Contracts.progress(p, Contracts.Type.HEADSHOTS, 1);
        if (p.distanceTo(g) >= Contracts.FAR_KILL_METERS) Contracts.progress(p, Contracts.Type.FAR_KILL, 1);
        if (g.boss()) Contracts.progress(p, Contracts.Type.BOSS, 1);
        earn(p, rr);
    }

    /** In a raid, RR waits as pending until you extract (or mostly lost on death); outside, it banks now. */
    private static void earn(ServerPlayer p, long rr) {
        if (Extraction.inRaid(p)) {
            Data d = Data.get(p.server);
            d.pending.merge(p.getUUID(), rr, Long::sum);
            d.setDirty();
            sync(p, false);
        } else bank(p, rr);
    }

    /** Called just before the raid ends on a successful extraction. Returns the RR banked. */
    static long onExtract(ServerPlayer p, double blocksOut) {
        long pending = Data.get(p.server).pending.getOrDefault(p.getUUID(), 0L);
        clearPending(p);
        Stats.add(p, "extractions", 1);
        return bank(p, pending + scaled(p, EXTRACT_RR + Math.round(blocksOut * EXTRACT_RR_PER_BLOCK)));
    }

    /** Died in a raid: most of the raid's RR is lost. Returns the RR change. */
    static long onDeath(ServerPlayer p) {
        long pending = Data.get(p.server).pending.getOrDefault(p.getUUID(), 0L);
        clearPending(p);
        Stats.add(p, "deaths", 1);
        long kept = Math.round(pending * Config.DEATH_XP_KEPT.get());
        return bank(p, atTop(p) ? kept - TOP_DEATH_LOSS : kept);
    }

    private static void endSeason(Data d) {
        for (UUID id : new java.util.ArrayList<>(d.rr.keySet())) {
            CompoundTag st = d.stats.computeIfAbsent(id, k -> new CompoundTag());
            long peak = Math.max(d.rr.get(id), st.getLong("seasonPeakRr"));
            if (d.season == 1) peak = Math.max(peak, st.getLong("peakRr")); // season 1 didn't track its own peak
            net.minecraft.nbt.ListTag history = st.getList("history", net.minecraft.nbt.Tag.TAG_COMPOUND);
            CompoundTag entry = new CompoundTag();
            entry.putInt("season", d.season);
            entry.putLong("peakRr", peak);
            history.add(entry);
            st.put("history", history);
            st.putLong("seasonPeakRr", 0);
            st.putBoolean("seasonNotice", true);
            d.rr.put(id, 0L);
        }
        d.pending.clear();
        d.season++;
        d.seasonStart = System.currentTimeMillis();
        d.setDirty();
    }

    /** Once, on the first join of a new season. */
    private static void seasonNotice(ServerPlayer p) {
        Data d = Data.get(p.server);
        CompoundTag st = d.stats.get(p.getUUID());
        if (st == null || !st.getBoolean("seasonNotice")) return;
        st.remove("seasonNotice");
        d.setDirty();
        net.minecraft.nbt.ListTag history = st.getList("history", net.minecraft.nbt.Tag.TAG_COMPOUND);
        CompoundTag last = history.isEmpty() ? new CompoundTag() : history.getCompound(history.size() - 1);
        long peak = last.getLong("peakRr");
        p.sendSystemMessage(Component.literal("Season " + d.season + " has started.").withStyle(net.minecraft.ChatFormatting.GOLD, net.minecraft.ChatFormatting.BOLD));
        p.sendSystemMessage(Component.literal("Season " + last.getInt("season") + " finished at ").withStyle(net.minecraft.ChatFormatting.GRAY)
                .append(Component.literal(name(tier(peak)) + (tier(peak) >= TOP ? " " + (peak - (long) TOP * RR_PER_TIER) + " rr" : "")).withStyle(s -> s.withColor(color(tier(peak))))));
        if (tier(peak) >= TOP) p.sendSystemMessage(Component.literal("You earned a Netherite ingot. Hold Tab to see it.").withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE));
        p.sendSystemMessage(Component.literal("Your rank is back to Copper 1. Career stats and your top rank are kept.").withStyle(net.minecraft.ChatFormatting.GRAY));
    }

    /** RR from contracts, cut down at Netherite like everything else; held until extraction if earned in a raid. */
    static void award(ServerPlayer p, long rr) { earn(p, scaled(p, rr)); }

    private static boolean atTop(ServerPlayer p) { return Data.get(p.server).rr.getOrDefault(p.getUUID(), 0L) >= (long) TOP * RR_PER_TIER; }

    /** RR from a kill or extraction, cut down once you're in Netherite. */
    private static long scaled(ServerPlayer p, long rr) { return atTop(p) ? Math.max(1, Math.round(rr * TOP_GAIN)) : rr; }

    private static void clearPending(ServerPlayer p) {
        Data d = Data.get(p.server);
        if (d.pending.remove(p.getUUID()) != null) d.setDirty();
    }

    /** Returns the actual change (losses are clamped at the bottom of Netherite). */
    private static long bank(ServerPlayer p, long rr) {
        Data d = Data.get(p.server);
        long before = d.rr.getOrDefault(p.getUUID(), 0L), after = before + rr;
        if (rr < 0) after = Math.max(Math.min(before, (long) TOP * RR_PER_TIER), after); // losses never drop you out of Netherite
        // One rank up at a time, and at most CARRY_OVER RR spills into the new tier, however much was earned.
        if (tier(after) > tier(before)) after = Math.min(after, (long) (tier(before) + 1) * RR_PER_TIER + CARRY_OVER);
        d.rr.put(p.getUUID(), after);
        d.setDirty();
        Stats.max(p, "peakRr", after);
        Stats.max(p, "seasonPeakRr", after);
        int from = tier(before), to = tier(after);
        for (int t = from + 1; t <= to; t++)
            Bank.reward(p, PROMOTION_PAY * t, Component.translatable("deadzone.rank.promoted", name(t)));
        sync(p, to > from);
        return after - before;
    }

    static void sync(ServerPlayer p, boolean promoted) {
        if (!ServerPlayNetworking.canSend(p, PACKET)) return;
        Data d = Data.get(p.server);
        FriendlyByteBuf buf = PacketByteBufs.create();
        buf.writeLong(d.rr.getOrDefault(p.getUUID(), 0L));
        buf.writeLong(d.pending.getOrDefault(p.getUUID(), 0L));
        buf.writeBoolean(promoted);
        CompoundTag st = d.stats.getOrDefault(p.getUUID(), new CompoundTag());
        for (String key : Client.STAT_KEYS) buf.writeLong(st.getLong(key));
        buf.writeUtf(st.getString("clan"));
        buf.writeVarInt(d.season);
        net.minecraft.nbt.ListTag history = st.getList("history", net.minecraft.nbt.Tag.TAG_COMPOUND);
        buf.writeVarInt(history.size());
        for (int i = 0; i < history.size(); i++) { buf.writeVarInt(history.getCompound(i).getInt("season")); buf.writeLong(history.getCompound(i).getLong("peakRr")); }
        ServerPlayNetworking.send(p, PACKET, buf);
    }

    static final class Data extends SavedData {
        final Map<UUID, Long> rr = new HashMap<>(), pending = new HashMap<>();
        int season = 1;
        /** When the current season started (epoch ms), for the leaderboard. */
        long seasonStart;
        /** Career counters for /stats (Stats). */
        final Map<UUID, CompoundTag> stats = new HashMap<>();

        static Data get(MinecraftServer server) {
            return Profile.get("ranks", Data::load, Data::new); // shared by every world
        }

        static Data load(CompoundTag tag) {
            Data d = new Data();
            // v1.18 saved "xp" on a 10x bigger scale; carry it over as RR.
            boolean old = !tag.contains("rr");
            CompoundTag rr = tag.getCompound(old ? "xp" : "rr"), pending = tag.getCompound("pending");
            for (String k : rr.getAllKeys()) d.rr.put(UUID.fromString(k), rr.getLong(k) / (old ? 10 : 1));
            for (String k : pending.getAllKeys()) d.pending.put(UUID.fromString(k), pending.getLong(k) / (old ? 10 : 1));
            CompoundTag stats = tag.getCompound("stats");
            for (String k : stats.getAllKeys()) d.stats.put(UUID.fromString(k), stats.getCompound(k));
            d.season = Math.max(1, tag.getInt("season"));
            d.seasonStart = tag.contains("seasonStart") ? tag.getLong("seasonStart") : System.currentTimeMillis();
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            CompoundTag rr = new CompoundTag(), pending = new CompoundTag();
            this.rr.forEach((id, v) -> rr.putLong(id.toString(), v));
            this.pending.forEach((id, v) -> pending.putLong(id.toString(), v));
            tag.put("rr", rr);
            tag.put("pending", pending);
            CompoundTag stats = new CompoundTag();
            this.stats.forEach((id, v) -> stats.put(id.toString(), v));
            tag.put("stats", stats);
            tag.putInt("season", season);
            tag.putLong("seasonStart", seasonStart);
            return tag;
        }
    }

    /** Client half: badge left of the compass, and a promotion banner. */
    static final class Client {
        private static final int GREY = 0xFFB0B0B0, TRACK = 0xFF2B2B2B, PENDING = 0xFF8FD18F;
        private static final long BANNER_MS = 4500;
        private static final int COMPASS_HALF_WIDTH = 140, Y = 4;
        static long rr; private static long pending, promotedAt = -BANNER_MS;
        /** Career stats for the side panel, in this order. Sent with every rank sync. */
        static final String[] STAT_KEYS = {"kills", "headshots", "deaths", "raids", "extractions", "longestKill",
                "bosses", "medals", "peakRr", "seasonPeakRr"};
        /** Current season and past seasons' peaks (season number, peak RR), sent with every rank sync. */
        static int season = 1;
        static String clan = "";
        static int[] historySeasons = new int[0];
        static long[] historyPeaks = new long[0];
        static long[] stats = new long[STAT_KEYS.length];

        static long bannerEnds() { return promotedAt + BANNER_MS; }

        static void onPacket(long newRr, long newPending, boolean promoted) {
            rr = newRr;
            pending = newPending;
            if (promoted) {
                promotedAt = System.currentTimeMillis();
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f));
            }
        }

        static void render(GuiGraphics g, float partialTick) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.options.hideGui) return;
            Font font = mc.font;
            int cx = g.guiWidth() / 2;
            int t = tier(rr), color = 0xFF000000 | color(t);
            String name = name(t);
            long inTier = t >= TOP ? rr - (long) TOP * RR_PER_TIER : rr % RR_PER_TIER;
            String rrText = inTier + " rr";
            int w = Math.max(98, font.width(name) + font.width(rrText) + 32);
            int right = cx - COMPASS_HALF_WIDTH - 4, left = Math.max(2, right - w); // clamp on narrow windows

            // Rank icon, rank and RR, then progress through the tier as a thin bar (full at Netherite, where RR has no cap).
            Skin.hud(g, left, Y, right, Y + 18);
            if (t >= TOP) netheriteBorder(g, left, Y, right, Y + 18);
            g.renderItem(ICONS[Math.min(t / 3, ICONS.length - 1)], left + 1, Y + 1);
            int text = left + 19;
            g.drawString(font, name, text, Y + 3, color, true);
            g.drawString(font, rrText, right - 4 - font.width(rrText), Y + 3, GREY, true);
            g.fill(text, Y + 13, right - 4, Y + 15, TRACK);
            float fill = t >= TOP ? 1 : inTier / (float) RR_PER_TIER;
            g.fill(text, Y + 13, text + Math.round((right - 4 - text) * Mth.clamp(fill, 0, 1)), Y + 15, color);

            // RR earned this raid, not banked until you extract.
            if (pending > 0) {
                String s = "+" + pending + " rr";
                g.drawString(font, s, right - font.width(s) - 2, Y + 21, PENDING, true);
            }

            long age = System.currentTimeMillis() - promotedAt;
            statsPanel(g, font, mc);
            if (age < BANNER_MS) rankUpScreen(g, font, t, age);
        }

        /** The rank's material, drawn from the game's own item textures. */
        static final net.minecraft.world.item.ItemStack[] ICONS = java.util.Arrays.stream(new net.minecraft.world.item.Item[]{
                net.minecraft.world.item.Items.COPPER_INGOT, net.minecraft.world.item.Items.IRON_INGOT, net.minecraft.world.item.Items.GOLD_INGOT,
                net.minecraft.world.item.Items.REDSTONE, net.minecraft.world.item.Items.EMERALD, net.minecraft.world.item.Items.DIAMOND,
                net.minecraft.world.item.Items.NETHERITE_INGOT}).map(net.minecraft.world.item.ItemStack::new).toArray(net.minecraft.world.item.ItemStack[]::new);

        /**
         * Full-screen rank up: the screen dims, the material icon slams in oversized and settles with a flash,
         * then the rank name and tier pips. Doesn't take input, so it's safe mid-fight. Fades out over the last 600ms.
         */
        private static void rankUpScreen(GuiGraphics g, Font font, int t, long age) {
            int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2 - 10, c = color(t);
            float out = age > BANNER_MS - 600 ? (BANNER_MS - age) / 600f : 1;
            float dimIn = Mth.clamp(age / 250f, 0, 1);
            g.fill(0, 0, g.guiWidth(), g.guiHeight(), alpha(0.7f * dimIn * out));

            // Icon: lands at 150ms from 2x its final size with a slight overshoot, a ring of the rank colour flashing outward.
            float p = Mth.clamp((age - 150) / 350f, 0, 1);
            if (age >= 150) {
                float q = p - 1, ease = 1 + 2.7f * q * q * q + 1.7f * q * q; // ease-out-back: passes 1 slightly, then settles
                float scale = 5f * (2f - ease); // 10x down to 5x (80px)
                float ring = Mth.clamp((age - 450) / 500f, 0, 1);
                if (ring > 0 && ring < 1) {
                    int r = Math.round(30 + ring * 70), w = 2;
                    int col = alpha((1 - ring) * 0.8f * out) | (t >= TOP ? netheriteGlow() : c);
                    g.fill(cx - r, cy - r, cx + r, cy - r + w, col);
                    g.fill(cx - r, cy + r - w, cx + r, cy + r, col);
                    g.fill(cx - r, cy - r + w, cx - r + w, cy + r - w, col);
                    g.fill(cx + r - w, cy - r + w, cx + r, cy + r - w, col);
                }
                g.pose().pushPose();
                g.pose().translate(cx, cy, 200);
                g.pose().scale(scale, scale, 1);
                if (out > 0.05f) g.renderItem(ICONS[Math.min(t / 3, ICONS.length - 1)], -8, -8);
                g.pose().popPose();
            }

            // Text and pips come in once the icon has landed.
            float textIn = Mth.clamp((age - 500) / 300f, 0, 1) * out;
            if (textIn <= 0) return;
            int a = alpha(textIn);
            String top = "Rank up";
            g.drawString(font, top, cx - font.width(top) / 2, cy - 62, a | 0xB0B0B0, true);
            String rankName = name(t);
            g.pose().pushPose();
            g.pose().translate(cx, cy + 48, 300);
            g.pose().scale(3f, 3f, 1f);
            g.drawString(font, rankName, -font.width(rankName) / 2, 0, a | c, true);
            g.pose().popPose();
            g.pose().pushPose();
            g.pose().translate(0, 0, 300);
            if (t >= TOP) {
                String s = "Top rank. RR has no cap from here.";
                g.drawString(font, s, cx - font.width(s) / 2, cy + 82, a | 0xB0B0B0, true);
            } else for (int i = 0; i < 3; i++) { // which of the rank's 3 tiers you're on
                int x = cx - 18 + i * 14, y = cy + 84;
                g.fill(x, y, x + 8, y + 4, i <= t % 3 ? a | c : alpha(textIn * 0.4f) | 0x808080);
            }
            g.pose().popPose();
        }

        /** Always-on career stats, middle of the left edge: label left, value right. Hidden with F1 or the F3 screen. */
        private static void statsPanel(GuiGraphics g, Font font, Minecraft mc) {
            if (mc.options.renderDebug) return;
            long kills = stats[0], heads = stats[1], deaths = stats[2], raids = stats[3], extracts = stats[4];
            String[][] rows = {
                    {"K/D", String.format("%.2f", kills / (double) Math.max(1, deaths))},
                    {"Kills", String.format("%,d", kills)},
                    {"Headshots", kills == 0 ? "-" : Math.round(100.0 * heads / kills) + "%"},
                    {"Deaths", String.format("%,d", deaths)},
                    {"Raids", String.format("%,d", raids)},
                    {"Extracted", raids == 0 ? "-" : Math.round(100.0 * extracts / raids) + "%"},
                    {"Longest", stats[5] + " m"},
            };
            int w = 104, lineH = 10, h = rows.length * lineH + 6, x = 6, y = g.guiHeight() / 2 - h / 2 - 24; // raised to fit contracts below
            Skin.hud(g, x, y, x + w, y + h);
            for (int i = 0; i < rows.length; i++) {
                int ry = y + 4 + i * lineH;
                g.drawString(font, rows[i][0], x + 5, ry, 0xFFA0A0A0, false);
                g.drawString(font, rows[i][1], x + w - 5 - font.width(rows[i][1]), ry, i == 0 ? 0xFF000000 | color(tier(rr)) : 0xFFFFFFFF, false);
            }
            Contracts.Client.render(g, font, x, y + h + 4, w);
        }

        private static final int NETHERITE_RED = 0xE0303A, NETHERITE_PURPLE = 0x9B3FE0;

        /** Netherite badge: colour drifting between red and purple every few seconds. */
        static int netheriteGlow() {
            float k = (Mth.sin((System.currentTimeMillis() % 3000) / 3000f * Mth.TWO_PI) + 1) / 2;
            int r = Math.round(Mth.lerp(k, NETHERITE_RED >> 16 & 255, NETHERITE_PURPLE >> 16 & 255));
            int gr = Math.round(Mth.lerp(k, NETHERITE_RED >> 8 & 255, NETHERITE_PURPLE >> 8 & 255));
            int b = Math.round(Mth.lerp(k, NETHERITE_RED & 255, NETHERITE_PURPLE & 255));
            return r << 16 | gr << 8 | b;
        }

        /** 1px border in the glow colour, with two fainter rings outside it for the glow. */
        private static void netheriteBorder(GuiGraphics g, int x0, int y0, int x1, int y1) {
            int c = netheriteGlow();
            int[] alphas = {0xFF, 0x60, 0x28};
            for (int i = 0; i < alphas.length; i++) outline(g, x0 - i, y0 - i, x1 + i, y1 + i, alphas[i] << 24 | c);
        }

        private static void outline(GuiGraphics g, int x0, int y0, int x1, int y1, int color) {
            g.fill(x0, y0, x1, y0 + 1, color);
            g.fill(x0, y1 - 1, x1, y1, color);
            g.fill(x0, y0 + 1, x0 + 1, y1 - 1, color);
            g.fill(x1 - 1, y0 + 1, x1, y1 - 1, color);
        }

        private static int alpha(float v) { return Math.max(4, Math.round(Mth.clamp(v, 0, 1) * 255)) << 24; }
    }

    private Ranks() {}
}
