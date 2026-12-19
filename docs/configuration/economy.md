---
title: Economy
description: Vault money or items, and where sell prices come from.
sidebar:
  order: 3
---

```yaml
economy:
  mode: auto
  currency: EMERALD
  price-sources: [file, rexshop]
  sell-multiplier: 1.0
```

## mode

| Mode | Pays and charges with |
|---|---|
| `vault` | Vault money. Needs Vault and an economy plugin |
| `item` | The `currency` item. 1 balance = 1 item, only whole items are paid |
| `auto` | Vault when an economy is registered, the item otherwise |

The same mode pays seller and auto sell balances and charges level ups, upgrades and skins.

Servers that update from 1.x get `mode: item` written into their config, so sellers keep paying the same item as before. Change it to `vault` or `auto` when you are ready.

## price-sources

The first source with a price above 0 wins.

- `file` reads `prices.yml`.
- `rexshop` reads the sell prices from `plugins/RexShop/shop.yml` (RexShop's fixed prices; dynamic pricing is not applied). Items with a custom name or lore are never sold.

`sell-multiplier` multiplies every price. The seller also has its own per-level `multiplier` in `types/seller.yml`, so a level 1 seller can sell at 80% and a level 10 seller at 110%.

## Collecting

The balance button in the minion menu pays one minion. `/minions collect`, or the gold button in `/minions`, pays every minion the player owns. Picking a minion up pays its balance too.
