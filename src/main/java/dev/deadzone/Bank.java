package dev.deadzone;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Money. A balance per player, kept in the shared profile (Profile) so it follows you to every world and can't be lost in a raid.
 * Cash bills found in loot go straight into it (checked once a second). Shown on the HUD next to the compass.
 */
final class Bank {
    static final ResourceLocation PACKET = new ResourceLocation(Deadzone.MODID, "balance");

    static void register() {
        ServerTickEvents.END_SERVER_TICK.register(Bank::depositCash);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> sync(handler.player));
    }

    static long balance(ServerPlayer p) { return Data.get(p.server).balances.getOrDefault(p.getUUID(), 0L); }

    /** Adds (or with a negative amount, takes) money and tells the player's HUD. */
    static void add(ServerPlayer p, long amount) {
        Data d = Data.get(p.server);
        d.balances.merge(p.getUUID(), amount, Long::sum);
        d.setDirty();
        sync(p);
    }

    /** "+$25 Soldier bounty" on the action bar. */
    static void reward(ServerPlayer p, long amount, Component why) {
        if (amount <= 0) return;
        add(p, amount);
        RaidEvents.onMoney(p, amount);
        p.displayClientMessage(Component.literal("+" + format(amount) + " ").withStyle(ChatFormatting.GOLD).append(why.copy().withStyle(ChatFormatting.GRAY)), true);
    }

    static String format(long amount) { return String.format("$%,d", amount); }

    private static void depositCash(MinecraftServer server) {
        if (server.getTickCount() % 20 != 0) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            int bills = 0;
            for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
                ItemStack s = p.getInventory().getItem(i);
                if (s.is(Deadzone.CASH.get())) {
                    bills += s.getCount();
                    p.getInventory().setItem(i, ItemStack.EMPTY);
                }
            }
            if (bills > 0) reward(p, (long) bills * Shop.cashValue(), Component.translatable("deadzone.bank.cash"));
        }
    }

    static void sync(ServerPlayer p) {
        if (!ServerPlayNetworking.canSend(p, PACKET)) return;
        FriendlyByteBuf buf = PacketByteBufs.create();
        buf.writeLong(balance(p));
        ServerPlayNetworking.send(p, PACKET, buf);
    }

    static final class Data extends SavedData {
        final Map<UUID, Long> balances = new HashMap<>();

        static Data get(MinecraftServer server) {
            return Profile.get("bank", Data::load, Data::new); // shared by every world; server kept so callers don't change
        }

        static Data load(CompoundTag tag) {
            Data d = new Data();
            for (String k : tag.getAllKeys()) d.balances.put(UUID.fromString(k), tag.getLong(k));
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            balances.forEach((id, v) -> tag.putLong(id.toString(), v));
            return tag;
        }
    }

    private Bank() {}
}
