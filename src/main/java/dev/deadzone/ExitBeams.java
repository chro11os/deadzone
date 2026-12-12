package dev.deadzone;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A green beacon beam over each raid exit, drawn client-side (no blocks placed, works on exits inside buildings).
 * Exits are 200-500 blocks out, past render distance and far too thin to see as a real beam, so a far exit's beam
 * is drawn at most MAX_DRAW blocks away in its true direction, and wider the farther it is. The compass gives the real distance.
 */
final class ExitBeams {
    private static final ResourceLocation BEAM = new ResourceLocation("textures/entity/beacon_beam.png");
    private static final double MAX_DRAW = 128;
    private static final int BEAM_HEIGHT = 400; // was level height + 512 (~900); still reaches y 336 from the world floor
    private static final float[] GREEN = {0.33f, 1f, 0.33f}; // same green as the compass markers

    static void register() { WorldRenderEvents.AFTER_ENTITIES.register(ExitBeams::render); }

    private static void render(WorldRenderContext ctx) {
        long[] exits = Compass.exits;
        long airdrop = RaidEvents.Client.airdrop;
        Minecraft mc = Minecraft.getInstance();
        if ((exits.length == 0 && airdrop == RaidEvents.NONE) || mc.level == null || mc.level.dimension() != Level.OVERWORLD) return;
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        for (long packed : exits) beam(ctx, mc, buffers, BlockPos.of(packed), GREEN);
        if (airdrop != RaidEvents.NONE) beam(ctx, mc, buffers, BlockPos.of(airdrop), GOLD);
        buffers.endBatch();
    }

    private static final float[] GOLD = {1f, 0.75f, 0.2f}; // airdrop, same gold as its compass marker

    private static void beam(WorldRenderContext ctx, Minecraft mc, MultiBufferSource buffers, BlockPos e, float[] color) {
        Vec3 cam = ctx.camera().getPosition();
        PoseStack ps = ctx.matrixStack();
        double dx = e.getX() + 0.5 - cam.x, dz = e.getZ() + 0.5 - cam.z, dist = Math.sqrt(dx * dx + dz * dz);
        if (dist < 3) return; // standing in it
        double k = dist > MAX_DRAW ? MAX_DRAW / dist : 1;
        float radius = (float) (0.2 + 0.005 * dist * k); // 0.2 up close, ~0.84 at the far cap
        ps.pushPose();
        ps.translate(dx * k - 0.5, mc.level.getMinBuildHeight() - cam.y, dz * k - 0.5); // renderBeaconBeam centres itself on +0.5
        BeaconRenderer.renderBeaconBeam(ps, buffers, BEAM, ctx.tickDelta(), 1f, mc.level.getGameTime(), 0, BEAM_HEIGHT, color, radius, radius * 1.3f);
        ps.popPose();
    }

    private ExitBeams() {}
}
