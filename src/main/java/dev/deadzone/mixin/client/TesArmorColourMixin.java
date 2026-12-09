package dev.deadzone.mixin.client;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Damage numbers are white while the target still has armor, and TSLAT's own damage colour (red) once it's health.
 * Broken armor is stripped to 0 by HitFeedback, and the armor attribute syncs, so the client can just ask.
 */
@Pseudo
@Mixin(targets = "net.tslat.tes.core.state.EntityState", remap = false)
abstract class TesArmorColourMixin {
    @Shadow @Final protected LivingEntity entity;

    @ModifyArg(method = "handleHealthChange",
            at = @At(value = "INVOKE", target = "Lnet/tslat/tes/core/particle/type/DamageParticle;withColour(I)Lnet/tslat/tes/core/particle/type/TextParticle;"),
            require = 0)
    private int deadzone$armorColour(int health) {
        return entity.getArmorValue() > 0 ? 0xFFFFFFFF : health;
    }
}
