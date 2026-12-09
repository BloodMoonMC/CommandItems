package dev.commanditems;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

final class CommandItemCommands implements CommandExecutor, TabCompleter {

    private static final String EDIT_PERMISSION = "command.item.create";
    private final CommandItemStorage storage;
    private final CommandItemSettings settings;
    private final CommandItemLanguage language;

    CommandItemCommands(CommandItemStorage storage, CommandItemSettings settings, CommandItemLanguage language) {
        this.storage = storage;
        this.settings = settings;
        this.language = language;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission(EDIT_PERMISSION)) {
            language.send(sender, "no-edit-permission");
            return true;
        }
        if (args.length == 0) {
            sendUsage(sender);
            return true;
        }

        return switch (args[0].toLowerCase(Locale.ROOT)) {
            case "add" -> addCommand(sender, args);
            case "clear" -> clearCommands(sender, args);
            case "setconsumable" -> setConsumable(sender, args);
            case "setcooldown" -> setCooldown(sender, args);
            case "stats" -> showStats(sender, args);
            default -> {
                sendUsage(sender);
                yield true;
            }
        };
    }

    private boolean addCommand(CommandSender sender, String[] args) {
        Player player = requirePlayer(sender);
        if (player == null) {
            return true;
        }
        if (args.length < 2) {
            language.send(player, "usage-add");
            return true;
        }

        ItemStack heldItem = player.getInventory().getItemInMainHand();
        if (heldItem.getType().isAir()) {
            language.send(player, "invalid-held-item");
            return true;
        }

        CommandItemStorage.StoredCommand parsed = parseCommand(String.join(" ", Arrays.copyOfRange(args, 1, args.length)));
        if (parsed == null) {
            language.send(player, "invalid-command-length", "max", CommandItemStorage.MAX_COMMAND_LENGTH);
            return true;
        }
        if (settings.isBlacklisted(parsed.command())) {
            language.send(player, "blacklisted-command");
            return true;
        }

        if (storage.isMarked(heldItem)) {
            if (!storage.append(heldItem, parsed)) {
                language.send(player, "add-command-failed", "max", CommandItemStorage.MAX_COMMANDS);
                return true;
            }
            player.getInventory().setItemInMainHand(heldItem);
            language.send(player, "command-added");
        } else {
            player.getInventory().setItemInMainHand(storage.create(heldItem, parsed));
            language.send(player, "item-became-command-item");
        }
        return true;
    }

    private boolean clearCommands(CommandSender sender, String[] args) {
        Player player = requirePlayer(sender);
        if (player == null) {
            return true;
        }
        if (args.length != 1) {
            language.send(player, "usage-clear");
            return true;
        }

        ItemStack heldItem = player.getInventory().getItemInMainHand();
        if (heldItem.getType().isAir()) {
            language.send(player, "invalid-held-item");
            return true;
        }
        if (!storage.clear(heldItem)) {
            language.send(player, "not-command-item");
            return true;
        }

        player.getInventory().setItemInMainHand(heldItem);
        language.send(player, "clear-success");
        return true;
    }

    private boolean setConsumable(CommandSender sender, String[] args) {
        Player player = requirePlayer(sender);
        if (player == null) {
            return true;
        }
        if (args.length != 2 || !(args[1].equalsIgnoreCase("true") || args[1].equalsIgnoreCase("false"))) {
            language.send(player, "usage-setconsumable");
            return true;
        }

        ItemStack heldItem = player.getInventory().getItemInMainHand();
        if (heldItem.getType().isAir() || !storage.isMarked(heldItem)) {
            language.send(player, "not-command-item");
            return true;
        }

        boolean consumable = Boolean.parseBoolean(args[1]);
        if (!storage.setConsumeOne(heldItem, consumable)) {
            language.send(player, "invalid-command-item-data");
            return true;
        }
        player.getInventory().setItemInMainHand(heldItem);
        language.send(player, "setconsumable-success", "consumable", consumable);
        return true;
    }

    private boolean setCooldown(CommandSender sender, String[] args) {
        Player player = requirePlayer(sender);
        if (player == null) {
            return true;
        }
        if (args.length != 2) {
            language.send(player, "usage-setcooldown");
            return true;
        }

        long seconds;
        try {
            seconds = Long.parseLong(args[1]);
        } catch (NumberFormatException exception) {
            language.send(player, "cooldown-not-whole-number");
            return true;
        }
        if (seconds < 0 || seconds > CommandItemStorage.MAX_COOLDOWN_SECONDS) {
            language.send(player, "cooldown-out-of-range", "max", CommandItemStorage.MAX_COOLDOWN_SECONDS);
            return true;
        }

        ItemStack heldItem = player.getInventory().getItemInMainHand();
        if (heldItem.getType().isAir() || !storage.isMarked(heldItem)) {
            language.send(player, "not-command-item");
            return true;
        }
        if (!storage.setCooldownSeconds(heldItem, seconds)) {
            language.send(player, "invalid-command-item-data");
            return true;
        }

        player.getInventory().setItemInMainHand(heldItem);
        if (seconds == 0) {
            language.send(player, "cooldown-disabled");
        } else {
            language.send(player, "cooldown-set", "seconds", seconds);
        }
        return true;
    }

    private boolean showStats(CommandSender sender, String[] args) {
        Player player = requirePlayer(sender);
        if (player == null) {
            return true;
        }
        if (args.length != 1) {
            language.send(player, "usage-stats");
            return true;
        }

        ItemStack heldItem = player.getInventory().getItemInMainHand();
        if (heldItem.getType().isAir() || !storage.isMarked(heldItem)) {
            language.send(player, "not-command-item");
            return true;
        }
        var dataOptional = storage.read(heldItem);
        if (dataOptional.isEmpty()) {
            language.send(player, "invalid-command-item-data");
            return true;
        }

        CommandItemStorage.CommandItemData data = dataOptional.get();
        language.send(player, "stats-item", "material", heldItem.getType().name().toLowerCase(Locale.ROOT));
        language.send(player, "stats-consumable", "consumable", data.consumeOne());
        language.send(player, "stats-cooldown", "seconds", data.cooldownSeconds());
        language.send(player, "stats-commands-header");
        for (int index = 0; index < data.commands().size(); index++) {
            CommandItemStorage.StoredCommand stored = data.commands().get(index);
            String executor = stored.asConsole() ? "console" : "player";
            language.send(player, "stats-command",
                    "index", index + 1,
                    "executor", executor,
                    "command", stored.command());
        }
        return true;
    }

    private CommandItemStorage.StoredCommand parseCommand(String input) {
        String command = input.strip();
        boolean asConsole = command.regionMatches(true, 0, "c:", 0, 2);
        if (asConsole) {
            command = command.substring(2).strip();
        }
        if (command.startsWith("/")) {
            command = command.substring(1).strip();
        }
        if (command.isBlank() || command.length() > CommandItemStorage.MAX_COMMAND_LENGTH
                || command.indexOf('\n') >= 0 || command.indexOf('\r') >= 0) {
            return null;
        }
        return new CommandItemStorage.StoredCommand(command, asConsole);
    }

    private Player requirePlayer(CommandSender sender) {
        if (sender instanceof Player player) {
            return player;
        }
        language.send(sender, "player-only");
        return null;
    }

    private void sendUsage(CommandSender sender) {
        language.send(sender, "help-header");
        language.send(sender, "help-add");
        language.send(sender, "help-clear");
        language.send(sender, "help-setconsumable");
        language.send(sender, "help-setcooldown");
        language.send(sender, "help-stats");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission(EDIT_PERMISSION)) {
            return List.of();
        }
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            return List.of("add", "clear", "setconsumable", "setcooldown", "stats").stream()
                    .filter(value -> value.startsWith(prefix))
                    .toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("setconsumable")) {
            String prefix = args[1].toLowerCase(Locale.ROOT);
            return List.of("true", "false").stream().filter(value -> value.startsWith(prefix)).toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("setcooldown")) {
            String prefix = args[1];
            return List.of("0", "5", "10", "30", "60").stream()
                    .filter(value -> value.startsWith(prefix))
                    .toList();
        }
        return List.of();
    }
}