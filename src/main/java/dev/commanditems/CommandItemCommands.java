package dev.commanditems;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

final class CommandItemCommands implements CommandExecutor, TabCompleter {

    private static final String PERMISSION = "command.item.create";
    private static final String PREFIX = "[CommandItems] ";

    private final JavaPlugin plugin;
    private final CommandItemStorage storage;
    private final CommandItemSettings settings;

    CommandItemCommands(JavaPlugin plugin, CommandItemStorage storage, CommandItemSettings settings) {
        this.plugin = plugin;
        this.storage = storage;
        this.settings = settings;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String name = command.getName().toLowerCase(Locale.ROOT);
        if (!sender.hasPermission(PERMISSION)) {
            sender.sendMessage(PREFIX + "You do not have permission to edit command items.");
            return true;
        }

        return switch (name) {
            case "commanditems" -> commandItems(sender, args);
            case "createitem" -> createItem(sender, args);
            case "applycommand" -> applyCommand(sender, args);
            case "info" -> showInfo(sender, args);
            case "clearcommands" -> clearCommands(sender, args);
            case "consumeitem" -> setConsume(sender, args);
            default -> false;
        };
    }

    private boolean commandItems(CommandSender sender, String[] args) {
        if (args.length == 0 || !args[0].equalsIgnoreCase("createhand")) {
            sender.sendMessage(PREFIX + "Usage: /commanditems createhand <command...>");
            return true;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage(PREFIX + "Only a player can configure the item in their main hand.");
            return true;
        }
        if (args.length < 2) {
            player.sendMessage(PREFIX + "Usage: /commanditems createhand <command...>");
            return true;
        }

        ItemStack item = player.getInventory().getItemInMainHand();
        if (item.getType().isAir()) {
            player.sendMessage(PREFIX + "Hold the item you want to configure in your main hand.");
            return true;
        }
        if (storage.isMarked(item)) {
            player.sendMessage(PREFIX + "That item is already a command item. Use /applycommand to append a command.");
            return true;
        }

        CommandItemStorage.StoredCommand firstCommand = parseCommand(String.join(" ", Arrays.copyOfRange(args, 1, args.length)));
        if (firstCommand == null) {
            player.sendMessage(PREFIX + "The command is empty or exceeds "
                    + CommandItemStorage.MAX_COMMAND_LENGTH + " characters.");
            return true;
        }
        if (rejectBlacklisted(player, firstCommand)) {
            return true;
        }

        player.getInventory().setItemInMainHand(storage.create(item, firstCommand));
        player.sendMessage(PREFIX + "Configured the item in your main hand as a command item.");
        return true;
    }

    private boolean createItem(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(PREFIX + "Only a player can create and receive an item.");
            return true;
        }
        if (args.length < 2) {
            player.sendMessage(PREFIX + "Usage: /createitem <item> <command...>");
            return true;
        }

        Material material = Material.matchMaterial(args[0], true);
        if (material == null || material.isAir() || !material.isItem()) {
            player.sendMessage(PREFIX + "That is not a valid item material.");
            return true;
        }

        CommandItemStorage.StoredCommand firstCommand = parseCommand(joinTail(args, 1));
        if (firstCommand == null) {
            player.sendMessage(PREFIX + "The command is empty or exceeds "
                    + CommandItemStorage.MAX_COMMAND_LENGTH + " characters.");
            return true;
        }
        if (rejectBlacklisted(player, firstCommand)) {
            return true;
        }

