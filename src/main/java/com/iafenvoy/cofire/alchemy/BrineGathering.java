package com.iafenvoy.cofire.alchemy;

import com.iafenvoy.cofire.registry.CofireItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.Optional;

public final class BrineGathering {
    public BrineGathering() {
    }

    public static boolean shore(String biome, int height, long clock) {
        long time = Math.floorMod(clock, 24000);
        return time >= 10000 && time < 14000 && coastal(biome, height);
    }

    public static boolean coastal(String biome, int height) {
        return height <= 72 && (biome.contains("beach") || biome.contains("shore") || biome.contains("ocean"));
    }

    public static boolean wet(Level level, BlockPos pos) {
        if (level.getFluidState(pos.below()).is(FluidTags.WATER)) return true;
        for (Direction direction : Direction.Plane.HORIZONTAL)
            for (int distance = 1; distance <= 2; distance++) {
                BlockPos near = pos.relative(direction, distance);
                if (level.hasChunkAt(near) && (level.getFluidState(near).is(FluidTags.WATER)
                        || level.getFluidState(near.below()).is(FluidTags.WATER))) return true;
            }
        return false;
    }

    public static void gather(PlayerInteractEvent.RightClickBlock event) {
        if (!event.getItemStack().is(Items.GLASS_BOTTLE)) return;
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);
        if (!state.is(Blocks.SAND) && !state.is(Blocks.RED_SAND)) return;
        Optional<ResourceKey<Biome>> biome = level.getBiome(pos).unwrapKey();
        if (biome.isEmpty() || !shore(biome.get().identifier().getPath(), pos.getY(), level.getOverworldClockTime())
                || !wet(level, pos)) return;
        Player player = event.getEntity();
        if (!player.mayBuild()) return;
        if (!level.isClientSide()) {
            player.setItemInHand(event.getHand(), ItemUtils.createFilledResult(event.getItemStack(), player,
                    CofireItems.NATURE_BRINE.get().getDefaultInstance()));
            level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 1, 1);
        }
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }
}
