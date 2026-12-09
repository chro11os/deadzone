# deadzone-fabric

Fabric 1.20.1 port of the deadzone mod, used by the "Looter Shooter Remastered" Modrinth instance
(`%APPDATA%\ModrinthApp\profiles\Looter Shooter Remastered`).

The pack is single-player only. Client-only mods (like MinehopLite) and client-trusted mechanics are fine;
don't spend effort on dedicated-server sync or anti-cheat.

## Mod list: keep MODPACK-LIST.md in sync

`MODPACK-LIST.md` is how the instance gets rebuilt. When a mod is added, removed, updated or disabled, or a config
file that holds tuning is added, update its row (Modrinth version link, file name, SHA-1) in the same task.

## Patch notes: update UPDATE.md after every major change

`UPDATE.md` is the player-facing record of how the game plays. After any change a player would notice in game
(new mechanic, tuned numbers, added/removed mod, config change), update it in the same task:

1. **Current stats**: fix any numbers or tables the change affects, so it always matches the game as it is now.
   Name the config key or file next to anything tweakable.
2. **Patch history**: add a versioned entry at the top, written like release notes shipped to players, not a commit log:
   `### vX.Y.Z (YYYY-MM-DD): short title`. Bump minor for new features, patch for tuning and fixes.
   Group bullets under bold sections, using only the ones that apply: **New**, **Balance**, **Changes**, **Audio**,
   **Performance**, **Fixes**, **Removed**, **Known issues**.
   Tuned numbers always say from and to: "Increased loot box drop chance from 40% to 100%." New features say what
   they do and what they cost or need. No file names, class names or code talk in patch history.

Keep it easy to read: tables for numbers, short bullets, no code talk. Internal refactors and fixes nobody would
notice don't need an entry.
