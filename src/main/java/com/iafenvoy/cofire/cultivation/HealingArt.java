package com.iafenvoy.cofire.cultivation;

import com.iafenvoy.cofire.item.FieldRemedy;
import com.iafenvoy.mxt.runtime.item.ItemBindingService;
import com.iafenvoy.mxt.runtime.item.PillService;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Comparator;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

public final class HealingArt {
    public static void leave(PlayerEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        active.remove(player);
        stable.remove(player);
        active.values().removeIf(thread -> player.getUUID().equals(thread.patient));
    }

    private record Thread(UUID patient, long end, ItemStack dose) {
    }

    private static final Map<ServerPlayer, Thread> active = new WeakHashMap<>();
    private static final Map<ServerPlayer, Long> stable = new WeakHashMap<>();

    private static boolean willing(ServerPlayer p, ServerPlayer q) {
        return p != q && p.isAlive() && !p.isSpectator() && q.isAlive() && !q.isSpectator()
                && q.isShiftKeyDown() && p.isAlliedTo(q) && p.distanceToSqr(q) <= 9 && p.hasLineOfSight(q)
                && q.getBoundingBox().inflate(.2).intersects(p.getEyePosition(), p.getEyePosition().add(p.getLookAngle().scale(3)));
    }

    static ServerPlayer patient(ServerPlayer p) {
        return p.level().players().stream().filter(a -> willing(p, a))
                .min(Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
    }

    private static boolean medicine(ServerPlayer q, ItemStack dose) {
        return stable.getOrDefault(q, 0L) > q.level().getGameTime() && !FieldRemedy.bleeding(q)
                && q.getHealth() < q.getMaxHealth() && PillService.check(q, dose).isEmpty()
                && ItemBindingService.resolvePill(q.registryAccess(), dose).definition()
                .filter(h -> h.is(Identifier.parse("cofire:dew"))).isPresent();
    }

    static boolean apply(ServerPlayer p, int move, boolean execute) {
        if (active.containsKey(p)) return false;
        ServerPlayer q = patient(p);
        if (q == null) return false;
        if (move == 15) {
            if (execute) p.sendSystemMessage(Component.translatable("cofire.diagnose", q.getDisplayName(),
                    Math.ceil(q.getHealth()), q.getMaxHealth(), PillService.toxicity(q),
                    Component.translatable(FieldRemedy.bleeding(q) ? "cofire.cut" : "cofire.no_cut")));
            return true;
        }
        ItemStack stack = p.getMainHandItem();
        if (move == 16 ? !FieldRemedy.bleeding(q) : !medicine(q, stack)) return false;
        if (execute) active.put(p, new Thread(q.getUUID(), p.level().getGameTime() + (move == 16 ? 60 : 80),
                move == 16 ? ItemStack.EMPTY : stack.copyWithCount(1)));
        return true;
    }

    public static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Thread a = active.get(p);
        if (a == null) return;
        ServerLevel level = p.level();
        ItemStack held = p.getMainHandItem();
        long now = level.getGameTime();
        if (!(level.getEntity(a.patient) instanceof ServerPlayer q) || !willing(p, q)
                || (!a.dose.isEmpty() && !ItemStack.isSameItemSameComponents(held, a.dose))) {
            active.remove(p);
            return;
        }
        if (now < a.end) {
            if (now % 5 == 0) level.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                    q.getX(), q.getY() + 1, q.getZ(), 2, .2, .2, .2, 0);
            return;
        }
        active.remove(p);
        if (a.dose.isEmpty()) {
            if (FieldRemedy.bleeding(q)) {
                FieldRemedy.stopBleeding(q);
                stable.put(q, now + 120);
            }
        } else if (medicine(q, held)) {
            ItemBindingService.PillResolution dose = ItemBindingService.resolvePill(q.registryAccess(), held);
            stable.remove(q);
            held.shrink(1);
            PillService.settleDose(q, dose);
            q.heal(5);
        }
    }
}
