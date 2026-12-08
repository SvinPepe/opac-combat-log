package dev.customclaims.combatlog.service;

import dev.customclaims.combatlog.config.CombatLogConfig;
import dev.customclaims.combatlog.model.CombatTag;
import dev.customclaims.combatlog.opac.OpacCombatHook;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;

public final class CombatManager {
    private final CombatLogConfig config;
    private final Map<UUID, CombatTag> activeTags = new ConcurrentHashMap<>();
    private final Map<UUID, Boolean> hadMayFly = new ConcurrentHashMap<>();
    private final Set<UUID> applyingLogoutPenalty = ConcurrentHashMap.newKeySet();
    private final ClaimBoundaryService claimBoundaryService = new ClaimBoundaryService();
    private long tickCounter = 0L;

    public CombatManager(CombatLogConfig config) {
        this.config = config;
    }

    public CombatLogConfig getConfig() {
        return config;
    }

    public ClaimBoundaryService getClaimBoundaryService() {
        return claimBoundaryService;
    }

    public boolean hasBypass(ServerPlayer player) {
        if (player == null || !config.operatorBypass) {
            return false;
        }
        //? if <26.0 {
        return player.createCommandSourceStack().hasPermission(2);
        //?} else {
        /*var server = player.level().getServer();
        if (server == null) return false;
        return server.getPlayerList().isOp(new net.minecraft.server.players.NameAndId(player.getUUID(), player.getScoreboardName()));
        *///?}
    }

    public boolean isInCombat(ServerPlayer player) {
        if (player == null || hasBypass(player)) {
            return false;
        }
        return getTag(player.getUUID()) != null;
    }

    public CombatTag getTag(UUID playerUuid) {
        CombatTag tag = activeTags.get(playerUuid);
        return tag != null && !tag.isExpired() ? tag : null;
    }

    public void tag(ServerPlayer attacker, ServerPlayer victim) {
        if (attacker == null || victim == null || attacker.getUUID().equals(victim.getUUID())) {
            return;
        }

        if (hasBypass(attacker) || hasBypass(victim) || applyingLogoutPenalty.contains(victim.getUUID())) {
            return;
        }

        long now = System.currentTimeMillis();
        tagPlayer(attacker, victim, now, false);
        tagPlayer(victim, attacker, now, true);
    }

