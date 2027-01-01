package com.iafenvoy.cofire.cultivation;

import com.iafenvoy.cofire.registry.CofireAttachments;
import com.iafenvoy.cofire.registry.CofireBlocks;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

public final class PollenTrail {
    private static final int RANGE = 48;
    private static final DustParticleOptions POLLEN = new DustParticleOptions(0xffc846, .85F);

    public record Trail(BlockPos hive, BlockPos herb, long season) {
        public static final Codec<Trail> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("hive").forGetter(Trail::hive),
                BlockPos.CODEC.fieldOf("herb").forGetter(Trail::herb),
                Codec.LONG.fieldOf("season").forGetter(Trail::season)).apply(i, Trail::new));
    }

    private static boolean wild(BlockState s) {
        return s.hasProperty(CofireBlocks.CLIPPED) && !s.getValue(CofireBlocks.CLIPPED)
                && !s.getValue(BlockStateProperties.PERSISTENT) && s.getValue(BlockStateProperties.AGE_3) == 3;
    }

    private static boolean accessible(ServerPlayer p, BlockPos at) {
        return !FormationProtection.prevented(p.level(), FormationProtection.Action.INTERACT, at, p.getUUID());
    }

    // Only inspect sections whose palettes contain a wild herb. Never request a chunk load.
    public static Optional<BlockPos> nearest(ServerPlayer p, BlockPos hive) {
        ServerLevel world = p.level();
        BlockPos best = null;
        double limit = RANGE * RANGE + 1;
        for (int x = (hive.getX() - RANGE) >> 4; x <= (hive.getX() + RANGE) >> 4; x++)
            for (int z = (hive.getZ() - RANGE) >> 4; z <= (hive.getZ() + RANGE) >> 4; z++) {
                LevelChunk chunk = world.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                int min = chunk.getMinSectionY();
                int top = Math.min((hive.getY() + RANGE) >> 4, min + chunk.getHighestFilledSectionIndex());
                for (int y = Math.max(min, (hive.getY() - RANGE) >> 4); y <= top; y++) {
                    LevelChunkSection section = chunk.getSection(y - min);
                    if (section.hasOnlyAir() || !section.maybeHas(PollenTrail::wild)) continue;
                    for (int n = 0; n < 4096; n++) {
                        int dx = n & 15, dy = n >> 8, dz = (n >> 4) & 15;
                        if (!wild(section.getBlockState(dx, dy, dz))) continue;
                        BlockPos at = new BlockPos(x * 16 + dx, y * 16 + dy, z * 16 + dz);
                        double distance = hive.distSqr(at);
                        if (distance < limit && accessible(p, at)) {
                            best = at;
                            limit = distance;
                        }
                    }
                }
            }
        return Optional.ofNullable(best);
    }

    static void discover(ServerPlayer p, BlockPos hive, long season) {
        Optional<BlockPos> found = nearest(p, hive);
        if (found.isEmpty()) {
            p.sendSystemMessage(Component.translatable("cofire.hive.none"));
            return;
        }
        p.setData(CofireAttachments.POLLEN_TRAIL.get(), Optional.of(new Trail(hive.immutable(), found.get(), season)));
        show(p, hive, season);
    }

    static boolean show(ServerPlayer p, BlockPos hive, long season) {
        Optional<Trail> trail = p.getData(CofireAttachments.POLLEN_TRAIL.get()).filter(t -> t.hive.equals(hive) && t.season == season);
        if (trail.isEmpty()) return false;
        BlockPos target = trail.get().herb;
        ServerLevel level = p.level();
        if (!level.hasChunkAt(target) || !wild(level.getBlockState(target)) || !accessible(p, target)) {
            p.sendSystemMessage(Component.translatable("cofire.hive.faded"));
            return true;
        }
        Vec3 from = hive.getCenter().add(0, .6, 0);
        Vec3 to = target.getCenter().add(0, .6, 0);
        Vec3 delta = to.subtract(from);
        int steps = (int) Math.ceil(delta.length() * 1.5);
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            Vec3 point = from.add(delta.scale(t)).add(0, .6 * Math.sin(t * Math.PI), 0);
            level.sendParticles(p, POLLEN, false, false, point.x, point.y, point.z, 2, .06, .06, .06, 0);
        }
        p.sendSystemMessage(Component.translatable("cofire.hive.trail", level.getBlockState(target).getBlock().getName(),
                Math.round(delta.length()), target.getX(), target.getY(), target.getZ()));
        return true;
    }
}
