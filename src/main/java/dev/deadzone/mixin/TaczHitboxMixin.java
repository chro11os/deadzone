package dev.deadzone.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.deadzone.Gunman;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Every TaCZ bullet tests an entity against HitboxHelper.getFixedBoundingBox(target, shooter). Grow it for soldiers and
 * bandits only, so they're easier to hit without changing their real size (pathing through doors, collisions).
 * Headshots are TaCZ's band around eye height, so the head grows sideways with the box but not taller.
 */
@Pseudo
@Mixin(targets = "com.tacz.guns.util.HitboxHelper", remap = false)
abstract class TaczHitboxMixin {
    @ModifyReturnValue(method = "getFixedBoundingBox", at = @At("RETURN"), require = 0)
    private static AABB deadzone$grow(AABB box, @Local(argsOnly = true, ordinal = 0) Entity target) {
        return Gunman.bulletBox(target, box);
    }
}
