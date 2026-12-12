package dev.deadzone;

/** Public door to Config.PLAYER_BULLET_SPEED for the TaCZ hitscan mixin (Config is package-private). */
public final class PlayerBulletSpeed {
    private PlayerBulletSpeed() {}

    public static float get() {
        return Config.SPEC.isLoaded() ? Config.PLAYER_BULLET_SPEED.get() : 1000f;
    }
}
