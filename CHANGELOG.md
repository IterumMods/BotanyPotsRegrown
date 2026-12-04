# Changelog

## Unreleased (26.1.2)

- The fork starts as Botany Pots Regrown, a continuation of Botany Pots by Darkhax.
- It is based on Mike Reilly's unofficial 26.1 port (26.1.2.3), which brought NeoForge and Fabric support for
  Minecraft 26.1 – 26.1.2.
- Added [ROADMAP.md](ROADMAP.md), which triages the open upstream issues and pull requests.

### Fixes

- Hopper pots no longer try to push their storage into the block below on every tick, which caused lag with pipes and
  full inventories (upstream #524, #366, #322, #431). They now wait `hopper_export_cooldown` ticks (default 8). While
  nothing can be moved, the wait doubles up to `hopper_export_max_cooldown` (default 128). The back-off idea comes from
  upstream PR #499 by **Vonr**.
- A crop that cannot grow, because of a negative growth time or growth modifiers that add up to zero or less, no
  longer harvests on every tick (upstream #165).
- Nether sprouts and small dripleaf now drop without shears (upstream #520).
- Farmer's Delight rich soil can be tilled into rich soil farmland inside a pot (upstream #513). Adapted from upstream
  PR #485 by **DarkBladeNemo**.
- Looking up the uses of a terracotta botany pot or hopper pot in JEI now shows what it can grow (upstream #476).
- JEI now shows when a drop needs a particular tool in the pot's tool slot, such as Silk Touch for the whole melon
  block (upstream #482). Hover the drop on the Crops page to see it. The requirement is read from the loot table's
  `match_tool` conditions.

### Checked and closed

- Client lag from recipe lookups (upstream #458, #421, PR #423): the pot caches its crop and soil, the recipe cache is
  indexed by item, and pots sync only when their contents change. The 1.18 and 1.20 causes are gone.
- Botany pots in block entity type tags (upstream #452): every pot uses the single block entity type
  `botanypots:botany_pot`. Tag that id, not a pot's block id.
- Fabric dependency id (upstream #453): `fabric.mod.json` already depends on `fabric-api`.
- Config crash when `botanypots.json` already exists (upstream #477): fixed in Prickle; the config is reused across
  launches.

### Compatibility

- Croptopia's 27 fruit and nut trees, and Ars Magica Legacy's 5 plants, 8 ore soils and witchwood soil, now grow in pots.
  Both mods still ship data in the old 1.20 Botany Pots format, which fails to load on 1.21.1 and later. Botany Pots
  Regrown now includes converted copies with the same growth times and drops. Each loads only when its mod is installed.
  The old files in those mods still log parse errors; they are harmless.
