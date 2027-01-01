package com.iafenvoy.cofire.item;

import com.iafenvoy.cofire.crafting.PaperStock;
import com.iafenvoy.cofire.registry.CofireDataComponents;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.cofire.talisman.MudTrace;
import com.iafenvoy.cofire.world.WorldAccess;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemCooldowns;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NonNull;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

public final class FieldFind extends Item {
    public enum Kind {CLEAR_ASH, EMBER_FEATHER, MOON_SILT, TIDE_MARROW, BEE_WAX, SALT_HEART, WELL_ECHO, RIVER_GLASS, MIRROR_RAIN, HOLLOW_SEED}

    private record Reading(ResourceKey<Level> key, BlockPos pos, Vec3 point, long time,
                           int pressure) {
    }

    private static final Map<ServerPlayer, Reading> SAMPLES = new WeakHashMap<>();
    private static final String SILT = "cofire:silt_until";
    private static final Map<Level, Map<BlockPos, Long>> SMOTHERED = new WeakHashMap<>();

    static boolean smothered(Level level, BlockPos pos) {
        Map<BlockPos, Long> entries = SMOTHERED.get(level);
        return entries != null && entries.getOrDefault(pos, 0L) > level.getGameTime();
    }

    private final Kind kind;

    public FieldFind(Properties properties, Kind kind) {
        super(properties);
        this.kind = kind;
    }

    private static InteractionResult report(ServerPlayer p, boolean success, String message, Object... args) {
        if (success) p.getMainHandItem().consume(1, p);
        p.sendSystemMessage(Component.translatable("cofire.sample." + message, args), true);
        return InteractionResult.SUCCESS;
    }

    private static boolean readable(ServerPlayer p, BlockPos pos) {
        return p.level().hasChunkAt(pos) && WorldAccess.allows(p.level(), p, pos, FormationProtection.Action.ITEM_USE);
    }

    private static void mark(ServerPlayer p, BlockPos pos) {
        p.level().sendParticles(p, ParticleTypes.END_ROD, false, false, pos.getX() + .5, pos.getY() + .85, pos.getZ() + .5,
                10, .15, .12, .15, .01);
    }

    static void current(ServerPlayer p) {
        ItemStack pole = p.getOffhandItem().getItem() instanceof SoundingPole ? p.getOffhandItem() : p.getMainHandItem();
        if (!(pole.getItem() instanceof SoundingPole) || !pole.has(DataComponents.CUSTOM_DATA)) return;
        ServerLevel l = p.level();
        long end = pole.get(DataComponents.CUSTOM_DATA).copyTag().getLongOr(SILT, 0);
        if (end <= 0) return;
        BlockPos at = p.blockPosition();
        if (!l.getFluidState(at).is(FluidTags.WATER)) at = at.below();
        boolean muddy = l.getFluidState(at).is(FluidTags.WATER) && l.getBlockState(at.below()).is(Blocks.MUD);
        if (muddy || end <= l.getGameTime()) {
            CustomData.update(DataComponents.CUSTOM_DATA, pole, t -> t.remove(SILT));
            if (muddy) report(p, false, "mud");
            return;
        }
        if (!readable(p, at) || !l.getFluidState(at).is(FluidTags.WATER)) return;
        Vec3 v = l.getFluidState(at).getFlow(l, at);
        if (v.horizontalDistanceSqr() > .001) l.sendParticles(p, ParticleTypes.END_ROD, false, false,
                p.getX(), p.getY() + .35, p.getZ(), 0, v.x, 0, v.z, .2);
    }

