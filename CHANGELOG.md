# Changelog

## Unreleased (26.3)

- Builds for Minecraft 26.3 on NeoForge and Fabric (upstream #525), with Bookshelf 26.3.0.4, Prickle 26.3.0.2 and JEI 31.
  A NeoForge 26.3 server starts with every Botany Pots recipe and loot table loading cleanly; it is not play-tested
  in a client yet.
- Adapted to the 26.3 API: `BlockPredicate` moved to `net.minecraft.advancements.predicates`, the block sheet render
  types were removed from `Sheets`, `Block.codec()` and the `FriendlyByteBuf` list helpers were removed, and
  `CommandSourceStack`, `EntityType.loadEntityRecursive` and Bookshelf's `MapCodecs.BLOCK_STATE_MAP_CODEC` changed.
- Block states in recipe data keep the existing `block` and `properties` format. Bookshelf's 26.3 codec now expects
  vanilla's `id` key, so Botany Pots carries its own block state codec.
- The recipe cache is cleared when 26.3 finishes loading recipes. The recipe manager is no longer a reload listener
  there.
- Converted all 231 built-in loot tables to the 26.3 loot format, which replaces `conditions` and `functions` with
  `condition` and `modifier`. In the old format, tables such as grass and ferns failed validation with "Unreachable
  entry".
  Add-on data packs that still use the old loot format need the same conversion.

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

### Compatibility

- Croptopia's 27 fruit and nut trees, and Ars Magica Legacy's 5 plants, 8 ore soils and witchwood soil, now grow in pots.
  Both mods still ship data in the old 1.20 Botany Pots format, which fails to load on 1.21.1 and later. Botany Pots
  Regrown now includes converted copies with the same growth times and drops. Each loads only when its mod is installed.
  The old files in those mods still log parse errors; they are harmless.
