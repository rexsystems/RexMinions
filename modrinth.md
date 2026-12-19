# RexMinions

Placeable minions for skyblock, prison and survival servers. Paper, Purpur and Folia 1.21+, Java 21.

## Features

- Miner, lumber, farmer, fisher, slayer, collector and seller, plus your own types from `types/`
- 10 levels per type, bought in the minion menu with Vault money or items
- Upgrades: auto smelt, compactor, auto sell, super storage
- Fuel with speed boosts, skins with permissions and prices
- Drops go into the minion storage or a linked chest; the minion stops when full instead of dropping items
- Status above the head, arm swing animation, `/minions` overview with collect-all
- Sell prices from `prices.yml` or RexShop
- WorldGuard, SuperiorSkyblock2 and BentoBox checks, PlaceholderAPI placeholders
- All saves on a background thread, chunk cap, optional player-nearby check

## Commands

| Command | Description | Permission |
|---|---|---|
| `/minions` | Your minions and collect-all | `rexminions.use` |
| `/minions collect` | Collect every balance | `rexminions.use` |
| `/minions list [player]` | List minions | `rexminions.use` |
| `/minions give <player> <type> [level] [amount]` | Give minion items | `rexminions.give` |
| `/minions stats` | Server totals | `rexminions.admin` |
| `/minions removeall <player>` | Remove a player's minions | `rexminions.admin` |
| `/minions reload` | Reload files | `rexminions.reload` |

## Permissions

| Permission | Default | Description |
|---|---|---|
| `rexminions.use` | true | Place minions and open them |
| `rexminions.upgrade` | true | Level up minions in the menu |
| `rexminions.give` | op | Give minion items |
| `rexminions.reload` | op | Reload the configuration |
| `rexminions.admin` | op | Manage any minion |
| `rexminions.limit.<n>` | | Place up to n minions |
| `rexminions.type.<type>` | | Place that type, when type permissions are on |
| `rexminions.skin.*` | op | Every locked skin |

Documentation: https://docs.rexsystems.me/rexminions/
