package com.iafenvoy.cofire.data.condition;

import com.iafenvoy.cofire.registry.tag.CofireBiomeTags;
import com.iafenvoy.cofire.registry.tag.CofireBlockTags;
import com.iafenvoy.saturn.data.condition.BlockCondition;
import com.iafenvoy.saturn.data.context.condition.BlockConditionContext;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.NonNull;

import java.util.List;

public record PlantSite(String region, String soil, List<Identifier> substrate, int water) implements BlockCondition {
    public static final MapCodec<PlantSite> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.STRING.fieldOf("region").forGetter(PlantSite::region),
            Codec.STRING.fieldOf("soil").forGetter(PlantSite::soil),
            Identifier.CODEC.listOf().fieldOf("substrate").forGetter(PlantSite::substrate),
            Codec.intRange(-1, 1).fieldOf("water").forGetter(PlantSite::water)
    ).apply(i, PlantSite::new));

    @Override
    public @NonNull MapCodec<PlantSite> codec() {
        return CODEC;
    }

    @Override
    public boolean test(BlockConditionContext context) {
        Level level = context.level();
        BlockPos pos = context.pos();
        if (!level.hasChunkAt(pos) || !level.getBiome(pos).is(CofireBiomeTags.plantRegion(this.region))) return false;
        if (this.region.equals("deep") && pos.getY() > 0) return false;
        if (switch (this.region) {
            case "deep", "cave", "seacave" -> level.canSeeSky(pos);
            default -> false;
        }) return false;
        BlockState root = level.getBlockState(pos.below());
        if (!root.is(CofireBlockTags.plantSoil(this.soil)))
            return false;
        if (!this.substrate.contains(BuiltInRegistries.BLOCK.getKey(root.getBlock())) &&
                !this.substrate.contains(BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos.below(2)).getBlock())))
            return false;
        if (this.water == 0) return true;
        boolean wet = false;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos side = pos.relative(d);
            if (!level.hasChunkAt(side)) return false;
            wet |= level.getFluidState(side).is(FluidTags.WATER) || level.getFluidState(side.below()).is(FluidTags.WATER);
        }
        return wet == (this.water > 0);
    }
}
