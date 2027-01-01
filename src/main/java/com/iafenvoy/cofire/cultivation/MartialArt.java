package com.iafenvoy.cofire.cultivation;

import com.iafenvoy.cofire.talisman.FieldSigns;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.*;

public final class MartialArt {
    public static void leave(PlayerEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        for (Map.Entry<ServerPlayer, State> entry : states.entrySet()) {
            State state = entry.getValue();
            if (entry.getKey() == player || player.getUUID().equals(state.ally)) {
                state.cover = 0;
                state.ally = null;
            }
        }
    }

    private static final class State {
        Identifier dimension;
        Vec3 feet, center, side;
        UUID mark, ally;
        long still, markEnd, lineEnd, guard, counter, cover;
        Map<UUID, Double> distances = new HashMap<>();
    }

    private static final Map<ServerPlayer, State> states = new WeakHashMap<>();

    private static boolean enemy(ServerPlayer p, LivingEntity m) {
        return m instanceof Enemy && m.isAlive() && !p.isAlliedTo(m) && p.hasLineOfSight(m)
                && !FormationProtection.prevented(p.level(), FormationProtection.Action.ATTACK_ENTITY, m.blockPosition(), p.getUUID());
    }

    private static boolean behind(ServerPlayer p, ServerPlayer ally) {
        return ally != p && ally.isAlive() && !ally.isSpectator() && ally.isShiftKeyDown() && p.isAlliedTo(ally)
                && ally.distanceToSqr(p) <= 9 && p.hasLineOfSight(ally)
                && p.getLookAngle().dot(ally.position().subtract(p.position())) < 0;
    }

    static boolean apply(ServerPlayer p, int move, boolean execute) {
        State s = states.get(p);
        ServerLevel level = p.level();
        long now = level.getGameTime();
        if (s == null || !level.dimension().identifier().equals(s.dimension)) return false;
        if (move == 12) {
            if (!p.onGround() || now - s.still < 20 || s.cover > now) return false;
            if (execute) {
                s.guard = now + 60;
                s.counter = 0;
            }
            return true;
        }
        if (move == 14) {
            if (s.counter <= now) return false;
            ServerPlayer ally = level.players().stream().filter(a -> behind(p, a)).min(Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
            if (ally == null) return false;
            if (execute) {
                s.ally = ally.getUUID();
                s.cover = now + 60;
                s.counter = 0;
            }
            return true;
        }
        LivingEntity target;
        if (move == 10 || move == 11) {
            if (s.markEnd <= now || !(level.getEntity(s.mark) instanceof LivingEntity m) || m.distanceToSqr(p) > 36)
                return false;
            target = m;
        } else target = FieldSigns.aimedEnemy(p, move == 13 ? 3 : 6);
        if (!enemy(p, target)) return false;
        // Saturn checks readiness before charging. Keep the mark during vanilla hurt immunity.
        if ((move == 9 || move == 10) && (target.invulnerableTime > 10 || target.isInvulnerable())) return false;
        Vec3 dir = target.position().subtract(p.position()).multiply(1, 0, 1).normalize();
        if (move == 13) {
            if (s.counter <= now || dir.lengthSqr() < .5) return false;
            if (execute) {
                s.counter = 0;
                target.push(dir.x * 1.1, .25, dir.z * 1.1);
            }
        } else if (move == 9) {
            if (execute && target.hurtServer(level, p.damageSources().playerAttack(p), 5)) {
                s.mark = target.getUUID();
                s.markEnd = now + 80;
            }
        } else if (move == 10) {
            if (execute) {
                s.markEnd = 0;
                Vec3 point = target.getBoundingBox().getCenter().add(-dir.z * .6, 0, dir.x * .6);
                level.sendParticles(ParticleTypes.SWEEP_ATTACK, point.x, point.y, point.z, 1, 0, 0, 0, 0);
                target.hurtServer(level, p.damageSources().playerAttack(p), 4);
            }
        } else {
            if (dir.lengthSqr() < .5) return false;
            if (execute) {
                s.markEnd = 0;
                s.center = target.position();
                s.side = new Vec3(-dir.z, 0, dir.x);
                s.lineEnd = now + 60;
                s.distances.clear();
            }
        }
        return true;
    }

    public static void damage(LivingDamageEvent.Pre e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getNewDamage() <= 0 ||
                !(e.getSource().getEntity() instanceof LivingEntity mob) || !enemy(p, mob)) return;
        State s = states.get(p);
        long now = p.level().getGameTime();
        if (s != null && s.guard > now && p.getLookAngle().dot(mob.position().subtract(p.position())) > 0) {
            s.guard = 0;
            s.counter = now + 60;
            e.setNewDamage(Math.max(0, e.getNewDamage() - 4));
            return;
        }
        for (ServerPlayer guard : p.level().players()) {
            State g = states.get(guard);
            if (g == null || g.cover <= now || !p.getUUID().equals(g.ally) || !behind(guard, p) || guard.isCreative())
                continue;
            float amount = Math.min(8, e.getNewDamage());
            g.cover = 0;
            if (guard.hurtServer(p.level(), p.damageSources().generic(), amount)) {
                e.setNewDamage(e.getNewDamage() - amount);
                break;
            }
        }
    }

    public static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        ServerLevel level = p.level();
        Identifier dim = level.dimension().identifier();
        if (!p.isAlive() || p.isSpectator()) {
            states.remove(p);
            return;
        }
        State s = states.computeIfAbsent(p, k -> new State());
        long now = level.getGameTime();
        if (!dim.equals(s.dimension)) {
            states.put(p, s = new State());
            s.dimension = dim;
        }
        if (s.feet == null || !p.onGround() || p.distanceToSqr(s.feet) > .01) {
            s.feet = p.position();
            s.still = now;
        }
        if (s.cover > now && (!(level.getEntity(s.ally) instanceof ServerPlayer ally) || !behind(p, ally)))
            s.cover = 0;
        if (s.markEnd > now && now % 5 == 0 && level.getEntity(s.mark) instanceof LivingEntity m && enemy(p, m))
            level.sendParticles(p, ParticleTypes.CRIT, false, false, m.getX(), m.getY() + m.getBbHeight() + .2, m.getZ(), 4, .1, .1, .1, 0);
        if (s.lineEnd <= now) return;
        if (now % 4 == 0) for (int i = -4; i <= 4; i++) {
            Vec3 v = s.center.add(s.side.scale(i * .5));
            level.sendParticles(ParticleTypes.END_ROD, v.x, v.y + .3, v.z, 1, 0, 0, 0, 0);
        }
        Map<UUID, Double> previous = s.distances;
        s.distances = new HashMap<>();
        for (LivingEntity m : level.getEntitiesOfClass(LivingEntity.class, new AABB(s.center, s.center).inflate(3, 1, 3))) {
            if (!(m instanceof Enemy)) continue;
            Vec3 delta = m.position().subtract(s.center);
            double d = delta.x * s.side.z - delta.z * s.side.x;
            s.distances.put(m.getUUID(), d);
            Double old = previous.get(m.getUUID());
            if (old != null && old * d <= 0 && Math.abs(old - d) > .001 && Math.abs(delta.dot(s.side)) <= 2 && enemy(p, m)) {
                s.lineEnd = 0;
                m.hurtServer(level, p.damageSources().playerAttack(p), 8);
                break;
            }
        }
    }
}
