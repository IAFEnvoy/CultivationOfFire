package com.iafenvoy.cofire.registry;

import com.iafenvoy.cofire.CultivationOfFire;
import com.iafenvoy.cofire.alchemy.DoseInput;
import com.iafenvoy.cofire.alchemy.SimmerDisplay;
import com.iafenvoy.cofire.client.FlameRenderer;
import com.iafenvoy.cofire.client.NotesReader;
import com.iafenvoy.cofire.crafting.InkDrag;
import com.iafenvoy.cofire.crafting.InkPreview;
import com.iafenvoy.cofire.crafting.SandVeil;
import com.iafenvoy.cofire.forge.ForgeAim;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(value = Dist.CLIENT, modid = CultivationOfFire.MOD_ID)
public final class CofireClientEvents {
    @SubscribeEvent
    public static void renderFlame(RenderPlayerEvent.Post<?> event) {
        FlameRenderer.aroundPlayer(event);
    }

    @SubscribeEvent
    public static void tickDoseInput(ClientTickEvent.Pre event) {
        DoseInput.tick(event);
    }

    @SubscribeEvent
    public static void useDoseInput(InputEvent.InteractionKeyMappingTriggered event) {
        DoseInput.use(event);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void receiveSimmerDisplay(ClientChatReceivedEvent.System event) {
        SimmerDisplay.receive(event);
    }

    @SubscribeEvent
    public static void drawSimmerDisplay(RenderGuiEvent.Post event) {
        SimmerDisplay.draw(event);
    }

    @SubscribeEvent
    public static void openNotesReader(PlayerInteractEvent.RightClickItem event) {
        NotesReader.open(event);
    }

    @SubscribeEvent
    public static void pressInkDrag(InputEvent.InteractionKeyMappingTriggered event) {
        InkDrag.press(event);
    }

    @SubscribeEvent
    public static void dragInkDrag(ClientTickEvent.Post event) {
        InkDrag.drag(event);
    }

    @SubscribeEvent
    public static void tickInkPreview(ClientTickEvent.Post event) {
        InkPreview.tick(event);
    }

    @SubscribeEvent
    public static void fogSandVeil(ViewportEvent.RenderFog event) {
        SandVeil.fog(event);
    }

    @SubscribeEvent
    public static void tickForgeAim(ClientTickEvent.Post event) {
        ForgeAim.tick(event);
    }
}
