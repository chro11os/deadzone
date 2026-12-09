package dev.deadzone;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

/** Defaults are the "arcade" preset: regular patrols, lots of loot. */
final class Config {
    private static final ForgeConfigSpec.Builder B = new ForgeConfigSpec.Builder();

    static final ForgeConfigSpec.IntValue PATROL_INTERVAL = B.comment("Seconds between army patrols and bandit raids. 0 disables them.")
            .defineInRange("patrolIntervalSeconds", 300, 0, 86400);
    static final ForgeConfigSpec.IntValue PATROL_BASE = B.comment("Patrol size on day 0.")
            .defineInRange("patrolBaseSize", 2, 1, 50);
    static final ForgeConfigSpec.IntValue PATROL_PER_DAY = B.comment("Extra enemies per in-game day survived.")
            .defineInRange("patrolSizePerDay", 1, 0, 20);
    static final ForgeConfigSpec.IntValue PATROL_MAX = B.comment("Hard cap on patrol size.")
            .defineInRange("patrolMaxSize", 8, 1, 50);
    static final ForgeConfigSpec.DoubleValue BANDIT_RAID_CHANCE = B.comment("Chance a patrol is a bandit raid instead of an army squad.")
            .defineInRange("banditRaidChance", 0.35, 0.0, 1.0);
    static final ForgeConfigSpec.IntValue MAX_NEARBY_ENEMIES = B.comment("Natural spawning stops once this many soldiers and bandits are within 64 blocks. Patrols ignore it.")
            .defineInRange("maxNearbyEnemies", 10, 0, 100);
    static final ForgeConfigSpec.DoubleValue DROP_CHANCE = B.comment("Chance a soldier or bandit killed by a player drops tiered loot. Soldiers roll the tier twice and keep the better one.")
            .defineInRange("lootDropChance", 1.0, 0.0, 1.0);
    static final ForgeConfigSpec.DoubleValue APPLE_DROP_CHANCE = B.comment("Chance a soldier or bandit killed by a player also drops an enchanted golden apple, on top of its tiered loot.")
            .defineInRange("appleDropChance", 0.9, 0.0, 1.0);
    static final ForgeConfigSpec.DoubleValue GUN_VOLUME = B.comment("Volume scale for every TaCZ gun sound (shots, reloads, other people's guns), so deadzone's hit sounds stand out. 1 = unchanged.")
            .defineInRange("gunVolume", 0.5, 0.0, 1.0);
    static final ForgeConfigSpec.IntValue ENEMY_HEALTH = B.comment("Soldier and bandit health (20 = a player). Bosses get 5x. Applies to enemies that spawn from now on.")
            .defineInRange("enemyHealth", 60, 1, 200);
    static final ForgeConfigSpec.DoubleValue ENEMY_ARMOR_PER_POINT = B.comment("Damage your hits have to deal to break an enemy's armor, per armor point (a full diamond set is 20 points).")
            .defineInRange("enemyArmorHpPerPoint", 3.0, 0.0, 20.0);
    static final ForgeConfigSpec.DoubleValue DEATH_XP_KEPT = B.comment("Share of a raid's kill RR you keep if you die before extracting. Extracting keeps all of it plus a bonus.")
            .defineInRange("deathXpKept", 0.25, 0.0, 1.0);
    static final ForgeConfigSpec.IntValue MAX_STACK_SIZE = B.comment("Stack size for every item that normally stacks (16 or 64). Items that stack to 1 are left alone. 0 = vanilla sizes. Applies when a world loads.")
            .defineInRange("maxStackSize", 999, 0, 9999);
    static final ForgeConfigSpec.DoubleValue ENEMY_SKILL = B.comment("How good soldiers and bandits are. 1 = original tuning. Their reaction time, aim spread and",
                    "pause between bursts are divided by this, so 0.7 means 30% worse at all three.")
            .defineInRange("enemySkill", 0.7, 0.1, 2.0);
    static final ForgeConfigSpec.IntValue DOWNED_SECONDS = B.comment("A soldier or bandit dropped to 0 HP is downed instead of killed: it lies on the ground, can't move or shoot,",
                    "and has a fifth of its health left with no armor. Finish it off, or it bleeds out after this many seconds",
                    "(you still get the kill). 0 = enemies die straight away.")
            .defineInRange("downedSeconds", 20, 0, 600);
    static final ForgeConfigSpec.DoubleValue ENEMY_HITBOX_GROW = B.comment("Blocks added to each side of a soldier's or bandit's hitbox for bullets (and 0.1 on top).",
                    "0.2 turns their 0.6-wide body into 1.0. Their real size is unchanged. 0 = vanilla hitbox.")
            .defineInRange("enemyHitboxGrow", 0.2, 0.0, 1.0);
    static final ForgeConfigSpec.IntValue GUNSHOT_RADIUS = B.comment("Idle soldiers and bandits within this many blocks come after you when you fire a TACZ gun. 0 disables.")
            .defineInRange("gunshotRadius", 48, 0, 128);