    @Override
    public @NonNull InteractionResult onItemUseFirst(@NonNull ItemStack stack, @NonNull UseOnContext ctx) {
        if (this.kind != Kind.EMBER_FEATHER || ctx.getHand() != InteractionHand.MAIN_HAND || ctx.getPlayer() == null
                || ctx.getPlayer().isShiftKeyDown()) return InteractionResult.PASS;
        BlockPos pos = ctx.getClickedPos();
        Level level = ctx.getLevel();
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof CampfireBlock
                || state.getBlock() instanceof AbstractFurnaceBlock))
            return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(ctx.getPlayer() instanceof ServerPlayer p) || p.isSpectator() || !p.mayBuild() || !readable(p, pos))
            return InteractionResult.FAIL;
        if (!state.getValue(BlockStateProperties.LIT)
                || smothered(level, pos)) return report(p, false, "fire");
        Map<BlockPos, Long> entries = SMOTHERED.computeIfAbsent(level, k -> new HashMap<>());
        entries.values().removeIf(end -> end <= level.getGameTime());
        entries.put(pos.immutable(), level.getGameTime() + 200);
        return report(p, true, "smother");
    }

    @Override
    public @NonNull InteractionResult use(@NonNull Level level, @NonNull Player user, @NonNull InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || user.isShiftKeyDown()) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(user instanceof ServerPlayer p) || p.isSpectator() || !p.isAlive()) return InteractionResult.FAIL;
        ItemStack other = p.getOffhandItem();
        if (this.kind == Kind.EMBER_FEATHER) return report(p, false, "fire");
        if (this.kind == Kind.CLEAR_ASH) {
            ItemCooldowns cooldown = p.getCooldowns();
            if (!BuiltInRegistries.ITEM.getKey(other.getItem()).toString().equals("cofire:shadeglass")
                    || !cooldown.isOnCooldown(other)) return report(p, false, "mirror");
            cooldown.removeCooldown(cooldown.getCooldownGroup(other));
            return report(p, true, "wipe");
        }
        if (this.kind == Kind.MOON_SILT) {
            if (!(other.getItem() instanceof SoundingPole) || other.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                    .copyTag().getLongOr(SILT, 0) > level.getGameTime()) return report(p, false, "pole");
            CustomData.update(DataComponents.CUSTOM_DATA, other, t -> t.putLong(SILT, level.getGameTime() + 200));
            return report(p, true, "coat");
        }
        if (this.kind == Kind.TIDE_MARROW) {
            BlockHitResult hit = getPlayerPOVHitResult(level, p, ClipContext.Fluid.NONE);
            BlockPos at = hit.getBlockPos();
            if (hit.getType() != HitResult.Type.BLOCK || !readable(p, at)) return report(p, false, "print");
            Vec3 point = MudTrace.freshPrint(p.level(), at);
            if (point == null) return report(p, false, "print");
            int pressure = MudTrace.pressure(p.level(), at);
            Reading old = SAMPLES.get(p);
            if (old == null || old.key != level.dimension() || old.pos.equals(at) || level.getGameTime() - old.time >= 200
                    || !readable(p, old.pos) || old.point != MudTrace.freshPrint(p.level(), old.pos)) {
                SAMPLES.put(p, new Reading(level.dimension(), at, point, level.getGameTime(), pressure));
                return report(p, false, "first");
            }
            SAMPLES.remove(p);
            return report(p, true, pressure == old.pressure ? "equal" : pressure > old.pressure ? "heavy" : "light",
                    Math.abs(pressure - old.pressure));
        }
        if (this.kind == Kind.BEE_WAX) {
            long expiry = other.getOrDefault(CofireDataComponents.EXPIRY.get(), 0L);
            if (other.getCount() != 1 || !other.is(CofireItems.SPRIG.get()) || expiry <= level.getGameTime()
                    || expiry > Long.MAX_VALUE - 12000 || other.has(CofireDataComponents.PRESERVED.get()))
                return report(p, false, "herb");
            other.set(CofireDataComponents.PRESERVED.get(), true);
            other.set(CofireDataComponents.EXPIRY.get(), expiry + 12000);
            return report(p, true, "wax");
        }
        if (this.kind == Kind.SALT_HEART) {
            if (PaperStock.lookup(level.registryAccess(), other).isEmpty()
                    || other.getOrDefault(CofireDataComponents.DILUTION.get(), 0) <= 0
                    || other.has(CofireDataComponents.INK_STATE.get()) || other.has(CofireDataComponents.INK.get()))
                return report(p, false, "paper");
            other.set(CofireDataComponents.DILUTION.get(), 0);
            return report(p, true, "dry");
        }
        if (this.kind == Kind.MIRROR_RAIN) {
            for (int i = 1; i <= 4; i++) {
                BlockPos at = p.blockPosition().above(i);
                if (!readable(p, at)) break;
                BlockState s = level.getBlockState(at);
                if (s.is(Blocks.CRACKED_STONE_BRICKS) || s.is(Blocks.CRACKED_DEEPSLATE_BRICKS)
                        || s.is(Blocks.CRACKED_DEEPSLATE_TILES) || s.is(Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS)) {
                    mark(p, at.below());
                    return report(p, true, "crack", i);
                }
                if (s.isSolidRender()) break;
            }
            return report(p, false, "solid");
        }
        BlockHitResult hit = getPlayerPOVHitResult(level, p, ClipContext.Fluid.ANY);
        BlockPos at = hit.getBlockPos();
        if (hit.getType() != HitResult.Type.BLOCK || !readable(p, at) || !level.getFluidState(at).is(FluidTags.WATER))
            return report(p, false, "water");
        if (this.kind == Kind.WELL_ECHO) {
            if (!level.getEntitiesOfClass(FallingBlockEntity.class, new AABB(at).inflate(2, 6, 2)).isEmpty())
                return report(p, false, "noise");
            int depth = 1;
            while (depth < 6 && readable(p, at.below(depth)) && level.getFluidState(at.below(depth)).is(FluidTags.WATER))
                depth++;
            return report(p, true, depth == 6 ? "deep" : "depth", depth);
        }
        Vec3 flow = level.getFluidState(at).getFlow(level, at);
        for (int distance = 1; distance <= 6; distance++) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos next = at.relative(side, distance);
                if (!readable(p, next)) continue;
                FluidState fluid = level.getFluidState(next);
                if (!fluid.is(FluidTags.WATER)) continue;
                if (this.kind == Kind.RIVER_GLASS) {
                    Vec3 adjacent = fluid.getFlow(level, next);
                    if (flow.horizontalDistanceSqr() < .01 || adjacent.horizontalDistanceSqr() < .01
                            || flow.normalize().dot(adjacent.normalize()) > .9) continue;
                    mark(p, next);
                    return report(p, true, "seam");
                }
                if (readable(p, next.below()) && level.getBlockState(next.below()).isSolidRender()) {
                    mark(p, next);
                    return report(p, true, "reef", distance);
                }
            }
            if (this.kind == Kind.RIVER_GLASS) break;
        }
        return report(p, false, this.kind == Kind.RIVER_GLASS ? "still" : "clear");
    }
}
