package dev.deadzone;

import dev.deadzone.GameEvents.Tier;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Three random passive cards, dealt at the launch beacon after you pick skills (a vertical roulette on the client; the
 * server decides what lands). They last the raid. Soldiers and bandits get cards too, from the subset that makes sense
 * for them (health, armor, damage dealt and taken, regen).
 */
final class Cards {
    static final ResourceLocation DEAL = new ResourceLocation(Deadzone.MODID, "cards_deal"),
            GO = new ResourceLocation(Deadzone.MODID, "cards_go");
    static final int HAND = 3;

    enum Stat { DAMAGE_OUT, DAMAGE_IN, MAX_HP, ARMOR, KILL_HEAL, REGEN, COOLDOWN, EXIT_TIME }

    /** value: HP / armor points / HP a second for the flat stats, a fraction (0.1 = 10%) for the rest. */
    enum Card {
        PADDED_VEST("Padded vest", Tier.COMMON, Stat.MAX_HP, 4),
        SHARP_ROUNDS("Sharp rounds", Tier.COMMON, Stat.DAMAGE_OUT, 0.05),
        THICK_COAT("Thick coat", Tier.COMMON, Stat.ARMOR, 2),
        FIRST_AID("First aid kit", Tier.COMMON, Stat.REGEN, 0.1),
        QUICK_HANDS("Quick hands", Tier.COMMON, Stat.COOLDOWN, 0.07),
        PACKED_LIGHT("Packed light", Tier.COMMON, Stat.EXIT_TIME, 0.1),

        HARD_SKIN("Hard skin", Tier.UNCOMMON, Stat.DAMAGE_IN, 0.05),
        ADRENALINE("Adrenaline", Tier.UNCOMMON, Stat.KILL_HEAL, 2),
        BIG_LUNGS("Big lungs", Tier.UNCOMMON, Stat.MAX_HP, 8),
        HOLLOW_POINTS("Hollow points", Tier.UNCOMMON, Stat.DAMAGE_OUT, 0.10),
        PLATE_CARRIER("Plate carrier", Tier.UNCOMMON, Stat.ARMOR, 4),
        STIM_DRIP("Stim drip", Tier.UNCOMMON, Stat.REGEN, 0.2),

        STEADY_RHYTHM("Steady rhythm", Tier.RARE, Stat.COOLDOWN, 0.15),
        KNOWN_ROUTE("Known route", Tier.RARE, Stat.EXIT_TIME, 0.2),
        COLD_NERVE("Cold nerve", Tier.RARE, Stat.DAMAGE_IN, 0.10),
        BLOODLUST("Bloodlust", Tier.RARE, Stat.KILL_HEAL, 4),
        IRON_BODY("Iron body", Tier.RARE, Stat.MAX_HP, 12),

        ARMOR_PIERCING("Armor piercing", Tier.EPIC, Stat.DAMAGE_OUT, 0.18),
        HEAVY_PLATE("Heavy plate", Tier.EPIC, Stat.ARMOR, 7),
        FIELD_SURGEON("Field surgeon", Tier.EPIC, Stat.REGEN, 0.4),
        OVERCLOCK("Overclock", Tier.EPIC, Stat.COOLDOWN, 0.25),

        UNTOUCHABLE("Untouchable", Tier.LEGENDARY, Stat.DAMAGE_IN, 0.20),
        FEAST("Feast", Tier.LEGENDARY, Stat.KILL_HEAL, 8),
        GHOST("Ghost", Tier.LEGENDARY, Stat.EXIT_TIME, 0.4);

        final String title;
        final Tier tier;
        final Stat stat;
        final double value;

        Card(String title, Tier tier, Stat stat, double value) {
            this.title = title;
            this.tier = tier;
            this.stat = stat;
            this.value = value;
        }

        private static final EnumSet<Stat> NPC = EnumSet.of(Stat.MAX_HP, Stat.ARMOR, Stat.DAMAGE_IN, Stat.DAMAGE_OUT, Stat.REGEN);

        boolean npc() { return NPC.contains(stat); }

        String about() {
            int pct = (int) Math.round(value * 100);
            return switch (stat) {
                case MAX_HP -> "+" + (int) value + " max HP";
                case ARMOR -> "+" + (int) value + " armor";
                case KILL_HEAL -> "Each kill heals " + (int) value + " HP";
                case REGEN -> "Regain " + value + " HP a second";
                case DAMAGE_OUT -> pct + "% more gun damage";
                case DAMAGE_IN -> pct + "% less damage taken";
                case COOLDOWN -> "Skill cooldowns " + pct + "% shorter";
                case EXIT_TIME -> "Extracting takes " + pct + "% less time";
            };
        }
    }

    private record Pending(List<Card> cards, BlockPos beacon) {}

    private static final Map<UUID, Pending> PENDING = new HashMap<>();
    private static final Map<UUID, List<Card>> ACTIVE = new HashMap<>();
    private static final UUID HP_ID = UUID.fromString("0d6f3a1e-8c42-4b57-9e1a-2f6b7c9d4e21"),
            ARMOR_ID = UUID.fromString("0d6f3a1e-8c42-4b57-9e1a-2f6b7c9d4e22");

