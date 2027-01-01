package com.iafenvoy.cofire.item;

import com.iafenvoy.cofire.world.WorldAccess;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jspecify.annotations.NonNull;

public final class SoilPaste extends Item {
    public SoilPaste(Properties properties) {
        super(properties);
    }

    private static boolean treat(ServerPlayer p, BlockPos pos) {
        ServerLevel level = p.level();
        if (!level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)
                || !p.isWithinBlockInteractionRange(pos, 0)) return false;
        BlockState state = level.getBlockState(pos);
        boolean field = state.is(Blocks.FARMLAND);
        if (field) {
            if (state.getValue(BlockStateProperties.MOISTURE) == 7) return false;
        } else if (!(state.is(Blocks.DIRT) || state.is(Blocks.COARSE_DIRT)) || !level.isEmptyBlock(pos.above()))
            return false;
        if (!WorldAccess.allows(level, p, pos, FormationProtection.Action.INTERACT, FormationProtection.Action.ITEM_USE,
                FormationProtection.Action.BREAK, FormationProtection.Action.PLACE)) return false;
        BlockState wet = Blocks.FARMLAND.defaultBlockState().setValue(BlockStateProperties.MOISTURE, 7);
        if (!wet.canSurvive(level, pos) || !level.setBlockAndUpdate(pos, wet)) return false;
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + .5, pos.getY() + 1, pos.getZ() + .5, 3, .22, .04, .22, 0);
        return true;
    }

    @Override
    public @NonNull InteractionResult useOn(UseOnContext ctx) {
        if (ctx.getClickedFace() != Direction.UP) return InteractionResult.PASS;
        if (ctx.getLevel().isClientSide()) return InteractionResult.SUCCESS;
        if (!(ctx.getPlayer() instanceof ServerPlayer p) || !p.isAlive() || !p.mayBuild() || p.isSpectator()
                || ctx.getItemInHand().isEmpty()) return InteractionResult.FAIL;
        BlockPos center = ctx.getClickedPos();
        if (!treat(p, center)) {
            p.sendSystemMessage(Component.translatable("cofire.paste.site"), true);
            return InteractionResult.FAIL;
        }
        int count = 1;
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++)
                if ((dx != 0 || dz != 0) && treat(p, center.offset(dx, 0, dz))) count++;
        ctx.getItemInHand().consume(1, p);
        p.level().playSound(null, center, SoundEvents.HOE_TILL, SoundSource.BLOCKS, 1, 1);
        p.sendSystemMessage(Component.translatable("cofire.paste.done", count), true);
        return InteractionResult.SUCCESS;
    }
}