    static final ForgeConfigSpec.IntValue LOOT_BOX_SECONDS = B.comment("Seconds before a loot box despawns. The countdown restarts when more loot merges into it.")
            .defineInRange("lootBoxSeconds", 120, 5, 3600);
    static final ForgeConfigSpec.DoubleValue LOOT_BOX_MERGE_RADIUS = B.comment("New loot joins an existing box within this many blocks instead of making another. 0 disables merging.")
            .defineInRange("lootBoxMergeRadius", 6.0, 0.0, 32.0);

    static final ForgeConfigSpec.IntValue SUPPLY_DROP_INTERVAL = B.comment("Seconds between supply drops: a crate parachutes in 48-96 blocks from you, glowing and trailing smoke. 0 disables.")
            .defineInRange("supplyDropIntervalSeconds", 600, 0, 86400);
    static final ForgeConfigSpec.IntValue SUPPLY_DROP_SECONDS = B.comment("Seconds a supply drop stays before it despawns.")
            .defineInRange("supplyDropSeconds", 600, 30, 3600);

    static final ForgeConfigSpec.DoubleValue BOSS_CHANCE = B.comment("Raids: chance a boss and his squad come hunting you some time in the raid. 0 disables bosses.")
            .defineInRange("bossChance", 0.5, 0.0, 1.0);
    static final ForgeConfigSpec.IntValue BOSS_BOUNTY = B.comment("Money for killing a boss.")
            .defineInRange("bossBounty", 500, 0, 100000);
    static final ForgeConfigSpec.IntValue ENCHANT_COST = B.comment("Enchanting Anvil: money per enchantment level added (going to level 3 costs 3x this). 0 = free.")
            .defineInRange("enchantCost", 100, 0, 100000);
    static final ForgeConfigSpec.BooleanValue AIRDROPS = B.comment("Raids: one airdrop per raid, 1-2.5 minutes after you drop in. Epic or better loot, a beam on it, and a guard squad.")
            .define("airdrops", true);

    static final ForgeConfigSpec.IntValue RAID_MIN_DISTANCE = B.comment("Raids: the launch beacon drops you this many blocks or more from your bed.")
            .defineInRange("raidMinDistance", 1500, 200, 100000);
    static final ForgeConfigSpec.IntValue RAID_MAX_DISTANCE = B.comment("Raids: and at most this many.")
            .defineInRange("raidMaxDistance", 4000, 200, 100000);
    static final ForgeConfigSpec.IntValue EXIT_COUNT = B.comment("Raids: exit points per raid, spread around where you land.")
            .defineInRange("exitCount", 3, 1, 8);
    static final ForgeConfigSpec.IntValue EXIT_MIN_DISTANCE = B.comment("Raids: exits are at least this many blocks from where you land.")
            .defineInRange("exitMinDistance", 200, 16, 5000);
    static final ForgeConfigSpec.IntValue EXIT_MAX_DISTANCE = B.comment("Raids: and at most this many.")
            .defineInRange("exitMaxDistance", 500, 16, 5000);
    static final ForgeConfigSpec.IntValue EXTRACT_SECONDS = B.comment("Raids: seconds you stand in an exit before you're taken to your bed. Starting it alerts enemies within 96 blocks.")
            .defineInRange("extractSeconds", 10, 1, 300);
    static final ForgeConfigSpec.IntValue SAFE_ZONE_RADIUS = B.comment("No patrols, natural soldier/bandit spawns or supply drops within this many blocks of your bed. 0 disables.")
            .defineInRange("safeZoneRadius", 128, 0, 1024);

