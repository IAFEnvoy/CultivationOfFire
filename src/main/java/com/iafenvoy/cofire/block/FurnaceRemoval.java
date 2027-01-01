package com.iafenvoy.cofire.block;

import com.iafenvoy.cofire.registry.CofireAttachments;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Removing a sibling part synchronously calls the same removal hook.
 */
public final class FurnaceRemoval {
    private record Site(ServerLevel level, BlockPos base) {
    }

    private static final ThreadLocal<Set<Site>> ACTIVE = ThreadLocal.withInitial(HashSet::new);

    public record Pending(BlockPos base, BlockPos at, BlockState expected) {
        public static final Codec<Pending> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("base").forGetter(Pending::base),
                BlockPos.CODEC.fieldOf("pos").forGetter(Pending::at),
                BlockState.CODEC.fieldOf("part").forGetter(Pending::expected)).apply(i, Pending::new));

        boolean matches(BlockState actual) {
            if (!actual.is(this.expected.getBlock())) return false;
            if (actual.getBlock() instanceof LotusFurnace furnace) return furnace.samePart(this.expected, actual);
            return actual.getBlock() instanceof BerryStill && BerryStill.samePart(this.expected, actual);
        }
    }

    public static void onLevelTickPre(LevelTickEvent.Pre event) {
        if (event.getLevel() instanceof ServerLevel level && level.hasData(CofireAttachments.FURNACE_REMOVALS.get()))
            flush(level);
    }

    private static void clear(ServerLevel level, BlockPos at) {
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            if (!level.hasChunkAt(at.relative(direction))) {
                // Vanilla neighbor and shape propagation can synchronously load the other side.
                Block old = level.getBlockState(at).getBlock();
                BlockState air = Blocks.AIR.defaultBlockState();
                if (!level.setBlock(at, air, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE)) return;
                // Notify loaded neighbors individually. Limit shape propagation at the chunk seam.
                for (Direction side : Direction.values()) {
                    BlockPos neighbor = at.relative(side);
                    if (!level.hasChunkAt(neighbor)) continue;
                    level.neighborChanged(neighbor, old, null);
                    BlockState state = level.getBlockState(neighbor);
                    BlockState next = state.updateShape(level, level, neighbor, side.getOpposite(), at,
                            level.getBlockState(at), level.getRandom());
                    if (next == state) continue;
                    // destroyBlock always broadcasts in all directions, even at recursion depth zero.
                    if (next.isAir()) {
                        Block.dropResources(state, level, neighbor, level.getBlockEntity(neighbor));
                        next = state.getFluidState().createLegacyBlock();
                    }
                    level.setBlock(neighbor, next, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                }
                return;
            }
        }
        level.removeBlock(at, false);
    }

    static void removePart(ServerLevel level, BlockPos base, BlockPos at, BlockState expected) {
        FurnaceRemoval.Pending part = new Pending(base.immutable(), at.immutable(), expected);
        if (level.hasChunkAt(at)) {
            if (part.matches(level.getBlockState(at))) clear(level, at);
            return;
        }
        ArrayList<FurnaceRemoval.Pending> pending = new ArrayList<>(level.getData(CofireAttachments.FURNACE_REMOVALS.get()));
        pending.removeIf(old -> old.at.equals(at));
        pending.add(part);
        level.setData(CofireAttachments.FURNACE_REMOVALS.get(), List.copyOf(pending));
    }

    static boolean pending(BlockState state, LootParams.Builder params) {
        ServerLevel level = params.getLevel();
        if (!level.hasData(CofireAttachments.FURNACE_REMOVALS.get())) return false;
        BlockPos at = BlockPos.containing(params.getParameter(LootContextParams.ORIGIN));
        return level.getData(CofireAttachments.FURNACE_REMOVALS.get()).stream().anyMatch(part -> part.at.equals(at) && part.matches(state));
    }

    private static void flush(ServerLevel level) {
        List<FurnaceRemoval.Pending> queued = level.getData(CofireAttachments.FURNACE_REMOVALS.get());
        List<Pending> done = null;
        for (FurnaceRemoval.Pending part : queued) {
            if (!level.hasChunkAt(part.at)) continue;
            if (part.matches(level.getBlockState(part.at))) {
                dismantle(level, part.base, () -> clear(level, part.at));
                if (part.matches(level.getBlockState(part.at))) continue;
            }
            if (done == null) done = new ArrayList<>();
            done.add(part);
        }
        if (done == null) return;
        ArrayList<FurnaceRemoval.Pending> remaining = new ArrayList<>(level.getData(CofireAttachments.FURNACE_REMOVALS.get()));
        remaining.removeAll(done);
        if (remaining.isEmpty()) level.removeData(CofireAttachments.FURNACE_REMOVALS.get());
        else level.setData(CofireAttachments.FURNACE_REMOVALS.get(), List.copyOf(remaining));
    }

    public FurnaceRemoval() {
    }

    static void dismantle(ServerLevel level, BlockPos base, Runnable removeParts) {
        Set<FurnaceRemoval.Site> sites = ACTIVE.get();
        FurnaceRemoval.Site site = new Site(level, base.immutable());
        if (!sites.add(site)) return;
        try {
            removeParts.run();
        } finally {
            sites.remove(site);
            if (sites.isEmpty()) ACTIVE.remove();
        }
    }
}
