# Faction desk: manage the faction in game

Status: approved 2026-12-10 (block, not keybind). Supersedes the "managed in the market app" part of
`2026-12-10-faction-base-design.md`; the rest of that design (workers, wages per raid, power, deck tiers, buildings) stands.

## Why

Managing the faction in a separate app breaks the loop: you leave the game to hire, then come back. It also means
nothing you buy shows up until the next join. The base is in the game, so the controls belong there.

## What

- A **Faction desk** block. Placed once beside the roulette table on join (like the roulette), craftable for older bases.
  Right-click opens the screen. Only at your base (inside the safe zone) and never during a raid, the same rule as the roulette.
- A **custom screen** in the game's steel style with three tabs: Roster (level up, let go), Recruits (hire), Base (deck tiers,
  buildings, power, ranking against the 20 clans). Balance shows at the top.
- The **rules move to Java** (`FactionCatalog`): hire cost, wages, level cost, output, slots, power, rivals, deck and
  building prices, the weekly recruit pool. Same numbers as `market/faction.ts` today.
- Buying works with a world open, since the game owns the balance. A new deck tier grows and station blocks appear the
  moment you buy.
- **Traders** settle at deploy, per raid, inside the wage charge, instead of when the app opens.
- The **market app's Faction tab is removed**, with its routes, `faction.ts`, `factionfile.ts` and their tests. `faction.dat`
  keeps its format, so workers you already hired stay.

## Goals and anti-goals

- Goals: everything about the faction is done in game; every action is validated on the server; the screen matches
  the shop and the roulette in look and feel.
- Not: a new economy (numbers don't change), multiplayer sync, or a redesign of the market app beyond removing the tab.

## Constraints

- Follow the Roulette pattern: block opens the screen by packet, the client sends action packets, the server validates and replies with the full state.
- Money moves only through `Bank.add`. Balance never goes negative.
- Rules that need no Minecraft classes live in `FactionCatalog` so they are unit tested.

## Approaches considered

- Block vs keybind: a block is a place you walk to and works in existing worlds once placed or crafted; a keybind needs no
  assets but opens anywhere. The user chose the block.
- Screen as a vanilla container menu vs a plain `Screen` with packets: a plain screen (what the roulette does) needs no slots or
  menu syncing, and every list here is text and buttons.

## Left to the builder

- Screen layout details and colours, inside the steel HUD style already in `Skin`.
- Whether the desk needs its own texture; it may reuse vanilla block textures in its model, like the roulette.
