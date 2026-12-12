package dev.deadzone;

import fuzs.forgeconfigapiport.api.config.v2.ForgeConfigRegistry;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.biome.v1.ModificationPhase;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.loot.v2.LootTableEvents;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootTableReference;
import java.util.Set;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.fml.config.ModConfig;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Fabric entrypoint. Registration happens in static fields (Fabric registries are open during mod init),
 * and the fields are Suppliers so the rest of the code reads the same as the Forge build ({@code Deadzone.X.get()}).
 */
public class Deadzone implements ModInitializer {
    public static final String MODID = "deadzone";

    static final Supplier<Feature<NoneFeatureConfiguration>> RUINED_HOUSE = reg(BuiltInRegistries.FEATURE, "ruined_house", new RuinFeature(false));
    static final Supplier<Feature<NoneFeatureConfiguration>> MILITARY_CACHE = reg(BuiltInRegistries.FEATURE, "military_cache", new RuinFeature(true));

    /** Lives in DzAttributes: it must exist before vanilla builds the player's attributes, which happens before mod init. */
    static final Supplier<Attribute> BALLISTIC_RESISTANCE = () -> DzAttributes.BALLISTIC_RESISTANCE;

    static final Supplier<Block> LAUNCH_BEACON = reg(BuiltInRegistries.BLOCK, "launch_beacon",
            new Extraction.Beacon(BlockBehaviour.Properties.of().strength(3.5f).sound(SoundType.LODESTONE).lightLevel(s -> 7))); // drops by hand, so you can move your base
    static final Supplier<Item> LAUNCH_BEACON_ITEM = reg(BuiltInRegistries.ITEM, "launch_beacon", new BlockItem(LAUNCH_BEACON.get(), new Item.Properties()));

    static final Supplier<Block> SHOP = reg(BuiltInRegistries.BLOCK, "shop",
            new Shop.ShopBlock(BlockBehaviour.Properties.of().strength(2.5f).sound(SoundType.WOOD)));
    static final Supplier<Item> SHOP_ITEM = reg(BuiltInRegistries.ITEM, "shop", new BlockItem(SHOP.get(), new Item.Properties()));
    static final Supplier<Block> ROULETTE = reg(BuiltInRegistries.BLOCK, "roulette",
            new Roulette.TableBlock(BlockBehaviour.Properties.of().strength(2.5f).sound(SoundType.WOOD)));
    static final Supplier<Item> ROULETTE_ITEM = reg(BuiltInRegistries.ITEM, "roulette", new BlockItem(ROULETTE.get(), new Item.Properties()));
    static final Supplier<Block> FACTION_DESK = reg(BuiltInRegistries.BLOCK, "faction_desk",
            new Faction.DeskBlock(BlockBehaviour.Properties.of().strength(2.5f).sound(SoundType.WOOD)));
    static final Supplier<Item> FACTION_DESK_ITEM = reg(BuiltInRegistries.ITEM, "faction_desk", new BlockItem(FACTION_DESK.get(), new Item.Properties()));
    static final Supplier<Block> ENCHANTER = reg(BuiltInRegistries.BLOCK, "enchanter",
            new Enchanter.AnvilBlock(BlockBehaviour.Properties.of().strength(5f, 1200f).sound(SoundType.ANVIL).noOcclusion()));
    static final Supplier<Item> ENCHANTER_ITEM = reg(BuiltInRegistries.ITEM, "enchanter", new BlockItem(ENCHANTER.get(), new Item.Properties()));
    static final Supplier<net.minecraft.world.inventory.MenuType<Enchanter.Menu>> ENCHANTER_MENU = reg(BuiltInRegistries.MENU, "enchanter", Enchanter.TYPE);
    /** Found in loot; goes straight into your balance (Bank.depositCash). */
    static final Supplier<Item> CASH = reg(BuiltInRegistries.ITEM, "cash", new Item(new Item.Properties()));
    // Lit by LambDynamicLights (assets/deadzone/dynamiclights/item/flashlight.json) when held in either hand.
    static final Supplier<Item> FLASHLIGHT = reg(BuiltInRegistries.ITEM, "flashlight", new Item(new Item.Properties().stacksTo(1)));

