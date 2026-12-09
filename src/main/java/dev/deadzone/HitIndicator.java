package dev.deadzone;

import com.mojang.math.Axis;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Red arcs around the crosshair pointing at whatever just hurt you. The server sends the attacker's position;
 * the client keeps pointing at that spot as you turn, so you can swing toward it.
 */
final class HitIndicator {
    static final ResourceLocation PACKET = new ResourceLocation(Deadzone.MODID, "hit");

    record Hit(double x, double z) {
        void write(FriendlyByteBuf buf) { buf.writeDouble(x); buf.writeDouble(z); }
        static Hit read(FriendlyByteBuf buf) { return new Hit(buf.readDouble(), buf.readDouble()); }
    }

    static final class Server {
        /** Called from GameEvents.onPlayerHurt. */
        static void onHurt(ServerPlayer player, DamageSource source) {
            // Prefer the shooter over the bullet: the bullet is already next to you when it hits.
            Entity attacker = source.getEntity();
            Vec3 from = attacker != null && attacker != player ? attacker.position() : source.getSourcePosition();
            if (from == null || !ServerPlayNetworking.canSend(player, PACKET)) return; // falling, starving, etc. have no direction
            FriendlyByteBuf buf = PacketByteBufs.create();
            new Hit(from.x, from.z).write(buf);
            ServerPlayNetworking.send(player, PACKET, buf);
        }
    }

    /** Client half; only touched from DeadzoneClient, so its client-only imports never load on a server. */
    static final class Client {
        private static final long SHOW_MS = 1500;
        private static final int MAX = 6, RADIUS = 38, THICKNESS = 4, ARC_DEG = 40, SEGMENTS = 9;
        private record Entry(Hit hit, long at) {}
        private static final Deque<Entry> ENTRIES = new ArrayDeque<>();

        static void add(Hit hit) {
            ENTRIES.addFirst(new Entry(hit, System.currentTimeMillis()));
            while (ENTRIES.size() > MAX) ENTRIES.removeLast();
        }

        static void render(GuiGraphics g, float partialTick) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.options.hideGui) return;
            int width = g.guiWidth(), height = g.guiHeight();
            long now = System.currentTimeMillis();
            ENTRIES.removeIf(en -> now - en.at > SHOW_MS);
            Vec3 eye = mc.player.getPosition(partialTick);
            float look = mc.player.getViewYRot(partialTick);
            for (Entry en : ENTRIES) {
                // Minecraft yaw: 0 = +Z, increasing clockwise seen from above, same as screen rotation.
                float toward = (float) Math.toDegrees(Math.atan2(-(en.hit.x - eye.x), en.hit.z - eye.z));
                float rel = Mth.wrapDegrees(toward - look);
                int alpha = (int) (220 * (1 - (now - en.at) / (float) SHOW_MS));
                int color = alpha << 24 | 0xD02020;
                // The arc is short rotated bars; each bar is drawn pointing "up" and rotated into place.
                for (int s = 0; s < SEGMENTS; s++) {
                    float a = rel - ARC_DEG / 2f + ARC_DEG * s / (SEGMENTS - 1f);
                    g.pose().pushPose();
                    g.pose().translate(width / 2f, height / 2f, 0);
                    g.pose().mulPose(Axis.ZP.rotationDegrees(a));
                    g.fill(-3, -RADIUS - THICKNESS, 3, -RADIUS, color);
                    g.pose().popPose();
                }
            }
        }
    }

    private HitIndicator() {}
}
