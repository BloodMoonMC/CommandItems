package dev.commanditems;

import java.util.logging.Level;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

final class CommandItemListener implements Listener {

    private static final String USE_PERMISSION = "command.item.use";
    private static final String CONSOLE_PERMISSION = "command.item.use.console";

    private final JavaPlugin plugin;
    private final CommandItemStorage storage;
    private final CommandItemSettings settings;
    private final CommandItemCooldowns cooldowns;

    CommandItemListener(
            JavaPlugin plugin,
            CommandItemStorage storage,
            CommandItemSettings settings,
            CommandItemCooldowns cooldowns) {
        this.plugin = plugin;
        this.storage = storage;
        this.settings = settings;
        this.cooldowns = cooldowns;
    }

    // Vanilla pre-cancels right-click-air interactions when it predicts no native item action.
    // Do not ignore cancelled events here, or command items will never activate in the air.
    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND
                || (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK)) {
            return;
        }
        // Preserve other plugins' denied block interactions (e.g. protection regions), while
        // still allowing vanilla's predicted-no-op RIGHT_CLICK_AIR event through.
        if (event.getAction() == Action.RIGHT_CLICK_BLOCK
                && (event.useInteractedBlock() == Event.Result.DENY
                || event.useItemInHand() == Event.Result.DENY)) {
            return;
        }

        ItemStack usedItem = event.getItem();
        if (usedItem == null || usedItem.getType().isAir() || !storage.isMarked(usedItem)) {
            return;
        }

        // Command items take precedence over normal item/block use to prevent unintended vanilla actions.
        // Use the non-deprecated interaction result API. Deny native behavior for both targets.
        event.setUseInteractedBlock(Event.Result.DENY);
        event.setUseItemInHand(Event.Result.DENY);

        var player = event.getPlayer();
        if (!player.hasPermission(USE_PERMISSION)) {
            player.sendMessage("You do not have permission to use command items.");
            return;
        }

        var dataOptional = storage.read(usedItem);
        if (dataOptional.isEmpty()) {
            player.sendMessage("This command item has invalid or unsupported data.");
            return;
        }

        CommandItemStorage.CommandItemData data = dataOptional.get();
        if (data.cooldownSeconds() > 0) {
            UUID itemCooldownId = storage.getOrCreateCooldownId(usedItem);
            // Ensure an ID generated for older command items is persisted on the stack, and thus copied with it.
            player.getInventory().setItemInMainHand(usedItem);
            long cooldownRemaining = cooldowns.tryStart(
                    player.getUniqueId(), itemCooldownId, data.cooldownSeconds());
            if (cooldownRemaining > 0) {
                player.sendMessage("This command item is on cooldown for " + cooldownRemaining + " more second(s).");
                return;
            }
        }

        boolean canRunConsoleCommands = player.hasPermission(CONSOLE_PERMISSION);
        boolean deniedConsoleCommand = false;
        boolean deniedBlacklistedCommand = false;

        if (data.consumeOne()) {
            consumeOneFromMainHand(player);
        }

        for (CommandItemStorage.StoredCommand stored : data.commands()) {
            if (stored.asConsole() && !canRunConsoleCommands) {
                deniedConsoleCommand = true;
                continue;
            }

            String command = expandPlaceholders(stored.command(), player);
            // Check after expansion too, so placeholders cannot resolve to a blacklisted command root.
            if (settings.isBlacklisted(command)) {
                deniedBlacklistedCommand = true;
                continue;
            }

            boolean handled = false;
            RuntimeException lastFailure = null;
            for (int attempt = 1; attempt <= settings.maxAttempts(); attempt++) {
                try {
                    handled = Bukkit.dispatchCommand(
                            stored.asConsole() ? Bukkit.getConsoleSender() : player,
                            command);
                    lastFailure = null;
                    if (handled) {
                        break;
                    }
                } catch (RuntimeException exception) {
                    lastFailure = exception;
                }

                if (attempt < settings.maxAttempts()) {
                    plugin.getLogger().fine("Command-item command failed on attempt " + attempt
                            + "; retrying: /" + command);
                }
            }

            if (!handled) {
                // Keep a failure in one command from preventing later commands in the sequence.
                if (lastFailure != null) {
                    plugin.getLogger().log(Level.WARNING,
                            "Command-item command failed after " + settings.maxAttempts()
                                    + " attempts; continuing the sequence: /" + command,
                            lastFailure);
                } else {
                    plugin.getLogger().warning("No command handled after " + settings.maxAttempts()
                            + " attempts from a command item: /" + command);
                }
            }
        }

        if (deniedBlacklistedCommand) {
            player.sendMessage("One or more commands on this item are blacklisted and were skipped.");
        }
        if (deniedConsoleCommand) {
            player.sendMessage("One or more console commands were skipped because you lack permission.");
        }
    }

    private void consumeOneFromMainHand(org.bukkit.entity.Player player) {
        ItemStack held = player.getInventory().getItemInMainHand();
        if (held.getType().isAir()) {
            return;
        }

        int remainingAmount = held.getAmount() - 1;
        if (remainingAmount <= 0) {
            player.getInventory().setItemInMainHand(null);
        } else {
            ItemStack remaining = held.clone();
            remaining.setAmount(remainingAmount);
            player.getInventory().setItemInMainHand(remaining);
        }
    }

    private String expandPlaceholders(String command, org.bukkit.entity.Player player) {
        var location = player.getLocation();
        return command
                .replace("%player%", player.getName())
                .replace("%uuid%", player.getUniqueId().toString())
                .replace("%world%", player.getWorld().getName())
                .replace("%x%", Integer.toString(location.getBlockX()))
                .replace("%y%", Integer.toString(location.getBlockY()))
                .replace("%z%", Integer.toString(location.getBlockZ()))
                .replace("%location%", location.getBlockX() + " " + location.getBlockY() + " " + location.getBlockZ())
                .replace("%health%", Long.toString(Math.round(player.getHealth())))
                .replace("%food%", Integer.toString(player.getFoodLevel()))
                .replace("%gamemode%", player.getGameMode().name().toLowerCase(java.util.Locale.ROOT))
                .replace("%exp%", Integer.toString(player.getTotalExperience()));
    }
}