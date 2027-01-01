package com.iafenvoy.cofire;

import com.iafenvoy.cofire.registry.CofireRegistries;
import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

@Mod(CultivationOfFire.MOD_ID)
public class CultivationOfFire {
    public static final String MOD_ID = "cofire";
    public static final Logger LOGGER = LogUtils.getLogger();

    public CultivationOfFire(IEventBus modEventBus) {
        CofireRegistries.register(modEventBus);
    }
}
