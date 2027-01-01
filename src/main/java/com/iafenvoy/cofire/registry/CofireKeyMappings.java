package com.iafenvoy.cofire.registry;

import com.iafenvoy.cofire.CultivationOfFire;
import com.iafenvoy.saturn.runtime.keybind.KeyMappingHolder;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;

@EventBusSubscriber(value = Dist.CLIENT, modid = CultivationOfFire.MOD_ID)
public final class CofireKeyMappings {
    private CofireKeyMappings() {
    }

    private static final KeyMapping.Category DAILY = new KeyMapping.Category(Identifier.parse("cofire:daily"));
    private static final KeyMappingHolder INSPECT = new KeyMappingHolder("key.cofire.introspect",
            InputConstants.Type.KEYSYM, InputConstants.KEY_J, DAILY).withServerKey(CofireServerKeys.INTROSPECT);

    private static final KeyMappingHolder HIDE = new KeyMappingHolder("key.cofire.conceal",
            InputConstants.Type.KEYSYM, InputConstants.KEY_K, DAILY).withServerKey(CofireServerKeys.CONCEAL);

    @SubscribeEvent
    public static void register(RegisterKeyMappingsEvent event) {
        event.registerCategory(DAILY);
    }
}
