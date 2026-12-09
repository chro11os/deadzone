package dev.deadzone.mixin.client;

import dev.deadzone.Skin;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Tooltips (menus and items): dark steel body with a steel-blue frame instead of vanilla's purple. */
@Mixin(TooltipRenderUtil.class)
abstract class SkinTooltipMixin {
    @ModifyConstant(method = "renderTooltipBackground", require = 0, constant = @Constant(intValue = -267386864))
    private static int deadzone$body(int c) { return 0xF00B1117; }

    @ModifyConstant(method = "renderTooltipBackground", require = 0, constant = @Constant(intValue = 1347420415))
    private static int deadzone$top(int c) { return Skin.STEEL_LINE; }

    @ModifyConstant(method = "renderTooltipBackground", require = 0, constant = @Constant(intValue = 1344798847))
    private static int deadzone$bottom(int c) { return 0xFF2C4A66; }
}
