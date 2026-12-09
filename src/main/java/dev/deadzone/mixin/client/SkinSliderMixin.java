package dev.deadzone.mixin.client;

import dev.deadzone.Skin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sliders: a dark sunken track with a glossy steel handle. */
@Mixin(AbstractSliderButton.class)
abstract class SkinSliderMixin extends AbstractWidget {
    @Shadow protected double value;

    SkinSliderMixin(int x, int y, int w, int h, Component message) { super(x, y, w, h, message); }

    @Inject(method = "renderWidget", at = @At("HEAD"), cancellable = true)
    private void deadzone$skin(GuiGraphics g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        int x0 = getX(), y0 = getY(), x1 = x0 + width, y1 = y0 + height;
        g.fill(x0, y0, x1, y1, 0xFF000000);
        g.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, Skin.TRACK);
        g.fill(x0 + 1, y0 + 1, x0 + 1 + (int) ((width - 2) * value), y1 - 1, 0xFF1F3A55); // filled part
        int hx = x0 + (int) (value * (width - 8));
        Skin.button(g, hx, y0, hx + 8, y1, active, isHoveredOrFocused());
        int color = (active ? 0xFFFFFF : 0xA0A0A0) | Mth.ceil(alpha * 255) << 24;
        renderScrollingString(g, Minecraft.getInstance().font, 2, color);
        ci.cancel();
    }
}
