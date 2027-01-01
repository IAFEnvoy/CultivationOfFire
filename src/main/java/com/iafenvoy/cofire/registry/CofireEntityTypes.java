package com.iafenvoy.cofire.registry;

import com.iafenvoy.cofire.CultivationOfFire;
import com.iafenvoy.cofire.world.FloatingFlame;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class CofireEntityTypes {
    private CofireEntityTypes() {
    }

    public static final DeferredRegister<EntityType<?>> REGISTRY =
            DeferredRegister.create(BuiltInRegistries.ENTITY_TYPE, CultivationOfFire.MOD_ID);
    public static final DeferredHolder<EntityType<?>, EntityType<FloatingFlame>> FLOATING_FLAME =
            REGISTRY.register("floating_flame", id -> EntityType.Builder
                    .of(FloatingFlame::new, MobCategory.MISC)
                    .sized(.56f, .7f).fireImmune().clientTrackingRange(5)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));
}
