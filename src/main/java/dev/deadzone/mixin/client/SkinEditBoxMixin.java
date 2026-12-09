package dev.deadzone.mixin.client;

import dev.deadzone.Skin;
import net.minecraft.client.gui.components.EditBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Text boxes: steel border instead of light grey (focused stays white). */
@Mixin(EditBox.class)
abstract class SkinEditBoxMixin {
    @ModifyConstant(method = "renderWidget", require = 0, constant = @Constant(intValue = -6250336))
    private int deadzone$border(int grey) { return Skin.STEEL_LINE; }
}
