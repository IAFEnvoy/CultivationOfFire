package com.iafenvoy.cofire.talisman;

import com.iafenvoy.cofire.registry.CofireControlEffects;
import com.iafenvoy.cofire.registry.tag.CofireBlockTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.Optional;

public final class TideSurvey extends MobEffect {

    private static boolean water(BlockState state) {
        return (state.is(Blocks.WATER) || state.is(CofireBlockTags.SURVEY_PLANTS)) && state.getFluidState().is(Fluids.WATER);
    }

    public record Finding(BlockPos position, int depth) {
    }

    public TideSurvey() {
        super(MobEffectCategory.BENEFICIAL, 0x4DB6C4);
    }

    public static void scan(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !p.hasEffect(CofireControlEffects.TIDE_SURVEY) || p.tickCount % 10 != 0)
            return;
        find(p).ifPresent(f -> {
            BlockPos at = f.position();
            int distance = (int) Math.round(Math.hypot(p.getBlockX() - at.getX(), p.getBlockZ() - at.getZ()));
            p.sendSystemMessage(Component.translatable(f.depth() == 16 ? "cofire.tide.deep" : "cofire.tide.depth", distance, f.depth()), true);
            p.level().sendParticles(p, ParticleTypes.SPLASH, false, false, at.getX() + .5, at.getY() + 1.05, at.getZ() + .5, 6, .18, .05, .18, .02);
        });
    }

    public static Optional<Finding> find(ServerPlayer p) {
        ServerLevel level = p.level();
        Vec3 look = Vec3.directionFromRotation(0, p.getYRot());
        int best = 2;
        BlockPos found = null;
        for (int i = 1; i <= 5; i++) {
            BlockPos base = p.blockPosition().offset((int) Math.round(look.x * i), 0, (int) Math.round(look.z * i));
            if (base.distSqr(p.blockPosition()) > 25 || !level.hasChunkAt(base)) break;
            BlockState face = level.getBlockState(base);
            if (face.isAir()) base = base.below();
            else if (!water(face)) break;
            int depth = 0;
            while (depth < 16 && water(level.getBlockState(base.below(depth)))) depth++;
            // Silt obscures this column only. Never search past the 16-block sounding limit.
            if (depth > best && !level.getBlockState(base.below(depth)).is(CofireBlockTags.TURBID_BED)) {
                best = depth;
                found = base;
            }
        }
        return found == null ? Optional.empty() : Optional.of(new Finding(found, best));
    }
}

