package dev.customclaims.combatlog.opac;

import dev.customclaims.combatlog.OpacCombatLog;
import dev.customclaims.combatlog.compat.WarfareCompat;
import dev.customclaims.combatlog.model.ClaimIdentity;
import dev.customclaims.combatlog.model.CombatTag;
import java.util.Optional;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import xaero.pac.common.claims.player.api.IPlayerChunkClaimAPI;
import xaero.pac.common.server.api.OpenPACServerAPI;

public final class OpacCombatHook {
    private static final Logger LOGGER = LoggerFactory.getLogger("OPACCombatLog");

    public static Optional<ClaimIdentity> getClaimIdentity(ServerLevel level, ChunkPos chunkPos) {
        if (level == null) {
            return Optional.empty();
        }

        try {
            var config = OpacCombatLog.getConfig();
            if (config != null && config.treatWarChunksAsWilderness && WarfareCompat.isContestedWarChunk(level, chunkPos)) {
                return Optional.empty();
            }
        } catch (Exception ignored) {
        }

        MinecraftServer server = level.getServer();
        if (server == null) {
            return Optional.empty();
        }

        try {
            OpenPACServerAPI api = OpenPACServerAPI.get(server);
            if (api == null || api.getServerClaimsManager() == null) {
                return Optional.empty();
            }

            //? if <26.0 {
            var dimension = level.dimension().location();
            //?} else {
            /*var dimension = level.dimension().identifier();
            *///?}
            IPlayerChunkClaimAPI claim = api.getServerClaimsManager().get(dimension, chunkPos);
            if (claim == null) {
                return Optional.empty();
            }

            return Optional.of(new ClaimIdentity(dimension.toString(), claim.getPlayerId(), claim.getSubConfigIndex()));
        } catch (Exception e) {
            LOGGER.warn("Error checking claim with OPAC: {}", e.getMessage());
            return Optional.empty();
        }
    }

    public static boolean canEnterChunk(ServerLevel level, ChunkPos targetChunk, CombatTag tag) {
        return tag == null || tag.isExpired() || tag.permitsClaim(getClaimIdentity(level, targetChunk));
    }
}
