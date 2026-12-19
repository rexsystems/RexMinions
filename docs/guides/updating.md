---
title: Updating from 1.x
description: What happens to a 1.x server on 2.0.
sidebar:
  order: 3
---

Placed minions, their storage, tool, link and balance are kept. `minions.db` gets new columns the first time 2.0 starts; nothing is removed.

`config.yml` is backed up, then:

- `economy.mode` is set to `item` and `economy.currency` to your old `settings.currency`, so sellers keep paying the same item.
- The menu moves to the new 5 row layout; old `gui.slots` are replaced.
- New sections (`economy`, `fuel`, `upgrades`, `nametag`) are added.

Your type files are not touched, so minions keep their 3 levels and nothing can be bought in the menu. The log says so for each file. To get the 10 level defaults with costs and storage, delete the files in `types/` and run `/minions reload`, or add `storage:` and `cost:` to your levels.
