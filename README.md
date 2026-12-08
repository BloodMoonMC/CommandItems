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
| `/commanditems createhand <command...>` | Turns the item already in your main hand into a command item without changing its type or amount. Supports the `c:` console prefix. If the held stack has more than one item, the whole stack receives the command-item data. |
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

## Configuration

The plugin creates `/plugins/CommandItems/config.yml` on first startup:

```yaml
# Total attempts per command, including the first attempt.
# Values must be between 1 and 10; larger values are clamped to 10.
max-attempts: 3

blacklisted-commands:
  - op
  - lp
```

Retries occur only when dispatch cannot find a command or when its executor throws an unhandled exception. A command that executes and reports its own logical failure cannot be reliably detected by the plugin, so it is not retried. Retries are synchronous and can repeat side effects if an executor changes state before throwing. Blacklist entries are command roots, matched case-insensitively after ignoring a leading slash and namespace (for example, `minecraft:op` matches `op`). Blacklisted commands are rejected when creating/appending and skipped at use time, including on existing items. Restart the server after editing this configuration.