package com.iafenvoy.cofire.cultivation;

import com.iafenvoy.cofire.registry.CofireAttachments;
import com.iafenvoy.cofire.registry.CofireControlEffects;
import com.iafenvoy.mxt.data.aura.Aura;
import com.iafenvoy.mxt.data.condition.builtin.entity.RealmEntityCondition;
import com.iafenvoy.mxt.data.cultivation.RealmStage;
import com.iafenvoy.mxt.registry.MxtAttachments;
import com.iafenvoy.mxt.registry.cache.MxtRegistryCaches;
import com.iafenvoy.mxt.runtime.flight.FreeFlightPermission;
import com.iafenvoy.saturn.data.resource.Resource;
import com.iafenvoy.saturn.registry.SaturnAttachments;
import com.iafenvoy.saturn.runtime.ability.AbilityGrantService;
import com.iafenvoy.saturn.runtime.resource.ResourceService;
import com.iafenvoy.saturn.util.formula.FormulaContext;
import com.iafenvoy.saturn.util.math.CompareOperation;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Optional;
import java.util.OptionalInt;

public final class RealmAccess {
    private RealmAccess() {
    }

    // MXT tracks historical peaks. Restoring a previous realm need not raise a peak,
    // so it may not emit a grant refresh. Reconcile before MXT selects flight.
    public record Snapshot(Holder<RealmStage> realm, int minor) {
    }

    public static boolean flying(Player p) {
        return p.getAbilities().flying && FreeFlightPermission.owns(p) && !FreeFlightPermission.external(p);
    }

    // MXT clears its session on logout and requires a grounded takeoff after reconnect.
    public static void leaving(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && p.isAlive() && !p.onGround() && flying(p) && atLeastRank(p, 3))
            p.setData(CofireAttachments.LANDING.get(), true);
    }

    public static void beforeTick(PlayerTickEvent.Pre event) {
        if (event.getEntity() instanceof ServerPlayer player && player.isAlive()) reconcile(player);
    }

    public static void reconcile(ServerPlayer player) {
        AttachmentType<Boolean> landing = CofireAttachments.LANDING.get();
        if (player.hasData(landing)) {
            if (player.onGround() || player.isInWater() || player.isPassenger() || player.isFallFlying()
                    || player.isCreative() || player.isSpectator() || !atLeastRank(player, 3)) {
                player.removeData(landing);
            } else {
                MobEffectInstance feather = player.getEffect(CofireControlEffects.FEATHER);
                if (feather == null || feather.endsWithin(5))
                    player.addEffect(new MobEffectInstance(CofireControlEffects.FEATHER, 20, 0, false, false));
            }
        }
        Optional<Holder.Reference<Aura>> aura = DailyAura.find(player);
        if (aura.isEmpty()) return;
        Holder<RealmStage> stage = player.getExistingData(MxtAttachments.CULTIVATION)
                .map(c -> c.realmStage(aura.get())).orElse(null);
        int minor = stage == null ? -1 : player.getExistingData(MxtAttachments.MINOR_STAGES)
                .map(s -> s.minorStageRecord(stage)).orElse(-1);
        AttachmentType<Snapshot> key = CofireAttachments.LAST_HEARTH.get();
        Snapshot last = player.getExistingData(key).orElse(null);
        if (last != null && last.realm == stage && last.minor == minor) return;
        if (last == null || last.realm != stage) {
            SoloTrial.reconcile(player, stage);
            AbilityGrantService.recalculate(player);
        }
        player.getExistingData(SaturnAttachments.RESOURCE_HOLDER).ifPresent(pool -> {
            Holder<Resource> qi = aura.get().value().resource();
            FormulaContext context = FormulaContext.of(player).withResource(qi);
            // A high-realm fast can lock more qi than the restored body can hold.
            // Withdraw a pending meal first. Only close the watch if spent meals still exceed the cap.
            if (player.hasData(CofireAttachments.WATCH_MEALS.get()) && WatchMeals.ledger(player).locked() > 0) {
                double cap = qi.value().max().evaluate(context);
                if (WatchMeals.ledger(player).locked() > cap) {
                    WatchMeals.withdraw(player);
                    if (WatchMeals.ledger(player).locked() > cap) WatchMeals.cancel(player);
                }
            }
            ResourceService.rebind(pool, qi, context);
        });
        player.setData(key, new Snapshot(stage, minor));
    }

    public static Holder<RealmStage> current(Player player) {
        Optional<Holder.Reference<Aura>> aura = DailyAura.find(player);
        return aura.map(auraReference -> player.getData(MxtAttachments.CULTIVATION).realmStage(auraReference)).orElse(null);
    }

    public static boolean matches(Player player, TagKey<RealmStage> tag) {
        Holder<RealmStage> stage = current(player);
        return stage != null && stage.is(tag);
    }

    public static boolean atLeast(Player player, Holder<RealmStage> required) {
        // MXT conditions can fall back to the entry realm. These gates require actual cultivation.
        if (player.getData(MxtAttachments.CULTIVATION).realmStage(required.value().aura()) == null) return false;
        return new RealmEntityCondition(required, CompareOperation.GREATER_THAN_OR_EQUAL, OptionalInt.empty())
                .test(player, FormulaContext.of(player));
    }

    public static boolean atLeastRank(Player player, int minimum) {
        Holder<RealmStage> stage = current(player);
        return stage != null && minimum > 0 && MxtRegistryCaches.REALM_CHAIN.rankOf(stage).orElse(-1) >= minimum - 1;
    }
}
