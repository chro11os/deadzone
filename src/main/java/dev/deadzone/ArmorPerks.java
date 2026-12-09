package dev.deadzone;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ArmorMaterials;
import com.google.common.collect.Multimap;
import net.fabricmc.fabric.api.item.v1.ModifyItemAttributeModifiersCallback;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Gives every armor piece, vanilla or modded, perks by tier: ballistic resistance and bonus health.
 * Modded armor is also normalized to its tier's vanilla defense values (configurable).
 */
final class ArmorPerks {

    enum ArmorTier {
        LEATHER(ArmorMaterials.LEATHER), CHAIN(ArmorMaterials.CHAIN), IRON(ArmorMaterials.IRON),
        DIAMOND(ArmorMaterials.DIAMOND), NETHERITE(ArmorMaterials.NETHERITE);

        final ArmorMaterials vanilla;

        ArmorTier(ArmorMaterials vanilla) { this.vanilla = vanilla; }
    }

    // One fixed id per armor slot, so the four pieces stack instead of overwriting each other.
    private static final UUID[] SLOT_IDS = {
            UUID.fromString("6f0a5c1e-3b7d-4a55-9d0b-5b1c0d1e0001"), UUID.fromString("6f0a5c1e-3b7d-4a55-9d0b-5b1c0d1e0002"),
            UUID.fromString("6f0a5c1e-3b7d-4a55-9d0b-5b1c0d1e0003"), UUID.fromString("6f0a5c1e-3b7d-4a55-9d0b-5b1c0d1e0004")};

    static ArmorTier tierOf(ArmorItem item) {
        // 1. explicit "modid:item=TIER" entries from the config
        String id = String.valueOf(BuiltInRegistries.ITEM.getKey(item));
        for (String entry : Config.ARMOR_TIER_OVERRIDES.get()) {
            int eq = entry.lastIndexOf('=');
            if (eq <= 0) continue;
            String key = entry.substring(0, eq).trim(); // exact id, or a prefix ending in *
            if (key.endsWith("*") ? id.startsWith(key.substring(0, key.length() - 1)) : key.equals(id)) {
                try {
                    return ArmorTier.valueOf(entry.substring(eq + 1).trim().toUpperCase(Locale.ROOT));
                } catch (IllegalArgumentException ignored) { // bad tier name in config: fall through to auto
                }
            }
        }
        // 2. vanilla materials map directly
        ArmorMaterial material = item.getMaterial();
        if (material instanceof ArmorMaterials vanilla) {
            return switch (vanilla) {
                case LEATHER -> ArmorTier.LEATHER;
                case CHAIN, GOLD -> ArmorTier.CHAIN;
                case IRON, TURTLE -> ArmorTier.IRON;
                case DIAMOND -> ArmorTier.DIAMOND;
                case NETHERITE -> ArmorTier.NETHERITE;
            };
        }
        // 3. modded: the highest vanilla tier this piece matches for its own slot.
        // Compared per slot because some mods give every piece its own one-slot material.
        for (int i = ArmorTier.values().length - 1; i > 0; i--) {
            ArmorTier tier = ArmorTier.values()[i];
            if (tier == ArmorTier.NETHERITE && material.getToughness() < 3f) continue; // same defense as diamond; toughness tells them apart
            if (item.getDefense() >= tier.vanilla.getDefenseForType(item.getType())) return tier;
        }
        return ArmorTier.LEATHER;
    }

    private static double perTier(List<? extends Number> values, ArmorTier tier) {
        return tier.ordinal() < values.size() ? values.get(tier.ordinal()).doubleValue() : 0;
    }

    static void register() {
        ModifyItemAttributeModifiersCallback.EVENT.register(ArmorPerks::onModifiers);
    }

    private static void onModifiers(ItemStack stack, EquipmentSlot slot, Multimap<Attribute, AttributeModifier> mods) {
        if (!(stack.getItem() instanceof ArmorItem armor) || slot != armor.getEquipmentSlot()) return;
        if (!Config.SPEC.isLoaded()) return; // tooltips can be built before the config file is read
        ArmorTier tier = tierOf(armor);
        UUID id = SLOT_IDS[slot.getIndex()];

        if (Config.NORMALIZE_MODDED_ARMOR.get() && !(armor.getMaterial() instanceof ArmorMaterials)) {
            mods.removeAll(Attributes.ARMOR);
            mods.removeAll(Attributes.ARMOR_TOUGHNESS);
            mods.removeAll(Attributes.KNOCKBACK_RESISTANCE);
            ArmorMaterials v = tier.vanilla;
            mods.put(Attributes.ARMOR, new AttributeModifier(id, "Deadzone armor", v.getDefenseForType(armor.getType()), AttributeModifier.Operation.ADDITION));
            if (v.getToughness() > 0)
                mods.put(Attributes.ARMOR_TOUGHNESS, new AttributeModifier(id, "Deadzone toughness", v.getToughness(), AttributeModifier.Operation.ADDITION));
            if (v.getKnockbackResistance() > 0)
                mods.put(Attributes.KNOCKBACK_RESISTANCE, new AttributeModifier(id, "Deadzone knockback resistance", v.getKnockbackResistance(), AttributeModifier.Operation.ADDITION));
        }

        double ballistic = perTier(Config.BALLISTIC_RESISTANCE_PER_PIECE.get(), tier);
        double health = perTier(Config.BONUS_HEALTH_PER_PIECE.get(), tier);
        if (ballistic > 0) mods.put(Deadzone.BALLISTIC_RESISTANCE.get(), new AttributeModifier(id, "Deadzone ballistic resistance", ballistic, AttributeModifier.Operation.ADDITION));
        if (health > 0) mods.put(Attributes.MAX_HEALTH, new AttributeModifier(id, "Deadzone bonus health", health, AttributeModifier.Operation.ADDITION));
    }

    private ArmorPerks() {}
}
