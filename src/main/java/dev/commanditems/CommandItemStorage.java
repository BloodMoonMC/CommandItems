package dev.commanditems;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/** Reads and writes command-item data stored directly on item stacks. */
final class CommandItemStorage {

    static final int FORMAT_VERSION = 1;
    static final int MAX_COMMANDS = 64;
    static final int MAX_COMMAND_LENGTH = 2048;

    private static final byte MARKER_VALUE = 1;

    private final NamespacedKey markerKey;
    private final NamespacedKey formatKey;
    private final NamespacedKey countKey;
    private final NamespacedKey consumeKey;

    CommandItemStorage(Plugin plugin) {
        this.markerKey = new NamespacedKey(plugin, "command_item");
        this.formatKey = new NamespacedKey(plugin, "data_version");
        this.countKey = new NamespacedKey(plugin, "command_count");
        this.consumeKey = new NamespacedKey(plugin, "consume_one");
    }

    boolean isMarked(ItemStack item) {
        return item.getPersistentDataContainer().has(markerKey);
    }

    Optional<CommandItemData> read(ItemStack item) {
        var view = item.getPersistentDataContainer();
        if (!view.has(markerKey, PersistentDataType.BYTE)
                || view.getOrDefault(markerKey, PersistentDataType.BYTE, (byte) 0) != MARKER_VALUE
                || view.getOrDefault(formatKey, PersistentDataType.INTEGER, -1) != FORMAT_VERSION) {
            return Optional.empty();
        }

        int count = view.getOrDefault(countKey, PersistentDataType.INTEGER, -1);
        if (count < 1 || count > MAX_COMMANDS) {
            return Optional.empty();
        }

        List<StoredCommand> commands = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            NamespacedKey commandKey = commandKey(index);
            NamespacedKey consoleKey = consoleKey(index);
            if (!view.has(commandKey, PersistentDataType.STRING)
                    || !view.has(consoleKey, PersistentDataType.BYTE)) {
                return Optional.empty();
            }

            String command = view.get(commandKey, PersistentDataType.STRING);
            byte consoleValue = view.getOrDefault(consoleKey, PersistentDataType.BYTE, (byte) -1);
            if (command == null || command.isBlank() || command.length() > MAX_COMMAND_LENGTH
                    || (consoleValue != 0 && consoleValue != 1)) {
                return Optional.empty();
            }
            commands.add(new StoredCommand(command, consoleValue == 1));
        }

        byte consumeValue = view.getOrDefault(consumeKey, PersistentDataType.BYTE, (byte) -1);
        if (consumeValue != 0 && consumeValue != 1) {
            return Optional.empty();
        }

        return Optional.of(new CommandItemData(commands, consumeValue == 1));
    }

    ItemStack create(ItemStack item, StoredCommand firstCommand) {
        item.editPersistentDataContainer(pdc -> {
            pdc.set(markerKey, PersistentDataType.BYTE, MARKER_VALUE);
            pdc.set(formatKey, PersistentDataType.INTEGER, FORMAT_VERSION);
            pdc.set(countKey, PersistentDataType.INTEGER, 1);
            pdc.set(consumeKey, PersistentDataType.BYTE, (byte) 0);
            writeCommand(pdc, 0, firstCommand);
        });
        return item;
    }

    boolean append(ItemStack item, StoredCommand command) {
        Optional<CommandItemData> current = read(item);
        if (current.isEmpty() || current.get().commands().size() >= MAX_COMMANDS) {
            return false;
        }

        int nextIndex = current.get().commands().size();
        item.editPersistentDataContainer(pdc -> {
            writeCommand(pdc, nextIndex, command);
            pdc.set(countKey, PersistentDataType.INTEGER, nextIndex + 1);
        });
        return true;
    }

    boolean setConsumeOne(ItemStack item, boolean consume) {
        if (read(item).isEmpty()) {
            return false;
        }
        item.editPersistentDataContainer(pdc ->
                pdc.set(consumeKey, PersistentDataType.BYTE, consume ? (byte) 1 : (byte) 0));
        return true;
    }

    boolean clear(ItemStack item) {
        if (!isMarked(item)) {
            return false;
        }

        item.editPersistentDataContainer(pdc -> {
            List<NamespacedKey> keysToRemove = pdc.getKeys().stream()
                    .filter(key -> key.getNamespace().equals(markerKey.getNamespace()))
                    .filter(key -> key.equals(markerKey)
                            || key.equals(formatKey)
                            || key.equals(countKey)
                            || key.equals(consumeKey)
                            || key.getKey().matches("command_[0-9]+")
                            || key.getKey().matches("console_[0-9]+"))
                    .toList();
            keysToRemove.forEach(pdc::remove);
        });
        return true;
    }

    private void writeCommand(PersistentDataContainer pdc, int index, StoredCommand command) {
        pdc.set(commandKey(index), PersistentDataType.STRING, command.command());
        pdc.set(consoleKey(index), PersistentDataType.BYTE, command.asConsole() ? (byte) 1 : (byte) 0);
    }

    private NamespacedKey commandKey(int index) {
        return new NamespacedKey(markerKey.getNamespace(), "command_" + index);
    }

    private NamespacedKey consoleKey(int index) {
        return new NamespacedKey(markerKey.getNamespace(), "console_" + index);
    }

    record StoredCommand(String command, boolean asConsole) {}

    record CommandItemData(List<StoredCommand> commands, boolean consumeOne) {
        CommandItemData {
            commands = List.copyOf(commands);
        }
    }
}