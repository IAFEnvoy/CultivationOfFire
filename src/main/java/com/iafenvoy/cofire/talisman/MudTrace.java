package com.iafenvoy.cofire.talisman;

import com.iafenvoy.mxt.data.talisman.TalismanType;
import com.iafenvoy.mxt.data.talisman.TalismanUse;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.*;

/**
 * Keep one anonymous footprint per cell. A cast freezes the trail, never tracking its maker.
 */
public record MudTrace(int radius) implements TalismanType {
    private record Print(Vec3 point, long time, EntityType<?> species, int pressure) {
    }

    private record View(ServerLevel level, long until, List<Print> prints) {
    }

    private static final Map<ServerLevel, LinkedHashMap<BlockPos, Print>> TRAILS = new WeakHashMap<>();
    private static final Map<LivingEntity, Vec3> LAST = new WeakHashMap<>();
    private static final Map<UUID, View> VIEWS = new HashMap<>();
    private static final DustParticleOptions DUST = new DustParticleOptions(0x76e5cc, .65F);
    public static final MapCodec<MudTrace> CODEC = Codec.intRange(1, 12).fieldOf("radius")
            .xmap(MudTrace::new, MudTrace::radius);

    @Override
    public MapCodec<MudTrace> codec() {
        return CODEC;
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        LAST.clear();
        VIEWS.clear();
        TRAILS.clear();
    }

    private static boolean wet(ServerLevel level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) return false;
        BlockState state = level.getBlockState(pos);
        return state.is(Blocks.MUD) || state.is(Blocks.FARMLAND) && state.getValue(BlockStateProperties.MOISTURE) > 0
                || state.is(BlockTags.DIRT) && level.isRainingAt(pos.above());
    }

    public static void step(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity e) || !(e.level() instanceof ServerLevel level)
                || !e.isAlive() || e.isSpectator()) return;
        // Server players can already have xo/zo reset to the latest movement packet.
        Vec3 last = LAST.put(e, e.position());
        if (last == null || e.isPassenger() || !e.onGround()) return;
        double dx = last.x - e.getX(), dz = last.z - e.getZ();
        double distance = dx * dx + dz * dz;
        if (distance < 1e-8 || distance > 4) return;
        BlockPos pos = BlockPos.containing(e.getX(), e.getY() - .01, e.getZ());
        if (!wet(level, pos)) return;
        LinkedHashMap<BlockPos, Print> trail = TRAILS.computeIfAbsent(level, ignored -> new LinkedHashMap<>());
        trail.remove(pos);
        trail.put(pos, new Print(e.position().add(0, .08, 0), level.getGameTime(), e instanceof Mob ? e.getType() : null,
                Math.max(1, Math.round(10 * e.getBbWidth() * e.getBbHeight() * (e.isSprinting() ? 1.5f : e.isShiftKeyDown() ? .7f : 1f)))));
        if (trail.size() > 4096) trail.pollFirstEntry();
    }

    public static int pressure(ServerLevel level, BlockPos at) {
        return freshPrint(level, at) == null ? 0 : TRAILS.get(level).get(at).pressure;
    }

    public static Vec3 freshPrint(ServerLevel level, BlockPos at) {
        LinkedHashMap<BlockPos, Print> trail = TRAILS.get(level);
        Print sample = trail == null ? null : trail.get(at);
        return sample != null && level.getGameTime() - sample.time < 200 && !level.isRainingAt(at.above())
                && wet(level, at) ? sample.point : null;
    }

    public static boolean compare(ServerPlayer player, BlockPos at) {
        ServerLevel level = player.level();
        LinkedHashMap<BlockPos, Print> trail = TRAILS.get(level);
        Print sample = trail == null ? null : trail.get(at);
        long now = level.getGameTime();
        if (sample == null || sample.species == null || now - sample.time >= 200 || !wet(level, at)) {
            player.sendSystemMessage(Component.translatable("cofire.trace.missing"), true);
            return false;
        }
        List<Print> matches = trail.reversed().entrySet().stream()
                .filter(e -> e.getValue().species == sample.species && now - e.getValue().time < 200
                        && !at.equals(e.getKey()) && at.distSqr(e.getKey()) <= 64 && wet(level, e.getKey()))
                .limit(63).map(Map.Entry::getValue).toList();
        if (matches.isEmpty()) {
            player.sendSystemMessage(Component.translatable("cofire.trace.single"), true);
            return false;
        }
        ArrayList<Print> snapshot = new ArrayList<>(matches);
        snapshot.add(sample);
        VIEWS.put(player.getUUID(), new View(level, now + 60, List.copyOf(snapshot)));
        player.sendSystemMessage(Component.translatable("cofire.trace.match",
                sample.species.getDescription(), snapshot.size()), true);
        return true;
    }

    private List<Print> nearby(ServerPlayer player) {
        ServerLevel level = player.level();
        LinkedHashMap<BlockPos, Print> trail = TRAILS.get(level);
        if (trail == null) return List.of();
        return trail.reversed().entrySet().stream()
                .filter(e -> level.getGameTime() - e.getValue().time < 200
                        && player.position().distanceToSqr(e.getValue().point) <= this.radius * this.radius
                        && wet(level, e.getKey()))
                .limit(64).map(Map.Entry::getValue).toList();
    }

    @Override
    public Plan plan(TalismanUse use) {
        if (!(use.user() instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator())
            return Plan.impossible();
        if (!this.nearby(player).isEmpty()) return Plan.of(List.of(player));
        player.sendSystemMessage(Component.translatable("talisman.cofire.trace.empty"), true);
        return Plan.impossible();
    }

    @Override
    public void apply(TalismanUse use, Plan plan) {
        if (!plan.runnable() || !(use.user() instanceof ServerPlayer player)) return;
        ServerLevel level = player.level();
        VIEWS.put(player.getUUID(), new View(level, level.getGameTime() + 60, this.nearby(player)));
    }

    public static void tick(ServerTickEvent.Post event) {
        TRAILS.forEach((level, trail) -> {
            while (!trail.isEmpty() && level.getGameTime() - trail.firstEntry().getValue().time >= 200)
                trail.pollFirstEntry();
        });
        VIEWS.entrySet().removeIf(entry -> {
            View view = entry.getValue();
            ServerPlayer player = event.getServer().getPlayerList().getPlayer(entry.getKey());
            long left = view.until - view.level.getGameTime();
            if (left <= 0 || player == null || player.level() != view.level || !player.isAlive()) return true;
            if (left % 5 == 0) for (Print print : view.prints) {
                Vec3 p = print.point;
                if (view.level.hasChunkAt(BlockPos.containing(p)))
                    view.level.sendParticles(player, DUST, false, false, p.x, p.y, p.z, 3, .08, .01, .08, 0);
            }
            return false;
        });
    }
}

