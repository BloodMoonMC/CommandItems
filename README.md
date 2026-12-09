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
| `/commanditems add <command...>` | Turns the item in your main hand into a command item and adds the command. On an existing command item, appends the command to its sequence. Supports the `c:` prefix to run that command as console. |
| `/commanditems clear` | Removes all command-item data from the held item. |
| `/commanditems setconsumable <true|false>` | Enables or disables consuming exactly one item per use. Off by default. |
| `/commanditems setcooldown <seconds>` | Sets a per-player cooldown in seconds for the held command item. Use `0` to disable it. |
| `/commanditems stats` | Shows whether the held item is consumable, its cooldown, and lists its commands and execution modes. |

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

Cooldowns are tracked in memory per player and per command-item identity. Copies of the same configured item share that identity, so using one copy starts the cooldown for the player's other copies too. Independently configured items receive different identities, even if their commands match. Cooldown state clears when the server restarts; the configured duration remains on the item. A cooldown is checked before consumption or command execution, so an item blocked by cooldown does neither.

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

## Language messages

All chat messages sent by the plugin can be customized in `/plugins/CommandItems/lang.yml`. The file is created with the current default wording on first startup. Missing keys fall back to the bundled default message. Restart the server after editing it.

Message values can use `{placeholder}` tokens where applicable. Available dynamic tokens include `{max}`, `{seconds}`, `{consumable}`, `{material}`, `{index}`, `{executor}`, and `{command}`. The bundled `lang.yml` lists the supported tokens next to the messages that use them.