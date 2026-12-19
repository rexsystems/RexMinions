<p align="center">
  <img src=".github/icon.png" alt="RexMinions" width="128" height="128">
</p>

<h1 align="center">RexMinions</h1>

<p align="center">
  Placeable minions with levels, upgrades, fuel, skins and auto sell, for Paper, Purpur and Folia.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Minecraft-1.21%2B-62B47A?style=for-the-badge" alt="Minecraft 1.21+">
  <img src="https://img.shields.io/badge/Java-21-blue?style=for-the-badge&logo=openjdk&logoColor=white" alt="Java 21">
  <img src="https://img.shields.io/badge/Folia-supported-orange?style=for-the-badge" alt="Folia supported">
</p>

## Features

- **Seven jobs:** miner, lumber, farmer, fisher, slayer, collector and seller. Add your own types by dropping a file in `types/` with `kind: miner` (or any other job)
- **10 levels per type** with range, speed and storage. Players upgrade placed minions from the menu with Vault money or items
- **Upgrades:** auto smelt (server furnace recipes), compactor (9 ingots into a block), auto sell and super storage, bought once per minion and kept on the item
- **Fuel:** coal, blaze rods, nether stars and anything you add, each with its own duration and speed boost
- **Skins:** mob heads, colored leather or any custom head texture, with permissions and prices
- **Economy:** Vault money or an item, prices from `prices.yml` or straight from RexShop
- **Slayer** keeps the drops in storage, can farm animals or a list of mobs, skips named mobs and babies, and can remove XP orbs
- **Farmer** also harvests sugar cane, cactus and bamboo. **Fisher** has a weighted loot table with treasure and Luck of the Sea
- **Status above the head:** storage full, no fuel, needs a tool, sleeping. The minion stops when it is full instead of spilling items
- **Animations:** the minion turns to what it works on and swings its arm
- **/minions** menu with every minion you own and one button to collect every balance
- **Built for big servers:** every database write runs on a background thread in batches, a per-chunk cap, an optional "player nearby" check, scans spread over ticks, and no entity searches on a normal tick
- **Protection:** WorldGuard, SuperiorSkyblock2 and BentoBox (members only)
- PlaceholderAPI placeholders, bStats, and a database that upgrades itself from 1.x without losing a minion

## Requirements

- Java 21
- Paper, Purpur or Folia 1.21+
- Optional: Vault, PlaceholderAPI, WorldGuard, SuperiorSkyblock2, BentoBox, RexShop

## Install

1. Put the jar in `plugins/`
2. Restart
3. Edit `plugins/RexMinions/config.yml`, `prices.yml`, `skins.yml` and the files in `types/`
4. Run `/minions reload`

## Commands

| Command | Permission |
|---|---|
| `/minions` | `rexminions.use` |
| `/minions collect` | `rexminions.use` |
| `/minions list [player]` | `rexminions.use` |
| `/minions give <player> <type> [level] [amount]` | `rexminions.give` |
| `/minions stats` | `rexminions.admin` |
| `/minions removeall <player>` | `rexminions.admin` |
| `/minions reload` | `rexminions.reload` |

Aliases: `/rexminions`, `/rminion`, `/minion`

## Documentation

The pages in [docs/](docs/index.md) drop into a Starlight site at `src/content/docs/rexminions/`. Paste `docs/sidebar.mjs` into the site sidebar.

Full docs: [https://docs.rexsystems.me/rexminions/](https://docs.rexsystems.me/rexminions/)

## License

Licensed under the [GNU Affero General Public License v3.0](LICENSE).
