package dev.deadzone.mixin.client;

import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The sound engine's maps aren't thread safe: a sound started off the render thread crashes tickNonPaused with a
 * ConcurrentModificationException. Move such calls onto the render thread, and log who made them.
 */
@Mixin(SoundEngine.class)
abstract class SoundThreadMixin {
    private static int deadzone$logged;

    @Inject(method = "play", at = @At("HEAD"), cancellable = true)
    private void deadzone$play(SoundInstance sound, CallbackInfo ci) {
        deadzone$hop(sound, () -> ((SoundEngine) (Object) this).play(sound), ci);
    }

    @Inject(method = "playDelayed", at = @At("HEAD"), cancellable = true)
    private void deadzone$playDelayed(SoundInstance sound, int delay, CallbackInfo ci) {
        deadzone$hop(sound, () -> ((SoundEngine) (Object) this).playDelayed(sound, delay), ci);
    }

    private void deadzone$hop(SoundInstance sound, Runnable again, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.isSameThread()) return;
        if (deadzone$logged++ < 5)
            LogUtils.getLogger().warn("Deadzone: sound {} started off the render thread", sound.getLocation(), new Throwable("caller"));
        mc.execute(again);
        ci.cancel();
    }
}
