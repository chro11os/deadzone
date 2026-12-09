package dev.deadzone.mixin;

import net.minecraft.world.inventory.AnvilMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** No "Too Expensive!": anvil jobs of 40+ levels go through as long as you have the levels. */
@Mixin(AnvilMenu.class)
abstract class AnvilMenuMixin {
    // Third 40 in createResult is the "cost >= 40 -> no result" check. The first is an unrelated cost in the
    // enchantment loop; the second clamps rename-only jobs to 39, which is left as is.
    @ModifyConstant(method = "createResult", constant = @Constant(intValue = 40, ordinal = 2))
    private int deadzone$noCostCap(int cap) { return Integer.MAX_VALUE; }
}
