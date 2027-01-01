package com.iafenvoy.cofire.item;

import com.iafenvoy.cofire.world.WorldAccess;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import org.jspecify.annotations.NonNull;

public final class WindBag extends Item {
    public WindBag(Properties properties) {
        super(properties);
    }

    // Pick the longest clear inlet. Rotate tie priority every quarter day.
    public static Direction inlet(ServerLevel level, BlockPos origin) {
        return inlet(level, origin, level.getGameTime());
    }

    static Direction inlet(ServerLevel level, BlockPos origin, long time) {
        int best = 0;
        Direction from = null;
        Direction side = Direction.NORTH;
        for (int i = 0; i < (time / 6000) % 4; i++) side = side.getClockWise();
        for (int i = 0; i < 4; i++, side = side.getClockWise()) {
            for (int n = 1; n <= 4; n++) {
                BlockPos at = origin.relative(side, n);
                if (!level.hasChunkAt(at) || !level.getWorldBorder().isWithinBounds(at)
                        || !level.isEmptyBlock(at)) break;
                if (n > best) {
                    best = n;
                    from = side;
                }
            }
        }
        return from;
    }

    @Override
    public @NonNull InteractionResult useOn(UseOnContext ctx) {
        if (ctx.getLevel().isClientSide()) return InteractionResult.SUCCESS;
        if (!(ctx.getPlayer() instanceof ServerPlayer p) || !p.isAlive() || p.isSpectator()
                || ctx.getItemInHand().isEmpty()) return InteractionResult.FAIL;
        ServerLevel level = p.level();
        BlockPos pos = ctx.getClickedPos();
        BlockPos origin = pos.above();
        if (!level.hasChunkAt(pos) || !p.isWithinBlockInteractionRange(pos, 0) || !WorldAccess.allows(level, p, pos, FormationProtection.Action.ITEM_USE))
            return InteractionResult.FAIL;
        if (!level.isInWorldBounds(origin) || !level.isEmptyBlock(origin)) {
            p.sendSystemMessage(Component.translatable("cofire.wind.space"), true);
            return InteractionResult.FAIL;
        }
        Direction side = inlet(level, origin);
        boolean screen = PaperItem.screened(level, pos);
        boolean rain = level.isRainingAt(origin) && !TravelParty.underCape(p) && !TravelParty.sheltered(p, pos);
        p.sendSystemMessage(Component.translatable("cofire.wind.read",
                Component.translatable("cofire.wind." + (side == null ? "calm" : side.getName())),
                Component.translatable(screen ? "cofire.wind.screen" : "cofire.wind.open"), rain && !screen ? 1 : 0), true);
        if (side != null) {
            WindSail.record(p, origin);
            for (int i = 0; i < 6; i++) {
                double d = 1 - i * .18;
                level.sendParticles(ParticleTypes.CLOUD, origin.getX() + .5 + d * side.getStepX(), origin.getY() + .25,
                        origin.getZ() + .5 + d * side.getStepZ(), 0, -.08 * side.getStepX(), .01, -.08 * side.getStepZ(), 1);
            }
        }
        ctx.getItemInHand().consume(1, p);
        return InteractionResult.SUCCESS;
    }
}
