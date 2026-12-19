---
title: Settings
description: Keys in config.yml.
sidebar:
  order: 1
---

`config.yml` holds the shared settings, economy, fuel, upgrades, the nametag, the menus, sounds and messages. Type files, `prices.yml` and `skins.yml` are separate.

When a start or reload adds keys that your file is missing, RexMinions copies `config.yml` to `config.yml.bak.<timestamp>` first. Values you already set stay as they are.

## settings

| Key | Default | Meaning |
|---|---|---|
| `enabled` | `true` | When false, placed minions stay but do nothing |
| `default-limit` | `5` | Used when the player has no `rexminions.limit.<n>` node |
| `chunk-limit` | `8` | Most minions in one chunk, for all players together. `0` = no limit |
| `type-permissions` | `false` | When true, placing a type also needs `rexminions.type.<type>` |
| `disabled-worlds` | `[]` | Worlds where minions can't be placed. Minions already there sleep |
| `actions-per-tick` | `4` | Kills, breaks, pickups, catches, harvests or sales one minion may do on its tick. 0-64 |
| `blocks-per-tick` | `512` | Block positions one minion inspects on its tick. The scan continues next time |
| `link-distance` | `8` | How far a chest, trapped chest or barrel may be. Max 32 |
| `storage-size` | `27` | Storage slots when the level has no `storage` value. 9-54 |
| `drop-overflow` | `true` | Items gathered in the tick the storage fills up are dropped (true) or lost (false). After that the minion stops with "Storage full" |
| `replant` | `true` | Farmer resets a mature crop instead of breaking it |
| `use-durability` | `true` | Damage the menu tool once per tick that did work. Unbreaking can skip a hit |
| `require-tool` | `false` | Miner, lumber and farmer need a tool before they work |
| `fortune` / `looting` | `true` | When false, that enchant on the tool is ignored |
| `efficiency-ticks` | `4` | Ticks removed from the period for each Efficiency level |
| `minimum-ticks` | `10` | The period never goes below this, fuel included |
| `require-player-within` | `0` | A minion only works while a player is this many blocks away. `0` = whenever its chunk is loaded |
| `save-interval-seconds` | `30` | How often changed minions are written to `minions.db`, on a background thread. Shutdown always saves |
| `entity` | `armor_stand` | `armor_stand` or `marker`. A marker has no armor and no animation |
| `small-armor-stand` | `true` | Small armor stands. 1.x configs keep `false` |
| `show-name` | `true` | Show the nametag |
| `animation` | `true` | Swing the arm and turn toward the block or mob being worked on |

## nametag

`nametag.format` is the text above the minion. `{name}`, `{level}`, `{owner}` and `{status}` are filled in. `nametag.status.<status>` is what `{status}` becomes: `working`, `idle`, `paused`, `storage-full`, `no-fuel`, `needs-tool`, `no-player-nearby`. The name is only sent to players again when it changes.

## gui

The minion menu is 5 rows. `gui.slots` places `info`, `tool`, `fuel`, `level`, `skin`, `link`, `storage`, `balance`, `stats`, `auto-smelt`, `compactor`, `auto-sell`, `super-storage` and `pickup`. Every text in the menus is in this section.

The tool and fuel slots take items. Shift click from your inventory puts fuel into the fuel slot and tools into the tool slot. Right click the link button to unlink.

Only one player can have a minion's menu open at a time.

## sounds

`place`, `pickup`, `error`, `link`, `upgrade` and `collect` take Bukkit sound names. Blank plays nothing.
