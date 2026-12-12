package dev.deadzone;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Battle royale on top of a raid. The zone is the vanilla world border (it draws the wall, shrinks smoothly and hurts
 * whoever is outside), centred on the raid and shrunk in phases: wait, shrink, wait, shrink, down to the final circle.
 * A match has zonePlayers people: you plus a pool of soldiers and bandits. The pool spawns a squad at a time near you,
 * so there are never more than a few in loaded chunks; the rest are only a number, thinned out by the zone and by
 * fights you hear about in the kill feed. Last one alive wins and is extracted. Exits the zone passes over close.
 * Everything is saved with the world, keyed to game time, so quitting mid-match picks up where it was.
 */
final class Zone {
    private static final double OFF = 5.9999968E7; // vanilla's default border size
    private static final int SPAWN_EVERY = 40, SPAWN_MIN = 50, SPAWN_MAX = 90, LOCAL_RANGE = 96;
    private static final int TRICKLE_EVERY = 200; // ticks between rolls for an off-screen fight
    private static final double TRICKLE_CHANCE = 0.35, ZONE_KILL_SHARE = 0.3; // of the pool caught by a shrink; the rest stay in to fight you

    static boolean enabled() { return Config.BATTLE_ROYALE.get(); }

    /** True while a match is shrinking this level's border. */
    static boolean active(net.minecraft.world.level.Level lvl) { return lvl.getWorldBorder().getSize() < OFF / 2; }

    static double startSize() { return Config.ZONE_START_SIZE.get(); }

    /** Diameter of the circle after `shrinks` shrinks: geometric steps from start to end size. */
    static double size(int shrinks) {
        int n = Config.ZONE_PHASES.get();
        return startSize() * Math.pow(Config.ZONE_END_SIZE.get() / startSize(), Math.min(shrinks, n) / (double) n);
    }

    private static long phaseTicks() { return (Config.ZONE_WAIT_SECONDS.get() + Config.ZONE_SHRINK_SECONDS.get()) * 20L; }

