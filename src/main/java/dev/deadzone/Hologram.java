package dev.deadzone;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The Hologram skill's copy of you: runs straight ahead, soaks up bullets, gone after 8 seconds. */
public class Hologram extends PathfinderMob {
    private static final int LIFE_TICKS = 160;
    private static final float RUN_SPEED = 0.13f; // about a sprinting player

    public Hologram(EntityType<? extends Hologram> type, Level level) { super(type, level); }

    static AttributeSupplier.Builder attributes() { return Mob.createMobAttributes(); }

    /** Higher ranks stop falling for it sooner: 8s at Copper 1, about 3.5s at Netherite. */
    boolean fools(Gunman g) { return tickCount < LIFE_TICKS - 5 * Math.max(0, g.rank()); }

    @Override
    public void travel(Vec3 input) {
        setSpeed(RUN_SPEED);
        super.travel(new Vec3(0, input.y, 1));
        if (horizontalCollision && onGround()) jumpFromGround();
    }

    @Override
    public void tick() {
        super.tick();
        yHeadRot = yBodyRot = getYRot();
        if (level() instanceof ServerLevel lvl && tickCount >= LIFE_TICKS) {
            lvl.sendParticles(ParticleTypes.POOF, getX(), getY() + 1, getZ(), 20, 0.3, 0.6, 0.3, 0.02);
            discard();
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) discard(); // /kill
        else if (level() instanceof ServerLevel lvl)
            lvl.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1.2, getZ(), 4, 0.2, 0.3, 0.2, 0.05);
        return false;
    }

    @Override
    public boolean shouldBeSaved() { return false; }
}