    static final ForgeConfigSpec.IntValue SOLDIER_BOUNTY = B.comment("Money for killing a soldier. Prices and what the shop buys are in config/deadzone/shop.json.")
            .defineInRange("soldierBounty", 25, 0, 100000);
    static final ForgeConfigSpec.IntValue BANDIT_BOUNTY = B.comment("Money for killing a bandit.")
            .defineInRange("banditBounty", 15, 0, 100000);
    static final ForgeConfigSpec.IntValue EXTRACT_PAY_BASE = B.comment("Money for extracting from a raid, plus extractPayPerBlock for every block you were from your bed.")
            .defineInRange("extractPayBase", 50, 0, 100000);
    static final ForgeConfigSpec.DoubleValue EXTRACT_PAY_PER_BLOCK = B.comment("Extraction pay per block of distance from your bed.")
            .defineInRange("extractPayPerBlock", 0.05, 0.0, 100.0);

    static final ForgeConfigSpec.DoubleValue BLEED_CHANCE = B.comment("Chance a hit from a soldier or bandit makes a player bleed. 0 disables bleeding.")
            .defineInRange("bleedChance", 0.25, 0.0, 1.0);
    static final ForgeConfigSpec.IntValue BLEED_SECONDS = B.comment("How long bleeding lasts if not bandaged. It deals 1 damage every 2 seconds.")
            .defineInRange("bleedSeconds", 30, 1, 600);

    static final ForgeConfigSpec.ConfigValue<List<? extends Integer>> BALLISTIC_RESISTANCE_PER_PIECE = B
            .comment("Armor perk: percent of damage from soldiers and bandits (and bleed chance) ignored, per armor piece worn.",
                    "Order: leather, chain, iron, diamond, netherite. Four pieces add up, capped at 90.")
            .defineList("ballisticResistancePerPiece", List.of(3, 5, 6, 8, 10), o -> o instanceof Integer);
    static final ForgeConfigSpec.ConfigValue<List<? extends Integer>> BONUS_HEALTH_PER_PIECE = B
            .comment("Armor perk: extra max health per armor piece worn (2 = one heart). Same tier order.")
            .defineList("bonusHealthPerPiece", List.of(0, 1, 1, 2, 2), o -> o instanceof Integer);
    static final ForgeConfigSpec.BooleanValue NORMALIZE_MODDED_ARMOR = B
            .comment("Replace modded armor's own defense, toughness and knockback resistance with the vanilla values of its tier.")
            .define("normalizeModdedArmor", true);
    static final ForgeConfigSpec.ConfigValue<List<? extends String>> ARMOR_TIER_OVERRIDES = B
            .comment("Force armor into a tier, as \"modid:item_id=TIER\" (LEATHER, CHAIN, IRON, DIAMOND, NETHERITE).",
                    "End the id with * to match every item starting with it. First match wins.",
                    "Anything not listed is tiered automatically from its defense value.",
                    "The defaults spread Recon Omega's sets, which are all netherite-strength on their own, across the tiers.")
            .defineList("armorTierOverrides", List.of(
                    "omegarecon:ghillie_*=LEATHER", "omegarecon:winterizedghillie_*=LEATHER",
                    "omegarecon:airforce_*=CHAIN", "omegarecon:arctic_*=CHAIN", "omegarecon:panzercrew_*=CHAIN",
                    "omegarecon:kevlar_*=IRON", "omegarecon:redalert_*=IRON", "omegarecon:combat_boots_*=IRON",
                    "omegarecon:viper_*=DIAMOND", "omegarecon:crim_*=DIAMOND", "omegarecon:crimson_*=DIAMOND",
                    "omegarecon:blackout_*=NETHERITE"), o -> o instanceof String);

