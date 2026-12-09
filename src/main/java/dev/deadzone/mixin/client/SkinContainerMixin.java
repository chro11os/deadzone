package dev.deadzone.mixin.client;

import dev.deadzone.Skin;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Inventories, chests, furnaces and the rest: their grey background is drawn with a steel-blue tint, so the panel reads
 * as blue metal with darker steel slots. Only the background is tinted; items, text and tooltips draw after it.
 * The player model in your inventory is drawn inside the background too, so SkinInventoryEntityMixin lifts the tint for it.
 */
@Mixin(AbstractContainerScreen.class)
abstract class SkinContainerMixin {
    @Inject(method = "render", at = @At(value = "INVOKE", shift = At.Shift.BEFORE,
            target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;renderBg(Lnet/minecraft/client/gui/GuiGraphics;FII)V"))
    private void deadzone$tint(CallbackInfo ci) {
        Skin.tint(true);
        Skin.tinting = true;
    }

    @Inject(method = "render", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;renderBg(Lnet/minecraft/client/gui/GuiGraphics;FII)V"))
    private void deadzone$untint(CallbackInfo ci) {
        Skin.tint(false);
        Skin.tinting = false;
    }
}
