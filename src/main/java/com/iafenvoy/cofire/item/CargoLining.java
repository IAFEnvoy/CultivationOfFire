package com.iafenvoy.cofire.item;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractChestBoat;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.NonNull;

public final class CargoLining extends Item {
    private static final String PAD = "cofire:cargo_lining";

    public CargoLining(Properties props) {
        super(props);
    }

    @Override
    public @NonNull InteractionResult use(@NonNull Level level, @NonNull Player player, @NonNull InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer p) || p.isSpectator() || !p.isAlive() || !p.mayBuild())
            return InteractionResult.FAIL;
        String key;
        if (!(p.getVehicle() instanceof AbstractChestBoat boat) || !boat.isAlive()
                || boat.getControllingPassenger() != p || !level.mayInteract(p, boat.blockPosition())) {
            key = "board";
        } else if (boat.getPersistentData().getBooleanOr(PAD, false)) {
            key = "ready";
        } else {
            boat.getPersistentData().putBoolean(PAD, true);
            p.getMainHandItem().consume(1, p);
            key = "fit";
        }
        p.sendSystemMessage(Component.translatable("cofire.lining." + key), true);
        return InteractionResult.SUCCESS;
    }

    public static boolean cushion(ServerLevel level, AbstractChestBoat boat, DamageSource source) {
        if (!accident(source)) return false;
        CompoundTag data = boat.getPersistentData();
        if (!data.getBooleanOr(PAD, false)) return false;
        data.remove(PAD);
        feedback(level, boat);
        return true;
    }

    static boolean accident(DamageSource source) {
        return !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && (source.is(DamageTypeTags.IS_PROJECTILE) || source.is(DamageTypeTags.IS_EXPLOSION)
                || source.is(DamageTypes.FLY_INTO_WALL) || source.is(DamageTypes.FALLING_BLOCK)
                || source.is(DamageTypes.FALLING_ANVIL) || source.is(DamageTypes.FALLING_STALACTITE));
    }

    private static void feedback(ServerLevel level, AbstractChestBoat boat) {
        level.sendParticles(ParticleTypes.POOF, boat.getX(), boat.getY() + .5, boat.getZ(), 8, .4, .15, .4, .02);
        if (boat.getControllingPassenger() instanceof ServerPlayer p)
            p.sendSystemMessage(Component.translatable("cofire.lining.spent"), true);
    }
}
