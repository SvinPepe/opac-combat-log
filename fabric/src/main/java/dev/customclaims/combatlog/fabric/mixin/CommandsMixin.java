package dev.customclaims.combatlog.fabric.mixin;

import com.mojang.brigadier.ParseResults;
import dev.customclaims.combatlog.OpacCombatLog;
import dev.customclaims.combatlog.command.CombatCommandFilter;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
//? if <1.21 {
/*import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
*///?} else {
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//?}

@Mixin(Commands.class)
public class CommandsMixin {
    //? if <1.21 {
    /*@Inject(method = "performCommand", at = @At("HEAD"), cancellable = true)
    private void onPerformCommand(ParseResults<CommandSourceStack> parseResults, String command, CallbackInfoReturnable<Integer> callback) {
        if (opacCombatLog$shouldBlock(parseResults, command)) {
            callback.setReturnValue(0);
        }
    }
    *///?} else {
    @Inject(method = "performCommand", at = @At("HEAD"), cancellable = true)
    private void onPerformCommand(ParseResults<CommandSourceStack> parseResults, String command, CallbackInfo callback) {
        if (opacCombatLog$shouldBlock(parseResults, command)) {
            callback.cancel();
        }
    }
    //?}

    @Unique
    private boolean opacCombatLog$shouldBlock(ParseResults<CommandSourceStack> parseResults, String command) {
        if (!(parseResults.getContext().getSource().getEntity() instanceof ServerPlayer player)) {
            return false;
        }
        if (!OpacCombatLog.getManager().isInCombat(player)) {
            return false;
        }
        if (CombatCommandFilter.isCommandBlocked(command, OpacCombatLog.getConfig().blockedCommands)) {
            CombatCommandFilter.notifyCommandBlocked(player, command);
            return true;
        }
        return false;
    }
}
