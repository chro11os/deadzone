package dev.deadzone;

import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * Walk up full blocks without jumping (vanilla steps 0.6), keeping your speed, so single blocks don't eat bhop
 * momentum. Set on both sides: the server re-runs your movement and would rubber-band a step it can't make.
 * The camera eases up over a few ticks instead of snapping a whole block (CameraMixin reads cameraDrop()).
 */
public final class StepUp {
    private static final float EASE = 0.55f; // fraction of the camera lag left after each tick
    private static final float EYE_EASE = 0.22f; // share of the eye-height gap closed each tick while sliding or just after
    private static final int SLIDE_EASE_TICKS = 12; // keeps easing after the slide ends so the stand-up finishes
    private static float offset, prevOffset, eye, eyeLag, prevEyeLag;
    private static int slideGrace;
    private static boolean wasOnGround;

    static void tickServer(MinecraftServer server) {
        float h = Config.STEP_HEIGHT.get().floatValue();
        for (Player p : server.getPlayerList().getPlayers()) p.setMaxUpStep(h);
    }

    /** Client tick: own step height, and the camera catch-up after a step. */
    public static void tickClient(Player p) {
        float step = Config.STEP_HEIGHT.get().floatValue();
        p.setMaxUpStep(step);
        prevOffset = offset;
        offset *= EASE;
        double rise = p.getY() - p.yo;
        // A step: on the ground before and after, and up more than stairs (0.5) but no more than a step can be
        // (bigger is a teleport).
        if (wasOnGround && p.onGround() && rise > 0.55 && rise <= step + 0.01 && !p.isPassenger()) offset += (float) rise;
        if (offset < 0.01f) offset = 0;
        wasOnGround = p.onGround();

        // Slide: the eye snaps between standing and sliding height the moment the pose changes. Draw the camera at an
        // eased height instead, going down and coming back up. Only around slides, so crouching stays vanilla.
        if (Slide.active(p)) slideGrace = SLIDE_EASE_TICKS;
        else if (slideGrace > 0) slideGrace--;
        float actual = p.getEyeHeight();
        eye = slideGrace > 0 ? eye + (actual - eye) * EYE_EASE : actual;
        if (Math.abs(actual - eye) < 0.01f) eye = actual;
        prevEyeLag = eyeLag;
        eyeLag = actual - eye;
    }

    /** How far below the player's real eye height to draw the camera this frame (negative = above it). */
    public static float cameraDrop(float partialTick) {
        return Mth.lerp(partialTick, prevOffset, offset) + Mth.lerp(partialTick, prevEyeLag, eyeLag);
    }

    private StepUp() {}
}
