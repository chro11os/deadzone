package dev.deadzone;

import dev.deadzone.GameEvents.Tier;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.Level;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;

import java.util.Locale;
import java.util.UUID;

/**
 * A box of loot lying on the ground. Nothing is picked up by walking over it:
 * right-click to open it like a chest and take what you want.
 * Shows its tier and a despawn countdown above it; nearby drops merge into it (see GameEvents.onDrops).
 */
public class LootBox extends Entity {
    static final int SLOTS = 27;

    final SimpleContainer items = new SimpleContainer(SLOTS) {
        @Override
        public boolean stillValid(Player player) { return isAlive() && player.distanceToSqr(LootBox.this) < 64; }
    };
    private Tier tier = Tier.COMMON;
    private int ticksLeft;
    /** Supply drop: falls slowly and trails signal smoke so it can be found. */
    boolean supplyDrop;
    /** Raid airdrop: the player whose beam points at it. Cleared the first time anyone opens it. */
    UUID airdropOwner;
    /** Bait crate (Abilities): who planted it. Looks like loot, explodes when an enemy walks up. Never saved. */
    private net.minecraft.server.level.ServerPlayer baitOwner;
    private static final int BAIT_TICKS = 600;
    private static final double BAIT_LURE = 24, BAIT_TRIGGER = 2.5;

    void bait(net.minecraft.server.level.ServerPlayer owner) {
        baitOwner = owner;
        ticksLeft = BAIT_TICKS;
        updateLabel();
    }

    boolean isBait() { return baitOwner != null; }

    @Override
    public boolean shouldBeSaved() { return !isBait() && super.shouldBeSaved(); }

    private void tickBait(ServerLevel lvl) {
        if (--ticksLeft <= 0) {
            discard();
            return;
        }
        if (ticksLeft % 20 == 0) updateLabel();
        if (ticksLeft % 5 != 0) return;
        for (Gunman g : lvl.getEntitiesOfClass(Gunman.class, getBoundingBox().inflate(BAIT_LURE), g -> g.isAlive() && !g.turned())) {
            if (g.distanceTo(this) <= BAIT_TRIGGER) {
                discard();
                lvl.explode(this, lvl.damageSources().explosion(this, baitOwner), null, getX(), getY() + 0.3, getZ(), 4f, false,
                        Level.ExplosionInteraction.NONE);
                return;
            }
            if (g.getTarget() == null && ticksLeft % 20 == 0) g.getNavigation().moveTo(this, 1.0);
        }
    }

    public LootBox(EntityType<? extends LootBox> type, Level level) {
        super(type, level);
        setCustomNameVisible(true);
    }

    Tier tier() { return tier; }

    /** Sets the tier and restarts the countdown. Called for a new box and again whenever more loot merges in. */
    void refresh(Tier tier) {
        this.tier = tier;
        // max, so kill loot merging into a supply drop doesn't cut its longer timer short
        ticksLeft = Math.max(ticksLeft, (supplyDrop ? Config.SUPPLY_DROP_SECONDS : Config.LOOT_BOX_SECONDS).get() * 20);
        updateLabel();
    }

    private void updateLabel() {
        int seconds = (ticksLeft + 19) / 20;
        String tierName = tier.name().charAt(0) + tier.name().substring(1).toLowerCase(Locale.ROOT);
        setCustomName(Component.translatable(airdropOwner != null ? "deadzone.airdrop" : supplyDrop ? "deadzone.supply_drop" : "deadzone.loot_box", tierName).withStyle(tier.color)
                .append(Component.literal(String.format("  %d:%02d", seconds / 60, seconds % 60))
                        .withStyle(seconds <= 15 ? ChatFormatting.RED : ChatFormatting.GRAY))); // red for the last 15 seconds
    }

    @Override
    public void tick() {
        super.tick();
        if (!isNoGravity()) setDeltaMovement(getDeltaMovement().add(0, -0.04, 0));
        if (supplyDrop && getDeltaMovement().y < -0.15) setDeltaMovement(getDeltaMovement().x, -0.15, getDeltaMovement().z); // parachute
        move(MoverType.SELF, getDeltaMovement());
        setDeltaMovement(getDeltaMovement().scale(onGround() ? 0.5 : 0.98));
        if (level().isClientSide) return;
        if (isBait()) {
            tickBait((ServerLevel) level());
            return;
        }
        if (supplyDrop && tickCount % 10 == 0 && level() instanceof ServerLevel lvl)
            lvl.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, getX(), getY() + 0.6, getZ(), 1, 0.1, 0, 0.1, 0.01);
        if (--ticksLeft <= 0 || (ticksLeft % 10 == 0 && items.isEmpty())) { airdropDone(false); discard(); }
        else if (ticksLeft % 20 == 0) updateLabel();
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (isBait()) return InteractionResult.PASS;
        if (!level().isClientSide) airdropDone(true);
        if (!level().isClientSide)
            player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new ChestMenu(MenuType.GENERIC_9x3, id, inventory, items, 3),
                    Component.translatable("entity.deadzone.loot_box")));
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    private void airdropDone(boolean opened) {
        if (airdropOwner == null || level().getServer() == null) return;
        net.minecraft.server.level.ServerPlayer owner = level().getServer().getPlayerList().getPlayer(airdropOwner);
        airdropOwner = null;
        if (owner != null) RaidEvents.airdropLooted(owner, opened);
    }

    @Override
    public boolean isPickable() { return true; } // lets the crosshair target it

    @Override
    public boolean hurt(DamageSource source, float amount) { return false; } // stray bullets and explosions don't destroy loot

    @Override
    protected void defineSynchedData() {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.put("Items", items.createTag());
        tag.putInt("TicksLeft", ticksLeft);
        tag.putInt("Tier", tier.ordinal());
        tag.putBoolean("SupplyDrop", supplyDrop);
        if (airdropOwner != null) tag.putUUID("AirdropOwner", airdropOwner);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        items.fromTag(tag.getList("Items", Tag.TAG_COMPOUND));
        ticksLeft = tag.getInt("TicksLeft");
        tier = Tier.values()[Math.floorMod(tag.getInt("Tier"), Tier.values().length)];
        supplyDrop = tag.getBoolean("SupplyDrop");
        airdropOwner = tag.hasUUID("AirdropOwner") ? tag.getUUID("AirdropOwner") : null;
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() { return new ClientboundAddEntityPacket(this); }
}
