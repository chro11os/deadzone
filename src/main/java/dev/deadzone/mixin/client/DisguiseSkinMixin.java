package dev.deadzone.mixin.client;

import dev.deadzone.AbilityClient;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The Disguise skill: draw yourself (body and first-person arms) in the dead enemy's skin. */
@Mixin(AbstractClientPlayer.class)
abstract class DisguiseSkinMixin {
    @Inject(method = "getSkinTextureLocation", at = @At("HEAD"), cancellable = true)
    private void deadzone$disguise(CallbackInfoReturnable<ResourceLocation> cir) {
        ResourceLocation skin = AbilityClient.disguise(this);
        if (skin != null) cir.setReturnValue(skin);
    }
}
