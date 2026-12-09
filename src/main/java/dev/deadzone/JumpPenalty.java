package dev.deadzone;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Landing from a jump slows you briefly; jumping again soon after lands harder. Kills bunny hopping and makes a jump
 * a commitment. Server-side: player movement is client-driven, so this watches airborne time rather than the jump
 * itself, and the slowdown reaches the client as a movement speed attribute.
 */
final class JumpPenalty {
    private static final UUID ID = UUID.fromString("5b0f3c52-6a1e-4f7e-9d2c-8b1e3a7c4d10");
    private static final int MIN_AIR_TICKS = 8;   // a jump is ~12 ticks in the air; stepping off one block is less
    private static final int FATIGUE_WINDOW = 30; // landing again within 1.5 s of the last landing counts as spamming

    /** airTicks, ticksSinceLanding, slowTicksLeft */
    private static final Map<ServerPlayer, int[]> STATE = new WeakHashMap<>();

    static void tick(MinecraftServer server) {
        double slow = Config.JUMP_LANDING_SLOWDOWN.get();
        int duration = Config.JUMP_LANDING_TICKS.get();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            int[] s = STATE.computeIfAbsent(p, k -> new int[]{0, 1000, 0});
            AttributeInstance speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed == null) continue;

            boolean ignored = p.isSpectator() || p.getAbilities().flying || p.isInWater() || p.onClimbable() || p.isFallFlying() || p.isPassenger()
                    || GrappleGrace.active(p);
            if (ignored) s[0] = 0;
            else if (!p.onGround()) s[0]++;
            else {
                if (s[0] >= MIN_AIR_TICKS && slow > 0) {
                    boolean spam = s[1] < FATIGUE_WINDOW;
                    apply(speed, spam ? Math.min(0.9, slow * 1.7) : slow);
                    s[2] = spam ? duration * 2 : duration;
                    s[1] = 0;
                }
                s[0] = 0;
            }
            s[1]++;
            if (s[2] > 0 && --s[2] == 0) speed.removeModifier(ID);
        }
    }

    private static void apply(AttributeInstance speed, double fraction) {
        speed.removeModifier(ID);
        speed.addTransientModifier(new AttributeModifier(ID, "deadzone landing", -fraction, AttributeModifier.Operation.MULTIPLY_TOTAL));
    }

    private JumpPenalty() {}
}
