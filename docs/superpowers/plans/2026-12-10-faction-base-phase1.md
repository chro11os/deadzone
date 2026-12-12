# Faction and Base, Phase 1 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Hire simulated workers who cost a wage every raid and make items, expand the base deck, and place buildings, all feeding a faction power number.

**Architecture:** One shared file, `config/deadzone/faction.dat` (NBT, via `Profile`, same as `bank.dat`). The market app owns the economy: it hires, levels, expands and buys buildings, and writes each worker's wage and output into the file. Java only reads those records: it charges wages at deploy, hands out output when a raid ends, moves loyalty, and builds the deck and buildings. Game logic that needs no Minecraft classes lives in two pure classes so it can be unit tested.

**Tech Stack:** Java 17 + Fabric 1.20.1 (Loom), JUnit 5 (new), Bun + TypeScript for the market app (`bun test`).

**Spec:** `docs/superpowers/specs/2026-12-10-faction-base-design.md` (phase 1 only; phases 2 and 3 get their own plans).

## Global Constraints

- Money is never lost to anything except wages and purchases, and balance never goes negative: wages are capped at the balance, like the raid fee.
- Workers cost more in wages than their output is worth at shop price. Starting values: output worth about 60% of the wage.
- The app edits `faction.dat` only while no world is open (`world.lock`), the same rule as `bank.dat`. Java writes it only while a world is open.
- Builders only fill air; they never overwrite what a player placed. Existing worlds keep their 33x33 base until the player buys tier 1.
- Copy rules (CLAUDE.md): `UPDATE.md` entry written as player-facing release notes, no file or code talk; keep `MODPACK-LIST.md` in sync.
- No git repo here: skip commit steps. Before the first in-game test, copy the built jar to `backups/` as the project already does.
- Design rules from the user's global CLAUDE.md apply to the app tab: plain developer-voice copy, sentence case, no emoji, no arrow-suffixed buttons, no decorative eyebrow labels.

## Review Focus

- Wages with a balance of 0: nobody is paid, loyalty falls, no negative balance, the raid still launches.
- A worker whose loyalty reaches 0 leaves, and their output for that raid is not paid out.
- Dying mid-raid: output for paid workers still arrives (waits in `pending` until the next join or extraction).
- Joining a world twice, or a crash between deploy and finish: `paid` flags and `pending` must not hand out output twice (clear the list before giving it, like `deliveries.json`).
- A world on tier 0 with the tier set to 2 in the file: build both rings once, in order, and only fill air.
- Old fence barriers sit inside the new deck after expansion and must be removed, but never a barrier the player did not get from the fence.
- App writes while the game is closed and Java reads a file with unknown or missing fields (older save): missing fields default, never throw.

## Shared file contract (`config/deadzone/faction.dat`)

Root compound `data`:

| Key | Type | Written by | Meaning |
|---|---|---|---|
| `tier` | int | app | deck tier bought, 0 to 3 |
| `built` | int | Java | deck tier already built in the world |
| `raids` | long | Java | raids deployed, for the trader job |
| `owned` | list of string | app | building ids bought |
| `placed` | list of string | Java | building ids already placed |
| `workers` | list of compound | app (hire, level, fire), Java (`loyalty`, `paid`) | see below |
| `pending` | list of compound `{item, count}` | Java | output waiting to be handed over |

Worker compound: `id` string, `name` string, `clan` string, `job` string (`ammo`, `quartermaster`, `trader`, `guard`), `rankTier` int 1 to 19, `level` int 1 to 5, `loyalty` int 0 to 100, `wage` long, `item` string, `count` int, `paid` byte.

---

### Task 1: Pure faction rules and the data file (Java)

**Files:**
- Modify: `build.gradle` (add `testImplementation 'org.junit.jupiter:junit-jupiter:5.10.2'`, `test { useJUnitPlatform() }`)
- Create: `src/main/java/dev/deadzone/FactionRules.java`, `src/main/java/dev/deadzone/Faction.java`
- Test: `src/test/java/dev/deadzone/FactionRulesTest.java`

**Interfaces:**
- Produces: `record Worker(String id, String name, String clan, String job, int rankTier, int level, int loyalty, long wage, String item, int count, boolean paid)` in `Faction`, with `withLoyalty(int)` and `withPaid(boolean)`.
- Produces: `FactionRules.settle(List<Worker> workers, long balance) -> Settlement` where `record Settlement(List<Worker> workers, long charged)`. Workers are paid in list order while money lasts. Paid: loyalty +5 (cap 100), `paid` true. Unpaid: loyalty -15, `paid` false. A worker whose loyalty reaches 0 or below is removed from the returned list. `charged` is the sum of wages actually paid, never more than `balance`.
- Produces: `FactionRules.output(List<Worker> workers) -> List<ItemCount>` (`record ItemCount(String item, int count)`): `count` for each `paid` worker with a non-empty `item`, merged by item.
- Produces: `Faction.Data` (a `SavedData` through `Profile.get("faction", ...)`) with `static Data get(MinecraftServer)`, fields from the contract above, and tolerant loading (missing key means default, never an exception).

