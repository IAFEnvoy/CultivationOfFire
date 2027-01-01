package com.iafenvoy.cofire.block;

import com.iafenvoy.cofire.registry.CofireAttachments;
import com.iafenvoy.cofire.registry.CofireBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.Locale;

public enum VeinSite {
    ANY, VENTILATED, COLD_FIRE, DOUBLE_FACE, PAIRED, NIGHT, FAULT, DIVERTED, LIGHTNING;

    public static boolean night(long ticks) {
        long time = Math.floorMod(ticks, 24000);
        return time >= 13000 && time < 22500;
    }

    private static boolean air(Level level, BlockPos pos) {
        return level.hasChunkAt(pos) && level.getBlockState(pos).isAir();
    }

    public boolean ready(Level level, BlockPos pos) {
        if (this == DIVERTED) return StormWindow.nearby(level, pos, CofireAttachments.DIVERTED.get(), 24000);
        if (this == LIGHTNING) return StormWindow.ready(level, pos);
        if (this == ANY) return true;
        if (this == FAULT) return RidgeSurvey.Rite.FAULT.ready(level, pos);
        if (this == NIGHT) return RidgeSurvey.Rite.METEOR.ready(level, pos);
        if (this == DOUBLE_FACE && !(air(level, pos.east()) && air(level, pos.west()))) return false;
        int open = 0;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos side = pos.relative(direction);
            if (!level.hasChunkAt(side)) continue;
            BlockState state = level.getBlockState(side);
            switch (this) {
                case VENTILATED -> {
                    if (state.isAir() && ++open == 2) return true;
                }
                case COLD_FIRE -> {
                    if ((state.is(Blocks.CAMPFIRE) || state.is(Blocks.BLAST_FURNACE))
                            && !state.getValue(BlockStateProperties.LIT)) return true;
                }
                case DOUBLE_FACE -> {
                    if (state.is(Blocks.TUFF) || state.is(Blocks.CALCITE)) return true;
                }
                case PAIRED -> {
                    if (across(level, pos, direction, true)) return true;
                }
                default -> {
                }
            }
        }
        return false;
    }

    public static boolean pairedPrismarine(Level level, BlockPos pos) {
        for (Direction direction : Direction.Plane.HORIZONTAL) if (across(level, pos, direction, false)) return true;
        return false;
    }

    private static boolean across(Level level, BlockPos pos, Direction direction, boolean allowVein) {
        int water = 0;
        for (int n = 1; n <= 8; n++) {
            BlockPos other = pos.relative(direction, n);
            if (!level.hasChunkAt(other)) break;
            BlockState state = level.getBlockState(other);
            if (water >= 2 && ((pos.getX() >> 4) != (other.getX() >> 4) || (pos.getZ() >> 4) != (other.getZ() >> 4))
                    && (state.is(Blocks.PRISMARINE) || allowVein && state.is(CofireBlocks.VEIN_AXIS.get())))
                return true;
            if (level.getFluidState(other.below()).is(FluidTags.WATER)) water++;
            else if (n != 1) break;
        }
        return false;
    }

    public String hint() {
        return "cofire.vein." + this.name().toLowerCase(Locale.ROOT);
    }
}
