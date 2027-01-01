package com.iafenvoy.cofire.item;

import com.iafenvoy.cofire.world.WorldAccess;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jspecify.annotations.NonNull;

public final class LimeMortar extends Item {
    public LimeMortar(Properties properties) {
        super(properties);
    }

    private static boolean supported(ServerLevel world, BlockPos gap, Direction side) {
        BlockPos at = gap.relative(side);
        return world.getBlockState(at).isFaceSturdy(world, at, side.getOpposite());
    }

    private static boolean breach(ServerLevel world, BlockPos gap) {
        BlockState water = world.getBlockState(gap);
        if (!water.is(Blocks.WATER) || water.getFluidState().isSource()
                || !supported(world, gap, Direction.DOWN)) return false;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (!supported(world, gap, side) || !supported(world, gap, side.getOpposite())) continue;
            FluidState inlet = world.getFluidState(gap.relative(side.getClockWise()));
            FluidState outlet = world.getFluidState(gap.relative(side.getCounterClockWise()));
            if (inlet.is(FluidTags.WATER) && inlet.getAmount() > water.getFluidState().getAmount()
                    || outlet.is(FluidTags.WATER) && outlet.getAmount() > water.getFluidState().getAmount())
                return true;
        }
        return false;
    }

    @Override
    public @NonNull InteractionResult useOn(UseOnContext ctx) {
        if (ctx.getLevel().isClientSide()) return InteractionResult.SUCCESS;
        if (!(ctx.getPlayer() instanceof ServerPlayer p) || !p.isAlive() || !p.mayBuild()
                || p.isSpectator() || ctx.getItemInHand().isEmpty()) return InteractionResult.FAIL;
        ServerLevel world = p.level();
        BlockPos face = ctx.getClickedPos();
        BlockPos gap = face.relative(ctx.getClickedFace());
        if (!world.isInWorldBounds(gap) || !world.hasChunksAt(gap.offset(-1, 0, -1), gap.offset(1, 0, 1))
                || !world.getWorldBorder().isWithinBounds(gap) || !p.isWithinBlockInteractionRange(face, 0)
                || !p.isWithinBlockInteractionRange(gap, 0)
                || !WorldAccess.allows(world, p, face, FormationProtection.Action.INTERACT, FormationProtection.Action.ITEM_USE)
                || !WorldAccess.allows(world, p, gap, FormationProtection.Action.PLACE))
            return InteractionResult.FAIL;
        BlockState plug = Blocks.PACKED_MUD.defaultBlockState();
        if (!breach(world, gap) || !world.isUnobstructed(plug, gap, CollisionContext.of(p))) {
            p.sendSystemMessage(Component.translatable("cofire.mortar.site"), true);
            return InteractionResult.FAIL;
        }
        if (!world.setBlockAndUpdate(gap, plug)) return InteractionResult.FAIL;
        ctx.getItemInHand().consume(1, p);
        world.playSound(null, gap, SoundEvents.MUD_PLACE, SoundSource.BLOCKS, 1, 1);
        p.sendSystemMessage(Component.translatable("cofire.mortar.done"), true);
        return InteractionResult.SUCCESS;
    }
}
