package dev.deadzone.mixin.client;

import dev.deadzone.Skin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.TabButton;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tabs (Game, World, More): glossy steel, the open one in orange with white text. */
@Mixin(TabButton.class)
abstract class SkinTabButtonMixin extends AbstractWidget {
    SkinTabButtonMixin(int x, int y, int w, int h, Component message) { super(x, y, w, h, message); }

    @Inject(method = "renderWidget", at = @At("HEAD"), cancellable = true)
    private void deadzone$skin(GuiGraphics g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        boolean open = ((TabButton) (Object) this).isSelected();
        int x0 = getX() + 1, y0 = getY() + 3, x1 = getX() + width - 1, y1 = getY() + height - 2;
        if (open) Skin.button(g, x0, y0, x1, y1, Skin.ORANGE_TOP, Skin.ORANGE_BOTTOM, false);
        else Skin.button(g, x0, y0, x1, y1, active, isHoveredOrFocused());
        // Centred ourselves: vanilla lifts the open tab's label, which looks off on a flat tab.
        g.drawCenteredString(Minecraft.getInstance().font, getMessage(), (x0 + x1) / 2, (y0 + y1 - 8) / 2 + 1, open || active ? 0xFFFFFFFF : 0xFFA0A0A0);
        ci.cancel();
    }
}
