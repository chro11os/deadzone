package dev.deadzone;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Run along a wall while airborne. Client only (WallRunMixin, ahead of Minehop, which owns velocity): we only edit
 * deltaMovement before Minehop's travel runs. CameraMixin reads roll() to lean the view toward the wall.
 */
public final class WallRun {
    private static final double REACH = 0.3, DRAG = 0.995, PULL = 0.02, DETACH_SPEED = 0.12, MAX_PARALLEL_DOT = 0.6;
    private static final int LOST_TICKS = 3, TILT_EASE = 5;
    private static final Direction[] SIDES = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};

    private static Direction wall, lastWall; // lastWall: can't be re-grabbed until landing or another wall
    private static int ticks, lost, cooldown;
    private static double speed;
    private static float tilt, prevTilt, side; // side: +1 wall on the right, -1 on the left
    private static boolean wasJumping;

    /** Start of the player's travel, once per tick. */
    public static void travel(LocalPlayer p) {
        prevTilt = tilt;
        if (cooldown > 0) cooldown--;
        boolean jumpPressed = p.input.jumping && !wasJumping; // read from input: jump() only fires on the ground
        wasJumping = p.input.jumping;
        if (p.onGround()) lastWall = null;

        Vec3 v = p.getDeltaMovement();
        double hs = Math.hypot(v.x, v.z);
        if (wall == null) {
            Direction d = Config.WALL_RUN.get() && cooldown == 0 && canStart(p, hs) ? findWall(p) : null;
            if (d != null && d != lastWall && (p.input.forwardImpulse > 0 || p.input.jumping)) {
                Vec3 n = normal(d);
                double dot = (v.x * n.x + v.z * n.z) / hs;
                if (Math.abs(dot) < MAX_PARALLEL_DOT) {
                    wall = d;
                    ticks = lost = 0;
                    speed = Math.hypot(v.x - n.x * dot * hs, v.z - n.z * dot * hs);
                    side = (float) Math.signum(v.z * n.x - v.x * n.z); // right of travel is (-vz, vx), the wall is at -n
                }
            }
        }
        if (wall != null) {
            Vec3 n = normal(wall);
            lost = hasWall(p, wall) ? 0 : lost + 1;
            if (lost >= LOST_TICKS || hs < DETACH_SPEED || ++ticks > Config.WALL_RUN_MAX_TICKS.get() || p.onGround() || !canStart(p, hs)) {
                detach();
            } else if (jumpPressed) {
                double out = Config.WALL_RUN_JUMP_OUT.get();
                p.setDeltaMovement(v.x + n.x * out, Config.WALL_RUN_JUMP_UP.get(), v.z + n.z * out);
                cooldown = Config.WALL_RUN_COOLDOWN_TICKS.get();
                detach();
            } else {
                double along = (v.x * n.x + v.z * n.z);
                double tx = v.x - n.x * along, tz = v.z - n.z * along;
                double len = Math.hypot(tx, tz);
                if (len < 1e-3) {
                    detach();
                } else {
                    speed *= DRAG;
                    p.setDeltaMovement(tx / len * speed - n.x * PULL, -Config.WALL_RUN_GRAVITY.get(), tz / len * speed - n.z * PULL);
                }
            }
        }
        float target = wall != null ? side * Config.WALL_RUN_TILT_DEGREES.get().floatValue() : 0;
        tilt += (target - tilt) / TILT_EASE;
        if (Math.abs(tilt) < 0.05f) tilt = 0;
    }

    /** Camera roll in degrees for this frame. */
    public static float roll(float partialTick) {
        return Mth.lerp(partialTick, prevTilt, tilt);
    }

    private static void detach() {
        lastWall = wall;
        wall = null;
    }

    private static boolean canStart(LocalPlayer p, double hs) {
        if (p.onGround() || p.isInWater() || p.isInLava() || p.onClimbable() || p.getAbilities().flying || p.isFallFlying()
                || p.isPassenger() || Slide.active(p) || GrappleGrace.active(p)) return false;
        // Mid-run the speed floor is DETACH_SPEED instead, so a slow tick doesn't need to be caught here.
        if (wall == null && hs < Config.WALL_RUN_MIN_SPEED.get()) return false;
        return p.level().noCollision(p, p.getBoundingBox().expandTowards(0, -2, 0));
    }

    private static Direction findWall(LocalPlayer p) {
        for (Direction d : SIDES) if (hasWall(p, d)) return d;
        return null;
    }

    /** Solid beside the player and also a block above and below, so a one block ledge doesn't count (step height is 1). */
    private static boolean hasWall(LocalPlayer p, Direction d) {
        AABB box = p.getBoundingBox();
        double dx = d.getStepX() * REACH, dz = d.getStepZ() * REACH;
        return !p.level().noCollision(p, box.move(dx, 0, dz))
                && !p.level().noCollision(p, box.move(dx, 1, dz))
                && !p.level().noCollision(p, box.move(dx, -1, dz));
    }

    /** Points from the wall toward the player. */
    private static Vec3 normal(Direction d) {
        return new Vec3(-d.getStepX(), 0, -d.getStepZ());
    }

    private WallRun() {}
}