    private void tagPlayer(ServerPlayer player, ServerPlayer opponent, long now, boolean tookDamage) {
        UUID uuid = player.getUUID();
        CombatTag tag = activeTags.get(uuid);

        if (tag == null || tag.isExpired(now)) {
            if (tag != null) {
                finishCombat(player);
            }
            if (config.disableFlight && !player.isCreative() && !player.isSpectator()) {
                hadMayFly.put(uuid, player.getAbilities().mayfly);
            }
            tag = new CombatTag(OpacCombatHook.getClaimIdentity((ServerLevel) player.level(), player.chunkPosition()));
            activeTags.put(uuid, tag);
            claimBoundaryService.startTracking(player);
            sendActionbar(player, Component.literal("⚔ In Combat with " + opponent.getScoreboardName() + "! (" + config.combatDurationSeconds + "s)")
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        }

        long expiry = now + config.combatDurationSeconds * 1000L;
        tag.recordOpponent(opponent.getUUID(), opponent.getScoreboardName(), now, expiry, tookDamage);

        if (config.disableFlight) {
            enforceNoFlight(player);
        }
    }

    private void clearCombat(UUID playerUuid) {
        activeTags.remove(playerUuid);
        hadMayFly.remove(playerUuid);
        claimBoundaryService.removePlayer(playerUuid);
    }

    private void enforceNoFlight(ServerPlayer player) {
        if (player.isCreative() || player.isSpectator()) {
            return;
        }

        boolean updated = false;
        if (player.getAbilities().flying) {
            player.getAbilities().flying = false;
            updated = true;
        }
        if (player.getAbilities().mayfly) {
            player.getAbilities().mayfly = false;
            updated = true;
        }

        if (updated) {
            player.onUpdateAbilities();
        }
    }

    private void finishCombat(ServerPlayer player) {
        UUID uuid = player.getUUID();
        boolean hadFlight = Boolean.TRUE.equals(hadMayFly.get(uuid));
        clearCombat(uuid);
        if (config.restoreFlightAfterCombat && hadFlight && !player.isCreative() && !player.isSpectator()) {
            player.getAbilities().mayfly = true;
            player.onUpdateAbilities();
        }
    }

    public void handlePlayerDeath(ServerPlayer deceased) {
        UUID deceasedUuid = deceased.getUUID();
        finishCombat(deceased);

        if (config.untagOnEnemyDeath) {
            MinecraftServer server = deceased.level().getServer();
            activeTags.forEach((uuid, tag) -> {
                if (tag.removeOpponent(deceasedUuid) && tag.isExpired()) {
                    ServerPlayer opponent = server != null ? server.getPlayerList().getPlayer(uuid) : null;
                    if (opponent != null) {
                        sendActionbar(opponent, Component.literal("⚔ Opponent defeated! You are no longer in combat.")
                                .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
                        finishCombat(opponent);
                    } else {
                        clearCombat(uuid);
                    }
                }
            });
        }
    }

    public void handlePlayerDisconnect(ServerPlayer player) {
        UUID uuid = player.getUUID();
        CombatTag tag = activeTags.get(uuid);
        long now = System.currentTimeMillis();
        MinecraftServer server = player.level().getServer();

        if (tag == null || tag.isExpired(now) || server == null || !player.isAlive() || hasBypass(player)) {
            finishCombat(player);
            return;
        }

        var lastAttacker = tag.lastAttacker(now);
        ServerPlayer attacker = lastAttacker.map(hit -> server.getPlayerList().getPlayer(hit.uuid())).orElse(null);
        DamageSource killSource = attacker != null
                ? player.damageSources().playerAttack(attacker)
                : player.damageSources().genericKill();

        if (!applyingLogoutPenalty.add(uuid)) {
            return;
        }
        try {
            player.hurt(killSource, Float.MAX_VALUE);
            if (player.isAlive()) {
                //? if <26.0 {
                player.kill();
                //?} else {
                /*player.kill((ServerLevel) player.level());
                *///?}
            }
        } finally {
            applyingLogoutPenalty.remove(uuid);
            finishCombat(player);
        }

        if (config.broadcastCombatLog && !player.isAlive()) {
            String opponent = lastAttacker.map(hit -> " with " + hit.name()).orElse("");
            Component message = Component.literal("⚔ " + player.getScoreboardName() + " logged out during combat" + opponent + " and was eliminated!")
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
            server.getPlayerList().broadcastSystemMessage(message, false);
        }
    }

    public void tick(MinecraftServer server) {
        tickCounter++;
        boolean isSecondTick = (tickCounter % 20L == 0L);

        activeTags.forEach((uuid, tag) -> {
            ServerPlayer player = server.getPlayerList().getPlayer(uuid);
            if (player == null) {
                clearCombat(uuid);
                return;
            }

            if (tag.isExpired()) {
                sendActionbar(player, Component.literal("⚔ You are no longer in combat.")
                        .withStyle(ChatFormatting.GREEN));
                finishCombat(player);
                return;
            }

            if (config.disableFlight) {
                enforceNoFlight(player);
            }

            // Boundary validation
            claimBoundaryService.validateAndEnforceBoundary(player, tag);

            // Actionbar timer update
            if (isSecondTick && config.actionbarNotification) {
                long sec = tag.remainingSeconds();
                Component timerMsg = Component.literal("⚔ In Combat: ")
                        .withStyle(ChatFormatting.RED)
                        .append(Component.literal(sec + "s").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD))
                        .append(Component.literal(" (Do not log out!)").withStyle(ChatFormatting.GRAY));
                sendActionbar(player, timerMsg);
            }
        });
    }

    private void sendActionbar(ServerPlayer player, Component component) {
        player.sendSystemMessage(component, true);
    }
}
