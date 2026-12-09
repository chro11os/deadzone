package dev.deadzone.mixin.client;

import dev.deadzone.Stamina;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Out of stamina counts as out of food for sprinting: it blocks starting a sprint and ends one in progress. */
@Mixin(LocalPlayer.class)
abstract class LocalPlayerMixin {
    @Inject(method = "hasEnoughFoodToStartSprinting", at = @At("HEAD"), cancellable = true)
    private void deadzone$stamina(CallbackInfoReturnable<Boolean> cir) {
        if (Stamina.exhausted()) cir.setReturnValue(false);
    }

    /** Q can't drop the knife from the knife slot; blocked here too so the client doesn't remove it locally. */
    @Inject(method = "drop", at = @At("HEAD"), cancellable = true)
    private void deadzone$keepKnife(boolean all, CallbackInfoReturnable<Boolean> cir) {
        LocalPlayer p = (LocalPlayer) (Object) this;
        if (!p.isCreative() && dev.deadzone.KnifeSlot.blocksDrop(p.getInventory())) cir.setReturnValue(false);
    }
}
