# deadzone-fabric

Fabric 1.20.1 mod for the "Looter Shooter Remastered" Modrinth pack. It sits on top of TaCZ guns and adds the game around them: raids as 100-player battle royale matches, extraction, ranks and seasons, a shop, skills and cards, enemy AI, and a base with a faction you run. The pack is single-player only.

This is the Fabric port of the Forge mod in `deadzone`. That repo's `tools/` still tunes guns and sounds for this pack.

## Build

Needs Java 17.

```
./gradlew build
```

The jar is `build/libs/deadzone-fabric-1.0.0.jar`. Put it in the instance's `mods/` folder.

## Rebuilding the pack

The mod alone isn't the pack. `MODPACK-LIST.md` lists every mod with its exact Modrinth version and SHA-1, the config files that hold tuning, and the mods that are installed but disabled.

## Docs

| File | What it is |
|---|---|
| `UPDATE.md` | How the game plays right now, with the config key next to each number, plus patch notes for every version |
| `MODPACK-LIST.md` | Mod list and non-mod files needed to rebuild the instance |
| `CLAUDE.md` | Rules for keeping the two files above in sync when something changes |
| `docs/superpowers/` | Specs and plans for the faction base and faction desk |

## Layout

| Path | What it is |
|---|---|
| `src/main/java/dev/deadzone` | the mod; `mixin/` and `mixin/client/` hold the mixins |
| `market/` | the Dead Zone Market app, a separate window outside Minecraft (needs Bun) |
| `tools/` | scripts for sounds and assets |
| `sfx-pack-400`, `sfx-pack-apex` | source sound packs the skill and hit sounds are built from |

Settings live in the instance's `config/deadzone-common.toml` and `config/deadzone/`. They're created with defaults on first start.
