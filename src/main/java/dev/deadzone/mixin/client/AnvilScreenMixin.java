package dev.deadzone.mixin.client;

import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Shows the real level cost instead of "Too Expensive!" (AnvilMenuMixin removes the cap itself). */
@Mixin(AnvilScreen.class)
abstract class AnvilScreenMixin {
    @ModifyConstant(method = "renderLabels", constant = @Constant(intValue = 40))
    private int deadzone$noCostCap(int cap) { return Integer.MAX_VALUE; }
}
