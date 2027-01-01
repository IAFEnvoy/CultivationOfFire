package com.iafenvoy.cofire.block;

import com.iafenvoy.cofire.registry.CofireAttachments;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

import java.util.Optional;

/**
 * One strike per chunk. Game time keeps the window independent of sleeping and time commands.
 */
public record StormWindow(BlockPos origin, long tick) {
    public static final Codec<StormWindow> CODEC = RecordCodecBuilder.create(i -> i.group(
            BlockPos.CODEC.fieldOf("origin").forGetter(StormWindow::origin),
            Codec.LONG.fieldOf("tick").forGetter(StormWindow::tick)
    ).apply(i, StormWindow::new));

    public static void strike(EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof LightningBolt bolt) || event.loadedFromDisk()
                || !(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD
                || !level.isThundering() || bolt.getCause() != null) return;
        BlockPos pos = bolt.blockPosition();
        if (level.hasChunkAt(pos) && level.canSeeSky(pos)) record(level, pos, level.getGameTime());
    }

    public static void record(ServerLevel level, BlockPos pos, long now) {
        level.getChunkAt(pos).setData(CofireAttachments.STORM_WINDOW.get(), Optional.of(new StormWindow(pos.immutable(), now)));
    }

    public static boolean ready(Level level, BlockPos pos) {
        return nearby(level, pos, CofireAttachments.STORM_WINDOW.get(), 2400);
    }

    static boolean nearby(Level level, BlockPos pos, AttachmentType<Optional<StormWindow>> type, long duration) {
        if (!(level instanceof ServerLevel server) || level.dimension() != Level.OVERWORLD) return false;
        long now = server.getGameTime();
        for (int x = (pos.getX() - 10) >> 4; x <= ((pos.getX() + 10) >> 4); x++) {
            for (int z = (pos.getZ() - 10) >> 4; z <= ((pos.getZ() + 10) >> 4); z++) {
                LevelChunk chunk = server.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                Optional<StormWindow> last = chunk.getExistingDataOrNull(type);
                if (last == null || last.isEmpty()) continue;
                StormWindow strike = last.get();
                long age = now - strike.tick;
                if (age >= 100 && age < duration && pos.distSqr(strike.origin) <= 100) return true;
            }
        }
        return false;
    }
}
