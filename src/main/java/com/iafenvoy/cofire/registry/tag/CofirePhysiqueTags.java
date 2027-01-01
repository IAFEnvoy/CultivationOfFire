package com.iafenvoy.cofire.registry.tag;

import com.iafenvoy.cofire.CultivationOfFire;
import com.iafenvoy.mxt.data.cultivation.Physique;
import com.iafenvoy.mxt.registry.MxtResourceKeys;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;

public final class CofirePhysiqueTags {
    private CofirePhysiqueTags() {
    }

    public static final TagKey<Physique> FIRE_SIGHT = create("fire_sight");
    public static final TagKey<Physique> WATER_HEARING = create("water_hearing");

    private static TagKey<Physique> create(String path) {
        return TagKey.create(MxtResourceKeys.PHYSIQUE, Identifier.fromNamespaceAndPath(CultivationOfFire.MOD_ID, path));
    }
}