    static final Supplier<EntityType<LootBox>> LOOT_BOX = reg(BuiltInRegistries.ENTITY_TYPE, "loot_box",
            EntityType.Builder.<LootBox>of(LootBox::new, MobCategory.MISC).sized(0.6f, 0.5f).clientTrackingRange(8).build(MODID + ":loot_box"));

    /** The Hologram skill's copy of you. */
    static final Supplier<EntityType<Hologram>> HOLOGRAM = hologram();

    private static Supplier<EntityType<Hologram>> hologram() {
        EntityType<Hologram> type = FabricEntityTypeBuilder.<Hologram>createMob().spawnGroup(MobCategory.MISC).entityFactory(Hologram::new)
                .dimensions(EntityDimensions.scalable(0.6f, 1.8f)).trackRangeChunks(10).defaultAttributes(Hologram::attributes).build();
        return reg(BuiltInRegistries.ENTITY_TYPE, "hologram", type);
    }

    /** Workers, the trader and the quest giver on your base. */
    static final Supplier<EntityType<BaseBot>> BASE_BOT = baseBot();

    private static Supplier<EntityType<BaseBot>> baseBot() {
        EntityType<BaseBot> type = FabricEntityTypeBuilder.<BaseBot>createMob().spawnGroup(MobCategory.MISC).entityFactory(BaseBot::new)
                .dimensions(EntityDimensions.scalable(0.6f, 1.8f)).trackRangeChunks(8).defaultAttributes(BaseBot::attributes).build();
        return reg(BuiltInRegistries.ENTITY_TYPE, "base_bot", type);
    }

    private static final List<Item> SPAWN_EGGS = new ArrayList<>();

    // Two hostile factions: the army (soldiers) and bandits. They fight players and each other.
    static final Supplier<EntityType<Gunman>> SOLDIER = gunman("soldier", 0x4b5320, 0x2b2f1a);
    static final Supplier<EntityType<Gunman>> BANDIT = gunman("bandit", 0x26221f, 0x7a1f1f);