    static final ForgeConfigSpec.ConfigValue<List<? extends String>> SOLDIER_SKINS = B
            .comment("Skins: PNG files in config/deadzone/skins/soldier and config/deadzone/skins/bandit are used first",
                    "(64x64 player skins; each enemy keeps the same one). If a folder is empty, these Minecraft usernames",
                    "are used instead, their skins downloaded from Mojang. Both empty: the default Steve/Kai look.")
            .defineList("soldierSkins", List.of(), o -> o instanceof String);
    static final ForgeConfigSpec.ConfigValue<List<? extends String>> BANDIT_SKINS = B
            .comment("Same, for bandits.")
            .defineList("banditSkins", List.of(), o -> o instanceof String);

    static final ForgeConfigSpec.ConfigValue<List<? extends String>> SOLDIER_ARMOR = B
            .comment("Armor sets soldiers spawn in, one picked at random. Each entry is helmet, chestplate, leggings and boots",
                    "item ids separated by spaces; use - for an empty slot. List a set more than once to make it more common.",
                    "Items from mods that aren't installed are skipped; a soldier with nothing left wears diamond.")
            .defineList("soldierArmor", List.of(
                    "fbi_swat_armors:swat_helmet fbi_swat_armors:swat_bulletproof_vest fbi_swat_armors:swat_trousers fbi_swat_armors:shoes",
                    "fbi_swat_armors:swat_helmet fbi_swat_armors:swat_bulletproof_vest fbi_swat_armors:swat_trousers fbi_swat_armors:shoes",
                    "immersive_armors:heavy_helmet immersive_armors:heavy_chestplate immersive_armors:heavy_leggings immersive_armors:heavy_boots",
                    "immersive_armors:heavy_helmet immersive_armors:heavy_chestplate immersive_armors:heavy_leggings immersive_armors:heavy_boots",
                    "minecraft:diamond_helmet minecraft:diamond_chestplate minecraft:diamond_leggings minecraft:diamond_boots",
                    "minecraft:diamond_helmet minecraft:diamond_chestplate minecraft:diamond_leggings minecraft:diamond_boots",
                    "immersive_armors:divine_helmet immersive_armors:divine_chestplate immersive_armors:divine_leggings immersive_armors:divine_boots",
                    "immersive_armors:wither_helmet immersive_armors:wither_chestplate immersive_armors:wither_leggings immersive_armors:wither_boots",
                    "minecraft:netherite_helmet minecraft:netherite_chestplate minecraft:netherite_leggings minecraft:netherite_boots"),
                    o -> o instanceof String);
    static final ForgeConfigSpec.ConfigValue<List<? extends String>> BANDIT_ARMOR = B
            .comment("Same format, for bandits. Bandits wear mismatched gear: each slot is filled from a random set, or left empty.")
            .defineList("banditArmor", List.of(
                    "minecraft:diamond_helmet minecraft:diamond_chestplate minecraft:diamond_leggings minecraft:diamond_boots",
                    "minecraft:diamond_helmet minecraft:diamond_chestplate minecraft:diamond_leggings minecraft:diamond_boots",
                    "immersive_armors:heavy_helmet immersive_armors:heavy_chestplate immersive_armors:heavy_leggings immersive_armors:heavy_boots",
                    "immersive_armors:divine_helmet immersive_armors:divine_chestplate immersive_armors:divine_leggings immersive_armors:divine_boots",
                    "fbi_swat_armors:swat_helmet fbi_swat_armors:swat_bulletproof_vest fbi_swat_armors:swat_trousers fbi_swat_armors:shoes"),
                    o -> o instanceof String);
    static final ForgeConfigSpec.DoubleValue BANDIT_ARMOR_SLOT_CHANCE = B
            .comment("Chance each of a bandit's four armor slots is filled.")
            .defineInRange("banditArmorSlotChance", 1.0, 0.0, 1.0);
    static final ForgeConfigSpec.DoubleValue ARMOR_DROP_CHANCE = B
            .comment("Chance each armor piece drops when a soldier or bandit dies.")
            .defineInRange("armorDropChance", 0.05, 0.0, 1.0);

