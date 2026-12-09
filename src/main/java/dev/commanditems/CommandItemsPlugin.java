package dev.commanditems;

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
        CommandItemCooldowns cooldowns = new CommandItemCooldowns();
        CommandItemLanguage language = new CommandItemLanguage(this);

        CommandItemCommands commands = new CommandItemCommands(storage, settings, language);
        PluginCommand command = Objects.requireNonNull(
                getCommand("commanditems"), "Command 'commanditems' is missing from plugin.yml");
        command.setExecutor(commands);
        command.setTabCompleter(commands);

        getServer().getPluginManager().registerEvents(
                new CommandItemListener(this, storage, settings, cooldowns, language), this);
        getLogger().info("Enabled. Command items are handled on right-click events; no repeating item scans are used.");
    }
}