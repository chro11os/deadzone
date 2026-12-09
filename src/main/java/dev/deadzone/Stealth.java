package dev.deadzone;

import net.minecraft.world.entity.player.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Loud things (gunshots, extraction flares) cancel crouch and crawl stealth for a while. See Gunman.hiddenFrom. */
final class Stealth {
    static final int GUNSHOT_TICKS = 60;

    /** Game time until which each player can be seen no matter how they move. */
    private static final Map<UUID, Long> REVEALED = new ConcurrentHashMap<>();

    static void reveal(Player p, int ticks) {
        REVEALED.merge(p.getUUID(), p.level().getGameTime() + ticks, Math::max);
    }

    /** Game time of each player's last gunshot (suppression: enemies being aimed at and shot at duck). */
    private static final Map<UUID, Long> SHOT = new ConcurrentHashMap<>();

    static void shot(Player p) { SHOT.put(p.getUUID(), p.level().getGameTime()); }

    static boolean shotWithin(Player p, int ticks) {
        Long at = SHOT.get(p.getUUID());
        return at != null && p.level().getGameTime() - at <= ticks;
    }

    static boolean revealed(Player p) {
        Long until = REVEALED.get(p.getUUID());
        return until != null && p.level().getGameTime() < until;
    }

    private Stealth() {}
}
