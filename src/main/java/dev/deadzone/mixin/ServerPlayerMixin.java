package dev.deadzone.mixin;

import dev.deadzone.KnifeSlot;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Q can't drop the knife from the knife slot (the client side is LocalPlayerMixin). */
@Mixin(ServerPlayer.class)
abstract class ServerPlayerMixin {
    @Inject(method = "drop(Z)Z", at = @At("HEAD"), cancellable = true)
    private void deadzone$keepKnife(boolean all, CallbackInfoReturnable<Boolean> cir) {
        ServerPlayer p = (ServerPlayer) (Object) this;
        if (!p.isCreative() && KnifeSlot.blocksDrop(p.getInventory())) cir.setReturnValue(false);
    }
}
