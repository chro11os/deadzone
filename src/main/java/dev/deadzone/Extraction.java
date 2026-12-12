package dev.deadzone;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Extraction raids. Your bed is your base; a launch beacon near it drops you from the sky far away.
 * Each raid gets a few exit points; stand in one long enough and you're taken back to your bed.
 * Dying is vanilla: your gear stays where you fell, you wake at your bed, and the raid is over.
 */
final class Extraction {
    static final ResourceLocation PACKET = new ResourceLocation(Deadzone.MODID, "exits");
    private static final int BEACON_MAX_BED_DISTANCE = 48;
    private static final double EXIT_RADIUS = 4; // horizontal; any height counts, so a rooftop exit works from the street
    private static final int FLARE_ALERT_RADIUS = 96;
    private static final int DROP_HEIGHT = 80;   // above the ground you land on

    /** Ticks each player has stood in an exit. Not saved: quitting mid-countdown restarts it. */
    private static final Map<UUID, Integer> EXTRACTING = new HashMap<>();

    static void register() {
        ServerTickEvents.END_SERVER_TICK.register(Extraction::tick);
        ServerPlayerEvents.AFTER_RESPAWN.register((old, now, alive) -> {
            if (alive) return;
            boolean raid = inRaid(now);
            long rr = Ranks.onDeath(now);
            end(now);
            if (raid) RaidEvents.finish(now, false, rr, 0, false);
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            Base.onJoin(handler.player);
            Faction.deliver(handler.player);
            sync(handler.player);
        });
    }

    // ---- Base ----

    /** Bed position if the player's spawn is a bed (or anchor) in the Overworld. */
    static Optional<BlockPos> bed(ServerPlayer p) {
        return p.getRespawnPosition() != null && p.getRespawnDimension() == Level.OVERWORLD ? Optional.of(p.getRespawnPosition()) : Optional.empty();
    }

    static boolean inRaid(ServerPlayer p) { return RaidData.get(p.server).exits.containsKey(p.getUUID()); }

    /** Patrols, natural gunman spawns and supply drops stay out of here. */
    static boolean inSafeZone(ServerPlayer p, BlockPos pos) {
        int r = Config.SAFE_ZONE_RADIUS.get();
        return r > 0 && bed(p).map(b -> b.distSqr(new BlockPos(pos.getX(), b.getY(), pos.getZ())) < (double) r * r).orElse(false);
    }

