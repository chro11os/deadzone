package dev.deadzone.mixin;

import net.minecraft.world.level.Explosion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Explosions hurt and push but leave blocks alone: no holes, drops or fire. Covers anything that goes through vanilla's
 * finalizeExplosion, TaCZ's ProjectileExplosion included. Fire spread is the doFireTick gamerule, set on server start.
 */
@Mixin(Explosion.class)
abstract class NoGriefMixin {
    @Inject(method = "finalizeExplosion", at = @At("HEAD"))
    private void deadzone$keepBlocks(boolean particles, CallbackInfo ci) {
        ((Explosion) (Object) this).clearToBlow();
    }
}
