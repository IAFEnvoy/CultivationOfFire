package com.iafenvoy.cofire.item;

import com.iafenvoy.cofire.talisman.MudTrace;
import com.iafenvoy.cofire.world.WorldAccess;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import org.jspecify.annotations.NonNull;

public final class TracePaste extends Item {
    public TracePaste(Properties properties) {
        super(properties);
    }

    @Override
    public @NonNull InteractionResult useOn(UseOnContext ctx) {
        if (ctx.getLevel().isClientSide()) return InteractionResult.SUCCESS;
        BlockPos at = ctx.getClickedPos();
        if (!(ctx.getPlayer() instanceof ServerPlayer p) || !p.isAlive() || p.isSpectator()
                || ctx.getItemInHand().isEmpty() || !p.isWithinBlockInteractionRange(at, 0)
                || !WorldAccess.allows(p.level(), p, at, FormationProtection.Action.ITEM_USE))
            return InteractionResult.FAIL;
        if (!MudTrace.compare(p, at)) return InteractionResult.FAIL;
        ctx.getItemInHand().consume(1, p);
        return InteractionResult.SUCCESS;
    }
}
