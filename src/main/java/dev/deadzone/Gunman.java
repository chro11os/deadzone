package dev.deadzone;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;

import java.util.EnumSet;
import java.util.List;

/**
 * Gun-carrying enemy. Two entity types share this class, both hostile to players:
 * soldiers (the army: better guns, armor and aim, move in squads) and bandits (weaker, sloppier).
 * The two factions also shoot each other on sight.
 */
public class Gunman extends PathfinderMob implements Enemy {
    /** Gun types each faction draws from, out of every gun in the installed packs. No launchers. */
    private static final java.util.Set<String> SOLDIER_TYPES = java.util.Set.of("rifle", "smg", "shotgun", "dmr", "sniper", "mg"),
            BANDIT_TYPES = java.util.Set.of("pistol", "smg", "shotgun", "rifle");
    /** Fallbacks if the gun index can't be read. */
    private static final Tacz.Gun[] SOLDIER_GUNS = {
            new Tacz.Gun("m4a1", "AUTO", 30), new Tacz.Gun("hk416d", "AUTO", 30), new Tacz.Gun("scar_l", "AUTO", 30),
            new Tacz.Gun("hk_mp5a5", "AUTO", 30), new Tacz.Gun("ump45", "AUTO", 25)};
    private static final Tacz.Gun[] BANDIT_GUNS = {
            new Tacz.Gun("glock_17", "SEMI", 17), new Tacz.Gun("uzi", "AUTO", 20),
            new Tacz.Gun("sks_tactical", "SEMI", 10), new Tacz.Gun("ak47", "AUTO", 30)};

    /** Minecraft username whose skin this NPC wears; empty means the built-in look. Synced so the client can fetch it. */
    private static final EntityDataAccessor<String> SKIN = SynchedEntityData.defineId(Gunman.class, EntityDataSerializers.STRING);

    public Gunman(EntityType<? extends Gunman> type, Level level) {
        super(type, level);
        // Vanilla strafing runs at a quarter of the mob's speed (skeleton shuffle). Bring it up to a player
        // walking: mob ground speed is speed x input, so 0.32 x 0.34 attribute ~ 0.11, a player's ~0.1.
        moveControl = new MoveControl(this) {
            @Override
            public void strafe(float forward, float right) {
                super.strafe(forward, right);
                speedModifier = STRAFE_SPEED;
            }
        };
    }

    /**
     * Vanilla's createPath reads the block at the destination, and on the server an unloaded chunk there gets
     * generated on the spot: a Lost Cities chunk froze the server for 2+ seconds. No path into unloaded chunks.
     */
    @Override
    protected net.minecraft.world.entity.ai.navigation.PathNavigation createNavigation(Level level) {
        return new net.minecraft.world.entity.ai.navigation.GroundPathNavigation(this, level) {
            @Override
            public net.minecraft.world.level.pathfinder.Path createPath(net.minecraft.core.BlockPos pos, int accuracy) {
                return level.isLoaded(pos) ? super.createPath(pos, accuracy) : null;
            }
        };
    }

    private static final float STRAFE_SPEED = 0.32f;
    private static final double CHASE_SPEED = 1.1; // ~ a sprinting player

