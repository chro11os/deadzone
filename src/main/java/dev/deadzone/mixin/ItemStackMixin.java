package dev.deadzone.mixin;

import dev.deadzone.Rarity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Colours item names by rarity everywhere a name shows: tooltips, the name above the hotbar, the kill feed.
 * Vanilla wraps the name and styles the wrapper with its own rarity colour; a colour on the name itself wins over that.
 * A name that already has its own colour (shop icons, renamed items) keeps it.
 */
@Mixin(ItemStack.class)
abstract class ItemStackMixin {
    @Inject(method = "getHoverName", at = @At("RETURN"), cancellable = true)
    private void deadzone$rarityColor(CallbackInfoReturnable<Component> cir) {
        ChatFormatting c = Rarity.color((ItemStack) (Object) this);
        Component name = cir.getReturnValue();
        if (c != null && name.getStyle().getColor() == null) cir.setReturnValue(name.copy().withStyle(c));
    }
}
