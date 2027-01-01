package com.iafenvoy.cofire.alchemy;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;

public final class DoseInput {
    private static LocalPlayer user;
    private static InteractionHand hand;
    private static String target;

    public static void tick(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || !mc.options.keyUse.isDown() || player != user) user = null;
        if (player == null || !player.isUsingItem() || !mc.options.keyUse.isDown()) return;
        target = DoseFeedback.target(player.getUseItem());
        if (target != null) {
            user = player;
            hand = player.getUsedItemHand();
        } else user = null;
    }

    // Holding use through the last bite would otherwise immediately try the next pill.
    public static void use(InputEvent.InteractionKeyMappingTriggered event) {
        if (user == null || !event.isUseItem() || Minecraft.getInstance().player != user) return;
        if (target.equals(DoseFeedback.target(user.getItemInHand(hand)))) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }
}
