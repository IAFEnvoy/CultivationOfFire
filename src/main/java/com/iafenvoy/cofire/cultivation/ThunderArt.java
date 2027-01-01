package com.iafenvoy.cofire.cultivation;

import com.iafenvoy.cofire.talisman.Ward;
import com.iafenvoy.cofire.world.WorldAccess;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import com.iafenvoy.saturn.data.action.EntityAction;
import com.iafenvoy.saturn.data.condition.EntityCondition;
import com.iafenvoy.saturn.data.context.action.EntityActionContext;
import com.iafenvoy.saturn.data.context.condition.EntityConditionContext;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.NonNull;

import java.util.WeakHashMap;

public final class ThunderArt {
    private static final ResourceKey<DamageType> ARC = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.parse("cofire:thunder_arc"));

    private record Pole(BlockPos at, BlockState state) {
        Vec3 point() {
            return this.at.getCenter().add(0, .6, 0);
        }

        boolean intact(ServerPlayer p) {
            ServerLevel level = p.level();
            return level.hasChunkAt(this.at) && level.getBlockState(this.at) == this.state && this.state.isFaceSturdy(level, this.at, Direction.UP)
                    && this.state.getFluidState().isEmpty() && level.getFluidState(this.at.above()).isEmpty()
                    && WorldAccess.allows(level, p, this.at, FormationProtection.Action.INTERACT);
        }
    }

    private record Pair(Identifier dimension, Pole a, Pole b, long until) {
        boolean intact(ServerPlayer p) {
            if (!this.dimension.equals(p.level().dimension().identifier()) || p.level().getGameTime() >= this.until
                    || !this.a.intact(p) || !this.b.intact(p)) return false;
            Vec3 start = this.a.point();
            Vec3 end = this.b.point();
            Vec3 line = end.subtract(start);
            double t = Math.clamp(p.position().subtract(start).dot(line) / line.lengthSqr(), 0, 1);
            return p.position().distanceToSqr(start.lerp(end, t)) <= 2.25 && p.level().clip(new ClipContext(
                    start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS;
        }

        LivingEntity first(ServerPlayer p) {
            Vec3 start = this.a.point().add(0, .5, 0);
            Vec3 end = this.b.point().add(0, .5, 0);
            LivingEntity target = null;
            double best = Double.MAX_VALUE;
            for (LivingEntity mob : p.level().getEntitiesOfClass(LivingEntity.class, new AABB(start, end).inflate(.5))) {
                if (!(mob instanceof Enemy) || !mob.isAlive() || p.isAlliedTo(mob)) continue;
                AABB bounds = mob.getBoundingBox().inflate(.15);
                Vec3 hit = bounds.contains(start) ? start : bounds.clip(start, end).orElse(null);
                if (hit == null || start.distanceToSqr(hit) >= best) continue;
                best = start.distanceToSqr(hit);
                target = mob;
            }
            return target != null && WorldAccess.allows(p.level(), p, target.blockPosition(), FormationProtection.Action.ATTACK_ENTITY) ? target : null;
        }

        void draw(ServerPlayer p, boolean flash) {
            ServerLevel level = p.level();
            for (int i = 0; i <= 16; i++) {
                Vec3 at = this.a.point().lerp(this.b.point(), i / 16.0);
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + (flash ? .5 : 0), at.z,
                        flash ? 4 : i == 0 || i == 16 ? 2 : 1, .03, .05, .03, .005);
            }
        }
    }

    private record Ground(Identifier dimension, long until) {
        boolean valid(ServerPlayer p) {
            return p.level().dimension().identifier().equals(this.dimension) && p.level().getGameTime() < this.until && Ward.dryGround(p);
        }
    }

    private static final WeakHashMap<ServerPlayer, Pair> PAIRS = new WeakHashMap<>();
    private static final WeakHashMap<ServerPlayer, Ground> GROUND = new WeakHashMap<>();

    public static void protect(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getNewDamage() <= 0
                || !event.getSource().is(DamageTypes.LIGHTNING_BOLT)) return;
        Ground ground = GROUND.remove(p);
        if (ground != null && ground.valid(p)) event.setNewDamage(0);
    }

    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        Pair pair = PAIRS.get(p);
        if (pair != null) {
            if (!p.isAlive() || p.isSpectator() || !pair.intact(p)) PAIRS.remove(p);
            else if (p.tickCount % 10 == 0) pair.draw(p, false);
        }
        Ground ground = GROUND.get(p);
        if (ground != null) {
            if (!p.isAlive() || p.isSpectator() || !ground.valid(p)) GROUND.remove(p);
            else if (p.tickCount % 5 == 0)
                p.level().sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + .1, p.getZ(), 4, .32, .04, .32, .01);
        }
    }

    private static Pair prepare(ServerPlayer p, int move) {
        if (!p.isAlive() || p.isSpectator()) return null;
        Pair pair;
        if (move == 0) {
            if (!Ward.dryGround(p)) return null;
            HitResult hit = p.pick(6, 1, false);
            if (!(hit instanceof BlockHitResult block) || hit.getType() != HitResult.Type.BLOCK || block.getDirection() != Direction.UP)
                return null;
            BlockPos a = p.blockPosition().below();
            BlockPos b = block.getBlockPos();
            if (a.equals(b) || a.distSqr(b) > 36) return null;
            pair = new Pair(p.level().dimension().identifier(), new Pole(a, p.level().getBlockState(a)),
                    new Pole(b, p.level().getBlockState(b)), p.level().getGameTime() + 120);
        } else pair = PAIRS.get(p);
        if (pair == null || !pair.intact(p)) return null;
        if (move == 1 && pair.first(p) == null) return null;
        if (move == 2 && (!Ward.dryGround(p) || GROUND.containsKey(p))) return null;
        return pair;
    }

    public record Ready(int move) implements EntityCondition {
        public static final MapCodec<Ready> CODEC = Codec.intRange(0, 2).fieldOf("move").xmap(Ready::new, Ready::move);

        @Override
        public @NonNull MapCodec<Ready> codec() {
            return CODEC;
        }

        @Override
        public boolean test(EntityConditionContext ctx) {
            return ctx.entity().level().isClientSide() || ctx.entity() instanceof ServerPlayer p && prepare(p, this.move) != null;
        }
    }

    public record Cast(int move) implements EntityAction {
        public static final MapCodec<Cast> CODEC = Codec.intRange(0, 2).fieldOf("move").xmap(Cast::new, Cast::move);

        @Override
        public @NonNull MapCodec<Cast> codec() {
            return CODEC;
        }

        @Override
        public void execute(EntityActionContext ctx) {
            if (!(ctx.entity() instanceof ServerPlayer p)) return;
            Pair pair = prepare(p, this.move);
            if (pair == null) return;
            if (this.move == 0) {
                PAIRS.put(p, pair);
                pair.draw(p, false);
                return;
            }
            PAIRS.remove(p);
            if (this.move == 1) {
                LivingEntity target = pair.first(p);
                if (target != null) target.hurtServer(p.level(), p.level().damageSources().source(ARC, p), 7);
                pair.draw(p, true);
            } else GROUND.put(p, new Ground(pair.dimension, p.level().getGameTime() + 80));
        }
    }
}
