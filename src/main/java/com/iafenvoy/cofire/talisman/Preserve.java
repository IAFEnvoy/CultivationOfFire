package com.iafenvoy.cofire.talisman;

import com.iafenvoy.cofire.registry.CofireDataComponents;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.mxt.data.talisman.TalismanType;
import com.iafenvoy.mxt.data.talisman.TalismanUse;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.List;

public record Preserve(int duration) implements TalismanType {
    public static final MapCodec<Preserve> CODEC = Codec.intRange(1, 240000).fieldOf("duration").xmap(Preserve::new, Preserve::duration);

    @Override
    public MapCodec<Preserve> codec() {
        return CODEC;
    }

    private ChestBlockEntity chest(TalismanUse use) {
        if (!(use.user() instanceof ServerPlayer player) || player.isSpectator() || !player.mayBuild()) return null;
        HitResult hit = player.pick(player.blockInteractionRange(), 1, false);
        if (!(hit instanceof BlockHitResult block) || hit.getType() != HitResult.Type.BLOCK) return null;
        BlockPos pos = block.getBlockPos();
        if (!player.level().mayInteract(player, pos) || !(player.level().getBlockEntity(pos) instanceof ChestBlockEntity chest)
                || !chest.canOpen(player) || chest.getLootTable() != null) return null;
        return chest;
    }

    private boolean process(TalismanUse use, boolean commit) {
        ChestBlockEntity chest = this.chest(use);
        if (chest == null) return false;
        boolean found = false;
        long time = use.user().level().getGameTime();
        for (int i = 0; i < chest.getContainerSize(); i++) {
            ItemStack herb = chest.getItem(i);
            if (!herb.is(CofireItems.SPRIG.get()) || herb.has(CofireDataComponents.PRESERVED.get())) continue;
            long expiry = herb.getOrDefault(CofireDataComponents.EXPIRY.get(), 0L);
            if (expiry <= time || expiry > Long.MAX_VALUE - this.duration) continue;
            found = true;
            if (commit) {
                herb.set(CofireDataComponents.EXPIRY.get(), expiry + this.duration);
                herb.set(CofireDataComponents.PRESERVED.get(), true);
            }
        }
        if (commit && found) chest.setChanged();
        return found;
    }

    @Override
    public Plan plan(TalismanUse use) {
        return this.process(use, false) ? Plan.of(List.of(use.user())) : Plan.impossible();
    }

    @Override
    public void apply(TalismanUse use, Plan plan) {
        if (plan.runnable()) this.process(use, true);
    }
}
