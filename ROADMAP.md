# Roadmap

This fork continues [BotanyPots](https://github.com/Darkhax-Minecraft/BotanyPots) by Darkhax on Minecraft 26.x.
It starts from Mike Reilly's unofficial 26.1 port ([mike-goldfinger/BotanyPots@26.1](https://github.com/mike-goldfinger/BotanyPots/tree/26.1)).

The list below triages the upstream tracker as of 2026-12-03: 70 open issues and 18 open pull requests.
Upstream PR authors are credited in the commit and the changelog wherever their work is adapted.

Status: **proposed**. Nothing below is final until the owner approves it.

## 1. Platform

| Item | Status |
|---|---|
| Minecraft 26.1.2, NeoForge + Fabric (base: Mike Reilly's port) | in progress |
| Minecraft 26.3, NeoForge + Fabric (upstream #525) | planned after 26.1.2 |
| Fix the documentation link (#479); point to this repo's docs | planned |

## 2. Bugs to fix

| Upstream | Problem | Plan |
|---|---|---|
| #524, #366, #322, #431 | Hopper pots try to push items into the block below every tick, because the export cooldown defaults to 0 and resets to 0. Pipes such as Integrated Tunnels, Modern Dynamics and Pipez make it worse. | Real cooldown plus exponential back-off when nothing moves. Adapt PR #499 by **Vonr**. |
| #165 | A crop that returns negative required growth ticks still "grows" and harvests every tick. | Treat a negative requirement as "cannot grow here". |
| #513 | Farmer's Delight rich soil cannot be tilled into rich soil farmland inside a pot. | Adopt PR #485 by **DarkBladeNemo**; convert it to 26.1 ingredient format. |
| #520 | Nether sprouts sit at 100% and never produce anything. | Investigate the block-derived crop and the drop/tool requirement. |
| #482 | JEI does not show that a drop needs silk touch or shears. | **Done.** Read from the loot table's `match_tool` conditions and shown in the drop tooltip. |
| #476 | Looking up "uses" of a botany pot in JEI shows nothing. | Register the pots as catalysts for the crop category. |
| #458, #421, #423 | The crop/soil recipe lookup runs on every tick and causes client lag. | **Already fixed.** Pots cache their crop and soil, `RecipeCache` is indexed by item, and pots sync only on change. |
| #452 | Botany pots cannot be added to block entity type tags (ProjectE and Gadgets blacklists). | **Not a bug.** All pots share the block entity type `botanypots:botany_pot`; the report tagged a block id. Document it. |
| #453 | `fabric.mod.json` depends on the wrong Fabric API id. | **Already fixed.** It depends on `fabric-api`. |
| #477 | Crash because the config file already exists. | **Verified fixed** on 26.1.2: the existing config is reused across launches. |

## 3. Features (needs approval)

| Upstream | Feature | Notes |
|---|---|---|
| #464, PR #466 by **MarcoSin42** | Right-click an empty pot with soil or a seed to put it in directly. | Small. The upstream PR targets 1.20.1, so it is a rewrite. |
| #341, #208, PR #435 by **PHIQW** | A redstone signal pauses a pot, or only its hopper output. | Config option, off by default so existing farms keep working. |
| #136 | Separate growth-time modifier for hopper pots. | Config option. |
| #381 | Crops grow faster when it rains. | Config option, off by default. |
| #114 | Hoppers and pipes can insert fertilizer. | Needs care so it does not become an infinite bonemeal sink. |
| #110 | Re-dye a pot in place. | Can be done with pot-interaction data. |
| #523, #486 | Show drop chances, and the effect of Fortune and Efficiency, in JEI. | |
| #364 | Group soils with the same modifier in JEI. | |
| #6, #7 | Soils that change drops; loot conditions on crop output. | Large API change. Deferred. |
| #422 | REI display. | Deferred. JEI is what the pack uses. |
| (owner request) | Automatic seed support: crops from any mod work in pots without data. | Medium. When data loads, reuse the `/botanypots dump missing_crops` detection (crop, bush, sapling, mushroom, cactus, coral and sculk blocks) to add block-derived crop recipes in memory. Real recipes from mods and data packs always win, and the `botanypots:crop_generator_ignores` tag opts items out. Behind a config option. Crops that need special soil, are more than one block tall or drop items from code instead of their loot table may need data or the ignore tag. |
| (found in testing) | Read the old 1.20 Botany Pots data format that some mods still ship. Croptopia (27 recipes) and Ars Magica Legacy (14) fail to load on 26.1.2 with "No key type" / "No key input". Converted copies of both mods' data now ship with the mod; a general reader would cover other mods too. | Accept drops without `type`, soils given as `{"block": ...}`, and `seed` in place of `input`, and log a one-line deprecation warning per mod. |

## 4. Mod compatibility data

These are data-only changes. Each is added only when the mod exists for 26.1.2.

| Upstream | Mod | Source |
|---|---|---|
| #391, #403, #493 | Mystical Agriculture and Agradditions | Mike Reilly's `datapacks/botany-mystical`. Fold it into the mod behind load conditions. |
| #500, PR #508 by **EIHEI2** | Biomes O' Plenty | Convert to 26.1 formats. |
| PR #491 by **DragonS0u1623** | Just Dire Things, Ars Nouveau, Roost Ultimate | Convert to 26.1 formats. |
| #417, #434, PR #419 by **RapidNutcracker** | Oh The Biomes We've Gone | 1.20.1 data; convert. |
| #424, #446, PR #420 by **RapidNutcracker** | Let's Do series | 1.20.1 data; convert. |
| PR #436 by **PHIQW** | Collector's Reap | 1.20.1 data; convert. |
| #437, #489, PR #445 by **Scorpin99** | Hexerei | |
| PR #455 by **brnbrd** | Delightful (cantaloupe soil) | |
| #339, #444, #483, #514, #521, #430, #495, #507 | Regions Unexplored, Rustic Delight, Cobblemon, Bountiful Fares, Avaritia Delight, Nature's Spirit, Twilight Forest, ATM10 | Only as these mods appear on 26.x. |

## 5. Translations

Adopt these and check them against the current lang keys:
PR #518 French by **programgames**, PR #509 Brazilian Portuguese by **PrincessStellar**, PR #487 Japanese by **Abbage230**,
PR #456 Spanish (es_es, es_mx) by **ArrivedBog593**, and PR #450 Czech by **RomanPlayer22**.

## 6. Not carried over

- Questions about writing datapacks or configs: #245, #397, #427, #449, #459, #480, #496, #502, #519, #522. A docs page will answer these.
- Reports against 1.16.5 or 1.20.1 that the 26.x code no longer matches: #174, #415, #448, #481, #488, #490, #498, #505.
- #510 (Sable rendering), #372 (Extended Drawers on Fabric), #526 (Pipez): reopen with a 26.x repro.
- PR #227 (1.16.5): obsolete.
