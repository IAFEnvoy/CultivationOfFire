package com.iafenvoy.cofire.registry;

import com.iafenvoy.cofire.block.VeinBlock;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;

public final class CofireRegistries {
    private CofireRegistries() {
    }

    public static void register(IEventBus modEventBus) {
        CofireAttachments.REGISTRY.register(modEventBus);
        CofireEntityActions.REGISTRY.register(modEventBus);
        CofireEntityConditions.REGISTRY.register(modEventBus);
        CofireItemMatchers.REGISTRY.register(modEventBus);
        CofireTalismanTypes.REGISTRY.register(modEventBus);
        CofireFormulaVariables.REGISTRY.register(modEventBus);
        CofireControlEffects.REGISTRY.register(modEventBus);
        CofireEntityTypes.REGISTRY.register(modEventBus);
        CofireCriteriaTriggers.REGISTRY.register(modEventBus);
        modEventBus.addListener(DataPackRegistryEvent.NewRegistry.class, CofireDatapackRegistries::newDatapackRegistries);
        CofireBlocks.REGISTRY.register(modEventBus);
        NeoForge.EVENT_BUS.addListener(BreakBlockEvent.class, VeinBlock::beforeBreak);
        CofireBlockEntities.REGISTRY.register(modEventBus);
        CofireBlockConditions.REGISTRY.register(modEventBus);
        CofireCreativeTabs.REGISTRY.register(modEventBus);
        CofireDataComponents.REGISTRY.register(modEventBus);
        CofireItems.REGISTRY.register(modEventBus);
        CofirePayloads.register(modEventBus);
        CofireEvents.register();
    }
}