    static final ForgeConfigSpec.DoubleValue JUMP_LANDING_SLOWDOWN = B
            .comment("Fraction of movement speed lost right after landing a jump. Jumping again within 1.5 seconds of landing",
                    "costs 1.7x as much for twice as long, so bunny hopping is slower than running. 0 disables.")
            .defineInRange("jumpLandingSlowdown", 0.0, 0.0, 0.9);
    static final ForgeConfigSpec.IntValue JUMP_LANDING_TICKS = B.comment("How long the landing slowdown lasts, in ticks (20 = 1 second).")
            .defineInRange("jumpLandingTicks", 12, 1, 100);

    static final ForgeConfigSpec.DoubleValue STEP_HEIGHT = B
            .comment("How high players walk up without jumping, in blocks. Vanilla is 0.6 (slabs, not full blocks).")
            .defineInRange("stepHeight", 1.0, 0.6, 2.0);

    static final ForgeConfigSpec.DoubleValue AIM_ASSIST_STRENGTH = B
            .comment("How hard aim assist pulls toward an enemy while you aim or fire a gun. Higher = stickier. 0 disables.")
            .defineInRange("aimAssistStrength", 6.0, 0.0, 30.0);
    static final ForgeConfigSpec.DoubleValue AIM_ASSIST_ANGLE = B
            .comment("Aim assist only picks up enemies within this many degrees of your crosshair.")
            .defineInRange("aimAssistAngle", 8.0, 1.0, 45.0);

    static final ForgeConfigSpec.BooleanValue STAMINA = B
            .comment("Sprint stamina: sprinting and jumping drain it, and running out stops sprinting until it's back to 30%.")
            .define("stamina", false);

    static final ForgeConfigSpec.DoubleValue MOVE_RECOIL = B
            .comment("Soldier and bandit aim error multiplier while walking or sprinting, standing in for recoil. 1 = no change.")
            .defineInRange("moveRecoilMultiplier", 2.2, 1.0, 5.0);
    static final ForgeConfigSpec.DoubleValue AIR_RECOIL = B
            .comment("Soldier and bandit aim error multiplier while in the air. 1 = no change.")
            .defineInRange("airRecoilMultiplier", 3.0, 1.0, 5.0);
    static final ForgeConfigSpec.DoubleValue MOVE_SPREAD = B
            .comment("Soldier and bandit bullet spread multiplier while walking or sprinting.",
                    "Stacks on top of the gun's own moving spread. Crouch-walking doesn't count. 1 = no change.")
            .defineInRange("moveSpreadMultiplier", 2.0, 1.0, 10.0);
    static final ForgeConfigSpec.DoubleValue AIR_SPREAD = B
            .comment("Soldier and bandit bullet spread multiplier while in the air. 1 = no change.")
            .defineInRange("airSpreadMultiplier", 3.0, 1.0, 10.0);

