package dev.customclaims.combatlog.fabric.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.customclaims.combatlog.OpacCombatLog;
import dev.customclaims.combatlog.service.PvPDamageResolver;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Player.class)
public class PlayerDamageMixin {
    @WrapMethod(method = "actuallyHurt")
    private void tagAfterAppliedDamage(DamageSource source, float amount, Operation<Void> original) {
        if (!((Object) this instanceof ServerPlayer victim)) {
            original.call(source, amount);
            return;
        }

        float health = victim.getHealth();
        float absorption = victim.getAbsorptionAmount();
        original.call(source, amount);

        // This runs before the caller dispatches death or handles a totem.
        if (victim.getHealth() < health || victim.getAbsorptionAmount() < absorption) {
            PvPDamageResolver.resolveAttacker(source, victim)
                    .ifPresent(attacker -> OpacCombatLog.getManager().tag(attacker, victim));
        }
    }
}
