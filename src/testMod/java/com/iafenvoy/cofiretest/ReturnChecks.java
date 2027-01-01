package com.iafenvoy.cofiretest;

import com.iafenvoy.cofire.formation.BladeArray;
import com.mojang.serialization.Codec;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class ReturnChecks {
    public static void roundTrip(ServerPlayer player, Runnable claim) {
        ServerLevel level = player.level().getServer().overworld();
        @SuppressWarnings("unchecked")
        AttachmentType<Map<UUID, Integer>> key = (AttachmentType<Map<UUID, Integer>>) NeoForgeRegistries.ATTACHMENT_TYPES
                .getValue(Identifier.parse("cofire:blade_returns"));
        Map<UUID, Integer> original = level.getData(key);
        HashMap<UUID, Integer> data = new HashMap<>(original);
        UUID other = UUID.randomUUID();
        data.put(other, 3);
        Codec<Map<UUID, Integer>> codec = BladeArray.RETURN_CODEC.codec();
        Tag encoded = codec.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        Map<UUID, Integer> restored = codec.parse(NbtOps.INSTANCE, encoded).getOrThrow();
        if (!restored.equals(data) || restored.getOrDefault(player.getUUID(), 0) != 2)
            throw new AssertionError("plate ledger restore");
        level.setData(key, restored);
        try {
            claim.run();
            Map<UUID, Integer> left = level.getData(key);
            if (left.containsKey(player.getUUID()) || left.getOrDefault(other, 0) != 3)
                throw new AssertionError("plate ledger identity");
        } finally {
            HashMap<UUID, Integer> clean = new HashMap<>(original);
            clean.remove(player.getUUID());
            level.setData(key, Map.copyOf(clean));
        }
    }
}
