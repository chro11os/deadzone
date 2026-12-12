# Next features

Work that was planned but not started. Nothing here is in the current jar.

## Codebase

- Package restructure. Target packages under `dev.deadzone`: config, ai, combat, ability, movement, inventory, economy, progression, raid, base, hud, world, compat. `Deadzone` and `DeadzoneClient` stay at the root, mixin packages stay as they are. Move one package per step with a green build, then split the large classes (Abilities, Gunman, Lobby, Shop, Enchanter, Ranks, Base, Config, Faction, Deadzone). Many members need to become public. Tests under `src/test/java/dev/deadzone/` move with them. Run it alone, since it touches every file.
- Write `ARCHITECTURE.md` once the restructure is done.

## Mods

Candidates to remove, none removed yet:
- Starlight: unmaintained, overlaps C2ME lighting. Needs a new-world test.
- Chunky: once pregeneration is finished.
- AmbientSounds and CreativeCore: a crash on 12-10 came from CreativeCore. Grep every `fabric.mod.json` for dependents before removing.
- Continuity and Indium: only if no connected-textures pack is active.
- Sound Physics Remastered: CPU cost against feel.

## Gun feel

- Run `tools/tune-guns.ts` (in the Forge repo) to apply the ADS and sprint times. `--restore` undoes it.
- Camera shake and view kick split.
- Per-shot spread bloom with recovery.

## Abilities

- NPC abilities: loadout tiers (Grunt, Elite, Boss), modifier table at about 70% values and cooldowns x1.5, AI usage logic, telegraphing, per-squad limit of 2 abilities per 3 s, separate NPC config.
- Tinker's reload bonus (+15%).
- Hell fire invisible elytra, thrown Decoy, Flashbang and Snare.

## Performance

- Measure fps before and after, then decide what else to cut.
- Java heap and GC flags in the launcher: fixed 4-6 GB with G1 on Java 17, or ZGC on Java 21.

## Needs testing in game

- Overclock and Ammo Drill hooks, hitscan bullets, wall-run fall rate, camera roll direction (flip the sign in `CameraMixin` if backwards).
