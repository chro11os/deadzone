# Abilities

Two skills (Q and G) and one passive per raid, picked at the launch beacon. Player only. Source is `src/main/java/dev/deadzone/Abilities.java`; defaults are in `Config.java` (`COOLDOWNS` and the `NUMS` table).

## Tweaking values

Everything lives in `config/deadzone-common.toml`:

- `cooldown_<skill>`: seconds, one per skill (`cooldown_rewind`, `cooldown_hell_fire`, `cooldown_tank_it_bro`, ...). Avoid has none.
- `ability_<name>`: every other number. Fractions are percentages (0.2 = 20%). The comment above each key says what it does.

To add a number, add a row to `NUMS` in `Config.java` and read it with `Config.num("name")`.

## Skills

Tags: mobility, info, sustain, damage, control. Cooldown key is `cooldown_` plus the lowercase name with underscores.

| Skill | Tags | Cooldown (s) | Main keys |
|---|---|---|---|
| Rewind | mobility, sustain | 25 | |
| Swap | mobility, control | 20 | |
| Anchor | mobility | 20 | |
| Remark | info, damage | 18 | `remark_damage`, `remark_heal`, `remark_kill_speed`, `remark_kill_speed_seconds` |
| Madness | mobility, sustain | 25 | `madness_seconds`, `madness_speed`, `madness_jump_level`, `madness_regen_seconds` |
| Avoid | mobility | none | `avoid_max`, `avoid_seconds`, `avoid_speed` |
| Tank it bro | sustain | 22 | `tank_seconds`, `tank_armor`, `tank_regen`, `tank_firing_slow` |
| Hell fire | mobility, damage, control | 35 | `hellfire_launch`, `hellfire_radius`, `hellfire_stun_seconds`, `hellfire_damage` |
| Charge | mobility, control | 14 | `charge_distance`, `charge_stun_seconds` |
| Ghost Step | info | 24 | `ghost_seconds` |
| Cloak | info | 24 | `cloak_seconds` |
| Decoy | control | 20 | `decoy_seconds`, `decoy_range`, `decoy_hear_range` |
| Sonar Pulse | info | 20 | `sonar_radius`, `sonar_seconds` |
| Panic Round | control | 26 | `panic_radius`, `panic_seconds`, `panic_armed_seconds` |
| Bait | sustain, control | 22 | `bait_seconds`, `bait_reduction`, `bait_noise`, `bait_radius` |
| Overclock | damage | 20 | `overclock_rate` |
| Barricade | sustain | 20 | `barricade_seconds` |
| Snare | control, info | 16 | `snare_root_seconds`, `snare_max`, `snare_life_seconds` |
| Flashbang | control | 22 | `flash_radius`, `flash_seconds` |
| Grapple | mobility | 12 | `grapple_range` |
| Execute | damage | 18 | `execute_threshold`, `execute_refund`, `execute_armed_seconds` |

## Passives

| Passive | Main keys |
|---|---|
| Vampire | `vampire_heal` |
| Ammo Drill | |
| Tinker | `tinker_cooldown` |
| Risk it | `risk_armor`, `risk_damage` |
| Grudge | |
| Contagion | |
| Kinetic | `kinetic_radius`, `kinetic_min_fall`, `kinetic_damage_per_block` |
| Momentum | `momentum_max`, `momentum_speed` |
| Hunter's Patience | `patience_seconds`, `patience_bonus` |
| Second Wind | `second_wind_health` |
| Overwatch | `overwatch_bonus` |
| Afterimage | `afterimage_seconds` |
| Scavenger | `scavenger_rounds`, `scavenger_apple_chance`, `scavenger_seconds` |
| Adrenaline | `adrenaline_speed`, `adrenaline_seconds`, `adrenaline_cooldown` |
| Last Stand | `last_stand_seconds` |

## Presets

Predator (Remark, Ghost Step, Contagion), Skydiver (Hell fire, Charge, Kinetic), Snowball (Madness, Avoid, Ammo Drill), Puppeteer (Decoy, Swap, Hunter's Patience), Brawler (Bait, Tank it bro, Second Wind), Glass Cannon (Overclock, Sonar Pulse, Risk it), Assassin (Cloak, Execute, Overwatch), Phantom (Grapple, Charge, Afterimage), Engineer (Barricade, Snare, Scavenger), Blackout (Flashbang, Ghost Step, Overwatch). Defined in `Abilities.PRESETS`.

## Design notes for devs

- Passives implement `Abilities.Listener`. The game calls `onKill`, `onDamaged`, `onMarkApplied`, `onLand`, `onAbilityUsed` and `onShotFired` on the equipped passive, and asks it to scale damage out (`damageOut`) and in (`damageIn`). A passive never checks which actives are equipped. Outside a raid the listener is a no-op.
- Marks are one shared component (`Abilities.mark`, `Abilities.marked`). Remark, Grudge, Contagion, Sonar Pulse and Snare write to it, and Remark's damage bonus and Contagion's spread read from it. A mark is a glowing effect plus an entry in `MARKS`, 15s by default (`ability_mark_seconds`).
- Per-player state is `Abilities.State`, held in memory only. Quitting mid-raid resets abilities. Timed effects use one `until[]` array indexed by skill.
- Skills only run on the server. The loadout screen, keys and HUD are in `AbilityClient`.

## Known issues

- Not run in game, only compiled.
- Player abilities only. NPC abilities, loadouts, AI, telegraphing and NPC config were not built.
- Hell fire has no invisible elytra: it is a launch plus a landing blast.
- Decoy, Flashbang and Snare are placed at the aimed point, not thrown as projectiles.
- Tinker's +15% reload speed is not implemented, only the cooldown part.
- Overclock hooks TaCZ internals by mixin and is untested in game.
- Madness jump uses Jump Boost level 1.
- Tank it bro regen is 1 HP per second. The spec said +10% regen, which was ambiguous.
- Mark duration is 15s (spec gave none). Execute stays armed 15s, Panic Round 30s.
- Barricade is spruce planks that bullets do not damage.
- Ammo Drill refills to the gun's base magazine. Extended mags are not counted.
- Remark's damage bonus and heal only apply with Remark equipped, even for marks from other sources.
- Vampire is a passive here. The spec listed it as an active.