    private static Supplier<EntityType<Gunman>> gunman(String id, int eggBase, int eggSpots) {
        // Surface only (heightmap), day or night. Fabric's builder also registers the spawn placement and default attributes.
        EntityType<Gunman> type = FabricEntityTypeBuilder.<Gunman>createMob()
                .spawnGroup(MobCategory.MONSTER)
                .entityFactory(Gunman::new)
                .dimensions(EntityDimensions.scalable(0.6f, 1.8f))
                .trackRangeChunks(16) // 256 blocks for long-range fights, still capped by view distance
                .spawnRestriction(SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Deadzone::canGunmanSpawn)
                .defaultAttributes(Gunman::attributes)
                .build();
        Registry.register(BuiltInRegistries.ENTITY_TYPE, new ResourceLocation(MODID, id), type);
        SPAWN_EGGS.add(Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(MODID, id + "_spawn_egg"),
                new SpawnEggItem(type, eggBase, eggSpots, new Item.Properties())));
        return () -> type;
    }

    private static <V, T extends V> Supplier<T> reg(Registry<V> registry, String id, T value) {
        Registry.register(registry, new ResourceLocation(MODID, id), value);
        return () -> value;
    }

    @Override
    public void onInitialize() {
        AbilitySounds.register();
        ForgeConfigRegistry.INSTANCE.register(MODID, ModConfig.Type.COMMON, Config.SPEC);

        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries -> {
            entries.accept(LAUNCH_BEACON_ITEM.get());
            entries.accept(SHOP_ITEM.get());
            entries.accept(ROULETTE_ITEM.get());
            entries.accept(FACTION_DESK_ITEM.get());
            entries.accept(ENCHANTER_ITEM.get());
            entries.accept(CASH.get());
            entries.accept(FLASHLIGHT.get());
        });
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.SPAWN_EGGS).register(entries -> SPAWN_EGGS.forEach(entries::accept));

        biomes();
        cityChests();
        GameEvents.register();
        Extraction.register();
        Zone.register();
        Profile.register();
        Bank.register();
        Shop.register();
        ArmorPerks.register();
        BigStacks.register();
        Ranks.register();
        Stats.register();
        RaidEvents.register();
        Contracts.register();
        Roulette.register();
        Faction.register();
        Clans.register();
        Abilities.register();
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(Base::tick);
        // Always day: the clock stops at noon (the day count stays, so patrol size stays where it was).
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            Tacz.loadBreakableBlocks();
            var lvl = server.overworld();
            lvl.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false, server);
            lvl.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOFIRETICK).set(false, server); // fire never spreads or burns blocks
            lvl.setDayTime(lvl.getDayTime() / 24000L * 24000L + 6000L);
        });
        KillFeed.register();
        HitFeedback.register();
        hookTacz();
    }

    // Vanilla's monster cap would allow ~70 of them, so a local cap keeps fights readable.
    private static boolean canGunmanSpawn(EntityType<Gunman> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (level.getDifficulty() == Difficulty.PEACEFUL || !Mob.checkMobSpawnRules(type, level, reason, pos, random)) return false;
        if (reason != MobSpawnType.NATURAL) return true;
        if (Extraction.inAnySafeZone(level.getLevel().getServer(), pos)) return false;
        if (Zone.active(level.getLevel())) return false; // the match's player cap covers enemies too
        return level.getEntitiesOfClass(Gunman.class, new AABB(pos).inflate(64)).size() < Config.MAX_NEARBY_ENEMIES.get();
    }

    /** What the Forge build does with data/deadzone/forge/biome_modifier/*.json. */
    private static void biomes() {
        var overworld = BiomeSelectors.tag(BiomeTags.IS_OVERWORLD);
        for (String feature : List.of("ruined_house", "military_cache"))
            BiomeModifications.addFeature(overworld, GenerationStep.Decoration.SURFACE_STRUCTURES,
                    ResourceKey.create(Registries.PLACED_FEATURE, new ResourceLocation(MODID, feature)));

        BiomeModifications.addSpawn(overworld, MobCategory.MONSTER, BANDIT.get(), 60, 1, 3);
        BiomeModifications.addSpawn(overworld, MobCategory.MONSTER, SOLDIER.get(), 40, 2, 4);

        List<EntityType<?>> vanillaMonsters = List.of(EntityType.ZOMBIE, EntityType.ZOMBIE_VILLAGER, EntityType.HUSK, EntityType.DROWNED,
                EntityType.SKELETON, EntityType.STRAY, EntityType.CREEPER, EntityType.SPIDER, EntityType.CAVE_SPIDER, EntityType.SLIME,
                EntityType.ENDERMAN, EntityType.WITCH, EntityType.PHANTOM, EntityType.GUARDIAN, EntityType.PILLAGER);
        BiomeModifications.create(new ResourceLocation(MODID, "remove_vanilla_monsters")).add(ModificationPhase.REMOVALS, overworld,
                ctx -> vanillaMonsters.forEach(ctx.getSpawnSettings()::removeSpawnsOfEntityType));
    }

    /** Lost Cities building and rail-dungeon chests also get tiered loot and raw materials, so you don't have to mine. */
    private static void cityChests() {
        Set<ResourceLocation> tables = Set.of(new ResourceLocation("lostcities", "chests/lostcitychest"), new ResourceLocation("lostcities", "chests/raildungeonchest"));
        LootPool.Builder city = LootPool.lootPool().add(LootTableReference.lootTableReference(new ResourceLocation(MODID, "chests/city")));
        LootTableEvents.MODIFY.register((resources, loot, id, table, source) -> {
            if (tables.contains(id)) table.withPool(city);
        });
    }

    // ---- TaCZ (Refabricated) hooks, by reflection so the mod still loads without TaCZ ----
    // Refabricated keeps TaCZ's event classes but fires them through Fabric Event fields instead of the Forge bus:
    // GunShootEvent.CALLBACK (Callback.post) and EntityHurtByGunEvent.PRE (PreCallBack.post).

    private static void hookTacz() {
        String pkg = "com.tacz.guns.api.event.common.";
        try {
            Method getShooter = Class.forName(pkg + "GunShootEvent").getMethod("getShooter");
            listen(pkg + "GunShootEvent", "CALLBACK", pkg + "GunShootEvent$Callback", e -> {
                try {
                    GameEvents.onGunshot((LivingEntity) getShooter.invoke(e));
                } catch (ReflectiveOperationException ignored) {
                }
            });
        } catch (ReflectiveOperationException ignored) {
        }
        // Headshot damage comes from each gun's own head_shot_multiplier (tuned by deadzone/tools/tune-guns.ts).
        // The Forge build forced every headshot to kill; that's gone, only snipers one-shot now.
        try {
            // Hit and kill feedback. Both events fire on the client too; only the server's copy is used.
            Class<?> hurt = Class.forName(pkg + "EntityHurtByGunEvent");
            Method hurtAttacker = hurt.getMethod("getAttacker"), hurtEntity = hurt.getMethod("getHurtEntity"),
                    amount = hurt.getMethod("getAmount"), hurtHead = hurt.getMethod("isHeadShot"), hurtSide = hurt.getMethod("getLogicalSide");
            // Gun enchantments (Enchanter): Power scales the base damage, Marksman the headshot multiplier.
            Class<?> pre = Class.forName(pkg + "EntityHurtByGunEvent$Pre");
            Method baseAmount = hurt.getMethod("getBaseAmount"), headMul = hurt.getMethod("getHeadshotMultiplier"),
                    setBase = pre.getMethod("setBaseAmount", float.class), setHead = pre.getMethod("setHeadshotMultiplier", float.class);
            listen(pkg + "EntityHurtByGunEvent", "PRE", pkg + "EntityHurtByGunEvent$PreCallBack", e -> {
                try {
                    if (!"SERVER".equals(String.valueOf(hurtSide.invoke(e))) || !(hurtAttacker.invoke(e) instanceof net.minecraft.server.level.ServerPlayer p)) return;
                    float dmg = Enchanter.damageScale(p) * Abilities.damageScale(p, (Entity) hurtEntity.invoke(e)), head = Enchanter.headshotScale(p);
                    if (dmg != 1) setBase.invoke(e, (float) baseAmount.invoke(e) * dmg);
                    if (head != 1) setHead.invoke(e, (float) headMul.invoke(e) * head);
                } catch (ReflectiveOperationException | ClassCastException ignored) {
                }
            });
            listen(pkg + "EntityHurtByGunEvent", "POST", pkg + "EntityHurtByGunEvent$PostCallBack", e -> {
                try {
                    // Attacker is null when the shooter died or unloaded before the bullet landed.
                    if (!"SERVER".equals(String.valueOf(hurtSide.invoke(e))) || !(hurtAttacker.invoke(e) instanceof LivingEntity a)) return;
                    Enchanter.onHit(a, (Entity) hurtEntity.invoke(e), (float) amount.invoke(e));
                    HitFeedback.Server.onHit(a, (Entity) hurtEntity.invoke(e),
                            (float) amount.invoke(e), (boolean) hurtHead.invoke(e));
                } catch (ReflectiveOperationException | ClassCastException ignored) {
                }
            });
            Class<?> kill = Class.forName(pkg + "EntityKillByGunEvent");
            Method killAttacker = kill.getMethod("getAttacker"), killed = kill.getMethod("getKilledEntity"), killHead = kill.getMethod("isHeadShot"), killSide = kill.getMethod("getLogicalSide");
            listen(pkg + "EntityKillByGunEvent", "CALLBACK", pkg + "EntityKillByGunEvent$Callback", e -> {
                try {
                    if (!"SERVER".equals(String.valueOf(killSide.invoke(e))) || !(killAttacker.invoke(e) instanceof LivingEntity a)) return;
                    HitFeedback.Server.onKill(a, (boolean) killHead.invoke(e));
                    Ranks.onGunKill(a, (Entity) killed.invoke(e), (boolean) killHead.invoke(e));
                } catch (ReflectiveOperationException | ClassCastException ignored) {
                }
            });
        } catch (ReflectiveOperationException ignored) {
        }
    }

    /** Registers a handler on a TaCZ Fabric event field, implementing its single-method callback interface with a proxy. */
    @SuppressWarnings("unchecked")
    private static void listen(String eventClass, String field, String callbackClass, Consumer<Object> handler) throws ReflectiveOperationException {
        Class<?> callback = Class.forName(callbackClass);
        Event<Object> event = (Event<Object>) Class.forName(eventClass).getField(field).get(null);
        event.register(Proxy.newProxyInstance(callback.getClassLoader(), new Class<?>[]{callback}, (proxy, method, args) -> {
            if (method.getDeclaringClass() == Object.class) {
                return switch (method.getName()) {
                    case "equals" -> proxy == args[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    default -> "deadzone:" + field;
                };
            }
            handler.accept(args[0]);
            return null;
        }));
    }
}
