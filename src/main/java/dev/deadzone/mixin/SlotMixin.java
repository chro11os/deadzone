package dev.deadzone.mixin;

import dev.deadzone.KnifeSlot;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The knife slot in any menu: only knives go in, and its knife only comes out when swapped for another knife. */
@Mixin(Slot.class)
abstract class SlotMixin {
    @Shadow @Final public Container container;
    @Shadow public abstract int getContainerSlot();
    @Shadow public abstract ItemStack getItem();

    @Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
    private void deadzone$knifeOnly(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (KnifeSlot.slot(container, getContainerSlot()) && !KnifeSlot.is(stack)) cir.setReturnValue(false);
    }

    @Inject(method = "mayPickup", at = @At("HEAD"), cancellable = true)
    private void deadzone$keepKnife(Player player, CallbackInfoReturnable<Boolean> cir) {
        if (KnifeSlot.slot(container, getContainerSlot()) && KnifeSlot.is(getItem()) && !player.isCreative()
                && !KnifeSlot.is(player.containerMenu.getCarried())) cir.setReturnValue(false);
    }
}
