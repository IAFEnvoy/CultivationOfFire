package com.iafenvoy.cofire.item;

import com.iafenvoy.cofire.registry.CofireItems;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;

final class WeaponRepair {
    private WeaponRepair() {
    }

    static InteractionResult mend(ServerPlayer user) {
        ItemStack blade = user.getMainHandItem();
        ItemStack iron = user.getOffhandItem();
        if (!blade.isDamaged() || !iron.is(CofireItems.IRON.get())) {
            user.sendSystemMessage(Component.translatable("cofire.weapon.repair"), true);
            return InteractionResult.FAIL;
        }
        int restored = Math.min(4, blade.getDamageValue());
        blade.setDamageValue(blade.getDamageValue() - restored);
        iron.consume(1, user);
        user.sendSystemMessage(Component.translatable("cofire.weapon.mended", restored), true);
        return InteractionResult.SUCCESS;
    }
}
