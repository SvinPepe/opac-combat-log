package dev.customclaims.combatlog.model;

import java.util.UUID;

public record ClaimIdentity(String dimension, UUID owner, int subConfigIndex) {
}
