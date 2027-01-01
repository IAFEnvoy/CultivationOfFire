package com.iafenvoy.cofire.item;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.NonNull;

public final class CoolingDew extends Item {
    public CoolingDew(Properties properties) {
        super(properties);
    }

    @Override
    public @NonNull InteractionResult use(@NonNull Level level, @NonNull Player player, @NonNull InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || player.isShiftKeyDown()) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer p) || !p.isAlive() || p.isSpectator()) return InteractionResult.FAIL;
        if (!p.isOnFire() || p.isInLava() || p.getRemainingFireTicks() > 100) {
            p.sendSystemMessage(Component.translatable("cofire.wrap.mild"), true);
            return InteractionResult.FAIL;
        }
        p.clearFire();
        p.getMainHandItem().consume(1, p);
        p.sendSystemMessage(Component.translatable("cofire.wrap.cooled"), true);
        return InteractionResult.SUCCESS;
    }
}
