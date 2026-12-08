package dev.customclaims.combatlog;

import dev.customclaims.combatlog.model.ClaimIdentity;
import dev.customclaims.combatlog.model.CombatTag;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CombatTagTest {

    @Test
    void testCombatTagLifecycle() {
        UUID opponent = UUID.randomUUID();
        CombatTag tag = new CombatTag(Optional.empty());
        tag.recordOpponent(opponent, "Enemy", 0L, 200L, true);
        assertFalse(tag.isExpired(199L));
        assertTrue(tag.isExpired(200L));

        tag.recordOpponent(opponent, "Enemy", 100L, 300L, true);
        assertFalse(tag.isExpired(200L));
        assertTrue(tag.isExpired(300L));
    }

    @Test
    void separatesSubClaimsAndDimensionsForTheSameOwner() {
        UUID owner = UUID.randomUUID();
        ClaimIdentity origin = new ClaimIdentity("minecraft:overworld", owner, 0);
        CombatTag tag = new CombatTag(Optional.of(origin));
        assertTrue(tag.permitsClaim(Optional.of(origin)));
        assertTrue(tag.permitsClaim(Optional.empty()));
        assertFalse(tag.permitsClaim(Optional.of(new ClaimIdentity("minecraft:overworld", owner, 1))));
        assertFalse(tag.permitsClaim(Optional.of(new ClaimIdentity("minecraft:the_nether", owner, 0))));
        assertFalse(new CombatTag(Optional.empty()).permitsClaim(Optional.of(origin)));
    }

    @Test
    void losingOneOpponentKeepsOtherOpponentsActive() {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        CombatTag tag = new CombatTag(Optional.empty());
        tag.recordOpponent(first, "First", 0L, 100L, true);
        tag.recordOpponent(second, "Second", 50L, 150L, true);

        assertTrue(tag.removeOpponent(first));
        assertFalse(tag.isExpired(100L));
        assertEquals(second, tag.lastAttacker(100L).orElseThrow().uuid());
        assertTrue(tag.removeOpponent(second));
        assertTrue(tag.isExpired(100L));
    }

    @Test
    void lastAttackerTracksIncomingHitsAndRespectsIndividualExpiry() {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        CombatTag tag = new CombatTag(Optional.empty());
        tag.recordOpponent(first, "First", 0L, 100L, true);
        tag.recordOpponent(second, "Second", 0L, 100L, true);
        tag.recordOpponent(first, "First", 50L, 150L, false);

        assertEquals(second, tag.lastAttacker(99L).orElseThrow().uuid());
        assertEquals(first, tag.lastAttacker(100L).orElseThrow().uuid());
        assertTrue(tag.lastAttacker(150L).isEmpty());
    }

    @Test
    void outgoingDamageAloneDoesNotCreditAnAttacker() {
        CombatTag tag = new CombatTag(Optional.empty());
        tag.recordOpponent(UUID.randomUUID(), "Enemy", 0L, 100L, false);
        assertFalse(tag.isExpired(0L));
        assertTrue(tag.lastAttacker(0L).isEmpty());
    }
}
