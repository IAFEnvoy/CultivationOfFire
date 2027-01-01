package com.iafenvoy.cofire.crafting;

import com.iafenvoy.cofire.registry.CofireItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.neoforge.client.event.ViewportEvent;

public final class SandVeil {
    public static void fog(ViewportEvent.RenderFog event) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || !p.getCooldowns().isOnCooldown(CofireItems.G_WRAP.get().getDefaultInstance())) return;
        event.setNearPlaneDistance(Math.min(3, event.getNearPlaneDistance()));
        event.setFarPlaneDistance(Math.min(8, event.getFarPlaneDistance()));
    }
}
