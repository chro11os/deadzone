package dev.deadzone;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Two skills and a passive, picked at the launch beacon and fixed for the raid. Skills only work during a raid.
 * Everything runs on the server except the loadout screen, the keys, the HUD and the disguise skin (AbilityClient).
 * Cooldowns are in deadzone-common.toml; the other numbers are the constants below.
 */
final class Abilities {
    static final ResourceLocation OPEN = new ResourceLocation(Deadzone.MODID, "ability_open"),
            DEPLOY = new ResourceLocation(Deadzone.MODID, "ability_deploy"),
            USE = new ResourceLocation(Deadzone.MODID, "ability_use"),
            HUD = new ResourceLocation(Deadzone.MODID, "ability_hud"),
            DISGUISE = new ResourceLocation(Deadzone.MODID, "ability_disguise");

    enum Skill {
        REWIND("Rewind", "Go back to where you were 4s ago, with the health you had then.", 25),
        SWAP("Swap", "Trade places with the enemy under your crosshair.", 20),
        YANK("Yank", "Drag the enemy under your crosshair to your feet.", 20),
        ANCHOR("Anchor", "Drop a marker. Press again within 30s to snap back to it.", 20),
        SLAM("Slam", "In mid-air: dive. Landing hurts and stuns everyone nearby.", 15),
        DISGUISE("Disguise", "Wear your last kill's skin for 12s. Shooting or getting close blows it.", 40),
        TURNCOAT("Turncoat", "The enemy under your crosshair fights for you for 8s.", 45),
        HOLOGRAM("Hologram", "A copy of you runs forward and draws fire for 8s.", 25),
        FALSE_FLARE("False flare", "Fake an extraction flare where you aim. Enemies converge on it.", 25),
        BAIT_CRATE("Bait crate", "A fake loot crate that explodes when an enemy walks up.", 30),
        DEBT("Debt", "No damage for 5s, then it all lands at once. Each kill erases 6.", 40),
        BLOOD_ROUNDS("Blood rounds", "Pay 6 HP for 60% more gun damage for 5s.", 30),
        ONE_BULLET("One bullet", "Next shot hits 4x as hard. Miss and you lose 6 HP.", 25),
        DOUBLE_OR_NOTHING("Double or nothing", "Next enemy crate: two tiers better, or no crate.", 45),
        SEND_HOME("Send home", "Once per raid: the item in your hand goes to base, even if you die.", 0);

        final String title, about;
        final int cooldown; // seconds, default

        Skill(String title, String about, int cooldown) {
            this.title = title;
            this.about = about;
            this.cooldown = cooldown;
        }
    }

    enum Passive {
        THICK_SKIN("Thick skin", "4 more max HP."),
        LIGHT_FEET("Light feet", "Enemies behind you hear you from half as far."),
        VAMPIRE("Vampire", "Each kill heals 4 HP."),
        SCAVENGER("Scavenger", "Enemy crates roll their tier once more and keep the better one."),
        RECHARGE("Recharge", "Skill cooldowns are 20% shorter."),
        QUICK_EXIT("Quick exit", "Extracting takes 40% less time.");

        final String title, about;

        Passive(String title, String about) {
            this.title = title;
            this.about = about;
        }
    }

    private static final int REWIND_TICKS = 80, ANCHOR_TICKS = 600, DISGUISE_TICKS = 240, TURNCOAT_TICKS = 160,
            DEBT_TICKS = 100, BLOOD_TICKS = 100, ONE_BULLET_TICKS = 160, MISS_TICKS = 10;
    private static final float DEBT_PER_KILL = 6, BLOOD_COST = 6, BLOOD_SCALE = 1.6f, ONE_BULLET_SCALE = 4, MISS_COST = 6;
    private static final double TARGET_RANGE = 48, SLAM_RADIUS = 6;
    private static final UUID THICK = UUID.fromString("0d6f3a1e-8c42-4b57-9e1a-2f6b7c9d4e10");

    /** HUD slot states besides the cooldown. */
    static final byte READY = 0, ACTIVE = 1, SPENT = 2;

    private record Moment(Vec3 pos, float health) {}

