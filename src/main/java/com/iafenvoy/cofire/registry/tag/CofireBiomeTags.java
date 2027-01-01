package com.iafenvoy.cofire.registry.tag;

import com.iafenvoy.cofire.CultivationOfFire;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;

public final class CofireBiomeTags {
    public static TagKey<Biome> plantRegion(String region) {
        return create("rbc/plant_" + region);
    }

    private static TagKey<Biome> create(String path) {
        return TagKey.create(Registries.BIOME, Identifier.fromNamespaceAndPath(CultivationOfFire.MOD_ID, path));
    }
}