    private static final EntityDataAccessor<Boolean> SLIDING = SynchedEntityData.defineId(Gunman.class, EntityDataSerializers.BOOLEAN);

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(SKIN, "");
        entityData.define(SLIDING, false);
    }

    // ---- Sliding ----

    private static final int SLIDE_LENGTH = 14;
    private static final double SLIDE_SPEED = 0.55, SLIDE_DECAY = 0.94, SLIDE_MIN_SPEED = 0.15; // blocks/tick
    private int slideTicks, slideCooldown;
    private double slideSpeed;
    private Vec3 slideDir = Vec3.ZERO;

    public boolean sliding() { return entityData.get(SLIDING); }

    /** In a fight, while sprinting or just after being hit: drop into a slide the way they're already moving. Low and fast, so harder to hit. */
    private void tickSlide() {
        if (slideTicks > 0) {
            slideSpeed = Math.max(SLIDE_MIN_SPEED, slideSpeed * SLIDE_DECAY);
            // Never stand up into a block: keep going (turning back off a wall) until there's headroom.
            boolean fits = level().noCollision(this, super.getDimensions(Pose.STANDING).makeBoundingBox(position()).deflate(1.0E-6));
            if (--slideTicks > 0 && !horizontalCollision) return;
            if (fits) stopSlide();
            else {
                if (horizontalCollision) slideDir = slideDir.reverse();
                slideTicks = 2;
            }
            return;
        }
        if (--slideCooldown > 0 || getTarget() == null || !onGround() || isInWater() || level().getGameTime() < stunnedUntil) return;
        boolean hit = hurtTime > 0;
        if (!hit && !isSprinting() || random.nextFloat() >= (hit ? 0.12f : 0.06f)) return;
        var dest = getNavigation().isInProgress() ? getNavigation().getTargetPos() : null;
        if (dest != null && dest.distToCenterSqr(position()) < 49) return; // would overshoot where they're going
        Vec3 v = new Vec3(getDeltaMovement().x, 0, getDeltaMovement().z);
        if (v.length() < 0.05) return;
        slideDir = v.normalize();
        slideSpeed = SLIDE_SPEED;
        slideTicks = SLIDE_LENGTH;
        entityData.set(SLIDING, true);
    }

    private void stopSlide() {
        slideTicks = 0;
        slideCooldown = 40 + random.nextInt(60);
        entityData.set(SLIDING, false);
    }

    @Override
    public void travel(Vec3 input) {
        if (slideTicks > 0) {
            setDeltaMovement(slideDir.x * slideSpeed, getDeltaMovement().y, slideDir.z * slideSpeed);
            float yaw = (float) (Mth.atan2(slideDir.z, slideDir.x) * Mth.RAD_TO_DEG) - 90f;
            setYRot(yaw);
            setYBodyRot(yaw);
            input = Vec3.ZERO;
        }
        super.travel(input);
    }

    @Override
    protected void jumpFromGround() {
        if (slideTicks == 0) super.jumpFromGround();
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (SLIDING.equals(key)) refreshDimensions();
    }

    public String skin() { return entityData.get(SKIN); }

    // From the type, because registerGoals() runs inside the super constructor.
    public boolean bandit() { return getType() == Deadzone.BANDIT.get(); }

    static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 60) // the real value is set on spawn (enemyHealth).add(Attributes.MOVEMENT_SPEED, 0.34)
                .add(Attributes.FOLLOW_RANGE, 40); // armor comes from the gear they spawn in
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new CombatGoal());
        goalSelector.addGoal(6, new RoamGoal());
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8f) {
            @Override
            public boolean canUse() { // otherwise they'd turn to face a hidden player 8 blocks away and spot them
                return super.canUse() && !(lookAt instanceof Player p && hiddenFrom(p));
            }
        });
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        // Vanilla drops an unseen target after 3s; CombatGoal's own memory decides when they give up (MEMORY_TICKS).
        targetSelector.addGoal(1, new HurtByTargetGoal(this).setUnseenMemoryTicks(MEMORY_TICKS + 40));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, false, this::isEnemy).setUnseenMemoryTicks(MEMORY_TICKS + 40));
    }

    private boolean isEnemy(LivingEntity e) {
        // In a battle royale match they're all after you: their fights with each other happen off-screen in the kill feed.
        if (e instanceof Hologram h) return h.fools(this);
        return e instanceof Player p ? !hiddenFrom(p) && noticed(p) : e instanceof Gunman g && g.bandit() != bandit() && !Zone.active(level());
    }

    /**
     * Spotting someone in clear view (the target goal already checks line of sight): anyone inside the 120° field
     * of view, or behind them if they can hear you: 14 blocks running, bhopping or landing, 6 walking, 2 standing still.
     * A gunshot gives you away from any side.
     */
    private boolean noticed(Player p) {
        if (Stealth.revealed(p)) return true;
        Vec3 to = new Vec3(p.getX() - getX(), 0, p.getZ() - getZ());
        double d = to.length();
        double speed = Math.hypot(p.getX() - p.xo, p.getZ() - p.zo);
        double hearing = (speed > 0.25 || !p.onGround() ? 14 : speed > 0.05 ? 6 : 2) * Abilities.noise(p);
        if (Abilities.cloaked(p)) return d < hearing; // Cloak: only heard, never seen
        return d < 0.01 || Vec3.directionFromRotation(0, getYHeadRot()).dot(to.scale(1 / d)) >= VIEW_CONE_COS || d < hearing;
    }

    // ---- Memory ----

    /** How long they keep hunting someone they can't see, from the last sighting or tip-off. */
    static final int MEMORY_TICKS = 160;
    /** Where they last saw (or heard) their target, which way it was going, and when. Null until the first sighting. */
    private Vec3 lastSeen, lastVel = Vec3.ZERO;
    private long lastSeenAt;
    private LivingEntity memOf; // whose position lastSeen is

    private String gunType;

    private String gunType() {
        if (gunType == null) gunType = Tacz.type(getMainHandItem());
        return gunType;
    }

    private void remember(Vec3 pos, Vec3 vel) {
        lastSeen = pos;
        lastVel = vel;
        lastSeenAt = level().getGameTime();
    }

    /** Heard a gunshot, or a teammate called out a position: hunt that target there, unless already fighting someone else or seeing it firsthand. */
    void tipOff(LivingEntity target, Vec3 pos) {
        if (downed() || getTarget() != null && getTarget() != target) return;
        if (target instanceof Player p && Abilities.unseen(this, p)) return;
        if (target instanceof Gunman g && !canAttack(g)) return;
        if (getTarget() == target && lastSeen != null && level().getGameTime() - lastSeenAt < 10) return; // own eyes are better
        setTarget(target);
        memOf = target;
        remember(pos, Vec3.ZERO);
    }

    /** Teammates within this many blocks get told where you are. */
    private static final double CALLOUT_RANGE = 32;

    private void callOut(LivingEntity target) {
        for (Gunman g : level().getEntitiesOfClass(Gunman.class, getBoundingBox().inflate(CALLOUT_RANGE),
                g -> g != this && g.bandit() == bandit() && !g.downed())) g.tipOff(target, lastSeen);
    }

    // ---- Lure (Abilities: Ghost Step, Decoy) ----

    private static final int LURE_TICKS = 240;
    private Vec3 lure;
    private long lureUntil;

    /** Drop whatever they were doing and go and look, unless they have a target in plain view. */
    void lure(Vec3 at) {
        if (downed() || getTarget() != null && getSensing().hasLineOfSight(getTarget())) return;
        lure = at;
        lureUntil = level().getGameTime() + LURE_TICKS;
        setTarget(null);
        getNavigation().moveTo(at.x, at.y, at.z, CHASE_SPEED);
    }

    // ---- Stealth ----

    private static final double VIEW_CONE_COS = Math.cos(Math.toRadians(60)); // 120° field of view

    /**
     * Vanilla's check, but through glass, panes and iron bars (VISUAL: their visual shape is empty). Bullets break
     * glass, so it's no hiding spot, and they see you through a window like you see them. Leaves and fences still block.
     */
    @Override
    public boolean hasLineOfSight(net.minecraft.world.entity.Entity e) {
        if (e.level() != level() || level().getGameTime() < blindUntil) return false;
        Vec3 from = new Vec3(getX(), getEyeY(), getZ()), to = new Vec3(e.getX(), e.getEyeY(), e.getZ());
        return to.distanceTo(from) <= 128 && level().clip(new net.minecraft.world.level.ClipContext(from, to,
                net.minecraft.world.level.ClipContext.Block.VISUAL, net.minecraft.world.level.ClipContext.Fluid.NONE, this))
                .getType() == net.minecraft.world.phys.HitResult.Type.MISS;
    }

    /**
     * Crawling (TaCZ's crawl key, or Body Health System's forced crawl, both the swimming pose on land): never seen.
     * Crouching: only seen inside this soldier's field of view with a clear line of sight.
     * Firing a gun or starting an extraction gives you away for a while either way (Stealth.reveal).
     */
    boolean hiddenFrom(Player p) {
        if (Abilities.unseen(this, p)) return true;
        if (Stealth.revealed(p)) return false;
        if (p.hasPose(Pose.SWIMMING) && !p.isInWater()) return true;
        if (!p.isCrouching()) return false;
        Vec3 look = Vec3.directionFromRotation(0, getYHeadRot());
        Vec3 to = new Vec3(p.getX() - getX(), 0, p.getZ() - getZ()).normalize();
        return look.dot(to) < VIEW_CONE_COS || !getSensing().hasLineOfSight(p);
    }

    // ---- Downed ----

    private static final float DOWNED_HEALTH = 0.2f; // of max health
    private int downedTicks; // > 0 while downed, counting down to bleeding out
    private boolean knocked; // downed once already: the next 0 HP is a real death
    private java.util.UUID downedBy;
    private DamageSource lastHit;

    boolean downed() { return downedTicks > 0; }

    /** The zone kills outright: no knockdown (and no second bar of health to burn through) for anyone caught outside it. */
    void noKnockdown() { knocked = true; }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        lastHit = source; // setHealth below has no source of its own
        if (source.getEntity() instanceof net.minecraft.world.entity.player.Player) amount *= Cards.npcIn(this);
        boolean hurt = super.hurt(source, amount);
        if (hurt) flinch = true; // CombatGoal reacts: break the strafe rhythm, duck out of a peek
        return hurt;
    }

    private boolean flinch;

    /** Flank angle in radians, from the entity id so a patrol (spawned together, consecutive ids) fans out: 0, ±35°, ±63°. */
    private float flank() {
        int k = getId() % 5;
        return k == 0 ? 0 : (k % 2 == 0 ? -1 : 1) * (k <= 2 ? 0.6f : 1.1f);
    }

    /** Lethal damage ends in setHealth(<= 0). The first time, go down instead: TaCZ only fires its kill event (RR, medals, kill sound) on a real death. */
    @Override
    public void setHealth(float health) {
        if (health <= 0 && !knocked && lastHit != null && !level().isClientSide && Config.DOWNED_SECONDS.get() > 0
                && !lastHit.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) { // /kill and the void still kill
            knocked = true;
            stopSlide();
            downedTicks = Config.DOWNED_SECONDS.get() * 20;
            downedBy = lastHit.getEntity() instanceof net.minecraft.server.level.ServerPlayer p ? p.getUUID() : null;
            health = getMaxHealth() * DOWNED_HEALTH;
            setPose(Pose.SWIMMING);
            setTarget(null);
            setAggressive(false);
            setSprinting(false);
            getNavigation().stop();
            knockedAt = level().getGameTime();
            // Gun knocks get their feedback from TaCZ's hit event, which knows the headshot; melee (knife) knocks get it here.
            if (lastHit.getDirectEntity() instanceof net.minecraft.server.level.ServerPlayer p) HitFeedback.Server.onKnock(p, false);
        }
        super.setHealth(health);
    }

    private long knockedAt = -1;

    /** Downed by the hit being handled right now. */
    boolean knockedNow() { return knockedAt == level().getGameTime(); }

    /** The box TaCZ bullets test against (TaczHitboxMixin): bigger than the real one, see enemyHitboxGrow. */
    public static net.minecraft.world.phys.AABB bulletBox(net.minecraft.world.entity.Entity target, net.minecraft.world.phys.AABB box) {
        if (!(target instanceof Gunman) || !Config.SPEC.isLoaded()) return box;
        double g = Config.ENEMY_HITBOX_GROW.get();
        return g <= 0 ? box : new net.minecraft.world.phys.AABB(box.minX - g, box.minY, box.minZ - g, box.maxX + g, box.maxY + g / 2, box.maxZ + g);
    }

    /** Downed enemies have no armor left: the finishing shots go straight through. */
    @Override
    public int getArmorValue() { return downed() ? 0 : super.getArmorValue(); }

    @Override
    public net.minecraft.world.entity.EntityDimensions getDimensions(Pose pose) {
        if (pose == Pose.SWIMMING) return net.minecraft.world.entity.EntityDimensions.scalable(0.6f, 0.6f);
        return sliding() ? net.minecraft.world.entity.EntityDimensions.scalable(0.6f, 1.0f) : super.getDimensions(pose);
    }

    private void tickDowned() {
        setTarget(null);
        getNavigation().stop();
        if (!hasPose(Pose.SWIMMING)) setPose(Pose.SWIMMING);
        if (--downedTicks > 0) return;
        // Bled out: the kill goes to whoever downed them, with everything a gun kill would have paid.
        var p = downedBy == null ? null : getServer().getPlayerList().getPlayer(downedBy);
        hurt(p != null ? damageSources().playerAttack(p) : damageSources().generic(), Float.MAX_VALUE);
        if (p != null && isDeadOrDying()) {
            HitFeedback.Server.onKill(p, false);
            Ranks.onGunKill(p, this, false);
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (downed()) tickDowned();
        else {
            tickSlide();
            if (tickCount % 20 == 0) Cards.npcRegen(this);
        }
        if (getTarget() instanceof Hologram h && !h.fools(this)) setTarget(null);
        if (boss) {
            bar().setProgress(getHealth() / getMaxHealth());
            bar().setName(getDisplayName());
        }
        if (rank < 0) { // first tick, or an enemy saved before ranks: pick a rank and a gamertag to go with it
            rank = matchRank();
            setCustomName(Ranks.withBadge(net.minecraft.network.chat.Component.literal(GamerTags.random(random)), rank)); // shows when you aim at them
        }
        // Drop a target that went hidden, however it was picked up (target goals, patrols, gunshot alerts).
        if (tickCount % 10 == 0 && getTarget() instanceof Player p && hiddenFrom(p)) setTarget(null);
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        // Never their own side, nobody else's during a match.
        if (target instanceof Gunman g && (g.bandit() == bandit() || Zone.active(level()))) return false;
        return super.canAttack(target);
    }

    // ---- Spawning and gear ----

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
                                        SpawnGroupData data, CompoundTag tag) {
        List<Tacz.Gun> pool = Tacz.guns(bandit() ? BANDIT_TYPES : SOLDIER_TYPES);
        if (pool.isEmpty()) pool = List.of(bandit() ? BANDIT_GUNS : SOLDIER_GUNS);
        Tacz.Gun gun = pool.get(random.nextInt(pool.size()));
        setItemSlot(EquipmentSlot.MAINHAND, Tacz.gun(gun.id(), gun.fireMode(), gun.mag()));
        setDropChance(EquipmentSlot.MAINHAND, bandit() ? 0.25f : 0.1f);

        List<? extends String> skins = (bandit() ? Config.BANDIT_SKINS : Config.SOLDIER_SKINS).get();
        if (!skins.isEmpty()) entityData.set(SKIN, skins.get(random.nextInt(skins.size())));

        // Armor is the difference between the factions: soldiers in a full matching set, bandits in scraps.
        if (!wearArmor()) { // nothing configured is installed: plain diamond
            dress(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE), -1);
            dress(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS), -1);
            dress(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS), -1);
            if (!bandit()) dress(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET), -1);
        }
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(Config.ENEMY_HEALTH.get());
        Cards.dealNpc(this, 1);
        setHealth(getMaxHealth());
        return super.finalizeSpawn(level, difficulty, reason, data, tag);
    }

    private static final EquipmentSlot[] ARMOR_SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    /** Puts on gear from the configured sets. False if nothing could be equipped (no sets, or their mod isn't installed). */
    private boolean wearArmor() {
        List<? extends String> sets = (bandit() ? Config.BANDIT_ARMOR : Config.SOLDIER_ARMOR).get();
        if (sets.isEmpty()) return false;
        String[] picked = sets.get(random.nextInt(sets.size())).trim().split("\\s+");
        boolean any = false;
        for (int i = 0; i < ARMOR_SLOTS.length; i++) {
            String id = picked.length > i ? picked[i] : "-";
            if (bandit()) { // mismatched: every slot from its own random set, some left empty
                if (random.nextDouble() >= Config.BANDIT_ARMOR_SLOT_CHANCE.get()) continue;
                String[] other = sets.get(random.nextInt(sets.size())).trim().split("\\s+");
                id = other.length > i ? other[i] : "-";
            }
            ResourceLocation key = id.equals("-") ? null : ResourceLocation.tryParse(id);
            Item item = key == null ? null : BuiltInRegistries.ITEM.get(key);
            if (item == null || item == Items.AIR) continue;
            dress(ARMOR_SLOTS[i], new ItemStack(item), -1);
            any = true;
        }
        return any;
    }

    private void dress(EquipmentSlot slot, ItemStack stack, int color) {
        if (color >= 0) stack.getOrCreateTagElement("display").putInt("color", color);
        setItemSlot(slot, stack);
        setDropChance(slot, color >= 0 ? 0f : Config.ARMOR_DROP_CHANCE.get().floatValue()); // dyed fallback leather never drops
    }

    /** Tiered loot box on top of the normal equipment drops (the Forge build does this from LivingDropsEvent). Bosses drop their own box. */
    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean hitByPlayer) {
        super.dropCustomDeathLoot(source, looting, hitByPlayer);
        if (boss && level() instanceof net.minecraft.server.level.ServerLevel lvl && source.getEntity() instanceof Player)
            GameEvents.placeBox(lvl, getX(), getY() + 0.2, getZ(), GameEvents.Tier.LEGENDARY,
                    GameEvents.rollLoot(lvl, GameEvents.Tier.LEGENDARY, 3, GameEvents.Tier.EPIC.table, GameEvents.Tier.EPIC.table), false);
        else GameEvents.dropLootBox(this, source);
        if (source.getEntity() instanceof net.minecraft.server.level.ServerPlayer p)
            Bank.reward(p, (boss ? Config.BOSS_BOUNTY : bandit() ? Config.BANDIT_BOUNTY : Config.SOLDIER_BOUNTY).get(), net.minecraft.network.chat.Component.translatable("deadzone.bank.bounty", getName()));
    }

    // ---- Bosses ----

    private boolean boss;
    private net.minecraft.server.level.ServerBossEvent bossBar;

    boolean boss() { return boss; }

    /** Netherite rank, 5x health, a red name and a boss bar for anyone near. Call on the tick it spawns. */
    void makeBoss() {
        boss = true;
        rank = Ranks.TOP;
        setCustomName(bossName(GamerTags.random(random)));
        float health = 5 * Config.ENEMY_HEALTH.get();
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        Cards.dealNpc(this, 2);
        setHealth(getMaxHealth());
        setPersistenceRequired();
        setDropChance(EquipmentSlot.MAINHAND, 1f);
    }

    private static net.minecraft.network.chat.MutableComponent bossName(String tag) {
        return net.minecraft.network.chat.Component.literal("[Boss] ").withStyle(net.minecraft.ChatFormatting.DARK_RED, net.minecraft.ChatFormatting.BOLD)
                .append(Ranks.withBadge(net.minecraft.network.chat.Component.literal(tag).withStyle(net.minecraft.ChatFormatting.RESET), Ranks.TOP));
    }

    private net.minecraft.server.level.ServerBossEvent bar() {
        if (bossBar == null) bossBar = new net.minecraft.server.level.ServerBossEvent(getDisplayName(),
                net.minecraft.world.BossEvent.BossBarColor.RED, net.minecraft.world.BossEvent.BossBarOverlay.NOTCHED_10);
        return bossBar;
    }

    @Override
    public void startSeenByPlayer(net.minecraft.server.level.ServerPlayer p) {
        super.startSeenByPlayer(p);
        if (boss) bar().addPlayer(p);
    }

    @Override
    public void stopSeenByPlayer(net.minecraft.server.level.ServerPlayer p) {
        super.stopSeenByPlayer(p);
        if (bossBar != null) bossBar.removePlayer(p);
    }

    @Override
    public void remove(RemovalReason reason) {
        super.remove(reason);
        if (bossBar != null) bossBar.removeAllPlayers();
    }

    // Roaming enemies despawn far from players like any monster; cache guards are persistent (RuinFeature).
    @Override
    protected boolean shouldDespawnInPeaceful() { return true; }

    /** Rank tier (Ranks: 0 = Copper 1 ... 18 = Netherite), -1 until picked. Scales skill from x0.6 at Copper 1 to x1.56 at Netherite. */
    private int rank = -1;

    int rank() { return rank; }

    float rankSkill() { return 0.6f + 0.96f * Math.max(0, rank) / Ranks.TOP; }

    /** Matchmaking: around the nearest player's rank, from 4 below to 3 above; soldiers one tier higher than bandits. */
    private int matchRank() {
        Player near = level().getNearestPlayer(this, 256);
        int base = near instanceof net.minecraft.server.level.ServerPlayer sp ? Ranks.tier(sp) : 6;
        return Math.max(0, Math.min(Ranks.TOP, base + random.nextInt(8) - 4 + (bandit() ? 0 : 1)));
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("Skin", skin());
        tag.putInt("Rank", rank);
        tag.putBoolean("Boss", boss);
        tag.putInt("Downed", downedTicks);
        tag.putBoolean("Knocked", knocked);
        if (downedBy != null) tag.putUUID("DownedBy", downedBy);
        tag.putIntArray("Cards", cards.stream().mapToInt(Enum::ordinal).toArray());
    }

    /** Passive cards this enemy rolled (Cards). Health and armor ones are already in its attributes. */
    final java.util.List<Cards.Card> cards = new java.util.ArrayList<>();

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(SKIN, tag.getString("Skin"));
        rank = tag.contains("Rank") ? tag.getInt("Rank") : -1;
        boss = tag.getBoolean("Boss");
        downedTicks = tag.getInt("Downed");
        knocked = tag.getBoolean("Knocked");
        downedBy = tag.hasUUID("DownedBy") ? tag.getUUID("DownedBy") : null;
        cards.clear();
        for (int i : tag.getIntArray("Cards")) if (i >= 0 && i < Cards.Card.values().length) cards.add(Cards.Card.values()[i]);
        if (downed()) setPose(Pose.SWIMMING);
    }

    /** Concussion hit: no shooting for this many ticks. */
    private long stunnedUntil;

    void stun(int ticks) { stunnedUntil = level().getGameTime() + ticks; }

    /** Flashbang: can't see anything (they still hear and remember) until this game time. */
    private long blindUntil;
    /** Panic Round: running away from panicFrom instead of fighting until this game time. */
    private long panicUntil;
    private Vec3 panicFrom = Vec3.ZERO;

    void blind(int ticks) { blindUntil = level().getGameTime() + ticks; }

    void panic(int ticks, Vec3 from) {
        panicUntil = level().getGameTime() + ticks;
        panicFrom = from;
    }

    // ---- AI ----

    /**
     * No target: keep moving instead of standing around. Most of the time head for the nearest player's rough area
     * (within 128 blocks, landing within ~12 blocks of them), like hearing the fight; otherwise roam 10-24 blocks.
     * Never hunts a player who's at their base. Stealth still decides whether they actually spot you.
     */
    private class RoamGoal extends Goal {
        private static final double HUNT_RANGE = 128, HUNT_CHANCE = 0.6;
        private int wait;

        RoamGoal() { setFlags(EnumSet.of(Flag.MOVE)); }

        @Override
        public boolean canUse() {
            if (getTarget() != null || isPassenger() || downed()) return false;
            if (lure != null) { // heading for a false flare; long ways take several paths
                if (level().getGameTime() < lureUntil && distanceToSqr(lure) > 16 && getNavigation().moveTo(lure.x, lure.y, lure.z, CHASE_SPEED)) return true;
                lure = null;
            }
            if (--wait > 0) return false;
            wait = 20;
            Vec3 dest = null;
            var border = level().getWorldBorder();
            if (Zone.active(level())) { // battle royale: stay ahead of the zone, like a player would
                double r = border.getLerpTarget() / 2, dx = getX() - border.getCenterX(), dz = getZ() - border.getCenterZ();
                if (dx * dx + dz * dz > r * r * 0.6) {
                    double a = random.nextDouble() * Math.PI * 2, d = random.nextDouble() * r * 0.5;
                    dest = new Vec3(border.getCenterX() + Math.cos(a) * d, getY(), border.getCenterZ() + Math.sin(a) * d);
                    Vec3 to = dest.subtract(position());
                    double len = to.horizontalDistance();
                    if (len > 32) dest = position().add(to.scale(32 / len)); // a leg at a time: the far end is often in chunks nobody has loaded
                    return getNavigation().moveTo(dest.x, dest.y, dest.z, 1.0);
                }
            }
            Player near = level().getNearestPlayer(Gunman.this, HUNT_RANGE);
            boolean huntable = near instanceof net.minecraft.server.level.ServerPlayer sp && !sp.isCreative() && !sp.isSpectator()
                    && !Extraction.inSafeZone(sp, sp.blockPosition());
            if (huntable && !isPersistenceRequired() && random.nextDouble() < HUNT_CHANCE) // cache guards stay home
                dest = near.position().add(random.nextGaussian() * 12, 0, random.nextGaussian() * 12);
            if (dest == null) dest = net.minecraft.world.entity.ai.util.DefaultRandomPos.getPos(Gunman.this, 24, 7);
            return dest != null && getNavigation().moveTo(dest.x, dest.y, dest.z, 1.0);
        }

        @Override
        public boolean canContinueToUse() { return getTarget() == null && !downed() && !getNavigation().isDone(); }

        @Override
        public void stop() {
            getNavigation().stop();
            wait = 20 + random.nextInt(60); // a short look around, then off again
        }
    }

    /**
     * Fights like a player instead of standing still:
     * - holds a preferred range, strafing side to side (random direction flips, the odd jump) while shooting
     * - sprints to close in or to chase a target it can't see; backs off while reloading
     * - reacts after a short delay, aims tighter the longer it tracks you, and leads moving targets
     * - sprays up close, bursts at mid range, taps at long range
     * Soldiers are steadier and keep more distance; bandits are sloppier and push closer.
     * - takes cover when hurt, reloading or low: hides behind a block that blocks your view, then peeks back out to
     *   where it last saw you, shoots, and ducks back in; badly hurt with no cover nearby, it runs
     * - patrol members approach at different angles (flank()) and keep circling that way once in a fight
     * - strafes in random directions and lengths, plants to shoot, and changes direction when hit
     */
    private class CombatGoal extends Goal {
        private static final double BULLET_SPEED = 25; // blocks/tick, rough TaCZ rifle speed; only used to lead targets
        private static final int NONE = 0, HIDE = 1, PEEK = 2, RETREAT = 3;
        private int burst, pause, reload, seenTicks, strafeTicks, repath;
        private int strafeSide = 1;
        private float strafeSpeed = 1, strafeFwd;
        private int phase, phaseTicks, phaseLen, cycles, maxCycles, coverCheck;
        private Vec3 cover, peek;
        private int reactTicks, searchTicks;
        private float errYaw, errPitch;
        private Vec3 searchLook = Vec3.ZERO;

        CombatGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP)); }

        @Override
        public boolean canUse() { return Tacz.LOADED && !downed() && getTarget() != null && getTarget().isAlive() && !getMainHandItem().isEmpty(); }

        @Override
        public boolean requiresUpdateEveryTick() { return true; }

        @Override
        public void start() {
            setAggressive(true); // synced to the client, which raises the gun
            Tacz.draw(Gunman.this);
            burst = pause = seenTicks = repath = phase = coverCheck = 0;
            strafeSide = random.nextBoolean() ? 1 : -1;
        }

        @Override
        public void stop() {
            phase = NONE;
            setAggressive(false);
            setSprinting(false);
            getNavigation().stop();
            getMoveControl().strafe(0, 0);
        }

        @Override
        public void tick() {
            LivingEntity target = getTarget();
            if (target == null) return;
            long now = level().getGameTime();
            if (now < panicUntil) { // Panic Round: run from where the shot came from
                Vec3 away = position().subtract(panicFrom).multiply(1, 0, 1).normalize().scale(12);
                setSprinting(true);
                getNavigation().moveTo(getX() + away.x, getY(), getZ() + away.z, CHASE_SPEED);
                return;
            }
            boolean canSee = getSensing().hasLineOfSight(target), hit = flinch;
            flinch = false;
            if (memOf != target) lastSeen = null; // memory is about one target
            if (canSee) {
                if (seenTicks == 0) acquire(target, now);
                boolean fresh = lastSeen == null || now - lastSeenAt > 20;
                memOf = target;
                remember(target.position(), new Vec3(target.getX() - target.xo, 0, target.getZ() - target.zo));
                if (fresh || (now + getId()) % 20 == 0) callOut(target); // new sighting, then once a second
            } else {
                if (lastSeen == null) { // alerted without seeing them (shot at, attacked): they know where it came from
                    memOf = target;
                    remember(target.position(), Vec3.ZERO);
                }
                if (now - lastSeenAt > MEMORY_TICKS) { // lost them: back to roaming
                    setTarget(null);
                    return;
                }
            }
            seenTicks = canSee ? seenTicks + 1 : 0;
            // Where they think the target is. Out of view: where it was heading, carried on for up to a second. No tracking through walls.
            Vec3 at = canSee ? target.position() : lastSeen.add(lastVel.scale(Math.min(now - lastSeenAt, 20)));
            double dist = canSee ? distanceTo(target) : position().distanceTo(at);
            if (canSee) getLookControl().setLookAt(target, 60f, 60f);
            else { // pre-aim where they expect you; once there, look around for you
                if (dist < 3 && --searchTicks <= 0) {
                    searchLook = new Vec3(random.nextGaussian() * 6, 0, random.nextGaussian() * 6);
                    searchTicks = 20 + random.nextInt(20);
                } else if (dist >= 3) searchLook = Vec3.ZERO;
                getLookControl().setLookAt(at.x + searchLook.x, at.y + 1.5, at.z + searchLook.z, 30f, 30f);
            }
            errYaw *= 0.9f; // aim settles onto the target
            errPitch *= 0.9f;
            if (hit) { // getting shot throws their aim off
                errYaw += (float) random.nextGaussian() * baseSpread() * 1.5f;
                errPitch += (float) random.nextGaussian() * baseSpread();
            }
            boolean rush = canSee && "shotgun".equals(gunType()) && dist > far() + 4; // shotguns close the gap at a sprint

            if (phase == NONE || !cover(at, dist, canSee, hit)) {
                if (!canSee || dist > fireRange() || rush) chase(at, dist, canSee);
                else if (!takeCover(target, at, dist)) move(dist, hit);
            }

            // Out of view and half empty: reload now rather than mid-fight.
            if (reload == 0 && !canSee && Tacz.ammo(getMainHandItem()) < 0.5f) reload = 50;
            if (level().getGameTime() < stunnedUntil) return; // Concussion: can't shoot
            if (reload > 0) {
                // ponytail: timed NBT refill instead of TACZ's reload state machine; no reload sound.
                if (--reload == 0) Tacz.refill(getMainHandItem());
                return;
            }
            if (!canSee || dist > fireRange() || seenTicks < reactTicks) return; // reaction time
            if (pause > 0) {
                pause--;
                return;
            }
            // Ticks of trigger time; the gun's own fire rate limits actual shots.
            if (burst == 0) burst = dist < 12 ? 20 + random.nextInt(16) : dist < 24 ? 8 + random.nextInt(8) : 3 + random.nextInt(4);
            fireAt(target, dist);
            if (--burst == 0) pause = Math.round((dist < 12 ? 5 + random.nextInt(8) : 10 + random.nextInt(12)) / skill());
        }

        private double fireRange() { return bandit() ? 30 : 38; }

        /**
         * First sight after losing them. Reaction is slower towards the edge of their view (up to x2 at the edge or
         * behind), and halved if they lost you under 2s ago (behind cover, a peek): they were expecting you.
         * A fresh sighting also starts their aim off to one side, which then settles (errYaw/errPitch decay).
         */
        private void acquire(LivingEntity target, long now) {
            Vec3 to = target.getEyePosition().subtract(getEyePosition()).normalize();
            double dot = Vec3.directionFromRotation(getXRot(), getYHeadRot()).dot(to);
            float edge = (float) Mth.clamp((1 - dot) / (1 - VIEW_CONE_COS), 0, 1);
            boolean expected = memOf == target && lastSeen != null && now - lastSeenAt < 40;
            reactTicks = Math.round((bandit() ? 12 : 7) / skill() * (expected ? 0.5f : 1 + edge));
            if (!expected) {
                double a = random.nextDouble() * Math.PI * 2, s = baseSpread() * 2.5;
                errYaw = (float) (Math.cos(a) * s);
                errPitch = (float) (Math.sin(a) * s * 0.6);
            }
        }

        /** Degrees of aim error for this faction and skill, before movement. */
        private float baseSpread() { return (bandit() ? 3.5f : 2.2f) / skill(); }

        /** Preferred range by gun: shotguns push in, snipers and DMRs hang back, rifles use the faction's band. */
        private double near() {
            return switch (gunType()) {
                case "shotgun" -> 3;
                case "smg", "pistol" -> 5;
                case "dmr" -> 16;
                case "sniper" -> 22;
                default -> bandit() ? 6 : 10;
            };
        }

        private double far() {
            return Math.min(fireRange() - 4, switch (gunType()) {
                case "shotgun" -> 9;
                case "smg", "pistol" -> 14;
                case "dmr" -> 28;
                case "sniper" -> 34;
                case "mg" -> 24;
                default -> bandit() ? 16 : 22;
            });
        }

        /** Chance per grounded tick to hop: 15% at Copper 1 up to 55% at Netherite, so high ranks chain hops. */
        private float hopChance() { return 0.15f + 0.4f * Math.max(0, rank) / Ranks.TOP; }

        /** enemySkill times the rank's multiplier. 1 = the original tuning; lower means slower reactions, wider spread, longer pauses between bursts. */
        private float skill() { return Config.ENEMY_SKILL.get().floatValue() * rankSkill(); }

        /** Heads for where they think the target is (at). Arrived and still nothing in view: stand and look around. */
        private void chase(Vec3 at, double dist, boolean canSee) {
            getMoveControl().strafe(0, 0);
            if (!canSee && dist < 2) {
                getNavigation().stop();
                setSprinting(false);
                return;
            }
            setSprinting(true); // sprint-jumps get the vanilla sprint boost: that's the bunny hop
            if (onGround() && getNavigation().isInProgress() && !isInWater() && random.nextFloat() < hopChance()) getJumpControl().jump();
            if (--repath <= 0) { // pathfinding every tick is wasteful; every half second is plenty
                repath = 10;
                // Flankers head for a point beside the target instead of straight at it. Recomputed from where they
                // are now, so the approach curves round; close in, or with no path there, they go straight.
                float f = flank();
                double ax = getX() - at.x, az = getZ() - at.z, len = Math.sqrt(ax * ax + az * az);
                if (f != 0 && dist > 12 && len > 0.1) {
                    double c = Math.cos(f), s = Math.sin(f), r = Math.max(10, dist * 0.7) / len;
                    if (getNavigation().moveTo(at.x + (ax * c - az * s) * r, at.y, at.z + (ax * s + az * c) * r, CHASE_SPEED)) return;
                }
                getNavigation().moveTo(at.x, at.y, at.z, CHASE_SPEED);
            }
        }

        /** In sight: strafe, and step in or out to stay in the preferred band. */
        private void move(double dist, boolean hit) {
            getNavigation().stop();
            repath = 0;
            double near = near(), far = far();
            if (--strafeTicks <= 0 || horizontalCollision || hit) pickStrafe(hit || horizontalCollision);
            float forward = reload > 0 ? -0.7f : dist > far ? 0.7f : dist < near ? -0.6f : strafeFwd;
            float side = strafeSide, len = Mth.sqrt(forward * forward + side * side);
            if (len < 0.05f) getMoveControl().strafe(0, 0);
            else getMoveControl().strafe(forward / len * strafeSpeed, side / len * strafeSpeed);
            setSprinting(false);
            if (onGround() && strafeSide != 0 && random.nextFloat() < hopChance() * 0.35f) getJumpControl().jump(); // strafe hops mid-fight
        }

        /**
         * Next strafe: no fixed left-right rhythm. Sometimes the same way again, sometimes planted to shoot,
         * at a random speed, drifting in or out a little. Flankers lean towards their flank side, so they circle.
         * Higher ranks throw in more short jiggle strafes. Flip = hit or ran into a wall: go the other way now.
         */
        private void pickStrafe(boolean flip) {
            int bias = (int) Math.signum(flank());
            if (flip) strafeSide = strafeSide == 0 ? (random.nextBoolean() ? 1 : -1) : -strafeSide;
            else if (random.nextFloat() < 0.15f) strafeSide = 0;
            else if (bias != 0 && random.nextFloat() < 0.6f) strafeSide = bias;
            else strafeSide = random.nextBoolean() ? 1 : -1;
            float jiggle = 0.1f + 0.3f * Math.max(0, rank) / Ranks.TOP;
            strafeTicks = strafeSide == 0 ? 6 + random.nextInt(10)
                    : random.nextFloat() < jiggle ? 3 + random.nextInt(5) : 8 + random.nextInt(bandit() ? 30 : 22);
            strafeSpeed = 0.55f + random.nextFloat() * 0.45f;
            strafeFwd = (random.nextFloat() - 0.5f) * 0.8f;
        }

        // ---- Cover ----

        /** Every half second in a fight: maybe go to cover. Hurt, reloading or low health make it likely; soldiers use cover more than bandits; higher ranks more than lower. */
        private boolean takeCover(LivingEntity target, Vec3 at, double dist) {
            if (--coverCheck > 0 || dist < 6) return false;
            coverCheck = 10;
            boolean hurt = tickCount - getLastHurtByMobTimestamp() < 40, low = getHealth() < getMaxHealth() * 0.5f;
            // Suppressed: you're shooting and aiming within 5° of them, hit or not.
            boolean suppressed = target instanceof Player p && Stealth.shotWithin(p, 10)
                    && p.getViewVector(1).dot(getEyePosition().subtract(p.getEyePosition()).normalize()) > 0.996;
            float want = ((hurt ? 0.6f : 0) + (suppressed ? 0.5f : 0) + (reload > 0 ? 0.5f : 0)
                    + (Tacz.ammo(getMainHandItem()) < 0.25f ? 0.3f : 0) + (low ? 0.3f : 0) + (bandit() ? 0.03f : 0.08f))
                    * (0.6f + 0.4f * Math.max(0, rank) / Ranks.TOP) * (bandit() ? 0.7f : 1f) * ("shotgun".equals(gunType()) ? 0.5f : 1f);
            if (random.nextFloat() >= want) return false;
            Vec3 c = findCover(at, low ? 10 : 6);
            if (c == null) {
                if (low && hurt) { // nothing to hide behind: break line of sight by running
                    Vec3 away = net.minecraft.world.entity.ai.util.DefaultRandomPos.getPosAway(Gunman.this, 14, 7, at);
                    if (away != null && getNavigation().moveTo(away.x, away.y, away.z, CHASE_SPEED)) {
                        enter(RETREAT, 60);
                        setSprinting(true);
                        return true;
                    }
                }
                coverCheck = 40; // nothing around here; don't search every half second
                return false;
            }
            cover = c;
            peek = position();
            cycles = 0;
            maxCycles = 2 + random.nextInt(3);
            goTo(cover, HIDE);
            return true;
        }

        /** Runs the cover phases. False when the cover is over: back to normal fighting this tick. */
        private boolean cover(Vec3 at, double dist, boolean canSee, boolean hit) {
            phaseTicks++;
            if (dist < 5 || dist > fireRange() + 8) return leave(20); // rushed, or they got away: fight in the open
            switch (phase) {
                case HIDE -> {
                    double d = distanceToSqr(cover);
                    boolean there = d < 0.6 || getNavigation().isDone() && d < 2.5;
                    if (!there) return !getNavigation().isDone() && phaseTicks < 80 || leave(20); // stuck or no path
                    getNavigation().stop();
                    getMoveControl().strafe(0, 0);
                    setSprinting(false);
                    if (phaseTicks % 10 == 0 && !hidden(at.add(0, 1.62, 0), cover)) return leave(20); // they moved: this cover is useless now
                    if (phaseTicks < phaseLen || reload > 0) return true;
                    if (++cycles > maxCycles) return leave(60);
                    goTo(peek, PEEK);
                    return true;
                }
                case PEEK -> {
                    if (hit && canSee) { // took a hit while out: straight back in
                        goTo(cover, HIDE);
                        return true;
                    }
                    if (!canSee) {
                        if (getNavigation().isDone()) return leave(20); // back at the spot and still can't see them
                        phaseTicks = 0; // peek time counts from when they're in view
                        return true;
                    }
                    getNavigation().stop();
                    getMoveControl().strafe(0, 0); // stand and shoot: steadier than strafing
                    if (phaseTicks >= phaseLen) goTo(cover, HIDE);
                    return true;
                }
                default -> { // RETREAT
                    return phaseTicks < phaseLen && !getNavigation().isDone() || leave(60);
                }
            }
        }

        private void goTo(Vec3 pos, int next) {
            getNavigation().moveTo(pos.x, pos.y, pos.z, next == HIDE ? CHASE_SPEED : 1.0);
            setSprinting(next == HIDE);
            getMoveControl().strafe(0, 0);
            // Hide 1-2.5s (longer when low); peek 1.2-2.5s once in view, enough to get past the reaction time and fire a burst.
            enter(next, next == HIDE ? 20 + random.nextInt(30) + (getHealth() < getMaxHealth() * 0.5f ? 30 : 0) : 25 + random.nextInt(25));
        }

        private void enter(int next, int len) {
            phase = next;
            phaseTicks = 0;
            phaseLen = len;
        }

        private boolean leave(int cooldown) {
            phase = NONE;
            coverCheck = cooldown;
            getNavigation().stop();
            return false;
        }

        /**
         * A spot 2+ blocks from here, within radius, standable and reachable, where blocks hide both head and chest
         * from the target. Closest wins; spots much closer to the target cost extra.
         * ponytail: 24 random samples per search, not a full scan; good enough in terrain with trees and walls.
         */
        private Vec3 findCover(Vec3 at, int radius) {
            Vec3 eye = at.add(0, 1.62, 0);
            double myDist = distanceToSqr(at);
            Vec3 best = null;
            double bestScore = Double.MAX_VALUE;
            for (int i = 0; i < 24; i++) {
                net.minecraft.core.BlockPos p = blockPosition().offset(random.nextInt(radius * 2 + 1) - radius, random.nextInt(5) - 2, random.nextInt(radius * 2 + 1) - radius);
                for (int k = 0; k < 3 && open(p.below()); k++) p = p.below(); // drop to the ground
                if (!open(p) || !open(p.above()) || open(p.below()) || !level().getFluidState(p).isEmpty()) continue;
                Vec3 c = Vec3.atBottomCenterOf(p);
                double d = distanceToSqr(c), toTarget = c.distanceToSqr(at);
                if (d < 4 || toTarget < 36 || !hidden(eye, c)) continue;
                double score = d + Math.max(0, myDist - toTarget) * 0.5;
                if (score < bestScore) {
                    best = c;
                    bestScore = score;
                }
            }
            if (best == null) return null;
            var path = getNavigation().createPath(net.minecraft.core.BlockPos.containing(best), 0);
            return path != null && path.canReach() ? best : null;
        }

        private boolean open(net.minecraft.core.BlockPos p) { return level().getBlockState(p).getCollisionShape(level(), p).isEmpty(); }

        /** Blocks between the eye and both the head and the chest of someone standing at feet. */
        private boolean hidden(Vec3 eye, Vec3 feet) { return blocked(eye, feet.add(0, 1.5, 0)) && blocked(eye, feet.add(0, 0.9, 0)); }

        private boolean blocked(Vec3 from, Vec3 to) {
            return level().clip(new net.minecraft.world.level.ClipContext(from, to, net.minecraft.world.level.ClipContext.Block.VISUAL,
                    net.minecraft.world.level.ClipContext.Fluid.NONE, Gunman.this)).getType() != net.minecraft.world.phys.HitResult.Type.MISS;
        }

        private void fireAt(LivingEntity target, double dist) {
            // Lead: where the target will be when the bullet gets there, from how it moved this tick.
            double t = dist / BULLET_SPEED;
            double dx = target.getX() + (target.getX() - target.xo) * t - getX();
            double dz = target.getZ() + (target.getZ() - target.zo) * t - getZ();
            double dy = target.getY(0.65) + (target.getY() - target.yo) * t - getEyeY();
            // Per-shot shake on top of an aim error that starts off to one side on a fresh sighting and settles (see acquire).
            // Moving or jumping throws their aim off like it kicks a player's camera.
            float spread = baseSpread() * 0.8f * MoveSpread.npcRecoil(Gunman.this);
            float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90f + errYaw + (float) random.nextGaussian() * spread;
            float pitch = (float) -(Mth.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * Mth.RAD_TO_DEG) + errPitch + (float) random.nextGaussian() * spread;
            switch (Tacz.shoot(Gunman.this, pitch, yaw)) {
                case "NO_AMMO" -> reload = 50;
                case "NEED_BOLT" -> Tacz.bolt(Gunman.this);
                case "NOT_DRAW" -> Tacz.draw(Gunman.this);
                default -> {
                }
            }
        }
    }

}
