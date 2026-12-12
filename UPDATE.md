# Looter Shooter Remastered: patch notes

This file has two parts. "Current stats" is how the game plays right now. "Patch history" is the release notes for each version, newest first.

Most numbers here can be changed in the instance's `config/` folder. Each section names the file.

---

## Current stats

### Lobby

The game opens on a lobby instead of the Minecraft title screen, and you come back to it when you leave a world. It's styled like a 2009 online shooter client: a steel title bar with the server, ping and clock, a scrolling notice ticker, framed buttons and a dark blue background.

| What | How it works |
|---|---|
| Channels | six channels (SEA 1 Newbie to Clan War), each with a population bar: green is quiet, yellow busy, red full. Click one to pick it. It only changes the name shown while matchmaking. |
| Notice ticker | announcements scrolling under the title bar, one at a time |
| Lobby chat | other players' extractions, rank ups, boss kills, long headshots and streaks, a new line every few seconds, newest at the bottom. About a third come from your online friends and are tagged [Friend]. |
| Find raid | matchmakes for 3-8 seconds, then loads your most recently played world at your base (or wherever you left off). Start the raid yourself from the Launch Beacon. Esc or Cancel stops the search. With no worlds yet, it opens Create World. |
| Go to base | loads your most recently played world (its name is under the buttons) |
| Stats | your full career card, the same one as holding Tab in game: current, season peak and top rank, Netherite ingots, career stats and past seasons. Esc or Back returns to the lobby. |
| Worlds, Settings, Quit | the normal world list, options and quit |
| Rank card | your rank, RR and money, top right |
| Players online | follows your computer's clock: busiest around 9pm, quietest in the morning, about 15% busier at weekends |
| Friends | 12 friends, the same ones every time. Each has hours they usually play, comes online for about 40 minutes at a time, and is either in a raid or in the lobby. Names are coloured by rank (close to yours). Hover a name to see the rank. |

Mod Menu isn't on the lobby. Open it from the pause menu in a world.

The same look covers every Minecraft menu: options, the world list, Create World, loading screens and the pause menu. All of it is drawn from the Kenney Fantasy UI Borders tiles: steel buttons, sliders with a panel track and handle, lists on a dark panel, Create World tabs with the open one in orange, tooltips in a framed panel, and outside a world a dark blue gradient instead of dirt. Icon buttons and checkboxes keep the vanilla look.

In game, the HUD is plain off-black panels with an off-white edge, and the hotbar is dark slots with the selected one edged in off-white. Inventories, chests, furnaces and other containers are vanilla.

The hotbar has three slots: two for guns (keys 1 and 2) and a knife slot (key 3). The knife slot only takes a knife: a dagger from Lankreren's Daggers (wood to diamond: one material on top of a stick) or any sword. A knife you pick up goes there on its own if the slot is empty. You can't drop it with Q, throw it out of a menu, or throw a dagger from it with right-click, and you can only take it out by swapping in another knife. It still drops when you die.

### Market app

A separate window, outside Minecraft, for shopping, cases and your stats. Open it by searching "Dead Zone Market" in the Start menu, or from the desktop shortcut (needs Bun). If the shortcut is missing, run `install-shortcut.ps1` in the mod's `market` folder. It closes itself about 30 seconds after you close its window.

| Tab | What it does |
|---|---|
| Market | every item in the shop (`config/deadzone/shop.json`), including all guns, not just today's rotation, plus every TaCZ item the in-game shop has no room for: all 221 attachments and the TaCZ gear (see below). Guns trade at their market price (see Gun market below), everything else at the shop price. Click a gun for its price graph. Buy only: sell at the base shop in game, which buys attachments and gear back too. |
| Cases | spin a reel for a random gun from the shop list. See the case table below. Case history lists every case you've opened, with the drop and whether it's waiting, delivered or trashed. |
| Roulette | red, black or green on a 15-number wheel, with other players betting too. See App roulette below. |
| Stats | rank and RR, career stats, today's contracts and past seasons |
| Market chat | traders posting WTS and WTB, price checks and big case drops, a new line every few seconds. Type to join in; sometimes someone answers. |

| Case | Price | Uncommon | Rare | Epic | Legendary |
|---|---|---|---|---|---|
| Field case | $300 | 70% | 24% | 5% | 1% |
| Spec ops case | $900 | 0% | 50% | 38% | 12% |

On average a Field case returns about 89% of its price in shop value, and a Spec ops case about 87%.

**Market-only stock.** These are only sold in the app (`gear` in `shop.json`; attachments are in the in-game shop too):

| What | Price |
|---|---|
| Attachments (221: scopes, sights, muzzles, grips, lasers, stocks, extended mags, ammo mods), by rarity | $60 uncommon (factory OEM parts), $100 rare, $250 epic, $500 legendary |
| Ammo for no installed gun (6.8x51 Fury, 7.62x25), 30 rounds | $25 |
| Gun Smith Table, Elitebench | $300 |
| Ammo Assembly Table, Attachment Table | $250 |
| Ammo boxes: iron / gold / diamond | $100 / $250 / $500 |
| Ammo storage: iron / gold / diamond | $150 / $300 / $600 |
| Gun Display Case | $150 |
| Pegboard / Glow Pegboard | $40 / $60 |
| Humanoid Target / Minecart with Target / Stone Statue | $50 / $80 / $50 |

The Market tab's list has Attachments (with a filter per rarity) and TaCZ gear next to the gun, ammo, armor, materials and kit lists.

**Gun market.** Gun prices in the app move like a real player market. Each gun has its own value: most trade at 70-150% of the shop price, and about 1 in 8 legendaries is a chase item worth 2-4x. Prices drift over hours, days and weeks, and legendaries swing the most. Every 9 days a case update hits one tier. Two out of three times it's a flood: that tier drops more often, so prices fall up to 35% over a few hours and recover over about 5 days. The other time the tier is pulled from cases and prices climb. Prices never go below 50% of the shop price.

| Market screen | What it shows |
|---|---|
| Market overview | the market index (average gun price against normal, 100 = normal) over 1, 7 or 30 days, the latest news, and the biggest gains and drops of the day |
| Gun page | price, 24h change, listings, sales in the last 24h, shop price and what you'd get selling one, plus a price graph with daily sales underneath. Hover the graph for the price at any point. |

**Bots and your trades.** Other traders buy and sell every gun a few times a day, and they lean the way a price has been moving, so a rise or a drop tends to carry on for a while. Your own trades move prices too: each gun you buy pushes its price up about 3%, each one you sell or pull from a case pushes it down about 3%. A push fades over a day or two, and no single gun can move more than about 50% from this. Buying a gun and selling it straight back always loses money (the 15% fee plus the price moving against you), so pumping a gun doesn't pay. The market remembers its history between sessions (`config/deadzone/market.json`); the first time you open the app it fills in a week of bot trading.

Sell a gun on the market for today's price minus a 15% market fee, from the result window or the case history, while it's still waiting for delivery. That covers guns you bought on the Market tab as well as case drops. They show in the history as "Market buy", so you can hold one and sell it when the price is better, until you next load into a world and it's delivered.

Don't want a drop and don't want to sell it? Trash it, from the result window or the history, for 20% of the case price back: $60 for a Field case, $180 for a Spec ops case. It only works while the drop is still waiting for delivery. Once it's in your inventory, sell it at the base shop instead.

