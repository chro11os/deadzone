package dev.deadzone.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Getting hit doesn't touch a player's movement. Vanilla (and MinehopLite's copy of hurt) calls markHurt, which sends the
 * server's velocity back to the client. The server's is near zero, so every hit stopped you dead. This also drops hit
 * knockback; explosions push through their own packet and still do. Only Entity declares markHurt, so target that.
 */
@Mixin(Entity.class)
abstract class NoHitSlowMixin {
    @Inject(method = "markHurt", at = @At("HEAD"), cancellable = true)
    private void deadzone$keepMomentum(CallbackInfo ci) {
        if ((Object) this instanceof Player) ci.cancel();
    }
}
