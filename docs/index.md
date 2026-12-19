---
title: RexMinions
description: Placeable minions with levels, upgrades, fuel, skins and auto sell for Paper, Purpur and Folia.
---

RexMinions adds placeable workers for skyblock, prison and survival servers. A player places a minion item, an armor stand appears and repeats one job: mining, chopping, farming, fishing, killing mobs, picking up items or selling.

Each minion levels up from its own menu, takes fuel to work faster, buys upgrades (auto smelt, compactor, auto sell, super storage) and can wear a skin. Everything it gathers goes into its own storage or a linked chest.

Minions only work while their chunk is loaded. They run on their own region scheduler, so they work on Folia too, and every database write happens on a background thread.

## Files

```
plugins/RexMinions/
  config.yml      settings, economy, fuel, upgrades, nametag, menus, sounds, messages
  prices.yml      sell prices (RexShop prices can be used too)
  skins.yml       skins players can pick in the minion menu
  minions.db      placed minions (SQLite)
  types/
    slayer.yml  miner.yml  collector.yml  fisher.yml
    farmer.yml  seller.yml  lumber.yml
```

A type file, `prices.yml` and `skins.yml` are written from the jar only when the file is missing. Any extra `.yml` in `types/` becomes a new minion type; `kind: miner` (or another built-in job) picks what it does.

## Next

- [Installation](/rexminions/getting-started/installation/)
- [Upgrades and fuel](/rexminions/guides/upgrades-and-fuel/)
- [Economy](/rexminions/configuration/economy/)
- [Updating from 1.x](/rexminions/guides/updating/)
