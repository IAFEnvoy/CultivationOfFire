package com.iafenvoy.cofire.registry;

import com.iafenvoy.cofire.CultivationOfFire;
import com.iafenvoy.cofire.alchemy.DoseMatcher;
import com.iafenvoy.saturn.registry.SaturnRegistries;
import com.iafenvoy.saturn.util.matcher.ItemMatcher;
import com.mojang.serialization.MapCodec;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class CofireItemMatchers {
    private CofireItemMatchers() {
    }

    public static final DeferredRegister<MapCodec<? extends ItemMatcher.Entry>> REGISTRY = DeferredRegister.create(SaturnRegistries.ITEM_MATCHER_ENTRY_TYPE, CultivationOfFire.MOD_ID);
    public static final DeferredHolder<MapCodec<? extends ItemMatcher.Entry>, MapCodec<DoseMatcher>> PILL = REGISTRY.register("pill", () -> DoseMatcher.CODEC);
}
