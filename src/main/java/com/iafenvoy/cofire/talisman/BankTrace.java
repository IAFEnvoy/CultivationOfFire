package com.iafenvoy.cofire.talisman;

import com.iafenvoy.cofire.registry.CofireAttachments;
import com.iafenvoy.mxt.data.talisman.TalismanType;
import com.iafenvoy.mxt.data.talisman.TalismanUse;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.List;
import java.util.Optional;

public record BankTrace(int duration) implements TalismanType {
    public static final MapCodec<BankTrace> CODEC = Codec.intRange(1, 72000).fieldOf("duration").xmap(BankTrace::new, BankTrace::duration);

    @Override
    public int maxUse() {
        return 1;
    }

    @Override
    public MapCodec<BankTrace> codec() {
        return CODEC;
    }

    public record Mark(ResourceKey<Level> dimension,
                       BlockPos foot, BlockPos water, long until, boolean boarded) {
    }

    public static Optional<Mark> current(ServerPlayer p) {
        return p.hasData(CofireAttachments.BANK_TRACE.get()) ? p.getData(CofireAttachments.BANK_TRACE.get()) : Optional.empty();
    }

    private static boolean intact(ServerPlayer p, BlockPos foot, BlockPos water) {
        ServerLevel level = p.level();
        if (!level.hasChunkAt(foot) || !level.hasChunkAt(water)) return false;
        BlockState base = level.getBlockState(foot);
        return base.isFaceSturdy(level, foot, Direction.UP) && base.getFluidState().isEmpty()
                && level.getFluidState(foot.above()).isEmpty() && level.getBlockState(water).is(Blocks.WATER)
                && level.getFluidState(water).is(Fluids.WATER) && level.getBlockState(water.above()).isAir();
    }

    private Mark locate(ServerPlayer p) {
        if (p.isSpectator() || p.isPassenger() || !p.onGround() || p.isInWater() || current(p).isPresent()) return null;
        BlockPos foot = p.blockPosition().below();
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos water = foot.relative(dir);
            if (intact(p, foot, water))
                return new Mark(p.level().dimension(), foot, water, p.level().getGameTime() + this.duration, false);
        }
        return null;
    }

    @Override
    public Plan plan(TalismanUse use) {
        if (use.user() instanceof ServerPlayer p) {
            if (this.locate(p) != null) return Plan.of(List.of(p));
            p.sendSystemMessage(Component.translatable("cofire.bank.require"), true);
        }
        return Plan.impossible();
    }

    @Override
    public void apply(TalismanUse use, Plan plan) {
        if (plan.runnable() && use.user() instanceof ServerPlayer p) {
            Mark mark = this.locate(p);
            if (mark != null) p.setData(CofireAttachments.BANK_TRACE.get(), Optional.of(mark));
        }
    }

    public static void tick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !p.hasData(CofireAttachments.BANK_TRACE.get())) return;
        Mark m = current(p).orElse(null);
        if (m == null) return;
        boolean boat = p.getVehicle() instanceof AbstractBoat;
        if (!p.isAlive() || !m.dimension.equals(p.level().dimension()) || p.level().getGameTime() >= m.until
                || m.boarded && !boat || !intact(p, m.foot, m.water)) {
            p.removeData(CofireAttachments.BANK_TRACE.get());
            p.sendSystemMessage(Component.translatable("cofire.bank.expired"), true);
            return;
        }
        if (boat && !m.boarded)
            p.setData(CofireAttachments.BANK_TRACE.get(), Optional.of(new Mark(m.dimension, m.foot, m.water, m.until, true)));
        if (p.tickCount % 10 != 0) return;
        int x = m.foot.getX() - p.getBlockX(), z = m.foot.getZ() - p.getBlockZ();
        if (x == 0 && z == 0) {
            p.sendSystemMessage(Component.translatable("cofire.bank.here"), true);
            return;
        }
        String direction = z < 0 ? (x < 0 ? "nw" : x > 0 ? "ne" : "n")
                : z > 0 ? (x < 0 ? "sw" : x > 0 ? "se" : "s") : x < 0 ? "w" : "e";
        p.sendSystemMessage(Component.translatable("cofire.bank." + direction, Math.round(Math.hypot(x, z))), true);
    }
}

