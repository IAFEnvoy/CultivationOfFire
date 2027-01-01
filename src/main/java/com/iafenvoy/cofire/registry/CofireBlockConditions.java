package com.iafenvoy.cofire.registry;

import com.iafenvoy.cofire.CultivationOfFire;
import com.iafenvoy.cofire.data.condition.PlantSite;
import com.iafenvoy.saturn.data.condition.BlockCondition;
import com.iafenvoy.saturn.registry.SaturnRegistries;
import com.mojang.serialization.MapCodec;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class CofireBlockConditions {
    public static final DeferredRegister<MapCodec<? extends BlockCondition>> REGISTRY = DeferredRegister.create(SaturnRegistries.BLOCK_CONDITION_TYPE, CultivationOfFire.MOD_ID);

    public static final DeferredHolder<MapCodec<? extends BlockCondition>, MapCodec<PlantSite>> PLANT_SITE = REGISTRY.register("plant_site", () -> PlantSite.CODEC);
}
