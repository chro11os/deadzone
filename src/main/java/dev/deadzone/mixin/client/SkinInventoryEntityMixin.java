package dev.deadzone.mixin.client;

import dev.deadzone.Skin;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws the player model in the inventory in its real colours while SkinContainerMixin tints the background around it. */
@Mixin(InventoryScreen.class)
abstract class SkinInventoryEntityMixin {
    @Inject(method = "renderEntityInInventory", at = @At("HEAD"))
    private static void deadzone$untint(CallbackInfo ci) {
        if (Skin.tinting) Skin.tint(false);
    }

    @Inject(method = "renderEntityInInventory", at = @At("TAIL"))
    private static void deadzone$retint(CallbackInfo ci) {
        if (Skin.tinting) Skin.tint(true);
    }
}
