package dev.deadzone.mixin.client;

import dev.deadzone.Skin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Every vanilla text button (and cycle button) gets the glossy steel look. Icon buttons and checkboxes draw their own. */
@Mixin(AbstractButton.class)
abstract class SkinButtonMixin extends AbstractWidget {
    SkinButtonMixin(int x, int y, int w, int h, Component message) { super(x, y, w, h, message); }

    @Inject(method = "renderWidget", at = @At("HEAD"), cancellable = true)
    private void deadzone$skin(GuiGraphics g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        Skin.button(g, getX(), getY(), getX() + width, getY() + height, active, isHoveredOrFocused());
        int color = (active ? 0xFFFFFF : 0xA0A0A0) | Mth.ceil(alpha * 255) << 24;
        ((AbstractButton) (Object) this).renderString(g, Minecraft.getInstance().font, color);
        ci.cancel();
    }
}
