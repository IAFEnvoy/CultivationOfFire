package com.iafenvoy.cofire.registry.tag;

import com.iafenvoy.cofire.CultivationOfFire;
import com.iafenvoy.mxt.data.formation.Formation;
import com.iafenvoy.mxt.registry.MxtResourceKeys;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;

public final class CofireFormationTags {
    private CofireFormationTags() {
    }

    public static final TagKey<Formation> RELIEF = create("relief");

    private static TagKey<Formation> create(String path) {
        return TagKey.create(MxtResourceKeys.FORMATION, Identifier.fromNamespaceAndPath(CultivationOfFire.MOD_ID, path));
    }
}
