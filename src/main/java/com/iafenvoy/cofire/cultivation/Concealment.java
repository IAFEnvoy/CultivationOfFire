package com.iafenvoy.cofire.cultivation;

import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.cofire.registry.tag.CofireBlockTags;
import com.iafenvoy.cofire.registry.tag.CofireItemTags;
import com.iafenvoy.cofire.registry.tag.CofireRealmStageTags;
import com.iafenvoy.mxt.api.OngoingConsumption;
import com.iafenvoy.mxt.attachment.CultivationAttachment;
import com.iafenvoy.mxt.event.CollectConsumptionEvent;
import com.iafenvoy.mxt.event.TechniqueActivationEvent;
import com.iafenvoy.mxt.registry.MxtAttachments;
import com.iafenvoy.mxt.runtime.alchemy.SpiritHerbService;
import com.iafenvoy.saturn.util.HolderHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;

public final class Concealment {

    // Negative ticks count up to activation. Only live server players can retain this state.
    private record Switch(List<Identifier> arts, Optional<Identifier> ability, int requested) {
        boolean matches(Switch next) {
            int elapsed = next.requested - this.requested;
            return elapsed >= 0 && elapsed <= 60 && this.arts.equals(next.arts) && this.ability.equals(next.ability);
        }
    }

    private record Breath(Vec3 position, int ticks, Switch pending) {
    }

    private static final Map<ServerPlayer, Breath> STATES = new WeakHashMap<>();

