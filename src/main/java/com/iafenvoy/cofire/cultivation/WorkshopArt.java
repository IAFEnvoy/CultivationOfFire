package com.iafenvoy.cofire.cultivation;

import com.iafenvoy.cofire.block.LotusFurnace;
import com.iafenvoy.cofire.world.WorldAccess;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import com.iafenvoy.saturn.data.action.EntityAction;
import com.iafenvoy.saturn.data.condition.EntityCondition;
import com.iafenvoy.saturn.data.context.action.EntityActionContext;
import com.iafenvoy.saturn.data.context.condition.EntityConditionContext;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jspecify.annotations.NonNull;

public interface WorkshopArt {
    boolean applyArt(ServerPlayer p, int move, boolean execute);

    private static boolean apply(ServerPlayer p, int move, boolean execute) {
        if (!p.isAlive() || !p.mayBuild() || p.isSpectator()) return false;
        if (move >= 18) return InnerArt.apply(p, move, execute);
        if (move >= 15) return HealingArt.apply(p, move, execute);
        if (move >= 9) return MartialArt.apply(p, move, execute);
        HitResult hit = p.pick(3, 1, false);
        if (!(hit instanceof BlockHitResult block) || hit.getType() != HitResult.Type.BLOCK) return false;
        if (move >= 6) return ScriptArt.apply(p, block, move, execute);
        BlockPos at = block.getBlockPos();
        BlockState state = p.level().getBlockState(at);
        if (state.getBlock() instanceof LotusFurnace furnace)
            return furnace.art(p, at, state, move, execute);
        return WorldAccess.allows(p.level(), p, at, FormationProtection.Action.INTERACT) && p.level().getBlockEntity(at) instanceof WorkshopArt job
                && job.applyArt(p, move, execute);
    }

    record Ready(int move) implements EntityCondition {
        public static final MapCodec<Ready> CODEC = Codec.intRange(0, 23).fieldOf("move").xmap(Ready::new, Ready::move);

        @Override
        public @NonNull MapCodec<Ready> codec() {
            return CODEC;
        }

        @Override
        public boolean test(EntityConditionContext ctx) {
            return ctx.entity().level().isClientSide() || ctx.entity() instanceof ServerPlayer p && apply(p, this.move, false);
        }
    }

    record Cast(int move) implements EntityAction {
        public static final MapCodec<Cast> CODEC = Codec.intRange(0, 23).fieldOf("move").xmap(Cast::new, Cast::move);

        @Override
        public @NonNull MapCodec<Cast> codec() {
            return CODEC;
        }

        @Override
        public void execute(EntityActionContext ctx) {
            if (ctx.entity() instanceof ServerPlayer p) apply(p, this.move, true);
        }
    }
}
