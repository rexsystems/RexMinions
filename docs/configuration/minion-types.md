---
title: Minion types
description: The type files under plugins/RexMinions/types.
sidebar:
  order: 2
---

Each type has its own file. The id is the file name without `.yml`. Add a file to make a new type; `kind:` says which job it does (it defaults to the file name).

| Kind | Job |
|---|---|
| `slayer` | Kills mobs in range. Drops go into storage or the linked chest |
| `miner` | Breaks blocks listed under `generators` |
| `collector` | Picks up item entities in range |
| `fisher` | Catches from its loot table when water is in range |
| `farmer` | Harvests mature crops, melons, pumpkins, and the top of sugar cane, cactus and bamboo |
| `seller` | Sells the linked chest or its own storage into its balance |
| `lumber` | Breaks logs that touch leaves, and can replant |

## Shared keys

```yaml
enabled: true
name: Miner
item-name: "<gray>Miner Minion <dark_gray>[{level}]"
material: IRON_PICKAXE
helmet: IRON_HELMET
chestplate: "LEATHER_CHESTPLATE:#6E6E6E"
leggings: ""
boots: ""
hand: IRON_PICKAXE
lore:
  - "<gray>Level: <white>{level}"
  - "{upgrades}"
levels:
  1: {speed-ticks: 60, range: 2, storage: 9, cost: 0}
  2: {speed-ticks: 54, range: 2, storage: 9, cost: 2500}
```

Lore tokens: `{level}`, `{max-level}`, `{range}`, `{speed}` (ticks), `{seconds}`, `{slots}`, `{actions}`, `{multiplier}`, `{type}`. A line with `{upgrades}` shows the bought upgrades and is hidden when there are none.

`helmet`, `chestplate`, `leggings`, `boots` and `hand` dress the armor stand. Leather takes a color (`LEATHER_BOOTS:#3B2612`), a helmet can be `texture:<base64>`. The tool from the menu replaces `hand`.

## levels

| Key | Meaning |
|---|---|
| `speed-ticks` | Ticks between work. 20 ticks = 1 second |
| `range` | Radius in blocks. Max 32 |
| `storage` | Storage slots at this level. 0 = `settings.storage-size` |
| `cost` | Price to upgrade to this level in the menu. `0` = free, `-1` = can't be bought (give it with a command) |
| `multiplier` | Seller only: sell price multiplier |

## Slayer

```yaml
targets: hostile     # hostile, passive, all or list
target-list: []      # entity types for targets: list, e.g. [COW, BLAZE]
skip-named: true
skip-babies: true
keep-xp: true        # false removes the XP orbs
```

Tamed mobs, players, armor stands and other minions are never hit.

## Fisher

```yaml
loot:
  - {item: COD, weight: 60}
  - {item: NAME_TAG, weight: 1, treasure: true}
```

Luck of the Sea on the tool multiplies the weight of treasure entries.

## Collector

`whitelist: [DIAMOND, IRON_INGOT]` picks up only those items. Empty picks up everything.

## Lumber

`leave-bottom: true` keeps the lowest log. `replant: true` places a sapling when the bottom log is broken.
