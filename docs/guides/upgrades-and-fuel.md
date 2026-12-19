---
title: Upgrades and fuel
description: Levels, the four upgrades, and fuel.
sidebar:
  order: 2
---

## Levels

The experience bottle in the menu upgrades the minion to the next level for that level's `cost`. The button shows what changes: range, speed and storage. The level stays on the item when the minion is picked up. Players need `rexminions.upgrade` (true by default).

## Upgrades

Bought once per minion in the menu and kept on the item.

| Upgrade | What it does |
|---|---|
| `auto-smelt` | Smelts what is gathered using the server's own furnace recipes (raw ores, cobblestone, sand, ...). Logs are left alone |
| `compactor` | Turns 9 ingots, gems, crops or raw ores (4 for quartz, clay, glowstone, ...) into their block in storage |
| `auto-sell` | Sells the storage into the minion balance when it fills up. Uses `economy.price-sources` |
| `super-storage` | Adds `extra-slots` storage slots, up to 54 |

Each has `enabled`, `cost`, an optional `permission`, `icon`, `name` and `lore` under `upgrades:` in `config.yml`.

## Fuel

Put fuel in the fuel slot. The minion burns one item at a time while it really works (not while its menu is open, while it is full, or while nobody is near). Each fuel has a duration and a speed multiplier:

```yaml
fuel:
  enabled: true
  required: false
  items:
    COAL: {seconds: 300, speed: 1.1}
    NETHER_STAR: {seconds: 86400, speed: 2.0}
```

With `required: true`, a minion with no fuel stops and shows "No fuel".