    public static void onPlayerTickPost(PlayerTickEvent.Post e) {
        if (e.getEntity() instanceof ServerPlayer p) advance(p);
    }

    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent e) {
        STATES.remove(e.getEntity());
    }

    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        STATES.remove(e.getEntity());
    }

    private static boolean disturbs(ServerPlayer p) {
        return STATES.containsKey(p) && !(active(p) && RealmAccess.matches(p, CofireRealmStageTags.QUIET_HANDS));
    }

    public static void pickHerb(ItemEntityPickupEvent.Post event) {
        if (event.getPlayer() instanceof ServerPlayer p && disturbs(p)
                && SpiritHerbService.find(p.registryAccess(), event.getOriginalStack()).isPresent()) breakFocus(p);
    }

    public static void readBook(PlayerInteractEvent.RightClickItem event) {
        if (event.getEntity() instanceof ServerPlayer p && disturbs(p)
                && (event.getItemStack().is(Items.WRITTEN_BOOK) || event.getItemStack().is(CofireItems.FIELD_NOTES.get())))
            breakFocus(p);
    }

    public static void onEntityTickPost(EntityTickEvent.Post e) {
        if (e.getEntity() instanceof Bee bee && bee.level() instanceof ServerLevel world
                && (bee.tickCount + bee.getId()) % 20 == 0 && bee.getTarget() == null && !bee.isAngry() && !bee.hasStung()
                && !bee.isBaby() && !bee.isNoAi() && bee.isAlive()) {
            BlockPos pos = bee.blockPosition();
            if (BlockPos.findClosestMatch(pos, 2, 2, at -> world.isLoaded(at) && world.getBlockState(at).is(CofireBlockTags.GUARD_BLOSSOMS)).isEmpty())
                return;
            ServerPlayer nearest = null;
            double best = Double.POSITIVE_INFINITY;
            for (ServerPlayer player : world.players()) {
                double distance = bee.distanceToSqr(player);
                if (distance < best && canSense(bee, player) && bee.canAttack(player)) {
                    nearest = player;
                    best = distance;
                }
            }
            if (nearest != null) {
                bee.setTarget(nearest);
                if (bee.getTarget() != nearest) return;
                bee.startPersistentAngerTimer();
                nearest.sendSystemMessage(Component.translatable("cofire.conceal.bee"), true);
            }
        }
    }

    public static boolean canSense(Bee bee, ServerPlayer p) {
        if (bee.level() != p.level() || p.isCreative() || p.isSpectator() || !p.isAlive()) return false;
        return RealmAccess.current(p) != null
                && bee.distanceToSqr(p) <= (active(p) ? 16 : 64);
    }

    private static final List<Predicate<ServerPlayer>> CONFLICTS = new CopyOnWriteArrayList<>();

    /**
     * Server-side active senses or other sustained actions incompatible with concealment.
     */
    public static AutoCloseable restrict(Predicate<ServerPlayer> conflict) {
        CONFLICTS.add(Objects.requireNonNull(conflict));
        return () -> CONFLICTS.remove(conflict);
    }

    /**
     * Includes the preparation period before the first payment.
     */
    public static boolean focusing(ServerPlayer player) {
        return STATES.containsKey(player);
    }

    private static boolean eligible(ServerPlayer p) {
        if (!p.isAlive() || p.isSpectator() || p.isPassenger() || p.isSprinting() || !p.onGround() || p.swinging
                || p.isUsingItem() || p.isOnFire() || p.getMainHandItem().is(CofireItemTags.OPEN_FLAME) || p.getOffhandItem().is(CofireItemTags.OPEN_FLAME)
                || !Introspection.rested(p) || p.getData(MxtAttachments.FLIGHT).active()) return false;
        for (Predicate<ServerPlayer> conflict : CONFLICTS) if (conflict.test(p)) return false;
        CultivationAttachment spirit = p.getData(MxtAttachments.CULTIVATION);
        return !spirit.cultivating() && RealmAccess.matches(p, CofireRealmStageTags.CONCEALMENT);
    }

    public static void beforeTechnique(TechniqueActivationEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Breath state = STATES.get(player);
        if (state == null) return;
        Switch request = new Switch(event.getTechniques().stream().map(HolderHelper::id).sorted().toList(),
                event.getAbility().map(HolderHelper::id), state.ticks());
        boolean matching = state.pending() != null && state.pending().matches(request);
        if (matching && state.ticks() > state.pending().requested() && player.isShiftKeyDown()) {
            // Only the new attempt proceeds through MXT's normal payment and execution.
            breakFocus(player);
            return;
        }
        event.setCanceled(true);
        if (!matching) {
            STATES.put(player, new Breath(state.position(), state.ticks(), request));
            player.sendSystemMessage(Component.translatable("cofire.conceal.confirm"));
        }
    }

    public static void quote(CollectConsumptionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && active(player))
            event.add(new OngoingConsumption.Rate(Identifier.parse("cofire:concealment"),
                    OngoingConsumption.Kind.RESOURCE, HolderHelper.id(DailyAura.require(player).value().resource()), 4, 20));
    }

    public static boolean active(ServerPlayer p) {
        Breath state = STATES.get(p);
        return state != null && state.ticks() >= 0;
    }

    public static void toggle(ServerPlayer p) {
        if (STATES.containsKey(p)) {
            breakFocus(p);
            return;
        }
        if (!eligible(p) || !DailyAura.pay(p, 20, true)) {
            p.sendSystemMessage(Component.translatable("cofire.conceal.require"));
            return;
        }
        STATES.put(p, new Breath(p.position(), -60, null));
        p.sendSystemMessage(Component.translatable("cofire.conceal.start"));
    }

    public static void breakFocus(ServerPlayer p) {
        if (STATES.remove(p) != null) p.sendSystemMessage(Component.translatable("cofire.conceal.end"), true);
    }

    private static void advance(ServerPlayer p) {
        Breath state = STATES.get(p);
        if (state == null) return;
        boolean starting = state.ticks() < 0;
        if (!eligible(p) || state.position().distanceToSqr(p.position()) > (starting ? .0009 : .0225)) {
            breakFocus(p);
            return;
        }
        int tick = state.ticks() + 1;
        if (tick == 0) {
            if (!DailyAura.pay(p, 20, true) || !DailyAura.pay(p, 16, false)) {
                breakFocus(p);
                return;
            }
        } else if (tick > 0) {
            if (tick % 20 == 0 && !DailyAura.pay(p, 4, false) || tick >= 400 || !DailyAura.pay(p, 4, true)) {
                breakFocus(p);
                return;
            }
        }
        STATES.put(p, new Breath(tick < 0 ? state.position() : p.position(), tick, state.pending()));
        if (tick >= 0 && tick % 20 == 0)
            p.sendSystemMessage(Component.translatable("cofire.conceal.left", 20 - tick / 20), true);
    }
}
