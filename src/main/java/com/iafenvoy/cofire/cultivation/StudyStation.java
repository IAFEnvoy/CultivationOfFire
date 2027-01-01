package com.iafenvoy.cofire.cultivation;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.UUID;

/**
 * Work sampled by the monthly ledger. No chunk loads or offline catch-up.
 */
public interface StudyStation {
    int studyBonus(UUID owner, long now);

    record Bonus(BlockPos pos, int value) {
        public double rate(double base) {
            return Math.min(15, base + this.value);
        }

        public double applied(double base) {
            return this.rate(base) - Math.min(15, base);
        }
    }

    static Bonus highest(ServerPlayer player) {
        ServerLevel level = player.level();
        BlockPos at = player.blockPosition();
        Bonus best = new Bonus(at, 0);
        for (int x = (at.getX() - 8) >> 4; x <= (at.getX() + 8) >> 4; x++)
            for (int z = (at.getZ() - 8) >> 4; z <= (at.getZ() + 8) >> 4; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (BlockEntity entity : chunk.getBlockEntities().values()) {
                    if (entity instanceof StudyStation station && !entity.isRemoved()
                            && at.distSqr(entity.getBlockPos()) <= 64) {
                        int value = station.studyBonus(player.getUUID(), level.getGameTime());
                        if (value > best.value() || value > 0 && value == best.value()
                                && entity.getBlockPos().compareTo(best.pos()) < 0)
                            best = new Bonus(entity.getBlockPos(), value);
                    }
                }
            }
        return best;
    }
}
