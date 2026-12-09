package dev.deadzone.mixin.client;

import dev.deadzone.HitFeedback;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mutes TaCZ's own hit, headshot and kill sounds; deadzone's HitFeedback plays its own instead.
 * Also turns every TaCZ gun sound down (gunVolume) so those hit sounds come through over the gunfire.
 */
@Pseudo
@Mixin(targets = "com.tacz.guns.client.sound.SoundPlayManager", remap = false)
abstract class TaczSoundMixin {
    @Inject(method = {"playHeadHitSound", "playFleshHitSound", "playKillSound"}, at = @At("HEAD"), cancellable = true, require = 0)
    private static void deadzone$mute(CallbackInfo ci) {
        ci.cancel();
    }

    // Every TaCZ gun sound ends in this overload (the SoundData one forwards to it), so scaling here covers them all once.
    @ModifyVariable(method = "playClientSound(Lnet/minecraft/class_1297;Lnet/minecraft/class_2960;FFIZIZZ)Lcom/tacz/guns/client/sound/GunSoundInstance;",
            at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private static float deadzone$quieterGuns(float volume) {
        return volume * HitFeedback.gunVolume();
    }
}
