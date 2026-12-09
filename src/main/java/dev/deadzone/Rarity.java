package dev.deadzone;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.deadzone.GameEvents.Tier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TooltipFlag;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Rarity of an item, in the loot box tiers (Common to Legendary), for coloured names and a tooltip line.
 * Guns, attachments, ammo, meds and the rest of the tier loot: the lowest tier table they drop from.
 * Armor: its ArmorPerks tier (leather = Common ... netherite = Legendary). Knives and swords: their material.
 * Anything else (raw materials, blocks) has no rarity.
 */
public final class Rarity {
    private static final String[] GUN_TAGS = {"GunId", "AttachmentId", "AmmoId"};
    private static final Pattern ID = Pattern.compile("(GunId|AttachmentId|AmmoId):\"([^\"]+)\"");
    /** "item" or "item|GunId value" -> lowest tier it drops at. Read once from the mod's own tier tables. */
    private static final Map<String, Tier> LOOT = load();
    private static final Map<Item, Tier> ARMOR = new ConcurrentHashMap<>();

    private static Map<String, Tier> load() {
        Map<String, Tier> m = new HashMap<>();
        for (Tier t : Tier.values()) {
            String path = "/data/deadzone/loot_tables/tiers/" + t.name().toLowerCase(java.util.Locale.ROOT) + ".json";
            try (InputStream in = Rarity.class.getResourceAsStream(path)) {
                if (in == null) continue;
                JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                for (JsonElement pool : root.getAsJsonArray("pools"))
                    for (JsonElement el : pool.getAsJsonObject().getAsJsonArray("entries")) {
                        JsonObject e = el.getAsJsonObject();
                        if (!e.has("name")) continue;
                        String key = e.get("name").getAsString();
                        Matcher id = ID.matcher(e.toString().replace("\\\"", "\""));
                        if (id.find()) key += "|" + id.group(2);
                        m.putIfAbsent(key, t); // tables go Common to Legendary, so the first one is the lowest
                    }
            } catch (Exception ignored) { // a broken table just leaves its items unranked
            }
        }
        com.mojang.logging.LogUtils.getLogger().info("Rarity: ranked {} loot entries", m.size());
        return m;
    }

    static Tier of(ItemStack s) {
        if (s.isEmpty()) return null;
        Item item = s.getItem();
        if (item instanceof ArmorItem armor) return armor(armor);
        if (item instanceof SwordItem sword) return switch (sword.getTier().getLevel()) {
            case 0 -> Tier.COMMON; // wood, gold
            case 1 -> Tier.UNCOMMON; // stone
            case 2 -> Tier.RARE; // iron
            case 3 -> Tier.EPIC; // diamond
            default -> Tier.LEGENDARY; // netherite and up
        };
        String key = String.valueOf(BuiltInRegistries.ITEM.getKey(item));
        CompoundTag tag = s.getTag();
        if (tag != null && key.startsWith("tacz:"))
            for (String t : GUN_TAGS) if (tag.contains(t)) return LOOT.get(key + "|" + tag.getString(t));
        return LOOT.get(key);
    }

    private static Tier armor(ArmorItem armor) {
        Tier cached = ARMOR.get(armor);
        if (cached != null) return cached;
        if (!Config.SPEC.isLoaded()) return null; // overrides aren't read yet; try again next time
        Tier t = Tier.values()[ArmorPerks.tierOf(armor).ordinal()]; // both go 5 steps, low to high
        ARMOR.put(armor, t);
        return t;
    }

    /** Name colour for ItemStackMixin, or null to leave the name alone. Common stays the default white. */
    public static ChatFormatting color(ItemStack s) {
        Tier t = of(s);
        return t == null || t == Tier.COMMON ? null : t.color;
    }

    /** "Epic (4/5)" under the name. Registered after Enchanter's lines so it sits right under the name. */
    static void tooltip(ItemStack s, TooltipFlag flag, List<Component> lines) {
        Tier t = of(s);
        if (t == null || lines.isEmpty()) return;
        String name = t.name().charAt(0) + t.name().substring(1).toLowerCase(java.util.Locale.ROOT);
        lines.add(1, Component.literal(name + " (" + (t.ordinal() + 1) + "/" + Tier.values().length + ")").withStyle(t.color));
    }

    private Rarity() {}
}
