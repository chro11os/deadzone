package dev.deadzone;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import java.lang.reflect.Field;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Grapple exit grace: while a grappling hook (Grappling Hook Mod: Restitched) is out, and for 1.5 s after it's gone,
 * there's no fall damage and no landing slowdown.
 * Tracked on both sides (fall distance is counted on both) by finding the player's hook entity.
 * By reflection so deadzone runs without the mod.
 */
public final class GrappleGrace {
    private static final int GRACE_TICKS = 30;
    private static final double SEARCH = 64; // longest rope is 60 blocks

    private static Class<? extends Entity> hook;
    private static Field shooter, shooterId;
    static {
        try {
            Class<?> c = Class.forName("com.yyon.grapplinghook.content.entity.grapplinghook.GrapplinghookEntity");
            shooter = c.getField("shootingEntity");   // set on the server
            shooterId = c.getField("shootingEntityID"); // set on the client from the spawn packet
            hook = c.asSubclass(Entity.class);
        } catch (ReflectiveOperationException | LinkageError | ClassCastException e) {
            hook = null;
        }
    }

    /** Last tick each player had a hook out. Client and server players are separate objects; both threads write it. */
    private static final Map<Player, Integer> LAST = Collections.synchronizedMap(new WeakHashMap<>());

    public static boolean active(Player p) {
        Integer last = LAST.get(p);
        return last != null && p.tickCount - last <= GRACE_TICKS;
    }

    static void tickServer(MinecraftServer server) { server.getPlayerList().getPlayers().forEach(GrappleGrace::update); }

    /** Every tick, on each side, before anything reads active(). */
    public static void update(Player p) {
        if (hook == null) return;
        if (findHook(p)) LAST.put(p, p.tickCount);
        if (active(p)) p.fallDistance = 0;
    }

    private static boolean findHook(Player p) {
        for (Entity e : p.level().getEntitiesOfClass(hook, p.getBoundingBox().inflate(SEARCH))) {
            try {
                if (shooter.get(e) == p || shooterId.getInt(e) == p.getId()) return true;
            } catch (IllegalAccessException ignored) {
            }
        }
        return false;
    }

    private GrappleGrace() {}
}
