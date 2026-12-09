# Looter Shooter Remastered: mod list

Everything needed to rebuild the Modrinth instance from scratch. Taken from `%APPDATA%\ModrinthApp\profiles\Looter Shooter Remastered` and last checked against it on 2026-11-28, with game version v2.35.4 (see `UPDATE.md`).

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

78 jars: 77 from Modrinth plus deadzone.

| Mod | Version | Side | File | SHA-1 |
|---|---|---|---|---|
| [Entity Model Features (EMF)](https://modrinth.com/mod/entity-model-features/version/kIXaZJr8) | 3.3.12-fabric-1.20.1 | client | `entity_model_features-3.3.12-1.20.1-fabric.jar` | `e26f59d1fc5a2015e99d09e148640664fec70470` |
| [Entity Texture Features (ETF)](https://modrinth.com/mod/entitytexturefeatures/version/1gQmiWMR) | 7.2.7-fabric-1.20.1 | client | `entity_texture_features-7.2.7-1.20.1-fabric.jar` | `dd3a9c1a36a69077ef638b72a85e1d30bfd99715` |
| [AmbientSounds](https://modrinth.com/mod/ambientsounds/version/skzzVNCx) | 6.3.11 | client | `AmbientSounds_FABRIC_v6.3.11_mc1.20.1.jar` | `0a1875ca8c166263bd0ed601cae6a1ec5d95a633` |
| [AppleSkin](https://modrinth.com/mod/appleskin/version/N5XeV21r) | 2.5.2+mc1.20.1 | both | `appleskin-fabric-mc1.20.1-2.5.2.jar` | `f859bb13130788ae2dc2e76a9c80c89e4bbbef5f` |
| [Architectury API](https://modrinth.com/mod/architectury-api/version/WbL7MStR) | 9.2.14+fabric | both | `architectury-9.2.14-fabric.jar` | `4fa65e32dbf63a871a30fe8ec6fbff9a4b8d007d` |
| [BadOptimizations](https://modrinth.com/mod/badoptimizations/version/DIugITgU) | 2.4.1 | client | `BadOptimizations-2.4.1-1.20.1.jar` | `304007dcb0fb15ed1a1bc3771736470dafc5be0f` |
| [C2ME](https://modrinth.com/mod/c2me-fabric/version/fyt7FtgA) | 0.2.0+alpha.11.18+1.20.1 | server | `c2me-fabric-mc1.20.1-0.2.0+alpha.11.18.jar` | `ffeeafb265d7f0914e9b96ab70a1181d3642773a` |
| [Chunky](https://modrinth.com/mod/chunky/version/NHWYq9at) | 1.3.146 | both | `Chunky-1.3.146.jar` | `b5672d69dc2b210ab2165a27afc03a424fa2b46a` |
| [Client Sort](https://modrinth.com/mod/clientsort/version/waYK8gaA) | 3.82.2+1.20.1 | both | `clientsort-fabric-3.82.2+1.20.1.jar` | `41d5f189cd9a8e8fbad753e748d103a3a50fde5f` |
| [Cloth Config API](https://modrinth.com/mod/cloth-config/version/2xQdCMyG) | 11.1.136+fabric | both | `cloth-config-11.1.136-fabric.jar` | `d5fe84a0cc9ed5c7290a76ba570e1f8716afecab` |
| [Clumps](https://modrinth.com/mod/clumps/version/hefSwtn6) | 12.0.0.4 | both | `Clumps-fabric-1.20.1-12.0.0.4.jar` | `a20cfe0b0ee0b897887f81c4919af9d220ba22e7` |
| [Continuity](https://modrinth.com/mod/continuity/version/qGTDcjHM) | 3.0.0+1.20.1 | client | `continuity-3.0.0+1.20.1.jar` | `b9b3908c93efed3da5ad7caaf733b9d5b678c85f` |
| [CreativeCore](https://modrinth.com/mod/creativecore/version/6RGWec5b) | 2.12.42 | both | `CreativeCore_FABRIC_v2.12.42_mc1.20.1.jar` | `bb8c420d826ee7334fc470c4f73cc2d48a1cb358` |
| [Cristel Lib](https://modrinth.com/mod/cristel-lib/version/tBnivdbu) | 1.1.5-fabric | both | `cristellib-1.1.5-fabric.jar` | `fbf3e76abc2da1a31db0f998c39e64b69300e9bc` |
| Deadzone (built locally) | 1.0.0 | both | `deadzone-fabric-1.0.0.jar` | `19d64a3848662d126f4e2e9ff1989e9da39c39ad` |
| [Dungeons and Taverns](https://modrinth.com/mod/dungeons-and-taverns/version/d1sY0JqV) | 3.0.3.f+mod | both | `dungeons-and-taverns-3.0.3.f.jar` | `b1b86b4615d078fb592e9f067c94f9f97c6e2f25` |
| [Elite X Quality Guns (TACZ)](https://modrinth.com/mod/elite-x-quality-guns/version/C78q5ET6) | 6.1 | both | `Elite X Quality Guns Fabric Final v6.1 - 1.20.1.jar` | `48e450f41cb528f39eaffb76625fc6a3e87c97f6` |
| [Entity Culling](https://modrinth.com/mod/entityculling/version/xM6y5W1N) | 1.12.1 | client | `entityculling-fabric-1.12.1-mc1.20.1.jar` | `6467d162abc1ab82e174e832eb86419affbdab02` |
| [Fabric API](https://modrinth.com/mod/fabric-api/version/rvI2dfzR) | 0.92.12+1.20.1 | both | `fabric-api-0.92.12+1.20.1.jar` | `3e9cdd3e2f827ca9a259df9eb8e31949437b6bd4` |
| [Fabric Language Kotlin](https://modrinth.com/mod/fabric-language-kotlin/version/SKW1BTL3) | 1.14.2+kotlin.2.4.21 | both | `fabric-language-kotlin-1.14.2+kotlin.2.4.21.jar` | `f1d4ab6ecd54d9782521333a87eb50724ecb03e0` |
| [FBI And SWAT Armors](https://modrinth.com/mod/fbi-and-swat-armors/version/mreGAMGH) | 1.0.2-fabric | both | `fbi_swat_armors-1.20.1-1.0.2-fabric-quilt.jar` | `d4e94b4faebffb98ee1ae07ed0bf15b33316dcc9` |
| [FerriteCore](https://modrinth.com/mod/ferrite-core/version/unerR5MN) | 6.0.1 | both | `ferritecore-6.0.1-fabric.jar` | `8fa3b84fc5860dbc30fdf8cced02af68dffcf3fa` |
| [Forge Config API Port](https://modrinth.com/mod/forge-config-api-port/version/HvR3IdRE) | v8.0.3-1.20.1-Fabric | both | `ForgeConfigAPIPort-v8.0.3-1.20.1-Fabric.jar` | `41f146d16a37f62e84e60cab226058d1a87f9cec` |
| [Geckolib](https://modrinth.com/mod/geckolib/version/SD2lOScS) | 4.8.4 | both | `geckolib-fabric-1.20.1-4.8.4.jar` | `c9a5016380d6d17134bc7322f4d67d6e9cbf4c68` |
| [Grappling Hook Mod: Restitched](https://modrinth.com/mod/grappling-hook-mod-fabric/version/jVjsFtrx) | 1.99.0+1.20.1.beta.fabric | both | `grapplemod-1.99.0+1.20.1.beta.fabric.jar` | `3e1c03e3572a4c2741e594e11b872b2821f29079` |
| [ImmediatelyFast](https://modrinth.com/mod/immediatelyfast/version/iwYUrQJO) | 1.5.5+1.20.4-fabric | client | `ImmediatelyFast-Fabric-1.5.5+1.20.4.jar` | `9f0110b60dc752ca093f2fc10a72d221b6dc8ac3` |
| [Immersive Aircraft](https://modrinth.com/mod/immersive-aircraft/version/dNHanmFP) | 1.5.0+1.20.1 | both | `immersive_aircraft-1.5.0+1.20.1-fabric.jar` | `fdef095611a1986b386eb9d679857fd5a5113914` |
| [Immersive Armors](https://modrinth.com/mod/immersive-armors/version/mGE2GYeN) | 1.7.2+1.20.1 | both | `immersive_armors-1.7.2+1.20.1-fabric.jar` | `116a8de6558c0e3002dbbcd6b9ce62016083a01c` |
| [Indium](https://modrinth.com/mod/indium/version/nQHYSjxO) | 1.0.36+mc1.20.1 | client | `indium-1.0.36+mc1.20.1.jar` | `d824614e7a173d273167969f427702f51846aca7` |
| [Lankreren's Daggers](https://modrinth.com/mod/lankrerens-daggers/version/D3RLbATj) | 1.1.2 | both | `lankerendagger-1.1.2.jar` | `8c7ef2ea602c507b5cf15c91290e7a37e45c1fce` |
| [Jade](https://modrinth.com/mod/jade/version/ahavHbAT) | 11.13.3+fabric | both | `Jade-1.20-Fabric-11.13.3.jar` | `cf46f3ddc2a5b9751750671da26b48b20e93836b` |
| [Ksyxis](https://modrinth.com/mod/ksyxis/version/kzLBJQLn) | 1.4.6 | server | `Ksyxis-1.4.6.jar` | `6de6271329e0c83e3ccc0512a0d3cfcc3e790d3f` |
| [LambDynamicLights - Dynamic Lights](https://modrinth.com/mod/lambdynamiclights/version/AQfTnYyJ) | 4.4.0+1.20.1 | client | `lambdynamiclights-4.4.0+1.20.1.jar` | `eb50a56760e7b8ccbee5479cf31b55375434ae76` |
| [Lithium](https://modrinth.com/mod/lithium/version/iEcXOkz4) | mc1.20.1-0.11.4-fabric | both | `lithium-fabric-mc1.20.1-0.11.4.jar` | `048227ed60a3005cf9fa55880dfe0cf20b0ba680` |
| [Memory Leak Fix](https://modrinth.com/mod/memoryleakfix/version/5xvCCRjJ) | v1.1.5 | both | `memoryleakfix-fabric-1.17+-1.1.5.jar` | `784bbbe9c64ac9d3d4ad19786c02291e607fcf4e` |
| [MidnightLib](https://modrinth.com/mod/midnightlib/version/rXX4FCV8) | 1.9.3+1.20.1-fabric | both | `midnightlib-fabric-1.9.3+1.20.1.jar` | `fe3ad2975295cf1c5eaa47b83d84a9c7a4c00f8f` |
| [MinehopLite](https://modrinth.com/mod/minehoplite/version/zQcbMXce) | 1.0.13 | client | `minehop-lite-1.20.1-1.0.13.jar` | `952600cdd23c68d86ff60b4f57e019ff456a2418` |
| [Mod Menu](https://modrinth.com/mod/modmenu/version/lEkperf6) | 7.2.2 | client | `modmenu-7.2.2.jar` | `099c68feeb74887cbbbd8ce9a27c6123804a2c5a` |
| [ModernFix](https://modrinth.com/mod/modernfix/version/rPmgLeZC) | 5.25.2+mc1.20.1 | both | `modernfix-fabric-5.25.2+mc1.20.1.jar` | `be03b9eb570c1e9df7593e68623f0fecbd039460` |
| [More Culling](https://modrinth.com/mod/moreculling/version/MI90wAbW) | 1.20.1-0.24.6 | client | `moreculling-1.20.1-0.24.6.jar` | `c99e1ede1b0a6b90467078a8abdd6259c83d77f4` |
| [Mouse Tweaks](https://modrinth.com/mod/mouse-tweaks/version/mjuG4AYd) | 1.20-2.26-fabric | client | `MouseTweaks-fabric-mc1.20-2.26.jar` | `6a6b977e671b1ab625e740fc70fb5300c21bb841` |
| [MRU](https://modrinth.com/mod/mru/version/iug2Tybf) | 1.0.4+1.20.1-fabric | both | `MRU-1.0.4+1.20.1+fabric.jar` | `fe62ff4ff3bc390f0e841bbd868ce219c5caca1e` |
| [Noisium](https://modrinth.com/mod/noisium/version/erSJnRcq) | 2.3.0+mc1.20-1.20.1 | server | `noisium-fabric-2.3.0+mc1.20-1.20.1.jar` | `be85535cf1efe82bd8c41bcf851becaad498a598` |
| [Not Enough Animations](https://modrinth.com/mod/not-enough-animations/version/PdFmKT5K) | 1.12.7 | client | `notenoughanimations-fabric-1.12.7-mc1.20.1.jar` | `5e31920726dbf8a6d6427de0b7775bbc1f9d0d27` |
| [oωo (owo-lib)](https://modrinth.com/mod/owo-lib/version/zyOBB7J4) | 0.11.2+1.20 | both | `owo-lib-0.11.2+1.20.jar` | `be88938ca5df78271e64bc9f85c3575754f33e2a` |
| [Punchy!](https://modrinth.com/mod/punchy-fpa/version/LBL1DfsD) | 3.2b | client | `punchy-3.2b-fabric-1.20.1.jar` | `ca470d1a6318111298ec4ba60674cce6d71a67b9` |
| [Roughly Enough Items (REI)](https://modrinth.com/mod/rei/version/nYcMSS03) | 12.1.785+fabric | both | `RoughlyEnoughItems-12.1.785-fabric.jar` | `2423e7bbc26384e0f927ab81b513787b2d06b52e` |
| [Silk](https://modrinth.com/mod/silk/version/3H0nUJhq) | 1.10.1 | both | `silk-all-1.10.1.jar` | `db808d34e1a41e0216c3df6b612a4f6c604757a6` |
| [Simple Drills](https://modrinth.com/mod/simple-drills/version/bgbPC2st) | 1.5 | both | `Fabric-SimpleDrills-1.5.jar` | `2127f655b6a54a927772ced7989928a34bb88deb` |
| [Slide!](https://modrinth.com/mod/slide/version/1PD3TjdZ) | 1.0.6+1.20.1 | both | `slide-1.0.6+1.20.1.jar` | `0b93b0b241288e13b5885f77fa715c847b241557` |
| [Sodium](https://modrinth.com/mod/sodium/version/OihdIimA) | mc1.20.1-0.5.13-fabric | client | `sodium-fabric-0.5.13+mc1.20.1.jar` | `bcdbf37d9494e405cba210d7a80ed58e756297b5` |
| [Sound Physics Remastered](https://modrinth.com/mod/sound-physics-remastered/version/sCsWXt85) | fabric-1.20.1-1.5.1 | both | `sound-physics-remastered-fabric-1.20.1-1.5.1.jar` | `b06a2eb31bcfe3d98463d1323e4787ac2b378bff` |
| [Sounds](https://modrinth.com/mod/sound/version/EoAqSkiW) | 2.2.1+1.20.1-fabric | client | `Sounds-2.2.1+1.20.1+fabric.jar` | `f3acf84a8bf5249032a488bc8f0167d413583a59` |
| [stacc-api](https://modrinth.com/mod/stacc-api/version/kI6KyeqZ) | 1.7.0 | both | `stacc-1.7.0.jar` | `e644ef01d03ccb14e8097f2de71808b8e3ada5a7` |
| [Starlight (Fabric)](https://modrinth.com/mod/starlight/version/XGIsoVGT) | 1.1.2+1.20 | both | `starlight-1.1.2+fabric.dbc156f.jar` | `a03102cab439cbab5a1d7d72cd7c2b4976ddd421` |
| [TACZ Bullet Proof Enchant Add-on](https://modrinth.com/mod/tacz-bullet-proof-enchant-add-on/version/JLGDFXrH) | 1.0-1.20.1 | both | `bulletproofenchant-1.0-1.20.1 .jar` | `fabdd050cadbaeb4fe3f8be6998c2acfd5639091` |
| [TacZ Mesh Loader [TML]](https://modrinth.com/mod/tacz-mesh-loader/version/OWglyPef) | 0.2.1 | client | `tacz-mesh-loader-fabric-1.20.1-0.2.1.jar` | `6496dc718d46da87c9fcd690eda82122e7dce689` |
| [TaCZ: Refabricated](https://modrinth.com/mod/tacz-refabricated/version/Ma8Cqg9j) | 1.0.1-forge1.2.0-hotfix+mc1.20.1 | both | `tacz-refabricated-1.0.1-forge1.2.0-hotfix+mc1.20.1.jar` | `8fac3a59f25517e4ab6b7ce1bca4e6556fe22796` |
| [Terralith](https://modrinth.com/mod/terralith/version/WeYhEb5d) | 2.5.4 | both | `Terralith_1.20.x_v2.5.4.jar` | `79e1409b8db4ce86df9d6d6730f09c4bd8860a30` |
| [The lost cities](https://modrinth.com/mod/the-lost-cities-fabric/version/BiiXLcpZ) | 1.2.0 | both | `lostcities-1.2.0+1.20-1.20.1.jar` | `14bd8b68f563ae3b7931c6a7ef98f6d4911ecfe8` |
| [ToadLib](https://modrinth.com/mod/toadlib/version/xAoUP27h) | 1.3.7.1-1.20-1.20.1-fabric | both | `ToadLib-1.20-1.20.1-1.3.7.1.jar` | `7ffcfe7eab23fc063201e837e9095b25eaa1edd3` |
| [Tom's Simple Storage Mod](https://modrinth.com/mod/toms-storage/version/nvqkBIsD) | 1.20-1.7.1-fabric | both | `toms_storage_fabric-1.20-1.7.1.jar` | `adef379e843b6788f0743b035e4658e043baf2f5` |
| [Towns and Towers](https://modrinth.com/mod/towns-and-towers/version/7ZwnSrVW) | 1.12 | both | `Towns-and-Towers-1.12-Fabric+Forge.jar` | `5a28ec56457cf1bf154e993cf73dba0428a7921b` |
| [True Darkness Refabricated](https://modrinth.com/mod/true-darkness-refabricated/version/U3qOXes3) | 1.2.0 | both | `darkness-fabric-1.2.0+mc1.20.1.jar` | `a66cd997563f49fea9a517ec614bf7f5e7c1ee0d` |
| [TslatEntityStatus](https://modrinth.com/mod/tslatentitystatus/version/tbxujeBu) | 1.6.6 | both | `tslatentitystatus-fabric-1.20.1-1.6.6.jar` | `f13f40e33aeda699e89f302503592238ed52c0bb` |
| [VeinMiner](https://modrinth.com/mod/veinminer/version/KTrObKTw) | 2.0.4 | both | `Veinminer-2.0.4.jar` | `2c579a59210f7fb7b2c25c1b0332d559d4dba92b` |
| [Warfare Wings](https://modrinth.com/mod/warfare-wings/version/bURxiENh) | 1.1.4 | both | `warfare_wings-1.1.4-1.20.1-fabric.jar` | `a5e344bdb90ceea05d5d1a8eb0b427d762659c9c` |
| [When Dungeons Arise](https://modrinth.com/mod/when-dungeons-arise/version/Vd5XOXlj) | 2.1.57-1.20.1 | server | `DungeonsArise-1.20.1-2.1.57-fabric-release.jar` | `d0af8c6c8c79ac2e14bcd8527725dd2004c65fe9` |
| [Xaero's World Map](https://modrinth.com/mod/xaeros-world-map/version/rjV8OOdS) | fabric-1.20.1-1.47.0 | both | `xaeroworldmap-fabric-1.20.1-1.47.0.jar` | `eab3fd66485e245c824de40657877c41df5d247d` |
| [YetAnotherConfigLib (YACL)](https://modrinth.com/mod/yacl/version/dvS5DjUA) | 3.6.6+1.20.1-fabric | both | `yet_another_config_lib_v3-3.6.6+1.20.1-fabric.jar` | `dc5ac6c6c4d1e48e8e520b9a41b41e704e82cf55` |
| [YUNG's API](https://modrinth.com/mod/yungs-api/version/lscV1N5k) | 1.20-Fabric-4.0.6 | both | `YungsApi-1.20-Fabric-4.0.6.jar` | `8d39c739b534e7351e9fdabf045f171a4e45c98a` |
| [YUNG's Better Desert Temples](https://modrinth.com/mod/yungs-better-desert-temples/version/1Z9HNWpj) | 1.20-Fabric-3.0.3 | server | `YungsBetterDesertTemples-1.20-Fabric-3.0.3.jar` | `b8de6410b1ae57a49848f172d5310dc79e731b25` |
| [YUNG's Better Dungeons](https://modrinth.com/mod/yungs-better-dungeons/version/nidyvq2m) | 1.20-Fabric-4.0.4 | server | `YungsBetterDungeons-1.20-Fabric-4.0.4.jar` | `cb4ea32fe75c9dbcd62f6f3d3f912c1b79ac697a` |
| [YUNG's Better Jungle Temples](https://modrinth.com/mod/yungs-better-jungle-temples/version/6LPrzuB0) | 1.20-Fabric-2.0.5 | server | `YungsBetterJungleTemples-1.20-Fabric-2.0.5.jar` | `e0c5366159af63c1a0b110ce1a62750d3d75d978` |
| [YUNG's Better Mineshafts](https://modrinth.com/mod/yungs-better-mineshafts/version/qLnQnqXS) | 1.20-Fabric-4.0.4 | server | `YungsBetterMineshafts-1.20-Fabric-4.0.4.jar` | `dda3af404d6958f6fed882b8b4ae7827ac78944b` |
| [YUNG's Better Ocean Monuments](https://modrinth.com/mod/yungs-better-ocean-monuments/version/4c00pjbt) | 1.20-Fabric-3.0.4 | server | `YungsBetterOceanMonuments-1.20-Fabric-3.0.4.jar` | `e4e512ae388a57d4eb383657e52707c01283d7be` |
| [YUNG's Better Strongholds](https://modrinth.com/mod/yungs-better-strongholds/version/yV6hn0bB) | 1.20-Fabric-4.0.3 | server | `YungsBetterStrongholds-1.20-Fabric-4.0.3.jar` | `f7a5eb03935abe845c6691ae99ae42889fdd5da1` |
| [YUNG's Better Witch Huts](https://modrinth.com/mod/yungs-better-witch-huts/version/lYpHN3iF) | 1.20-Fabric-3.0.3 | server | `YungsBetterWitchHuts-1.20-Fabric-3.0.3.jar` | `2803abcf20bf150aa735faa409a23406da69415c` |

## Files outside mods

Mods alone don't rebuild the pack. These hold the tuning:

| Path in the instance | What it is | How to get it |
|---|---|---|
| `config/deadzone-common.toml` | all deadzone settings (patrols, loot, raids, recoil, money) | created on first start with the defaults in `Config.java`. Copy it to keep any tuning |
| `config/deadzone/shop.json` | shop prices and stock | created on first start from `src/main/resources/deadzone/shop_default.json` |
| `config/deadzone/bank.dat`, `ranks.dat`, `contracts.dat` | your money, ranks, stats and daily contracts | player progress, not pack setup. Copy them only to carry a profile over |
| `config/deadzone/deliveries.json`, `cases.json`, `world.lock` | market app deliveries waiting for you, your case history, and the "world open" marker | made at runtime, don't copy. The app itself is `deadzone-fabric/market` (run `install-shortcut.ps1` once to add it to the Start menu, needs Bun) |
| `config/minehop.json5` | movement tuning (`sv_friction` 0.5, `sv_accelerate` 0.16, ...) | copy it |
| `config/lostcities-server.toml`, `config/lostcities/profiles/towers.json` | `towers` city profile as default, sapling growth off | copy them |
| `config/tacz-common.toml` | bullets break glass and glass panes (`DestroyBlocks` lists the Fabric `#c:` glass tags; the default `#forge:` ones match nothing on Fabric) and don't ignite blocks (`IgniteBlock` false) | copy it |
| `config/tacz-*.toml` | TaCZ settings | copy them |
| `config/grapplemod.json`, `config/tslatentitystatus.json` | grapple and damage number settings (`defaultParticleLifespan` 20) | copy them |
| `tacz/` | gun packs: `tacz_default_gun`, `elitex_quality_guns`, `daffas`, `gucci_vuitton_attachment`, plus `tacz-pre.toml` | copy the whole folder. Gun stats are rewritten by `deadzone/tools/tune-guns.ts`, and the hit and kill sounds come from `deadzone/tools/sfx/wav2ogg.ts`, so a fresh gun pack needs both run again |
| (built into the deadzone jar) | skill, passive and movement sounds | made from `deadzone-fabric/sfx-pack-400` (the 400 Sounds Pack) by `deadzone/tools/sfx/pack.ts`, nothing to copy |
| `config/lambdynlights.toml` | `mode = "fast"` (fancy rebuilds chunks around every moving light) | set it in Mod Menu or copy it |
| `options.txt` | `renderDistance:12`, `simulationDistance:8`, `fovEffectScale:0.0`, `bobView:false`, `biomeBlendRadius:1`, clouds off, resource packs `fabric` and `punchy:punchy`; unused keybinds unbound (the bound ones are listed under Controls in `UPDATE.md`) | set these in Video Settings, or copy the file |

No resource packs, shader packs or datapacks are installed.

## Disabled mods

In `mods-disabled/`. The Modrinth app doesn't load them.

| Mod | Version | Side | File | SHA-1 | Why |
|---|---|---|---|---|---|
| [GPUBooster](https://modrinth.com/mod/gputape/version/LKcV4Zt9) | 1.1.1-1.20-1.20.1-fabric | client | `GPUBooster-1.20-1.20.1-1.1.1.jar` | `f697a754e4ac6a9e29ef2d7f95963fe7d2dc15d8` | caused a black square in scopes |
| [Iris Shaders](https://modrinth.com/mod/iris/version/s5eFLITc) | 1.7.6+1.20.1 | client | `iris-1.7.6+mc1.20.1.jar` | `880c0b9ce38bb4997645793407c1801df83f4233` | no shader packs installed, and it turned off Sodium's entity culling. Move it back to use shaders |
| [VeinMiner](https://modrinth.com/mod/veinminer/version/PSctVdKm) | 2.0.7+1.20.1 | both | `Veinminer-2.0.7.jar` | `4d0ce438d29eeb4cf6d2773ac120026221936df1` | crashed; 2.0.4 is used instead |
| [Xaero's Minimap](https://modrinth.com/mod/xaeros-minimap/version/PTqhBV8t) | fabric-1.20.1-26.6.0 | both | `xaerominimap-fabric-1.20.1-26.6.0.jar` | `6f51d266bac01f03d8d3a36d3a68c68cb6313ce8` | replaced by the compass bar |
