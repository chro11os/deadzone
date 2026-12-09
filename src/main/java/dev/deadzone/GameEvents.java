package dev.deadzone;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Items;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.WeakHashMap;

public final class GameEvents {

    enum Tier {
        COMMON(55, ChatFormatting.WHITE), UNCOMMON(27, ChatFormatting.GREEN), RARE(12, ChatFormatting.BLUE),
        EPIC(5, ChatFormatting.DARK_PURPLE), LEGENDARY(1, ChatFormatting.GOLD);

        final int weight;
        final ChatFormatting color;
        final ResourceLocation table = new ResourceLocation(Deadzone.MODID, "tiers/" + name().toLowerCase(Locale.ROOT));

        Tier(int weight, ChatFormatting color) {
            this.weight = weight;
            this.color = color;
        }

        static Tier roll(RandomSource r) {
            int n = r.nextInt(100); // weights sum to 100
            for (Tier t : values()) if ((n -= t.weight) < 0) return t;
            return COMMON;
        }
    }

    private static final String TEAM_PREFIX = "dz_";
    private static int patrolTimer;
    private static int supplyTimer;
    private static final ResourceLocation SUPPLY_DROP_TABLE = new ResourceLocation(Deadzone.MODID, "chests/supply_drop");
    private static final String[] COMPASS = {"east", "south-east", "south", "south-west", "west", "north-west", "north", "north-east"};