    static void register() {
        ServerPlayNetworking.registerGlobalReceiver(GO, (server, p, handler, buf, sender) -> server.execute(() -> {
            Pending pending = PENDING.get(p.getUUID());
            if (pending != null) Abilities.go(p, pending.beacon);
        }));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            PENDING.clear();
            ACTIVE.clear();
        });
    }

    /** Weighted by tier, no repeats. */
    static List<Card> roll(RandomSource r, int n, boolean npcOnly) {
        List<Card> pool = new ArrayList<>();
        for (Card c : Card.values()) if (!npcOnly || c.npc()) pool.add(c);
        List<Card> out = new ArrayList<>();
        while (out.size() < n && !pool.isEmpty()) {
            int total = pool.stream().mapToInt(c -> c.tier.weight).sum(), pick = r.nextInt(total);
            for (Card c : pool) if ((pick -= c.tier.weight) < 0) {
                out.add(c);
                pool.remove(c);
                break;
            }
        }
        return out;
    }

    /**
     * Deal a hand and open the roulette. A hand is kept until the raid starts, so closing the screen and coming back
     * doesn't reroll it. False if the player can't see the screen (no client mod): launch straight away.
     */
    static boolean offer(ServerPlayer p, BlockPos beacon) {
        if (!ServerPlayNetworking.canSend(p, DEAL)) return false;
        Pending old = PENDING.get(p.getUUID());
        Pending pending = old != null && old.beacon.equals(beacon) ? old : new Pending(roll(p.getRandom(), HAND, false), beacon);
        PENDING.put(p.getUUID(), pending);
        FriendlyByteBuf buf = PacketByteBufs.create();
        buf.writeVarInt(pending.cards.size());
        for (Card c : pending.cards) buf.writeVarInt(c.ordinal());
        ServerPlayNetworking.send(p, DEAL, buf);
        return true;
    }

    /** From Abilities.start: the raid began, the pending hand is now yours. */
    static void begin(ServerPlayer p) {
        Pending pending = PENDING.remove(p.getUUID());
        if (pending != null) ACTIVE.put(p.getUUID(), pending.cards);
        apply(p);
        for (Card c : hand(p)) p.displayClientMessage(net.minecraft.network.chat.Component.literal(c.title + ": " + c.about()).withStyle(c.tier.color), false);
    }

    static void end(ServerPlayer p) {
        ACTIVE.remove(p.getUUID());
        remove(p, Attributes.MAX_HEALTH, HP_ID);
        remove(p, Attributes.ARMOR, ARMOR_ID);
    }

    /** Health and armor are attribute modifiers, which don't survive a relog: put them back every tick. */
    static void apply(ServerPlayer p) {
        List<Card> hand = hand(p);
        if (hand.isEmpty()) return;
        add(p, Attributes.MAX_HEALTH, HP_ID, sum(hand, Stat.MAX_HP));
        add(p, Attributes.ARMOR, ARMOR_ID, sum(hand, Stat.ARMOR));
    }

    /** From Abilities.tick, once a second while the raid runs. */
    static void regen(ServerPlayer p) {
        double hp = sum(hand(p), Stat.REGEN);
        if (hp > 0 && p.getHealth() < p.getMaxHealth()) p.heal((float) hp);
    }

    static List<Card> hand(Player p) { return ACTIVE.getOrDefault(p.getUUID(), List.of()); }

    static float damageOut(Player p) { return (float) product(hand(p), Stat.DAMAGE_OUT, 1); }

    static float damageIn(Player p) { return (float) product(hand(p), Stat.DAMAGE_IN, -1); }

    static float killHeal(Player p) { return (float) sum(hand(p), Stat.KILL_HEAL); }

    static double cooldown(Player p) { return product(hand(p), Stat.COOLDOWN, -1); }

    static double exitTime(Player p) { return product(hand(p), Stat.EXIT_TIME, -1); }

    // ---- Enemies ----

    /** Soldiers and bandits: one card each, a boss gets two more. Health and armor are saved with the entity. */
    static void dealNpc(Gunman g, int n) {
        for (Card c : roll(g.getRandom(), n, true)) {
            g.cards.add(c);
            if (c.stat == Stat.MAX_HP) addPermanent(g, Attributes.MAX_HEALTH, c);
            if (c.stat == Stat.ARMOR) addPermanent(g, Attributes.ARMOR, c);
        }
    }

    private static void addPermanent(Gunman g, Attribute attribute, Card c) {
        AttributeInstance a = g.getAttribute(attribute);
        if (a != null) a.addPermanentModifier(new AttributeModifier(UUID.nameUUIDFromBytes(("deadzone card " + c.name()).getBytes()),
                "deadzone card " + c.name(), c.value, AttributeModifier.Operation.ADDITION));
    }

    static float npcIn(Gunman g) { return (float) product(g.cards, Stat.DAMAGE_IN, -1); }

    static float npcOut(Gunman g) { return (float) product(g.cards, Stat.DAMAGE_OUT, 1); }

    static void npcRegen(Gunman g) {
        double hp = sum(g.cards, Stat.REGEN);
        if (hp > 0 && g.getHealth() < g.getMaxHealth()) g.heal((float) hp);
    }

    // ---- Helpers ----

    private static double sum(List<Card> cards, Stat stat) {
        double v = 0;
        for (Card c : cards) if (c.stat == stat) v += c.value;
        return v;
    }

    /** sign +1: each card multiplies by (1 + value); -1: by (1 - value). */
    private static double product(List<Card> cards, Stat stat, int sign) {
        double v = 1;
        for (Card c : cards) if (c.stat == stat) v *= 1 + sign * c.value;
        return v;
    }

    private static void add(ServerPlayer p, Attribute attribute, UUID id, double amount) {
        AttributeInstance a = p.getAttribute(attribute);
        if (a == null || amount <= 0) return;
        AttributeModifier m = a.getModifier(id);
        if (m != null && m.getAmount() == amount) return;
        a.removeModifier(id);
        a.addTransientModifier(new AttributeModifier(id, "deadzone cards", amount, AttributeModifier.Operation.ADDITION));
    }

    private static void remove(ServerPlayer p, Attribute attribute, UUID id) {
        AttributeInstance a = p.getAttribute(attribute);
        if (a != null) a.removeModifier(id);
    }

    private Cards() {}
}
