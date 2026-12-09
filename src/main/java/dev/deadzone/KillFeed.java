package dev.deadzone;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Server side of the kill feed: tells every client who killed what, with which weapon, from how far. */
final class KillFeed {
    static final ResourceLocation PACKET = new ResourceLocation(Deadzone.MODID, "kill");

    record Kill(Component killer, Component weapon, Component victim, float meters) {
        void write(FriendlyByteBuf buf) {
            buf.writeComponent(killer);
            buf.writeComponent(weapon);
            buf.writeComponent(victim);
            buf.writeFloat(meters);
        }

        static Kill read(FriendlyByteBuf buf) {
            return new Kill(buf.readComponent(), buf.readComponent(), buf.readComponent(), buf.readFloat());
        }

        /** "Killer [Weapon] Victim  34 m". The weapon is left out for bare-handed kills. */
        Component line() {
            MutableComponent line = killer.copy().withStyle(ChatFormatting.WHITE);
            if (!weapon.getString().isEmpty())
                line.append(Component.literal(" [").append(weapon).append("]").withStyle(ChatFormatting.GRAY));
            return line.append(" ").append(victim.copy().withStyle(ChatFormatting.RED))
                    .append(meters < 0 ? Component.empty() : Component.literal("  " + Math.round(meters) + " m").withStyle(ChatFormatting.YELLOW));
        }
    }

    static void register() {
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!(source.getEntity() instanceof ServerPlayer killer)) return;
            ItemStack held = killer.getMainHandItem();
            Kill kill = new Kill(Ranks.withBadge(Clans.named(killer), Ranks.tier(killer)), held.isEmpty() ? Component.empty() : held.getHoverName(),
                    entity.getDisplayName(), killer.distanceTo(entity));
            send(killer.server, kill);
        });
    }

    /** A line in the kill feed that isn't a kill (a boss showing up). */
    static void announce(net.minecraft.server.MinecraftServer server, Component text) {
        send(server, new Kill(text, Component.empty(), Component.empty(), -1));
    }

    private static void send(net.minecraft.server.MinecraftServer server, Kill kill) {
        for (ServerPlayer p : PlayerLookup.all(server)) {
            if (!ServerPlayNetworking.canSend(p, PACKET)) continue; // players without the mod
            FriendlyByteBuf buf = PacketByteBufs.create();
            kill.write(buf);
            ServerPlayNetworking.send(p, PACKET, buf);
        }
    }

    private KillFeed() {}
}
