# Faction and base: design

Status: approved 2026-12-10, with two changes from review: wages and output run per raid (like the raid fee), and
the base gets buildings as well as a bigger deck. Nothing is built.

## Why

Late game, money has nowhere to go. Every gun, armor piece and enchant is already owned, the raid never changes, and
it plays like an aim trainer. The last fix (v2.41.0) made the gun market react to bots and to you, but it only moves
money around. This adds a permanent, growing place to spend it that also gives something back, and puts something
at stake at home.

## What it is

You run a faction from your base. You hire simulated players, pay each a daily wage, and each one works a job at the
base. Together with defences and the size of the base they make up your **faction power**. Rival factions attack
the base, and your power decides how it goes. The base can be expanded, and a bigger base holds more workers.

Built in three phases. Each one is playable on its own.

| Phase | What you get |
|---|---|
| 1. Workers, wages, power, bigger base | Hire, pay, collect output, buy upgrades, expand the deck |
| 2. Simulated base attacks | Rivals hit the base while you're out; power decides the result; a report tells you what happened |
| 3. Real fights | Hired guards fight attackers as AI allies when you're home to defend |

## Goals

- Money has a sink that grows with a player's balance and never runs out.
- Spending feels like building something: a stronger base, a ranked faction, a visible larger deck.
- Being home matters: the base can be attacked and you can protect it.
- Works in single player with simulated people, like the lobby friends and the leaderboard.

## Non-goals and anti-goals

- No multiplayer or server sync.
- Workers never make more money than they cost. Output is worth less than the wage, so the faction cannot become
  an income machine that makes the original problem worse.
- Attacks never take money, guns or armor from your inventory or stash, and never delete the base. Money stays
  unlosable (the existing rule).
- Not a grind: nothing needs checking on a schedule. Wages and output happen with raids, so time away costs nothing.

## Constraints from the existing game

- The base is a 33x33 deck at y=240 (`Base.java`: `HALF = 16`, the barrier fence at `HALF + 1`, the storage wall on
  the north side). Builders only fill air, so they never overwrite what a player placed.
- Money, ranks and stats live in profile files in `config/deadzone` that outlive worlds. The market app edits them
  only while no world is open (`world.lock`); the game keeps balance in memory while a world is open.
- The market app hands items to the game through `deliveries.json`, applied when you load into a world.
- Every NPC today is an enemy (`Gunman`). Allied NPCs are new work (phase 3 only).
- The 20 clans exist as tags only. They'll become the rival factions.

## Approaches considered

**Attacks: simulated, real, or both.**
- Simulated only: cheapest, no combat code, but you never see a fight.
- Real fights only: the most fun, but the largest build, and only works while you're home.
- **Both, in phases (chosen).** Phase 2 is playable alone. Phase 3 adds fights without redoing phase 2: attacks
  carry a warning and a timer, so you can be home and defend, and an attack you miss is simulated.

**Where the faction lives.**
- All in the market app: simple, but wages and output need the game's bank and world.
- All in Java: more work, no use for the app's existing tools.
- **Shared file (chosen).** `config/deadzone/faction.dat` (same NBT format as `bank.dat`, via `Profile`) holds roster, levels, loyalty and expansion tier. The app
  hires, upgrades and expands (while no world is open). Java settles wages, output and attacks when you join a
  world, and builds the deck.

## Design

### Phase 1: workers, wages, power, expansion

**Roster.** Recruits come from a pool of simulated players (the lobby's 12 friends plus clan members), each with a
name, clan tag, rank and a hire fee based on rank. Jobs and what they make:

| Job | Makes | Notes |
|---|---|---|
| Ammo maker | ammo for guns you have, by caliber | worth less than the wage |
| Quartermaster | rarer materials (diamond, blaze rod, enchant materials), since loot already covers common ones | |
| Trader | a small daily draw on the bot market: buys low, sells high, can lose | the only job that can lose money; capped |
| Guard | no output; adds defence power (used in phases 2 and 3) | |

Each worker has a level (bought with money) and a loyalty from 0 to 100.

**Wages.** Charged once per raid, when you deploy, next to the raid fee. Higher level and rank mean a higher wage.
You never pay more than you have, as with the raid fee. Any worker you can't pay loses loyalty for that raid, and a
worker at 0 loyalty leaves with their level. No clock is involved, so nothing builds up while you're away.

**Output.** Each paid worker produces one batch per raid, delivered when the raid ends (extracted or killed). A
worker you couldn't pay produces nothing that raid.

**Power.** Sum over workers of rank x level x loyalty, plus defence upgrades, plus base size. Shown in the app and
against the 20 rival clans, whose power follows a slow fake curve like the leaderboard.

**Expansion.** Buy a deck tier in the app. On the next join, the game builds the bigger deck and moves the barrier
fence out. Barriers from the old fence are removed first (they would sit in the middle of the new deck).
Building only fills air, like today. Each tier adds worker slots (each worker has a visible station on the deck) and
guard posts.

| Tier | Deck | Worker slots | Starting price |
|---|---|---|---|
| 0 (today) | 33x33 | 3 | free |
| 1 | 49x49 | 6 | $25,000 |
| 2 | 65x65 | 10 | $100,000 |
| 3 | 97x97 | 16 | $400,000 |

**Buildings.** Bought in the app, placed on the deck by the game on the next join, one of each per base. They give
power and a perk, so money goes into things you can see and walk to. These are my calls on the list and prices:

| Building | Unlocks at | What it does |
|---|---|---|
| Barracks | tier 1 | +4 worker slots on top of the tier's slots |
| Workshop | tier 1 | +25% output from the ammo maker and quartermaster |
| Watchtower | tier 1 | adds defence power; in phase 3 gives attackers' arrival time as a warning |
| Infirmary | tier 2 | injured workers recover in 1 raid instead of 1-3 |
| Armory | tier 2 | a display wall and a rack that holds your spare guns (no gameplay effect beyond status) |
| Trophy hall | tier 2 | shows your medals, season peaks and DZCT totems; adds a small power bonus |
| Command center | tier 3 | +1 level cap on every worker and shows the faction power ranking in the base |

All prices, wages and rates are starting values in `deadzone-common.toml`, expected to be tuned by playing.

### Phase 2: simulated attacks

While you are out on a raid there is a chance (about 1 raid in 3, set in config) that a rival clan attacks the base. Power decides the
result against a rival of similar rank.

| Outcome | What happens |
|---|---|
| Held | nothing lost; the report names the rival and their power |
| Breached | part of the output waiting in storage and delivery is taken, some workers are injured (out for 1-3 days), loyalty drops |
| Never | money, guns, armor, anything in your inventory, the base itself |

The result shows in the match summary and in the app's Faction tab.

### Phase 3: real fights

Attacks get a warning and a timer. If you're home when it lands, rival squads spawn on the deck and your guards
fight them as allied AI. Guards use the existing enemy NPC code with their team flipped, and their strength comes
from level and rank. Win and you take no losses; lose and the phase 2 breach applies. If you aren't home, the
attack is simulated as in phase 2.

## Left to the builder

- Exact numbers for wages, output rates, power and attack odds, tuned by playing.
- Visuals for stations and guard posts on the deck.
- Where the Faction tab sits in the market app.
- The cap and growth curve for rival clan power.
- A tester for the economy: check that wages always exceed output and that expansion cost keeps pace with income.

## Docs

Per `CLAUDE.md`: every phase updates `UPDATE.md` (current stats and a patch entry) and `MODPACK-LIST.md` for the
new `faction.dat`.
