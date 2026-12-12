package dev.deadzone;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;

import java.lang.reflect.Method;
import java.util.function.Supplier;

/**
 * Thin reflection bridge to TACZ (or TaCZ: Refabricated on Fabric, which keeps the same API classes)'s IGunOperator, which lets any LivingEntity use a gun.
 * Reflection keeps TACZ a soft dependency: without it, NPCs just spawn unarmed.
 */
public final class Tacz {
    private static Method from, initialData, draw, shoot, bolt;
    static final boolean LOADED = init();

    private static boolean init() {
        try {
            Class<?> op = Class.forName("com.tacz.guns.api.entity.IGunOperator");
            from = op.getMethod("fromLivingEntity", LivingEntity.class);
            initialData = op.getMethod("initialData");
            draw = op.getMethod("draw", Supplier.class);
            shoot = op.getMethod("shoot", Supplier.class, Supplier.class);
            bolt = op.getMethod("bolt");
            return true;
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    /** A loaded gun stack. "DzMag" is our own tag, used to refill the magazine later. */
    static ItemStack gun(String id, String fireMode, int mag) {
        ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation("tacz", "modern_kinetic_gun")));
        if (stack.isEmpty()) return stack;
        CompoundTag tag = stack.getOrCreateTag();
        tag.putString("GunId", id.contains(":") ? id : "tacz:" + id);
        tag.putString("GunFireMode", fireMode);
        tag.putInt("DzMag", mag);
        refill(stack);
        return stack;
    }

    static void refill(ItemStack gun) {
        CompoundTag tag = gun.getTag();
        if (tag == null || !tag.contains("DzMag")) return;
        tag.putInt("GunCurrentAmmoCount", tag.getInt("DzMag"));
        tag.putBoolean("HasBulletInBarrel", true);
    }

    /** The gun's TACZ gun data (a CommonGunIndex's getGunData), or null. */
    private static Object gunData(ItemStack gun) {
        CompoundTag tag = gun.getTag();
        if (tag == null || !tag.contains("GunId")) return null;
        try {
            var index = (java.util.Optional<?>) Class.forName("com.tacz.guns.api.TimelessAPI").getMethod("getCommonGunIndex", ResourceLocation.class)
                    .invoke(null, new ResourceLocation(tag.getString("GunId")));
            if (index.isEmpty()) return null;
            return index.get().getClass().getMethod("getGunData").invoke(index.get());
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /** Fills a player's gun magazine to the gun's base size (extended mags aren't counted). Does nothing for anything else. */
    static void refillHeld(ItemStack gun) {
        Object data = gunData(gun);
        if (data == null) return;
        try {
            gun.getTag().putInt("GunCurrentAmmoCount", (int) data.getClass().getMethod("getAmmoAmount").invoke(data));
        } catch (ReflectiveOperationException ignored) {
        }
    }

    /** A stack of rounds for this gun, or empty if it isn't a TACZ gun. */
    static ItemStack ammoFor(ItemStack gun, int rounds) {
        Object data = gunData(gun);
        if (data == null) return ItemStack.EMPTY;
        try {
            ItemStack ammo = new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation("tacz", "ammo")), rounds);
            if (ammo.isEmpty()) return ItemStack.EMPTY;
            ammo.getOrCreateTag().putString("AmmoId", String.valueOf(data.getClass().getMethod("getAmmoId").invoke(data)));
            return ammo;
        } catch (ReflectiveOperationException e) {
            return ItemStack.EMPTY;
        }
    }

    /** Must be called once before shooting; TACZ refuses to fire a gun that hasn't been drawn. */
    static void draw(LivingEntity e) {
        try {
            Object op = from.invoke(null, e);
            initialData.invoke(op);
            draw.invoke(op, (Supplier<ItemStack>) e::getMainHandItem);
        } catch (ReflectiveOperationException ignored) {
        }
    }

