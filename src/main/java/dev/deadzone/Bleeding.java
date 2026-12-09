package dev.deadzone;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

/** Deals 1 damage every 2 seconds until it runs out. Milk does not cure it (MilkBucketItemMixin). */
public class Bleeding extends MobEffect {
    public Bleeding() { super(MobEffectCategory.HARMFUL, 0x8a0303); }

    /** For MilkBucketItemMixin, which lives outside this package. */
    public static MobEffect effect() { return Deadzone.BLEEDING.get(); }

    @Override
    public void applyEffectTick(LivingEntity entity, int amplifier) {
        if (entity.getHealth() > 1f) entity.hurt(entity.damageSources().magic(), 1f); // never the killing blow
    }

    @Override
    public boolean isDurationEffectTick(int duration, int amplifier) { return duration % 40 == 0; }
}
