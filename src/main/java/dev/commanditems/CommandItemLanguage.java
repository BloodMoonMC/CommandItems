package dev.commanditems;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.io.File;
import java.util.Objects;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

/** Loads configurable chat messages from lang.yml, falling back to bundled defaults for missing keys. */
final class CommandItemLanguage {

    private final YamlConfiguration messages;

    CommandItemLanguage(JavaPlugin plugin) {
        File languageFile = plugin.getDataFolder().toPath().resolve("lang.yml").toFile();
        try (InputStreamReader defaultsReader = new InputStreamReader(Objects.requireNonNull(
                plugin.getResource("lang.yml"), "Bundled lang.yml is missing"), StandardCharsets.UTF_8)) {
            YamlConfiguration defaults = YamlConfiguration.loadConfiguration(defaultsReader);
            this.messages = YamlConfiguration.loadConfiguration(languageFile);
            this.messages.setDefaults(defaults);
            this.messages.options().copyDefaults(true);
            this.messages.save(languageFile);
        } catch (Exception exception) {
            throw new IllegalStateException("Could not load or update lang.yml", exception);
        }
    }

    void send(CommandSender recipient, String key) {
        send(recipient, key, new Object[0]);
    }

    /** Replaces alternating placeholder-name/value arguments, e.g. "seconds", 5. */
    void send(CommandSender recipient, String key, Object... placeholders) {
        String message = messages.getString(key);
        if (message == null) {
            message = "[CommandItems] Missing language key: " + key;
        }
        if (placeholders.length % 2 != 0) {
            throw new IllegalArgumentException("Message placeholders must be supplied as name/value pairs.");
        }
        for (int index = 0; index < placeholders.length; index += 2) {
            String name = String.valueOf(placeholders[index]);
            String value = String.valueOf(placeholders[index + 1]);
            message = message.replace("{" + name + "}", value);
        }
        recipient.sendMessage(message);
    }
}