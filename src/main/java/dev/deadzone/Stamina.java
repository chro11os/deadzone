package dev.deadzone;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/**
 * Sprint stamina, client-side (sprinting is decided on the client anyway). Sprinting and jumping drain it; walking
 * refills it slowly, standing still faster. Empty means no sprinting until it's back to 30%.
 * ponytail: the server trusts the client here, fine for co-op; a server-checked version needs a sync packet.
 */
public final class Stamina {
    private static final float MAX = 100, SPRINT_COST = 0.5f, JUMP_COST = 8, REGEN_WALK = 0.35f, REGEN_STILL = 0.8f;
    private static final float RECOVERED = 30;
    private static final int REGEN_DELAY = 20; // ticks after sprinting/jumping before it refills

    private static float stamina = MAX;
    private static boolean exhausted, wasOnGround = true;
    private static int sinceUse;

    /** Read by LocalPlayerMixin: vanilla's "enough food to sprint" check also stops a sprint in progress. */
    public static boolean exhausted() { return exhausted; }

    static void tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null || p.isCreative() || p.isSpectator() || !Config.STAMINA.get()) { stamina = MAX; exhausted = false; return; }

        boolean jumped = wasOnGround && !p.onGround() && p.getDeltaMovement().y > 0 && !p.isInWater() && !p.onClimbable();
        wasOnGround = p.onGround();
        if (p.isSprinting()) { stamina -= SPRINT_COST; sinceUse = 0; }
        if (jumped) { stamina -= JUMP_COST; sinceUse = 0; }
        if (++sinceUse > REGEN_DELAY) {
            boolean still = p.getDeltaMovement().horizontalDistanceSqr() < 1e-4;
            stamina += still ? REGEN_STILL : REGEN_WALK;
        }
        stamina = Math.max(0, Math.min(MAX, stamina));
        if (stamina == 0) exhausted = true;
        else if (stamina >= RECOVERED) exhausted = false;
    }

    /** Percent left, or -1 while full (the HUD hides it then). */
    static int shownPercent() { return stamina >= MAX ? -1 : Math.round(stamina * 100 / MAX); }

    private Stamina() {}
}