    /** What's going on with one player this raid. Times are game ticks; 0 or past means off. Not saved: quitting resets skills. */
    private static final class State {
        final long[] readyAt = new long[2];
        final int[] total = new int[2];
        final Deque<Moment> history = new ArrayDeque<>();
        Vec3 anchor;
        long anchorUntil, slamAt, disguiseUntil, debtUntil, bloodUntil, oneUntil, shotAt, hitAt;
        float owed;
        boolean doubleArmed, sentHome;
        // the last enemy you killed, for Disguise
        boolean skinBandit;
        UUID skinId;
        String skinName;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();

    private static State state(Player p) { return STATES.computeIfAbsent(p.getUUID(), k -> new State()); }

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

    /** Items sent home, saved with the world until they're handed back. */
    static final class Stash extends SavedData {
        private final ListTag items = new ListTag();

        static Stash get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(tag -> {
                Stash s = new Stash();
                s.items.addAll(tag.getList("Items", Tag.TAG_COMPOUND));
                return s;
            }, Stash::new, Deadzone.MODID + "_stash");
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            tag.put("Items", items);
            return tag;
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
        ServerTickEvents.END_SERVER_TICK.register(Abilities::tick);
        ServerLivingEntityEvents.AFTER_DEATH.register((dead, source) -> {
            if (dead instanceof Gunman g && source.getEntity() instanceof ServerPlayer p) onKill(p, g);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> STATES.clear());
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
        Extraction.launch(p, bed.get());
    }

    /** From Extraction: a raid just started. */
    static void start(ServerPlayer p) {
        end(p);
        STATES.put(p.getUUID(), new State());
        applyPassive(p);
        p.setHealth(p.getMaxHealth());
        passiveCue(p);
    }

    /** The raid-start cue for the picked passive: a sound and a small burst around you. */
    private static void passiveCue(ServerPlayer p) {
        ServerLevel lvl = p.serverLevel();
        Passive passive = Passive.values()[Loadout.get().passive];
        switch (passive) {
            case THICK_SKIN -> fx(lvl, ParticleTypes.HEART, p.position(), 5, 0.4, 0);
            case LIGHT_FEET -> fx(lvl, ParticleTypes.CLOUD, p.position().subtract(0, 0.9, 0), 12, 0.3, 0.02);
            case VAMPIRE -> fx(lvl, ParticleTypes.DAMAGE_INDICATOR, p.position(), 6, 0.3, 0.1);
            case SCAVENGER -> fx(lvl, ParticleTypes.HAPPY_VILLAGER, p.position(), 10, 0.4, 0);
            case RECHARGE -> fx(lvl, ParticleTypes.ELECTRIC_SPARK, p.position(), 14, 0.4, 0.2);
            case QUICK_EXIT -> fx(lvl, ParticleTypes.POOF, p.position().subtract(0, 0.9, 0), 10, 0.3, 0.1);
        }
        sound(lvl, p.position(), switch (passive) {
            case THICK_SKIN -> "pa_thick";
            case LIGHT_FEET -> "pa_light";
            case VAMPIRE -> "pa_vampire";
            case SCAVENGER -> "pa_scavenger";
            case RECHARGE -> "pa_recharge";
            case QUICK_EXIT -> "pa_quick";
        }, 0.7f);
    }

    /** From GameEvents: Scavenger just bumped a crate to a better tier. */
    static void scavenged(Player killer, Vec3 at) {
        if (killer.level() instanceof ServerLevel lvl) {
            fx(lvl, ParticleTypes.HAPPY_VILLAGER, at, 10, 0.4, 0);
            sound(lvl, at, "pa_scavenger", 0.8f);
        }
    }

    /** From Extraction: the quick exit countdown started. */
    static void quickExitCue(ServerPlayer p) {
        sound(p.serverLevel(), p.position(), "pa_quick", 0.7f);
    }

    /** From Extraction: the raid is over (extracted or died). */
    static void end(ServerPlayer p) {
        STATES.remove(p.getUUID());
        AttributeInstance health = p.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) health.removeModifier(THICK);
        sendDisguise(p, null);
        if (ServerPlayNetworking.canSend(p, HUD)) {
            FriendlyByteBuf buf = PacketByteBufs.create();
            buf.writeBoolean(false);
            ServerPlayNetworking.send(p, HUD, buf);
        }
    }

