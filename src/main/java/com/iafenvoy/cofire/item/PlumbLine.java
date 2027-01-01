package com.iafenvoy.cofire.item;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NonNull;

import java.util.Optional;

public final class PlumbLine extends Item {
    public PlumbLine(Properties properties) {
        super(properties.stacksTo(1));
    }

    public record Drop(int blocks, boolean water) {
    }

    public static Optional<Drop> measure(Level level, BlockPos mouth) {
        for (int depth = 0; depth <= 12; depth++) {
            BlockPos at = mouth.below(depth);
            if (level.isOutsideBuildHeight(at) || !level.isLoaded(at)) return Optional.empty();
            BlockState state = level.getBlockState(at);
            FluidState fluid = state.getFluidState();
            if (fluid.is(FluidTags.WATER) || !state.getCollisionShape(level, at).isEmpty())
                return depth == 0 ? Optional.empty() : Optional.of(new Drop(depth, fluid.is(FluidTags.WATER)));
            if (!fluid.isEmpty()) return Optional.empty();
        }
        return Optional.of(new Drop(13, false));
    }

    @Override
    public @NonNull InteractionResult onItemUseFirst(@NonNull ItemStack stack, UseOnContext ctx) {
        Player p = ctx.getPlayer();
        if (p == null || ctx.getClickedFace() != Direction.UP) return InteractionResult.PASS;
        if (!(ctx.getLevel() instanceof ServerLevel world)) return InteractionResult.SUCCESS;
        BlockPos rim = ctx.getClickedPos();
        BlockPos mouth = rim.relative(p.getDirection());
        if (p.isSpectator() || !p.isWithinBlockInteractionRange(rim, 0) || p.getCooldowns().isOnCooldown(stack))
            return InteractionResult.FAIL;
        if (!world.isLoaded(mouth) || !world.getBlockState(rim).isFaceSturdy(world, rim, Direction.UP)
                || world.clip(new ClipContext(p.getEyePosition(), mouth.getCenter(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() != HitResult.Type.MISS) {
            p.sendSystemMessage(Component.translatable("cofire.plumb.rim"));
            return InteractionResult.SUCCESS;
        }
        Optional<Drop> reading = measure(world, mouth);
        if (reading.isEmpty()) {
            p.sendSystemMessage(Component.translatable("cofire.plumb.none"));
            return InteractionResult.SUCCESS;
        }
        Drop drop = reading.get();
        Vec3 top = mouth.getCenter();
        for (int n = 0; n < Math.min(12, drop.blocks()); n++)
            world.sendParticles(ParticleTypes.CRIT, top.x, top.y - n, top.z, 1, 0, 0, 0, 0);
        p.sendSystemMessage(drop.blocks() > 12
                ? Component.translatable("cofire.plumb.deep")
                : Component.translatable(drop.water() ? "cofire.plumb.water" : "cofire.plumb.floor", drop.blocks()));
        p.getCooldowns().addCooldown(stack, 10);
        return InteractionResult.SUCCESS;
    }
}