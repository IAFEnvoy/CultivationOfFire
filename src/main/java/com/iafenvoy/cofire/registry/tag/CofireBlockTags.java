package com.iafenvoy.cofire.registry.tag;

import com.iafenvoy.cofire.CultivationOfFire;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

public final class CofireBlockTags {
    private CofireBlockTags() {
    }

    public static final TagKey<Block> GUARD_BLOSSOMS = create("guard_blossoms");
    public static final TagKey<Block> SURVEY_PLANTS = create("survey_plants");
    public static final TagKey<Block> TURBID_BED = create("turbid_bed");
    public static final TagKey<Block> WIND_SCREEN = create("wind_screen");

    public static TagKey<Block> plantSoil(String soil) {
        return create("rbc/plant_soil_" + soil);
    }

    private static TagKey<Block> create(String path) {
        return TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(CultivationOfFire.MOD_ID, path));
    }
}
