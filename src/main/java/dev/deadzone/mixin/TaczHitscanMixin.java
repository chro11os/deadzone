package dev.deadzone.mixin;

import dev.deadzone.PlayerBulletSpeed;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Player bullets are near-hitscan: no gravity, no friction, speed raised to playerBulletSpeed. TaCZ sweeps the
 * bullet from its old to its new position every tick, so a fast bullet can't tunnel. Soldiers and bandits (and
 * explosive guns) are left alone. Gravity and friction are in the spawn packet, so the client matches.
 */
@Pseudo
@Mixin(targets = "com.tacz.guns.entity.EntityKineticBullet", remap = false)
abstract class TaczHitscanMixin {
    @Shadow private float gravity;
    @Shadow private float friction;
    @Shadow private boolean explosion;
    @Shadow private int life;

    @Unique
    private boolean deadzone$hitscan() {
        return !explosion && ((Projectile) (Object) this).getOwner() instanceof Player;
    }

    // Every constructor ends here; only the one that sets the owner and the explosion flag passes the check.
    @Inject(method = "<init>", at = @At("TAIL"), require = 0)
    private void deadzone$flatten(CallbackInfo ci) {
        if (!deadzone$hitscan()) return;
        gravity = 0;
        friction = 0;
        life = Math.min(life, 10); // still expires: 10 ticks at 1000 speed is ~1000 blocks
    }

    // shoot(double, double, float speed, Vector2d): speed is local 5. shootFromRotation delegates to it.
    @ModifyVariable(method = "shoot", at = @At("HEAD"), argsOnly = true, index = 5, require = 0)
    private float deadzone$speed(float speed) {
        return deadzone$hitscan() ? Math.max(speed, PlayerBulletSpeed.get()) : speed;
    }
}