- [ ] **Step 1: Write failing tests in `FactionRulesTest`**
  - `paysInOrderUntilMoneyRunsOut`: three workers with wages 100, 100, 100 and balance 250 gives paid, paid, unpaid and `charged == 200`.
  - `neverChargesMoreThanBalance`: balance 0 gives `charged == 0` and every worker unpaid.
  - `loyaltyRisesWhenPaidFallsWhenNot`: paid worker at 98 ends at 100; unpaid worker at 50 ends at 35.
  - `workerAtZeroLoyaltyLeaves`: unpaid worker at 10 is absent from the result.
  - `outputOnlyFromPaidWorkersAndMergesItems`: two paid workers making 30 `tacz:556x45` each plus one unpaid gives one entry of 60.
  - `loadIgnoresMissingFields` in the same file: loading an empty tag gives tier 0, built 0, no workers.
- [ ] **Step 2: Run `./gradlew test`; expected: compile failure (classes missing)**
- [ ] **Step 3: Implement `FactionRules` and `Faction` per the interfaces above**; `Faction.Data.save`/`load` follow `Bank.Data` for structure.
- [ ] **Step 4: Run `./gradlew test`; expected: all pass**

---

### Task 2: Wages at deploy, output at raid end (Java)

**Files:**
- Modify: `Extraction.java` (`launch`, after the raid fee at line ~120), `RaidEvents.java` (`finish`, line 161), `Shop.java` (the JOIN hook near line 87), `src/main/resources/assets/deadzone/lang/en_us.json`
- Modify: `Faction.java` (add `static void charge(ServerPlayer)`, `static void collect(ServerPlayer)`, `static void deliver(ServerPlayer)`)

**Interfaces:**
- Consumes: `FactionRules.settle`, `FactionRules.output`, `Bank.balance`, `Bank.add`, `Bank.format`.
- Produces: `Faction.charge(ServerPlayer p)`: runs `settle` on the roster with `Bank.balance(p)`, takes `charged` from the bank, saves the new roster, increments `raids`, and sends a chat line "Faction wages: $X" (lang key `deadzone.faction.wages`) plus one line per worker who left ("<name> quit: unpaid"). Does nothing if there are no workers.
- Produces: `Faction.collect(ServerPlayer p)`: appends `output(workers)` to `pending` and clears every `paid` flag. Called from `RaidEvents.finish` for both extraction and death.
- Produces: `Faction.deliver(ServerPlayer p)`: copies `pending`, clears it and saves first, then gives each stack to the inventory (drop at feet if full), with a chat line "Faction output: N items". Called on JOIN and right after `collect` when the player extracted.

