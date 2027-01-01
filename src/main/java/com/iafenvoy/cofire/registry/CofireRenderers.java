package com.iafenvoy.cofire.registry;

import com.iafenvoy.cofire.CultivationOfFire;
import com.iafenvoy.cofire.client.FlameRenderer;
import com.iafenvoy.cofire.crafting.DeskInkRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(value = Dist.CLIENT, modid = CultivationOfFire.MOD_ID)
public final class CofireRenderers {
    private CofireRenderers() {
    }

    @SubscribeEvent
    public static void registerDeskInkRenderer(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(CofireEntityTypes.FLOATING_FLAME.get(), FlameRenderer.Floating::new);
        event.registerBlockEntityRenderer(CofireBlockEntities.SEED.get(), context -> new FlameRenderer());
        event.registerBlockEntityRenderer(CofireBlockEntities.DESK.get(), context -> new DeskInkRenderer());
    }
}