    private static void applyPassive(ServerPlayer p) {
        AttributeInstance health = p.getAttribute(Attributes.MAX_HEALTH);
        if (health != null && Loadout.get().passive == Passive.THICK_SKIN.ordinal() && health.getModifier(THICK) == null)
            health.addTransientModifier(new AttributeModifier(THICK, "deadzone thick skin", 4, AttributeModifier.Operation.ADDITION));
    }

    // ---- Using skills ----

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
        if (skill == Skill.SEND_HOME && s.sentHome) return;
        String problem = activate(p, s, skill, now);
        if (problem != null) {
            p.displayClientMessage(Component.literal(problem).withStyle(ChatFormatting.RED), true);
            return;
        }
        startCooldown(s, slot, skill, now);
    }

    private static void startCooldown(State s, int slot, Skill skill, long now) {
        if (skill == Skill.SEND_HOME) return;
        int ticks = Config.COOLDOWNS.get(skill).get() * 20;
        if (Loadout.get().passive == Passive.RECHARGE.ordinal()) ticks = ticks * 4 / 5;
        s.total[slot] = ticks;
        s.readyAt[slot] = now + ticks;
    }

    /** Does the skill. Returns why it can't be used right now (no cooldown spent), or null when it worked. */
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
            case YANK -> {
                Gunman g = aimed(p);
                if (g == null) return "No enemy under your crosshair";
                Vec3 ahead = Vec3.directionFromRotation(0, p.getYRot());
                Vec3 to = null;
                for (double d : new double[]{2.5, 1.5}) {
                    Vec3 at = p.position().add(ahead.scale(d));
                    if (lvl.noCollision(g, g.getBoundingBox().move(at.subtract(g.position())))) {
                        to = at;
                        break;
                    }
                }
                if (to == null) return "No room in front of you";
                puff(lvl, g.position(), ParticleTypes.POOF);
                g.getNavigation().stop();
                g.teleportTo(to.x, to.y, to.z);
                g.stun(30);
                lvl.sendParticles(ParticleTypes.CRIT, to.x, to.y + 1, to.z, 20, 0.3, 0.5, 0.3, 0.3);
                sound(lvl, to, "sk_yank", 1f);
            }
            case ANCHOR -> {
                puff(lvl, p.position(), ParticleTypes.REVERSE_PORTAL);
                move(p, s.anchor);
                fx(lvl, ParticleTypes.REVERSE_PORTAL, s.anchor, 30, 0.3, 0.1);
                sound(lvl, s.anchor, "sk_anchor_snap", 1f);
                s.anchor = null;
            }
            case SLAM -> {
                if (p.onGround() || p.isInWater() || p.isPassenger()) return "Slam only works in mid-air";
                s.slamAt = now;
                p.connection.send(new ClientboundSetEntityMotionPacket(p.getId(), new Vec3(0, -2.5, 0)));
                sound(lvl, p.position(), "sk_slam_dive", 1f);
            }
            case DISGUISE -> {
                if (s.skinId == null) return "Kill someone first: you have no skin to wear";
                s.disguiseUntil = now + DISGUISE_TICKS;
                sendDisguise(p, s);
                for (Gunman g : near(p, 128)) if (g.getTarget() == p && disguised(g, p)) g.setTarget(null);
                fx(lvl, ParticleTypes.LARGE_SMOKE, p.position(), 25, 0.35, 0.02);
                sound(lvl, p.position(), "sk_disguise", 1f);
            }
            case TURNCOAT -> {
                Gunman g = aimed(p);
                if (g == null) return "No enemy under your crosshair";
                if (g.boss() || g.downed()) return "That one won't turn";
                g.turn(TURNCOAT_TICKS);
                g.addEffect(new MobEffectInstance(MobEffects.GLOWING, TURNCOAT_TICKS, 0, false, false));
                fx(lvl, ParticleTypes.ANGRY_VILLAGER, g.position().add(0, 0.8, 0), 6, 0.4, 0);
                fx(lvl, ParticleTypes.WITCH, g.position(), 25, 0.4, 0.1);
                sound(lvl, g.position(), "sk_turncoat", 1f);
            }
            case HOLOGRAM -> {
                Hologram h = Deadzone.HOLOGRAM.get().create(lvl);
                if (h == null) return "Can't place a hologram here";
                h.moveTo(p.getX(), p.getY(), p.getZ(), p.getYRot(), 0);
                for (EquipmentSlot slot : EquipmentSlot.values()) h.setItemSlot(slot, p.getItemBySlot(slot).copy());
                h.setCustomName(p.getName());
                lvl.addFreshEntity(h);
                for (Gunman g : near(p, 48)) if (!g.turned() && g.hasLineOfSight(h)) g.setTarget(h);
                fx(lvl, ParticleTypes.ENCHANT, p.position(), 40, 0.5, 0.5);
                sound(lvl, p.position(), "sk_hologram", 1f);
            }
            case FALSE_FLARE -> {
                Vec3 at = p.pick(64, 1, false).getLocation();
                lvl.playSound(null, at.x, at.y, at.z, AbilitySounds.get("sk_flare"), SoundSource.PLAYERS, 4f, 1f);
                lvl.sendParticles(ParticleTypes.FIREWORK, at.x, at.y + 3, at.z, 40, 0.4, 2, 0.4, 0.1);
                for (Gunman g : lvl.getEntitiesOfClass(Gunman.class, new net.minecraft.world.phys.AABB(at, at).inflate(96))) g.lure(at);
            }
            case BAIT_CRATE -> {
                HitResult hit = p.pick(24, 1, false);
                if (hit.getType() == HitResult.Type.MISS) return "Aim at a surface closer to you";
                Vec3 at = hit.getLocation().subtract(p.getViewVector(1).scale(0.4)); // just off the face you aimed at
                LootBox box = GameEvents.placeBox(lvl, at.x, at.y + 0.1, at.z, GameEvents.Tier.EPIC, java.util.List.of(), false);
                if (box == null) return "Can't place a crate here";
                box.bait(p);
                sound(lvl, at, "sk_bait", 0.8f);
            }
            case DEBT -> {
                s.debtUntil = now + DEBT_TICKS;
                s.owed = 0;
                fx(lvl, ParticleTypes.SOUL_FIRE_FLAME, p.position(), 20, 0.4, 0.02);
                sound(lvl, p.position(), "sk_debt", 0.8f);
            }
            case BLOOD_ROUNDS -> {
                if (p.getHealth() <= BLOOD_COST) return "Not enough health";
                p.setHealth(p.getHealth() - BLOOD_COST);
                s.bloodUntil = now + BLOOD_TICKS;
                fx(lvl, new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.7f, 0.02f, 0.02f), 1.3f), p.position(), 30, 0.4, 0);
                sound(lvl, p.position(), "sk_blood", 0.8f);
            }
            case ONE_BULLET -> {
                s.oneUntil = now + ONE_BULLET_TICKS;
                s.shotAt = s.hitAt = 0;
                fx(lvl, ParticleTypes.ELECTRIC_SPARK, p.position(), 15, 0.3, 0.2);
                sound(lvl, p.position(), "sk_one_arm", 0.8f);
            }
            case DOUBLE_OR_NOTHING -> {
                if (s.doubleArmed) return "Already riding on your next crate";
                s.doubleArmed = true;
                fx(lvl, ParticleTypes.WAX_ON, p.position(), 15, 0.4, 0.3);
                sound(lvl, p.position(), "sk_double_arm", 0.8f);
            }
            case SEND_HOME -> {
                ItemStack held = p.getMainHandItem();
                if (held.isEmpty()) return "Your hand is empty";
                Stash stash = Stash.get(p.server);
                stash.items.add(held.save(new CompoundTag()));
                stash.setDirty();
                p.displayClientMessage(Component.literal("Sent home: ").append(held.getHoverName()).withStyle(ChatFormatting.GOLD), true);
                p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                s.sentHome = true;
                fx(lvl, ParticleTypes.END_ROD, p.position(), 25, 0.3, 0.15);
                sound(lvl, p.position(), "sk_home", 1f);
            }
        }
        return null;
    }

    // ---- Per tick ----

    private static void tick(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!p.isAlive()) continue;
            if (!Extraction.inRaid(p)) {
                if (p.tickCount % 20 == 0) deliver(p);
                continue;
            }
            State s = state(p);
            applyPassive(p); // the modifier is transient: put it back after a relog
            long now = p.level().getGameTime();
            Loadout l = Loadout.get();

            if (l.skill(0) == Skill.REWIND || l.skill(1) == Skill.REWIND) {
                s.history.addLast(new Moment(p.position(), p.getHealth()));
                while (s.history.size() > REWIND_TICKS) s.history.removeFirst();
            }
            if (s.anchor != null) {
                if (now >= s.anchorUntil) { // unused: it fades and goes on cooldown
                    s.anchor = null;
                    for (int i = 0; i < 2; i++) if (l.skill(i) == Skill.ANCHOR) startCooldown(s, i, Skill.ANCHOR, now);
                } else if (p.tickCount % 5 == 0)
                    p.serverLevel().sendParticles(ParticleTypes.END_ROD, s.anchor.x, s.anchor.y + 0.2, s.anchor.z, 2, 0.15, 0.3, 0.15, 0.01);
            }
            if (s.slamAt > 0 && now > s.slamAt + 1) {
                if (p.onGround()) {
                    s.slamAt = 0;
                    slam(p);
                } else if (p.isInWater() || now > s.slamAt + 60) s.slamAt = 0;
            }
            if (s.disguiseUntil > 0 && now >= s.disguiseUntil) endDisguise(p, s);
            if (s.debtUntil > 0 && now >= s.debtUntil) collect(p, s);
            if (s.shotAt > 0 && now >= s.shotAt + MISS_TICKS) { // fired and nothing was hit
                if (s.hitAt == 0) {
                    p.setHealth(Math.max(1, p.getHealth() - MISS_COST));
                    p.displayClientMessage(Component.literal("Missed").withStyle(ChatFormatting.RED), true);
                    fx(p.serverLevel(), ParticleTypes.SMOKE, p.position(), 15, 0.3, 0.02);
                    sound(p.serverLevel(), p.position(), "sk_one_miss", 0.8f);
                }
                s.oneUntil = s.shotAt = s.hitAt = 0;
            }
            if (p.tickCount % 4 == 0) sendHud(p, s, l, now);
        }
    }

    private static void deliver(ServerPlayer p) {
        Stash stash = Stash.get(p.server);
        if (stash.items.isEmpty()) return;
        for (int i = 0; i < stash.items.size(); i++) {
            ItemStack stack = ItemStack.of(stash.items.getCompound(i));
            p.displayClientMessage(Component.literal("Waiting at base: ").append(stack.getHoverName()).withStyle(ChatFormatting.GOLD), false);
            if (!p.getInventory().add(stack)) p.drop(stack, false);
        }
        stash.items.clear();
        stash.setDirty();
    }

    private static void slam(ServerPlayer p) {
        ServerLevel lvl = p.serverLevel();
        for (Gunman g : near(p, SLAM_RADIUS)) {
            if (g.turned() || g.distanceTo(p) > SLAM_RADIUS) continue;
            g.hurt(lvl.damageSources().playerAttack(p), 12);
            g.stun(40);
            g.knockback(1.2, p.getX() - g.getX(), p.getZ() - g.getZ());
        }
        lvl.sendParticles(ParticleTypes.EXPLOSION, p.getX(), p.getY() + 0.2, p.getZ(), 6, 2, 0.1, 2, 0);
        ring(lvl, ParticleTypes.CLOUD, p.position(), SLAM_RADIUS * 0.6, 24);
        ring(lvl, ParticleTypes.CRIT, p.position(), SLAM_RADIUS, 36);
        sound(lvl, p.position(), "sk_slam_hit", 1.3f);
    }

    private static void collect(ServerPlayer p, State s) {
        float owed = s.owed;
        s.debtUntil = 0;
        s.owed = 0;
        if (owed <= 0) return;
        p.invulnerableTime = 0;
        fx(p.serverLevel(), ParticleTypes.DAMAGE_INDICATOR, p.position(), 12, 0.3, 0.1);
        sound(p.serverLevel(), p.position(), "sk_debt_collect", 1f);
        p.hurt(p.damageSources().magic(), owed); // already reduced by armor when it was taken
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
                case DISGUISE -> s.disguiseUntil > now;
                case DEBT -> s.debtUntil > now;
                case BLOOD_ROUNDS -> s.bloodUntil > now;
                case ONE_BULLET -> s.oneUntil > now;
                case DOUBLE_OR_NOTHING -> s.doubleArmed;
                default -> false;
            };
            buf.writeByte(skill == Skill.SEND_HOME && s.sentHome ? SPENT : active ? ACTIVE : READY);
        }
        buf.writeVarInt((int) Math.ceil(s.owed));
        ServerPlayNetworking.send(p, HUD, buf);
    }

    // ---- Hooks ----

    /** Enemies don't recognise a disguised player unless close; higher ranks see through from further. */
    static boolean disguised(Gunman g, Player p) {
        State s = STATES.get(p.getUUID());
        return s != null && s.disguiseUntil > p.level().getGameTime() && g.distanceTo(p) > 4 + 6f * Math.max(0, g.rank()) / Ranks.TOP;
    }

    private static void endDisguise(ServerPlayer p, State s) {
        s.disguiseUntil = 0;
        sendDisguise(p, null);
    }

    private static void sendDisguise(ServerPlayer p, State s) {
        if (!ServerPlayNetworking.canSend(p, DISGUISE)) return;
        FriendlyByteBuf buf = PacketByteBufs.create();
        buf.writeBoolean(s != null);
        if (s != null) {
            buf.writeBoolean(s.skinBandit);
            buf.writeUUID(s.skinId);
            buf.writeUtf(s.skinName);
        }
        ServerPlayNetworking.send(p, DISGUISE, buf);
    }

    /** From the TaCZ gunshot hook. */
    static void onShot(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        if (s == null) return;
        long now = p.level().getGameTime();
        if (s.disguiseUntil > now) endDisguise(p, s);
        if (s.oneUntil > now && s.shotAt == 0) s.shotAt = now;
    }

    /** From the TaCZ pre-hit hook: how much harder this bullet hits. */
    static float damageScale(ServerPlayer p, Entity hurt) {
        State s = STATES.get(p.getUUID());
        if (s == null) return 1;
        long now = p.level().getGameTime();
        float scale = s.bloodUntil > now ? BLOOD_SCALE : 1;
        // Only the first thing hit gets the One bullet bonus; every pellet landing that same tick counts.
        if (s.shotAt > 0 && hurt instanceof Gunman && (s.hitAt == 0 || s.hitAt == now)) {
            s.hitAt = now;
            scale *= ONE_BULLET_SCALE;
        }
        return scale;
    }

    /** From GameEvents.onPlayerHurt: while in debt the hit is written down instead of taken. */
    static float onHurt(Player p, DamageSource source, float amount) {
        State s = STATES.get(p.getUUID());
        if (s == null || s.debtUntil <= p.level().getGameTime() || source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return amount;
        s.owed += source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_ARMOR) ? amount
                : CombatRules.getDamageAfterAbsorb(amount, p.getArmorValue(), (float) p.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
        return 0;
    }

    private static void onKill(ServerPlayer p, Gunman g) {
        State s = STATES.get(p.getUUID());
        if (s == null) return;
        s.skinBandit = g.bandit();
        s.skinId = g.getUUID();
        s.skinName = g.skin();
        s.owed = Math.max(0, s.owed - DEBT_PER_KILL);
        if (has(p, Passive.VAMPIRE)) {
            p.heal(4);
            fx(p.serverLevel(), ParticleTypes.HEART, p.position(), 3, 0.3, 0);
            fx(p.serverLevel(), ParticleTypes.DAMAGE_INDICATOR, g.position(), 4, 0.2, 0.1);
            sound(p.serverLevel(), p.position(), "pa_vampire", 0.5f);
        }
    }

    /** Double or nothing, for the crate about to drop: 0 = not riding on it, 1 = won, -1 = lost. */
    static int gamble(Player p) {
        State s = STATES.get(p.getUUID());
        if (s == null || !s.doubleArmed) return 0;
        s.doubleArmed = false;
        boolean won = p.getRandom().nextBoolean();
        if (p.level() instanceof ServerLevel lvl) {
            fx(lvl, won ? ParticleTypes.TOTEM_OF_UNDYING : ParticleTypes.SMOKE, p.position(), 20, 0.4, 0.2);
            sound(lvl, p.position(), won ? "sk_double_win" : "sk_double_lose", 1f);
        }
        p.displayClientMessage(Component.literal(won ? "Double: that crate is better" : "Nothing: no crate")
                .withStyle(won ? ChatFormatting.GOLD : ChatFormatting.RED), true);
        return won ? 1 : -1;
    }

    // ---- Helpers ----

    private static java.util.List<Gunman> near(Player p, double radius) {
        return p.level().getEntitiesOfClass(Gunman.class, p.getBoundingBox().inflate(radius), LivingEntity::isAlive);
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
