package dev.deadzone;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Quiet cues so you can hear your own movement: a rustle on jump, a thud on a hard landing, a whoosh when a slide
 * starts and when you cross a high speed (bunny hopping). Client only, played at the player's ear, never heard by others.
 */
final class MoveSounds {
    private static final double HARD_FALL = 0.45, SPEED_CUE = 0.9; // blocks per tick (downward speed on landing; horizontal speed)
    private static final int SPEED_COOLDOWN = 30; // ticks

    private static boolean wasGround = true, wasSlide, fast;
    private static double lastVy;
    private static int speedCooldown;

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            LocalPlayer p = mc.player;
            if (p == null || p.isSpectator() || p.isPassenger() || p.getAbilities().flying || p.isInWater() || p.isFallFlying()) {
                wasGround = true;
                wasSlide = fast = false;
                return;
            }
            Vec3 v = p.getDeltaMovement();
            boolean ground = p.onGround(), slide = Slide.active(p);
            if (slide && !wasSlide) play(mc, "mv_slide", 0.4f);
            if (wasGround && !ground && v.y > 0.1 && !slide) play(mc, "mv_jump", 0.3f);
            if (!wasGround && ground && -lastVy > HARD_FALL) play(mc, "mv_land", (float) Math.min(0.9, 0.35 + (-lastVy - HARD_FALL)));
            double speed = Math.hypot(v.x, v.z);
            if (speedCooldown > 0) speedCooldown--;
            if (speed > SPEED_CUE && !fast && speedCooldown == 0) {
                play(mc, "mv_speed", 0.3f);
                speedCooldown = SPEED_COOLDOWN;
            }
            fast = speed > SPEED_CUE; // one cue per crossing, not one per tick
            wasGround = ground;
            wasSlide = slide;
            lastVy = v.y;
        });
    }

    private static void play(Minecraft mc, String name, float volume) {
        var r = java.util.concurrent.ThreadLocalRandom.current();
        // Each event has several recordings (sounds.json picks one); pitch and volume wobble on top so repeats never match.
        mc.getSoundManager().play(SimpleSoundInstance.forUI(AbilitySounds.get(name), 0.9f + r.nextFloat() * 0.2f, volume * (0.8f + r.nextFloat() * 0.2f)));
    }

    private MoveSounds() {}
}
