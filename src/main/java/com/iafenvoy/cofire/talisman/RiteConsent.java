package com.iafenvoy.cofire.talisman;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.*;

public final class RiteConsent {
    private record Pledge(ServerPlayer target, ServerPlayer caster, boolean guard, long expires) {
    }

    private record Countdown(List<ServerPlayer> people, long end) {
    }

    private static final Map<UUID, Pledge> offers = new HashMap<>(), guards = new HashMap<>();
    private static final List<Countdown> groups = new ArrayList<>();

    public static boolean agree(ServerPlayer target, ServerPlayer caster, boolean guard) {
        if (target == caster || !eligible(target, caster, guard)) return false;
        offers.put(target.getUUID(), new Pledge(target, caster, guard, target.level().getGameTime() + 600));
        MutableComponent msg = Component.translatable("cofire.rite.consent", target.getDisplayName(), caster.getDisplayName());
        target.sendSystemMessage(msg);
        caster.sendSystemMessage(msg);
        return true;
    }

    public static void leave(PlayerEvent event) {
        Player player = event.getEntity();
        offers.values().removeIf(p -> p.target == player || p.caster == player);
        guards.values().removeIf(p -> p.target == player || p.caster == player);
        groups.removeIf(group -> group.people.contains(player));
    }

    private static boolean eligible(ServerPlayer a, ServerPlayer b, boolean guard) {
        return a.level() == b.level() && a.isAlive() && b.isAlive() && !a.isRemoved() && !b.isRemoved()
                && !a.isSpectator() && !b.isSpectator() && (!guard || a.isAlliedTo(b) && a.distanceToSqr(b) <= 9);
    }

    private static boolean expired(Pledge p) {
        return p.expires <= p.caster.level().getGameTime() || !eligible(p.target, p.caster, p.guard);
    }

    static Runnable prepare(ServerPlayer caster, boolean guard) {
        List<Pledge> agreed = offers.values().stream().filter(p -> p.caster == caster && p.guard == guard && !expired(p)).toList();
        if (agreed.size() != (guard ? 1 : 3)) return null;
        if (!guard && groups.stream().anyMatch(g -> g.people.contains(caster)
                || agreed.stream().anyMatch(p -> g.people.contains(p.target)))) return null;
        ServerPlayer first = agreed.getFirst().target;
        if (guard && guards.containsKey(first.getUUID())) return null;
        return () -> {
            agreed.forEach(p -> offers.remove(p.target.getUUID()));
            long now = caster.level().getGameTime();
            if (guard) guards.put(first.getUUID(), new Pledge(first, caster, true, now + 160));
            else {
                List<ServerPlayer> players = new ArrayList<>();
                players.add(caster);
                agreed.forEach(p -> players.add(p.target));
                groups.add(new Countdown(players, now + 100));
                show(players, 5);
            }
        };
    }

    private static void show(List<ServerPlayer> people, long n) {
        people.forEach(p -> p.sendSystemMessage(Component.literal(Long.toString(n)), true));
    }

    public static void tick(ServerTickEvent.Post event) {
        offers.values().removeIf(RiteConsent::expired);
        guards.values().removeIf(RiteConsent::expired);
        groups.removeIf(group -> {
            ServerPlayer caster = group.people.getFirst();
            if (group.people.stream().anyMatch(p -> !eligible(p, caster, false))) return true;
            long left = group.end - caster.level().getGameTime();
            if (left >= 0 && left < 100 && left % 20 == 0) show(group.people, left / 20);
            return left <= 0;
        });
    }

    public static void damage(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer victim) || event.getNewDamage() <= 0) return;
        DamageSource source = event.getSource();
        if (!(source.is(DamageTypes.PLAYER_ATTACK) || source.is(DamageTypes.MOB_ATTACK))) return;
        Pledge pact = guards.remove(victim.getUUID());
        if (pact == null || expired(pact) || pact.target != victim) return;
        float share = event.getNewDamage() * .3f;
        if (pact.caster.hurtServer(victim.level(), victim.damageSources().generic(), share))
            event.setNewDamage(event.getNewDamage() - share);
    }

    public static void stop(ServerStoppedEvent event) {
        offers.clear();
        guards.clear();
        groups.clear();
    }
}
