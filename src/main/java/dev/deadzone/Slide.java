package dev.deadzone;

import net.minecraft.world.entity.player.Player;

import java.lang.reflect.Method;

/** Is a player sliding? Asks the Slide! mod (reflection, so it's optional). Same answer on client and server. */
public final class Slide {
    private static final Method SLIDING = find();

    private static Method find() {
        try {
            return Class.forName("slide.impl.SlideManager").getMethod("hasSlidePose", Player.class);
        } catch (ReflectiveOperationException e) {
            com.mojang.logging.LogUtils.getLogger().warn("Deadzone: Slide! mod not found, slides get no special handling");
            return null;
        }
    }

    public static boolean active(Player p) {
        try {
            return SLIDING != null && (boolean) SLIDING.invoke(null, p);
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    private Slide() {}
}
