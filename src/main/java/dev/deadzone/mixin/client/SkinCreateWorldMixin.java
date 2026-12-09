package dev.deadzone.mixin.client;

import dev.deadzone.Skin;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Create World has its own lighter dirt and a textured footer line; swap both for the skin. */
@Mixin(CreateWorldScreen.class)
abstract class SkinCreateWorldMixin extends Screen {
    SkinCreateWorldMixin(Component title) { super(title); }

    @Inject(method = "renderDirtBackground", at = @At("HEAD"), cancellable = true)
    private void deadzone$backdrop(GuiGraphics g, CallbackInfo ci) {
        Skin.backdrop(g, width, height);
        ci.cancel();
    }

    @Redirect(method = "render", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIFFIIII)V"))
    private void deadzone$footer(GuiGraphics g, ResourceLocation tex, int x, int y, float u, float v, int w, int h, int tw, int th) {
        g.fill(x, y, x + w, y + 1, 0xFF000000);
        g.fill(x, y + 1, x + w, y + 2, Skin.STEEL_LINE);
    }
}
