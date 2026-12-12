# Faction Desk Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans (the user chose native execution). Steps use checkbox syntax.

**Goal:** Manage the faction from a desk block at the base, with a custom screen, and drop the market app's Faction tab.

**Architecture:** Rules move to a pure `FactionCatalog` (tested). `Faction.act` validates and applies actions on the server and replies with the full state; a `Screen` on the client draws it and sends action packets, like `Roulette`. `faction.dat` is unchanged.

**Tech Stack:** Java 17, Fabric 1.20.1, JUnit 5 (already set up). No new dependencies.

**Spec:** `docs/superpowers/specs/2026-12-10-faction-desk-design.md` (and `2026-12-10-faction-base-design.md` for the rules).

## Global Constraints

- Same numbers as `market/faction.ts`: hire `400 x rankTier`; wage `40 + 15 x rankTier x level`; level `300 x rankTier x level`, max level 5 (6 with the Command center); output at most 60% of the wage in shop value (75% with the Workshop); loyalty starts 60; decks 25,000 / 100,000 / 400,000 with half-widths 24 / 32 / 48 and slots 6 / 10 / 16 (tier 0: 3 slots); Barracks +4 slots; buildings as in `market/faction.ts`.
- Money moves only through `Bank.add`; never charge more than the balance.
- The desk and screen work only at the base (`Extraction.inSafeZone`) and never in a raid.
- Copy rules: patch notes in player words, no file or code talk; sentence case, no emoji, no arrow-suffixed buttons.
- No git repo: skip commits. Ledger: `docs/superpowers/plans/2026-12-10-faction-base-phase1.progress.md`.

## Review Focus

- Hire with a full roster, an already-hired recruit, or not enough money: refused, nothing charged, a clear message.
- Buying a deck tier while standing on the deck: the floor grows under you and the fence moves out without trapping or dropping you.
- A client that sends an action for a worker, recruit or building that doesn't exist, or while in a raid: ignored.
- Opening the screen in a raid or away from base: refused with a message, no screen.
- Buying the same building twice, or one whose deck tier isn't built: refused.
- The old trader settlement fields in `faction.dat` (`settled`): still loaded and saved, never applied twice.

---

### Task 1: `FactionCatalog` (pure rules, ported from `faction.ts`)

**Files:** Create `src/main/java/dev/deadzone/FactionCatalog.java`, `src/test/java/dev/deadzone/FactionCatalogTest.java`.

**Interfaces:**
- Produces: `record Recruit(String id, String name, String clan, String job, int rankTier)`; `record ShopItem(String item, String nbt, int count, int price)`; `record Output(String item, String nbt, int count)`.
- Produces: `record Deck(int tier, int price, int half, int slots)`, `record Building(String id, String name, int tier, int price, int power, String does)`; `static final List<Deck> DECKS`, `List<Building> BUILDINGS`, `List<String> CLANS` (the 20 tags).
- Produces: `static List<Recruit> pool(long week)` (12, deterministic per week), `static long currentWeek(long nowMs)`; `hireCost(Recruit)`, `wageFor(int rankTier, int level)`, `levelCost(Worker)`, `maxLevel(Faction.Data)`, `slots(Faction.Data)`, `power(Faction.Data) -> double`.
- Produces: `static Output outputFor(String job, int rankTier, int level, List<ShopItem> ammo, List<ShopItem> materials, String seed, boolean workshop)`: same rules as `faction.ts` (item chosen from entries priced under 60% of the wage, count fills the 60% / 75% budget; rare-materials set for the quartermaster; empty for guard and trader).
- Produces: `static String canHire(Faction.Data d, Recruit r)`, `canBuyBuilding(Faction.Data d, String id)`, `canBuyDeck(Faction.Data d) -> Deck or null`; each `String` is null when allowed, else the player-facing reason.
- Produces: `static List<Rival> rivals(long nowMs)` (`record Rival(String clan, double power)`, 20, strongest first) and `static int placement(double power, List<Rival> r)`.
- Produces: `static long traderNet(Faction.Worker w, long raid)`: deterministic, within 25% of the wage, mean zero.

- [ ] **Step 1: Write failing tests** mirroring `market/faction.test.ts`: pool stable per week and 12 long; wage exceeds output value for every job, rank 1 to 19, level 1 to 6 (with and without workshop); costs per formula; hire refused when full and when already hired; barracks slots; building and deck gating; command center level cap; rivals 20 and sorted and placement 1..21; power rises with level and falls with loyalty; trader net within 25% and near zero over many draws.
- [ ] **Step 2: Run `./gradlew test`; expected: compile failure**
- [ ] **Step 3: Implement `FactionCatalog` per the interfaces** (copy the constants from `market/faction.ts`; use a small seeded generator for `pool`, `rivals` and `traderNet`).
- [ ] **Step 4: Run `./gradlew test`; expected: all pass**

### Task 2: Server actions and the state packet

**Files:** Modify `Faction.java`, `Base.java` (make deck growth and station placement callable for one player right now), `Extraction.java` only if needed. Test: `FactionStateTest`.

