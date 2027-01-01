package com.iafenvoy.cofire.registry;

import com.iafenvoy.cofire.talisman.RiteConsent;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public final class CofireCommands {
    private CofireCommands() {
    }

    public static void commands(RegisterCommandsEvent event) {
        for (boolean guard : new boolean[]{true, false})
            event.getDispatcher().register(Commands.literal(guard ? "cofire_guard" : "cofire_pulse")
                    .then(Commands.argument("caster", EntityArgument.player()).executes(ctx -> {
                        ServerPlayer target = ctx.getSource().getPlayerOrException();
                        ServerPlayer caster = EntityArgument.getPlayer(ctx, "caster");
                        return RiteConsent.agree(target, caster, guard) ? 1 : 0;
                    })));
    }
}
