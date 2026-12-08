package dev.commanditems;

import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

/** Runtime settings for command retries and the command denylist. */
final class CommandItemSettings {

    private static final int DEFAULT_MAX_ATTEMPTS = 3;
    private static final int MAX_ALLOWED_ATTEMPTS = 10;

    private final int maxAttempts;
    private final Set<String> blacklistedCommands;

    private CommandItemSettings(int maxAttempts, Set<String> blacklistedCommands) {
        this.maxAttempts = maxAttempts;
        this.blacklistedCommands = blacklistedCommands;
    }

    static CommandItemSettings load(JavaPlugin plugin) {
        plugin.saveDefaultConfig();
        FileConfiguration config = plugin.getConfig();

        int maxAttempts = config.getInt("max-attempts", DEFAULT_MAX_ATTEMPTS);
        if (maxAttempts < 1) {
            plugin.getLogger().warning("config.yml max-attempts must be at least 1; using the default of "
                    + DEFAULT_MAX_ATTEMPTS + ".");
            maxAttempts = DEFAULT_MAX_ATTEMPTS;
        } else if (maxAttempts > MAX_ALLOWED_ATTEMPTS) {
            plugin.getLogger().warning("config.yml max-attempts cannot exceed " + MAX_ALLOWED_ATTEMPTS
                    + "; clamping it to " + MAX_ALLOWED_ATTEMPTS + ".");
            maxAttempts = MAX_ALLOWED_ATTEMPTS;
        }

        Set<String> blacklist = config.getStringList("blacklisted-commands").stream()
                .map(CommandItemSettings::normalizeCommandRoot)
                .filter(root -> !root.isEmpty())
                .collect(Collectors.toUnmodifiableSet());

        return new CommandItemSettings(maxAttempts, blacklist);
    }

    int maxAttempts() {
        return maxAttempts;
    }

    boolean isBlacklisted(String command) {
        String root = normalizeCommandRoot(command);
        return !root.isEmpty() && blacklistedCommands.contains(root);
    }

    private static String normalizeCommandRoot(String command) {
        if (command == null) {
            return "";
        }

        String normalized = command.strip();
        while (normalized.startsWith("/")) {
            normalized = normalized.substring(1).stripLeading();
        }
        if (normalized.isEmpty()) {
            return "";
        }

        int argumentStart = 0;
        while (argumentStart < normalized.length() && !Character.isWhitespace(normalized.charAt(argumentStart))) {
            argumentStart++;
        }
        String root = normalized.substring(0, argumentStart).toLowerCase(Locale.ROOT);

        int namespaceSeparator = root.lastIndexOf(':');
        if (namespaceSeparator >= 0 && namespaceSeparator + 1 < root.length()) {
            root = root.substring(namespaceSeparator + 1);
        }
        return root;
    }
}