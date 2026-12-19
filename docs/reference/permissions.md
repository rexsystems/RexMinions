---
title: Permissions
description: Permission nodes shipped with RexMinions.
sidebar:
  order: 2
---

| Permission | Default | Description |
|---|---|---|
| `rexminions.use` | true | Place minions, open your own, `/minions` and `/minions collect` |
| `rexminions.upgrade` | true | Level up minions from the menu |
| `rexminions.give` | op | Give minion items |
| `rexminions.reload` | op | Reload the configuration |
| `rexminions.admin` | op | Open, pick up and list any minion, `stats`, `removeall` |
| `rexminions.limit.<n>` | | Highest granted `n` is how many minions that player may place |
| `rexminions.type.<type>` | | Needed to place that type when `settings.type-permissions` is true |
| `rexminions.skin.<id>` | | Whatever you set as `permission` on a skin |
| `rexminions.skin.*` | op | Every skin that has a permission |

Upgrades can each have their own `permission` in `config.yml`.
