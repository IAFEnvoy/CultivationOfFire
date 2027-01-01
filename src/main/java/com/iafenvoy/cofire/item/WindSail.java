package com.iafenvoy.cofire.item;

import com.iafenvoy.cofire.cultivation.RealmAccess;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.cofire.world.WorldAccess;
import com.iafenvoy.mxt.data.cultivation.RealmStage;
import com.iafenvoy.mxt.registry.MxtResourceKeys;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NonNull;

public final class WindSail extends Item {
    private static final String DIM = "cofire:wind_dimension", POS = "cofire:wind_inlet";

    public WindSail(Properties props) {
        super(props);
    }

    static BlockPos destination(ServerPlayer p) {
        CompoundTag data = p.getPersistentData();
        return p.level().dimension().identifier().toString().equals(data.getStringOr(DIM, "")) && data.contains(POS)
                ? BlockPos.of(data.getLongOr(POS, 0)) : null;
    }

    static boolean room(ServerPlayer p, BlockPos end) {
        ServerLevel l = p.level();
        for (BlockPos cell : new BlockPos[]{end.below(), end, end.above()})
            if (!l.isInWorldBounds(cell) || !l.hasChunkAt(cell) || !l.getWorldBorder().isWithinBounds(cell)
                    || !WorldAccess.allows(l, p, cell, FormationProtection.Action.ITEM_USE)) return false;
        AABB box = p.getBoundingBox().move(Vec3.atBottomCenterOf(end).subtract(p.position()));
        return l.isEmptyBlock(end) && l.isEmptyBlock(end.above()) && l.getBlockState(end.below()).isFaceSturdy(l, end.below(), Direction.UP)
                && l.noCollision(p, box) && l.getEntities(p, box, e -> e.isAlive() && !e.isSpectator()).isEmpty();
    }

    static void record(ServerPlayer player, BlockPos inlet) {
        CompoundTag data = player.getPersistentData();
        data.putString(DIM, player.level().dimension().identifier().toString());
        data.putLong(POS, inlet.asLong());
    }

    private static InteractionResult hint(ServerPlayer p, String key) {
        p.sendSystemMessage(Component.translatable("cofire.sail." + key), true);
        return InteractionResult.SUCCESS;
    }

    @Override
    public @NonNull InteractionResult use(@NonNull Level level, @NonNull Player user, @NonNull InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(user instanceof ServerPlayer p) || p.isSpectator() || !p.isAlive()) return InteractionResult.FAIL;
        ItemStack sail = p.getMainHandItem();
        ItemStack thread = p.getOffhandItem();
        if (p.isShiftKeyDown() && thread.is(CofireItems.ROUGH_12.get())) {
            if (!sail.isDamaged()) return hint(p, "intact");
            sail.setDamageValue(Math.max(0, sail.getDamageValue() - 6));
            thread.consume(1, p);
            return hint(p, "mend");
        }
        Holder.Reference<RealmStage> rank = p.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE).get(Identifier.parse("cofire:dongxu")).orElseThrow();
        if (!RealmAccess.atLeast(p, rank)) return hint(p, "realm");
        if (sail.getDamageValue() >= sail.getMaxDamage()) return hint(p, "worn");
        CompoundTag data = p.getPersistentData();
        if (!level.dimension().identifier().toString().equals(data.getStringOr(DIM, "")) || !data.contains(POS))
            return hint(p, "survey");
        BlockPos end = BlockPos.of(data.getLongOr(POS, 0));
        BlockPos start = p.blockPosition();
        BlockPos delta = end.subtract(start);
        int distance = start.distManhattan(end);
        if (distance < 1 || distance > 32 || delta.getY() != 0 || (delta.getX() != 0 && delta.getZ() != 0))
            return hint(p, "range");
        ServerLevel world = p.level();
        Direction wind = WindBag.inlet(world, start);
        if (wind == null || !start.relative(wind, distance).equals(end)) return hint(p, "range");
        if (p.isPassenger() || p.isSleeping() || p.isFallFlying() || p.isSwimming()) return hint(p, "blocked");
        for (int n = 0; n <= distance; n++) {
            BlockPos at = start.relative(wind, n);
            for (BlockPos cell : new BlockPos[]{at, at.above()}) {
                if (!world.isInWorldBounds(cell) || !world.hasChunkAt(cell) || !world.getWorldBorder().isWithinBounds(cell)
                        || !world.mayInteract(p, cell) || !world.isEmptyBlock(cell)
                        || FormationProtection.prevented(world, FormationProtection.Action.ITEM_USE, cell, p.getUUID()))
                    return hint(p, "blocked");
            }
        }
        Vec3 target = Vec3.atBottomCenterOf(end);
        AABB box = p.getBoundingBox().expandTowards(target.subtract(p.position()));
        if (!world.getBlockState(end.below()).isFaceSturdy(world, end.below(), Direction.UP)
                || !world.noCollision(p, box)) return hint(p, "blocked");
        p.teleportTo(target.x, target.y, target.z);
        if (p.position().distanceToSqr(target) > .01) return hint(p, "blocked");
        sail.setDamageValue(sail.getDamageValue() + 1);
        return hint(p, "arrive");
    }
}
