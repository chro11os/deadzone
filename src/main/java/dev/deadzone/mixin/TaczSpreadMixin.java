package dev.deadzone.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.deadzone.MoveSpread;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * TaCZ's shootOnce works out each shot's final inaccuracy as max(0, modified value): the only Math.max(float, float)
 * in that method. Scale it while the shooter moves or is airborne. Players and NPCs both shoot through here.
 */
@Pseudo
@Mixin(targets = "com.tacz.guns.item.ModernKineticGunScriptAPI", remap = false)
abstract class TaczSpreadMixin {
    @Shadow private LivingEntity shooter;

    @ModifyExpressionValue(method = "shootOnce", at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(FF)F"), require = 0)
    private float deadzone$moveSpread(float inaccuracy) {
        return shooter == null ? inaccuracy : inaccuracy * MoveSpread.spread(shooter);
    }
}
