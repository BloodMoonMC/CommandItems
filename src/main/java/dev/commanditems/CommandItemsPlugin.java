package dev.commanditems;

import java.util.List;
import java.util.Objects;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class CommandItemsPlugin extends JavaPlugin {

    private CommandItemStorage storage;
    private CommandItemSettings settings;

    @Override
    public void onEnable() {
        this.storage = new CommandItemStorage(this);
        this.settings = CommandItemSettings.load(this);

        CommandItemCommands commands = new CommandItemCommands(this, storage, settings);
        for (String name : List.of("commanditems", "createitem", "applycommand", "info", "clearcommands", "consumeitem")) {
            PluginCommand command = Objects.requireNonNull(
                    getCommand(name), "Command '" + name + "' is missing from plugin.yml");
            command.setExecutor(commands);
            command.setTabCompleter(commands);
        }

        getServer().getPluginManager().registerEvents(new CommandItemListener(this, storage, settings), this);
        getLogger().info("Enabled. Command items are handled on right-click events; no repeating item scans are used.");
    }
}