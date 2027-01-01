package com.iafenvoy.cofire.registry;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class CofireRationSources {
    private CofireRationSources() {
    }

    @FunctionalInterface
    public interface Rations {
        Optional<Container> authorisedStore(ServerPlayer player, UUID shift, int meal);
    }

    private static final Map<Identifier, Rations> STORES = new ConcurrentHashMap<>();

    public static AutoCloseable register(Identifier id, Rations source) {
        if (STORES.putIfAbsent(id, source) != null) throw new IllegalArgumentException("Duplicate ration source " + id);
        return () -> STORES.remove(id, source);
    }

    public static Rations get(Identifier id) {
        return STORES.get(id);
    }
}