- [ ] **Step 1: Add the lang keys and the three methods**; reuse the stack-giving code path in `Shop.deliver` by extracting a small shared helper rather than copying it.
- [ ] **Step 2: Hook `charge` into `launch` right after the raid-fee block, `collect` plus `deliver` into `finish(extracted == true)`, `collect` only into `finish(extracted == false)`, and `deliver` into the JOIN handler**
- [ ] **Step 3: Build with `./gradlew build`; expected: BUILD SUCCESSFUL**
- [ ] **Step 4: Manual check in a scratch world** (`./gradlew runClient`): put two hand-written workers into `faction.dat` (use the app task's test helper once Task 3 exists, or a short bun script), deploy, confirm the wage chat line and balance drop, extract, confirm the items arrive. Repeat with balance 0 and confirm loyalty falls and the raid still starts.

---

### Task 3: Economy rules in the app (`market/faction.ts`)

**Files:**
- Create: `market/faction.ts`, `market/faction.test.ts`

**Interfaces:**
- Produces: `type Worker` matching the contract; `type FactionState = { tier: number; owned: string[]; workers: Worker[]; raids: number }`.
- Produces: `pool(week: number): Recruit[]`: 12 deterministic recruits per week (name, clan from the 20 existing tags, `rankTier` 1 to 19, `job`), same output for the same week.
- Produces: `hireCost(r: Recruit): number` = `400 * rankTier`; `wageFor(rankTier: number, level: number): number` = `40 + 15 * rankTier * level`; `levelCost(w: Worker): number` = `300 * w.rankTier * w.level`; max level 5 (6 with the command center).
- Produces: `outputFor(job, rankTier, level, shop): { item: string; count: number }`: picks the cheapest fitting shop item (`ammoMeds` for `ammo`, the rarer `materials` list for `quartermaster`, none for guard and trader) and sets `count` so shop value is about 60% of `wageFor`.
- Produces: `DECKS = [{ tier: 1, price: 25000, half: 24, slots: 6 }, { tier: 2, price: 100000, half: 32, slots: 10 }, { tier: 3, price: 400000, half: 48, slots: 16 }]` (tier 0: half 16, 3 slots) and `BUILDINGS` with id, unlock tier, price, power as in the spec table (prices are starting values: Barracks 15k, Workshop 20k, Watchtower 20k, Infirmary 40k, Armory 30k, Trophy hall 50k, Command center 120k).
- Produces: `power(s: FactionState): number` = sum over workers of `rankTier * level * loyalty / 100` + building power + `10 * tier`; `rivals(now: number): { clan: string; power: number }[]` for the 20 clans on a slow curve through the season, and `placement(power, rivals): number`.
- Produces: slot limit `slots(s)` = deck slots + 4 if Barracks owned; `canHire` fails when full.

- [ ] **Step 1: Write failing tests in `faction.test.ts`**
  - `pool is stable within a week and changes across weeks`.
  - `wage always exceeds output value` for every job, rank 1 to 19, level 1 to 5, against the real `shop.json` (read from the instance, skip if missing).
  - `hire is refused when the roster is full` and when a building is not unlocked.
  - `rivals sorted and placement in 1..21`.
  - `power grows with level and falls with loyalty`.
- [ ] **Step 2: Run `bun test market/faction.test.ts`; expected: fails (module missing)**
- [ ] **Step 3: Implement `faction.ts` per the interfaces**
- [ ] **Step 4: Run `bun test`; expected: all pass**

---

### Task 4: Faction tab and routes in the app

**Files:**
- Modify: `market/server.ts` (routes), `market/index.html` (tab)
- Create: `market/factionfile.ts` (read and write `faction.dat` with `readFile`/`writeFile` from `nbt.ts`)

**Interfaces:**
- Consumes: everything from Task 3; `spend(price, items)` for paying (hire, level, deck, building), which already enforces `world.lock`, balance and the atomic bank write.
- Produces: `readFaction(): Promise<FactionState>` and `writeFaction(s: FactionState): Promise<void>`; the write goes to a temp file and is renamed, like `bank.dat`. It preserves keys Java owns (`built`, `placed`, `pending`, `raids`, each worker's `loyalty` and `paid`).
- Produces: routes `GET /api/faction` (state, pool, power, rivals, deck and building offers, next wage total), `POST /api/faction/hire {recruitId}`, `/level {workerId}`, `/fire {workerId}`, `/deck`, `/building {id}`.
- Tab: roster table (name, clan, job, rank, level, loyalty, wage per raid), a recruit list, deck tier and building cards with prices, and a power ranking against the 20 clans. Copy in plain developer voice.

- [ ] **Step 1: Write failing tests** in `faction.test.ts` for `factionfile`: round trip keeps Java-owned keys; a file with missing fields loads with defaults.
- [ ] **Step 2: Implement `factionfile.ts`, the routes, and the tab**; buying uses `spend` and refuses while a world is open with the existing message.
- [ ] **Step 3: Run `bun test`, then start the server against a scratch instance** (as in the earlier smoke test: copy `shop.json`, set `DZ_INSTANCE`, `DZ_PORT`, `DZ_NO_WINDOW=1`) and `curl /api/faction`; expected: JSON with a pool of 12 and 20 rivals.
- [ ] **Step 4: Manual check in the app window**: hire two workers with a funded `bank.dat`; confirm `faction.dat` has them and the balance dropped by the fee.

---

### Task 5: Deck expansion (Java)

**Files:**
- Create: `src/main/java/dev/deadzone/BaseLayout.java` (pure), `src/test/java/dev/deadzone/BaseLayoutTest.java`
- Modify: `Base.java` (`onJoin`, `expand`, `fence`)

**Interfaces:**
- Produces: `BaseLayout.half(int tier) -> int` (16, 24, 32, 48); `BaseLayout.ringCells(int fromHalf, int toHalf) -> List<int[]>` (the dx, dz cells in the new ring only); `BaseLayout.fenceCells(int half) -> List<int[]>` (the barrier ring at `half + 1`, 3 high).
- Modifies: `Base.onJoin` builds every tier from `Faction.Data.built + 1` up to `tier`, each time: floor, lanterns and curb on the new ring, remove the old barrier ring (only `Blocks.BARRIER` cells on the previous `fenceCells`), place the new one, then store `built`. The storage wall and everything at tier 0 stay where they are.

- [ ] **Step 1: Write failing tests**: `half(0..3)`; `ringCells(16, 24)` has `(49*49 - 33*33)` cells and none inside the old deck; `fenceCells(24)` has no cell inside the 49x49 deck and every cell at distance `half + 1`.
- [ ] **Step 2: Run `./gradlew test`; expected: fails**
- [ ] **Step 3: Implement `BaseLayout`, then refactor `Base.expand`/`fence` to take a half size**; fill-air-only stays.
- [ ] **Step 4: Run `./gradlew test`; expected: pass**
- [ ] **Step 5: Manual check**: set `tier` to 2 in a scratch world's `faction.dat`, join; the deck is 65x65, the old fence is gone, you can't fall off. Join again; nothing changes.

---

### Task 6: Buildings and stations (Java)

**Files:**
- Modify: `BaseLayout.java` (add `slotCells(int tier) -> List<int[]>` for worker stations, `buildingCell(String id) -> int[]`), `Base.java`, `StationLabels.java` (HINTS)
- Test: `BaseLayoutTest.java`

**Interfaces:**
- Consumes: `Faction.Data.owned`, `placed`, `workers`.
- Produces: `Base.placeBuildings(ServerLevel, BlockPos center, Faction.Data)`: for each owned id not yet in `placed`, set that building's core block at its cell (fill-air only) and add the id to `placed`; for each worker without a station, place that job's block in the next free `slotCells` cell. Core blocks (vanilla, my calls): ammo `fletching_table`, quartermaster `cartography_table`, trader `lectern`, guard `stonecutter`; Barracks `blast_furnace`, Workshop `smithing_table`, Watchtower `lodestone`, Infirmary `brewing_stand`, Armory `loom`, Trophy hall `bell`, Command center `beacon`.
- `StationLabels.HINTS` gets one entry per block above, with a one-line hint ("Ammo maker works here", "Barracks: more worker slots").

- [ ] **Step 1: Write failing tests**: `slotCells(0)` has 3 cells, `slotCells(3)` has 16; all cells lie inside `half(tier)`, none overlap each other, the storage wall, or the fixed stations (bed, shop, beacon, roulette, anvil).
- [ ] **Step 2: Run `./gradlew test`; expected: fails**
- [ ] **Step 3: Implement the layout functions, `placeBuildings`, call it from `onJoin` after expansion, and add the label hints**
- [ ] **Step 4: Run `./gradlew test`; expected: pass**
- [ ] **Step 5: Manual check**: buy a building and hire a worker in the app, join a world; the blocks appear and the labels show. Join again; nothing duplicates.

---

### Task 7: Trader job, docs and release

**Files:**
- Modify: `market/factionfile.ts`, `market/server.ts`, `market/faction.ts`, `UPDATE.md`, `MODPACK-LIST.md`
- Test: `market/faction.test.ts`

**Interfaces:**
- Produces: `settleTraders(s: FactionState, lastRaids: number, quoteFn): { deltas: number[]; total: number }` in `faction.ts`: for each raid number since `lastRaids`, each trader draws a small result from the bot market using a seed of (worker id, raid number); total capped to plus or minus 25% of that worker's wage per raid. The app applies `total` to the bank through `spend` when the page loads with no world open, and stores `settledRaids` in a field the app owns.

- [ ] **Step 1: Write failing tests**: same inputs give the same result; the result stays inside the cap; settling twice for the same raids does nothing the second time.
- [ ] **Step 2: Implement and wire into `/api/faction`; run `bun test`; expected: pass**
- [ ] **Step 3: Update `UPDATE.md`**: current stats (faction, wages, deck tiers, buildings, power) and a `### v2.42.0 (2026-12-10): Faction and base` entry with **New** and **Known issues** (no attacks yet; guards add nothing yet), numbers as from-to, no code talk. Update `MODPACK-LIST.md` (`faction.dat` is made at runtime, copy it only to carry a profile over).
- [ ] **Step 4: Build the jar, copy the previous jar into `backups/`, install the new one, and run a full loop in a scratch world**: hire, deploy (wage line), extract (output line), expand, place a building; then check `UPDATE.md` numbers match the code defaults.

---

## Self-review

- Spec coverage for phase 1: roster and jobs (tasks 3, 4, 7), wages per raid (2), output per raid (2), power and rivals (3, 4), deck tiers (5), buildings (6), docs (7). Not in phase 1 by design: injury, attacks, guards fighting. Guard and building power exist only as numbers until phase 2.
- Types match across tasks: `Worker` fields are the contract in both Java (Task 1) and TypeScript (Task 3); `BaseLayout` names used in tasks 5 and 6 are the same.
- Open call for the user to check: the starting prices and wages above are guesses; the plan keeps them in one TypeScript file so they can be tuned without touching Java.
