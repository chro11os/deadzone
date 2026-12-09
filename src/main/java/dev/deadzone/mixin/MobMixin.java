package dev.deadzone.mixin;

import dev.deadzone.GameEvents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.level.ServerLevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Every vanilla spawn path calls finalizeSpawn before adding the mob; refused mobs are dropped in ServerLevelMixin / WorldGenRegionMixin. */
@Mixin(Mob.class)
abstract class MobMixin {
    @Inject(method = "finalizeSpawn", at = @At("HEAD"))
    private void deadzone$checkSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
                                     SpawnGroupData data, CompoundTag tag, CallbackInfoReturnable<SpawnGroupData> cir) {
        GameEvents.checkSpawn((Mob) (Object) this, level, reason);
    }
}