        ItemStack item = storage.create(new ItemStack(material), firstCommand);
        Map<Integer, ItemStack> leftovers = player.getInventory().addItem(item);
        leftovers.values().forEach(leftover ->
                player.getWorld().dropItemNaturally(player.getLocation(), leftover));
        player.sendMessage(PREFIX + "Created a " + material.name().toLowerCase(Locale.ROOT)
                + " command item. Use /applycommand to append more commands.");
        return true;
    }

    private boolean applyCommand(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(PREFIX + "Only a player can edit an item in their main hand.");
            return true;
        }
        if (args.length < 1) {
            player.sendMessage(PREFIX + "Usage: /applycommand [c:]<command...>");
            return true;
        }

        ItemStack item = player.getInventory().getItemInMainHand();
        if (item.getType().isAir() || !storage.isMarked(item)) {
            player.sendMessage(PREFIX + "Hold a command item. Use /createitem to make one.");
            return true;
        }

        CommandItemStorage.StoredCommand addition = parseCommand(String.join(" ", args));
        if (addition == null) {
            player.sendMessage(PREFIX + "The command is empty or exceeds "
                    + CommandItemStorage.MAX_COMMAND_LENGTH + " characters.");
            return true;
        }
        if (rejectBlacklisted(player, addition)) {
            return true;
        }
        if (!storage.append(item, addition)) {
            player.sendMessage(PREFIX + "Could not append a command. The item may be invalid or already has the maximum of "
                    + CommandItemStorage.MAX_COMMANDS + " commands.");
            return true;
        }

        player.sendMessage(PREFIX + "Command appended. Use /info to review the sequence.");
        return true;
    }

    private boolean showInfo(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(PREFIX + "Only a player can inspect the item in their main hand.");
            return true;
        }
        ItemStack item = player.getInventory().getItemInMainHand();
        if (item.getType().isAir()) {
            player.sendMessage(PREFIX + "Hold a command item in your main hand first.");
            return true;
        }
        var dataOptional = storage.read(item);
        if (dataOptional.isEmpty()) {
            player.sendMessage(PREFIX + "The item in your main hand is not a valid command item.");
            return true;
        }

        CommandItemStorage.CommandItemData data = dataOptional.get();
        player.sendMessage(PREFIX + "Command item: " + item.getType().name().toLowerCase(Locale.ROOT));
        player.sendMessage(PREFIX + "Consume one per use: " + (data.consumeOne() ? "on" : "off"));
        for (int index = 0; index < data.commands().size(); index++) {
            CommandItemStorage.StoredCommand stored = data.commands().get(index);
            String executor = stored.asConsole() ? "console" : "player";
            player.sendMessage(PREFIX + (index + 1) + ". [" + executor + "] /" + stored.command());
        }
        return true;
    }

    private boolean clearCommands(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(PREFIX + "Only a player can edit an item in their main hand.");
            return true;
        }
        ItemStack item = player.getInventory().getItemInMainHand();
        if (item.getType().isAir() || !storage.clear(item)) {
            player.sendMessage(PREFIX + "The item in your main hand is not a command item.");
            return true;
        }
        player.sendMessage(PREFIX + "Command-item data cleared from the held item.");
        return true;
    }

    private boolean setConsume(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(PREFIX + "Only a player can edit an item in their main hand.");
            return true;
        }
        if (args.length != 1 || !(args[0].equalsIgnoreCase("on") || args[0].equalsIgnoreCase("off"))) {
            player.sendMessage(PREFIX + "Usage: /consumeitem <on|off>");
            return true;
        }

        boolean consume = args[0].equalsIgnoreCase("on");
        ItemStack item = player.getInventory().getItemInMainHand();
        if (item.getType().isAir() || !storage.setConsumeOne(item, consume)) {
            player.sendMessage(PREFIX + "Hold a valid command item first.");
            return true;
        }
        player.sendMessage(PREFIX + "Consume one item per use: " + (consume ? "on" : "off") + ".");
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

    private boolean rejectBlacklisted(Player player, CommandItemStorage.StoredCommand command) {
        if (!settings.isBlacklisted(command.command())) {
            return false;
        }
        player.sendMessage(PREFIX + "The command '" + command.command().split("\\s+", 2)[0]
                + "' is blacklisted in config.yml.");
        return true;
    }

    private String joinTail(String[] args, int start) {
        return String.join(" ", Arrays.copyOfRange(args, start, args.length));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission(PERMISSION)) {
            return List.of();
        }

        if (command.getName().equalsIgnoreCase("commanditems") && args.length == 1) {
            return "createhand".startsWith(args[0].toLowerCase(Locale.ROOT)) ? List.of("createhand") : List.of();
        }

        if (command.getName().equalsIgnoreCase("createitem") && args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            return Arrays.stream(Material.values())
                    .filter(Material::isItem)
                    .filter(material -> !material.isAir())
                    .map(material -> material.name().toLowerCase(Locale.ROOT))
                    .filter(name -> name.startsWith(prefix))
                    .limit(100)
                    .collect(Collectors.toCollection(ArrayList::new));
        }

        if (command.getName().equalsIgnoreCase("consumeitem") && args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            return List.of("on", "off").stream().filter(value -> value.startsWith(prefix)).toList();
        }
        return List.of();
    }
}