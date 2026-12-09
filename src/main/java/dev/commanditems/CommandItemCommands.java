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
    private static final String PREFIX = "[CommandItems] ";

    private final CommandItemStorage storage;
    private final CommandItemSettings settings;

    CommandItemCommands(CommandItemStorage storage, CommandItemSettings settings) {
        this.storage = storage;
        this.settings = settings;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission(EDIT_PERMISSION)) {
            sender.sendMessage(PREFIX + "You do not have permission to edit command items.");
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
            player.sendMessage(PREFIX + "Usage: /commanditems add <command...>");
            return true;
        }

        ItemStack heldItem = player.getInventory().getItemInMainHand();
        if (heldItem.getType().isAir()) {
            player.sendMessage(PREFIX + "You are not holding a valid item.");
            return true;
        }

        CommandItemStorage.StoredCommand parsed = parseCommand(String.join(" ", Arrays.copyOfRange(args, 1, args.length)));
        if (parsed == null) {
            player.sendMessage(PREFIX + "The command is empty or exceeds "
                    + CommandItemStorage.MAX_COMMAND_LENGTH + " characters.");
            return true;
        }
        if (settings.isBlacklisted(parsed.command())) {
            player.sendMessage(PREFIX + "That command is blacklisted in config.yml.");
            return true;
        }

        if (storage.isMarked(heldItem)) {
            if (!storage.append(heldItem, parsed)) {
                player.sendMessage(PREFIX + "Could not add the command. The item may be invalid or already has the maximum of "
                        + CommandItemStorage.MAX_COMMANDS + " commands.");
                return true;
            }
            player.getInventory().setItemInMainHand(heldItem);
            player.sendMessage(PREFIX + "Command added to the command item.");
        } else {
            player.getInventory().setItemInMainHand(storage.create(heldItem, parsed));
            player.sendMessage(PREFIX + "The held item is now a command item.");
        }
        return true;
    }

    private boolean clearCommands(CommandSender sender, String[] args) {
        Player player = requirePlayer(sender);
        if (player == null) {
            return true;
        }
        if (args.length != 1) {
            player.sendMessage(PREFIX + "Usage: /commanditems clear");
            return true;
        }

        ItemStack heldItem = player.getInventory().getItemInMainHand();
        if (heldItem.getType().isAir()) {
            player.sendMessage(PREFIX + "You are not holding a valid item.");
            return true;
        }
        if (!storage.clear(heldItem)) {
            player.sendMessage(PREFIX + "The item in your hand is not a command item.");
            return true;
        }

        player.getInventory().setItemInMainHand(heldItem);
        player.sendMessage(PREFIX + "All commands were removed; the held item is no longer a command item.");
        return true;
    }

    private boolean setConsumable(CommandSender sender, String[] args) {
        Player player = requirePlayer(sender);
        if (player == null) {
            return true;
        }
        if (args.length != 2 || !(args[1].equalsIgnoreCase("true") || args[1].equalsIgnoreCase("false"))) {
            player.sendMessage(PREFIX + "Usage: /commanditems setconsumable <true|false>");
            return true;
        }

        ItemStack heldItem = player.getInventory().getItemInMainHand();
        if (heldItem.getType().isAir() || !storage.isMarked(heldItem)) {
            player.sendMessage(PREFIX + "The item in your hand is not a command item.");
            return true;
        }

        boolean consumable = Boolean.parseBoolean(args[1]);
        if (!storage.setConsumeOne(heldItem, consumable)) {
            player.sendMessage(PREFIX + "The item in your hand is not a valid command item.");
            return true;
        }
        player.getInventory().setItemInMainHand(heldItem);
        player.sendMessage(PREFIX + "Command item consumable: " + consumable + ".");
        return true;
    }

    private boolean setCooldown(CommandSender sender, String[] args) {
        Player player = requirePlayer(sender);
        if (player == null) {
            return true;
        }
        if (args.length != 2) {
            player.sendMessage(PREFIX + "Usage: /commanditems setcooldown <seconds>");
            return true;
        }

        long seconds;
        try {
            seconds = Long.parseLong(args[1]);
        } catch (NumberFormatException exception) {
            player.sendMessage(PREFIX + "Cooldown must be a whole number of seconds.");
            return true;
        }
        if (seconds < 0 || seconds > CommandItemStorage.MAX_COOLDOWN_SECONDS) {
            player.sendMessage(PREFIX + "Cooldown must be between 0 and "
                    + CommandItemStorage.MAX_COOLDOWN_SECONDS + " seconds.");
            return true;
        }

        ItemStack heldItem = player.getInventory().getItemInMainHand();
        if (heldItem.getType().isAir() || !storage.isMarked(heldItem)) {
            player.sendMessage(PREFIX + "The item in your hand is not a command item.");
            return true;
        }
        if (!storage.setCooldownSeconds(heldItem, seconds)) {
            player.sendMessage(PREFIX + "The item in your hand has invalid command-item data.");
            return true;
        }

        player.getInventory().setItemInMainHand(heldItem);
        player.sendMessage(PREFIX + (seconds == 0
                ? "Cooldown disabled for this command item."
                : "Cooldown set to " + seconds + " second(s)."));
        return true;
    }

    private boolean showStats(CommandSender sender, String[] args) {
        Player player = requirePlayer(sender);
        if (player == null) {
            return true;
        }
        if (args.length != 1) {
            player.sendMessage(PREFIX + "Usage: /commanditems stats");
            return true;
        }

        ItemStack heldItem = player.getInventory().getItemInMainHand();
        if (heldItem.getType().isAir() || !storage.isMarked(heldItem)) {
            player.sendMessage(PREFIX + "The item in your hand is not a command item.");
            return true;
        }
        var dataOptional = storage.read(heldItem);
        if (dataOptional.isEmpty()) {
            player.sendMessage(PREFIX + "The item in your hand has invalid command-item data.");
            return true;
        }

        CommandItemStorage.CommandItemData data = dataOptional.get();
        player.sendMessage(PREFIX + "Command item: " + heldItem.getType().name().toLowerCase(Locale.ROOT));
        player.sendMessage(PREFIX + "Consumable: " + data.consumeOne());
        player.sendMessage(PREFIX + "Cooldown: " + data.cooldownSeconds() + " second(s)");
        player.sendMessage(PREFIX + "Commands:");
        for (int index = 0; index < data.commands().size(); index++) {
            CommandItemStorage.StoredCommand stored = data.commands().get(index);
            String executor = stored.asConsole() ? "console" : "player";
            player.sendMessage(PREFIX + (index + 1) + ". [" + executor + "] /" + stored.command());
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
        sender.sendMessage(PREFIX + "This command can only be used by a player holding an item.");
        return null;
    }

    private void sendUsage(CommandSender sender) {
        sender.sendMessage(PREFIX + "Commands:");
        sender.sendMessage(PREFIX + "/commanditems add <command...>");
        sender.sendMessage(PREFIX + "/commanditems clear");
        sender.sendMessage(PREFIX + "/commanditems setconsumable <true|false>");
        sender.sendMessage(PREFIX + "/commanditems setcooldown <seconds>");
        sender.sendMessage(PREFIX + "/commanditems stats");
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