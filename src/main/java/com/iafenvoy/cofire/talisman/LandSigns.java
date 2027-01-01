package com.iafenvoy.cofire.talisman;

import com.iafenvoy.cofire.registry.CofireControlEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.Comparator;
import java.util.List;
import java.util.function.BiPredicate;

public final class LandSigns extends MobEffect {
    private static final List<BlockPos> OFFSETS = BlockPos.betweenClosedStream(-8, -8, -8, 8, 8, 8)
            .map(BlockPos::immutable).filter(p -> p.distSqr(BlockPos.ZERO) <= 64)
            .sorted(Comparator.comparingDouble(p -> p.distSqr(BlockPos.ZERO))).toList();
    private final int radius;
    private final SimpleParticleType particle;
    private final BiPredicate<ServerLevel, BlockPos> matches;

    public LandSigns(int color, int radius, SimpleParticleType particle, BiPredicate<ServerLevel, BlockPos> matches) {
        super(MobEffectCategory.BENEFICIAL, color);
        this.radius = radius;
        this.particle = particle;
        this.matches = matches;
    }

    // A single air cell framed on four sides, open along the remaining axis.
    public static boolean vent(ServerLevel level, BlockPos at) {
        if (!level.isEmptyBlock(at)) return false;
        Direction.Axis axis = null;
        int openings = 0;
        for (Direction dir : Direction.values()) {
            BlockPos next = at.relative(dir);
            if (!level.hasChunkAt(next)) return false;
            BlockState state = level.getBlockState(next);
            if (state.isAir()) {
                if (axis != null && axis != dir.getAxis()) return false;
                axis = dir.getAxis();
                openings++;
            } else if (!state.isFaceSturdy(level, next, dir.getOpposite())) return false;
        }
        return openings == 2;
    }

    public static boolean seep(ServerLevel level, BlockPos at) {
        if (!level.isEmptyBlock(at) || level.isRainingAt(at)) return false;
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos wall = at.relative(dir);
            if (!level.hasChunkAt(wall) || !level.getBlockState(wall).isFaceSturdy(level, wall, dir.getOpposite()))
                continue;
            BlockPos water = wall.relative(dir);
            if (level.hasChunkAt(water) && level.getFluidState(water).is(FluidTags.WATER)) return true;
        }
        return false;
    }

    public static boolean mudEdge(ServerLevel level, BlockPos at) {
        if (!level.getBlockState(at.below()).is(Blocks.MUD) || !level.isEmptyBlock(at)
                || level.isDarkOutside() || level.isRaining()
                || !level.canSeeSky(at)) return false;
        // Light updates can trail a newly placed roof. Transparent covers still pass sunlight.
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, at.getX(), at.getZ());
        for (int y = at.getY() + 1; y < top; y++)
            if (!level.getBlockState(at.atY(y)).propagatesSkylightDown()) return false;
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos next = at.below().relative(dir);
            if (level.hasChunkAt(next) && !level.getBlockState(next).is(Blocks.MUD)) return true;
        }
        return false;
    }

    public int reveal(ServerPlayer player) {
        ServerLevel level = player.level();
        BlockPos origin = player.blockPosition();
        // Skip the scan if the search box straddles unloaded terrain.
        for (int x = -this.radius; x <= this.radius; x += 2 * this.radius)
            for (int z = -this.radius; z <= this.radius; z += 2 * this.radius)
                if (!level.hasChunkAt(origin.offset(x, 0, z))) return 0;
        int count = 0;
        for (BlockPos delta : OFFSETS) {
            if (delta.distSqr(BlockPos.ZERO) > this.radius * this.radius) break;
            BlockPos pos = origin.offset(delta);
            if (!level.isInWorldBounds(pos) || !this.matches.test(level, pos)) continue;
            Vec3 point = Vec3.atCenterOf(pos);
            BlockHitResult hit = level.clip(new ClipContext(player.getEyePosition(), point, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            if (hit.getType() != HitResult.Type.MISS) continue;
            level.sendParticles(player, this.particle, false, false, point.x, point.y, point.z, 4, .14, .12, .14, .01);
            if (++count == (this == CofireControlEffects.VENT.get() ? 1 : 12)) break;
        }
        return count;
    }

    public static void scan(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 10 != 0) return;
        if (player.hasEffect(CofireControlEffects.VENT)) CofireControlEffects.VENT.get().reveal(player);
        if (player.hasEffect(CofireControlEffects.SEEP)) CofireControlEffects.SEEP.get().reveal(player);
        if (player.hasEffect(CofireControlEffects.MUD_EDGE)) CofireControlEffects.MUD_EDGE.get().reveal(player);
    }
}
