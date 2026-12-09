package dev.deadzone;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Client: a floating name and one-line hint over each station (shop, beacon, roulette, anvil, terminals) within 8 blocks. */
final class StationLabels {
    private static final Map<String, String> HINTS = Map.of(
            "deadzone:shop", "Buy and sell",
            "deadzone:launch_beacon", "Start a raid",
            "deadzone:roulette", "Bet on red or black",
            "deadzone:enchanter", "Enchant gear and guns",
            "toms_storage:ts.storage_terminal", "Everything in the storage wall",
            "toms_storage:ts.crafting_terminal", "Craft from storage");
    private static final int RANGE = 8;
    private static List<BlockPos> found = List.of();

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player == null || mc.level == null || mc.level.getGameTime() % 10 != 0) return;
            List<BlockPos> list = new ArrayList<>();
            BlockPos c = mc.player.blockPosition();
            for (BlockPos p : BlockPos.betweenClosed(c.offset(-RANGE, -4, -RANGE), c.offset(RANGE, 4, RANGE)))
                if (HINTS.containsKey(BuiltInRegistries.BLOCK.getKey(mc.level.getBlockState(p).getBlock()).toString())) list.add(p.immutable());
            found = list;
        });
        WorldRenderEvents.AFTER_ENTITIES.register(StationLabels::render);
    }

    private static void render(WorldRenderContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        if (found.isEmpty() || mc.level == null || mc.options.hideGui) return;
        Vec3 cam = ctx.camera().getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        for (BlockPos p : found) {
            var block = mc.level.getBlockState(p).getBlock();
            String hint = HINTS.get(BuiltInRegistries.BLOCK.getKey(block).toString());
            if (hint == null || cam.distanceToSqr(Vec3.atCenterOf(p)) > RANGE * RANGE) continue;
            PoseStack ps = ctx.matrixStack();
            ps.pushPose();
            ps.translate(p.getX() + 0.5 - cam.x, p.getY() + 1.45 - cam.y, p.getZ() + 0.5 - cam.z);
            ps.mulPose(ctx.camera().rotation());
            ps.scale(-0.025f, -0.025f, 0.025f);
            line(mc.font, ps, buffers, block.getName(), 0, 0xFFFFFF);
            ps.scale(0.75f, 0.75f, 1);
            line(mc.font, ps, buffers, Component.literal(hint), 14, 0xC0C0C0);
            ps.popPose();
        }
        buffers.endBatch();
    }

    private static void line(Font font, PoseStack ps, MultiBufferSource buffers, Component text, int y, int color) {
        font.drawInBatch(text, -font.width(text) / 2f, y, color, false, ps.last().pose(), buffers, Font.DisplayMode.NORMAL, 0x60000000, LightTexture.FULL_BRIGHT);
    }

    private StationLabels() {}
}