    /** Fires once if the gun's own rate of fire allows. Returns TACZ's ShootResult name, e.g. SUCCESS, COOL_DOWN, NO_AMMO. */
    static String shoot(LivingEntity e, float pitch, float yaw) {
        try {
            return String.valueOf(shoot.invoke(from.invoke(null, e), (Supplier<Float>) () -> pitch, (Supplier<Float>) () -> yaw));
        } catch (ReflectiveOperationException ex) {
            return "UNKNOWN_FAIL";
        }
    }

    static void bolt(LivingEntity e) {
        try {
            bolt.invoke(from.invoke(null, e));
        } catch (ReflectiveOperationException ignored) {
        }
    }

    record Gun(String id, String fireMode, int mag) {}

    private static final java.util.Map<String, String> TYPE_OF = new java.util.concurrent.ConcurrentHashMap<>();

    /** For mixins outside this package. */
    public static boolean isShotgun(ItemStack gun) { return "shotgun".equals(type(gun)); }

    /** The gun's TACZ type (rifle, shotgun, sniper...), or "" if unknown. */
    static String type(ItemStack gun) {
        if (byType.isEmpty()) byType = loadGuns();
        CompoundTag tag = gun.getTag();
        return tag == null ? "" : TYPE_OF.getOrDefault(tag.getString("GunId"), "");
    }

    /** How full the magazine of one of our NPC guns is, 0-1 (1 if it isn't one). */
    static float ammo(ItemStack gun) {
        CompoundTag tag = gun.getTag();
        if (tag == null || !tag.contains("DzMag")) return 1;
        return tag.getInt("GunCurrentAmmoCount") / (float) Math.max(1, tag.getInt("DzMag"));
    }

    private static java.util.Map<String, java.util.List<Gun>> byType = java.util.Map.of();

    /** Every gun the installed gun packs add, of the given TACZ types (rifle, smg, pistol, sniper...). Empty without TACZ. */
    static java.util.List<Gun> guns(java.util.Set<String> types) {
        if (byType.isEmpty()) byType = loadGuns(); // the index fills once the server's loaded the packs
        java.util.List<Gun> out = new java.util.ArrayList<>();
        for (String t : types) out.addAll(byType.getOrDefault(t, java.util.List.of()));
        return out;
    }

    @SuppressWarnings("unchecked")
    private static java.util.Map<String, java.util.List<Gun>> loadGuns() {
        java.util.Map<String, java.util.List<Gun>> m = new java.util.HashMap<>();
        try {
            var all = (java.util.Set<java.util.Map.Entry<ResourceLocation, Object>>) Class.forName("com.tacz.guns.api.TimelessAPI")
                    .getMethod("getAllCommonGunIndex").invoke(null);
            for (var e : all) {
                Object index = e.getValue(), data = index.getClass().getMethod("getGunData").invoke(index);
                String type = String.valueOf(index.getClass().getMethod("getType").invoke(index));
                int mag = (int) data.getClass().getMethod("getAmmoAmount").invoke(data);
                java.util.List<String> modes = ((java.util.List<?>) data.getClass().getMethod("getFireModeSet").invoke(data))
                        .stream().map(String::valueOf).toList();
                String mode = modes.contains("AUTO") ? "AUTO" : modes.contains("SEMI") || modes.isEmpty() ? "SEMI" : modes.get(0);
                TYPE_OF.put(e.getKey().toString(), type);
                m.computeIfAbsent(type, k -> new java.util.ArrayList<>()).add(new Gun(e.getKey().toString(), mode, Math.max(1, mag)));
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
        }
        return m;
    }

    /**
     * Fills TaCZ's list of bullet-breakable blocks from tacz-common.toml. Refabricated only does this from a config
     * load event it subscribes to after the config has already loaded, so without this the list stays empty.
     */
    static void loadBreakableBlocks() {
        if (!LOADED) return;
        try {
            Method init = Class.forName("com.tacz.guns.config.util.AmmoBlockConfigRead").getMethod("init");
            init.setAccessible(true); // the class is package-private
            init.invoke(null);
        } catch (ReflectiveOperationException e) {
            com.mojang.logging.LogUtils.getLogger().warn("Deadzone: couldn't load TaCZ's breakable blocks, bullets won't break glass", e);
        }
    }

    private Tacz() {}
}
