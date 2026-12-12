package dev.deadzone.mixin.client;

import dev.deadzone.DzParticleLife;
import net.minecraft.world.entity.LivingEntity;
import net.tslat.tes.api.TESParticle;
import net.tslat.tes.core.particle.TESParticleManager;
import net.tslat.tes.core.particle.type.DamageParticle;
import net.tslat.tes.core.state.EntityState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Damage numbers add up per enemy instead of stacking. Each hit retires the last number and spawns a new one with the
 * running total; once a second passes with no hit, the next hit starts a fresh total.
 */
@Pseudo
@Mixin(value = EntityState.class, remap = false)
abstract class TesDamageSumMixin {
    private static final long WINDOW_TICKS = 20;

    @Shadow @Final protected LivingEntity entity;
    @Shadow protected float currentHealth;
    @Shadow protected float lastHealth;

    @Unique private DamageParticle dz$last;
    @Unique private double dz$sum;
    @Unique private long dz$lastTick = Long.MIN_VALUE;

    @Redirect(method = "handleHealthChange",
            at = @At(value = "INVOKE", target = "Lnet/tslat/tes/core/particle/TESParticleManager;addParticle(Lnet/tslat/tes/api/TESParticle;)V"),
            require = 0)
    private void deadzone$sum(TESParticle<?> p) {
        if (p instanceof DamageParticle) {
            long now = entity.level().getGameTime();
            boolean fresh = dz$last == null || now - dz$lastTick > WINDOW_TICKS;
            double hit = lastHealth - currentHealth;
            if (!fresh && dz$last instanceof DzParticleLife old) {
                old.dz$kill();
                p = new DamageParticle(((EntityState) (Object) this), new org.joml.Vector3f(
                        (float) entity.getX(), (float) entity.getY(0.5), (float) entity.getZ()), dz$sum + hit)
                        .withColour(((DamageParticle) p).getColour());
            }
            dz$sum = fresh ? hit : dz$sum + hit;
            dz$lastTick = now;
            dz$last = (DamageParticle) p;
        }
        TESParticleManager.addParticle(p);
    }
}
