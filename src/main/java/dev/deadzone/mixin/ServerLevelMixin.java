package dev.deadzone.mixin;

import dev.deadzone.GameEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Natural spawns, spawners, patrols, phantoms, raids. addFreshEntityWithPassengers goes through here too. */
@Mixin(ServerLevel.class)
abstract class ServerLevelMixin {
    @Inject(method = "addFreshEntity", at = @At("HEAD"), cancellable = true)
    private void deadzone$dropBlocked(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (GameEvents.consumeBlocked(entity)) cir.setReturnValue(false);
    }
}
