package com.iafenvoy.cofire.talisman;

import com.iafenvoy.mxt.data.talisman.TalismanType;
import com.iafenvoy.mxt.data.talisman.TalismanUse;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.List;

public record Drizzle(int reduction) implements TalismanType {
    public static final MapCodec<Drizzle> CODEC = Codec.intRange(1, 1999).fieldOf("reduction").xmap(Drizzle::new, Drizzle::reduction);

    @Override
    public MapCodec<Drizzle> codec() {
        return CODEC;
    }

    private boolean cool(TalismanUse use, boolean commit) {
        if (!(use.user() instanceof ServerPlayer player) || player.isSpectator() || !player.mayBuild()) return false;
        HitResult hit = player.pick(player.blockInteractionRange(), 1, false);
        return hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK &&
                player.level().mayInteract(player, block.getBlockPos()) &&
                RainLamp.cool(player, block.getBlockPos(), this.reduction, commit);
    }

    @Override
    public Plan plan(TalismanUse use) {
        return this.cool(use, false) ? Plan.of(List.of(use.user())) : Plan.impossible();
    }

    @Override
    public void apply(TalismanUse use, Plan plan) {
        if (plan.runnable()) this.cool(use, true);
    }
}
