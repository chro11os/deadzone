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

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Client: a floating name and one-line hint over each station (shop, beacon, roulette, anvil, terminals) within 8 blocks. */
final class StationLabels {
    private static final Map<String, String> HINTS = Map.ofEntries(
            Map.entry("deadzone:shop", "Buy and sell"),
            Map.entry("deadzone:launch_beacon", "Start a raid"),
            Map.entry("deadzone:roulette", "Bet on red or black"),
            Map.entry("deadzone:enchanter", "Enchant gear and guns"),
            Map.entry("deadzone:faction_desk", "Hire workers, expand the base"),
            Map.entry("toms_storage:ts.storage_terminal", "Everything in the storage wall"),
            Map.entry("toms_storage:ts.crafting_terminal", "Craft from storage"),
            // Faction: a worker's station is the block of their job, a building is its core block.
            Map.entry("minecraft:fletching_table", "Ammo maker works here"),
            Map.entry("minecraft:cartography_table", "Quartermaster works here"),
            Map.entry("minecraft:lectern", "Trader works here"),
            Map.entry("minecraft:stonecutter", "Guard post"),
            Map.entry("minecraft:blast_furnace", "Barracks: more worker slots"),
            Map.entry("minecraft:smithing_table", "Workshop: more output"),
            Map.entry("minecraft:lodestone", "Watchtower: more defence"),
            Map.entry("minecraft:brewing_stand", "Infirmary: workers recover faster"),
            Map.entry("minecraft:loom", "Armory: display wall"),
            Map.entry("minecraft:bell", "Trophy hall: your medals"),
            Map.entry("minecraft:beacon", "Command center: higher worker levels"));
    /** HINTS keyed by Block, built on first use (other mods' blocks aren't registered yet at mod init). */
    private static Map<Block, String> byBlock;

    private static Map<Block, String> byBlock() {
        if (byBlock == null) {
            Map<Block, String> m = new HashMap<>();
            HINTS.forEach((id, hint) -> BuiltInRegistries.BLOCK.getOptional(new ResourceLocation(id)).ifPresent(b -> m.put(b, hint)));
            byBlock = m;
        }
        return byBlock;
    }

    private static final int RANGE = 8;
    private static List<BlockPos> found = List.of();

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player == null || mc.level == null || mc.level.getGameTime() % 10 != 0) return;
            List<BlockPos> list = new ArrayList<>();
            Map<Block, String> hints = byBlock();
            BlockPos c = mc.player.blockPosition();
            for (BlockPos p : BlockPos.betweenClosed(c.offset(-RANGE, -4, -RANGE), c.offset(RANGE, 4, RANGE)))
                if (hints.containsKey(mc.level.getBlockState(p).getBlock())) list.add(p.immutable());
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
            String hint = byBlock().get(block);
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
