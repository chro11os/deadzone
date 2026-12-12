package dev.deadzone;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

/**
 * While you aim or fire a gun, eases the camera toward the visible enemy closest to the crosshair. Sideways it goes to
 * the middle of the body; up and down it only pulls if you're above or below the body, so headshots stay yours.
 * Never fires. Runs every frame so it's as smooth as the mouse.
 * ponytail: the cone is in world degrees, so it covers more of the screen through a high zoom scope. Divide by zoom if that bothers.
 */
final class AimAssist {
    private static final double RANGE = 64;
    private static long last;

    static void register() { WorldRenderEvents.END.register(ctx -> frame(Minecraft.getInstance(), ctx.tickDelta())); }

    private static void frame(Minecraft mc, float partialTick) {
        long now = System.nanoTime();
        double seconds = Math.min(0.05, (now - last) / 1e9);
        last = now;
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || mc.screen != null || !Config.SPEC.isLoaded()) return;
        double strength = Config.AIM_ASSIST_STRENGTH.get();
        if (strength <= 0 || !BuiltInRegistries.ITEM.getKey(p.getMainHandItem().getItem()).toString().equals("tacz:modern_kinetic_gun")) return;
        if (!held(mc, "key.tacz.aim.desc") && !held(mc, "key.tacz.shoot.desc")) return;

        Vec3 eye = p.getEyePosition(partialTick);
        double best = Config.AIM_ASSIST_ANGLE.get();
        float yaw = 0, pitch = 0;
        boolean found = false;
        for (LivingEntity e : mc.level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(RANGE),
                e -> e instanceof Enemy && e.isAlive() && !e.isInvisible() && !e.hasPose(Pose.SWIMMING))) { // swimming = downed
            Vec3 feet = e.getPosition(partialTick), to = feet.subtract(eye);
            double flat = to.horizontalDistance();
            // Height your view crosses the target at, kept within the body.
            double look = eye.y - Math.tan(Math.toRadians(p.getXRot())) * flat;
            double y = Mth.clamp(look, feet.y + e.getBbHeight() * 0.35, feet.y + e.getBbHeight() * 0.9);
            float dYaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-to.x, to.z)) - p.getYRot());
            float dPitch = (float) -Math.toDegrees(Math.atan2(y - eye.y, flat)) - p.getXRot();
            double angle = Math.hypot(dYaw, dPitch);
            if (angle >= best || !p.hasLineOfSight(e)) continue;
            best = angle;
            yaw = dYaw;
            pitch = dPitch;
            found = true;
        }
        if (!found) return;
        double step = 1 - Math.exp(-strength * seconds); // same pull at any frame rate
        p.turn(yaw * step / 0.15, pitch * step / 0.15); // turn() takes mouse units: degrees / 0.15
    }

    /** Is the key bound to this mapping physically held? TaCZ shares mouse buttons with vanilla, so isDown() isn't reliable. */
    private static boolean held(Minecraft mc, String name) {
        for (KeyMapping k : mc.options.keyMappings) {
            if (!k.getName().equals(name)) continue;
            InputConstants.Key key = KeyBindingHelper.getBoundKeyOf(k);
            long window = mc.getWindow().getWindow();
            if (k.isDown()) return true; // controller bindings set this without touching GLFW
            if (key.getValue() == -1) return false;
            return key.getType() == InputConstants.Type.MOUSE
                    ? GLFW.glfwGetMouseButton(window, key.getValue()) == GLFW.GLFW_PRESS
                    : InputConstants.isKeyDown(window, key.getValue());
        }
        return false;
    }

    private AimAssist() {}
}
