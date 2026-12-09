package dev.deadzone;

import net.minecraft.world.entity.LivingEntity;

/**
 * Movement penalties for soldiers and bandits, worked out on the server. Players have none.
 * Movement comes from the position change since last tick.
 */
public final class MoveSpread {
    private static final double MOVING = 0.03; // blocks/tick; walking is ~0.1, so this ignores tiny drift

    enum State { STILL, MOVING, AIR }

    static State state(LivingEntity e) {
        if (e.isPassenger()) return State.STILL;
        if (!e.onGround() && !e.onClimbable() && !e.isInWater()) return State.AIR;
        double dx = e.getX() - e.xo, dz = e.getZ() - e.zo;
        return !e.isCrouching() && dx * dx + dz * dz > MOVING * MOVING ? State.MOVING : State.STILL;
    }

    /** TaCZ bullet spread multiplier, applied in TaczSpreadMixin to every shot. */
    public static float spread(LivingEntity e) {
        if (e instanceof net.minecraft.world.entity.player.Player) return 1;
        return switch (state(e)) {
            case AIR -> Config.AIR_SPREAD.get().floatValue();
            case MOVING -> Config.MOVE_SPREAD.get().floatValue();
            case STILL -> 1;
        };
    }

    /** NPCs have no camera to kick, so their recoil is extra aim error (Gunman.fireAt). */
    static float npcRecoil(LivingEntity e) {
        return switch (state(e)) {
            case AIR -> Config.AIR_RECOIL.get().floatValue();
            case MOVING -> Config.MOVE_RECOIL.get().floatValue();
            case STILL -> 1;
        };
    }

    private MoveSpread() {}
}