Purchases and case drops take the money straight away. The items arrive in your inventory the next time you load into a world (dropped at your feet if it's full), with a chat message. Buying and opening cases are turned off while a world is open, because the game would overwrite your balance. Quit to the lobby and they work again.

### Movement engine (MinehopLite)

Player movement is Counter-Strike: Source style, from the MinehopLite mod. It replaces vanilla walking, jumping and air control for players (soldiers and bandits still move the vanilla way).

| What | How it works |
|---|---|
| Bunny hop | jump the moment you land and you skip ground friction, so you keep your speed |
| Air strafing | in the air, hold A or D and turn your mouse the same way to build speed. W in the air does almost nothing, same as CS. |
| Ground | Source acceleration and friction instead of vanilla's. Sprinting doesn't change your speed. |
| Swimming, lava, elytra, creative flight | vanilla |
| Getting hit | doesn't slow, stop or knock you back. Explosions still push you. Enemies still take knockback. |
| Ground tuning | `sv_accelerate` 0.16, `sv_friction` 0.5 |
| Ground speed | `speed_mul` 2.64, 20% faster than the earlier 2.2 |
| Fall damage | none, for players, enemies and animals |
| Step height | 1 full block, no jump needed and no speed lost (vanilla is 0.6). The camera eases up instead of snapping. |
| View bobbing | off. The camera doesn't sway as you walk (Options > Video Settings > View Bobbing). |
| Landing slowdown, stamina | off |
| Weight (armor, spare guns, full inventory) | removed |
| Gun handling (holding, aiming or reloading a gun) | no effect on speed, except shotguns: 20% faster while holding one, aiming or reloading it (14 shotguns) |

Movement is the same speed whatever you carry or do with your gun, apart from the shotgun bonus. The Agility gun enchantment and kill streak Speed are the extras on top.

The tuning is in Minehop's config (Mod Menu > Minehop, or its file in `config/` after the first launch): `sv_friction`, `sv_accelerate`, `sv_airaccelerate`, `sv_maxairspeed`, `speed_mul`, `sv_gravity`. These are the same names as the CS:S console variables. The mod also has speed and strafe HUDs you can turn on there.

`deadzone-common.toml`: `stepHeight`, `jumpLandingSlowdown` (0 = off), `stamina` (false = off). Gun handling is `MOVEMENT` in `deadzone/tools/tune-guns.ts`.

#### Wall running

Run along a wall while airborne. Everything is in `config/deadzone-common.toml`.

| What | Value |
|---|---|
| Turn it off | `wallRun` (default on) |
| To start | in the air with a wall beside you, holding forward or jump, with no floor within 2 blocks below. You can't be sliding, swimming, climbing, flying or riding. The wall has to be solid a block above and below you too, so a one block ledge doesn't count. |
| Attach speed | horizontal speed of at least 0.20 blocks per tick (`wallRunMinSpeed`). You must not be heading along the wall, only into it at an angle. Your speed along the wall is kept. |
| Max time | 60 ticks, 3 seconds (`wallRunMaxTicks`) |
| While running | you slide along the wall losing about 0.5% speed per tick and falling 0.01 per tick (`wallRunGravity`). It ends if your speed drops under 0.12, you lose the wall for 3 ticks or you land. |
| Wall jump | press jump while running: up 0.42 (`wallRunJumpUp`) and away from the wall 0.35 (`wallRunJumpOut`) |
| Cooldown | 10 ticks after a wall jump (`wallRunCooldownTicks`). The same wall can't be grabbed again until you land or touch a different wall. |
| Camera | leans about 12 degrees toward the wall (`wallRunTiltDegrees`) |

### Controls

| Key | Does |
|---|---|
| W A S D, Space, Shift | move, jump, crouch (also grapple and aircraft controls). Moving forward sprints on its own. |
| Left Ctrl | slide |
| Q, G | your first and second skill (raids only) |
| Left / right mouse | shoot / aim (aiming a gun switches to first person), attack / use |
| R | reload, leave an aircraft |
| E | inventory |
| 1-3 | hotbar |
| M | world map |
| / | commands |
| Tab (hold) | stats screen |
| C | crawl |
| Z | gun attachments |
| F | off hand swap |
| V | switch straight to first person, press again to go back to third person |
| F5, F11 | camera view (cycles first, third back, third front), fullscreen |

Everything else is unbound, including chat (T), drop, fire mode, melee, scope zoom and inventory sorting. Anything below that mentions one of these needs it bound again in Options > Controls. The lobby's Stats button still opens the career card.

### Movement sounds

Quiet cues so you can hear your own movement. Only you hear them.

| When | Sound |
|---|---|
| Jump | short cloth rustle |
| Hard landing (falling faster than 0.45 blocks per tick) | thud, louder the harder you land |
| Slide starts | whoosh |
| Speed passes 0.9 blocks per tick (bunny hopping) | whoosh, at most once every 1.5s |

### Slide

Sliding comes from the Slide! mod. Press left Ctrl while moving on the ground and hold it. Sprint has no key: it's automatic, and doesn't change your speed with this movement engine.

| What | How it works |
|---|---|
| Direction | set when the slide starts, from your movement keys and where you face. Turning the camera doesn't steer it. |
| Speed | scales with how fast you were going. Downhill slides last a bit longer. |
| Fatigue | none. Every slide is full strength, and gets the rested boost if you're moving fast enough, however many you chain. |
| Slide jump | jump 0.2 to 0.4s into a slide to carry the speed into a longer jump |
| Enemies | sliding into them knocks them back |
| Height | you shrink to under 1 block, so you fit through 1 block gaps |
| Needs | more than 3 food bars, and not crouching |
| Shooting | no movement recoil or spread, sliding or in the air |

Rebind it in Options > Controls > Slide!.

### Damage and penetration

| Guns | Strongest headshot | Headshot multiplier | Pierce (targets a bullet passes through) |
|---|---|---|---|
| Snipers | 19 to 131 | 1.25x to 2.1x | up to 6 |
| Shotguns | per pellet: 72% of the gun pack's damage | about 1.17x | 1 |
| Everything else | 16 at most | 1.125x to 1.5x | 1 (no passing through) |

A player has 20 HP, so only snipers can kill with one headshot, and not the lightest ones. Every gun's headshot bonus is half of what its gun pack gave it (2x became 1.5x). Non-snipers are also capped at 16 per headshot. Where a gun's base damage was too high for that, its damage was scaled down too, which mostly hit heavy pistols and rifles.

Shotguns skip that cap. Every pellet does the listed damage, so at close range they kill in one shell (AA-12: 10 pellets of 21.6, Remington 870: 9 of 25.8, SPAS-12: 8 of 34.6). Pellet spread is 72% tighter than the gun pack's. Reloads take a tenth of the gun pack's time (`SHOTGUN_RELOAD`).

Headshot and shotgun values are set in `deadzone/tools/tune-guns.ts` (`HS_BONUS_SCALE`, `HEADSHOT_CAP`, `HS_FLOOR`, `SHOTGUN_DAMAGE`, `SHOTGUN_SPREAD`, `SHOTGUN_RELOAD`). Run `/tacz reload` after changing them.

**Glass.** Bullets break glass blocks, stained and tinted glass, and glass panes, with no drops. Set in `config/tacz-common.toml` (`DestroyGlass`, `DestroyBlocks`).

**No griefing.** Explosions never break blocks or start fires. Fire doesn't spread or burn blocks (the `doFireTick` gamerule is turned off every time a world starts), and bullets don't set blocks alight (`IgniteBlock` in `config/tacz-common.toml`). Fire that does get placed, by flint and steel for example, stays until you put it out. Bullets still break glass.

**Explosions.** Every explosion is cut to 30% of the gun pack's damage and capped at 18 (a player has 20 HP), and its radius is 30% smaller. A direct hit leaves you on a sliver instead of killing you.

| Weapon | Explosion damage | Radius |
|---|---|---|
| RPG-7 | 18 (was 120) | 2.1 (was 3) |
| M79, M79 short | 18 (was 64) | 4.2 (was 6) |
| M320 | 15 (was 50) | 4.2 (was 6) |
| Wonder weapons: Mustang and Sally, the four Origins staffs, Ray Gun, Wonder Waffle | 15-18 (were 50-130) | 1.4-2.8 (were 2-4) |
| HE ammo attachment | each gun's own explosion at 30%, capped at 18 split across its pellets: about 2.3 a pellet on 8-pellet shotguns, 7.5 on rifles | 30% smaller |

Bullet damage on these guns is unchanged. The explosion values are `EXPLOSION_DAMAGE`, `EXPLOSION_CAP` and `EXPLOSION_RADIUS` in `deadzone/tools/tune-guns.ts`. Run `/tacz reload` after changing them.

### Hit feedback

| You hit | You hear and see |
|---|---|
| Unarmored target, or armor already broken | Apex flesh impact, with a wet, gory squelch, meaty thump and splatter under it |
| Armored target | Apex player hit tick |
| Headshot | Apex headshot impact, with a juicier squelch and a bone crunch under it (it beats the armor sound on armored heads) |
| The hit that breaks their armor | Apex shield break, and a plate splitting apart above your crosshair |
| A kill | a skull emblem under your crosshair (cracked skull on a headshot), Apex kill sound with the Titanfall kill indicator and the Apex knockdown whip layered on top, a red X that snaps over your crosshair, and a diamond emblem under it. Headshot kills play the Apex headshot kill sound and get a brighter red X and a red emblem. |
| Reloading or eating | a ring around the crosshair fills as it goes and vanishes when done. White for reloads, green for food and drink |
| Any hit | a hit marker: four short ticks around the crosshair, white on flesh, blue on armor, red (bigger, longer) on a headshot. Quick follow-up hits spread it a little. TaCZ's own hit marker is hidden. |
| The hit that downs them | an orange marker, the Apex knockdown whip under the hit sound, and an orange knocked-out face saying "knocked" under the crosshair. It doesn't count toward a streak. |
| Kill streak (kills within 6s of each other) | one pip per kill under the emblem, up to 5, a label (double kill, triple kill, quad kill, rampage), and the kill sound climbs a note each kill |


**Kill medals.** Special kills pop a medal under the kill emblem: a diamond plate in the medal's colour with its own icon and its name. Several can land on one kill and line up side by side. Each pays a bonus: bronze $10, silver $25, gold $75. Gold medals play a fanfare. `/stats` counts your medals.

| Medal | Tier | How |
|---|---|---|
| First blood | Bronze | first kill of a raid |
| Point blank | Bronze | kill from 4 m or closer |
| Ambush | Bronze | the enemy never had you targeted (usually a one-burst kill on someone who hadn't seen you) |
| Revenge | Bronze | kill the enemy who last shot you |
| Longshot | Silver | kill from 75 m or more |
| Close call | Silver | kill while at 25% health or less |
| Mid-air | Silver | kill while jumping or falling |
| Killing spree | Silver | 5 kills in one raid |
| Sky kill | Gold | kill while gliding (needs an elytra) |
| Boss slayer | Gold | kill a boss |
| Unstoppable | Gold | 10 kills in one raid |
| Godlike | Gold | 20 kills in one raid |

Streaks also pay out. Each kill in a streak heals you and gives 5 seconds of Speed:

| Streak | Heal | Speed |
|---|---|---|
| Double kill | 4 HP | Speed I |
| Triple kill | 8 HP | Speed II |
| Quad kill and up | 12 HP | Speed III |

Enemy armor works like an Apex shield. It's worth 3 points per armor point: a full SWAT set (20 points) is 60, about 6 rifle hits (`enemyArmorHpPerPoint`). Once your hits use it up, their armor breaks and stops protecting them for the rest of the fight. TaCZ's own hit and kill sounds are muted, and its crosshair hit marker is hidden. Hit and kill sounds play at full volume, and every TaCZ gun sound (shots, reloads, enemy fire) is at half volume so hits are easy to pick out (`gunVolume` in `deadzone-common.toml`, 1 = full).

The flesh and headshot sounds are the Apex ones with a gore layer mixed in by `deadzone/tools/sfx/gore.ts` (`bun gore.ts`; `GORE_LEVEL` sets how loud the gore is). The plain Apex versions are backed up in `deadzone-fabric/sfx-pack-apex/installed-backup/`. The rest come from the Jomz Apex SFX pack (`deadzone-fabric/sfx-pack-apex/`), converted with `deadzone/tools/sfx/wav2ogg.ts`. Running `bun synth.ts` would bring back the old synthesized ones under different file names, so don't. The armor value per point is `ARMOR_HP_PER_POINT` in `HitFeedback.java`.

### Recoil and spread while moving

You have no movement penalty: walking, sprinting, sliding and jumping use the gun's normal recoil and your standing spread. Aiming, crouching and crawling still tighten spread. Soldiers and bandits are still punished for shooting on the move.

| Soldier or bandit state | Aim error | Bullet spread |
|---|---|---|
| Standing still or crouch-walking | normal | normal |
| Walking or sprinting | x2.2 | x2 |
| In the air | x3 | x3 |

`deadzone-common.toml`: `moveRecoilMultiplier`, `airRecoilMultiplier`, `moveSpreadMultiplier`, `airSpreadMultiplier` (soldiers and bandits only)

### Aim assist

While you aim or fire a gun, your view is eased toward the enemy closest to your crosshair. It never fires for you.

| What | Value |
|---|---|
| Picks up enemies | within 8 degrees of the crosshair and 64 blocks, in line of sight (`aimAssistAngle`) |
| Pull | strength 0.12, 2% of the old pull of 6 (`aimAssistStrength`, 0 = off) |
| Sideways | toward the middle of the body |
| Up and down | only if you're above or below the body, so headshots are left alone |
| Ignores | downed, invisible and passive mobs |
| Scopes | the 8 degrees covers more of the screen when zoomed |

Both settings are in `config/deadzone-common.toml`.

### Bullet drop

Your own bullets have no drop and no friction. Their speed is at least 1000 (`playerBulletSpeed` in `config/deadzone-common.toml`, default 1000) and they last at most 10 ticks. Explosive launchers are left as they were. The table below applies to enemy guns only.

| Type | Gravity | Min bullet speed |
|---|---|---|
| Pistol, SMG | 0.15 (drops fast) | 250 |
| Shotgun | 0.15 (drops fast) | 200 |
| Rifle | 0.10 | 500 |
| MG | 0.10 | 450 |
| DMR | 0.06 | 650 |
| Sniper | 0.04 (flattest) | 800 |

Rocket launchers are left as they were. To change these, edit `deadzone/tools/tune-guns.ts` and run it again.

### Health

Plain Minecraft health: 20 HP, no body parts, no crawling from hurt legs, and no downed state for you. Natural regen is vanilla's. Enchanted golden apples are the healing item.

Health and armor sit in a panel in the bottom-left corner. The big hp number and its bar go from white at full health to yellow at 60% and red at 30% or below. After a hit, a dark red trail on the bar shows what you just lost, then drains away. Armor is a bar of 10 segments, 2 armor points each. Food stays beside the hotbar.

### Armor

| Tier | Damage ignored from soldiers/bandits | Bonus HP |
|---|---|---|
| Leather | 3% per piece | 0 |
| Chain | 5% per piece | +0.5 heart |
| Iron | 6% per piece | +0.5 heart |
| Diamond | 8% per piece | +1 heart |
| Netherite | 10% per piece | +1 heart |

Modded armor uses the vanilla defense of its tier.

| Armor | Tier |
|---|---|
| SWAT | diamond |
| FBI helmet, FBI vest | iron |
| FBI trousers, shoes | chain |
| FBI jacket, sunglasses | leather |
| Immersive Armors: wither | netherite |
| Immersive Armors: heavy, divine | diamond |
| Immersive Armors: prismarine, steampunk | iron |
| Immersive Armors: bone, warrior | chain |
| Immersive Armors: robe, wooden, slime | leather |

Immersive Armors sets keep their own set bonuses on top of this (steampunk double jump and radar, divine blocks one hit a minute, and so on). Their defense is replaced by the tier's vanilla values. They can also be crafted from vanilla materials.

`deadzone-common.toml`: `ballisticResistancePerPiece`, `bonusHealthPerPiece`, `armorTierOverrides`

### Enemies

It's always day. The clock is stopped at noon when a world loads. The day count doesn't change any more, so patrol size stays where it was. Enemy spawning doesn't depend on light, so there are just as many enemies as before.

Enemies don't stand around. Without a target, each one keeps moving: 60% of the time it heads for the area around the nearest player within 128 blocks (somewhere within about 12 blocks of you, as if it heard the fight), and otherwise it roams 10-24 blocks. After each walk it stops for 1-4 seconds, then sets off again. Nobody hunts you at your base, and guards at ruins and military caches don't hunt either. They still have to actually spot you, so crouching and crawling work the same.

Enemies bunny hop. When chasing, they sprint and jump, which gives them the sprint-jump speed boost. They also hop while strafing in a fight. Higher ranks hop more: each tick on the ground, the chance to jump is 15% at Copper 1 and 55% at Netherite (about a third of that while strafing).

| What | Value |
|---|---|
| Patrol or raid | every 5 minutes |
| Patrol size | 2 on day 0, +1 per day, 8 max |
| Chance a patrol is bandits instead of army | 35% |
| Natural spawns stop at | 10 enemies within 64 blocks |
| Gunshots alert enemies within | 48 blocks. They hear roughly where the shot came from (off by about 1 block per 12 of distance) and go there. |
| Spots you from | 40 blocks, with a clear line of sight (glass, panes and iron bars don't block it; leaves and fences do), inside their 120° field of view. Behind them they only notice you if they hear you: within 14 blocks running, bunny hopping or landing, 6 walking, 2 standing still. Firing a gun gives you away from any side. |
| Memory | once they lose sight of you they go to where they last saw you, carried on the way you were heading for up to a second, and look around there. They don't track you through walls. After 8 seconds with no sight, tip-off or gunshot they give up. |
| Callouts | an enemy that sees you tells teammates within 32 blocks where you are, then again once a second while it can see you |
| Speed | about a sprinting player when chasing, a walking player when strafing |
| Cover | when hurt, reloading, low on ammo, under half health, or when you're shooting with your aim on them (hit or not), they may run to a spot within 6 blocks (10 when low) that hides them from you. They wait 1-2.5s, step back out to shoot for 1.2-2.5s, then duck back in. After 2-4 peeks they fight in the open again. Getting hit while peeking sends them straight back. Soldiers and higher ranks use cover more; shotgunners half as much. |
| Reloading | out of sight with the magazine half empty or less, they reload then, not mid-fight |
| Running away | under half health, just hit, with no cover nearby: they sprint away to break line of sight |
| Flanking | patrol members come at you from different angles (straight on, or about 35° or 63° to either side) and keep circling that way once they're shooting |
| Strafing | each strafe has a random direction and length instead of a fixed left-right rhythm. Speed varies, they drift a little in or out, and they sometimes stand still to shoot. Higher ranks mix in short quick strafes. Getting hit makes them change direction. |
| Preferred range | by gun: shotguns 3-9 blocks (and they sprint in from further out), SMGs and pistols 5-14, DMRs 16-28, snipers 22-34, MGs 10-24. Rifles: soldiers 10-22, bandits 6-16. |
| Opens fire at | soldiers 38 blocks, bandits 30 |
| Seeing you while you crouch | only inside their field of view (120° in front of them) with a clear line of sight |
| Seeing you while you crawl | never: they don't notice you, and anyone already after you loses you. Crawl is TaCZ's crawl key. |
| What gives you away anyway | firing a gun (3 seconds); starting an extraction (the whole countdown) |
| Skill | 0.7 (`enemySkill`; 1 = the old, harder tuning), times their rank multiplier (x0.6 at Copper 1 to x1.56 at Netherite, see "Ranks"). Reaction time, spread and pauses between bursts are divided by it. |
| Reaction time on first sight | soldiers 0.5s, bandits 0.85s, dead ahead. Up to twice that at the edge of their view. Half that if they lost sight of you less than 2s ago. |
| Aim | each shot shakes by about soldiers 2.5°, bandits 4°. On a fresh sighting their aim also starts up to 2.5x that off to one side and settles onto you over about a second. Getting hit throws it off again. x2.2 while moving and x3 in the air (see "Recoil and spread while moving"). |
| Pause between bursts | about 40% longer than before |
| Firing | long sprays under 12 blocks, bursts to 24, taps beyond that |
| Soldiers carry | any rifle, SMG, shotgun, DMR, sniper or machine gun from the installed gun packs, picked at random (no launchers) |
| Bandits carry | any pistol, SMG, shotgun or rifle from the installed gun packs |
| Soldiers wear | a full set, diamond or better: SWAT, heavy, vanilla diamond and divine are common, wither and vanilla netherite are rare (`soldierArmor`) |
| Bandits wear | mismatched diamond, heavy, divine and SWAT pieces (every slot filled, `banditArmor`, `banditArmorSlotChance`) |
| If no configured armor is installed | plain diamond |
| Health | 60 HP, three times a player (`enemyHealth`) |
| Sliding | while sprinting in a fight, or right after being hit, they sometimes drop into a slide of a few blocks. They lean back and their hitbox shrinks to 1 block tall. They can keep shooting. |
| Downed | at 0 HP a soldier or bandit goes down instead of dying: it drops flat, can't move or shoot, and has a fifth of its health left (12 HP, 60 for a boss) with no armor. Shoot it again to finish it; the finishing shot is the kill (headshot, medals, streak). Left alone it bleeds out after 20 seconds and you still get the kill, but never a headshot. See Hit feedback for the knock marker. `/kill` and the void kill outright (`downedSeconds`, 0 = off) |
| Hitbox for bullets | 1.0 wide and 1.9 tall standing (their body is 0.6 by 1.8), so near-misses on the edge count. Downed, 1.0 wide and 0.7 tall. The head zone is the same height as before, just wider. Their real size is unchanged, so they still fit through doors (`enemyHitboxGrow`, 0 = off) |
| Names | each one gets a random gamertag and a rank (like `xX_Viper_Xx Gold 2` or `[TTV] Goose Copper 3`), shown when you aim at them and in the kill feed and bounty messages |

### Loot

| What | Value |
|---|---|
| Enemy drops loot when killed | 100% (`lootDropChance`; soldiers roll the tier twice and keep the better one) |
| Enemy also drops an enchanted golden apple | 90% (`appleDropChance`), in the same loot box |
| Enemy drops each armor piece it wore | 5% |
| Loot box despawns after | 2 minutes (the timer resets when more loot joins the box) |
| Loot merges into a box within | 6 blocks |

You can play without mining or chopping anything. Everything gun, ammo, grapple and aircraft recipes need also turns up as loot: iron, gold, copper, gunpowder, redstone, lapis, coal, quartz, amethyst, diamonds, blaze rods, logs, planks, glass, leather, string, paper, glistering melon and red dye.

| Where | What's inside |
|---|---|
| Chests in Lost Cities buildings and rail dungeons | their usual loot, plus 1-2 tiered rolls and 2-4 material stacks |
| Ruined house chests | 3-5 tiered rolls, plus 1-3 material stacks |
| Military cache chests | 3-5 tiered rolls (rare or better is likely), plus 3-5 material stacks |
| Supply drop | one tiered roll (rolled twice, better one kept), 4-6 material stacks, and some ammo or food |

Supply drops:

| What | Value |
|---|---|
| How often | every 10 minutes (`supplyDropIntervalSeconds`, 0 = off) |
| Where | 48-96 blocks from you, on top of whatever is there (often a roof). The action bar gives distance and direction. None while you're in your base's safe zone. |
| How to find it | it parachutes down, glows in its tier color, and trails campfire smoke |
| Despawns after | 10 minutes (`supplyDropSeconds`) |

Settings are in `deadzone-common.toml`. What drops is in the mod's `supplies` loot table.

**Rarity.** Guns, attachments, ammo, enchanted golden apples, armor and knives have a rarity. Their name is coloured by it everywhere it shows (tooltips, the name above the hotbar, the kill feed), and the tooltip has a line under the name with the rarity and its rank out of 5, like "Epic (4/5)". Items you renamed, and shop icons, keep their own colour. Raw materials and blocks have no rarity.

| Rank | Rarity | Colour | Guns, attachments, ammo, apples | Armor | Knives and swords |
|---|---|---|---|---|---|
| 1/5 | Common | white | 5 ammo types, enchanted golden apples, food, cash | leather | wood, gold |
| 2/5 | Uncommon | green | 35 guns, 5 ammo types | chain | stone |
| 3/5 | Rare | blue | 43 guns, 75 attachments, 11 ammo types | iron | iron |
| 4/5 | Epic | purple | 59 guns, 121 attachments, 10 ammo types | diamond | diamond |
| 5/5 | Legendary | gold | 37 guns, 10 attachments, 12 ammo types | netherite | netherite |

A gun, attachment or ammo type's rarity is the lowest loot box tier it drops from, so it matches the gun rows in the shop. Armor follows its armor tier (see Armor).

### World and HUD

- Unlit places are fully dark without a light source (True Darkness). The clock stays at noon, so there's no night.
- FOV doesn't change with speed (Video Settings > FOV Effects is 0%).
- A compass bar sits at the top of the screen. Xaero's World Map is still installed, but the minimap is gone.
- Vehicles: Immersive Aircraft and Warfare Wings.
- Enemy health bars (TSLAT Entity Status) show over any enemy you're aiming at, and stay over enemies you've hurt within 64 blocks (`inWorldHUDActivationDistance` in `config/tslatentitystatus.json`). Health you just took off shows as a white segment behind the red. It holds for a second after your last hit, then drains.
- Damage numbers (TSLAT Entity Status) add up per enemy: each hit replaces the last number with the running total, which rises from the enemy. A second without a hit starts a new total. They rise straight up from the target at a steady speed and last 1 second. They're white while the target still has armor and red when you're hitting health (the hit that breaks armor shows red). They keep a fixed on-screen size past 10 blocks. `particleScale` in `config/tslatentitystatus.json` makes them bigger overall.
- Grappling hooks (Grappling Hook Mod: Restitched). Its settings are in `config/grapplemod.json`.
- Inventory sorting (Client Sort): sorts a chest or your inventory from a key (middle-click by default). Keys and sort order are in Mod Menu > Client Sort.
- Anvils have no level cap: "Too Expensive!" is gone, so any combine or repair goes through if you have the levels. Renaming alone still costs at most 39 levels.
- Every enchantment combines with every other: Sharpness + Smite + Bane of Arthropods, all four Protections, Mending + Infinity, Multishot + Piercing, Silk Touch + Fortune, Riptide + Loyalty or Channeling, Depth Strider + Frost Walker. Works at the anvil and the enchanting table. Which items can take an enchantment is unchanged.
- Searchable storage (Tom's Simple Storage): place an Inventory Connector touching your chests (chests touching each other chain together, or run Inventory Cable between them), then a Storage Terminal on the connector. The terminal shows everything in every connected chest as one list with a search bar. Add chests whenever you need more room. The Crafting Terminal adds a crafting grid that pulls from storage, and the Wireless Terminal opens it from anywhere nearby.
- Stacks: anything that normally stacks to 16 or 64 now stacks to 999 (`maxStackSize` in `deadzone-common.toml`, 0 = vanilla). This covers modded items too, including every TaCZ ammo type. Items that stack to 1 (guns, attachments, ammo boxes, armor, tools, potions) are unchanged. Stacc makes big stacks save correctly.

### Skills

Right-click the launch beacon to open the loadout screen. It has four columns: two for skills (21 to pick from, you take two), one for passives (15, you take one), and a column of presets. Hover anything for what it does and its tags. Press Deploy, three cards are dealt (see Cards below), then Deploy again starts the raid. Closing either screen cancels the drop. Your last pick stays selected, and it can't be changed during a raid. Everything is free.

Q uses the first skill and G the second (Options > Controls > Deadzone). Skills only work during a raid. Every skill has its own sound and particle effect, and a quiet tick plays when a cooldown finishes. The boxes above the ammo counter show each cooldown.

Every skill and passive number is in `config/deadzone-common.toml`: cooldowns are `cooldown_<skill>` (`cooldown_rewind`, `cooldown_hell_fire`, `cooldown_tank_it_bro` and so on, in seconds) and everything else is `ability_<name>` (`ability_mark_seconds`, `ability_madness_speed`, `ability_hellfire_damage` and so on). The comment above each key says what it does. Fractions are percentages, so 0.2 is 20%.

**Tags.** Each skill has one to three tags: mobility (moves you), info (shows you or hides you from enemies), sustain (keeps you alive), damage, control (messes with enemies).

**Marks.** Remark, Grudge, Contagion, Sonar Pulse and Snare share one mark. A marked enemy glows for 15s (`ability_mark_seconds`). Marks you put on yourself with Remark, or that Grudge, Sonar Pulse and Snare add, all count the same.

| Skill | Tags | Does | Cooldown |
|---|---|---|---|
| Rewind | mobility, sustain | jump back to where you were 4s ago, with the health you had then | 25s |
| Swap | mobility, control | trade places with the enemy under your crosshair (48 blocks), stunning them for 1.5s | 20s |
| Anchor | mobility | press once to mark a spot, again within 30s to snap back | 20s |
| Remark | info, damage | mark the enemy under your crosshair: +20% damage to it, 0.5 HP back per hit on it, and killing it gives +10% speed for 4s | 18s |
| Madness | mobility, sustain | 6s of +60% speed and higher jumps, with regeneration for the first 5s | 25s |
| Avoid | mobility | every kill stacks a charge, up to 5. Press to spend one: 1.5s of +40% speed during which enemies can't target or hurt you. No aiming and no cooldown. While it's on, the screen edges pulse pale blue and you leave a trail of blue flame and sparks, and spending a charge plays the Totem of Undying sound layered with a beacon swell, an enderman whoosh and an amethyst chime | none |
| Tank it bro | sustain | 8s of +20% armor and 1 HP/s regen, -15% speed only while you're firing | 22s |
| Hell fire | mobility, damage, control | launch high into the air. Landing blasts enemies within 5 blocks for 12 damage and stuns them for 2s | 35s |
| Charge | mobility, control | dash forward 8 blocks, stopping at walls. The first enemy hit is knocked back and staggered for 1s | 14s |
| Ghost Step | info | 4s with no footstep noise: enemies lose you and go to where you were. Firing ends it | 24s |
| Cloak | info | 4s where enemies can't see you but can still hear you. Firing ends it | 24s |
| Decoy | control | place a device at your aim (20 blocks) that fakes gunfire and footsteps for 6s. Enemies within 48 blocks go to look | 20s |
| Sonar Pulse | info | every enemy within 30 blocks glows through walls for 3s. With Remark equipped it also marks the closest | 20s |
| Panic Round | control | load one special round (waits 30s). The enemy it hits makes its allies within 10 blocks run for 3s | 26s |
| Bait | sustain, control | 3s of being loud and taking 40% less damage, and every enemy within 48 blocks that knows about you switches to you | 22s |
| Overclock | damage | your next magazine fires 40% faster, and you can't reload until it's empty | 20s |
| Barricade | sustain | a 3x2 wall of spruce planks in front of you for 8s. Enemies use it as cover too | 20s |
| Snare | control, info | place a trap at your aim (6 blocks). The first enemy over it is rooted for 2s and marked. Two traps out at once, each lasting up to 120s | 16s |
| Flashbang | control | place it at your aim (20 blocks): enemies within 6 blocks that can see it are blind for 3s | 22s |
| Grapple | mobility | pull yourself to the block you're aiming at, up to 25 blocks away | 12s |
| Execute | damage | your next shot on an enemy under 25% health kills it and gives back half this cooldown. Stays armed for 15s | 18s |

| Passive | Does |
|---|---|
| Vampire | each kill heals 4 HP |
| Ammo Drill | kills refill your current magazine to full |
| Tinker | skill cooldowns 10% shorter |
| Risk it | armor -30%, damage +30% |
| Grudge | the last enemy that hurt you is marked automatically |
| Contagion | killing a marked enemy passes the mark to the nearest enemy within 12 blocks |
| Kinetic | no fall damage. The fall becomes a shockwave where you land (5 blocks, 1.5 damage per block fallen, from 3 blocks up) |
| Momentum | up to +25% damage, the faster you're moving |
| Hunter's Patience | don't fire for 2s and your next shot does +100% damage |
| Second Wind | below 25% health, a kill resets the cooldown of whichever skill has the longer wait |
| Overwatch | +20% damage to enemies that haven't noticed you |
| Afterimage | after a mobility skill, a copy of you stays where you were for 2s and enemies shoot at it |
| Scavenger | kills drop 15 rounds for your gun and, half the time, an enchanted golden apple. They vanish after 10s |
| Adrenaline | getting hurt gives +20% speed for 2s, at most once every 5s |
| Last Stand | once per raid, a killing blow leaves you on 1 HP with 1s of invulnerability |

**Presets.** One click fills the loadout.

| Preset | Skills | Passive |
|---|---|---|
| Predator | Remark, Ghost Step | Contagion |
| Skydiver | Hell fire, Charge | Kinetic |
| Snowball | Madness, Avoid | Ammo Drill |
| Puppeteer | Decoy, Swap | Hunter's Patience |
| Brawler | Bait, Tank it bro | Second Wind |
| Glass Cannon | Overclock, Sonar Pulse | Risk it |
| Assassin | Cloak, Execute | Overwatch |
| Phantom | Grapple, Charge | Afterimage |
| Engineer | Barricade, Snare | Scavenger |
| Blackout | Flashbang, Ghost Step | Overwatch |

Extraction always takes the base time now (see Raids and extraction). Skills and passives only change what you do, not what drops.

### Cards

After you pick skills, three random passive cards are dealt for the raid on a three-reel vertical roulette. It's free, you can't pick or reroll, and they last until the raid ends. Close the screen and come back to the beacon and you keep the same hand. A hand never has the same card twice. Enemies roll cards too: every soldier and bandit has one and bosses have three, from the cards that work for them.

| Rarity (weight) | Cards |
|---|---|
| Common (55) | Padded vest +4 max HP, Sharp rounds +5% gun damage, Thick coat +2 armor, First aid kit 0.1 HP/s, Quick hands 7% shorter cooldowns, Packed light 10% faster extract |
| Uncommon (27) | Hard skin 5% less damage taken, Adrenaline +2 HP per kill, Big lungs +8 max HP, Hollow points +10% gun damage, Plate carrier +4 armor, Stim drip 0.2 HP/s |
| Rare (12) | Steady rhythm 15% shorter cooldowns, Known route 20% faster extract, Cold nerve 10% less damage taken, Bloodlust +4 HP per kill, Iron body +12 max HP |
| Epic (5) | Armor piercing +18% gun damage, Heavy plate +7 armor, Field surgeon 0.4 HP/s, Overclock 25% shorter cooldowns |
| Legendary (1) | Untouchable 20% less damage taken, Feast +8 HP per kill, Ghost 40% faster extract |

Cards of the same kind stack. Enemy cards are limited to max HP, armor, damage dealt, damage taken and regen, and you can't see them in game yet.

### Raids and extraction

Your bed is your base. You go out on raids and bring loot home. If you die, everything you carried stays where you fell and you wake up at your bed.

New worlds start with a base already built: a 33x33 deck at y=240 above spawn. You start there, and its bed is already your respawn point. It has a Launch Beacon at the south side, a Shop next to the bed, a starter chest with house-chest loot, an empty stash chest, a crafting table and corner lanterns. Along the north side is a storage wall: 49 barrels (17 wide, 3 high) tied together with Inventory Trim, with a Storage Terminal and a Crafting Terminal in front of it. Everything in the barrels is searchable from the terminals, and any chest or barrel you add touching the wall or the trim joins the network. Every 5 seconds while you are at base with no menu open, split stacks in the wall's barrels are merged back together. An invisible barrier wall, 3 blocks high, runs one block outside the deck edge so you can't fall off; leave by Launch Beacon. Worlds with the old 11x11 base get the deck, storage wall and barriers added around it the next time you join (nothing you placed is overwritten). Worlds older than the base still don't get one; craft a beacon yourself.

1. Use the base's **Launch Beacon**, or craft your own (glass on top, redstone, compass, redstone in the middle row, three iron ingots on the bottom) and place it within 48 blocks of your bed.
2. Right-click it. You drop from the sky 1,500-4,000 blocks from your bed, about 80 blocks up, and fall to the ground.
3. Each raid has 3 exits, 200-500 blocks from where you landed and spread out in different directions. They show as green markers on the compass bar with their distance, and each one has a green beacon beam into the sky that you can see from anywhere, plus a smoke column and a ring on the ground. A far exit's beam is drawn closer than it really is (at most 128 blocks) so it stays visible; it points the right way, and the compass has the real distance.
4. Stand inside the ring for 10 seconds to go home. You arrive fully healed, fire stops, and the armor you're wearing is repaired. Starting the countdown fires a flare that sends every soldier and bandit within 96 blocks after you. Leaving the ring cancels the countdown.

| What | Value |
|---|---|
| Drop distance from your bed | 1,500-4,000 blocks (`raidMinDistance`, `raidMaxDistance`) |
| Exits per raid | 3 (`exitCount`) |
| Exit distance from where you land | 200-500 blocks (`exitMinDistance`, `exitMaxDistance`) |
| Raid fee | $100 flat, taken when you deploy and never more than you have (`raidFee`). The same at $500 or $500,000. |
| Time to extract | 10 seconds (`extractSeconds`) |
| Exit ring size | 4 blocks across from the center. Any height counts, so you can extract from the street under a rooftop exit. |
| Enemies the flare alerts | within 96 blocks |
| Safe zone around your bed | 128 blocks: no patrols, no natural soldier or bandit spawns, no supply drops (`safeZoneRadius`) |
| Dying in a raid | the raid ends; your gear stays where you died |
| Quitting mid-raid | your exits are saved; the countdown restarts |

**Battle royale.** Every raid is a match of 100 players: you and 99 soldiers and bandits, and they are all after you (during a match they never fight each other). You land inside the zone, a red wall (the world border) that shrinks in phases, so you have to keep moving with it. Turn it off with `battleRoyale = false` to get the old open raids back.

| What | Value |
|---|---|
| Players per match | 100, you included (`zonePlayers`) |
| Starting zone | 600 blocks wide (`zoneStartSize`), centred 1,500-4,000 blocks from your bed. You land somewhere in the middle 60% of it. |
| Phases | 4 (`zonePhases`): the zone holds for 30 seconds (`zoneWaitSeconds`), then shrinks over 45 seconds (`zoneShrinkSeconds`). 600, 307, 157, 80, then a final circle of 40 blocks (`zoneEndSize`). About 5 minutes to the final circle. |
| Outside the zone | 0.2 damage per block past the edge (`zoneDamagePerBlock`), about twice a second, at least 1 each time. The screen goes red as you get close. |
| Enemies outside the zone | take 11x that damage (`enemyZoneDamageMultiplier`, 10 extra on top of the normal hit), ignore armor, and are never knocked down: the zone just kills them, so nobody survives in a cubby |
| Exits | 3. One is always inside the final circle; the others are anywhere in the starting zone and close once the zone passes over them. The compass shows the ones still open. |
| Enemies around you | a squad of 1-3 spawns 50-90 blocks away whenever fewer than 10 match enemies are within 96 blocks (`zoneNearbyEnemies`). Once the zone is smaller than that, they spawn anywhere inside it. |
| Enemies you never meet | the rest of the 100 are still in the match: each shrink kills about a third of the share of them caught by the zone, and fights you only see in the kill feed take out more (faster while the lobby is big). |
| Patrols and natural spawns | off during a match. Airdrop guards and the boss squad come out of the 100. |
| Enemy movement | soldiers and bandits stay ahead of the zone, heading for the next circle when they're near the edge |
| Endgame reveal | once 5 players are left, you included (`zoneRevealAt`), or the final circle starts closing, every enemy left glows through walls and comes straight for you, so nobody can hide in a building and stall the match. The rest of the pool keeps spawning in until it's empty. |
| Last one standing | you are sent back to base on the spot with the WINNER screen, the normal extraction pay and RR, plus $500 (`zoneWinBonus`) |
| HUD | players left, your kills this match and the zone timer under the compass (e.g. "23 alive   4 kills   Zone closing 1:12"). A blue marker points to the zone's centre when you're near the edge. |
| World map (M) | the zone is a red edge with everything outside it tinted red, and the circle it closes to next is a white outline. Hidden with the rest of the map UI. |

Airdrops that would land outside the zone come down toward its centre instead. Quitting mid-match saves the zone and the player count, and the match carries on when you load back in.

**Airdrops.** Every raid gets one airdrop, 1 to 2.5 minutes after you drop in. It parachutes down 60-110 blocks from you, with a gold beam into the sky and a gold marker on the compass, and the action bar says how far and which way. Loot is Epic or Legendary (the better of three rolls, never below Epic), plus a Rare roll, supply-drop materials and 2 enchanted golden apples. Four soldiers land with it, and every idle enemy within 96 blocks walks over. The beam goes away once anyone opens the crate. Turn off with `airdrops` in `deadzone-common.toml`.

**Bosses.** Half of raids (`bossChance`, 0.5) send a boss after you, 1.5 to 4 minutes in. He comes in from 40-50 blocks away with three soldiers. He's always Netherite rank (x1.56 skill), has 300 HP (5x a normal enemy), and a red boss bar shows his health while you're near him. The kill feed announces him when he arrives.

| Boss kill | Reward |
|---|---|
| Money | $500 (`bossBounty`) |
| RR | +40 on top of the normal kill RR (cut to 15% at Netherite like all RR) |
| Loot | his own Legendary box: one Legendary roll, two Epic rolls and 3 enchanted golden apples. His gun always drops. |

**Match summary.** When a raid ends, a full-screen result plays. EXTRACTED (green) or KILLED IN ACTION (red) slams in across a coloured band, with your time in the raid under it. Then your rank icon drops in with a flash. Then the RR you banked or lost counts up in big numbers, ticking as it goes, with a chime and a punch when it lands, while your tier bar fills from where you were to where you are now. Last, kills, headshots, longest kill, bosses and money earned come in along the bottom. It lasts 10 seconds and doesn't block your controls. If you ranked up, it waits for the rank up screen to finish.

### Money and the shop

Your money is a balance on the HUD, right of the compass. You can't lose it, not even by dying in a raid, and it follows you to every world: money, ranks and stats are saved in one profile (`config/deadzone/bank.dat` and `ranks.dat`), not inside the world.

| How you earn | Amount |
|---|---|
| Extracting from a raid | $50 + $0.05 per block you were from your bed: about $125 at 1,500 blocks, $250 at 4,000 (`extractPayBase`, `extractPayPerBlock`) |
| Killing a soldier | $25 (`soldierBounty`) |
| Killing a bandit | $15 (`banditBounty`) |
| Cash found in loot (city chests, ruins, supply drops, loot boxes) | $10 per bill, banked as soon as it's in your inventory |
| Selling to the shop | 40% of the shop's buy price |

The **Shop** block is on the starting base, next to the bed. In older worlds, craft one (gold ingot on top, iron + chest + iron in the middle row, three iron on the bottom) and place it within 128 blocks of your bed. It only works inside your safe zone.

- Click an item to buy it. Shift-click something in your own inventory to sell it.
- After dying in a raid, the ender chest in the bottom row rebuys everything you lost in one click, at full shop price. Guns come back without attachments or enchantments.
- The tabs along the bottom are Guns, Ammo and meds, Armor, Materials, Kits and builds, and Attachments. The attachments tab lists all 221, cheapest tier first, 45 to a page; the arrow next to the ender chest turns the page. Enchanted golden apples are under Ammo and meds. The gold ingot shows your balance.
- A kit is a whole loadout in one click. Hover it to see what's inside. Kits cost 10% less than buying the parts and can't be sold back as a kit (the parts sell normally). Add your own under `kits` in `shop.json`: a name, a price and a list of items, same format as the other tabs.
- Guns: every gun in the pack, cheapest tier first, 45 to a page. The arrow next to the ender chest turns the page.
- Builds: guns with attachments already fitted (scope or sight, muzzle, grip, extended magazine, whichever that gun takes), listed after the kits. Priced at the gun plus 90% of the attachments.

| Guns | Price | Sells for |
|---|---|---|
| Uncommon | $150 | $60 |
| Rare | $400 | $160 |
| Epic | $900 | $360 |
| Legendary | $2,000 | $800 |

| Other stock | Price |
|---|---|
| Ammo, 30 rounds (all 43 calibers the guns use) | $15 / $25 / $40 / $60, by the cheapest tier of gun that uses it |
| Enchanted golden apple | $80 |
| Armor, per piece | by tier: $60 leather (jacket, sunglasses, robe), $120 chain (trousers, shoes, bone, warrior), $250 iron (FBI helmet and vest, prismarine, steampunk), $500 diamond (SWAT, heavy, divine), $900 netherite (wither) |
| Materials | $10-$30 a stack; diamond $120, blaze rod $60, flashlight $40 |
| Storage (Materials tab) | Storage Terminal $150, Crafting Terminal $250, Inventory Connector $100, Inventory Cable x16 $40, Wireless Terminal $400 |
| AN-94 kit: AN-94 with a Knight QD silencer, 150 rounds of 5.56, SWAT helmet, vest, trousers and shoes | $2,550 |

Prices, stock and the sell rate are in `config/deadzone/shop.json`. It's created on first start, so edit it and restart.

### Faction and base

You run a faction from your base. You hire simulated players, pay each a wage every raid, and each one works a job. The faction has a power rating, ranked against the 20 clans, and the base can grow. Everything is managed at the Faction Desk at your base: right-click it to hire, level up, let go, expand the deck and build. It only works at your base, never during a raid. Everything you buy appears straight away.

| What | How it works |
|---|---|
| Recruits | 12 a week, with a name, clan, rank and job. The same list until the week turns over. |
| Hire cost | $400 per rank tier (rank tier 1 is Copper 1, 19 is Netherite): $400 for Copper 1, $3,600 for Gold 3 |
| Wage | charged every raid, when you deploy, next to the raid fee: $40 + $15 x rank tier x level |
| Level up | $300 x rank tier x current level, up to level 5 (6 with the Command center) |
| Loyalty | starts at 60. Paid: +5 a raid (100 at most). Can't pay them: -15 and they skip that raid's output. At 0 they quit. Wages never take more than you have. |
| Output | arrives when the raid ends, even if you died. Worth at most 60% of the wage at shop price (75% with the Workshop), so a worker always costs more than they make. |

| Job | Makes per raid |
|---|---|
| Ammo maker | ammo from the shop list |
| Quartermaster | rarer materials: diamond, blaze rod, gold, amethyst, quartz, lapis, glistering melon |
| Trader | nothing. Each raid they win or lose up to 25% of their wage, settled every raid when you deploy. It averages out to zero. |
| Guard | nothing yet. Adds power. |

**Power** is the sum of every worker's rank tier x level x loyalty, plus each building's power, plus 10 per deck tier. The desk shows it and your place against the 20 clans (their power grows through a 28 day season).

**Deck.** Each tier makes the base deck bigger and holds more workers. The deck grows the moment you buy it, under your feet, and the invisible fence moves out with it.

| Tier | Deck | Worker slots | Price |
|---|---|---|---|
| 0 | 33 x 33 | 3 | start |
| 1 | 49 x 49 | 6 | $25,000 |
| 2 | 65 x 65 | 10 | $100,000 |
| 3 | 97 x 97 | 16 | $400,000 |

**Buildings.** One of each, built on the deck as soon as you buy it. Each hired worker gets a station block on the deck for their job.

| Building | Needs | Price | Does |
|---|---|---|---|
| Barracks | tier 1 | $15,000 | 4 more worker slots |
| Workshop | tier 1 | $20,000 | ammo maker and quartermaster make 25% more |
| Watchtower | tier 1 | $20,000 | 20 power |
| Infirmary | tier 2 | $40,000 | 6 power |
| Armory | tier 2 | $30,000 | 4 power |
| Trophy hall | tier 2 | $50,000 | 12 power |
| Command center | tier 3 | $120,000 | one more level on every worker, 25 power |

Your faction is saved in `config/deadzone/faction.dat`.

**People on the base.** Everyone you hire stands on the deck at their station and wanders a few blocks around it, with their name and job over their head. Right-click one to see their job, level, loyalty and whether they're paid up. They can't be hurt. If you let someone go, they leave. Two more people live in market stalls near the beacon:

| Who | What they do |
|---|---|
| Trader (stall to the west) | Barters with materials, no money. 16 copper for 8 iron, 24 iron or 16 gold for 1 diamond, 32 gunpowder for 1 blaze rod, 3 diamonds for an enchanted golden apple, 12 diamonds for a netherite ingot. Unlimited uses. |
| Quest giver (board to the east) | Gives one quest at a time: three times a daily contract's target (30-75 kills, 15-36 headshots, 3-9 extractions, 6-15 kills from 60 m or more, or 3 bosses). The reward is shown when you take it: money at twice a contract's rate, or an Epic or Legendary gun with special abilities (gun enchantments, 1 at level 2 for Epic, 2 at level 3 for Legendary). Progress counts anywhere, in a raid or out. Talk to them again when it's done to collect and get a new one. |

**Structures.** The deck has a trader's stall and a quest board with plazas and roofs, a stone brick watchtower in each corner (hollow, 7 high, a ladder inside and a railed roof you can stand on), and six lamp posts along the middle. They are built once, so anything you break stays broken.

### Enchanting Anvil

The Enchanting Anvil at your base (right of the crafting table) never breaks. Put an item in the slot and every enchantment that fits it shows up on the right. Click one to add a level. Each level costs $100 times the level you are going to, so Protection I to IV is $100 + $200 + $300 + $400 (`enchantCost`, 0 = free). It goes up to each enchantment's normal max, and every enchantment combines with every other one. Curses and the grappling mod's Sliding enchantment are not offered. Craft another from an anvil and an enchanting table.

**Max all.** The button under the slot puts every enchantment that fits, at its max level, on everything you carry: the item in the slot, your whole inventory, your armor and your off hand. Guns get all five gun enchantments at max. It costs the same as clicking each level yourself, and the button shows the total before you press it. If you can't afford all of it, it adds what it can and tells you it ran out. Stacked items (more than one in a slot) are skipped.

Guns get their own enchantments:

| Gun enchantment | Max | Effect |
|---|---|---|
| Firepower | V | +8% damage per level |
| Marksman | III | +15% headshot damage per level |
| Lifesteal | III | heals you 5% of the damage you deal per level |
| Concussion | III | each hit has an 8% chance per level to stun: 1.5 seconds where they can't shoot and move slowly. Shotguns roll it per pellet. |
| Agility | III | +5% movement speed per level while you hold the gun. |

Stations at your base (shop, Launch Beacon, roulette, anvil, both terminals) show their name and what they do above them when you are within 8 blocks.

**App roulette.** A round starts every 20 seconds: 12 seconds to bet, then the strip spins. Other players drop their bets into the three columns while the timer runs. Type an amount (or use Clear, +10, +100, +1k, 1/2, x2, Max) and press a colour. You can bet on more than one colour in a round. The money only moves when the wheel spins, so closing the app before then costs nothing. Like buying, it's turned off while a world is open. The top bar shows the last 10 rolls.

| Bet | Numbers | Pays | Chance | House edge |
|---|---|---|---|---|
| Red | 1-7 | 2x | 7 in 15 | 6.7% |
| Black | 8-14 | 2x | 7 in 15 | 6.7% |
| Green | 0 | 14x | 1 in 15 | 6.7% |

### Roulette

The Roulette Table at your base (right of the shop) lets you bet money on red or black. Pick a bet with the chip buttons (+10, +100, +1K, +10K, half, double, All in, Clear), then hit Red or Black. A strip of numbers spins for about 4 seconds and slows onto the result, clicking as each number passes. A win pays 1:1 (bet $1,000, get $1,000 back on top). It's a European wheel: 18 red, 18 black and one green 0 that loses either bet, so the house edge is 2.7%. The table shows your last 17 results. Your balance on the HUD waits until the wheel stops.

It only works at your base (inside the safe zone) and never during a raid. Worlds with a base get one placed once; break it and it stays broken. Craft another with red wool, green wool and black wool over three planks.

### Ranks

Ranks climb through Minecraft materials: Copper, Iron, Gold, Redstone, Emerald and Diamond, three tiers each (Copper 1, Copper 2, Copper 3, Iron 1 ...), then Netherite. Every tier is 100 RR, so Netherite starts at 1,800 RR total. Netherite is the top: your RR there starts at 0 and has no cap, but it climbs slowly. In Netherite, every RR gain is 15% of normal (at least 1), and dying in a raid costs 15 RR on top of the usual 75% of that raid's RR. Losses never drop you below Netherite 0. About 12 RR a raid net, so 1,000+ Netherite RR is top 1.

Your rank icon, rank and RR in the current tier are shown left of the compass, with a bar for progress. At Netherite the badge gets a glowing border that drifts between red and purple. During a raid, the RR you earn is only pending (the green "+N rr" under the badge). Extract and you keep all of it plus an extraction bonus. Die and you keep 25% (`deathXpKept` in `deadzone-common.toml`). Kills outside a raid count straight away.

| Source | RR |
|---|---|
| Soldier kill | 10 |
| Bandit kill | 6 |
| Headshot kill | +4 |
| Enemy rank | +1 per 3 tiers of their rank (+6 for a Netherite) |
| Extracting | 20, plus 5 per 1,000 blocks from your bed |

Only gun kills on soldiers and bandits count. You rank up one tier at a time: when the bar fills, you move up one tier and keep at most 10 RR of whatever was left over. A huge raid can't skip a tier. Each rank-up pays $40 times the new tier's number: $40 for Copper 2, $280 for Gold 2, $720 for Netherite. Every rank-up also plays a rank up screen: the screen dims, the rank's material (copper ingot, iron ingot, gold ingot, redstone, emerald, diamond, netherite ingot) slams in with a flash, then the rank name and which of its 3 tiers you're on. It lasts 4.5 seconds and doesn't block your controls.

A typical raid (5 kills, a couple of headshots, extracting 2,000 blocks out) is about 90 RR below Netherite, so reaching Netherite takes at least 18 raids (one tier per extraction at most), usually 20 to 25. In Netherite the same raid is about 15 RR.


**Daily contracts.** You get 3 contracts a day, new every day at midnight (your computer's clock). They show in a box under the stats panel with your progress, and `/contracts` lists them with their rewards and when the next ones come. Finishing one pays money straight away. Its RR counts straight away outside a raid; finished during a raid, it joins your pending RR and only counts once you extract.

| Contract | Target | Pay | RR |
|---|---|---|---|
| Kill enemies | 10-25 | $150 per 10 | 30 |
| Headshot kills | 5-12 | $200 per 5 | 35 |
| Extract | 1-3 times | $250 each | 40 |
| Kills from 60 m or more | 2-5 | $250 per 2 | 40 |
| Triple kills | 1-2 | $300 each | 45 |
| Loot airdrops | 1-2 | $300 each | 45 |
| Kill a boss | 1 | $500 | 60 |

Contract RR is cut to 15% at Netherite like every other RR gain.

**Seasons.** Ranks reset each season. When a new season starts, your season's peak rank is saved to your history, your RR goes back to Copper 1 (0 RR) and any pending raid RR is dropped. Career stats (kills, raids, medals...) and your all-time top rank are kept. Finishing a season at Netherite earns a Netherite ingot. You get a chat message on your first join of the new season. Season 8 is the current season. Seasons 1 to 7 are over, and you finished every one of them at Netherite.

**Tab screen.** Hold Tab for your personal stats: the current season, three rank cards (current rank, this season's peak, top rank ever achieved), your Netherite ingots (one per season finished at Netherite, plus `bonusNetheriteIngots`), your Dead Zone Championship Tournament (DZCT) medals, each a totem of undying with its title (`tournamentMedals`), career stats (kills, K/D, headshot rate, deaths, longest kill, raids, extraction rate, bosses, medals, balance) and your last three seasons with the rank each one finished at.

**Clans.** There are 20 clans: Vexion [VXN], Nocturne [NOX], Ironclad [IRC], Hollow Point [HLP], Black Static [BLK], Ashfall [ASH], Redline [RDL], Polaris [PLR], Wraith Company [WRC], Low Orbit [LOW], Ninth Circle [NTH], Cold Front [CLD], Deadlock [DLK], Paper Tigers [PPR], Oxide [OXD], Sunder [SND], Grey Wolves [GRY], Kingsguard [KGD], Null Sector [NUL] and Night Shift [NSH]. About a third of enemies wear one of these tags in their name. `/clan join <name>` puts the tag in front of your name in the kill feed, on the leaderboard and on the Tab screen (it tab-completes). `/clan leave` takes it off. `/clan` shows your clan and the list. Your clan follows you to every world.

**Leaderboard.** `/lb` shows the season's top 20 ranked players. The other players are made up: the field starts low on day one (nobody is Netherite yet) and climbs over the season, with the top reaching Netherite 1,000+ after a few weeks. Players trade places over the hours. If your RR is high enough you appear in the list in aqua. Otherwise your estimated placement shows under it, out of 60,000.

Type `/stats` to see your rank, RR, peak rank, kills (with headshot rate), deaths and K/D, raids and how many you extracted from, your longest kill, bosses killed and your balance. Stats count from this update on; RR and rank carry over from before.

**Enemy ranks.** Every soldier and bandit has a rank too, shown after their name. It's matched to the nearest player's rank, from 4 tiers below to 3 above (soldiers one tier higher than bandits), so enemies get better as you climb. Rank scales their skill on top of `enemySkill`:

| Enemy rank | Skill multiplier |
|---|---|
| Copper 1 | x0.6 |
| Gold 2 | x0.97 |
| Redstone 1 | x1.08 |
| Diamond 2 | x1.45 |
| Netherite | x1.56 |

Skill shortens their reaction time and pauses between bursts and tightens their spread. With the default `enemySkill` of 0.7, a Copper 1 enemy plays at 0.42 and a Netherite at about 1.09, slightly above the original difficulty.

### Performance

| What | Setting |
|---|---|
| Render distance | 12 chunks (was 16). Every raid drops you into brand-new land, and generating it is what caused the stutters. |
| Simulation distance | 8 chunks (was 12) |
| Lost Cities sapling growth during generation | off (`forceSaplingGrowth` in `config/lostcities-server.toml`) |
| Dynamic lights | fast (`mode` in `config/lambdynlights.toml`). Fancy rebuilds chunks around every moving light. |
| Clouds, biome blend | off, 1 (Video Settings) |
| Shaders | none. Iris is in `mods-disabled/`, because with it loaded Sodium stops culling entities. Move it back to `mods/` to use a shader pack. |
| Entity render distance scaling | 2.5 (was 5.0) |
| Sodium render-ahead limit | 2 (was 3), in the instance settings |
| Exit beams | 400 blocks tall (was about 900) |
| HUD text | no longer rebuilt every frame |
| Optimization mods | Sodium, Lithium, FerriteCore, ModernFix, ImmediatelyFast, EntityCulling, More Culling, Noisium, Ksyxis, Clumps, C2ME (chunk generation on every CPU core; alpha), plus Starlight (faster lighting, which matters most when generating tall buildings), MemoryLeakFix and BadOptimizations |

### Cities (Lost Cities)

New worlds are covered in abandoned cities with tall buildings to grapple up. You don't have to pick anything on the Cities screen.

| What | Value |
|---|---|
| Profile new worlds use | `flat` (`config/lostcities/profiles/flat.json`, picked in `config/lostcities-server.toml`). Same towers as `towers`, but every street is at one height, so there are no hills between buildings (`cityLevel0Height` 384 puts every chunk on city level 0). |
| How much of the map is city | almost all of it (`cityChance` 0.2, `cityMaxRadius` 256) |
| Chunks inside a city with a building (the rest are streets and lots) | 60% (`buildingChance`) |
| Building height | 4 to 19 floors |
| Explosion damage, ruins, rubble | off |
| Worlds made before Lost Cities | no cities (pinned to the `off` profile; delete `saves/<world>/data/lostcities_data.dat` to allow them) |

Choosing a different profile on the Cities screen still works. Choosing "Disabled" doesn't: you get `towers` anyway.

---

## Patch history

### v2.53.1 (2026-12-12): Bigger shop, attachments and builds

**New**
- Avoid no longer needs aiming. Kills stack charges (up to 5) and pressing the key spends one. While it's on you get a pulsing screen edge and a particle trail.
- Builds: 120 guns with attachments already fitted, under Kits and builds.
- The shop has an Attachments tab with every attachment, priced by rarity. It has several pages; the arrow in the bottom row goes to the next one.

**Changes**
- The Guns tab lists every gun, 45 to a page, instead of 9 per tier rotating daily.
- Attachments are no longer app-only. The market app still lists them too.

### v2.53.0 (2026-12-12): Hitscan, wall running, aim assist cut, performance

**New**
- Wall running. In the air, next to a wall, you can run along it for up to 3 seconds. See "Wall running" under Movement in Current stats for the rules. Cost: it needs speed to start and it ends when you land, lose the wall or run out of time.

**Balance**
- Aim assist strength cut from 6 to 0.12, 2% of what it was. The code default also drops, from 1.2 to 0.12. The 8 degree pickup angle is unchanged.

**Changes**
- Your bullets are now hitscan-like: no drop and no friction. Bullet speed is raised to at least 1000 (`playerBulletSpeed`, default 1000), and a bullet lasts at most 10 ticks. Enemy bullets and explosive launchers are unchanged, so the bullet drop table now applies to enemy guns only.

**Performance**
- Entity render distance scaling from 5.0 to 2.5.
- Sodium render-ahead limit from 3 to 2.
- Exit beams are 400 blocks tall, down from about 900.
- HUD text is no longer rebuilt every frame.

**Removed**
- Unused sounds left over from the old skills.
- The old bait crate and the stash handback, which had no visible effect beyond the sounds.

**Known issues**
- Hitscan, wall running and the performance changes build fine but haven't been played yet.
- Wall run fall rate may be steeper than intended, because the movement engine applies its own gravity after it. The camera lean may also tilt away from the wall instead of toward it.
- A bullet that leaves loaded chunks (about 100 blocks per tick) stops.
- Aim down sights timing (0.15 to 0.35 seconds by gun class, sprint-to-aim 0.05) is written up in the gun tuning tool but not applied to the gun packs. There is no aim down sights change in game yet.
- No fps was measured. 200 fps is a target, not a result.

### v2.52.0 (2026-12-12): Ability rework

**New**
- 18 new skills, for 21 in total (was 15): Remark, Madness, Avoid, Tank it bro, Hell fire, Charge, Ghost Step, Cloak, Decoy, Sonar Pulse, Panic Round, Bait, Overclock, Barricade, Snare, Flashbang, Grapple and Execute. Rewind, Swap and Anchor stay.
- 14 new passives, for 15 in total (was 6): Ammo Drill, Tinker, Risk it, Grudge, Contagion, Kinetic, Momentum, Hunter's Patience, Second Wind, Overwatch, Afterimage, Scavenger (new, see below), Adrenaline and Last Stand. Vampire stays, but it's now a passive.
- Every skill has one to three tags: mobility, info, sustain, damage or control. They show in the tooltip.
- Marks. Remark, Grudge, Contagion, Sonar Pulse and Snare all mark enemies the same way: a glowing outline for 15 seconds.
- 10 presets (Predator, Skydiver, Snowball, Puppeteer, Brawler, Glass Cannon, Assassin, Phantom, Engineer, Blackout) fill the whole loadout in one click.
- The loadout screen is four columns now, with tooltips on every skill and passive.
- Every skill and passive number is in `config/deadzone-common.toml`, as `cooldown_*` and `ability_*` keys.

**Balance**
- Skill count: 15 to 21. Passive count: 6 to 15.
- Skill cooldowns now run from 12 to 35 seconds (was 15 to 45), and Avoid has none. Hell fire is the longest at 35 seconds, Grapple the shortest at 12.
- Scavenger changed meaning. It used to give enemy crates a second tier roll. Now kills drop 15 rounds for your gun and half the time an enchanted golden apple, gone after 10 seconds.
- Extraction always takes 10 seconds. Quick exit used to cut it to 6.
- Tinker takes 10% off skill cooldowns. Recharge took 20% off.

**Removed**
- Skills: Yank, Slam, Disguise, Turncoat, Hologram, False flare, Bait crate, Debt, Blood rounds, One bullet, Double or nothing, Send home.
- Passives: Thick skin, Light feet, Recharge, Quick exit, and the old Scavenger.

**Known issues**
- Nothing here has been played in game yet, only built. Expect rough edges.
- Skills and passives work on you only. Enemies don't use them, have no loadouts, and don't telegraph anything.
- Hell fire is a high launch plus a blast where you land. There is no elytra glide.
- Decoy, Flashbang and Snare go down at the spot you aim at. You don't throw anything.
- Tinker only shortens cooldowns. The +15% reload speed it was meant to have isn't in.
- Overclock hooks into the gun mod's firing code and is the least tested skill.
- Madness jumps use Jump Boost I, which is about 24% higher.
- Tank it bro heals 1 HP per second. The design said "+10% regen", which could be read other ways.
- Marks last 15 seconds, Execute stays armed for 15 seconds and Panic Round for 30. The design gave no numbers for these.
- Barricade is spruce planks, and bullets don't damage them.
- Ammo Drill refills to the gun's base magazine. Extended mags don't count.
- Remark's extra damage and healing only work while Remark is equipped, even on enemies marked by something else.

### v2.51.1 (2026-12-12): Plain HUD, no stats panel

**Changes**
- The hotbar, health panel, compass, money, rank badge and contracts are plain off-black with an off-white edge. The selected hotbar slot has a bright edge instead of orange.
- Inventories, chests and other containers are the vanilla grey again, not steel blue.

**Removed**
- The career stats panel on the left edge. Hold Tab for the same numbers. Daily contracts stay where they were.

### v2.51.0 (2026-12-11): Fantasy UI borders and bleep sounds

**New**
- Every menu, button, tab, slider, tooltip, HUD panel, hotbar slot, lobby window and the Tab card is now drawn from the Kenney Fantasy UI Borders tiles: a dark ornate panel with a steel-blue edge (orange for the selected slot, tab and Find raid). Buttons are one flat colour now instead of a glossy gradient. Bars and meters are still plain fills.
- Menus outside a world sit on a dark blue gradient instead of the carbon-fibre weave.
- Menu buttons and in-game cues use the Interface Bleeps sound pack: every menu click, the extraction countdown tick, the lobby "match found" chime, medals (gold gets the longer complete sound), daily contract completion and the card-draw tick.

**Removed**
- The K/D readout on the lobby's "My info" card. The Stats button and the Tab card still show it.
- The kill counter on the right edge of the screen, with its skull, big number, sparks and rising chime. Your kills still show in the kill feed and on the stats screen.

### v2.50.0 (2026-12-11): People and structures on the base

**New**
- Your hired workers now stand on the deck at their stations and walk around. Right-click one to see how they're doing.
- A trader on the base who barters materials for rarer ones (diamonds, blaze rods, enchanted golden apples, netherite ingots). No money involved.
- A quest giver on the base. Take a quest, finish it anywhere, hand it in for money or a rare gun with special abilities.
- Structures on the deck: a trader's stall, a quest board, four watchtowers you can climb, and lamp posts.

**Known issues**
- Untested in play. Existing worlds get the structures the next time you join. Anything already standing where a structure goes is built around, not removed.
- A quest is kept across sessions but can't be abandoned or rerolled.

### v2.49.1 (2026-12-11): Weaker aim assist, stronger shotguns, no bleeding

**Removed**
- Bleeding. Hits from soldiers and bandits no longer make you bleed, so there is no damage over time to bandage or wait out.

**Balance**
- Aim assist pull cut by 80%, from strength 6 to 1.2.
- Shotgun damage per pellet raised by 20%, from 60% to 72% of the gun pack's damage.
- Shotgun pellet spread tightened by 60%: from 30% tighter than the gun pack to 72% tighter.
- Holding, aiming or reloading a shotgun now makes you 20% faster. Other guns are unchanged.
- Shotgun reload time cut by 90% (all 14 shotguns, every shell and every start and finish of a reload). A 0.67s shell load is now about 0.07s. Pumping between shots is unchanged.

**Known issues**
- Untested in play. The shotgun speed bonus stacks with the Agility enchantment and kill streak Speed.
- Reload animations still play at their old length, so a reload may finish while the gun is still moving.

### v2.49.0 (2026-12-11): Health bar trail and summed damage

**New**
- The health you just took off an enemy shows as a white segment behind the red on their bar, holds for a second after your last hit, then drains away.

**Changes**
- Enemy health bars always show over whatever you're aiming at. Enemies you've hurt keep their bar out to 64 blocks (was 16).
- Damage numbers now add up. Each hit replaces the last number with the running total for that enemy, and a second without a hit starts a new total.

**Known issues**
- Untested in play. If the white segment sits wrong against the bar's ends or the numbers jump oddly, say so.

### v2.48.0 (2026-12-11): Flat cities

**Changes**
- New worlds use a flat city profile: the same tall buildings, but every street is at the same height, so there are no hills or ramps between them. Worlds you already made keep the profile they started with.

**Removed**
- The YUNG's structure mods (better dungeons, mineshafts, strongholds, desert and jungle temples, ocean monuments, witch huts) and their library. They didn't fit the theme. Vanilla versions of those structures generate instead.

**Known issues**
- Untested in play. Terrain around the edge of a city may still slope, and streets that were cut down from tall hills may sit in deep trenches.

### v2.47.0 (2026-12-11): Cards

**New**
- Cards. After you pick skills at the launch beacon, a three-reel roulette deals you three random passive cards for the raid: more health or armor, more gun damage, less damage taken, healing, shorter cooldowns, faster extraction. 24 cards across five rarities. Free, random, no rerolls.
- Soldiers and bandits roll cards too: one each, three for a boss.

**Balance**
- Lowered the raid fee from 5% of your balance (at least $50) to a flat $100.
- Raised the extra zone damage to enemies from 4x to 10x, and the zone no longer knocks enemies down first, so they die outside it instead of surviving on a second health bar.

**Changes**
- Standing up from a slide, and dropping into one, now eases the camera instead of snapping.
- Punchy! Moves, Punchy!, Entity Model Features and Entity Texture Features are removed. Punchy! Moves made third-person movement choppy and does not work with Not Enough Animations, which is back on. Third-person animation is the vanilla set plus Not Enough Animations again.

**Fixes**
- Shotgun reloads no longer cancel when you move forward. Sprint is always held here, and the gun pack cancelled the reload every time it tried to start a sprint. Other guns still cancel.

**Known issues**
- The slide camera easing is untested in play.

### v2.46.0 (2026-12-10): Controller support

**New**
- Added Controlify 2.0.4 (2.1.x crashes the game on startup with this pack). Plug in a controller and it is detected on its own; open Options > Controls > Controller settings to rebind buttons, set deadzones and turn on gyro or rumble.
- Controller menus work for the inventory, the faction desk and the roulette table.

**Fixes**
- Holding aim on a controller now keeps the gun aimed. Before, the pack cancelled any aim that did not come from the mouse.
- Aim assist now follows a controller's aim button.

**Known issues**
- Button layouts are not preset. Bind the skills and fire select yourself in the controller settings (suggested: left trigger aim, right trigger shoot, X reload, Y swap, LB/RB skills).

### v2.45.0 (2026-12-10): Faction desk

**New**
- The Faction Desk, a block beside the roulette table at your base. Right-click it to open a screen with a Roster, Recruits and Base tab. You can hire, level up, let go of workers, expand the deck and build, all in game. You can also craft more: a lectern over three planks.
- Everything you buy appears straight away: a new deck tier grows under you and stations and buildings are placed on the spot. Before, you had to load back into the world.
- Traders are settled every raid when you deploy, with the wages.

**Changes**
- The market app no longer has a Faction tab. The desk replaces it, and the workers you already hired are still there.

### v2.44.0 (2026-12-10): Smoother third-person animation

**New**
- Added Punchy! Moves and the Fluid & Foolish animation pack. Your character in third person now has new animations for walking, running (with a start and a stop), strafing, jumping, falling, diving, swimming, eating, attacking and mining, plus idle poses.
- Punchy! Moves has its own third-person camera settings and emotes, set in its own menu and under Controls.

**Known issues**
- Sliding still looks like it did, because the animation pack has no slide. That animation comes from the Slide! mod.
- Punchy! Moves is a beta, and its camera may fight Shoulder Surfing. If the camera misbehaves, turn off Punchy! Moves' camera in its settings.

### v2.43.0 (2026-12-10): Kill counter

**New**
- A kill counter on the right side of the screen during a raid. The number is drawn in Bebas Neue, a free font, and it pops and flashes orange on every kill with a few sparks.
- A chime plays on every kill, and it gets a little higher each time, up to your 20th kill.

### v2.42.0 (2026-12-10): Faction and bigger base

**New**
- Hire simulated players from the Faction tab of the market app. Each has a rank, a job and a wage that comes out of your balance every raid, next to the raid fee. Pay them and they make ammo or rare materials that arrive when the raid ends. Don't pay them and they lose loyalty, then quit.
- Workers always cost more than they make. They are a way to spend money and build power, not to earn it.
- Faction power, ranked against the 20 clans. It comes from your workers, your buildings and your deck size.
- The base deck can grow in three steps, from 33 x 33 up to 97 x 97, for $25,000, $100,000 and $400,000. A bigger deck holds more workers.
- Seven buildings for the deck: Barracks, Workshop, Watchtower, Infirmary, Armory, Trophy hall and Command center.
- Traders win or lose a little each raid, settled when you open the market app.

**Known issues**
- Rival clans don't attack the base yet, so guards, the Watchtower and the other power buildings only add to your ranking for now.
- The Infirmary, Armory and Trophy hall do nothing beyond power yet.
- A worker you let go leaves their station block on the deck. Break it yourself.

### v2.41.0 (2026-12-10): A market that reacts

**New**
- Bots trade guns on the market all day, and they follow price moves, so prices rise and fall with them.
- Your trades move prices: buying pushes a gun's price up about 3%, selling or pulling it from a case pushes it down about 3%, and the push fades over a day or two.
- Guns you buy on the Market tab can be sold back from the case history, at the market price minus the 15% fee, until the game delivers them.

**Changes**
- The first time you open the app after this update, it fills in a week of bot trading, so prices don't start flat.

**Known issues**
- Once a gun is delivered to your inventory it can't be sold on the market, only at the base shop for 40%.

### v2.40.0 (2026-12-10): Raid fee

**Balance**
- Every raid now costs money when you deploy: 5% of your balance, at least $50. $1,000 costs $50, $10,000 costs $500, $100,000 costs $5,000. The more you hold, the more each raid costs.
- You never pay more than you have, so being broke never stops you going out.
- The fee is not refunded if you extract or die.

### v2.39.0 (2026-12-10): Rebuy your last loadout

**New**
- The Shop has a "Rebuy last loadout" button (ender chest, bottom row) after you die in a raid. It buys back everything you lost that the shop sells (guns, ammo, armor, materials) in one click at full shop price. The price is on the button.
- Guns come back plain, without the attachments or enchantments they had. Anything the shop does not sell is not included.
- The offer lasts until you rebuy it or die in another raid carrying something the shop sells.

### v2.38.0 (2026-12-10): Reload and eating rings

**New**
- A ring around the crosshair fills while you reload a gun and while you eat or drink (enchanted golden apples, food, potions). It disappears the moment you are done. Reload rings are white and eating rings are green.
- The reload ring is rough on the first reload of each gun, and matches the real timing from the second one on.

### v2.37.1 (2026-12-10): Smaller hit markers

**Changes**
- Hit markers are smaller: the ticks are about 40% shorter and sit closer to the crosshair, so they cover less of what you are aiming at. Headshot markers are still bigger than normal ones.

### v2.37.0 (2026-12-10): Aim down sights in first person

**New**
- Aiming a gun switches the view to first person, and letting go returns you to the view you had. It only happens while holding a gun.

### v2.36.0 (2026-12-10): Third person by default

**New**
- The game now starts every world in over-the-shoulder third person (Shoulder Surfing Reloaded). Settings are in `config/shouldersurfing-client.toml`.
- V jumps straight to first person, and V again goes back to third person. F5 still cycles through all the views.

### v2.35.4 (2026-12-09): New kill and medal icons

**Changes**
- The kill emblem is now a skull icon, a cracked skull on a headshot, and a knocked-out face when you down someone. They were plain diamonds.
- Each of the 12 medals has its own icon instead of a borrowed Minecraft item.

### v2.35.3 (2026-12-09): The zone kills enemies faster

**Balance**
- Soldiers and bandits outside the zone take 5x the zone damage you do. An enemy 10 blocks past the wall now dies in about 3 seconds instead of about 15.

### v2.35.2 (2026-12-09): Faster bullets

**Balance**
- Raised bullet speed: pistols and SMGs from the gun's own speed to at least 250, shotguns to at least 200, rifles from 300 to 500, machine guns from 300 to 450, DMRs from 400 to 650 and snipers from 500 to 800. Bullets cross the same distance in less time, so there is less travel delay and less drop.
- Guns that were already faster keep their own speed.

### v2.35.1 (2026-12-09): Less repetitive sounds

**Audio**
- Jumping, landing, sliding, going fast, the cooldown tick, Vampire and Light feet now each have 3-4 different recordings, picked at random.
- Every movement, skill and passive sound also varies a little in pitch and volume each time, so repeating a move doesn't sound identical.

### v2.35.0 (2026-12-09): Real skill sounds, movement sounds

**Audio**
- The skill, passive and cooldown sounds are replaced with sounds from the 400 Sounds Pack. They were synthesized before.
- New quiet movement sounds: jumping, hard landings, starting a slide, and going fast.

### v2.34.0 (2026-12-09): Skill and passive sounds

**Audio**
- All 15 skills have their own sound now, replacing the borrowed Minecraft ones. Slam has a separate dive and landing sound, Anchor has one for placing and one for snapping back, and Double or nothing has different sounds for winning and losing.
- Each of the 6 passives plays a short cue when the raid starts. Vampire plays one on every heal, Scavenger when it upgrades a crate, and Quick exit when the extraction countdown starts.
- A quiet tick plays when a skill's cooldown finishes.

**New**
- Particle effects for every skill and passive: portals for Swap and Rewind, smoke for Disguise, red dust for Blood rounds, a ground ring of dust and sparks for Slam, a totem burst or smoke on Double or nothing, and so on.

### v2.33.0 (2026-12-01): Skills

**New**
- The launch beacon now opens a loadout screen: pick two of 15 skills and one of 6 passives, then Deploy. All free.
- Skills are on Q and G and work during raids. Cooldowns run from 15 to 45 seconds; Send home works once per raid.
- Skills: Rewind, Swap, Yank, Anchor, Slam, Disguise, Turncoat, Hologram, False flare, Bait crate, Debt, Blood rounds, One bullet, Double or nothing, Send home.
- Passives: Thick skin, Light feet, Vampire, Scavenger, Recharge, Quick exit.

**Changes**
- Punchy's sword inspect no longer has a key, so G is free for your second skill.

### v2.32.2 (2026-12-01): Faster on your feet

**Balance**
- Your ground speed is 20% higher. Air strafing is unchanged.

### v2.32.1 (2026-12-01): Steady camera

**Changes**
- View bobbing is off, so the camera no longer sways as you walk.

### v2.32.0 (2026-11-28): Run and gun

**Balance**
- Your recoil while moving goes from x2.2 to x1, and in the air from x3 to x1.
- Your bullet spread while moving goes from x2 to x1, and in the air from x3 to x1. Each gun's own wider spread while moving is gone too.
- Soldiers and bandits keep their movement penalties.

### v2.31.1 (2026-11-28): Sound crash guard

**Fixes**
- Added a guard against a mid-raid crash in the sound system. Sounds started from the wrong thread are now moved to the right one and logged.

### v2.31.0 (2026-11-28): Aim assist

**New**
- Aim assist: aiming or firing a gun eases your view toward the nearest visible enemy within 8 degrees of your crosshair.

### v2.30.3 (2026-11-28): Startup crash fix

**Fixes**
- Fixed the game crashing on startup in versions 2.29.1 to 2.30.2.

### v2.30.2 (2026-11-28): Armor damage colour

**Changes**
- Damage numbers are white on a target with armor and red once it's gone. They were always red.

### v2.30.1 (2026-11-28): Tidy damage numbers

**Changes**
- Damage numbers rise in a straight vertical line instead of popping off in random directions and falling.
- Damage numbers now last 1 second, down from 3.

### v2.30.0 (2026-11-28): No griefing

**Changes**
- Explosions no longer break blocks or start fires. They still damage and push.
- Fire no longer spreads or burns blocks, and bullets no longer set blocks alight.

### v2.29.1 (2026-11-28): Snappier movement

**Balance**
- Ground acceleration raised from 0.1 to 0.16, so you reach full speed sooner. Top speed is the same.
- Ground friction raised from 0.35 to 0.5, so you stop and turn with less sliding. Jumping the moment you land still skips it.

**Removed**
- Getting hit no longer stops your momentum or knocks you back. Explosions still push you.

### v2.29.0 (2026-11-28): Plain health, enchanted golden apples

**Changes**
- Enemies, loot crates, airdrops and bosses now give enchanted golden apples where they gave medkits and plasters. Drop chances and counts are the same.
- The shop sells an enchanted golden apple for $80, replacing 2 plasters for $20 and a medkit for $80.
- Health is vanilla Minecraft's again, including natural regen, which replaces the old half heart every 4 seconds.

**Removed**
- Body Health System: body part health, crawling from hurt legs, slowdown from hurt feet, being downed, and the G give up key. Medkits and plasters you were carrying or storing are gone.

### v2.28.1 (2026-11-28): Endless slides, breakable glass

**Balance**
- Removed slide fatigue. Repeated slides stay at full strength, with the rested boost, instead of weakening down to about a quarter.

**Fixes**
- Bullets now actually break glass and glass panes. The list of breakable blocks was never loaded when the game started.

### v2.28.0 (2026-11-27): Tougher enemies

**New**
- Soldiers and bandits slide: low, fast slides while sprinting in a fight or after taking a hit.

**Balance**
- Increased enemy health from 30 to 60, and boss health from 150 to 300.
- Doubled enemy armor: a full set now takes 60 damage to break, up from 30.
- Increased the chance each bandit armor slot is filled from 60% to 100%.

**Removed**
- Fall damage, for everyone.
- Gliding. Raids now drop you straight down.

### v2.27.1 (2026-11-27): No Sliding enchantment

**Removed**
- The Sliding enchantment from the Enchanting Anvil, including Max all.

### v2.27.0 (2026-11-27): New slide

**New**
- Added the Slide! mod: animated slides on left Ctrl with a boost when rested, slide jumps, knockback and 1 block gaps.

**Changes**
- Repeated slides now tire you out. A slide goes the direction it started in.
- Shooting while sliding on the ground still has no movement recoil or spread.

**Removed**
- The old 0.75 second slide.

### v2.26.1 (2026-11-27): Off hand key

**Changes**
- F swaps to the off hand again.

### v2.26.0 (2026-11-27): Auto sprint

**New**
- Moving forward now sprints automatically. Sliding stops the sprint until the slide ends.

### v2.25.1 (2026-11-27): Fewer keybinds

**Changes**
- Unbound 30 controls, leaving movement, slide, mouse, reload, inventory, hotbar, map, give up, commands, the Tab stats screen, crawl, gun attachments, camera view and fullscreen. Chat, drop, fire mode, melee, scope zoom and inventory sorting have no key now.

### v2.25.0 (2026-11-27): Slide

**New**
- Slide on left Ctrl: keep your full speed in a low stance for up to 0.75 seconds. Jump out of it to carry the speed, or hold the key mid-air to slide as you land.
- Shooting while sliding on the ground has no movement recoil or spread.

**Changes**
- Sprint is no longer bound to a key.

### v2.24.2 (2026-11-25): Knockdown whip

**Audio**
- Downing an enemy now plays the Apex knockdown whip instead of a low-pitched kill confirm.
- Kills play the same whip on top of the kill sound.

### v2.24.1 (2026-11-25): No more raid freezes

**Performance**
- Fixed the game freezing for 2-8 seconds during battle royale matches and right after loading into one. Enemies heading for the zone picked spots in land that hadn't loaded yet, and the game stopped to build that land on the spot. They now head for the zone 32 blocks at a time, and never path into unloaded land.

### v2.24.0 (2026-11-25): Match kill count

**New**
- The battle royale HUD under the compass now shows your kills this match, between players left and the zone timer. It updates the moment a kill lands and resets each match. Finishing off a downed enemy counts; knocking one down doesn't.

### v2.23.1 (2026-11-25): Guns break glass

**Fixes**
- Bullets now break glass blocks, stained and tinted glass, and glass panes. Glass breaking was switched on but never worked, because the list of breakable blocks pointed at block groups this version of the game doesn't have.

### v2.23.0 (2026-11-25): Enemies that can't see through walls

**New**
- Enemies remember where they last saw you instead of knowing where you are. Break line of sight and they go to that spot, check the direction you were heading, and look around. After 8 seconds without finding you they give up.
- Callouts: an enemy that sees you tells its teammates within 32 blocks where you are.
- Suppression: shooting at an enemy with your aim on it can send it to cover even if you miss.
- Guns change how enemies fight. Shotgunners sprint in and stay close, snipers and DMRs hang back, SMGs and pistols fight at mid-short range.
- Enemies reload when they're out of sight and half empty, not in the middle of a fight.

**Changes**
- Enemies only spot you inside their 120° field of view. Behind them they notice you only if they hear you: running, bunny hopping and landing are loud, walking is quiet, standing still is near silent. Gunshots still give you away from any side.
- Gunshots now tell enemies roughly where you are, less precisely the further away they are, instead of leading them straight to you.
- Reaction time is up to twice as long when you appear at the edge of their view, and half as long when they lost you a moment ago.
- Enemy aim on a fresh sighting starts off to one side and settles onto you, instead of random spread that tightens after a second. Hitting an enemy throws its aim off.

**Balance**
- Enemies now remember you for 8 seconds out of sight, up from 3. They no longer follow your exact position during that time.

**Fixes**
- Enemies no longer treat glass, glass panes or iron bars as cover, and they can see you through windows. Bullets break glass, so it was never real cover.

### v2.22.0 (2026-11-25): Smarter enemies

**New**
- Soldiers and bandits use cover. When they're hurt, reloading or low, they run behind a nearby wall, tree or hill that blocks your view. Then they peek out, shoot a burst and duck back in. Hitting them while they peek sends them back behind cover.
- Badly hurt enemies with nothing to hide behind run away to break line of sight.
- Patrols flank. Members spread out to come at you from different angles instead of all from one side, and keep circling that way during the fight.

**Changes**
- Enemy strafing is harder to read. Instead of a steady left-right swing, they strafe in random directions for random lengths at varying speed. They also stop briefly to plant and shoot, and change direction when you hit them.
- Higher ranks use cover more and mix in more short, quick strafes.

### v2.21.0 (2026-11-25): Hit markers

**New**
- Hit markers: every hit flashes four ticks around your crosshair, white on flesh, blue on armor and red on a headshot. They spread a little during a spray. They replace TaCZ's plain white marker.
- Downing an enemy has its own confirmation: an orange marker, a low confirm sound and a hollow "knocked" emblem, so you know to finish them.

**Balance**
- Increased soldier and bandit hitboxes for bullets from 0.6 to 1.0 wide and from 1.8 to 1.9 tall. Downed enemies go from 0.6 to 1.0 wide. Their real size doesn't change.

**Removed**
- The "Knocked" text on the action bar, replaced by the knock marker.

### v2.20.0 (2026-11-25): Knocked down

**New**
- Soldiers and bandits get downed before they die. At 0 HP they drop to the ground, stop moving and shooting, and have a fifth of their health left with no armor. Finish them with another shot, or they bleed out after 20 seconds.
- The finishing shot counts as the kill, so headshot RR, medals and streaks come from it. A bleed-out still pays the bounty, RR and loot to whoever downed them, but never counts as a headshot.

### v2.19.0 (2026-11-25): Zone on the map

**New**
- The world map shows the battle royale zone: a red edge, a red tint over everything outside it, and a white outline for the next circle, so you can plan your route before it closes.

### v2.18.0 (2026-11-24): Max all

**New**
- Max all button on the Enchanting Anvil: one click puts every enchantment that fits, at max level, on every item you carry, guns included. Same price as doing it level by level; the button shows the total first, and it stops when your money runs out.

### v2.17.0 (2026-11-24): Season 8

**New**
- Season 8 has started. Seasons 1 to 7 are in your history, every one finished at Netherite, for 7 Netherite ingots. Your current rank and RR carry into Season 8.

**Balance**
- Reduced explosion damage on every weapon to 30%, capped at 18: RPG-7 from 120 to 18, M79 from 64 to 18, M320 from 50 to 15, and the wonder weapons from 50-130 to 15-18.
- Reduced explosion radius by 30%: M79 and M320 from 6 to 4.2, RPG-7 from 3 to 2.1.
- The HE ammo attachment's explosions are cut the same way, split across pellets on shotguns so one shell can't wipe a squad.

### v2.16.2 (2026-11-24): Bigger, faster matches

**Balance**
- Increased players per match from 40 to 100.
- Shortened the zone's hold from 60 to 30 seconds and its shrink from 75 to 45 seconds, so the final circle comes in about 5 minutes instead of 9.
- Increased match enemies around you before new squads stop spawning from 6 to 10.
- Reduced how many off-screen players a shrink kills from about half to about a third of those caught in it.

**Changes**
- During a match, soldiers and bandits no longer fight each other. Every one of them is after you.
- Winning shows a gold WINNER screen, "last one standing", and the win bonus is part of the payout on it.

**Fixes**
- Winning, extracting or dying in a match no longer leaves you at the middle of the zone. You're sent back to base.

### v2.16.1 (2026-11-24): No hiding in the endgame

**Fixes**
- Matches could stall on an enemy stuck inside a building. Now, once 5 players are left or the final circle starts closing, every enemy still alive glows through walls and hunts you down.

### v2.16.0 (2026-11-24): Battle royale

**New**
- Raids are now 40-player battle royale matches. You land inside a zone that shrinks in four phases, from 600 blocks wide to a final circle of 40, over about 9 minutes. Being outside it hurts more the further out you are.
- The other 39 players are soldiers and bandits. A few at a time spawn around you so the game doesn't lag, and the rest fight it out off-screen: the kill feed shows who's eliminated and how many die to the zone.
- The players left and the zone timer show under the compass, with a marker to the zone's centre when you're near the edge.
- Last one standing wins: you're extracted on the spot with a $500 bonus.
- Exits close when the zone passes over them. One always sits in the final circle, so extracting early still works.

**Changes**
- Patrols and natural enemy spawns are off during a match. Airdrop guards and the boss squad count toward the 40.
- Soldiers and bandits move with the zone instead of wandering out of it.
- Airdrops that would land outside the zone come down toward its centre.

### v2.15.0 (2026-11-24): Stand and shoot

**New**
- Moving spread: bullets spread 2x wider while walking or sprinting and 3x wider in the air, on top of each gun's own spread. Crouch-walking and standing still are unaffected. This applies to soldiers and bandits too.

**Balance**
- Increased recoil while walking from 1.6x to 2.2x, and in the air from 2.2x to 3x.
- Soldiers and bandits now aim 2.2x worse while moving and 3x worse in the air, up from no penalty. They strafe in fights, so they hit you less often while moving. Standing still to shoot is the way to win a duel.

### v2.14.0 (2026-11-24): Full TaCZ market

**New**
- The market app now sells every TaCZ attachment, all 221 of them, priced by rarity: $60 to $500. Filter them by rarity in the Attachments list.
- TaCZ gear in the market app: Gun Smith Table, Elitebench, Ammo Assembly Table, Attachment Table, ammo boxes, ammo storage, display case, pegboards, targets and the statue, $40 to $600.
- Two ammo types no installed gun uses (6.8x51 Fury, 7.62x25) are on the market at $25 for 30.
- The base shop buys attachments and TaCZ gear back at the usual 40%.

### v2.13.0 (2026-11-24): Rarity

**New**
- Rarity on guns, attachments, ammo, meds, armor and knives: Common, Uncommon, Rare, Epic and Legendary. Names are coloured white, green, blue, purple or gold to match, and the tooltip shows the rarity and its rank, like "Legendary (5/5)".
- A gun's rarity is the loot box tier it drops from, the same as its row in the shop. Armor goes from Common (leather) to Legendary (netherite), and knives from Common (wood) to Legendary (netherite).

### v2.12.1 (2026-11-24): Dagger names

**Fixes**
- Daggers now show their names (Wooden Dagger to Netherite Dagger) instead of their item ids. The dagger mod only came with Chinese names.

### v2.12.0 (2026-11-24): Tournament medals

**New**
- Knife slot: hotbar slot 3 (key 3) holds a knife that you can't drop. Picked-up knives go into it on their own.
- Added Lankreren's Daggers: wood, stone, iron, gold and diamond daggers (one material on top of a stick), which attack faster than swords. They go in the knife slot. Daggers in your bag can still be thrown with right-click; the one in the knife slot can't.
- Tournament medals on the Tab screen, the lobby's Stats screen and `/stats`: Dead Zone Championship Tournament titles, each shown with a totem of undying. Yours are DZCT Champion (2021) and DZCT Masters (2022).

**Changes**
- Your Netherite ingot count is now 7, and every season you finish at Netherite still adds one more.

**Audio**
- Flesh hits and headshots keep their Apex sounds and now have a juicy, gory layer under them: a wet squelch, a meaty thump and a splatter of droplets. Headshots add a bone crunch. Armor, armor break and kill sounds are unchanged.

### v2.11.2 (2026-11-24): No more weight, more FPS

**Performance**
- Added C2ME: new chunks generate on all CPU cores, so less stutter when exploring. It's an alpha; back up your world first.
- Turned off Iris. No shader packs were installed, and it switched off culling for NPCs, loot boxes and bullets. Put it back if you want shaders.
- Dynamic lights changed from fancy to fast.
- Clouds turned off, and biome blend lowered from 2 to 1.

**Removed**
- Weight is gone for good: armor, spare guns and a full inventory never slow you down. It was already off by default; the setting no longer exists. The Agility gun enchantment works the same as before.

### v2.11.1 (2026-11-22): Roulette feel

**Changes**
- The wheel spins for 6 seconds instead of 5, blurred at full speed, lands off-centre and snaps onto the number.
- Wins pop up over the wheel with a jingle and coins, and your balance counts up. Green or a 4x-and-up win gets a bigger pop, a longer fanfare and a flashing border. Losses show what you lost.
- Countdown beeps for the last 3 seconds, a chip sound when you bet, and the landing number pulses.
- Win streaks of 2 or more are shown, and the market chat reacts to greens and your big wins.
- Betting time cut from 14 to 12 seconds, so the result stays on screen before the next round.

**Fixes**
- The last-rolls bar repeated the same numbers far too often.

### v2.11.0 (2026-11-22): App roulette

**New**
- Roulette tab in the market app: bet on red (1-7, pays 2x), black (8-14, pays 2x) or green (0, pays 14x) on a 15-number wheel. A round runs every 20 seconds, and other players bet alongside you. The house edge is 6.7%.

### v2.10.0 (2026-11-22): Gun market

**New**
- Gun market in the market app: every gun has a live price that moves over time, with a price graph, sales volume, listings and 24h change.
- Market overview: a market index graph, news and the day's biggest movers.
- Case updates every 9 days: a tier either floods (prices crash, then recover) or gets pulled from cases (prices climb).
- Sell a case drop on the market for its current price minus a 15% fee.

**Changes**
- Guns bought in the app now cost their market price instead of the fixed shop price. The in-game shop still uses the fixed prices.
- The market chat quotes market prices and talks about the latest update.

### v2.9.0 (2026-11-22): Case history

**New**
- Case history in the market app: every case you've opened, what dropped and whether it's been delivered.
- Trash a case drop you don't want for 20% of the case price back ($60 Field, $180 Spec ops), as long as it hasn't been delivered yet.

### v2.8.0 (2026-11-22): Market app

**New**
- Market app: a separate window for buying from the shop, opening cases and checking your stats, with a market chat full of traders. Search "Dead Zone Market" in the Start menu to open it.
- Cases: Field case ($300) and Spec ops case ($900), each rolls one gun from the shop list. The odds are listed in the app.
- Market deliveries: what you buy or unbox in the app shows up in your inventory the next time you load into a world.

### v2.7.1 (2026-11-22): Raid fixes

**Fixes**
- Finishing a contract mid-raid no longer ranks you up on the spot. Its RR is now pending like kill RR: extract to keep it, die and you keep 25%.
- Fixed a crash mid-raid when a bullet hit after the enemy who fired it had already died or despawned.

### v2.7.0 (2026-11-22): Deploy from base

**Changes**
- Find raid now takes you to your base instead of straight into a raid. The Launch Beacon is the way to start a raid again.
- The in-game HUD, hotbar and inventories now match the lobby's steel look.

**Fixes**
- Fixed the game crashing when Find raid finished matchmaking and loaded your world.
- Fixed the lobby showing through the matchmaking window.

### v2.6.0 (2026-11-22): Lobby

**New**
- The game now starts in a lobby instead of the title screen, styled like a 2009 online shooter client. It shows your info card, how many players are online, a channel list, your friends list, a notice ticker and a lobby chat of other players' raids.
- Find raid: matchmakes for a few seconds, then loads your latest world and drops you straight into a raid. No walk to the Launch Beacon needed.
- Go to base: loads your latest world without starting a raid.
- Stats: opens your full career card from the lobby, the same one as holding Tab in game.
- Every Minecraft menu now matches the lobby: glossy steel buttons, carbon-fibre backgrounds, dark list panels, steel tabs and tooltips. World creation included.

**Removed**
- The Minecraft title screen. Worlds, Settings and Quit are on the lobby. Mod Menu is still in the pause menu.

### v2.5.0 (2026-11-21): More gun enchantments

**New**
- Concussion (gun, up to III): each hit has an 8% chance per level to stun the target for 1.5 seconds. Stunned enemies stop shooting and move slowly.
- Agility (gun, up to III): +5% movement speed per level while you hold the gun.

**Changes**
- Renamed the gun enchantment Power to Firepower so it isn't confused with the bow enchantment. Guns keep their levels.

### v2.4.0 (2026-11-21): Enchanting Anvil

**New**
- Enchanting Anvil: placed at your base next to the crafting table. It never breaks. Put in armor, a tool, a weapon or a gun, then click an enchantment to add a level. Costs $100 times the level you are going to.
- Gun enchantments: Firepower (up to +40% damage), Marksman (up to +45% headshot damage) and Lifesteal (heal up to 15% of the damage you deal). They show in the gun's tooltip.
- Station labels: the shop, Launch Beacon, roulette table, anvil and storage terminals show their name and a short hint above them when you are close.

### v2.3.0 (2026-11-21): Enemy loadouts

**Changes**
- Enemies now carry any gun from the installed packs instead of 9 fixed ones. Soldiers draw from about 135 rifles, SMGs, shotguns, DMRs, snipers and machine guns, and bandits from about 130 pistols, SMGs, shotguns and rifles. Launchers are left out.
- Enemy armor starts at diamond. Soldiers changed from SWAT, FBI and heavy sets to SWAT, heavy, vanilla diamond and divine sets, with the occasional wither or vanilla netherite set. Bandits changed from FBI, wooden, bone, warrior and heavy scraps to mismatched diamond, heavy, divine and SWAT pieces.
- Enemies who used to fall back to dyed leather now wear diamond.

**Balance**
- Enemies are tougher. Every full set is now worth 30 shield, about 3 rifle hits. Soldiers in FBI sets used to have 22, and bandits wore leather and chain tier scraps; bandits now wear diamond tier pieces.

### v2.2.1 (2026-11-21): Storage wall stacking

**Fixes**
- Fixed items put in through the Storage Terminal not stacking. They went into the first barrel with a free slot, so one item ended up spread over many partial stacks and the wall filled up early. While you are at base with no menu open, the storage wall now merges matching stacks every 5 seconds. Chests and barrels you added yourself are not merged.

### v2.2.0 (2026-11-21): Always day, hunting enemies

**Changes**
- It's always day. Time is locked at noon.
- Enemies without a target now move around. Most head for your area from up to 128 blocks away; the rest roam. Base and cache guards are excluded.
- Enemies now bunny hop: they sprint-jump when chasing and hop while strafing. Higher ranks hop more, from 15% to 55% chance per grounded tick.

### v2.1.0 (2026-11-21): Clans and leaderboard

**New**
- Clans: 20 named clans. Enemies wear their tags instead of a generic [Clan]. Join one with `/clan join <name>` to show its tag in front of your name; leave with `/clan leave`.
- Leaderboard: `/lb` shows the season's top 20, which shifts over time, plus your placement.

**Changes**
- Enemy names no longer use real esports team tags.

### v2.0.0 (2026-11-21): Season 2

**New**
- Season 2 has started. Every rank was reset to Copper 1. Season 1 peaks are saved, and finishing Season 1 at Netherite earned a Netherite ingot.
- Hold Tab to open your personal stats screen: current rank, season peak, top rank achieved, Netherite ingots, career stats and past seasons.
- `/stats` now shows your top rank, the season, and your Netherite ingot count.

**Changes**
- Career stats, money, medals and contracts carry over between seasons. Only RR resets.

### v1.33.1 (2026-11-21): One tier at a time

**Balance**
- You can no longer rank up more than one tier at once. When your bar fills you go up one tier, and leftover RR carried into the new tier is capped at 10, however much you earned. Reaching Netherite now takes at least 18 raids.

### v1.33.0 (2026-11-21): Kill medals

**New**
- Kill medals: 12 medals for special kills, such as Longshot, Point blank, Ambush, Revenge, Close call, Mid-air, Sky kill, Boss slayer, and raid sprees at 5, 10 and 20 kills. Each pops up under the kill emblem and pays $10, $25 or $75 by tier.
- `/stats` shows how many medals you've earned.

### v1.32.0 (2026-11-21): Roulette

**New**
- A Roulette Table appears next to the shop at your base. Bet any amount of your balance on red or black. The wheel spins and a win pays 1:1. Green 0 loses both bets. Base only, never during a raid. Crafted from red, green and black wool over three planks.

### v1.31.1 (2026-11-21): Result screen

**Changes**
- The match summary is now a full-screen result: a big EXTRACTED or KILLED IN ACTION title, your rank icon, RR counting up in large numbers with sound, your tier bar filling, and raid stats along the bottom. It now lasts 10 seconds, up from 9.

### v1.31.0 (2026-11-21): Patched up at home

**New**
- Extracting now fully heals you (every body part), stops bleeding and fire, and repairs the armor you're wearing. Dying doesn't.

### v1.30.0 (2026-11-21): Airdrops, bosses, contracts

**New**
- Airdrops: one per raid, 1 to 2.5 minutes in, 60-110 blocks away. It has a gold beam and compass marker, Epic or Legendary loot, and four soldier guards. Nearby enemies head for it too.
- Bosses: half of raids send a Netherite-rank boss with 150 HP and three soldiers after you, 1.5 to 4 minutes in. He has a red boss bar and is announced in the kill feed. Killing him pays $500 and +40 RR and drops a Legendary box.
- Match summary: when a raid ends, a card shows whether you extracted, time in raid, kills, headshots, longest kill, bosses, money earned and RR banked or lost.
- Daily contracts: 3 a day, reset at midnight, shown under the stats panel and in `/contracts`. They pay $150-$750 and 30-60 RR each.

**Changes**
- The stats panel moved up a little to make room for contracts, and is slightly wider.
- `/stats` now shows bosses killed.

### v1.29.0 (2026-11-21): Streak rewards, shotgun buff

**New**
- Kill streaks now heal you and give Speed. A double kill heals 4 HP and gives 5 seconds of Speed I. A triple heals 8 HP with Speed II. A quad or more heals 12 HP with Speed III.
- The rank badge next to the compass now shows your rank's icon.

**Balance**
- Shotguns no longer fall under the 16-damage headshot cap, which was cutting every pellet as if it were a full bullet. Pellet damage is now 60% of the gun pack's value:
  - AA-12: increased pellet damage from 14.2 to 18.
  - Remington 870: increased pellet damage from 14.2 to 21.5.
  - SPAS-12: increased pellet damage from 14.2 to 28.8.
- Reduced shotgun pellet spread by 30% (AA-12 aimed from 4 to 2.8).

### v1.28.2 (2026-11-21): Netherite glow

**New**
- The Netherite rank badge now has a glowing border that shifts between red and purple. The Netherite rank-up flash uses the same colours.

### v1.28.1 (2026-11-21): Storage terminal fix

**Fixes**
- Fixed the base's Storage Terminal and Crafting Terminal not connecting to the storage wall, so nothing could be put in or taken out. They were built facing away from their connectors. Existing bases are fixed the next time you join.

### v1.28.0 (2026-11-21): Exit beams

**New**
- Every raid exit now has a green beacon beam into the sky, visible from anywhere in the raid, so you can spot exits without the compass. Far exits' beams are drawn closer and wider so they never vanish into the distance.

### v1.27.1 (2026-11-21): Base barriers

**Changes**
- Added an invisible barrier wall around the starting base, 3 blocks high, so you can't walk or jump off the edge. Leave through the Launch Beacon.
- Existing base worlds get the barriers the next time you join.

### v1.27.0 (2026-11-21): Bigger base, storage wall

**New**
- The starting base has a storage wall: 49 barrels wired to a Storage Terminal and a Crafting Terminal, so everything you bring home is searchable right away. Chests or barrels you add against the wall join it.

**Changes**
- Increased the starting base from 11x11 to 33x33, so there's room to build without placing floor first.
- Worlds with the old base get the bigger deck and storage wall the next time you join. It only fills empty space, so your builds are safe.

### v1.26.0 (2026-11-21): One profile for every world

**Changes**
- Your money, rank, RR and stats now follow you to every world, new and old. They're saved in `config/deadzone/` instead of inside each world.
- Your progress from New World is the starting profile. Other worlds' old saved money and ranks are no longer used.
- Raid exits still belong to each world.

### v1.25.0 (2026-11-21): Searchable storage

**New**
- Added Tom's Simple Storage. Hook your chests to a Storage Terminal and search all of them at once from one screen. Add more chests to grow it as far as you want.
- Storage Terminal, Crafting Terminal, Inventory Connector, Inventory Cable and Wireless Terminal are in the shop's Materials tab. They can also be crafted.

### v1.24.2 (2026-11-21): Ammo stacks to 999

**Balance**
- Increased the stack size of every TaCZ ammo type to 999. TaCZ set its own per-ammo limits, which the earlier stack change didn't reach.
- Modded items that stack (16 or 64) also go to 999. Guns, attachments and ammo boxes still don't stack.

### v1.24.1 (2026-11-21): Netherite grind

**Balance**
- Reduced RR gains in Netherite from 100% to 15% of normal (at least 1 RR per kill or extraction).
- Dying in a raid at Netherite now costs 15 RR, up from 0. You can't drop out of Netherite.
- A good raid at Netherite is now about 15 RR instead of 90, so 1,000+ Netherite RR is top 1 territory.

### v1.24.0 (2026-11-21): Stats on screen

**New**
- Your career stats are always visible in a panel at middle left: K/D, kills, headshot rate, deaths, raids, extraction rate and longest kill. It updates live as you play.

### v1.23.1 (2026-11-21): Glide in

**Changes**
- Raid drops now start you on the glider instead of slow falling. You come in fast and can steer to your landing spot. Fall damage is still off until you touch down.

### v1.23.0 (2026-11-21): Enchant anything together

**Changes**
- Removed enchantment conflicts. Every enchantment now combines with every other one, including Sharpness + Smite, all four Protections, Mending + Infinity, Silk Touch + Fortune and Multishot + Piercing. Works at the anvil and the enchanting table, for modded enchantments too.

### v1.22.1 (2026-11-21): No anvil cap

**Changes**
- Removed the anvil's 40-level cap. Jobs that used to say "Too Expensive!" now show their real cost and go through if you have the levels.

### v1.22.0 (2026-11-21): Stats

**New**
- `/stats` command: shows your rank and RR, peak rank, kills and headshot rate, deaths and K/D, raids and extraction rate, longest kill and balance.

**Known issues**
- Kills, deaths and raids only count from this update on. Your rank and RR carry over.

### v1.21.0 (2026-11-21): Rank up screen

**New**
- Every rank-up now plays a full-screen rank up: the screen dims, the rank's material icon slams in with a flash, then the rank name and tier pips appear. Reaching Netherite says so.
- The screen doesn't take your controls, so ranking up mid-fight won't get you killed.

**Removed**
- The small "Promoted" text banner, replaced by the rank up screen.

### v1.20.1 (2026-11-21): Material ranks

**Changes**
- Renamed the ranks to Copper, Iron, Gold, Redstone, Emerald and Diamond (three tiers each), with Netherite at the top. Netherite RR starts at 0 and has no cap.
- Your RR carries over at the same tier position, under the new names (for example, Gold 1 at 900 RR is now Redstone 1). Anyone who was past 1,800 RR is now Netherite.

**Balance**
- Reduced the RR to reach the top rank from 2,400 to 1,800.
- Increased rank-up pay from $30 to $40 per tier number. The top rank still pays $720.
- Increased the bonus for higher-ranked enemies from +1 RR per 4 tiers to +1 per 3 tiers. The top is still +6.

### v1.20.0 (2026-11-21): Competitive ranks

**New**
- Ranks now use a competitive ladder: Iron, Bronze, Silver, Gold, Platinum, Diamond, Ascendant and Immortal, three tiers each, then Radiant. Every tier is 100 RR. Radiant has no cap, so RR keeps climbing.
- Enemies have ranks, matched to yours (4 tiers below to 3 above). Higher-ranked enemies react faster, pause less and aim tighter.
- The kill feed shows ranks next to names, yours and theirs.

**Balance**
- Changed kill rewards from 100 XP (soldier) and 60 XP (bandit) to 10 RR and 6 RR, plus up to +6 RR for higher-ranked enemies.
- Changed the headshot bonus from +40 XP to +4 RR, and the extraction bonus from 200 XP to 20 RR plus 5 per 1,000 blocks.
- Changed rank-up pay from $150 per rank number to $30 per tier number ($720 at Radiant).
- Enemy skill now ranges from x0.6 (Iron 1) to x1.56 (Radiant) on top of `enemySkill`. New players face easier enemies than before. Ranked-up players face harder ones.

**Changes**
- Existing XP carries over as RR at a tenth of the value (1,500 XP becomes 150 RR, Bronze 2).

### v1.19.0 (2026-11-21): Enemy names

**New**
- Soldiers and bandits now have player-style gamertags. You see the name when you aim at one, and it shows in the kill feed and the bounty message when you kill them.
- Enemies already in your world get a name too.

### v1.18.0 (2026-11-21): Ranks

**New**
- Ranks, from Recruit to General (10 ranks). Your rank and progress show left of the compass.
- Kills earn XP: 100 for a soldier, 60 for a bandit, +40 for a headshot. During a raid it stays pending until you extract.
- Extracting banks all of the raid's XP plus a bonus of 200 XP and 50 per 1,000 blocks from your bed. Dying keeps 25%.
- Each promotion pays a cash bonus, from $150 for Private up to $1,350 for General.

### v1.17.0 (2026-11-20): Inventory

**New**
- Added Client Sort: sort any chest or your inventory with one click or a key. Configure it in Mod Menu.

**Balance**
- Increased the max stack size from 64 to 999 for items that stack to 64, and from 16 to 999 for items that stack to 16 (ender pearls, snowballs, signs and so on). Items that don't stack are unchanged.

### v1.16.0 (2026-11-20): Shop kits

**New**
- Kits tab in the shop. One click buys a whole loadout, at 10% off the price of the parts.
- AN-94 kit, $2,550: AN-94 with a Knight QD silencer already mounted, 150 rounds of 5.56, and a SWAT helmet, vest, trousers and shoes.

### v1.15.0 (2026-11-20): Kill confirm

**New**
- Kills flash a red X over your crosshair. Headshot kills get a brighter red.
- A second "kill confirmed" sound now plays on top of the kill sound.
- Kill streaks show a label under the kill emblem: double kill, triple kill, quad kill, rampage.

### v1.14.0 (2026-11-20): Flashlight

**New**
- Flashlight, $40 in the shop's Materials tab. Hold it in either hand (off hand works while you shoot) to light up the area around you at light level 15.

### v1.13.1 (2026-11-20): Louder hits

**Audio**
- Increased hit, armor break and kill sound volume from 75-90% to 100%.
- Reduced all gun sound volume (shots, reloads, enemy fire) from 100% to 50%, so hits cut through gunfire.
- Increased headshot impact loudness by about 28%.

### v1.13.0 (2026-11-20): Gliders

**New**
- Every player can glide like they're wearing an elytra, with no item needed. Works in new and existing worlds.
- The glider opens on its own when you fall and the ground is more than 10 blocks below you. You can also press jump mid-fall to open it.

### v1.12.0 (2026-11-20): Health panel

**Changes**
- Moved hp and armor from beside the hotbar to a larger panel in the bottom-left corner.
- Added an hp bar that shows a red trail as you take damage, and a 10-segment armor bar.

### v1.11.1 (2026-11-20): Regen and medkits

**Balance**
- Natural health regen is back: half a heart every 4 seconds while you have 9 or more food bars. It pauses while any body part is at 0 HP.
- Increased the chance of an extra medkit drop from soldiers and bandits from 0% to 90%. It drops on top of their normal loot.

### v1.11.0 (2026-11-20): Apex hit sounds

**Audio**
- Replaced the synthesized hit, headshot, armor break and kill sounds with Apex-style sounds from the Jomz SFX pack.

### v1.10.1 (2026-11-20): One set of meds

**Changes**
- Loot and the shop now give Body Health System meds: plasters where bandages used to drop, BHS medkits where deadzone medkits did.
- Shop prices: 2 plasters for $20, a medkit for $80.

**Removed**
- Deadzone's own bandage and medkit. Any you were carrying are gone.

### v1.10.0 (2026-11-20): More armor

**New**
- Added Immersive Armors: 10 armor sets, each slotted into an armor tier so it gets that tier's protection and bonus HP. Every set keeps its own set bonus.
- 8 of the sets are in the shop's Armor tab, $60 to $900 a piece depending on tier. Wither is the first netherite-tier armor.

**Changes**
- Bandits now also wear wooden, bone, warrior and heavy armor. Some soldier squads wear heavy armor.

### v1.9.1 (2026-11-20): Loot drops

**Balance**
- Increased the loot box drop chance from soldiers and bandits from 40% to 100%.

### v1.9.0 (2026-11-20): Stealth

**New**
- Crouching hides you from any soldier or bandit who isn't looking your way or can't see you through cover.
- Crawling (TaCZ's crawl key) hides you completely. Anyone hunting you loses track of you.
- Shooting reveals you for 3 seconds. An extraction flare reveals you for its whole countdown.

### v1.8.1 (2026-11-20): Easier enemies, less stutter

**Balance**
- Reduced soldier and bandit skill from 100% to 70%: slower reactions, wider spread, longer pauses between bursts.

**Performance**
- Reduced the default render distance from 16 to 12 chunks, and simulation distance from 12 to 8. The server was falling 2-7 seconds behind while generating land for each raid. Raise them again in Video Settings if your PC keeps up.
- Added Starlight, MemoryLeakFix and BadOptimizations.
- Lost Cities no longer grows every sapling into a tree while generating.

### v1.8.0 (2026-11-20): Money and the base shop

**New**
- A money balance, shown next to the compass. Dying doesn't cost you any of it.
- Earn money by extracting (more the farther out you were), killing soldiers and bandits, picking up cash, and selling loot.
- A Shop block on the starting base. It sells guns (a different selection each day), every ammo type, meds, armor and materials, and buys your loot back at 40% of its price.

### v1.7.1 (2026-11-20): Starting base

**New**
- New worlds start with a sky base above spawn: a bed already set as your respawn point, a Launch Beacon, a starter loot chest, an empty stash chest and a crafting table. Existing worlds don't get one.

### v1.7.0 (2026-11-20): Raids and extraction

**New**
- Raids: drop in from a Launch Beacon at your base, loot, and reach one of 3 exits to get home with what you found.
- Exits show on the compass with their distance. Extracting takes 10 seconds and draws every enemy nearby.
- Your base is a safe zone: no patrols, enemy spawns or supply drops within 128 blocks of your bed.

**Changes**
- Supply drops only happen out on raids now.

### v1.6.0 (2026-11-20): Play without mining

**New**
- Supply drops: every 10 minutes a crate parachutes in nearby with raw materials and a tiered roll. It glows and smokes so you can find it.

**Changes**
- Lost Cities building chests now hold guns, ammo and crafting materials on top of their old loot.
- Ruined house and military cache chests now also hold crafting materials.
- Iron, gold, copper, gunpowder, redstone, lapis, diamonds, logs and the rest all come from loot now, so mining and chopping are optional.

### v1.5.1 (2026-11-19): Less lag in city worlds

**Performance**
- Turned off Lost Cities explosions, ruins and rubble, so buildings generate whole. Floating gravel and sand from the rubble was falling every time new ground loaded and knocking plants loose as dropped items. One test world had about 1,600 falling blocks and 3,200 loose items. City height and coverage are unchanged.
- Only affects ground that hasn't loaded yet. Explored areas keep their dropped items until they despawn.

### v1.5.0 (2026-11-19): Cities everywhere

**New**
- Added Lost Cities (unofficial Fabric port). New worlds are city across the whole map, with tall buildings and few empty lots (`towers` profile). Older worlds don't get cities.

**Known issues**
- Expect lower performance than plain terrain.

### v1.4.0 (2026-11-19): Hit feedback

**New**
- Hit sounds: one for flesh, one for armor, a sharper one for headshots.
- Enemy armor breaks like an Apex shield. Wear it down and it shatters with a crack and an icon, and from then on it doesn't protect them.
- Kill banner: an emblem under the crosshair with a pip per kill in a streak, and a kill sound that climbs a note each kill. Headshot kills are marked red.

**Fixes**
- Fixed every headshot from every gun being an instant kill. A leftover rule from the Forge version overrode the headshot tuning. Only snipers one-shot now.

### v1.3.0 (2026-11-19): Combat

**Balance**
- Reduced the headshot multiplier from 2x to 1.5x on every gun, snipers included.
- Reduced the non-sniper headshot damage cap from 19 to 16. Only snipers can kill with one headshot.
- Shotguns took the biggest cut, since damage counts per pellet.
- Increased recoil while walking from 1x to 1.6x, and while airborne from 1x to 2.2x. Standing still and crouch-walking are unchanged.

**Changes**
- Bullets no longer pass through targets, except from snipers.
- Damage numbers past 10 blocks stay the same size on screen.

### v1.2.0 (2026-11-19): Movement engine

**New**
- Counter-Strike: Source style movement (MinehopLite): bhop, air strafing and Source ground friction. Jump the moment you land to bhop; hold A or D and turn the same way to gain speed in the air.
- Grappling hooks (Grappling Hook Mod: Restitched). No fall damage while a hook is out and for 1.5 seconds after.
- You step up full blocks without jumping, and the camera eases up instead of snapping.

**Removed**
- Landing slowdown, stamina, weight, and slowdown from holding, aiming or reloading guns.
- FOV change with speed. Scope zoom is unchanged.

### v1.1.0 (2026-11-19): Enemies fight like players

**Changes**
- Soldiers and bandits strafe while shooting, change direction at random and sometimes jump.
- They hold a range: push in when you're far, back off when you're close, retreat while reloading. When they lose sight of you they sprint after you.
- They lead moving targets and tighten their aim after about a second on you, with a short reaction delay after first spotting you.
- Soldiers are steadier and keep more distance; bandits are sloppier and push closer.

**Balance**
- Increased enemy speed to about player sprint speed while chasing.
- Increased enemy detection range from 32 to 40 blocks.
- Shorter pauses between bursts: long sprays up close, taps at range.

**Known issues**
- Enemies already in your world keep the old speed and detection range. New spawns get the update.

### v1.0.0 (2026-11-19): Baseline

First release of the Fabric port.

**Health**
- Broken bones, hypothermia, and wounds and bleeding are off.
- A leg at 25% HP or less makes you crawl. Hurt feet slow you by up to 30%.
- The HP number changes colour from white to yellow to red as you take damage.

**Guns**
- Bullet drop per gun type. Snipers shoot flattest; pistols and SMGs drop the most.

**Content**
- Added FBI/SWAT armor (soldiers and bandits wear it), Immersive Aircraft, Warfare Wings, True Darkness, and a PUBG-style compass in place of the minimap.

**Fixes**
- Fixed hold-to-aim (ADS).
- Fixed the black square in scopes (removed GPU Booster).
- Fixed crashes from the Veinminer version, the TaCZ configs and Continuity (added Indium).
