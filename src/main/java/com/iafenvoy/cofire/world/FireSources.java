package com.iafenvoy.cofire.world;

import com.iafenvoy.cofire.registry.CofireAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.HashMap;
import java.util.Map;
import java.util.OptionalLong;

/**
 * Stored on the source chunk, independently of the removable lamp.
 */
public final class FireSources {

    public static boolean available(ServerLevel level, BlockPos source) {
        return remaining(level, source).orElse(-1) == 0;
    }

    /**
     * Empty for unloaded chunks. Querying a source never loads its chunk.
     */
    public static OptionalLong remaining(ServerLevel level, BlockPos source) {
        if (!level.hasChunkAt(source)) return OptionalLong.empty();
        long until = level.getChunkAt(source).getData(CofireAttachments.FIRE_SOURCES.get()).getOrDefault(Long.toString(source.asLong()), 0L);
        return OptionalLong.of(Math.max(0, until - level.getGameTime()));
    }

    public static void spend(ServerLevel level, BlockPos source) {
        trySpend(level, source);
    }

    /**
     * Commit on the server thread. Repeated claims must not extend the original deadline.
     */
    public static boolean trySpend(ServerLevel level, BlockPos source) {
        if (!available(level, source)) return false;
        LevelChunk chunk = level.getChunkAt(source);
        long now = level.getGameTime();
        HashMap<String, Long> updated = new HashMap<>(chunk.getData(CofireAttachments.FIRE_SOURCES.get()));
        updated.values().removeIf(t -> t <= now);
        updated.put(Long.toString(source.asLong()), now + 72000);
        chunk.setData(CofireAttachments.FIRE_SOURCES.get(), Map.copyOf(updated));
        chunk.markUnsaved();
        return true;
    }
}
