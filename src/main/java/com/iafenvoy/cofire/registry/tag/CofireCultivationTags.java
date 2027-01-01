package com.iafenvoy.cofire.registry.tag;

import com.iafenvoy.cofire.CultivationOfFire;
import com.iafenvoy.mxt.data.cultivation.Cultivation;
import com.iafenvoy.mxt.registry.MxtResourceKeys;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;

public final class CofireCultivationTags {
    private CofireCultivationTags() {
    }

    public static final TagKey<Cultivation> HEARTH_METHODS = create("hearth_methods");

    private static TagKey<Cultivation> create(String path) {
        return TagKey.create(MxtResourceKeys.CULTIVATION, Identifier.fromNamespaceAndPath(CultivationOfFire.MOD_ID, path));
    }
}
