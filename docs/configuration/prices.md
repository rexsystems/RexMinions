---
title: Prices
description: How the seller prices items.
sidebar:
  order: 4
---

`prices.yml` is a map of material names to a price per item:

```yaml
prices:
  COBBLESTONE: 0.1
  DIAMOND: 40.0
```

A missing material is not sold. A price of 0 or below is ignored.

The seller removes a priced stack from the linked container, or from the minion's own storage when no container is linked, and adds `price * amount * level multiplier` to that minion's balance. The auto sell upgrade uses the same prices.

The owner clicks the balance button in the menu or runs `/minions collect`. With Vault the money is deposited; in item mode each whole number becomes one `economy.currency` item and the fraction stays on the minion. See [Economy](/rexminions/configuration/economy/), which also explains how RexShop prices are used.
