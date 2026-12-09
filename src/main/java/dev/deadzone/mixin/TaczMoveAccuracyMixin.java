package dev.deadzone.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** TaCZ gives every gun worse spread while moving. Players get the standing spread instead; NPCs keep the penalty. */
@Pseudo
@Mixin(targets = "com.tacz.guns.resource.pojo.data.gun.InaccuracyType", remap = false)
abstract class TaczMoveAccuracyMixin {
    @SuppressWarnings({"unchecked", "rawtypes"}) // TaCZ's enum isn't on the compile classpath
    @Inject(method = "getInaccuracyType", at = @At("RETURN"), cancellable = true, require = 0)
    private static void deadzone$standWhileMoving(LivingEntity shooter, CallbackInfoReturnable cir) {
        if (shooter instanceof Player && cir.getReturnValue() instanceof Enum<?> type && type.name().equals("MOVE"))
            cir.setReturnValue(Enum.valueOf((Class) type.getDeclaringClass(), "STAND"));
    }
}
