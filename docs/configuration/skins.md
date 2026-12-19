---
title: Skins
description: skins.yml and the skin menu.
sidebar:
  order: 5
---

Players pick a skin from the minion menu. A skin changes the armor and head of that one minion and stays on the item when it is picked up.

```yaml
skins:
  creeper:
    name: "<green>Creeper"
    icon: CREEPER_HEAD
    permission: ""        # empty = everyone
    cost: 2500            # paid once per minion, 0 = free
    types: []             # empty = every type
    helmet: CREEPER_HEAD
    chestplate: "LEATHER_CHESTPLATE:#5DBB3F"
    leggings: "LEATHER_LEGGINGS:#5DBB3F"
    boots: "LEATHER_BOOTS:#2C5E1E"
```

Leather pieces take a color after a colon. A helmet can also be `texture:<base64>` with the value from a head site, for a custom player head. Pieces you leave out come from the type file.

`rexminions.skin.*` unlocks every skin that has a permission. `default` always exists and uses the type file's armor.