    static void register() {
        ServerTickEvents.END_SERVER_TICK.register(GameEvents::onServerTick);
        ServerTickEvents.END_SERVER_TICK.register(StepUp::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(GrappleGrace::tickServer); // before JumpPenalty, which reads it
        ServerTickEvents.END_SERVER_TICK.register(JumpPenalty::tick);
        ServerTickEvents.END_SERVER_TICK.register(Enchanter::tickAgility);
        ServerTickEvents.END_SERVER_TICK.register(KnifeSlot::tick);
        net.fabricmc.fabric.api.event.player.UseItemCallback.EVENT.register(KnifeSlot::noThrow);
        ServerEntityEvents.ENTITY_UNLOAD.register(GameEvents::onLeave);
        // No friendly fire inside a faction.
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
                !(source.getEntity() instanceof Gunman g && entity instanceof Gunman other && other.bandit() == g.bandit()));
        // Grapple exit grace. GrappleGrace also zeroes fall distance; this catches a landing between its ticks.
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
                !(source.is(DamageTypeTags.IS_FALL) && entity instanceof Player p && GrappleGrace.active(p)));
    }

    // ---- No vanilla hostiles in the Overworld ----

    /** Spawns the player asked for directly. Everything else (natural, spawners, structures, patrols, phantoms, sieges, raids) is blocked. */
    private static final Set<MobSpawnType> PLAYER_SPAWNS = Set.of(MobSpawnType.SPAWN_EGG, MobSpawnType.COMMAND, MobSpawnType.DISPENSER, MobSpawnType.BUCKET);
    /** Mobs refused at finalizeSpawn, dropped when something tries to add them to the world. Worldgen runs off-thread. */
    private static final Set<Entity> BLOCKED = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));

    /**
     * Called from MobMixin at the start of every Mob.finalizeSpawn, which every vanilla spawn path goes through before
     * adding the mob (Forge fires MobSpawnEvent.FinalizeSpawn from the same spot). Biome spawn lists are handled in Deadzone.biomes().
     */
    public static void checkSpawn(Mob mob, ServerLevelAccessor level, MobSpawnType reason) {
        if (!(mob instanceof Enemy) || PLAYER_SPAWNS.contains(reason)) return;
        if (level.getLevel().dimension() != Level.OVERWORLD) return;
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        if (id.getNamespace().equals("minecraft")) BLOCKED.add(mob);
    }

    /** Called from ServerLevelMixin / WorldGenRegionMixin: true means don't add this entity. */
    public static boolean consumeBlocked(Entity entity) {
        return BLOCKED.remove(entity);
    }

    // ---- Patrols ----

    private static void onServerTick(MinecraftServer server) {
        int dropInterval = Config.SUPPLY_DROP_INTERVAL.get() * 20;
        if (dropInterval > 0 && ++supplyTimer >= dropInterval) {
            supplyTimer = 0;
            for (ServerPlayer p : server.getPlayerList().getPlayers())
                if (!p.isSpectator() && p.level().dimension() == Level.OVERWORLD) spawnSupplyDrop(p);
        }
        int interval = Config.PATROL_INTERVAL.get() * 20;
        if (interval == 0 || ++patrolTimer < interval) return;
        patrolTimer = 0;
        for (ServerPlayer p : server.getPlayerList().getPlayers())
            if (!p.isCreative() && !p.isSpectator() && p.level().dimension() == Level.OVERWORLD) spawnPatrol(p);
    }

    /** One faction per patrol, so the squad doesn't shoot itself. Spawns past gun range and walks in. */
    static void spawnPatrol(ServerPlayer p) {
        ServerLevel lvl = p.serverLevel();
        if (lvl.getDifficulty() == Difficulty.PEACEFUL || Extraction.inSafeZone(p, p.blockPosition())) return;
        if (Zone.active(lvl)) return; // a battle royale match brings its own players, capped at zonePlayers
        RandomSource r = lvl.random;
        boolean bandits = r.nextDouble() < Config.BANDIT_RAID_CHANCE.get();
        EntityType<Gunman> type = (bandits ? Deadzone.BANDIT : Deadzone.SOLDIER).get();
        long day = lvl.getDayTime() / 24000L;
        int size = (int) Math.min(Config.PATROL_MAX.get(), Config.PATROL_BASE.get() + Config.PATROL_PER_DAY.get() * day);

        // The squad comes from one direction and spawns bunched up, like a unit on the move.
        double angle = r.nextDouble() * Math.PI * 2, dist = 36 + r.nextDouble() * 10;
        int spawned = spawnSquad(lvl, type, p.getX() + Math.cos(angle) * dist, p.getZ() + Math.sin(angle) * dist, size, p).size();
        if (spawned == 0) return;
        p.displayClientMessage(Component.translatable(bandits ? "deadzone.patrol.bandit" : "deadzone.patrol.soldier", spawned)
                .withStyle(ChatFormatting.RED), true);
        p.playNotifySound(SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 64f, bandits ? 1.1f : 0.8f);
    }

    /** A bunched-up squad around (cx, cz), skipping unloaded chunks and open water. Target may be null. */
    static List<Gunman> spawnSquad(ServerLevel lvl, EntityType<Gunman> type, double cx, double cz, int size, Player target) {
        RandomSource r = lvl.random;
        List<Gunman> out = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            BlockPos pos = lvl.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    BlockPos.containing(cx + r.nextGaussian() * 3, 0, cz + r.nextGaussian() * 3));
            if (!lvl.isLoaded(pos) || !lvl.getFluidState(pos.below()).isEmpty()) continue;
            Gunman g = type.create(lvl);
            if (g == null) continue;
            g.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, r.nextFloat() * 360f, 0f);
            g.finalizeSpawn(lvl, lvl.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null, null);
            g.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(64); // so they keep the target from spawn distance
            if (target != null) g.setTarget(target);
            lvl.addFreshEntity(g);
            out.add(g);
        }
        return out;
    }

    /** Loot for a box: the tier's table, plus extra tables (supply drop, more tiers) and enchanted golden apples. */
    static List<ItemStack> rollLoot(ServerLevel lvl, Tier tier, int apples, ResourceLocation... extra) {
        LootParams params = new LootParams.Builder(lvl).create(LootContextParamSets.EMPTY);
        List<ItemStack> loot = new ArrayList<>(lvl.getServer().getLootData().getLootTable(tier.table).getRandomItems(params));
        for (ResourceLocation t : extra) loot.addAll(lvl.getServer().getLootData().getLootTable(t).getRandomItems(params));
        if (apples > 0) loot.add(new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, apples));
        return loot;
    }

    /** A box at pos with these items, not merged into anything nearby. */
    static LootBox placeBox(ServerLevel lvl, double x, double y, double z, Tier tier, List<ItemStack> loot, boolean supplyDrop) {
        LootBox box = Deadzone.LOOT_BOX.get().create(lvl);
        if (box == null) return null;
        box.supplyDrop = supplyDrop;
        box.moveTo(x, y, z, lvl.random.nextFloat() * 360f, 0f);
        loot.forEach(box.items::addItem);
        box.refresh(tier);
        glow(lvl, box, tier);
        lvl.addFreshEntity(box);
        return box;
    }

    static final ResourceLocation SUPPLY_TABLE = SUPPLY_DROP_TABLE;

    static String direction(double dx, double dz) { return COMPASS[Math.floorMod((int) Math.round(Math.atan2(dz, dx) / (Math.PI / 4)), 8)]; }

    // ---- Supply drops: the no-mining source of raw materials (see loot_tables/supplies.json) ----

    /** A crate parachutes in 48-96 blocks away, on top of whatever is there (often a roof in a Lost Cities world). */
    static void spawnSupplyDrop(ServerPlayer p) {
        ServerLevel lvl = p.serverLevel();
        if (Extraction.inSafeZone(p, p.blockPosition())) return; // no free loot at base: go raid for it
        RandomSource r = lvl.random;
        for (int attempt = 0; attempt < 8; attempt++) {
            double angle = r.nextDouble() * Math.PI * 2, dist = 48 + r.nextDouble() * 48;
            double dx = Math.cos(angle) * dist, dz = Math.sin(angle) * dist;
            BlockPos ground = lvl.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(p.getX() + dx, 0, p.getZ() + dz));
            if (!lvl.isLoaded(ground) || !lvl.getFluidState(ground.below()).isEmpty()) continue; // unloaded or water: try elsewhere

            Tier tier = Tier.roll(r); // rolled twice like a soldier's drop, keep the better
            Tier second = Tier.roll(r);
            if (second.ordinal() > tier.ordinal()) tier = second;
            LootParams params = new LootParams.Builder(lvl).create(LootContextParamSets.EMPTY);
            List<ItemStack> loot = new ArrayList<>(lvl.getServer().getLootData().getLootTable(tier.table).getRandomItems(params));
            loot.addAll(lvl.getServer().getLootData().getLootTable(SUPPLY_DROP_TABLE).getRandomItems(params));

            LootBox box = Deadzone.LOOT_BOX.get().create(lvl);
            if (box == null) return;
            box.supplyDrop = true;
            box.moveTo(ground.getX() + 0.5, Math.min(ground.getY() + 60, lvl.getMaxBuildHeight() - 2), ground.getZ() + 0.5, r.nextFloat() * 360f, 0f);
            loot.forEach(box.items::addItem);
            box.refresh(tier);
            glow(lvl, box, tier);
            lvl.addFreshEntity(box);

            String dir = COMPASS[Math.floorMod((int) Math.round(Math.atan2(dz, dx) / (Math.PI / 4)), 8)];
            p.displayClientMessage(Component.translatable("deadzone.supply_drop.incoming", (int) dist, dir).withStyle(ChatFormatting.GOLD), true);
            p.playNotifySound(SoundEvents.BEACON_ACTIVATE, SoundSource.AMBIENT, 1f, 1.4f);
            return;
        }
    }

    // ---- Gunshot noise (called from the TACZ hook in Deadzone) ----

    static void onGunshot(LivingEntity shooter) {
        int radius = Config.GUNSHOT_RADIUS.get();
        if (shooter instanceof ServerPlayer sp) Abilities.onShot(sp);
        if (!(shooter instanceof Player p) || p.level().isClientSide || p.isCreative()) return;
        Stealth.reveal(p, Stealth.GUNSHOT_TICKS); // shooting gives away a crouching or crawling player
        Stealth.shot(p);
        if (radius == 0) return;
        // They hear roughly where the shot came from: off by about 1 block per 12 of distance.
        for (Gunman g : p.level().getEntitiesOfClass(Gunman.class, p.getBoundingBox().inflate(radius), g -> g.getTarget() == null || g.getTarget() == p)) {
            double err = g.distanceTo(p) / 12;
            g.tipOff(p, p.position().add(g.getRandom().nextGaussian() * err, 0, g.getRandom().nextGaussian() * err));
        }
    }

    // ---- Tiered loot (called from Gunman.dropCustomDeathLoot) ----

    static void dropLootBox(Gunman g, DamageSource source) {
        if (!(g.level() instanceof ServerLevel lvl) || !(source.getEntity() instanceof Player killer)) return;
        RandomSource r = g.getRandom();
        int gamble = Abilities.gamble(killer);
        if (gamble < 0 || gamble == 0 && r.nextDouble() >= Config.DROP_CHANCE.get()) return;

        Tier tier = Tier.roll(r);
        if (!g.bandit()) { // soldiers roll twice, keep the better tier
            Tier second = Tier.roll(r);
            if (second.ordinal() > tier.ordinal()) tier = second;
        }
        if (Abilities.has(killer, Abilities.Passive.SCAVENGER)) {
            Tier extra = Tier.roll(r);
            if (extra.ordinal() > tier.ordinal()) {
                tier = extra;
                Abilities.scavenged(killer, g.position());
            }
        }
        if (gamble > 0) tier = Tier.values()[Math.min(Tier.values().length - 1, tier.ordinal() + 2)];
        LootParams params = new LootParams.Builder(lvl).create(LootContextParamSets.EMPTY);
        List<ItemStack> loot = new ArrayList<>(lvl.getServer().getLootData().getLootTable(tier.table).getRandomItems(params));
        if (r.nextDouble() < Config.APPLE_DROP_CHANCE.get()) loot.add(new ItemStack(Items.ENCHANTED_GOLDEN_APPLE));
        if (loot.isEmpty()) return;

        // Tiered loot goes into a box the player opens, instead of items that get vacuumed up.
        // Nearby boxes absorb new loot first, so a firefight leaves a few full boxes rather than dozens.
        List<ItemStack> left = new ArrayList<>(loot);
        double radius = Config.LOOT_BOX_MERGE_RADIUS.get();
        if (radius > 0) {
            for (LootBox near : lvl.getEntitiesOfClass(LootBox.class, g.getBoundingBox().inflate(radius), b -> !b.isBait())) {
                int before = left.size();
                left.replaceAll(near.items::addItem);
                left.removeIf(ItemStack::isEmpty);
                if (left.size() == before && !left.isEmpty()) continue; // took nothing whole; try the next box
                Tier best = tier.ordinal() > near.tier().ordinal() ? tier : near.tier();
                near.refresh(best); // restart its countdown and show the best tier inside
                glow(lvl, near, best);
                if (left.isEmpty()) return;
            }
        }
        LootBox box = Deadzone.LOOT_BOX.get().create(lvl);
        if (box == null) return;
        box.moveTo(g.getX(), g.getY() + 0.2, g.getZ(), r.nextFloat() * 360f, 0f);
        for (ItemStack stack : left) box.items.addItem(stack);
        box.refresh(tier);
        glow(lvl, box, tier);
        lvl.addFreshEntity(box);
    }

    /** Colored outline through a scoreboard team, the only way vanilla tints the glow effect. */
    private static void glow(ServerLevel lvl, Entity item, Tier tier) {
        Scoreboard sb = lvl.getScoreboard();
        String name = TEAM_PREFIX + tier.name().toLowerCase(Locale.ROOT);
        PlayerTeam team = sb.getPlayerTeam(name);
        if (team == null) {
            team = sb.addPlayerTeam(name);
            team.setColor(tier.color);
        }
        sb.addPlayerToTeam(item.getScoreboardName(), team);
        item.setGlowingTag(true);
    }

    /** Take emptied, despawned or unloaded boxes back off the team so the scoreboard doesn't grow forever. */
    private static void onLeave(Entity entity, ServerLevel lvl) {
        if (!(entity instanceof LootBox item)) return;
        Scoreboard sb = lvl.getScoreboard();
        PlayerTeam team = sb.getPlayersTeam(item.getScoreboardName());
        if (team != null && team.getName().startsWith(TEAM_PREFIX)) sb.removePlayerFromTeam(item.getScoreboardName(), team);
    }

    // ---- Player damage (called from PlayerMixin at the start of Player.actuallyHurt, where Forge fires LivingHurtEvent) ----

    public static float onPlayerHurt(Player p, DamageSource source, float amount) {
        if (p.level().isClientSide || p.isInvulnerableTo(source)) return amount;
        if (p instanceof ServerPlayer sp) HitIndicator.Server.onHurt(sp, source);
        // Gunfire and bleeding: any hit whose attacker is a soldier or bandit (TACZ bullets carry the shooter as the source entity).
        if (!(source.getEntity() instanceof Gunman)) return Abilities.onHurt(p, source, amount);
        double let = 1 - p.getAttributeValue(Deadzone.BALLISTIC_RESISTANCE.get()) / 100; // share of the hit that gets through armor
        if (p.getRandom().nextDouble() < Config.BLEED_CHANCE.get() * let)
            p.addEffect(new MobEffectInstance(Deadzone.BLEEDING.get(), Config.BLEED_SECONDS.get() * 20));
        return Abilities.onHurt(p, source, (float) (amount * let));
    }

    private GameEvents() {}
}
