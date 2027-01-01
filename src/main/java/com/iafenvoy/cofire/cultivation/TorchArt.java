package com.iafenvoy.cofire.cultivation;

import com.iafenvoy.cofire.world.WorldAccess;
import com.iafenvoy.mxt.registry.MxtAttachments;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import com.iafenvoy.saturn.data.action.EntityAction;
import com.iafenvoy.saturn.data.condition.EntityCondition;
import com.iafenvoy.saturn.data.context.action.EntityActionContext;
import com.iafenvoy.saturn.data.context.condition.EntityConditionContext;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.NonNull;

import java.util.Optional;
import java.util.WeakHashMap;

public final class TorchArt {
    private static final Identifier ART = Identifier.parse("cofire:torch");

    private record Wall(Identifier dimension, Vec3 center, Vec3 side, long until) {
    }

    private static final WeakHashMap<ServerPlayer, Wall> WALLS = new WeakHashMap<>();

    private static boolean hostile(ServerPlayer p, LivingEntity mob) {
        return mob instanceof Enemy && mob.isAlive() && !p.isAlliedTo(mob) && !mob.fireImmune()
                && WorldAccess.allows(p.level(), p, mob.blockPosition(), FormationProtection.Action.ATTACK_ENTITY);
    }

    private static LivingEntity aim(ServerPlayer p, boolean recall) {
        if (!p.isAlive() || p.isSpectator()) return null;
        double range = recall ? 12 : 3;
        Vec3 eye = p.getEyePosition();
        Vec3 ray = p.getLookAngle().scale(range);
        LivingEntity best = null;
        for (LivingEntity mob : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().expandTowards(ray).inflate(1))) {
            if (mob.isOnFire() != recall || !hostile(p, mob) || mob.isInWater() || p.level().isRainingAt(mob.blockPosition()))
                continue;
            Optional<Vec3> hit = mob.getBoundingBox().clip(eye, eye.add(ray));
            if (hit.isEmpty() || eye.distanceTo(hit.get()) > range || !WorldAccess.clear(p, eye, hit.get())) continue;
            range = eye.distanceTo(hit.get());
            best = mob;
        }
        return best;
    }

    public record Target(boolean recall) implements EntityCondition {
        public static final MapCodec<Target> CODEC = Codec.BOOL.fieldOf("recall").xmap(Target::new, Target::recall);

        @Override
        public @NonNull MapCodec<Target> codec() {
            return CODEC;
        }

        @Override
        public boolean test(EntityConditionContext ctx) {
            return ctx.entity().level().isClientSide() || ctx.entity() instanceof ServerPlayer p && aim(p, this.recall) != null;
        }
    }

    public record Cast(boolean recall) implements EntityAction {
        public static final MapCodec<Cast> CODEC = Codec.BOOL.fieldOf("recall").xmap(Cast::new, Cast::recall);

        @Override
        public @NonNull MapCodec<Cast> codec() {
            return CODEC;
        }

        @Override
        public void execute(EntityActionContext ctx) {
            if (!(ctx.entity() instanceof ServerPlayer p)) return;
            LivingEntity mob = aim(p, this.recall);
            if (mob == null) return;
            if (!this.recall) {
                mob.igniteForSeconds(4);
                return;
            }
            mob.clearFire();
            Vec3 dir = mob.position().subtract(p.position());
            Vec3 side = new Vec3(-dir.z, 0, dir.x).normalize();
            if (side.lengthSqr() < .5) side = new Vec3(1, 0, 0);
            WALLS.put(p, new Wall(p.level().dimension().identifier(), mob.position(), side, p.level().getGameTime() + 60));
            p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 60));
        }
    }

    public static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        ServerLevel level = p.level();
        Wall wall = WALLS.get(p);
        if (!p.isAlive() || p.isSpectator()) {
            WALLS.remove(p);
            return;
        }
        if (wall != null) {
            BlockPos at = BlockPos.containing(wall.center);
            if (level.getGameTime() >= wall.until || !level.dimension().identifier().equals(wall.dimension)
                    || !level.hasChunkAt(at) || level.isRainingAt(at) || !level.getFluidState(at).isEmpty())
                WALLS.remove(p);
            else if (p.tickCount % 4 == 0) {
                Vec3 center = wall.center.add(0, .65, 0);
                for (int i = -4; i <= 4; i++) {
                    Vec3 point = center.add(wall.side.scale(i * .5));
                    if (WorldAccess.clear(p, center, point))
                        level.sendParticles(ParticleTypes.FLAME, point.x, point.y, point.z, 4, .09, .36, .09, .01);
                }
                for (LivingEntity mob : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(center, 5, 1.8, 5))) {
                    Vec3 d = mob.position().subtract(center);
                    if (Math.abs(d.dot(wall.side)) > 2 || Math.abs(d.x * wall.side.z - d.z * wall.side.x) > .45
                            || mob.isInWater() || level.isRainingAt(mob.blockPosition()) || !hostile(p, mob)) continue;
                    if (WorldAccess.clear(p, center, mob.getBoundingBox().getCenter())) mob.igniteForSeconds(2);
                }
            }
        }
        if (p.tickCount % 10 != 0 || p.getData(MxtAttachments.TECHNIQUE).learnedTechniques().stream().noneMatch(h -> h.is(ART)))
            return;
        for (LivingEntity mob : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(6))) {
            if (mob == p || !mob.isOnFire() || !mob.isAlive() || mob.distanceToSqr(p) > 36 || !p.hasLineOfSight(mob))
                continue;
            level.sendParticles(p, ParticleTypes.SMOKE, false, false, mob.getX(), mob.getY() + mob.getBbHeight() + .2, mob.getZ(), 5, .14, .12, .14, .005);
        }
    }
}
