package dev.commanditems;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class CommandItemCooldownsTest {

    @Test
    void copiesShareCooldownForSamePlayerButNotForAnotherPlayer() {
        CommandItemCooldowns cooldowns = new CommandItemCooldowns();
        UUID playerA = UUID.randomUUID();
        UUID playerB = UUID.randomUUID();
        UUID copiedItemIdentity = UUID.randomUUID();

        assertEquals(0, cooldowns.tryStart(playerA, copiedItemIdentity, 30));
        assertTrue(cooldowns.tryStart(playerA, copiedItemIdentity, 30) > 0);
        assertEquals(0, cooldowns.tryStart(playerB, copiedItemIdentity, 30));
    }

    @Test
    void separateItemIdentitiesHaveIndependentCooldowns() {
        CommandItemCooldowns cooldowns = new CommandItemCooldowns();
        UUID player = UUID.randomUUID();

        assertEquals(0, cooldowns.tryStart(player, UUID.randomUUID(), 30));
        assertEquals(0, cooldowns.tryStart(player, UUID.randomUUID(), 30));
    }

    @Test
    void zeroCooldownDoesNotCreateAnEntry() {
        CommandItemCooldowns cooldowns = new CommandItemCooldowns();
        UUID player = UUID.randomUUID();
        UUID item = UUID.randomUUID();

        assertEquals(0, cooldowns.tryStart(player, item, 0));
        assertEquals(0, cooldowns.tryStart(player, item, 30));
    }

    @Test
    void cooldownCanBeUsedAgainAfterItExpires() {
        AtomicLong currentNanos = new AtomicLong(10_000_000_000L);
        CommandItemCooldowns cooldowns = new CommandItemCooldowns(currentNanos::get);
        UUID player = UUID.randomUUID();
        UUID item = UUID.randomUUID();

        assertEquals(0, cooldowns.tryStart(player, item, 2));
        currentNanos.addAndGet(1_500_000_000L);
        assertEquals(1, cooldowns.tryStart(player, item, 2));
        currentNanos.addAndGet(500_000_000L);
        assertEquals(0, cooldowns.tryStart(player, item, 2));
    }
}