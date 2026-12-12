package dev.deadzone;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Two active abilities and a passive, picked at the launch beacon and fixed for the raid. They only work during a raid.
 * Everything runs on the server except the loadout screen, the keys and the HUD (AbilityClient).
 *
 * <p>Passives are {@link Listener}s: the game calls {@code onKill}, {@code onDamaged}, {@code onMarkApplied}, {@code onLand},
 * {@code onAbilityUsed} and {@code onShotFired} on the equipped one, and asks it to scale damage dealt and taken, so a passive
 * never needs to know which actives are equipped. Marks are one shared component ({@link #mark}) that Remark, Grudge,
 * Contagion, Sonar Pulse and Snare all write and read. Numbers are in deadzone-common.toml ({@code ability_*}, {@code cooldown_*}).
 */
final class Abilities {
    static final ResourceLocation OPEN = new ResourceLocation(Deadzone.MODID, "ability_open"),
            DEPLOY = new ResourceLocation(Deadzone.MODID, "ability_deploy"),
            USE = new ResourceLocation(Deadzone.MODID, "ability_use"),
            HUD = new ResourceLocation(Deadzone.MODID, "ability_hud");

    enum Tag { MOBILITY, INFO, SUSTAIN, DAMAGE, CONTROL }

    enum Skill {
        REWIND("Rewind", "Go back to where you were 4s ago, with the health you had then.", 25, Tag.MOBILITY, Tag.SUSTAIN),
        SWAP("Swap", "Trade places with the enemy under your crosshair.", 20, Tag.MOBILITY, Tag.CONTROL),
        ANCHOR("Anchor", "Drop a marker. Press again within 30s to snap back to it.", 20, Tag.MOBILITY),
        REMARK("Remark", "Mark the enemy under your crosshair: +20% damage to it and you heal while hitting it. Killing it gives +10% speed for 4s.", 18, Tag.INFO, Tag.DAMAGE),
        MADNESS("Madness", "6s: +60% speed, higher jumps, regeneration for the first 5s.", 25, Tag.MOBILITY, Tag.SUSTAIN),
        AVOID("Avoid", "Every kill stacks a charge (up to 5). Press to spend one: 1.5s of +40% speed, and enemies can't target or hurt you. No aiming, no cooldown.", 0, Tag.MOBILITY),
        TANK_IT_BRO("Tank it bro", "8s: +20% armor, faster regen, -15% speed only while you're firing.", 22, Tag.SUSTAIN),
        HELL_FIRE("Hell fire", "Launch high into the air. Landing blasts enemies within 5 blocks and stuns them for 2s.", 35, Tag.MOBILITY, Tag.DAMAGE, Tag.CONTROL),
        CHARGE("Charge", "Dash forward 8 blocks. The first enemy hit is knocked back and staggered for 1s. Stops at walls.", 14, Tag.MOBILITY, Tag.CONTROL),
        GHOST_STEP("Ghost Step", "4s: you make no sound and enemies lose you. They go to where you were. Firing ends it.", 24, Tag.INFO),
        CLOAK("Cloak", "4s: enemies can't see you, but they can still hear you. Firing ends it.", 24, Tag.INFO),
        DECOY("Decoy", "Throw a device that fakes gunfire and footsteps for 6s. Enemies go to investigate.", 20, Tag.CONTROL),
        SONAR_PULSE("Sonar Pulse", "Reveal every enemy within 30 blocks through walls for 3s. With Remark equipped it marks the closest.", 20, Tag.INFO),
        PANIC_ROUND("Panic Round", "Load one special round. The enemy it hits makes its allies within 10 blocks run for 3s.", 26, Tag.CONTROL),
        BAIT("Bait", "3s: you're loud and take 40% less damage, and every enemy that knows about you switches to you.", 22, Tag.SUSTAIN, Tag.CONTROL),
        OVERCLOCK("Overclock", "Your next magazine fires 40% faster, and you can't reload until it's empty.", 20, Tag.DAMAGE),
        BARRICADE("Barricade", "Put up a 3x2 wall in front of you for 8s. Enemies use it as cover too.", 20, Tag.SUSTAIN),
        SNARE("Snare", "Place a trap: the first enemy to cross it is rooted for 2s and marked. Two traps out at once.", 16, Tag.CONTROL, Tag.INFO),
        FLASHBANG("Flashbang", "Throw it: enemies within 6 blocks who can see it can't see anything for 3s.", 22, Tag.CONTROL),
        GRAPPLE("Grapple", "Pull yourself to the block you're aiming at, up to 25 blocks away.", 12, Tag.MOBILITY),
        EXECUTE("Execute", "Your next shot on an enemy under 25% health kills it, and gives back half this cooldown.", 18, Tag.DAMAGE);

        final String title, about;
        final int cooldown; // seconds, default
        final EnumSet<Tag> tags;

        Skill(String title, String about, int cooldown, Tag first, Tag... rest) {
            this.title = title;
            this.about = about;
            this.cooldown = cooldown;
            this.tags = EnumSet.of(first, rest);
        }

        String tagLine() {
            StringBuilder b = new StringBuilder();
            for (Tag t : tags) b.append(b.length() == 0 ? "" : ", ").append(t.name().toLowerCase(java.util.Locale.ROOT));
            return b.toString();
        }
    }

    /** What a passive can react to. Everything defaults to doing nothing. */
    interface Listener {
        default void onKill(ServerPlayer p, State s, Gunman victim, boolean wasMarked) {}

        default void onDamaged(ServerPlayer p, State s, DamageSource source) {}

        default void onMarkApplied(ServerPlayer p, State s, LivingEntity target) {}

        default void onLand(ServerPlayer p, State s, float fallen) {}

        /** before: where the user stood when they used it. */
        default void onAbilityUsed(ServerPlayer p, State s, Skill skill, Vec3 before) {}

        default void onShotFired(ServerPlayer p, State s) {}

        /** Multiplier on a bullet's damage. */
        default float damageOut(ServerPlayer p, State s, Entity hurt) { return 1; }

        /** The damage the user is about to take, adjusted. */
        default float damageIn(ServerPlayer p, State s, DamageSource source, float amount) { return amount; }
    }

    private static final Listener NONE = new Listener() {};

    enum Passive {
        VAMPIRE("Vampire", "Each kill heals 4 HP.", new Listener() {
            @Override
            public void onKill(ServerPlayer p, State s, Gunman v, boolean marked) {
                p.heal((float) Config.num("vampire_heal"));
                fx(p.serverLevel(), ParticleTypes.HEART, p.position(), 3, 0.3, 0);
                fx(p.serverLevel(), ParticleTypes.DAMAGE_INDICATOR, v.position(), 4, 0.2, 0.1);
                sound(p.serverLevel(), p.position(), "pa_vampire", 0.5f);
            }
        }),
        AMMO_DRILL("Ammo Drill", "Kills refill your current magazine to full.", new Listener() {
            @Override
            public void onKill(ServerPlayer p, State s, Gunman v, boolean marked) { Tacz.refillHeld(p.getMainHandItem()); }
        }),
        TINKER("Tinker", "Ability cooldowns 10% shorter. (Reload speed +15% isn't implemented.)", NONE),
        RISK_IT("Risk it", "Armor -30%, damage +30%. No regen bonus.", new Listener() {
            @Override
            public float damageOut(ServerPlayer p, State s, Entity hurt) { return 1 + (float) Config.num("risk_damage"); }
        }),
        GRUDGE("Grudge", "The last enemy that hurt you is marked automatically.", new Listener() {
            @Override
            public void onDamaged(ServerPlayer p, State s, DamageSource src) {
                if (src.getEntity() instanceof Gunman g) mark(p, g);
            }
        }),
        CONTAGION("Contagion", "Killing a marked enemy passes the mark to the nearest enemy within 12 blocks.", new Listener() {
            @Override
            public void onKill(ServerPlayer p, State s, Gunman v, boolean marked) {
                if (!marked) return;
                p.level().getEntitiesOfClass(Gunman.class, v.getBoundingBox().inflate(12), g -> g != v && g.isAlive() && !g.downed())
                        .stream().min(Comparator.comparingDouble(v::distanceToSqr)).ifPresent(g -> mark(p, g));
            }
        }),
        KINETIC("Kinetic", "No fall damage: the fall becomes a shockwave where you land, stronger the further you fell.", new Listener() {
            @Override
            public void onLand(ServerPlayer p, State s, float fallen) {
                if (fallen < Config.num("kinetic_min_fall")) return;
                double r = Config.num("kinetic_radius");
                ServerLevel lvl = p.serverLevel();
                for (Gunman g : near(p, r)) {
                    g.hurt(lvl.damageSources().playerAttack(p), (float) Math.min(40, fallen * Config.num("kinetic_damage_per_block")));
                    g.knockback(1.0, p.getX() - g.getX(), p.getZ() - g.getZ());
                }
                ring(lvl, ParticleTypes.CLOUD, p.position(), r * 0.6, 24);
                ring(lvl, ParticleTypes.CRIT, p.position(), r, 36);
                sound(lvl, p.position(), "sk_slam_hit", 0.9f);
            }
        }),
        MOMENTUM("Momentum", "Up to +25% damage, the faster you're moving.", new Listener() {
            @Override
            public float damageOut(ServerPlayer p, State s, Entity hurt) {
                double speed = Math.hypot(p.getX() - p.xo, p.getZ() - p.zo), max = Config.num("momentum_max");
                return 1 + (float) Math.min(max, max * speed / Math.max(0.01, Config.num("momentum_speed")));
            }
        }),
        HUNTERS_PATIENCE("Hunter's Patience", "Don't fire for 2s and your next shot does +100% damage.", new Listener() {
            @Override
            public float damageOut(ServerPlayer p, State s, Entity hurt) { return s.patient ? 1 + (float) Config.num("patience_bonus") : 1; }
        }),
        SECOND_WIND("Second Wind", "Below 25% health, a kill resets the cooldown of your ability with the longest wait.", new Listener() {
            @Override
            public void onKill(ServerPlayer p, State s, Gunman v, boolean marked) {
                if (p.getHealth() >= p.getMaxHealth() * Config.num("second_wind_health")) return;
                long now = p.level().getGameTime();
                int slot = s.readyAt[1] > s.readyAt[0] ? 1 : 0;
                if (s.readyAt[slot] <= now) return;
                s.readyAt[slot] = now;
                fx(p.serverLevel(), ParticleTypes.TOTEM_OF_UNDYING, p.position(), 12, 0.4, 0.2);
            }
        }),
        OVERWATCH("Overwatch", "+20% damage to enemies that haven't noticed you.", new Listener() {
            @Override
            public float damageOut(ServerPlayer p, State s, Entity hurt) {
                return hurt instanceof Gunman g && g.getTarget() != p ? 1 + (float) Config.num("overwatch_bonus") : 1;
            }
        }),
        AFTERIMAGE("Afterimage", "After a mobility ability, a copy of you stays behind for 2s and enemies take it for you.", new Listener() {
            @Override
            public void onAbilityUsed(ServerPlayer p, State s, Skill skill, Vec3 before) {
                if (!skill.tags.contains(Tag.MOBILITY)) return;
                ServerLevel lvl = p.serverLevel();
                Hologram h = Deadzone.HOLOGRAM.get().create(lvl);
                if (h == null) return;
                h.moveTo(before.x, before.y, before.z, p.getYRot(), 0);
                h.setNoAi(true);
                for (EquipmentSlot slot : EquipmentSlot.values()) h.setItemSlot(slot, p.getItemBySlot(slot).copy());
                h.setCustomName(p.getName());
                lvl.addFreshEntity(h);
                s.afterimages.add(new Timed(h, p.level().getGameTime() + (long) (Config.num("afterimage_seconds") * 20)));
                for (Gunman g : near(p, 48)) if (g.getTarget() == p && g.hasLineOfSight(h)) g.setTarget(h);
            }
        }),
        SCAVENGER("Scavenger", "Kills drop a little ammo and sometimes a golden apple. They vanish after 10s.", new Listener() {
            @Override
            public void onKill(ServerPlayer p, State s, Gunman v, boolean marked) {
                ServerLevel lvl = p.serverLevel();
                long until = lvl.getGameTime() + (long) (Config.num("scavenger_seconds") * 20);
                List<ItemStack> drops = new ArrayList<>();
                ItemStack ammo = Tacz.ammoFor(p.getMainHandItem(), (int) Config.num("scavenger_rounds"));
                if (!ammo.isEmpty()) drops.add(ammo);
                if (p.getRandom().nextDouble() < Config.num("scavenger_apple_chance")) drops.add(new ItemStack(Items.ENCHANTED_GOLDEN_APPLE));
                for (ItemStack stack : drops) {
                    ItemEntity e = new ItemEntity(lvl, v.getX(), v.getY() + 0.5, v.getZ(), stack);
                    e.setDefaultPickUpDelay();
                    lvl.addFreshEntity(e);
                    s.pickups.add(new Timed(e, until));
                }
                if (!drops.isEmpty()) fx(lvl, ParticleTypes.HAPPY_VILLAGER, v.position(), 8, 0.3, 0);
            }
        }),
        ADRENALINE("Adrenaline", "Getting hurt gives +20% speed for 2s. Triggers once every 5s.", new Listener() {
            @Override
            public void onDamaged(ServerPlayer p, State s, DamageSource src) {
                long now = p.level().getGameTime();
                if (now < s.adrenalineReady) return;
                s.adrenalineUntil = now + (long) (Config.num("adrenaline_seconds") * 20);
                s.adrenalineReady = now + (long) (Config.num("adrenaline_cooldown") * 20);
                fx(p.serverLevel(), ParticleTypes.CRIT, p.position(), 8, 0.3, 0.2);
            }
        }),
        LAST_STAND("Last Stand", "Once per raid, a killing blow leaves you on 1 HP with 1s of invulnerability.", new Listener() {
            @Override
            public float damageIn(ServerPlayer p, State s, DamageSource src, float amount) {
                if (s.lastStandUsed || amount < p.getHealth()) return amount;
                s.lastStandUsed = true;
                s.invulnerableUntil = p.level().getGameTime() + (long) (Config.num("last_stand_seconds") * 20);
                fx(p.serverLevel(), ParticleTypes.TOTEM_OF_UNDYING, p.position(), 30, 0.4, 0.3);
                p.displayClientMessage(Component.literal("Last Stand").withStyle(ChatFormatting.GOLD), true);
                return Math.max(0, p.getHealth() - 1);
            }
        });

        final String title, about;
        final Listener listener;

        Passive(String title, String about, Listener listener) {
            this.title = title;
            this.about = about;
            this.listener = listener;
        }
    }

    /** A pre-made loadout, shown as one-click buttons on the loadout screen. */
    record Preset(String name, Skill first, Skill second, Passive passive) {}

    static final List<Preset> PRESETS = List.of(
            new Preset("Predator", Skill.REMARK, Skill.GHOST_STEP, Passive.CONTAGION),
            new Preset("Skydiver", Skill.HELL_FIRE, Skill.CHARGE, Passive.KINETIC),
            new Preset("Snowball", Skill.MADNESS, Skill.AVOID, Passive.AMMO_DRILL),
            new Preset("Puppeteer", Skill.DECOY, Skill.SWAP, Passive.HUNTERS_PATIENCE),
            new Preset("Brawler", Skill.BAIT, Skill.TANK_IT_BRO, Passive.SECOND_WIND),
            new Preset("Glass Cannon", Skill.OVERCLOCK, Skill.SONAR_PULSE, Passive.RISK_IT),
            new Preset("Assassin", Skill.CLOAK, Skill.EXECUTE, Passive.OVERWATCH),
            new Preset("Phantom", Skill.GRAPPLE, Skill.CHARGE, Passive.AFTERIMAGE),
            new Preset("Engineer", Skill.BARRICADE, Skill.SNARE, Passive.SCAVENGER),
            new Preset("Blackout", Skill.FLASHBANG, Skill.GHOST_STEP, Passive.OVERWATCH));

    private static final int REWIND_TICKS = 80, ANCHOR_TICKS = 600;
    private static final double TARGET_RANGE = 48;
    private static final UUID SPD_MADNESS = UUID.fromString("0d6f3a1e-8c42-4b57-9e1a-2f6b7c9d4e31"),
            SPD_AVOID = UUID.fromString("0d6f3a1e-8c42-4b57-9e1a-2f6b7c9d4e32"),
            SPD_MARK = UUID.fromString("0d6f3a1e-8c42-4b57-9e1a-2f6b7c9d4e33"),
            SPD_ADRENALINE = UUID.fromString("0d6f3a1e-8c42-4b57-9e1a-2f6b7c9d4e34"),
            SPD_TANK = UUID.fromString("0d6f3a1e-8c42-4b57-9e1a-2f6b7c9d4e35"),
            ARMOR_TANK = UUID.fromString("0d6f3a1e-8c42-4b57-9e1a-2f6b7c9d4e36"),
            ARMOR_RISK = UUID.fromString("0d6f3a1e-8c42-4b57-9e1a-2f6b7c9d4e37");

    /** HUD slot states besides the cooldown. */
    static final byte READY = 0, ACTIVE = 1, SPENT = 2;

    private record Moment(Vec3 pos, float health) {}


    private record Spot(Vec3 pos, long until) {}

    /** Something to remove at a game time: an afterimage, a dropped pickup. */
    private record Timed(Entity entity, long until) {}

    private record Wall(List<BlockPos> blocks, Block block, long until) {}

    private record Mark(UUID owner, LivingEntity target, long until) {}

    /** A dash that moves you a step a tick (Charge: along a direction; Grapple: toward a point). */
    private static final class Dash {
        final Vec3 dir;
        final double speed;
        final Vec3 to; // null for Charge
        int ticks;

        Dash(Vec3 dir, double speed, Vec3 to, int ticks) {
            this.dir = dir;
            this.speed = speed;
            this.to = to;
            this.ticks = ticks;
        }
    }

    /** What's going on with one player this raid. Times are game ticks; 0 or past means off. Not saved: quitting resets abilities. */
    static final class State {
        final long[] readyAt = new long[2];
        final int[] total = new int[2];
        /** Timed effects and armed abilities, by Skill ordinal: on while the time is in the future. */
        final long[] until = new long[Skill.values().length];
        final Deque<Moment> history = new ArrayDeque<>();
        int avoidCharges;
        final List<Spot> decoys = new ArrayList<>();
        final List<Spot> snares = new ArrayList<>();
        final List<Wall> walls = new ArrayList<>();
        final List<Timed> afterimages = new ArrayList<>(), pickups = new ArrayList<>();
        Vec3 anchor;
        long anchorUntil, hellAt, markSpeedUntil, lastShot = -1000, firingUntil, adrenalineUntil, adrenalineReady, invulnerableUntil;
        UUID executed;
        boolean patient, lastStandUsed, airborne;
        double peakY;
        Dash dash;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();
    private static final Map<UUID, Mark> MARKS = new HashMap<>();

    private static State state(Player p) { return STATES.computeIfAbsent(p.getUUID(), k -> new State()); }

    private static boolean on(State s, Skill k, long now) { return s.until[k.ordinal()] > now; }

    private static boolean equipped(Skill k) { return Loadout.get().skill(0) == k || Loadout.get().skill(1) == k; }

    /** The equipped passive's listener, or a do-nothing one outside a raid. */
    private static Listener listener(Player p) {
        Loadout l = Loadout.get();
        return STATES.containsKey(p.getUUID()) && l.passive >= 0 ? Passive.values()[l.passive].listener : NONE;
    }

    // ---- Loadout ----

    /** The last pick, kept across worlds. -1 = nothing picked yet. */
    static final class Loadout extends SavedData {
        int first = -1, second = -1, passive = -1;

        static Loadout get() { return Profile.get("loadout", Loadout::load, Loadout::new); }

        static Loadout load(CompoundTag tag) {
            Loadout l = new Loadout();
            l.first = valid(tag.getInt("First"), Skill.values().length);
            l.second = valid(tag.getInt("Second"), Skill.values().length);
            l.passive = valid(tag.getInt("Passive"), Passive.values().length);
            return l;
        }

        private static int valid(int i, int n) { return i >= 0 && i < n ? i : -1; }

        @Override
        public CompoundTag save(CompoundTag tag) {
            tag.putInt("First", first);
            tag.putInt("Second", second);
            tag.putInt("Passive", passive);
            return tag;
        }

        boolean complete() { return first >= 0 && second >= 0 && first != second && passive >= 0; }

        Skill skill(int slot) {
            int i = slot == 0 ? first : second;
            return i < 0 ? null : Skill.values()[i];
        }
    }

    static boolean has(Player p, Passive passive) {
        return p instanceof ServerPlayer sp && Extraction.inRaid(sp) && Loadout.get().passive == passive.ordinal();
    }

    static void register() {
        ServerPlayNetworking.registerGlobalReceiver(DEPLOY, (server, p, handler, buf, sender) -> {
            int first = buf.readVarInt(), second = buf.readVarInt(), passive = buf.readVarInt();
            BlockPos beacon = buf.readBlockPos();
            server.execute(() -> deploy(p, first, second, passive, beacon));
        });
        ServerPlayNetworking.registerGlobalReceiver(USE, (server, p, handler, buf, sender) -> {
            int slot = buf.readVarInt();
            server.execute(() -> use(p, slot));
        });
        Cards.register();
        ServerTickEvents.END_SERVER_TICK.register(Abilities::tick);
        ServerLivingEntityEvents.AFTER_DEATH.register((dead, source) -> {
            if (dead instanceof Gunman g && source.getEntity() instanceof ServerPlayer p) onKill(p, g);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            STATES.clear();
            MARKS.clear();
        });
    }

    static void openLoadout(ServerPlayer p, BlockPos beacon) {
        if (!ServerPlayNetworking.canSend(p, OPEN)) return;
        Loadout l = Loadout.get();
        FriendlyByteBuf buf = PacketByteBufs.create();
        buf.writeVarInt(l.first + 1);
        buf.writeVarInt(l.second + 1);
        buf.writeVarInt(l.passive + 1);
        buf.writeBlockPos(beacon);
        ServerPlayNetworking.send(p, OPEN, buf);
    }

    private static void deploy(ServerPlayer p, int first, int second, int passive, BlockPos beacon) {
        Loadout pick = new Loadout();
        pick.first = Loadout.valid(first, Skill.values().length);
        pick.second = Loadout.valid(second, Skill.values().length);
        pick.passive = Loadout.valid(passive, Passive.values().length);
        if (!pick.complete() || !p.isAlive() || !p.level().getBlockState(beacon).is(Deadzone.LAUNCH_BEACON.get())
                || p.distanceToSqr(Vec3.atCenterOf(beacon)) > 64) return;
        var bed = Extraction.checkBeacon(p, beacon);
        if (bed.isEmpty()) return;
        Loadout l = Loadout.get();
        l.first = pick.first;
        l.second = pick.second;
        l.passive = pick.passive;
        l.setDirty();
        if (!Cards.offer(p, beacon)) Extraction.launch(p, bed.get()); // otherwise the card roulette opens and calls go()
    }

    /** The card roulette is done: re-check the beacon and start the raid. */
    static void go(ServerPlayer p, BlockPos beacon) {
        if (!p.isAlive() || !p.level().getBlockState(beacon).is(Deadzone.LAUNCH_BEACON.get())
                || p.distanceToSqr(Vec3.atCenterOf(beacon)) > 64 || !Loadout.get().complete()) return;
        Extraction.checkBeacon(p, beacon).ifPresent(bed -> Extraction.launch(p, bed));
    }

    /** From Extraction: a raid just started. */
    static void start(ServerPlayer p) {
        end(p);
        STATES.put(p.getUUID(), new State());
        Cards.begin(p);
        p.setHealth(p.getMaxHealth());
        fx(p.serverLevel(), ParticleTypes.END_ROD, p.position(), 10, 0.4, 0.05);
        sound(p.serverLevel(), p.position(), "sk_ready", 0.5f);
    }

    /** From Extraction: the raid is over (extracted or died). */
    static void end(ServerPlayer p) {
        State s = STATES.remove(p.getUUID());
        if (s != null) cleanup(p, s);
        MARKS.values().removeIf(m -> {
            boolean mine = m.owner.equals(p.getUUID());
            if (mine) m.target.removeEffect(MobEffects.GLOWING);
            return mine;
        });
        Cards.end(p);
        applyMods(p, null, 0);
        if (ServerPlayNetworking.canSend(p, HUD)) {
            FriendlyByteBuf buf = PacketByteBufs.create();
            buf.writeBoolean(false);
            ServerPlayNetworking.send(p, HUD, buf);
        }
    }

    /** Take down everything the raid left standing: walls, afterimages, pickups. */
    private static void cleanup(ServerPlayer p, State s) {
        for (Wall w : s.walls) removeWall(p.serverLevel(), w);
        for (Timed t : s.afterimages) t.entity.discard();
        for (Timed t : s.pickups) t.entity.discard();
    }

    // ---- Using abilities ----

    private static void use(ServerPlayer p, int slot) {
        if (slot < 0 || slot > 1 || !p.isAlive() || p.isSpectator() || !Extraction.inRaid(p) || p.level().dimension() != Level.OVERWORLD) return;
        Skill skill = Loadout.get().skill(slot);
        if (skill == null) return;
        State s = state(p);
        long now = p.level().getGameTime();
        if (now < s.readyAt[slot]) return;
        if (skill == Skill.ANCHOR && s.anchor == null) { // placing is free; the cooldown starts when you snap back
            s.anchor = p.position();
            s.anchorUntil = now + ANCHOR_TICKS;
            sound(p.serverLevel(), s.anchor, "sk_anchor_set", 1f);
            ring(p.serverLevel(), ParticleTypes.END_ROD, s.anchor, 1.2, 16);
            return;
        }
        Vec3 before = p.position();
        String problem = activate(p, s, skill, now);
        if (problem != null) {
            p.displayClientMessage(Component.literal(problem).withStyle(ChatFormatting.RED), true);
            return;
        }
        startCooldown(p, s, slot, skill, now);
        listener(p).onAbilityUsed(p, s, skill, before);
    }

    private static void startCooldown(Player p, State s, int slot, Skill skill, long now) {
        if (skill.cooldown == 0) return;
        int ticks = Config.COOLDOWNS.get(skill).get() * 20;
        if (Loadout.get().passive == Passive.TINKER.ordinal()) ticks = (int) Math.round(ticks * (1 - Config.num("tinker_cooldown")));
        ticks = (int) Math.round(ticks * Cards.cooldown(p));
        s.total[slot] = ticks;
        s.readyAt[slot] = now + ticks;
    }

    private static int ticks(String key) { return (int) Math.round(Config.num(key) * 20); }

    private static void until(State s, Skill k, long now, String seconds) { s.until[k.ordinal()] = now + ticks(seconds); }

    /** Does the ability. Returns why it can't be used right now (no cooldown spent), or null when it worked. */
    private static String activate(ServerPlayer p, State s, Skill skill, long now) {
        ServerLevel lvl = p.serverLevel();
        switch (skill) {
            case REWIND -> {
                if (s.history.size() < 20) return "Nothing to rewind to yet";
                Moment then = s.history.peekFirst();
                puff(lvl, p.position(), ParticleTypes.REVERSE_PORTAL);
                move(p, then.pos);
                p.setHealth(Math.min(p.getMaxHealth(), Math.max(1, then.health)));
                s.history.clear();
                fx(lvl, ParticleTypes.REVERSE_PORTAL, then.pos, 30, 0.3, 0.1);
                sound(lvl, then.pos, "sk_rewind", 1f);
            }
            case SWAP -> {
                Gunman g = aimed(p);
                if (g == null) return "No enemy under your crosshair";
                Vec3 mine = p.position(), theirs = g.position();
                g.getNavigation().stop();
                g.teleportTo(mine.x, mine.y, mine.z);
                move(p, theirs);
                g.stun(30);
                fx(lvl, ParticleTypes.PORTAL, mine, 40, 0.4, 0.5);
                fx(lvl, ParticleTypes.PORTAL, theirs, 40, 0.4, 0.5);
                sound(lvl, theirs, "sk_swap", 1f);
            }
            case ANCHOR -> {
                puff(lvl, p.position(), ParticleTypes.REVERSE_PORTAL);
                move(p, s.anchor);
                fx(lvl, ParticleTypes.REVERSE_PORTAL, s.anchor, 30, 0.3, 0.1);
                sound(lvl, s.anchor, "sk_anchor_snap", 1f);
                s.anchor = null;
            }
            case REMARK -> {
                Gunman g = aimed(p);
                if (g == null) return "No enemy under your crosshair";
                mark(p, g);
                vsound(lvl, g.position(), SoundEvents.EXPERIENCE_ORB_PICKUP, 0.8f, 0.6f);
            }
            case MADNESS -> {
                until(s, skill, now, "madness_seconds");
                p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, ticks("madness_regen_seconds"), 0, false, false));
                p.addEffect(new MobEffectInstance(MobEffects.JUMP, ticks("madness_seconds"), Math.max(0, (int) Config.num("madness_jump_level") - 1), false, false));
                fx(lvl, ParticleTypes.ANGRY_VILLAGER, p.position().add(0, 0.8, 0), 6, 0.4, 0);
                vsound(lvl, p.position(), SoundEvents.RAVAGER_ROAR, 0.6f, 1.4f);
            }
            case AVOID -> {
                if (s.avoidCharges <= 0) return "No charges";
                if (on(s, skill, now)) return "Already active";
                s.avoidCharges--;
                until(s, skill, now, "avoid_seconds");
                for (Gunman g : near(p, 128)) if (g.getTarget() == p) g.setTarget(null);
                fx(lvl, ParticleTypes.TOTEM_OF_UNDYING, p.position(), 60, 0.5, 0.4);
                fx(lvl, ParticleTypes.SOUL_FIRE_FLAME, p.position().add(0, 0.9, 0), 30, 0.4, 0.08);
                fx(lvl, ParticleTypes.REVERSE_PORTAL, p.position(), 40, 0.4, 0.2);
                // Totem of Undying as the main hit, with a low beacon swell, a portal whoosh and a chime underneath
                vsound(lvl, p.position(), SoundEvents.TOTEM_USE, 1f, 1f);
                vsound(lvl, p.position(), SoundEvents.BEACON_ACTIVATE, 0.7f, 0.6f);
                vsound(lvl, p.position(), SoundEvents.ENDERMAN_TELEPORT, 0.8f, 0.7f);
                vsound(lvl, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1f, 0.5f);
            }
            case TANK_IT_BRO -> {
                until(s, skill, now, "tank_seconds");
                fx(lvl, ParticleTypes.ENCHANTED_HIT, p.position(), 20, 0.4, 0.2);
                vsound(lvl, p.position(), SoundEvents.ANVIL_PLACE, 0.5f, 0.8f);
            }
            case HELL_FIRE -> {
                Vec3 look = Vec3.directionFromRotation(0, p.getYRot());
                s.hellAt = now;
                p.connection.send(new ClientboundSetEntityMotionPacket(p.getId(), new Vec3(look.x * 0.4, Config.num("hellfire_launch"), look.z * 0.4)));
                fx(lvl, ParticleTypes.FLAME, p.position(), 30, 0.4, 0.1);
                vsound(lvl, p.position(), SoundEvents.FIREWORK_ROCKET_LAUNCH, 1f, 0.8f);
            }
            case CHARGE -> {
                Vec3 dir = Vec3.directionFromRotation(0, p.getYRot());
                double speed = 1.6;
                s.dash = new Dash(dir, speed, null, (int) Math.ceil(Config.num("charge_distance") / speed));
                vsound(lvl, p.position(), SoundEvents.PHANTOM_SWOOP, 0.9f, 1.2f);
            }
            case GHOST_STEP -> {
                until(s, skill, now, "ghost_seconds");
                for (Gunman g : near(p, 128)) {
                    if (g.getTarget() != p) continue;
                    g.setTarget(null);
                    g.lure(p.position());
                }
                fx(lvl, ParticleTypes.CLOUD, p.position(), 10, 0.3, 0.02);
                vsound(lvl, p.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 0.4f, 0.6f);
            }
            case CLOAK -> {
                until(s, skill, now, "cloak_seconds");
                for (Gunman g : near(p, 128)) if (g.getTarget() == p) g.setTarget(null);
                fx(lvl, ParticleTypes.SMOKE, p.position(), 20, 0.3, 0.02);
                vsound(lvl, p.position(), SoundEvents.ENDER_EYE_DEATH, 0.7f, 1.2f);
            }
            case DECOY -> {
                HitResult hit = p.pick(Config.num("decoy_range"), 1, false);
                if (hit.getType() == HitResult.Type.MISS) return "Aim at a surface closer to you";
                s.decoys.add(new Spot(hit.getLocation(), now + ticks("decoy_seconds")));
                vsound(lvl, hit.getLocation(), SoundEvents.DISPENSER_LAUNCH, 0.8f, 1.3f);
            }
            case SONAR_PULSE -> {
                List<Gunman> seen = near(p, Config.num("sonar_radius"));
                for (Gunman g : seen) g.addEffect(new MobEffectInstance(MobEffects.GLOWING, ticks("sonar_seconds"), 0, false, false));
                if (equipped(Skill.REMARK)) seen.stream().min(Comparator.comparingDouble(p::distanceToSqr)).ifPresent(g -> mark(p, g));
                ring(lvl, ParticleTypes.END_ROD, p.position(), Config.num("sonar_radius") * 0.5, 40);
                vsound(lvl, p.position(), SoundEvents.BEACON_ACTIVATE, 0.9f, 1.6f);
            }
            case PANIC_ROUND -> {
                until(s, skill, now, "panic_armed_seconds");
                vsound(lvl, p.position(), SoundEvents.CROSSBOW_LOADING_END, 0.8f, 1f);
            }
            case BAIT -> {
                until(s, skill, now, "bait_seconds");
                Stealth.reveal(p, ticks("bait_seconds"));
                for (Gunman g : near(p, Config.num("bait_radius")))
                    if (g.getTarget() != null && g.getTarget() != p && !g.downed()) g.setTarget(p);
                fx(lvl, ParticleTypes.NOTE, p.position().add(0, 0.8, 0), 8, 0.4, 0);
                vsound(lvl, p.position(), SoundEvents.NOTE_BLOCK_BELL.value(), 1.5f, 0.5f);
            }
            case OVERCLOCK -> {
                CompoundTag gun = p.getMainHandItem().getTag();
                if (gun == null || !gun.contains("GunId") || gun.getInt("GunCurrentAmmoCount") <= 0) return "Hold a loaded gun";
                s.until[skill.ordinal()] = now + 1200; // ends when the magazine runs dry
                fx(lvl, ParticleTypes.ELECTRIC_SPARK, p.position(), 15, 0.3, 0.2);
                vsound(lvl, p.position(), SoundEvents.BEACON_POWER_SELECT, 0.8f, 1.8f);
            }
            case BARRICADE -> {
                Direction face = p.getDirection();
                BlockPos centre = p.blockPosition().relative(face, 3);
                Block block = Blocks.SPRUCE_PLANKS;
                List<BlockPos> placed = new ArrayList<>();
                for (int w = -1; w <= 1; w++)
                    for (int h = 0; h <= 1; h++) {
                        BlockPos at = centre.relative(face.getClockWise(), w).above(h);
                        if (lvl.getBlockState(at).canBeReplaced()) {
                            lvl.setBlockAndUpdate(at, block.defaultBlockState());
                            placed.add(at);
                        }
                    }
                if (placed.isEmpty()) return "No room for a wall there";
                s.walls.add(new Wall(placed, block, now + ticks("barricade_seconds")));
                vsound(lvl, Vec3.atCenterOf(centre), SoundEvents.WOOD_PLACE, 1f, 0.8f);
            }
            case SNARE -> {
                HitResult hit = p.pick(6, 1, false);
                if (hit.getType() == HitResult.Type.MISS) return "Aim at the ground closer to you";
                if (s.snares.size() >= Math.max(1, (int) Config.num("snare_max"))) s.snares.remove(0);
                s.snares.add(new Spot(hit.getLocation(), now + ticks("snare_life_seconds")));
                vsound(lvl, hit.getLocation(), SoundEvents.TRIPWIRE_ATTACH, 0.8f, 1f);
            }
            case FLASHBANG -> {
                HitResult hit = p.pick(Config.num("decoy_range"), 1, false);
                Vec3 at = hit.getType() == HitResult.Type.MISS ? hit.getLocation() : hit.getLocation().subtract(p.getViewVector(1).scale(0.3));
                double r = Config.num("flash_radius");
                for (Gunman g : lvl.getEntitiesOfClass(Gunman.class, new AABB(at, at).inflate(r), LivingEntity::isAlive)) {
                    Vec3 eye = g.getEyePosition();
                    if (eye.distanceTo(at) > r) continue;
                    var clip = lvl.clip(new net.minecraft.world.level.ClipContext(at, eye, net.minecraft.world.level.ClipContext.Block.VISUAL,
                            net.minecraft.world.level.ClipContext.Fluid.NONE, p));
                    if (clip.getType() == HitResult.Type.MISS) g.blind(ticks("flash_seconds"));
                }
                lvl.sendParticles(ParticleTypes.FLASH, at.x, at.y, at.z, 1, 0, 0, 0, 0);
                vsound(lvl, at, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1.5f, 1.3f);
            }
            case GRAPPLE -> {
                HitResult hit = p.pick(Config.num("grapple_range"), 1, false);
                if (hit.getType() != HitResult.Type.BLOCK) return "No block in range";
                Vec3 to = hit.getLocation().subtract(p.getViewVector(1).scale(1.2));
                Vec3 dir = to.subtract(p.getEyePosition()).normalize();
                s.dash = new Dash(dir, 1.4, to, 40);
                vsound(lvl, p.position(), SoundEvents.CROSSBOW_SHOOT, 0.8f, 0.7f);
            }
            case EXECUTE -> {
                until(s, skill, now, "execute_armed_seconds");
                fx(lvl, ParticleTypes.CRIT, p.position(), 12, 0.3, 0.2);
                vsound(lvl, p.position(), SoundEvents.CROSSBOW_LOADING_MIDDLE, 0.8f, 0.7f);
            }
        }
        return null;
    }

    // ---- Marks (shared by Remark, Grudge, Contagion, Sonar Pulse, Snare) ----

    static void mark(ServerPlayer p, LivingEntity target) {
        int ticks = ticks("mark_seconds");
        MARKS.put(target.getUUID(), new Mark(p.getUUID(), target, p.level().getGameTime() + ticks));
        target.addEffect(new MobEffectInstance(MobEffects.GLOWING, ticks, 0, false, false)); // the outline
        fx(p.serverLevel(), ParticleTypes.ANGRY_VILLAGER, target.position().add(0, 1, 0), 3, 0.3, 0);
        listener(p).onMarkApplied(p, state(p), target);
    }

    static boolean marked(Player p, Entity e) {
        Mark m = MARKS.get(e.getUUID());
        return m != null && m.owner.equals(p.getUUID()) && m.until > p.level().getGameTime();
    }

    private static void unmark(Entity e) {
        Mark m = MARKS.remove(e.getUUID());
        if (m != null) m.target.removeEffect(MobEffects.GLOWING);
    }

    // ---- Per tick ----

    private static void tick(MinecraftServer server) {
        MARKS.values().removeIf(m -> {
            boolean gone = !m.target.isAlive() || m.target.isRemoved() || server.overworld().getGameTime() >= m.until;
            if (gone) m.target.removeEffect(MobEffects.GLOWING);
            return gone;
        });
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!p.isAlive()) continue;
            if (!Extraction.inRaid(p)) continue;
            State s = state(p);
            Cards.apply(p);
            if (p.tickCount % 20 == 0) Cards.regen(p);
            long now = p.level().getGameTime();
            Loadout l = Loadout.get();
            ServerLevel lvl = p.serverLevel();

            if (equipped(Skill.REWIND)) {
                s.history.addLast(new Moment(p.position(), p.getHealth()));
                while (s.history.size() > REWIND_TICKS) s.history.removeFirst();
            }
            if (s.anchor != null) {
                if (now >= s.anchorUntil) { // unused: it fades and goes on cooldown
                    s.anchor = null;
                    for (int i = 0; i < 2; i++) if (l.skill(i) == Skill.ANCHOR) startCooldown(p, s, i, Skill.ANCHOR, now);
                } else if (p.tickCount % 5 == 0)
                    lvl.sendParticles(ParticleTypes.END_ROD, s.anchor.x, s.anchor.y + 0.2, s.anchor.z, 2, 0.15, 0.3, 0.15, 0.01);
            }

            tickLanding(p, s, now);
            tickDash(p, s);
            tickEffects(p, s, now, lvl);
            applyMods(p, s, now);
            if (p.tickCount % 4 == 0) sendHud(p, s, l, now);
        }
    }

    /** Fires onLand (and the Hell fire blast) when the player touches ground after being airborne. */
    private static void tickLanding(ServerPlayer p, State s, long now) {
        if (!p.onGround() && !p.isInWater() && !p.isPassenger()) {
            if (!s.airborne) {
                s.airborne = true;
                s.peakY = p.getY();
            }
            s.peakY = Math.max(s.peakY, p.getY());
        } else if (s.airborne) {
            s.airborne = false;
            float fallen = (float) (s.peakY - p.getY());
            if (s.hellAt > 0 && now > s.hellAt + 5) hellFireBlast(p, s);
            listener(p).onLand(p, s, fallen);
        }
        if (s.hellAt > 0 && now > s.hellAt + 200) s.hellAt = 0;
    }

    private static void hellFireBlast(ServerPlayer p, State s) {
        s.hellAt = 0;
        ServerLevel lvl = p.serverLevel();
        double r = Config.num("hellfire_radius");
        for (Gunman g : near(p, r)) {
            g.hurt(lvl.damageSources().playerAttack(p), (float) Config.num("hellfire_damage"));
            g.stun(ticks("hellfire_stun_seconds"));
            g.knockback(1.0, p.getX() - g.getX(), p.getZ() - g.getZ());
        }
        lvl.sendParticles(ParticleTypes.EXPLOSION, p.getX(), p.getY() + 0.5, p.getZ(), 6, 2, 0.2, 2, 0); // no block damage: just the look
        ring(lvl, ParticleTypes.FLAME, p.position(), r * 0.6, 24);
        ring(lvl, ParticleTypes.LAVA, p.position(), r, 36);
        vsound(lvl, p.position(), SoundEvents.GENERIC_EXPLODE, 1.2f, 0.9f);
    }

    /** Charge and Grapple: one step a tick, stopping at walls. */
    private static void tickDash(ServerPlayer p, State s) {
        Dash d = s.dash;
        if (d == null) return;
        ServerLevel lvl = p.serverLevel();
        Vec3 step = d.dir.scale(d.speed);
        if (d.to != null) {
            Vec3 left = d.to.subtract(p.getEyePosition());
            if (left.length() < d.speed) {
                s.dash = null;
                return;
            }
        }
        if (--d.ticks < 0 || !lvl.noCollision(p, p.getBoundingBox().move(step))) {
            s.dash = null; // out of distance, or a wall
            return;
        }
        move(p, p.position().add(step));
        if (d.to == null) {
            for (Gunman g : near(p, 2)) {
                if (!g.getBoundingBox().inflate(0.6).intersects(p.getBoundingBox())) continue;
                g.knockback(1.6, p.getX() - g.getX(), p.getZ() - g.getZ());
                g.stun(ticks("charge_stun_seconds"));
                lvl.sendParticles(ParticleTypes.CRIT, g.getX(), g.getY() + 1, g.getZ(), 15, 0.3, 0.4, 0.3, 0.2);
                vsound(lvl, g.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1f, 0.8f);
                s.dash = null;
                break;
            }
        }
        lvl.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.2, p.getZ(), 2, 0.2, 0.1, 0.2, 0.02);
    }

    /** Timed effects: orbs, decoys, snares, walls, afterimages, pickups, and the abilities that end on a condition. */
    private static void tickEffects(ServerPlayer p, State s, long now, ServerLevel lvl) {
        // Avoid: you can't be targeted
        if (on(s, Skill.AVOID, now) && p.tickCount % 5 == 0) for (Gunman g : near(p, 64)) if (g.getTarget() == p) g.setTarget(null);
        // Tank it bro: regen
        if (on(s, Skill.TANK_IT_BRO, now) && p.tickCount % 20 == 0) p.heal((float) Config.num("tank_regen"));
        // Overclock ends when the magazine is empty
        if (on(s, Skill.OVERCLOCK, now)) {
            CompoundTag gun = p.getMainHandItem().getTag();
            if (gun == null || !gun.contains("GunId") || gun.getInt("GunCurrentAmmoCount") <= 0) s.until[Skill.OVERCLOCK.ordinal()] = 0;
        }
        // Avoid trail: ghost wisps behind you while it's on, plus a ring of sparks at your feet
        if (on(s, Skill.AVOID, now)) {
            Vec3 back = p.position().subtract(p.getDeltaMovement().multiply(3, 0, 3));
            lvl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, back.x, p.getY() + 0.9, back.z, 3, 0.2, 0.5, 0.2, 0.01);
            if (p.tickCount % 2 == 0) lvl.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 0.1, p.getZ(), 2, 0.35, 0.02, 0.35, 0.02);
        }
        // Decoy: fake gunfire and footsteps, and enemies who aren't busy go to look
        for (Iterator<Spot> it = s.decoys.iterator(); it.hasNext(); ) {
            Spot d = it.next();
            if (d.until <= now) {
                it.remove();
                continue;
            }
            if (p.tickCount % 8 == 0) {
                boolean shot = lvl.random.nextInt(3) != 0;
                vsound(lvl, d.pos, shot ? SoundEvents.CROSSBOW_SHOOT : SoundEvents.STONE_STEP, shot ? 1.6f : 1f, shot ? 1.7f : 0.9f);
                lvl.sendParticles(ParticleTypes.SMOKE, d.pos.x, d.pos.y + 0.2, d.pos.z, 2, 0.1, 0.1, 0.1, 0.01);
            }
            if (p.tickCount % 20 == 0)
                for (Gunman g : lvl.getEntitiesOfClass(Gunman.class, new AABB(d.pos, d.pos).inflate(Config.num("decoy_hear_range")), LivingEntity::isAlive))
                    g.lure(d.pos);
        }
        // Snare: the first enemy over it is rooted and marked
        for (Iterator<Spot> it = s.snares.iterator(); it.hasNext(); ) {
            Spot t = it.next();
            if (t.until <= now) {
                it.remove();
                continue;
            }
            if (p.tickCount % 10 == 0) lvl.sendParticles(ParticleTypes.CRIT, t.pos.x, t.pos.y + 0.1, t.pos.z, 1, 0.2, 0, 0.2, 0);
            Gunman hit = lvl.getEntitiesOfClass(Gunman.class, new AABB(t.pos, t.pos).inflate(1.0, 1.5, 1.0), g -> g.isAlive() && !g.downed())
                    .stream().findFirst().orElse(null);
            if (hit == null) continue;
            it.remove();
            hit.getNavigation().stop();
            hit.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks("snare_root_seconds"), 9, false, false));
            mark(p, hit);
            lvl.sendParticles(ParticleTypes.CRIT, hit.getX(), hit.getY() + 0.5, hit.getZ(), 20, 0.3, 0.2, 0.3, 0.2);
            vsound(lvl, hit.position(), SoundEvents.TRIPWIRE_CLICK_ON, 1f, 0.7f);
        }
        for (Iterator<Wall> it = s.walls.iterator(); it.hasNext(); ) {
            Wall w = it.next();
            if (w.until <= now) {
                removeWall(lvl, w);
                it.remove();
            }
        }
        for (List<Timed> list : List.of(s.afterimages, s.pickups))
            list.removeIf(t -> {
                boolean done = t.until <= now || t.entity.isRemoved();
                if (done && !t.entity.isRemoved()) t.entity.discard();
                return done;
            });
    }

    private static void removeWall(ServerLevel lvl, Wall w) {
        for (BlockPos at : w.blocks) if (lvl.getBlockState(at).is(w.block)) lvl.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
    }

    /** All the attribute changes, off outside their window. s == null turns everything off. */
    private static void applyMods(ServerPlayer p, State s, long now) {
        boolean madness = s != null && on(s, Skill.MADNESS, now), avoid = s != null && on(s, Skill.AVOID, now),
                tank = s != null && on(s, Skill.TANK_IT_BRO, now), risk = s != null && has(p, Passive.RISK_IT);
        mod(p, Attributes.MOVEMENT_SPEED, SPD_MADNESS, Config.num("madness_speed"), madness);
        mod(p, Attributes.MOVEMENT_SPEED, SPD_AVOID, Config.num("avoid_speed"), avoid);
        mod(p, Attributes.MOVEMENT_SPEED, SPD_MARK, Config.num("remark_kill_speed"), s != null && s.markSpeedUntil > now);
        mod(p, Attributes.MOVEMENT_SPEED, SPD_ADRENALINE, Config.num("adrenaline_speed"), s != null && s.adrenalineUntil > now);
        mod(p, Attributes.MOVEMENT_SPEED, SPD_TANK, -Config.num("tank_firing_slow"), tank && s.firingUntil > now);
        mod(p, Attributes.ARMOR, ARMOR_TANK, Config.num("tank_armor"), tank);
        mod(p, Deadzone.BALLISTIC_RESISTANCE.get(), ARMOR_TANK, Config.num("tank_armor"), tank);
        mod(p, Attributes.ARMOR, ARMOR_RISK, -Config.num("risk_armor"), risk);
        mod(p, Deadzone.BALLISTIC_RESISTANCE.get(), ARMOR_RISK, -Config.num("risk_armor"), risk);
    }

    private static void mod(ServerPlayer p, Attribute attribute, UUID id, double amount, boolean on) {
        AttributeInstance a = p.getAttribute(attribute);
        if (a == null) return;
        AttributeModifier m = a.getModifier(id);
        if (!on) {
            if (m != null) a.removeModifier(id);
            return;
        }
        if (m != null && m.getAmount() == amount) return;
        if (m != null) a.removeModifier(id);
        a.addTransientModifier(new AttributeModifier(id, "deadzone ability", amount, AttributeModifier.Operation.MULTIPLY_TOTAL));
    }

    private static void sendHud(ServerPlayer p, State s, Loadout l, long now) {
        if (!ServerPlayNetworking.canSend(p, HUD)) return;
        FriendlyByteBuf buf = PacketByteBufs.create();
        buf.writeBoolean(true);
        for (int i = 0; i < 2; i++) {
            Skill skill = l.skill(i);
            buf.writeVarInt(skill == null ? 0 : skill.ordinal() + 1);
            buf.writeVarInt((int) Math.max(0, s.readyAt[i] - now));
            buf.writeVarInt(s.total[i]);
            boolean active = skill != null && switch (skill) {
                case ANCHOR -> s.anchor != null;
                case DECOY -> !s.decoys.isEmpty();
                case SNARE -> !s.snares.isEmpty();
                case BARRICADE -> !s.walls.isEmpty();
                case REMARK -> MARKS.values().stream().anyMatch(m -> m.owner.equals(p.getUUID()));
                case HELL_FIRE -> s.hellAt > 0;
                case CHARGE, GRAPPLE -> s.dash != null;
                default -> on(s, skill, now);
            };
            buf.writeByte(active ? ACTIVE : READY);
            buf.writeVarInt(skill == Skill.AVOID ? s.avoidCharges : 0);
        }
        ServerPlayNetworking.send(p, HUD, buf);
    }

    // ---- Hooks from the rest of the game ----

    /** Enemies can't target you at all (Avoid). */
    static boolean unseen(Gunman g, Player p) { return flag(p, Skill.AVOID); }

    /** Cloak: enemies can't see you, only hear you. */
    static boolean cloaked(Player p) { return flag(p, Skill.CLOAK); }

    /** Overclock: the held gun fires faster and can't reload until empty. */
    static boolean overclocked(LivingEntity e) { return e instanceof Player p && flag(p, Skill.OVERCLOCK); }

    static double overclockRate() { return 1 + Config.num("overclock_rate"); }

    /** How far enemies hear you compared with normal: 0 with Ghost Step, more with Bait. */
    static double noise(Player p) {
        if (flag(p, Skill.GHOST_STEP)) return 0;
        return flag(p, Skill.BAIT) ? Config.num("bait_noise") : 1;
    }

    private static boolean flag(Player p, Skill k) {
        State s = STATES.get(p.getUUID());
        return s != null && on(s, k, p.level().getGameTime());
    }

    /** From the TaCZ gunshot hook. */
    static void onShot(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        if (s == null) return;
        long now = p.level().getGameTime();
        s.patient = now - s.lastShot >= Config.num("patience_seconds") * 20;
        s.lastShot = now;
        s.firingUntil = now + 10;
        s.until[Skill.CLOAK.ordinal()] = Math.min(s.until[Skill.CLOAK.ordinal()], now); // firing gives you away
        s.until[Skill.GHOST_STEP.ordinal()] = Math.min(s.until[Skill.GHOST_STEP.ordinal()], now);
        listener(p).onShotFired(p, s);
    }

    /** From the TaCZ pre-hit hook: how much harder this bullet hits. */
    static float damageScale(ServerPlayer p, Entity hurt) {
        State s = STATES.get(p.getUUID());
        if (s == null) return 1;
        long now = p.level().getGameTime();
        float scale = Cards.damageOut(p) * listener(p).damageOut(p, s, hurt);
        if (hurt instanceof Gunman g) {
            if (equipped(Skill.REMARK) && marked(p, g)) {
                scale *= 1 + (float) Config.num("remark_damage");
                p.heal((float) Config.num("remark_heal"));
            }
            if (on(s, Skill.EXECUTE, now) && !g.downed() && g.getHealth() < g.getMaxHealth() * Config.num("execute_threshold")) {
                s.until[Skill.EXECUTE.ordinal()] = 0;
                s.executed = g.getUUID();
                g.noKnockdown(); // a real kill, not a knockdown
                scale *= 1000;
                fx(p.serverLevel(), ParticleTypes.CRIT, g.position(), 20, 0.3, 0.4);
            }
            if (on(s, Skill.PANIC_ROUND, now)) {
                s.until[Skill.PANIC_ROUND.ordinal()] = 0;
                for (Gunman ally : near(g, Config.num("panic_radius")))
                    if (ally != g) ally.panic(ticks("panic_seconds"), p.position());
                g.panic(ticks("panic_seconds"), p.position());
                fx(p.serverLevel(), ParticleTypes.NOTE, g.position().add(0, 1.5, 0), 8, 0.5, 0);
            }
        }
        return scale;
    }

    /** From GameEvents.onPlayerHurt: what's left of a hit after your abilities and passive. */
    static float onHurt(Player player, DamageSource source, float amount) {
        State s = STATES.get(player.getUUID());
        if (s == null || !(player instanceof ServerPlayer p) || source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return amount;
        long now = p.level().getGameTime();
        if (s.invulnerableUntil > now) return 0;
        if (on(s, Skill.AVOID, now) && source.getEntity() instanceof Gunman) return 0; // bullets pass through you
        amount *= Cards.damageIn(p);
        if (on(s, Skill.BAIT, now)) amount *= 1 - (float) Config.num("bait_reduction");
        Listener l = listener(p);
        l.onDamaged(p, s, source);
        return l.damageIn(p, s, source, amount);
    }

    private static void onKill(ServerPlayer p, Gunman g) {
        State s = STATES.get(p.getUUID());
        if (s == null) return;
        long now = p.level().getGameTime();
        boolean wasMarked = marked(p, g);
        unmark(g);
        if (Cards.killHeal(p) > 0) p.heal(Cards.killHeal(p));
        if (wasMarked && equipped(Skill.REMARK)) s.markSpeedUntil = now + ticks("remark_kill_speed_seconds");
        if (equipped(Skill.AVOID)) s.avoidCharges = Math.min((int) Config.num("avoid_max"), s.avoidCharges + 1);
        if (g.getUUID().equals(s.executed)) { // Execute gives back part of its cooldown
            s.executed = null;
            for (int i = 0; i < 2; i++)
                if (Loadout.get().skill(i) == Skill.EXECUTE)
                    s.readyAt[i] = Math.max(now, s.readyAt[i] - Math.round(s.total[i] * Config.num("execute_refund")));
        }
        listener(p).onKill(p, s, g, wasMarked);
    }

    // ---- Helpers ----

    private static List<Gunman> near(Entity e, double radius) {
        return e.level().getEntitiesOfClass(Gunman.class, e.getBoundingBox().inflate(radius), LivingEntity::isAlive);
    }

    /** The closest enemy the crosshair is on (with a little slack) and in sight. */
    private static Gunman aimed(ServerPlayer p) {
        Vec3 from = p.getEyePosition(), to = from.add(p.getViewVector(1).scale(TARGET_RANGE));
        return near(p, TARGET_RANGE).stream()
                .filter(g -> g.getBoundingBox().inflate(0.5).clip(from, to).isPresent() && p.hasLineOfSight(g))
                .min(Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
    }

    private static void move(ServerPlayer p, Vec3 to) {
        p.stopRiding();
        p.teleportTo(p.serverLevel(), to.x, to.y, to.z, p.getYRot(), p.getXRot());
        p.fallDistance = 0;
    }

    private static void puff(ServerLevel lvl, Vec3 at, ParticleOptions particle) {
        lvl.sendParticles(particle, at.x, at.y + 1, at.z, 30, 0.3, 0.6, 0.3, 0.02);
    }

    static void sound(ServerLevel lvl, Vec3 at, String name, float volume) {
        lvl.playSound(null, at.x, at.y, at.z, AbilitySounds.get(name), SoundSource.PLAYERS, volume, 0.94f + lvl.random.nextFloat() * 0.12f);
    }

    private static void vsound(ServerLevel lvl, Vec3 at, SoundEvent sound, float volume, float pitch) {
        lvl.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
    }

    private static void fx(ServerLevel lvl, ParticleOptions particle, Vec3 at, int count, double spread, double speed) {
        lvl.sendParticles(particle, at.x, at.y + 1, at.z, count, spread, spread, spread, speed);
    }

    /** A ring of particles on the ground, for landings and blasts. */
    private static void ring(ServerLevel lvl, ParticleOptions particle, Vec3 at, double radius, int count) {
        for (int i = 0; i < count; i++) {
            double a = i * Math.PI * 2 / count;
            lvl.sendParticles(particle, at.x + Math.cos(a) * radius, at.y + 0.1, at.z + Math.sin(a) * radius, 1, 0, 0.05, 0, 0.02);
        }
    }

    private Abilities() {}
}
