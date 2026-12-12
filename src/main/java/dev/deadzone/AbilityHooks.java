package dev.deadzone;

import net.minecraft.world.entity.LivingEntity;

/** What the TaCZ mixins ask about abilities (Abilities itself is package-private). */
public final class AbilityHooks {
    /** Overclock: this shooter's gun fires faster and can't reload. Server side. */
    public static boolean overclocked(LivingEntity e) { return Abilities.overclocked(e); }

    /** Divide a shot cooldown by this. */
    public static double overclockRate() { return Abilities.overclockRate(); }

    private AbilityHooks() {}
}