    static void register() {
        ServerTickEvents.END_SERVER_TICK.register(Zone::tick);
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof Gunman) {
                Data d = Data.get(entity.getServer());
                if (d.tracked.remove(entity.getUUID())) d.setDirty();
            }
            // You died in the match: border off now, before the respawn, or vanilla respawns you at the zone's centre.
            if (entity instanceof ServerPlayer sp && sp.getUUID().equals(Data.get(sp.server).owner)) stop(sp.server);
        });
        // A crash mid-match leaves the border small; put it back once nobody's in a match.
        ServerLifecycleEvents.SERVER_STARTED.register(s -> { if (!Data.get(s).active) reset(s.overworld()); });
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> Client.alive = 0);
    }

    // ---- Start and stop ----

    /** New match around (cx, cz). Called from Extraction.launch, before you're dropped in. */
    static void start(ServerPlayer p, int cx, int cz) {
        ServerLevel lvl = p.server.overworld();
        Data d = Data.get(p.server);
        d.active = true;
        d.owner = p.getUUID();
        d.cx = cx; d.cz = cz;
        d.start = lvl.getGameTime();
        d.shrinks = 0;
        d.pending = Math.max(0, Config.ZONE_PLAYERS.get() - 1);
        d.tracked.clear();
        d.revealed = false;
        Client.kills = 0;
        d.setDirty();
        WorldBorder b = lvl.getWorldBorder();
        b.setCenter(cx + 0.5, cz + 0.5);
        b.setSize(startSize());
        b.setDamagePerBlock(Config.ZONE_DAMAGE.get());
        b.setDamageSafeZone(1);
        b.setWarningBlocks(12);
        b.setWarningTime(10);
    }

    /** Match over (extracted, died, won): border back to normal. Called from Extraction.end. */
    static void stop(MinecraftServer server) {
        Data d = Data.get(server);
        if (!d.active) return;
        d.active = false;
        d.tracked.clear();
        d.setDirty();
        reset(server.overworld());
        Client.alive = 0;
        Client.kills = 0;
    }

    private static void reset(ServerLevel lvl) {
        WorldBorder b = lvl.getWorldBorder();
        if (b.getSize() >= OFF / 2) return;
        b.setCenter(0, 0);
        b.setSize(OFF);
        b.setDamagePerBlock(0.2);
        b.setDamageSafeZone(5);
        b.setWarningBlocks(5);
        b.setWarningTime(15);
    }

    // ---- Match ----

    private static void tick(MinecraftServer server) {
        Data d = Data.get(server);
        if (!d.active) return;
        ServerPlayer p = server.getPlayerList().getPlayer(d.owner);
        if (p == null || p.isSpectator()) return; // quit or watching: the match waits
        if (!Extraction.inRaid(p)) { stop(server); return; } // raid ended some other way
        ServerLevel lvl = server.overworld();
        WorldBorder b = lvl.getWorldBorder();
        long elapsed = lvl.getGameTime() - d.start, phase = phaseTicks(), wait = Config.ZONE_WAIT_SECONDS.get() * 20L;
        int n = Config.ZONE_PHASES.get();

        // Start every shrink that's due. After a reload, a late shrink finishes in whatever time its phase has left.
        while (d.shrinks < n && elapsed >= d.shrinks * phase + wait) {
            long left = Math.max(20, (d.shrinks + 1) * phase - elapsed);
            double from = b.getSize(), to = size(d.shrinks + 1);
            b.lerpSizeBetween(from, to, left * 50);
            d.zoneKills(lvl.random, 1 - (to * to) / (size(d.shrinks) * size(d.shrinks)), server);
            d.shrinks++;
            d.setDirty();
            p.displayClientMessage(Component.literal(d.shrinks == n ? "Final zone closing. Get inside." : "The zone is closing. Move.")
                    .withStyle(ChatFormatting.RED), true);
            p.playNotifySound(SoundEvents.BELL_BLOCK, SoundSource.MASTER, 1f, 0.6f);
        }

        if (server.getTickCount() % 20 == 0) {
            closeExits(p, b);
            d.tracked.removeIf(id -> lvl.getEntity(id) == null); // despawned or unloaded with you far away: out of the match
            Client.update(d, elapsed, phase, wait, n);
            if (d.shrinks >= n || 1 + d.pending + d.tracked.size() <= Config.ZONE_REVEAL_AT.get()) reveal(p, lvl, d);
        }
        if (server.getTickCount() % 10 == 0) burnOutside(lvl, b, d);
        if (server.getTickCount() % SPAWN_EVERY == 0) spawnNear(p, lvl, b, d);
        if (server.getTickCount() % TRICKLE_EVERY == 0 && d.pending > 1 && lvl.random.nextDouble() < TRICKLE_CHANCE) {
            d.pending -= Math.min(d.pending - 1, 1 + d.pending / 40); // bigger lobbies thin out faster, so 100 still ends
            d.setDirty();
            KillFeed.announce(server, Component.literal(GamerTags.random(lvl.random)).withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(" eliminated ").withStyle(ChatFormatting.DARK_GRAY))
                    .append(Component.literal(GamerTags.random(lvl.random)).withStyle(ChatFormatting.GRAY)));
        }
        if (d.pending == 0 && d.tracked.isEmpty()) win(p);
    }

    /** Vanilla's border damage is too weak for 60 HP enemies: match enemies outside the zone take extra, twice a second. */
    private static void burnOutside(ServerLevel lvl, WorldBorder b, Data d) {
        double mult = Config.ENEMY_ZONE_DAMAGE.get();
        if (mult <= 0) return;
        for (java.util.UUID id : java.util.List.copyOf(d.tracked)) {
            if (!(lvl.getEntity(id) instanceof Gunman g) || !g.isAlive()) continue;
            double past = -b.getDistanceToBorder(g.getX(), g.getZ()); // positive outside
            if (past <= 0) continue;
            g.invulnerableTime = 0;
            g.noKnockdown();
            g.hurt(lvl.damageSources().outOfBorder(), (float) (mult * Math.max(1, past * b.getDamagePerBlock())));
        }
    }

    /**
     * Endgame, so a match can't stall on someone stuck in a building: everyone left glows through walls and comes for you.
     * Runs every second; the glow is topped up each time and fades a few seconds after the match ends.
     */
    private static void reveal(ServerPlayer p, ServerLevel lvl, Data d) {
        if (!d.revealed) {
            d.revealed = true;
            d.setDirty();
            p.displayClientMessage(Component.literal("Last players revealed. They know where you are too.").withStyle(ChatFormatting.GOLD), false);
            p.playNotifySound(SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 64f, 1.2f);
        }
        for (UUID id : d.tracked) {
            if (!(lvl.getEntity(id) instanceof Gunman g) || !g.isAlive()) continue;
            g.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.GLOWING, 60, 0, false, false));
            g.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE).setBaseValue(256); // path to you from anywhere in the zone
            if (g.getTarget() == null) {
                g.setTarget(p);
                g.getNavigation().moveTo(p, 1.0);
            }
        }
    }

    /** Brings part of the pool into the world: a squad of 1-3 a short way off, inside the zone, if few are around you. */
    private static void spawnNear(ServerPlayer p, ServerLevel lvl, WorldBorder b, Data d) {
        if (d.pending <= 0) return;
        long near = lvl.getEntitiesOfClass(Gunman.class, p.getBoundingBox().inflate(LOCAL_RANGE), g -> d.tracked.contains(g.getUUID())).size();
        if (near >= Config.ZONE_NEARBY_CAP.get()) return;
        RandomSource r = lvl.random;
        double zoneR = b.getSize() / 2;
        for (int attempt = 0; attempt < 4; attempt++) {
            double a = r.nextDouble() * Math.PI * 2, x, z;
            if (zoneR < SPAWN_MAX) { // late game the zone is smaller than the spawn ring: anywhere inside it
                double off = Math.sqrt(r.nextDouble()) * zoneR * 0.7;
                x = b.getCenterX() + Math.cos(a) * off; z = b.getCenterZ() + Math.sin(a) * off;
            } else {
                double dist = SPAWN_MIN + r.nextDouble() * (SPAWN_MAX - SPAWN_MIN);
                x = p.getX() + Math.cos(a) * dist; z = p.getZ() + Math.sin(a) * dist;
                if (b.getDistanceToBorder(x, z) < 8) continue; // keep them inside, off the wall
            }
            EntityType<Gunman> type = (r.nextDouble() < Config.BANDIT_RAID_CHANCE.get() ? Deadzone.BANDIT : Deadzone.SOLDIER).get();
            if (!spawn(lvl, type, x, z, 1 + r.nextInt(3), null, d).isEmpty()) return;
        }
    }

    /** Spawns up to `size` out of the pool, so the match never goes over zonePlayers. */
    private static List<Gunman> spawn(ServerLevel lvl, EntityType<Gunman> type, double x, double z, int size, net.minecraft.world.entity.player.Player target, Data d) {
        int n = Math.min(size, d.pending);
        if (n <= 0) return List.of();
        List<Gunman> squad = GameEvents.spawnSquad(lvl, type, x, z, n, target);
        for (Gunman g : squad) d.tracked.add(g.getUUID());
        d.pending -= squad.size();
        d.setDirty();
        return squad;
    }

    /** RaidEvents' airdrop guards and boss squad: out of the pool during a match, a normal squad otherwise. */
    static List<Gunman> spawnEvent(ServerLevel lvl, EntityType<Gunman> type, double x, double z, int size, net.minecraft.world.entity.player.Player target) {
        Data d = Data.get(lvl.getServer());
        return d.active ? spawn(lvl, type, x, z, size, target, d) : GameEvents.spawnSquad(lvl, type, x, z, size, target);
    }

    /** Exits the zone has passed over are gone. The one in the final circle never closes. */
    private static void closeExits(ServerPlayer p, WorldBorder b) {
        Extraction.RaidData data = Extraction.RaidData.get(p.server);
        long[] exits = data.exits.get(p.getUUID());
        if (exits == null) return;
        long[] open = java.util.Arrays.stream(exits).filter(e -> b.isWithinBounds(BlockPos.of(e))).toArray();
        if (open.length == exits.length || open.length == 0) return; // never close the last one
        data.exits.put(p.getUUID(), open);
        data.setDirty();
        Extraction.sync(p);
        p.displayClientMessage(Component.literal("The zone closed an exit. " + open.length + " left.").withStyle(ChatFormatting.RED), false);
    }

    /** Last one standing: sent home with the WINNER screen and the win bonus (Extraction.extract ends the match). */
    private static void win(ServerPlayer p) {
        KillFeed.announce(p.server, Component.literal(p.getGameProfile().getName() + " is the last one standing").withStyle(ChatFormatting.GOLD));
        p.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.MASTER, 1f, 1f);
        Extraction.extract(p, true);
    }

    // ---- Saved state ----

    static final class Data extends SavedData {
        boolean active, revealed;
        UUID owner = new UUID(0, 0);
        int cx, cz, shrinks, pending;
        long start;
        final Set<UUID> tracked = new HashSet<>();

        static Data get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(Data::load, Data::new, Deadzone.MODID + "_zone");
        }

        /** The zone just took this share of the area: about half of the pool standing in it dies. */
        void zoneKills(RandomSource r, double areaLost, MinecraftServer server) {
            int dead = (int) Math.round(pending * areaLost * ZONE_KILL_SHARE);
            dead = Math.min(dead, Math.max(0, pending - 1)); // leave someone to fight
            if (dead <= 0) return;
            pending -= dead;
            setDirty();
            KillFeed.announce(server, Component.literal(dead + (dead == 1 ? " player" : " players") + " died to the zone").withStyle(ChatFormatting.DARK_PURPLE));
        }

        static Data load(CompoundTag t) {
            Data d = new Data();
            d.active = t.getBoolean("active");
            d.revealed = t.getBoolean("revealed");
            if (t.hasUUID("owner")) d.owner = t.getUUID("owner");
            d.cx = t.getInt("cx"); d.cz = t.getInt("cz");
            d.start = t.getLong("start");
            d.shrinks = t.getInt("shrinks");
            d.pending = t.getInt("pending");
            for (Tag id : t.getList("tracked", Tag.TAG_INT_ARRAY)) d.tracked.add(NbtUtils.loadUUID(id));
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag t) {
            t.putBoolean("active", active);
            t.putBoolean("revealed", revealed);
            t.putUUID("owner", owner);
            t.putInt("cx", cx); t.putInt("cz", cz);
            t.putLong("start", start);
            t.putInt("shrinks", shrinks);
            t.putInt("pending", pending);
            ListTag list = new ListTag();
            for (UUID id : tracked) list.add(NbtUtils.createUUID(id));
            t.put("tracked", list);
            return t;
        }
    }

    // ---- HUD ----

    /**
     * Players left and the zone timer, under the compass.
     * ponytail: the HUD reads these straight from the integrated server (single-player pack); send a packet if a dedicated server ever matters.
     */
    static final class Client {
        static volatile int alive, seconds, kills;
        static volatile String label = "";
        /** Width of the circle the zone is closing to, or will close to next (for the world map). */
        static volatile double next;

        static void update(Data d, long elapsed, long phase, long wait, int n) {
            alive = 1 + d.pending + d.tracked.size();
            // Phase i: wait, then shrink i runs until (i + 1) * phase. `shrinks` counts the ones started.
            if (d.shrinks >= n && elapsed >= n * phase) { label = "Final zone"; seconds = -1; next = 0; return; }
            boolean shrinking = d.shrinks > 0 && elapsed < d.shrinks * phase;
            next = size(shrinking ? d.shrinks : d.shrinks + 1);
            label = shrinking ? "Zone closing" : "Zone shrinks in";
            seconds = (int) Math.max(0, ((shrinking ? d.shrinks * phase : d.shrinks * phase + wait) - elapsed) / 20);
        }

        private static int cAlive = -1, cKills = -1, cSeconds = -2;
        private static String cLabel, cLine;

        static String line() {
            int a = alive, k = kills, s = seconds;
            String l = label;
            if (a <= 0) return null;
            if (cLine == null || a != cAlive || k != cKills || s != cSeconds || !l.equals(cLabel)) {
                String t = s < 0 ? "" : String.format(" %d:%02d", s / 60, s % 60);
                cLine = a + " alive   " + k + (k == 1 ? " kill   " : " kills   ") + l + t;
                cAlive = a; cKills = k; cSeconds = s; cLabel = l;
            }
            return cLine;
        }
    }

    private Zone() {}
}
