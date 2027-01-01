package com.iafenvoy.cofire.alchemy;

import com.iafenvoy.cofire.item.PotItem;
import com.iafenvoy.cofire.registry.CofireDataComponents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

public final class SimmerDisplay {
    private static Component reading;
    private static int expires, stage;

    public static void receive(ClientChatReceivedEvent.System event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !event.isOverlay() || !(player.getMainHandItem().getItem() instanceof PotItem)
                || !(event.getMessage().getContents() instanceof TranslatableContents text)
                || !text.getKey().equals("cofire.pot.meter")) return;
        stage = player.getMainHandItem().getOrDefault(CofireDataComponents.BREW.get(), 0);
        reading = event.getMessage();
        expires = player.tickCount + 8;
        event.setCanceled(true);
    }

    public static void draw(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (reading == null) return;
        if (mc.player == null || stage == 0 || stage == 4 || stage == 5 || stage == 7
                || mc.player.getMainHandItem().getOrDefault(CofireDataComponents.BREW.get(), 0) != stage
                || mc.player.tickCount >= expires || expires - mc.player.tickCount > 8
                || !(mc.player.getMainHandItem().getItem() instanceof PotItem)) {
            reading = null;
            return;
        }
        if (mc.options.hideGui) return;
        GuiGraphicsExtractor graphics = event.getGuiGraphics();
        int width = mc.getWindow().getGuiScaledWidth();
        int y = mc.getWindow().getGuiScaledHeight() / 4;
        for (FormattedCharSequence line : mc.font.split(reading, width - 20)) {
            int x = (width - mc.font.width(line)) / 2;
            graphics.fill(x - 5, y - 2, width - x + 5, y + mc.font.lineHeight + 1, 0xCF141119);
            graphics.text(mc.font, line, x, y, 0xFFFFFFFF, true);
            y += mc.font.lineHeight + 3;
        }
    }

    private SimmerDisplay() {
    }
}
