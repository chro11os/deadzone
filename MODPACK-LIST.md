# Looter Shooter Remastered: mod list

Everything needed to rebuild the Modrinth instance from scratch. Taken from `%APPDATA%\ModrinthApp\profiles\Looter Shooter Remastered` and last checked against it on 2026-12-11, with game version v2.53.1 (see `UPDATE.md`).

Every jar was matched to Modrinth by its SHA-1, so each link goes to the exact version file in the instance, not just the latest one. If a download's SHA-1 doesn't match the table, it's the wrong file.

## Base

| What | Version |
|---|---|
| Minecraft | 1.20.1 |
| Loader | Fabric Loader 0.20.1 |
| Java | 17 or newer (the Modrinth app picks it) |

## Rebuilding the instance

1. In the Modrinth app, create an instance: Fabric, Minecraft 1.20.1, loader 0.20.1.
2. Download every mod in [Mods](#mods) from its link, the exact version, and put it in `mods/`.
3. Build deadzone from this repo (`./gradlew build`) and copy `build/libs/deadzone-fabric-1.0.0.jar` into `mods/`.
4. Copy the folders in [Files outside mods](#files-outside-mods) from a working instance, or recreate them the way that section says.
5. Leave out the [disabled mods](#disabled-mods). They're listed so nobody adds them back by accident.

Side: `client` mods only matter on the client, `server` mods only do world generation or server work. The pack is single-player, so install all of them.

## Mods

69 jars: 68 from Modrinth plus deadzone.

| Mod | Version | Side | File | SHA-1 |
|---|---|---|---|---|
| [AmbientSounds](https://modrinth.com/mod/ambientsounds/version/skzzVNCx) | 6.3.11 | client | `AmbientSounds_FABRIC_v6.3.11_mc1.20.1.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [AppleSkin](https://modrinth.com/mod/appleskin/version/N5XeV21r) | 2.5.2+mc1.20.1 | both | `appleskin-fabric-mc1.20.1-2.5.2.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Architectury API](https://modrinth.com/mod/architectury-api/version/WbL7MStR) | 9.2.14+fabric | both | `architectury-9.2.14-fabric.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [BadOptimizations](https://modrinth.com/mod/badoptimizations/version/DIugITgU) | 2.4.1 | client | `BadOptimizations-2.4.1-1.20.1.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [C2ME](https://modrinth.com/mod/c2me-fabric/version/fyt7FtgA) | 0.2.0+alpha.11.18+1.20.1 | server | `c2me-fabric-mc1.20.1-0.2.0+alpha.11.18.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Chunky](https://modrinth.com/mod/chunky/version/NHWYq9at) | 1.3.146 | both | `Chunky-1.3.146.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Client Sort](https://modrinth.com/mod/clientsort/version/waYK8gaA) | 3.82.2+1.20.1 | both | `clientsort-fabric-3.82.2+1.20.1.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Cloth Config API](https://modrinth.com/mod/cloth-config/version/2xQdCMyG) | 11.1.136+fabric | both | `cloth-config-11.1.136-fabric.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Clumps](https://modrinth.com/mod/clumps/version/hefSwtn6) | 12.0.0.4 | both | `Clumps-fabric-1.20.1-12.0.0.4.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Continuity](https://modrinth.com/mod/continuity/version/qGTDcjHM) | 3.0.0+1.20.1 | client | `continuity-3.0.0+1.20.1.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [CreativeCore](https://modrinth.com/mod/creativecore/version/6RGWec5b) | 2.12.42 | both | `CreativeCore_FABRIC_v2.12.42_mc1.20.1.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Cristel Lib](https://modrinth.com/mod/cristel-lib/version/tBnivdbu) | 1.1.5-fabric | both | `cristellib-1.1.5-fabric.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| Deadzone (built locally) | 1.0.0 | both | `deadzone-fabric-1.0.0.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Dungeons and Taverns](https://modrinth.com/mod/dungeons-and-taverns/version/d1sY0JqV) | 3.0.3.f+mod | both | `dungeons-and-taverns-3.0.3.f.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Elite X Quality Guns (TACZ)](https://modrinth.com/mod/elite-x-quality-guns/version/C78q5ET6) | 6.1 | both | `Elite X Quality Guns Fabric Final v6.1 - 1.20.1.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Entity Culling](https://modrinth.com/mod/entityculling/version/xM6y5W1N) | 1.12.1 | client | `entityculling-fabric-1.12.1-mc1.20.1.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Fabric API](https://modrinth.com/mod/fabric-api/version/rvI2dfzR) | 0.92.12+1.20.1 | both | `fabric-api-0.92.12+1.20.1.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Fabric Language Kotlin](https://modrinth.com/mod/fabric-language-kotlin/version/SKW1BTL3) | 1.14.2+kotlin.2.4.21 | both | `fabric-language-kotlin-1.14.2+kotlin.2.4.21.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [FBI And SWAT Armors](https://modrinth.com/mod/fbi-and-swat-armors/version/mreGAMGH) | 1.0.2-fabric | both | `fbi_swat_armors-1.20.1-1.0.2-fabric-quilt.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [FerriteCore](https://modrinth.com/mod/ferrite-core/version/unerR5MN) | 6.0.1 | both | `ferritecore-6.0.1-fabric.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Forge Config API Port](https://modrinth.com/mod/forge-config-api-port/version/HvR3IdRE) | v8.0.3-1.20.1-Fabric | both | `ForgeConfigAPIPort-v8.0.3-1.20.1-Fabric.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Geckolib](https://modrinth.com/mod/geckolib/version/SD2lOScS) | 4.8.4 | both | `geckolib-fabric-1.20.1-4.8.4.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Grappling Hook Mod: Restitched](https://modrinth.com/mod/grappling-hook-mod-fabric/version/jVjsFtrx) | 1.99.0+1.20.1.beta.fabric | both | `grapplemod-1.99.0+1.20.1.beta.fabric.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [ImmediatelyFast](https://modrinth.com/mod/immediatelyfast/version/iwYUrQJO) | 1.5.5+1.20.4-fabric | client | `ImmediatelyFast-Fabric-1.5.5+1.20.4.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Immersive Aircraft](https://modrinth.com/mod/immersive-aircraft/version/dNHanmFP) | 1.5.0+1.20.1 | both | `immersive_aircraft-1.5.0+1.20.1-fabric.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Immersive Armors](https://modrinth.com/mod/immersive-armors/version/mGE2GYeN) | 1.7.2+1.20.1 | both | `immersive_armors-1.7.2+1.20.1-fabric.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Indium](https://modrinth.com/mod/indium/version/nQHYSjxO) | 1.0.36+mc1.20.1 | client | `indium-1.0.36+mc1.20.1.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Lankreren's Daggers](https://modrinth.com/mod/lankrerens-daggers/version/D3RLbATj) | 1.1.2 | both | `lankerendagger-1.1.2.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Jade](https://modrinth.com/mod/jade/version/ahavHbAT) | 11.13.3+fabric | both | `Jade-1.20-Fabric-11.13.3.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Ksyxis](https://modrinth.com/mod/ksyxis/version/kzLBJQLn) | 1.4.6 | server | `Ksyxis-1.4.6.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [LambDynamicLights - Dynamic Lights](https://modrinth.com/mod/lambdynamiclights/version/AQfTnYyJ) | 4.4.0+1.20.1 | client | `lambdynamiclights-4.4.0+1.20.1.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Lithium](https://modrinth.com/mod/lithium/version/iEcXOkz4) | mc1.20.1-0.11.4-fabric | both | `lithium-fabric-mc1.20.1-0.11.4.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Memory Leak Fix](https://modrinth.com/mod/memoryleakfix/version/5xvCCRjJ) | v1.1.5 | both | `memoryleakfix-fabric-1.17+-1.1.5.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [MidnightLib](https://modrinth.com/mod/midnightlib/version/rXX4FCV8) | 1.9.3+1.20.1-fabric | both | `midnightlib-fabric-1.9.3+1.20.1.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [MinehopLite](https://modrinth.com/mod/minehoplite/version/zQcbMXce) | 1.0.13 | client | `minehop-lite-1.20.1-1.0.13.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Mod Menu](https://modrinth.com/mod/modmenu/version/lEkperf6) | 7.2.2 | client | `modmenu-7.2.2.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [ModernFix](https://modrinth.com/mod/modernfix/version/rPmgLeZC) | 5.25.2+mc1.20.1 | both | `modernfix-fabric-5.25.2+mc1.20.1.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [More Culling](https://modrinth.com/mod/moreculling/version/MI90wAbW) | 1.20.1-0.24.6 | client | `moreculling-1.20.1-0.24.6.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Mouse Tweaks](https://modrinth.com/mod/mouse-tweaks/version/mjuG4AYd) | 1.20-2.26-fabric | client | `MouseTweaks-fabric-mc1.20-2.26.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [MRU](https://modrinth.com/mod/mru/version/iug2Tybf) | 1.0.4+1.20.1-fabric | both | `MRU-1.0.4+1.20.1+fabric.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Noisium](https://modrinth.com/mod/noisium/version/erSJnRcq) | 2.3.0+mc1.20-1.20.1 | server | `noisium-fabric-2.3.0+mc1.20-1.20.1.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Not Enough Animations](https://modrinth.com/mod/not-enough-animations/version/PdFmKT5K) | 1.12.7 | client | `notenoughanimations-fabric-1.12.7-mc1.20.1.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [oωo (owo-lib)](https://modrinth.com/mod/owo-lib/version/zyOBB7J4) | 0.11.2+1.20 | both | `owo-lib-0.11.2+1.20.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Roughly Enough Items (REI)](https://modrinth.com/mod/rei/version/nYcMSS03) | 12.1.785+fabric | both | `RoughlyEnoughItems-12.1.785-fabric.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Silk](https://modrinth.com/mod/silk/version/3H0nUJhq) | 1.10.1 | both | `silk-all-1.10.1.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Shoulder Surfing Reloaded](https://modrinth.com/mod/shoulder-surfing-reloaded/version/EkY61yzc) | 1.20.1-5.3.1+fabric | client | `ShoulderSurfing-Fabric-1.20.1-5.3.1.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Simple Drills](https://modrinth.com/mod/simple-drills/version/bgbPC2st) | 1.5 | both | `Fabric-SimpleDrills-1.5.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Slide!](https://modrinth.com/mod/slide/version/1PD3TjdZ) | 1.0.6+1.20.1 | both | `slide-1.0.6+1.20.1.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Sodium](https://modrinth.com/mod/sodium/version/OihdIimA) | mc1.20.1-0.5.13-fabric | client | `sodium-fabric-0.5.13+mc1.20.1.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Sound Physics Remastered](https://modrinth.com/mod/sound-physics-remastered/version/sCsWXt85) | fabric-1.20.1-1.5.1 | both | `sound-physics-remastered-fabric-1.20.1-1.5.1.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Sounds](https://modrinth.com/mod/sound/version/EoAqSkiW) | 2.2.1+1.20.1-fabric | client | `Sounds-2.2.1+1.20.1+fabric.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [stacc-api](https://modrinth.com/mod/stacc-api/version/kI6KyeqZ) | 1.7.0 | both | `stacc-1.7.0.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Starlight (Fabric)](https://modrinth.com/mod/starlight/version/XGIsoVGT) | 1.1.2+1.20 | both | `starlight-1.1.2+fabric.dbc156f.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [TACZ Bullet Proof Enchant Add-on](https://modrinth.com/mod/tacz-bullet-proof-enchant-add-on/version/JLGDFXrH) | 1.0-1.20.1 | both | `bulletproofenchant-1.0-1.20.1 .jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [TacZ Mesh Loader [TML]](https://modrinth.com/mod/tacz-mesh-loader/version/OWglyPef) | 0.2.1 | client | `tacz-mesh-loader-fabric-1.20.1-0.2.1.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [TaCZ: Refabricated](https://modrinth.com/mod/tacz-refabricated/version/Ma8Cqg9j) | 1.0.1-forge1.2.0-hotfix+mc1.20.1 | both | `tacz-refabricated-1.0.1-forge1.2.0-hotfix+mc1.20.1.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Terralith](https://modrinth.com/mod/terralith/version/WeYhEb5d) | 2.5.4 | both | `Terralith_1.20.x_v2.5.4.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [The lost cities](https://modrinth.com/mod/the-lost-cities-fabric/version/BiiXLcpZ) | 1.2.0 | both | `lostcities-1.2.0+1.20-1.20.1.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [ToadLib](https://modrinth.com/mod/toadlib/version/xAoUP27h) | 1.3.7.1-1.20-1.20.1-fabric | both | `ToadLib-1.20-1.20.1-1.3.7.1.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Tom's Simple Storage Mod](https://modrinth.com/mod/toms-storage/version/nvqkBIsD) | 1.20-1.7.1-fabric | both | `toms_storage_fabric-1.20-1.7.1.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Towns and Towers](https://modrinth.com/mod/towns-and-towers/version/7ZwnSrVW) | 1.12 | both | `Towns-and-Towers-1.12-Fabric+Forge.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [True Darkness Refabricated](https://modrinth.com/mod/true-darkness-refabricated/version/U3qOXes3) | 1.2.0 | both | `darkness-fabric-1.2.0+mc1.20.1.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [TslatEntityStatus](https://modrinth.com/mod/tslatentitystatus/version/tbxujeBu) | 1.6.6 | both | `tslatentitystatus-fabric-1.20.1-1.6.6.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [VeinMiner](https://modrinth.com/mod/veinminer/version/KTrObKTw) | 2.0.4 | both | `Veinminer-2.0.4.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Warfare Wings](https://modrinth.com/mod/warfare-wings/version/bURxiENh) | 1.1.4 | both | `warfare_wings-1.1.4-1.20.1-fabric.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [When Dungeons Arise](https://modrinth.com/mod/when-dungeons-arise/version/Vd5XOXlj) | 2.1.57-1.20.1 | server | `DungeonsArise-1.20.1-2.1.57-fabric-release.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Xaero's World Map](https://modrinth.com/mod/xaeros-world-map/version/rjV8OOdS) | fabric-1.20.1-1.47.0 | both | `xaeroworldmap-fabric-1.20.1-1.47.0.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [YetAnotherConfigLib (YACL)](https://modrinth.com/mod/yacl/version/dvS5DjUA) | 3.6.6+1.20.1-fabric | both | `yet_another_config_lib_v3-3.6.6+1.20.1-fabric.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |
| [Controlify](https://modrinth.com/mod/controlify/version/sDAshEPv) | 2.0.4+1.20.1-fabric | client | `controlify-2.0.4+1.20.1-fabric.jar` | `27e643ddadc71b48f8a37636332cbba26da92228` |

## Files outside mods

Mods alone don't rebuild the pack. These hold the tuning:

| Path in the instance | What it is | How to get it |
|---|---|---|
| `config/deadzone-common.toml` | all deadzone settings (patrols, loot, raids, recoil, money) | created on first start with the defaults in `Config.java`. Copy it to keep any tuning |
| `config/deadzone/shop.json` | shop prices and stock | created on first start from `src/main/resources/deadzone/shop_default.json` |
| `config/deadzone/bank.dat`, `ranks.dat`, `contracts.dat`, `faction.dat`, `loadout.dat` | your money, ranks, stats, daily contracts, your faction (workers, deck tier, buildings) and your last skill pick | player progress, not pack setup. Copy them only to carry a profile over |
| `config/deadzone/skins/soldier/`, `skins/bandit/` | 64x64 PNG skins for enemies. If a folder is empty, the usernames in `deadzone-common.toml` are downloaded from Mojang instead | copy them if you want the same enemy looks |
| `config/controlify.json` | controller bindings, deadzones, gyro and rumble (Controlify 2.0.4) | copy it |
| `config/deadzone/deliveries.json`, `cases.json`, `market.json`, `world.lock` | market app deliveries waiting for you, your case history, the bots' and your gun trades that move prices, and the "world open" marker | made at runtime, don't copy. The app itself is `deadzone-fabric/market` (run `install-shortcut.ps1` once to add it to the Start menu, needs Bun) |
| `config/minehop.json5` | movement tuning (`sv_friction` 0.5, `sv_accelerate` 0.16, ...) | copy it |
| `config/shouldersurfing-client.toml` | third person camera settings (created on first start). `replace_default_perspective` must be `true`: deadzone puts you in vanilla third person back, and this makes that the shoulder camera | copy it |
| `config/lostcities-server.toml`, `config/lostcities/profiles/flat.json` (and `towers.json`) | `flat` city profile as default (towers with one street height), sapling growth off | copy them |
| `config/tacz-common.toml` | bullets break glass and glass panes (`DestroyBlocks` lists the Fabric `#c:` glass tags; the default `#forge:` ones match nothing on Fabric) and don't ignite blocks (`IgniteBlock` false) | copy it |
| `config/tacz-*.toml` | TaCZ settings | copy them |
| `config/grapplemod.json`, `config/tslatentitystatus.json` | grapple and damage number settings (`defaultParticleLifespan` 20) | copy them |
| `tacz/` | gun packs: `tacz_default_gun`, `elitex_quality_guns`, `daffas`, `gucci_vuitton_attachment`, plus `tacz-pre.toml` | copy the whole folder. Gun stats are rewritten by `deadzone/tools/tune-guns.ts`, and the hit and kill sounds come from `deadzone/tools/sfx/wav2ogg.ts`, so a fresh gun pack needs both run again |
| (built into the deadzone jar) | menu and UI cues | from `deadzone-fabric/sfx-pack-bleeps` (Kenney Interface Bleeps, CC0), copied into the mod's sounds by hand, nothing to copy |
| (built into the deadzone jar) | panel border | `deadzone-fabric/ui-pack-kenney` (Kenney Fantasy UI Borders, CC0), `panel-016` and `panel-border-016` are the two tiles every panel, button and slot is built from, nothing to copy |
| (built into the deadzone jar) | skill, passive and movement sounds | made from `deadzone-fabric/sfx-pack-400` (the 400 Sounds Pack) by `deadzone/tools/sfx/pack.ts`, nothing to copy |
| `config/lambdynlights.toml` | `mode = "fast"` (fancy rebuilds chunks around every moving light) | set it in Mod Menu or copy it |
| `options.txt` | `renderDistance:12`, `simulationDistance:8`, `fovEffectScale:0.0`, `bobView:false`, `biomeBlendRadius:1`, clouds off, resource packs `fabric` and `tacz_resources` only (the file still names `punchy:punchy`, which is gone and harmless); unused keybinds unbound (the bound ones are listed under Controls in `UPDATE.md`) | set these in Video Settings, or copy the file |

One resource pack is installed, in `resourcepacks/`: [Fluid & Foolish](https://modrinth.com/resourcepack/fluid-foolish/version/UAp4jRDk) 1.0.1, file `Fluid & Foolish 1.0.1.zip`, SHA-1 `45a52f5456bc56686e1587dcc182c3e4601baec8`. It was for Punchy! Moves and does nothing without it, so it is switched off. No shader packs or datapacks are installed.

Leftover config files from the disabled mods (`punchy*`, `entity_model_features.json`, `entity_texture_features.json`, `gpu_booster_config.json`, `iris.properties`, the `better*` YUNG toml files) are still in `config/`. They do nothing, so don't copy them.

## Disabled mods

16 jars in `mods-disabled/`. The Modrinth app doesn't load them.

| Mod | Version | Side | File | SHA-1 | Why |
|---|---|---|---|---|---|
| [GPUBooster](https://modrinth.com/mod/gputape/version/LKcV4Zt9) | 1.1.1-1.20-1.20.1-fabric | client | `GPUBooster-1.20-1.20.1-1.1.1.jar` | `f697a754e4ac6a9e29ef2d7f95963fe7d2dc15d8` | caused a black square in scopes |
| [Iris Shaders](https://modrinth.com/mod/iris/version/s5eFLITc) | 1.7.6+1.20.1 | client | `iris-1.7.6+mc1.20.1.jar` | `880c0b9ce38bb4997645793407c1801df83f4233` | no shader packs installed, and it turned off Sodium's entity culling. Move it back to use shaders |
| [VeinMiner](https://modrinth.com/mod/veinminer/version/PSctVdKm) | 2.0.7+1.20.1 | both | `Veinminer-2.0.7.jar` | `4d0ce438d29eeb4cf6d2773ac120026221936df1` | crashed; 2.0.4 is used instead |
| [Xaero's Minimap](https://modrinth.com/mod/xaeros-minimap/version/PTqhBV8t) | fabric-1.20.1-26.6.0 | both | `xaerominimap-fabric-1.20.1-26.6.0.jar` | `6f51d266bac01f03d8d3a36d3a68c68cb6313ce8` | replaced by the compass bar |
| [Entity Model Features (EMF)](https://modrinth.com/mod/entity-model-features/version/kIXaZJr8) | 3.3.12-fabric-1.20.1 | client | `entity_model_features-3.3.12-1.20.1-fabric.jar` | `e26f59d1fc5a2015e99d09e148640664fec70470` | removed with Punchy, which it fights |
| [Entity Texture Features (ETF)](https://modrinth.com/mod/entitytexturefeatures/version/1gQmiWMR) | 7.2.7-fabric-1.20.1 | client | `entity_texture_features-7.2.7-1.20.1-fabric.jar` | `dd3a9c1a36a69077ef638b72a85e1d30bfd99715` | removed with Punchy and EMF |
| [Punchy! Moves](https://modrinth.com/mod/punchymoves/version/sXHgnm3R) | 1.1-fabric-1.20.1 (beta) | client | `punchy-moves-1.1-fabric-1.20.1.jar` | `461230a9fc457491aed0955cc3bc34221e79ed7e` | choppy third-person movement; not compatible with Not Enough Animations or EMF, and the pack needs both more |
| [Punchy!](https://modrinth.com/mod/punchy-fpa/version/LBL1DfsD) | 3.2b | client | `punchy-3.2b-fabric-1.20.1.jar` | `ca470d1a6318111298ec4ba60674cce6d71a67b9` | removed along with Punchy! Moves |
| [YUNG's API](https://modrinth.com/mod/yungs-api/version/lscV1N5k) | 1.20-Fabric-4.0.6 | both | `YungsApi-1.20-Fabric-4.0.6.jar` | `8d39c739b534e7351e9fdabf045f171a4e45c98a` | library for the YUNG's structure mods only |
| [YUNG's Better Desert Temples](https://modrinth.com/mod/yungs-better-desert-temples/version/1Z9HNWpj) | 1.20-Fabric-3.0.3 | server | `YungsBetterDesertTemples-1.20-Fabric-3.0.3.jar` | `b8de6410b1ae57a49848f172d5310dc79e731b25` | not the theme |
| [YUNG's Better Dungeons](https://modrinth.com/mod/yungs-better-dungeons/version/nidyvq2m) | 1.20-Fabric-4.0.4 | server | `YungsBetterDungeons-1.20-Fabric-4.0.4.jar` | `cb4ea32fe75c9dbcd62f6f3d3f912c1b79ac697a` | not the theme |
| [YUNG's Better Jungle Temples](https://modrinth.com/mod/yungs-better-jungle-temples/version/6LPrzuB0) | 1.20-Fabric-2.0.5 | server | `YungsBetterJungleTemples-1.20-Fabric-2.0.5.jar` | `e0c5366159af63c1a0b110ce1a62750d3d75d978` | not the theme |
| [YUNG's Better Mineshafts](https://modrinth.com/mod/yungs-better-mineshafts/version/qLnQnqXS) | 1.20-Fabric-4.0.4 | server | `YungsBetterMineshafts-1.20-Fabric-4.0.4.jar` | `dda3af404d6958f6fed882b8b4ae7827ac78944b` | not the theme |
| [YUNG's Better Ocean Monuments](https://modrinth.com/mod/yungs-better-ocean-monuments/version/4c00pjbt) | 1.20-Fabric-3.0.4 | server | `YungsBetterOceanMonuments-1.20-Fabric-3.0.4.jar` | `e4e512ae388a57d4eb383657e52707c01283d7be` | not the theme |
| [YUNG's Better Strongholds](https://modrinth.com/mod/yungs-better-strongholds/version/yV6hn0bB) | 1.20-Fabric-4.0.3 | server | `YungsBetterStrongholds-1.20-Fabric-4.0.3.jar` | `f7a5eb03935abe845c6691ae99ae42889fdd5da1` | not the theme |
| [YUNG's Better Witch Huts](https://modrinth.com/mod/yungs-better-witch-huts/version/lYpHN3iF) | 1.20-Fabric-3.0.3 | server | `YungsBetterWitchHuts-1.20-Fabric-3.0.3.jar` | `2803abcf20bf150aa735faa409a23406da69415c` | not the theme |
