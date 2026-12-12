package dev.deadzone;

import dev.deadzone.Contracts.Type;
import dev.deadzone.Enchanter.GunEnch;
import dev.deadzone.GameEvents.Tier;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * The quest giver on your base. One quest at a time: a bigger version of a daily contract (3x the target), paid either
 * in money or with a gun of Epic or Legendary rarity that has gun enchantments on it (its special abilities).
 * The reward is shown up front. Progress rides on Contracts.progress; the quest lives in the same profile file.
 */
final class Quests {
    static final List<Type> KINDS = List.of(Type.KILLS, Type.HEADSHOTS, Type.EXTRACT, Type.FAR_KILL, Type.BOSS);
    private static final String KEY = "quest";

    static int target(Type t, Random r) { return 3 * (t.min + r.nextInt(t.max - t.min + 1)); }

    private static CompoundTag mine(ServerPlayer p) {
        return Contracts.Data.get().players.computeIfAbsent(p.getUUID(), id -> new CompoundTag());
    }

    private static Type type(CompoundTag q) {
        try { return Type.valueOf(q.getString("type")); } catch (IllegalArgumentException e) { return Type.KILLS; }
    }

    private static String what(CompoundTag q) { return String.format(type(q).text, q.getInt("target")); }

    private static String prize(CompoundTag q) {
        return q.getString("reward").equals("money") ? Bank.format(q.getLong("money"))
                : "a " + q.getString("tier").toLowerCase() + " gun with special abilities";
    }

    /** Right-click: take a quest, check on it, or hand it in. */
    static void talk(ServerPlayer p) {
        CompoundTag me = mine(p);
        CompoundTag q = me.getCompound(KEY);
        if (q.isEmpty()) {
            Random r = new Random();
            Type t = KINDS.get(r.nextInt(KINDS.size()));
            int target = target(t, r);
            q = new CompoundTag();
            q.putString("type", t.name());
            q.putInt("target", target);
            q.putInt("progress", 0);
            if (r.nextBoolean()) {
                q.putString("reward", "money");
                q.putLong("money", t.payFor(target) * 2);
            } else {
                q.putString("reward", "gun");
                q.putString("tier", r.nextInt(5) < 2 ? "LEGENDARY" : "EPIC");
            }
            me.put(KEY, q);
            Contracts.Data.get().setDirty();
            say(p, "New quest: " + what(q), "Reward: " + prize(q));
            return;
        }
        int target = q.getInt("target"), progress = q.getInt("progress");
        if (progress < target) {
            say(p, "Quest: " + what(q) + " (" + progress + "/" + target + ")", "Reward: " + prize(q));
            return;
        }
        if (q.getString("reward").equals("money")) {
            Bank.reward(p, q.getLong("money"), Component.literal("Quest"));
        } else {
            ItemStack gun = gunReward(Tier.valueOf(q.getString("tier")), new Random());
            if (gun.isEmpty()) { // no gun pack loaded: pay the cash instead
                Bank.reward(p, type(q).payFor(target) * 2, Component.literal("Quest"));
            } else if (!p.getInventory().add(gun)) p.drop(gun, false);
        }
        me.remove(KEY);
        Contracts.Data.get().setDirty();
        say(p, "Quest done. Talk to me again for another.");
    }

    /** Called from Contracts.progress with the same events. */
    static void progress(ServerPlayer p, Type type, int amount) {
        CompoundTag q = mine(p).getCompound(KEY);
        if (q.isEmpty() || type(q) != type) return;
        int target = q.getInt("target"), before = q.getInt("progress");
        if (before >= target) return;
        q.putInt("progress", Math.min(target, before + amount));
        Contracts.Data.get().setDirty();
        if (before + amount >= target) say(p, "Quest done: " + what(q), "Hand it in at the quest giver on your base.");
    }

    /** A random gun of this rarity (needs a gun pack) with gun enchantments: one for Epic, two for Legendary. */
    static ItemStack gunReward(Tier tier, Random r) {
        List<Tacz.Gun> pool = new ArrayList<>(Tacz.guns(Set.of("pistol", "smg", "rifle", "shotgun", "dmr", "sniper", "mg")));
        Collections.shuffle(pool, r);
        for (Tacz.Gun g : pool) {
            ItemStack s = Tacz.gun(g.id(), g.fireMode(), g.mag());
            if (s.isEmpty() || Rarity.of(s) != tier) continue;
            List<GunEnch> abilities = new ArrayList<>(List.of(GunEnch.values()));
            Collections.shuffle(abilities, r);
            int n = tier == Tier.LEGENDARY ? 2 : 1;
            for (GunEnch e : abilities.subList(0, n)) Enchanter.addGunEnch(s, e, tier == Tier.LEGENDARY ? 3 : 2);
            return s;
        }
        return ItemStack.EMPTY;
    }

    private static void say(ServerPlayer p, String... lines) {
        for (String l : lines) p.sendSystemMessage(Component.literal(l).withStyle(ChatFormatting.GOLD));
    }

    private Quests() {}
}
