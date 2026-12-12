package dev.deadzone;

import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;

/**
 * A friendly person on your base: a hired worker, the trader or the quest giver (`role`). They can't be hurt, aren't
 * saved (BaseBots respawns them from the faction file), and stay near their post. The trader is also a vanilla merchant.
 */
public class BaseBot extends PathfinderMob implements Merchant {
    private static final EntityDataAccessor<String> ROLE = SynchedEntityData.defineId(BaseBot.class, EntityDataSerializers.STRING);

    String key = "";       // server only: "w:<worker id>", "trader" or "quest"
    String workerId = "";  // server only, workers
    private Player trading;
    private MerchantOffers offers;

    public BaseBot(EntityType<? extends BaseBot> type, Level level) { super(type, level); }

    static AttributeSupplier.Builder attributes() { return Mob.createMobAttributes().add(Attributes.MOVEMENT_SPEED, 0.25); }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(ROLE, "worker");
    }

    String role() { return entityData.get(ROLE); }

    void setRole(String role) { entityData.set(ROLE, role); }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new WaterAvoidingRandomStrollGoal(this, 0.6) {
            @Override public boolean canUse() { return trading == null && super.canUse(); }
        });
        goalSelector.addGoal(2, new LookAtPlayerGoal(this, Player.class, 8f));
        goalSelector.addGoal(3, new RandomLookAroundGoal(this));
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer p) {
            switch (role()) {
                case "trader" -> {
                    getNavigation().stop();
                    openTradingScreen(p, Component.literal("Trader"), 1);
                }
                case "quest" -> Quests.talk(p);
                default -> BaseBots.describe(p, workerId);
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY) && super.hurt(source, amount); // /kill only
    }

    @Override
    public boolean shouldBeSaved() { return false; }

    @Override
    public boolean removeWhenFarAway(double distance) { return false; }

    // ---- Merchant (the trader): barter, no money. Loot materials in, rarer ones out. ----

    @Override public void setTradingPlayer(Player p) { trading = p; }
    @Override public Player getTradingPlayer() { return trading; }

    @Override
    public MerchantOffers getOffers() {
        if (offers == null) {
            offers = new MerchantOffers();
            for (Object[] t : BaseBots.TRADES)
                offers.add(new MerchantOffer(new ItemStack((net.minecraft.world.item.Item) t[0], (int) t[1]),
                        new ItemStack((net.minecraft.world.item.Item) t[2], (int) t[3]), 1000, 0, 0f));
        }
        return offers;
    }

    @Override public void overrideOffers(MerchantOffers o) { offers = o; }
    @Override public void notifyTrade(MerchantOffer offer) { offer.increaseUses(); }
    @Override public void notifyTradeUpdated(ItemStack stack) {}
    @Override public int getVillagerXp() { return 0; }
    @Override public void overrideXp(int xp) {}
    @Override public boolean showProgressBar() { return false; }
    @Override public SoundEvent getNotifyTradeSound() { return SoundEvents.VILLAGER_YES; }
    @Override public boolean isClientSide() { return level().isClientSide; }
}
