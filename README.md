# CommandItems

A lightweight Paper plugin for item-bound command sequences. Command metadata is stored on each item stack using Paper's persistent data container; item uses are handled by one right-click event listener, with no repeating tasks or inventory scans.

## Build

Requires JDK 25 or newer. Build the plugin with:

```sh
./gradlew build
```

The plugin JAR is written to `build/libs/CommandItems-1.0.0.jar`.

## Commands

All editing commands require `command.item.create` and operate on your main-hand item unless noted.

| Command | Behavior |
| --- | --- |
| `/createitem <material> <command...>` | Gives you one command item with its first player-executed command. |
| `/applycommand <command...>` | Appends a player-executed command to the held command item. |
| `/applycommand c:<command...>` | Appends a command that runs as console. The `c:` prefix applies only to this command. |
| `/info` | Lists the held item's command sequence and consume setting. |
| `/consumeitem on\|off` | Enables or disables consuming exactly one item for each use. Off by default. |
| `/clearcommands` | Removes this plugin's command-item metadata from the held item. |

Commands execute in insertion order. If one fails or a console command is skipped for lack of permission, subsequent commands are still considered. Recognized command items trigger on main-hand right-click only and suppress the held item's normal right-click action.

## Placeholders

Placeholders are expanded for the player who used the item, including in commands executed as console:

| Placeholder | Value |
| --- | --- |
| `%player%` | Player name |
| `%uuid%` | Player UUID |
| `%world%` | Current world name |
| `%x%`, `%y%`, `%z%` | Block coordinates |
| `%location%` | Block coordinates as `x y z` |
| `%health%` | Health rounded to the nearest integer |
| `%food%` | Food level |
| `%gamemode%` | Lowercase gamemode name |
| `%exp%` | Total experience points |

## Permissions

| Permission | Default | Purpose |
| --- | --- | --- |
| `command.item.create` | Operators | Create, inspect, and edit command items |
| `command.item.use` | Everyone | Use command items |
| `command.item.use.console` | Operators | Allow console commands from command items |

Item-bound data travels with copies and transfers that preserve item metadata. A shop that strips or reconstructs custom item data may need to be configured to preserve it.