package dev.deadzone.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.deadzone.DzAttributes;
import dev.deadzone.GameEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
abstract class PlayerMixin {
    /** Gives every player the ballistic resistance attribute (Forge: EntityAttributeModificationEvent). */
    @Inject(method = "createAttributes", at = @At("RETURN"))
    private static void deadzone$addBallisticResistance(CallbackInfoReturnable<AttributeSupplier.Builder> cir) {
        cir.getReturnValue().add(DzAttributes.BALLISTIC_RESISTANCE);
    }

    /** Damage before armor (Forge: LivingHurtEvent, fired at the same point). Player overrides actuallyHurt without calling super. */
    @ModifyVariable(method = "actuallyHurt", at = @At("HEAD"), argsOnly = true)
    private float deadzone$onHurt(float amount, @Local(argsOnly = true) DamageSource source) {
        return GameEvents.onPlayerHurt((Player) (Object) this, source, amount);
    }
}
