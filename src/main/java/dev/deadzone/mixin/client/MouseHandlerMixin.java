package dev.deadzone.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.deadzone.TwoSlotHotbar;
import net.minecraft.client.MouseHandler;
import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Scroll wheel cycles only the two hotbar slots. WrapOperation rather than Redirect so other mods can wrap the same call. */
@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
    @WrapOperation(method = "onScroll", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Inventory;swapPaint(D)V"))
    private void deadzone$twoSlotScroll(Inventory inventory, double delta, Operation<Void> original) {
        TwoSlotHotbar.scroll(inventory, delta);
    }
}
