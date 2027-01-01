package com.iafenvoy.cofire.registry;

import com.iafenvoy.cofire.CultivationOfFire;
import com.iafenvoy.cofire.cultivation.Whisper;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

@EventBusSubscriber(value = Dist.CLIENT, modid = CultivationOfFire.MOD_ID)
public final class CofireClientCommands {
    private CofireClientCommands() {
    }

    @SubscribeEvent
    public static void commands(RegisterClientCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("chuanyin");
        for (String action : new String[]{"invite", "accept", "deny", "allow", "echo", "stop", "send", "confirm"}) {
            StringArgumentType args = StringArgumentType.greedyString();
            root.then(Commands.literal(action).then(Commands.argument("args", args)
                    .executes(ctx -> {
                        String data = action + " " + ctx.getArgument("args", String.class);
                        if (data.length() > 128) return 0;
                        ClientPacketDistributor.sendToServer(new Whisper.Request(data));
                        return 1;
                    })));
        }
        event.getDispatcher().register(root);
    }
}
