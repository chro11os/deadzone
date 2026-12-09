package dev.deadzone;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;

/**
 * Kept apart from Deadzone because vanilla builds the player's default attributes during bootstrap, before mod init,
 * and PlayerMixin adds this one there. Loading this class registers it on first use.
 */
public final class DzAttributes {
    /** Percent of damage from soldiers and bandits (and bleed chance) ignored. Granted by armor, see ArmorPerks. */
    public static final Attribute BALLISTIC_RESISTANCE = Registry.register(BuiltInRegistries.ATTRIBUTE,
            new ResourceLocation(Deadzone.MODID, "ballistic_resistance"),
            new RangedAttribute("attribute.deadzone.ballistic_resistance", 0, 0, 90).setSyncable(true));

    private DzAttributes() {}
}
