package dev.deadzone.mixin.client;

import dev.deadzone.TacticalHud;
import dev.deadzone.TwoSlotHotbar;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fabric has no way to cancel a vanilla HUD element (Forge: RenderGuiOverlayEvent.Pre), so replace the two methods directly. */
@Mixin(Gui.class)
abstract class GuiMixin {
    @Inject(method = "renderHotbar", at = @At("HEAD"), cancellable = true)
    private void deadzone$twoSlotHotbar(float partialTick, GuiGraphics g, CallbackInfo ci) {
        TwoSlotHotbar.draw(g);
        ci.cancel();
    }

    /** Hearts, armor, food and air. */
    @Inject(method = "renderPlayerHealth", at = @At("HEAD"), cancellable = true)
    private void deadzone$numericStats(GuiGraphics g, CallbackInfo ci) {
        TacticalHud.draw(g);
        ci.cancel();
    }
}
