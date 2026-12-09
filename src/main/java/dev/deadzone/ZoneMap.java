package dev.deadzone;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.border.WorldBorder;
import org.joml.Matrix4f;

/** The battle royale zone on Xaero's World Map: red tint outside, red edge, white outline for the next circle. */
public final class ZoneMap {
    private static final double LINE_PX = 3; // edge thickness in map pixels at any zoom
    private static final double TINT_REACH = 3000; // how far past the edge the outside tint is drawn, in blocks

    public static void draw(Matrix4f m, VertexConsumer buf, int camX, int camZ, double scale) {
        var level = Minecraft.getInstance().level;
        if (level == null || !Zone.active(level)) return;
        WorldBorder b = level.getWorldBorder();
        double x0 = b.getMinX() - camX, x1 = b.getMaxX() - camX, z0 = b.getMinZ() - camZ, z1 = b.getMaxZ() - camZ;
        double w = Math.max(1, LINE_PX / scale), r = TINT_REACH;

        // Outside: four bands around the zone.
        float a = 0.22f;
        quad(m, buf, x0 - r, z0 - r, x1 + r, z0, 1, 0, 0, a);
        quad(m, buf, x0 - r, z1, x1 + r, z1 + r, 1, 0, 0, a);
        quad(m, buf, x0 - r, z0, x0, z1, 1, 0, 0, a);
        quad(m, buf, x1, z0, x1 + r, z1, 1, 0, 0, a);
        outline(m, buf, x0, z0, x1, z1, w, 1, 0.15f, 0.15f, 0.9f);

        // Next circle: same centre, Zone.Client.next wide (the shrink target while it's closing).
        double next = Zone.Client.next;
        if (next > 0 && next < b.getSize() - 0.5) {
            double cx = b.getCenterX() - camX, cz = b.getCenterZ() - camZ, h = next / 2;
            outline(m, buf, cx - h, cz - h, cx + h, cz + h, w, 1, 1, 1, 0.85f);
        }
    }

    private static void outline(Matrix4f m, VertexConsumer buf, double x0, double z0, double x1, double z1, double w, float r, float g, float bl, float a) {
        quad(m, buf, x0 - w, z0 - w, x1 + w, z0, r, g, bl, a);
        quad(m, buf, x0 - w, z1, x1 + w, z1 + w, r, g, bl, a);
        quad(m, buf, x0 - w, z0, x0, z1, r, g, bl, a);
        quad(m, buf, x1, z0, x1 + w, z1, r, g, bl, a);
    }

    /** Same vertex order and format (position + colour) as Xaero's own MapRenderHelper.fillIntoExistingBuffer. */
    private static void quad(Matrix4f m, VertexConsumer buf, double x0, double z0, double x1, double z1, float r, float g, float b, float a) {
        buf.vertex(m, (float) x0, (float) z1, 0).color(r, g, b, a).endVertex();
        buf.vertex(m, (float) x1, (float) z1, 0).color(r, g, b, a).endVertex();
        buf.vertex(m, (float) x1, (float) z0, 0).color(r, g, b, a).endVertex();
        buf.vertex(m, (float) x0, (float) z0, 0).color(r, g, b, a).endVertex();
    }

    private ZoneMap() {}
}