**Interfaces:**
- Consumes: `FactionCatalog`, `Shop` (the ammo and materials lists as `ShopItem`s; add `Shop.ammoItems()` and `Shop.materialItems()` returning them), `Bank`.
- Produces: `Faction.OPEN`, `Faction.ACT`, `Faction.STATE` (`ResourceLocation`s).
- Produces: `static void open(ServerPlayer p)`: refuses in a raid or away from base (action bar message), otherwise sends `OPEN` then state.
- Produces: `static void act(ServerPlayer p, String action, String id)` for `hire`, `level`, `fire`, `deck`, `building`: re-checks base and raid, validates with `FactionCatalog`, takes money with `Bank.add(p, -price)`, mutates `Faction.Data`, calls `Base.refresh(ServerLevel, Faction.Data, p)` after deck and building and hire (grows the deck, places stations), then sends the state. A workshop purchase reprices every worker.
- Produces: `record FactionView(long balance, int tier, int built, long raids, List<String> owned, List<Faction.Worker> workers, List<Recruit> pool, List<Rival> rivals, double power, int placement, int slots, int maxLevel, long wages)` with `write(FriendlyByteBuf)` and `static read(FriendlyByteBuf)`.
- Modifies `Faction.charge`: add each trader's `traderNet(w, raids)` to the wage settlement (a loss never takes more than the balance).

- [ ] **Step 1: Write failing tests**: `FactionView` round-trips through a `FriendlyByteBuf`; `Faction.act` rules through a pure helper `Faction.apply(Data, long balance, String action, String id, List<ShopItem> ammo, List<ShopItem> materials) -> Result(String error, long cost)` for each action (hire charges `hireCost`, refuses when broke or full; level; fire refunds nothing; deck and building gating; workshop reprices).
- [ ] **Step 2: Run `./gradlew test`; expected: failure**
- [ ] **Step 3: Implement the helper, the view, `open`, `act`, the packet receivers, and `Base.refresh`**
- [ ] **Step 4: Run `./gradlew build`; expected: pass**

### Task 3: The desk block

**Files:** Create assets `blockstates/faction_desk.json`, `models/block/faction_desk.json`, `models/item/faction_desk.json`, `data/deadzone/recipes/faction_desk.json`, `data/deadzone/loot_tables/blocks/faction_desk.json`; modify `en_us.json` (`block.deadzone.faction_desk`), `Deadzone.java` (register block, item, creative tab entry), `Extraction.java` (`RaidData.deskBuilt` saved flag), `Base.java` (place once at `c.offset(7, 1, -2)` beside the roulette), `StationLabels.java` (hint "Manage your faction"), `DeadzoneClient.java` (receive `OPEN` and `STATE`).

**Interfaces:** `Faction.DeskBlock extends Block` whose `use` calls `Faction.open(p)` on the server.

- [ ] **Step 1: Copy the roulette's asset set** (model with vanilla textures: lectern top, dark oak planks sides is fine), recipe: lectern over 3 planks plus paper ("L" lectern, "PPP" planks; result `deadzone:faction_desk`).
- [ ] **Step 2: Register and place**; build.
- [ ] **Step 3: Run `./gradlew build`; expected: pass** (the block in game is checked at the end).

### Task 4: The screen

**Files:** Create `src/main/java/dev/deadzone/FactionScreen.java`; modify `DeadzoneClient.java` to open it.

**Interfaces:** `FactionScreen(FactionView v)` with `update(FactionView)`; sends `Faction.ACT` with `(action, id)` from buttons.

- [ ] **Step 1: Implement the screen** in the steel style from `Skin` (panels, `Skin.button`): header with balance, power, and ranking; tabs Roster / Recruits / Base. Roster rows: name, clan, job, rank, level, loyalty, wage, output, buttons Level up (price) and Let go. Recruits rows: name, clan, job, rank, wage, output, Hire (price). Base tab: next deck with price and Expand, the buildings with price and Build, the top 5 clans. Disabled buttons grey with a reason on hover. Scrolls with the mouse wheel.
- [ ] **Step 2: Run `./gradlew build`; expected: pass**
- [ ] **Step 3: Manual check in game** (listed in the final message): open the desk, hire, level up, buy a deck tier standing on the deck, build a building.

### Task 5: Remove the market app's Faction tab and update docs

**Files:** Delete `market/faction.ts`, `market/factionfile.ts`, `market/faction.test.ts`, `src/test/resources/faction-from-app.dat`, `src/test/java/dev/deadzone/FactionFileTest.java`; modify `market/server.ts` (remove faction code, imports, `settle`), `market/index.html` (remove the nav button, page and script block), `UPDATE.md`, `MODPACK-LIST.md`.

- [ ] **Step 1: Remove the files and code**; run `bun build market/server.ts --target=bun` (expected: builds) and the page script through `node --check`.
- [ ] **Step 2: Update `UPDATE.md`**: the "Faction and base" section now says everything is done at the Faction desk at your base (no world-closed rule, traders settle each raid, deck and buildings appear straight away), plus a `### v2.45.0` entry (**New**: the desk and screen; **Changes**: the market app no longer has a Faction tab; traders settle at deploy). Update `MODPACK-LIST.md` (the jar hash).
- [ ] **Step 3: Run `./gradlew build` and `bun test`** (expected: pass; the app has no faction tests left, so `bun test` should report none or the remaining files only).

## Self-review

Spec coverage: desk block (3), screen (4), rules in Java (1), server validation and immediate effects (2), traders at deploy (2), app tab removed (5). Types: `Faction.Worker`, `Faction.Data` as already defined; `FactionView` is the one new shared shape, defined in Task 2 and used by Task 4.
