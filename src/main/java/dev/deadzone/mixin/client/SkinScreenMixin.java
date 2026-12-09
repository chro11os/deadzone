package dev.deadzone.mixin.client;

import dev.deadzone.Skin;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Menus outside a world (options, world list, loading screens) draw the carbon backdrop instead of dirt. */
@Mixin(Screen.class)
abstract class SkinScreenMixin {
    @Shadow public int width;
    @Shadow public int height;

    @Inject(method = "renderDirtBackground", at = @At("HEAD"), cancellable = true)
    private void deadzone$backdrop(GuiGraphics g, CallbackInfo ci) {
        Skin.backdrop(g, width, height);
        ci.cancel();
    }
}