    static boolean inAnySafeZone(MinecraftServer server, BlockPos pos) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (inSafeZone(p, pos)) return true;
        return false;
    }

    /** The launch beacon block. Placed near your bed; right-click to drop into a raid. */
    static final class Beacon extends Block {
        Beacon(Properties props) { super(props); }

        @Override
        @SuppressWarnings("deprecation")
        public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
            if (checkBeacon(p, pos).isPresent()) Abilities.openLoadout(p, pos); // deploying from that screen launches
            return InteractionResult.CONSUME;
        }
    }

    /** The player's bed if this beacon can launch them, else says why not. */
    static Optional<BlockPos> checkBeacon(ServerPlayer p, BlockPos beacon) {
        Optional<BlockPos> bed = bed(p);
        if (bed.isEmpty() || p.level().dimension() != Level.OVERWORLD) {
            p.displayClientMessage(Component.translatable("deadzone.raid.no_bed").withStyle(ChatFormatting.RED), true);
            return Optional.empty();
        }
        if (!bed.get().closerThan(beacon, BEACON_MAX_BED_DISTANCE)) {
            p.displayClientMessage(Component.translatable("deadzone.raid.too_far", BEACON_MAX_BED_DISTANCE).withStyle(ChatFormatting.RED), true);
            return Optional.empty();
        }
        return bed;
    }

    // ---- Drop ----

    static void launch(ServerPlayer p, BlockPos bed) {
        long balance = Bank.balance(p);
        long fee = Math.min(balance, Config.RAID_FEE.get());
        if (fee > 0) {
            Bank.add(p, -fee);
            p.sendSystemMessage(Component.translatable("deadzone.raid.fee", Bank.format(fee)).withStyle(ChatFormatting.GOLD));
        }
        Faction.charge(p);
        Stats.add(p, "raids", 1);
        Ranks.sync(p, false); // raid count on the stats panel
        ServerLevel lvl = p.server.overworld();
        RandomSource r = lvl.random;
        double angle = r.nextDouble() * Math.PI * 2;
        double dist = between(r, Config.RAID_MIN_DISTANCE.get(), Config.RAID_MAX_DISTANCE.get());
        int x = (int) (bed.getX() + Math.cos(angle) * dist), z = (int) (bed.getZ() + Math.sin(angle) * dist);
        long[] exits = new long[Config.EXIT_COUNT.get()];
        double first = r.nextDouble() * Math.PI * 2;
        if (Zone.enabled()) {
            // Battle royale: (x, z) is the zone's centre. You land somewhere inside it; one exit sits in the final
            // circle so there's always a way out, the rest anywhere in the starting zone (they close as it shrinks).
            int cx = x, cz = z;
            double startR = Zone.startSize() / 2, finalR = Zone.size(Config.ZONE_PHASES.get()) / 2;
            double la = r.nextDouble() * Math.PI * 2, ld = Math.sqrt(r.nextDouble()) * startR * 0.6;
            x = (int) (cx + Math.cos(la) * ld); z = (int) (cz + Math.sin(la) * ld);
            for (int i = 0; i < exits.length; i++) {
                double a = first + i * Math.PI * 2 / exits.length + (r.nextDouble() - 0.5) * 0.6;
                double d = i == 0 ? r.nextDouble() * finalR * 0.5 : startR * (0.35 + r.nextDouble() * 0.5);
                exits[i] = new BlockPos((int) (cx + Math.cos(a) * d), 0, (int) (cz + Math.sin(a) * d)).asLong();
            }
            Zone.start(p, cx, cz);
        } else {
            for (int i = 0; i < exits.length; i++) { // spread around the landing spot so there's always one in a different direction
                double a = first + i * Math.PI * 2 / exits.length + (r.nextDouble() - 0.5) * 0.6;
                double d = between(r, Config.EXIT_MIN_DISTANCE.get(), Config.EXIT_MAX_DISTANCE.get());
                exits[i] = new BlockPos((int) (x + Math.cos(a) * d), 0, (int) (z + Math.sin(a) * d)).asLong();
            }
        }
        lvl.getChunk(x >> 4, z >> 4); // generate it now so the heightmap is real (a short hitch the first time)
        int ground = lvl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        double y = Math.min(ground + DROP_HEIGHT, lvl.getMaxBuildHeight() - 2);

        RaidData data = RaidData.get(p.server);
        data.exits.put(p.getUUID(), exits);
        data.setDirty();
        EXTRACTING.remove(p.getUUID());
        RaidEvents.start(p);
        Abilities.start(p);

        p.teleportTo(lvl, x + 0.5, y, z + 0.5, p.getYRot(), 30f);
        p.displayClientMessage(Component.translatable("deadzone.raid.dropped", exits.length).withStyle(ChatFormatting.GOLD), true);
        sync(p);
    }

    // ---- Exits ----

    private static void tick(MinecraftServer server) {
        RaidData data = RaidData.get(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            long[] exits = data.exits.get(p.getUUID());
            if (exits == null || p.level().dimension() != Level.OVERWORLD || p.isSpectator()) continue;
            ServerLevel lvl = p.serverLevel();

            BlockPos in = null;
            for (long packed : exits) {
                BlockPos e = BlockPos.of(packed);
                double dx = p.getX() - (e.getX() + 0.5), dz = p.getZ() - (e.getZ() + 0.5);
                if (dx * dx + dz * dz <= EXIT_RADIUS * EXIT_RADIUS) in = e;
                if (p.tickCount % 20 == 0 && lvl.isLoaded(e)) smoke(lvl, e);
            }

            if (in == null) {
                if (EXTRACTING.remove(p.getUUID()) != null)
                    p.displayClientMessage(Component.translatable("deadzone.raid.cancelled").withStyle(ChatFormatting.RED), true);
                continue;
            }
            int t = EXTRACTING.merge(p.getUUID(), 1, Integer::sum);
            if (t == 1) {
                flare(lvl, p, in);
            }
            int total = (int) Math.max(20, Config.EXTRACT_SECONDS.get() * 20 * Cards.exitTime(p));
            if (t >= total) {
                extract(p);
            } else if (t % 20 == 1) {
                p.displayClientMessage(Component.translatable("deadzone.raid.extracting", (total - t + 19) / 20).withStyle(ChatFormatting.GREEN), true);
                p.playNotifySound(AbilitySounds.get("ui_tick"), SoundSource.PLAYERS, 1f, 1f);
            }
        }
    }

    /** A smoke column at the exit, visible from a long way off. */
    private static void smoke(ServerLevel lvl, BlockPos e) {
        int y = lvl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, e.getX(), e.getZ());
        lvl.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, e.getX() + 0.5, y + 0.5, e.getZ() + 0.5, 2, 0.3, 0, 0.3, 0.02);
        for (int i = 0; i < 16; i++) { // ring showing the circle you have to stand in
            double a = i * Math.PI / 8;
            lvl.sendParticles(ParticleTypes.HAPPY_VILLAGER, e.getX() + 0.5 + Math.cos(a) * EXIT_RADIUS, y + 0.2, e.getZ() + 0.5 + Math.sin(a) * EXIT_RADIUS, 1, 0, 0, 0, 0);
        }
    }

    /** Starting an extraction is loud: anyone nearby comes for you. */
    private static void flare(ServerLevel lvl, ServerPlayer p, BlockPos e) {
        lvl.playSound(null, p.blockPosition(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 4f, 0.8f);
        lvl.sendParticles(ParticleTypes.FIREWORK, p.getX(), p.getY() + 3, p.getZ(), 40, 0.4, 2, 0.4, 0.1);
        Stealth.reveal(p, Config.EXTRACT_SECONDS.get() * 20 + 40); // no crawling out of a flare
        for (Gunman g : lvl.getEntitiesOfClass(Gunman.class, p.getBoundingBox().inflate(FLARE_ALERT_RADIUS))) {
            g.setTarget(p);
            g.getNavigation().moveTo(p, 1.0);
        }
    }

    static void extract(ServerPlayer p) { extract(p, false); }

    /** won: last one standing in a battle royale match. Pays zoneWinBonus on top and shows the WINNER screen. */
    static void extract(ServerPlayer p, boolean won) {
        ServerLevel lvl = p.server.overworld();
        // The match border has to go first: vanilla won't stand you up next to a bed outside the border, and its
        // fallback spawn point moves to the border's centre, which sent winners "home" to the middle of the zone.
        Zone.stop(p.server);
        Vec3 home = bed(p).flatMap(b -> Player.findRespawnPositionAndUseSpawnBlock(lvl, b, p.getRespawnAngle(), false, true))
                .orElseGet(() -> Vec3.atBottomCenterOf(lvl.getSharedSpawnPos()));
        // Paid by how far out you were: about $125 at 1,500 blocks, $250 at 4,000 with the defaults.
        double out = Math.sqrt(p.distanceToSqr(home.x, p.getY(), home.z));
        long pay = Config.EXTRACT_PAY_BASE.get() + Math.round(out * Config.EXTRACT_PAY_PER_BLOCK.get()) + (won ? Config.ZONE_WIN_BONUS.get() : 0);
        long rr = Ranks.onExtract(p, out);
        end(p);
        p.teleportTo(lvl, home.x, home.y, home.z, p.getYRot(), p.getXRot());
        p.fallDistance = 0;
        patchUp(p);
        p.playNotifySound(SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1f, 1f);
        Bank.reward(p, pay, won ? Component.literal("Last one standing") : Component.translatable("deadzone.raid.extracted"));
        RaidEvents.finish(p, true, rr, pay, won);
        Contracts.progress(p, Contracts.Type.EXTRACT, 1);
    }

    /** Home safe: full health, fire stopped, worn armor repaired. */
    private static void patchUp(ServerPlayer p) {
        p.setHealth(p.getMaxHealth());
        p.clearFire();
        for (net.minecraft.world.item.ItemStack armor : p.getInventory().armor)
            if (armor.isDamageableItem()) armor.setDamageValue(0);
    }

    private static void end(ServerPlayer p) {
        RaidData data = RaidData.get(p.server);
        if (data.exits.remove(p.getUUID()) != null) data.setDirty();
        Zone.stop(p.server); // border back to normal before you're sent home
        Abilities.end(p);
        EXTRACTING.remove(p.getUUID());
        sync(p);
    }

    /** Sends the player's exits (or none) to their compass. */
    static void sync(ServerPlayer p) {
        if (!ServerPlayNetworking.canSend(p, PACKET)) return;
        FriendlyByteBuf buf = PacketByteBufs.create();
        buf.writeLongArray(RaidData.get(p.server).exits.getOrDefault(p.getUUID(), new long[0]));
        ServerPlayNetworking.send(p, PACKET, buf);
    }

    /** Active raids (and whether this world's base was built), saved with the world so quitting mid-raid keeps your exits. */
    static final class RaidData extends SavedData {
        private static final String BASE_KEY = "baseBuilt", DECK_KEY = "deckBuilt", ROULETTE_KEY = "rouletteBuilt", ANVIL_KEY = "anvilBuilt", DESK_KEY = "deskBuilt";
        final Map<UUID, long[]> exits = new HashMap<>();
        boolean baseBuilt, deckBuilt, rouletteBuilt, anvilBuilt, deskBuilt; // deckBuilt: the 33x33 deck and storage wall (Base.expand) are in

        static RaidData get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(RaidData::load, RaidData::new, Deadzone.MODID + "_raids");
        }

        static RaidData load(CompoundTag tag) {
            RaidData d = new RaidData();
            d.baseBuilt = tag.getBoolean(BASE_KEY);
            d.deckBuilt = tag.getBoolean(DECK_KEY);
            d.rouletteBuilt = tag.getBoolean(ROULETTE_KEY);
            d.anvilBuilt = tag.getBoolean(ANVIL_KEY);
            d.deskBuilt = tag.getBoolean(DESK_KEY);
            for (String k : tag.getAllKeys()) if (!k.equals(BASE_KEY) && !k.equals(DECK_KEY) && !k.equals(ROULETTE_KEY) && !k.equals(ANVIL_KEY) && !k.equals(DESK_KEY)) d.exits.put(UUID.fromString(k), tag.getLongArray(k));
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            exits.forEach((id, e) -> tag.put(id.toString(), new LongArrayTag(e)));
            tag.putBoolean(BASE_KEY, baseBuilt);
            tag.putBoolean(DECK_KEY, deckBuilt);
            tag.putBoolean(ROULETTE_KEY, rouletteBuilt);
            tag.putBoolean(ANVIL_KEY, anvilBuilt);
            tag.putBoolean(DESK_KEY, deskBuilt);
            return tag;
        }
    }

    private static double between(RandomSource r, int min, int max) { return min + r.nextDouble() * Math.max(0, max - min); }

    private Extraction() {}
}