    static final ForgeConfigSpec.BooleanValue BATTLE_ROYALE = B
            .comment("Raids are battle royale matches: you land inside a zone (the world border) that shrinks in phases,",
                    "with soldiers and bandits as the other players. Exits the zone passes over close; one is always in the final circle.",
                    "Last one alive wins and is extracted. false = the old open raids.")
            .define("battleRoyale", true);
    static final ForgeConfigSpec.IntValue ZONE_PLAYERS = B
            .comment("Players in a match, you included. The rest spawn a squad at a time near you, so only a few are loaded at once.")
            .defineInRange("zonePlayers", 100, 2, 200);
    static final ForgeConfigSpec.IntValue ZONE_NEARBY_CAP = B
            .comment("No new squads spawn while this many match enemies are within 96 blocks of you.")
            .defineInRange("zoneNearbyEnemies", 10, 1, 40);
    static final ForgeConfigSpec.IntValue ZONE_START_SIZE = B
            .comment("Zone width at the start of a match, in blocks.")
            .defineInRange("zoneStartSize", 600, 64, 10000);
    static final ForgeConfigSpec.IntValue ZONE_END_SIZE = B
            .comment("Width of the final circle, in blocks.")
            .defineInRange("zoneEndSize", 40, 8, 1000);
    static final ForgeConfigSpec.IntValue ZONE_PHASES = B
            .comment("How many times the zone shrinks. Each phase waits, then shrinks.")
            .defineInRange("zonePhases", 4, 1, 10);
    static final ForgeConfigSpec.IntValue ZONE_WAIT_SECONDS = B
            .comment("Seconds the zone holds still at the start of each phase.")
            .defineInRange("zoneWaitSeconds", 30, 0, 3600);
    static final ForgeConfigSpec.IntValue ZONE_SHRINK_SECONDS = B
            .comment("Seconds each shrink takes.")
            .defineInRange("zoneShrinkSeconds", 45, 5, 3600);
    static final ForgeConfigSpec.DoubleValue ZONE_DAMAGE = B
            .comment("Damage outside the zone per block you are past its edge, about twice a second (at least 1).")
            .defineInRange("zoneDamagePerBlock", 0.2, 0.0, 10.0);
    static final ForgeConfigSpec.DoubleValue ENEMY_ZONE_DAMAGE = B
            .comment("Extra damage soldiers and bandits take outside the zone, as a multiple of what you take (0 = same as you).",
                    "They have 60 HP, so without this the zone barely hurts them.")
            .defineInRange("enemyZoneDamageMultiplier", 4.0, 0.0, 50.0);
    static final ForgeConfigSpec.IntValue ZONE_REVEAL_AT = B
            .comment("Endgame: once this few players are left (you included), or the final circle starts closing,",
                    "every enemy left glows through walls and comes for you, so nobody can hide in a building and stall the match.")
            .defineInRange("zoneRevealAt", 5, 2, 100);
    static final ForgeConfigSpec.IntValue ZONE_WIN_BONUS = B
            .comment("Money for being the last one alive, on top of the extraction pay.")
            .defineInRange("zoneWinBonus", 500, 0, 100000);

    static final ForgeConfigSpec.IntValue BONUS_NETHERITE_INGOTS = B
            .comment("Extra Netherite ingots on the Tab screen and in /stats, on top of one per past season finished at Netherite.")
            .defineInRange("bonusNetheriteIngots", 0, 0, 99);
    static final ForgeConfigSpec.ConfigValue<List<? extends String>> TOURNAMENT_MEDALS = B
            .comment("Tournament titles shown on the Tab screen and in /stats, each with a totem icon, e.g. \"DZCT Champion (2021)\".")
            .defineList("tournamentMedals", List.of(), o -> o instanceof String);

    /** Skill cooldowns, one key each: cooldown_rewind, cooldown_swap, ... (Send home is once per raid). */
    static final java.util.Map<Abilities.Skill, ForgeConfigSpec.IntValue> COOLDOWNS = new java.util.EnumMap<>(Abilities.Skill.class);

    static {
        for (Abilities.Skill s : Abilities.Skill.values())
            if (s != Abilities.Skill.SEND_HOME)
                COOLDOWNS.put(s, B.comment("Seconds before " + s.title + " can be used again.")
                        .defineInRange("cooldown_" + s.name().toLowerCase(java.util.Locale.ROOT), s.cooldown, 0, 600));
    }

    static final ForgeConfigSpec SPEC = B.build();

    static int netheriteIngots(int earned) { return earned + (SPEC.isLoaded() ? BONUS_NETHERITE_INGOTS.get() : 0); }

    static List<? extends String> tournamentMedals() { return SPEC.isLoaded() ? TOURNAMENT_MEDALS.get() : List.of(); }


    private Config() {}
}
