package dev.deadzone.mixin.client;

import dev.deadzone.DzParticleLife;
import net.tslat.tes.core.particle.type.GenericTESParticle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

@Pseudo
@Mixin(value = GenericTESParticle.class, remap = false)
abstract class TesParticleLifeMixin implements DzParticleLife {
    @Shadow protected int lifetime;

    @Override
    public void dz$kill() {
        lifetime = -1; // isValid() is lifetime >= 0
    }
}
