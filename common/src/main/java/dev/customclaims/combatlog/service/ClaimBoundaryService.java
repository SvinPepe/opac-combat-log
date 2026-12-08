package dev.customclaims.combatlog.service;

import dev.customclaims.combatlog.model.CombatTag;
import dev.customclaims.combatlog.opac.OpacCombatHook;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

public final class ClaimBoundaryService {
    private final Map<UUID, ValidPosition> lastValidPositions = new ConcurrentHashMap<>();

    public void startTracking(ServerPlayer player) {
        lastValidPositions.put(player.getUUID(),
                new ValidPosition((ServerLevel) player.level(), player.chunkPosition(), player.position()));
    }

    public void removePlayer(UUID playerUuid) {
        lastValidPositions.remove(playerUuid);
    }

    public void validateAndEnforceBoundary(ServerPlayer player, CombatTag tag) {
        ServerLevel level = (ServerLevel) player.level();
        if (OpacCombatHook.canEnterChunk(level, player.chunkPosition(), tag)) {
            startTracking(player);
            return;
        }

        ValidPosition checkpoint = lastValidPositions.get(player.getUUID());
        if (checkpoint != null && checkpoint.level() == level && OpacCombatHook.canEnterChunk(level, checkpoint.chunk(), tag)) {
            enforceRollback(player, level, checkpoint.position());
        }
    }

    private void enforceRollback(ServerPlayer player, ServerLevel level, Vec3 lastValid) {
        Vec3 attemptedPosition = player.position();
        // Reset movement speed
        player.setDeltaMovement(Vec3.ZERO);

        Entity vehicle = player.getVehicle();
        if (vehicle != null) {
            vehicle.setDeltaMovement(Vec3.ZERO);
            vehicle.teleportTo(lastValid.x, lastValid.y, lastValid.z);
        }

        if (player.connection != null) {
            player.connection.teleport(lastValid.x, lastValid.y, lastValid.z, player.getYRot(), player.getXRot());
        } else {
            player.teleportTo(lastValid.x, lastValid.y, lastValid.z);
        }

        // Apply a small knockback vector away from target chunk
        Vec3 pushback = lastValid.subtract(attemptedPosition).normalize().scale(0.3);
        if (pushback.lengthSqr() > 0.001) {
            player.push(pushback.x, 0.1, pushback.z);
            player.hurtMarked = true;
        }

        level.playSound(
                null,
                lastValid.x, lastValid.y, lastValid.z,
                SoundEvents.SHIELD_BLOCK,
                SoundSource.PLAYERS,
                1.0f,
                1.0f
        );

        level.sendParticles(
                ParticleTypes.ENCHANTED_HIT,
                lastValid.x, lastValid.y + 1.0, lastValid.z,
                15,
                0.3, 0.5, 0.3,
                0.1
        );

        player.sendSystemMessage(
                Component.literal("⚔ You cannot enter claims while in combat!")
                        .withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                true
        );
    }

    private record ValidPosition(ServerLevel level, ChunkPos chunk, Vec3 position) {
    }
}
