package dev.commanditems;

import java.util.HashMap;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.UUID;
import java.util.function.LongSupplier;

/** In-memory per-player cooldowns keyed by the persistent identity shared by item copies. */
final class CommandItemCooldowns {

    private static final long NANOS_PER_SECOND = 1_000_000_000L;

    private final Map<UUID, Map<UUID, Long>> expiryByPlayerAndItem = new HashMap<>();
    private final PriorityQueue<Expiry> expiries = new PriorityQueue<>(
            (left, right) -> Long.compare(left.expiresAtNanos() - right.expiresAtNanos(), 0));
    private final LongSupplier nanoTime;

    CommandItemCooldowns() {
        this(System::nanoTime);
    }

    CommandItemCooldowns(LongSupplier nanoTime) {
        this.nanoTime = nanoTime;
    }

    /**
     * Starts the cooldown if ready. Returns zero when started or the remaining whole seconds otherwise.
     */
    long tryStart(UUID playerId, UUID itemId, long cooldownSeconds) {
        if (cooldownSeconds <= 0) {
            return 0;
        }

        long now = nanoTime.getAsLong();
        // Expire entries from the queue head only: no repeating task, inventory scan, or full map sweep.
        while (!expiries.isEmpty() && expiries.peek().expiresAtNanos() - now <= 0) {
            Expiry expired = expiries.poll();
            Map<UUID, Long> playerExpiries = expiryByPlayerAndItem.get(expired.playerId());
            if (playerExpiries == null) {
                continue;
            }
            playerExpiries.remove(expired.itemId(), expired.expiresAtNanos());
            if (playerExpiries.isEmpty()) {
                expiryByPlayerAndItem.remove(expired.playerId());
            }
        }

        Map<UUID, Long> itemExpiries = expiryByPlayerAndItem.get(playerId);
        Long expiry = itemExpiries == null ? null : itemExpiries.get(itemId);
        if (expiry != null) {
            long remainingNanos = expiry - now;
            if (remainingNanos > 0) {
                long remainingSeconds = remainingNanos / NANOS_PER_SECOND;
                if (remainingNanos % NANOS_PER_SECOND != 0) {
                    remainingSeconds++;
                }
                return remainingSeconds;
            }
        }

        long cooldownNanos = cooldownSeconds * NANOS_PER_SECOND;
        if (itemExpiries == null) {
            itemExpiries = new HashMap<>();
            expiryByPlayerAndItem.put(playerId, itemExpiries);
        }
        long expiresAt = now + cooldownNanos;
        itemExpiries.put(itemId, expiresAt);
        expiries.add(new Expiry(playerId, itemId, expiresAt));
        return 0;
    }

    private record Expiry(UUID playerId, UUID itemId, long expiresAtNanos) {}

}