package dev.customclaims.combatlog.model;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class CombatTag {
    private final Optional<ClaimIdentity> originClaim;
    private final Map<UUID, Opponent> opponents = new HashMap<>();
    private long hitSequence;

    public CombatTag(Optional<ClaimIdentity> originClaim) {
        this.originClaim = originClaim;
    }

    public void recordOpponent(UUID uuid, String name, long now, long expiresAtMillis, boolean dealtDamage) {
        opponents.values().removeIf(opponent -> opponent.expiresAtMillis() <= now);
        Opponent previous = opponents.get(uuid);
        long lastHit = dealtDamage ? ++hitSequence : previous == null ? 0 : previous.lastHit();
        opponents.put(uuid, new Opponent(uuid, name, expiresAtMillis, lastHit));
    }

    public boolean removeOpponent(UUID uuid) {
        return opponents.remove(uuid) != null;
    }

    public Optional<Opponent> lastAttacker(long now) {
        return opponents.values().stream()
                .filter(opponent -> opponent.expiresAtMillis() > now && opponent.lastHit() > 0)
                .max(Comparator.comparingLong(Opponent::lastHit));
    }

    public boolean permitsClaim(Optional<ClaimIdentity> targetClaim) {
        return targetClaim.isEmpty() || targetClaim.equals(originClaim);
    }

    public boolean isExpired() {
        return isExpired(System.currentTimeMillis());
    }

    public boolean isExpired(long now) {
        return opponents.values().stream().noneMatch(opponent -> opponent.expiresAtMillis() > now);
    }

    public long remainingSeconds() {
        long now = System.currentTimeMillis();
        long expiresAtMillis = opponents.values().stream().mapToLong(Opponent::expiresAtMillis).max().orElse(now);
        return Math.max(0L, (expiresAtMillis - now + 999L) / 1000L);
    }

    public record Opponent(UUID uuid, String name, long expiresAtMillis, long lastHit) {
    }
}
