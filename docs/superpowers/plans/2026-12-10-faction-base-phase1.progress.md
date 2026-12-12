# SDD ledger — plan: docs/superpowers/plans/2026-12-10-faction-base-phase1.md
Setup: not a git repo, so no worktree, BASE or commits. Ledger lives next to the plan. Spec: docs/superpowers/specs/2026-12-10-faction-base-design.md
Pre-flight: T1 produces Worker/FactionRules/Faction.Data -> T2 consumes settle/output/Data; T3 TS Worker mirrors T1's contract; T4 consumes T3 + file contract; T5 produces BaseLayout.half/ringCells/fenceCells -> T6 extends BaseLayout. No conflicts found.
Ruling: no commits or task-start/task-done scripts (they need git) — ledger lines written by hand — cost if wrong: none, only no revert points; backups/ jar copy before in-game test instead.
Task 1: complete (tests: ./gradlew test → 7 passed; RED seen first as compile failure)
Task 2: complete (tests: ./gradlew build → success; in-game wage/output check deferred to final manual list)
Ruling: Task 2 inlined the stack-giving code in Faction.deliver instead of refactoring Shop.deliver — smaller diff — cost if wrong: two small duplicate blocks.
Ruling: faction.dat worker and pending entries gain an 'nbt' string (default empty) — TACZ ammo is tacz:ammo plus an AmmoId tag, so item+count can't describe it — cost if wrong: none, field is optional on read.
Task 3: complete (tests: bun test market/faction.test.ts → 11 passed; RED seen first)
Task 4: complete (tests: bun test → 15 passed; ./gradlew test → 9 passed incl. FactionFileTest reading an app-written file; routes smoke-tested on a scratch profile, tab checked in a browser)
Ruling: Task 4 added a Java cross-check test (FactionFileTest + src/test/resources/faction-from-app.dat) — proves the game reads the app's file — cost if wrong: fixture must be regenerated if the contract changes.
Task 5: complete (tests: ./gradlew test → BaseLayoutTest 3 passed, RED first; Base.grow/fence wired, build ok; in-world check deferred to final manual list)
Ruling: Task 6 slotCells takes (tier, barracks) not just tier — barracks adds 4 slots above the deck's own, so the cell list must cover them — cost if wrong: none.
Task 6: complete (tests: ./gradlew test → BaseLayoutTest 6 passed, RED first; placeStations + label hints built; in-world check deferred)
Ruling: stations are cosmetic and placed once per worker/building (recorded in faction.dat 'placed'); a fired worker's block stays until the player breaks it — cost if wrong: stray blocks.
Task 7: complete (tests: bun test → 20 passed; ./gradlew build → 15 Java tests passed; trader settlement checked end to end on a scratch profile; docs and jar hash updated)
Ruling: traders draw a seeded ±25% of the wage with mean zero instead of reading the bot market — keeps the settlement deterministic and in the app, and the spec says traders may lose — cost if wrong: traders are pure power, not a market play.
Ruling: the new jar was built but NOT installed into the Modrinth instance (outside this project, and it is your live pack); MODPACK-LIST shows the new jar's SHA-1 — cost if wrong: list and instance differ until you install it.
Final review: self-review (no subagent: the session rules only spawn agents on request). Checked each Review Focus line against code and tests; all hold except in-world behaviour (deck growth, station placement, wages and output in a real raid), which needs a person playing.
Kill counter: complete (KillCounterTest 2 passed, RED first; build ok; Bebas Neue (OFL) from google/fonts; kc_tick from the 400 pack; not seen on screen: needs a person playing)
Ruling: only the font was pulled from the internet; the icon is the existing game-icons skull and the panel is the game's own HUD style — no converter here to turn a new SVG into a PNG — cost if wrong: say so and I'll fetch and convert a different icon.
Faction desk plan: Task 1 complete (FactionCatalogTest 12 passed, RED first)
Faction desk plan: Task 2 complete (FactionActTest 7 passed, RED first; trader settlement moved into charge)
Faction desk plan: Tasks 3, 4, 5 complete (block + assets + placement; FactionScreen + client receiver; app tab removed). Tests: ./gradlew build → 35 Java tests passed; app server smoke-tested. In-game checks (desk placement, screen, deck growth under you) not run.
Ruling: UPDATE.md's v2.42.0 entry still mentions the market app's Faction tab — it's history and was true then — cost if wrong: none.
Final review: self-review (no subagent requested).
