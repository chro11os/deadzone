package dev.deadzone.mixin.client;

import dev.deadzone.Skin;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSelectionList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Scrolling lists (worlds, controls, resource packs...): a dark panel with steel edges over the backdrop, instead of
 * dark dirt in the middle and dirt bands above and below.
 */
@Mixin(AbstractSelectionList.class)
abstract class SkinListMixin {
    @Shadow protected int x0;
    @Shadow protected int x1;
    @Shadow protected int y0;
    @Shadow protected int y1;

    @Shadow public abstract void setRenderBackground(boolean b);

    @Shadow public abstract void setRenderTopAndBottom(boolean b);

    @Inject(method = "render", at = @At("HEAD"))
    private void deadzone$panel(GuiGraphics g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        setRenderBackground(false);
        setRenderTopAndBottom(false);
        Skin.panel(g, x0, y0, x1, y1);
    }
}
