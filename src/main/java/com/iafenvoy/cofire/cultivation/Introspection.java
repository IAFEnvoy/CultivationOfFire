package com.iafenvoy.cofire.cultivation;

import com.iafenvoy.cofire.alchemy.AlchemyMedicines;
import com.iafenvoy.cofire.registry.tag.CofireRealmStageTags;
import com.iafenvoy.mxt.api.OngoingConsumption;
import com.iafenvoy.mxt.data.cultivation.RealmStage;
import com.iafenvoy.mxt.data.item.Pill;
import com.iafenvoy.mxt.runtime.item.ItemBindingService;
import com.iafenvoy.mxt.runtime.item.PillService;
import com.iafenvoy.saturn.data.resource.Resource;
import com.iafenvoy.saturn.registry.SaturnAttachments;
import com.iafenvoy.saturn.runtime.resource.ResourceService;
import com.iafenvoy.saturn.util.HolderHelper;
import com.iafenvoy.saturn.util.formula.FormulaContext;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Locale;
import java.util.WeakHashMap;

public final class Introspection {

    private record Focus(Vec3 origin, Vec3 last, int remaining, int mode) {
    }

    private static final WeakHashMap<ServerPlayer, Focus> ACTIVE = new WeakHashMap<>();
    private static final WeakHashMap<ServerPlayer, Long> COMBAT = new WeakHashMap<>();

    public static void onPlayerTickPost(PlayerTickEvent.Post e) {
        if (e.getEntity() instanceof ServerPlayer p) advance(p);
    }

    public static void onAttackEntity(AttackEntityEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) combat(p);
    }

    public static void onLivingDamagePost(LivingDamageEvent.Post e) {
        if (e.getEntity() instanceof ServerPlayer p) combat(p);
        if (e.getSource().getEntity() instanceof ServerPlayer p) combat(p);
    }

    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent e) {
        ACTIVE.remove(e.getEntity());
    }

    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        ACTIVE.remove(e.getEntity());
    }

    private static void combat(ServerPlayer p) {
        COMBAT.put(p, p.level().getGameTime());
        Concealment.breakFocus(p);
        stop(p);
    }

    private static void stop(ServerPlayer p) {
        if (ACTIVE.remove(p) != null) p.sendSystemMessage(Component.translatable("cofire.focus.stop"), true);
    }

    private static int mode(ServerPlayer p) {
        Holder<RealmStage> stage = RealmAccess.current(p);
        if (stage == null || !stage.is(CofireRealmStageTags.INTROSPECTION)) return 0;
        return stage.is(CofireRealmStageTags.SLOW_WALK) ? 3 : stage.is(CofireRealmStageTags.STANDING) ? 2 : 1;
    }

    private static boolean ready(ServerPlayer p, int mode) {
        return p.isAlive() && !p.isSpectator() && !p.isPassenger() && !p.isSprinting() && !p.isUsingItem()
                && p.onGround() && (mode != 1 || p.isShiftKeyDown())
                && rested(p);
    }

    public static boolean rested(ServerPlayer p) {
        return p.level().getGameTime() - COMBAT.getOrDefault(p, -100L) >= 100;
    }

    public static int remaining(ServerPlayer p) {
        Focus f = ACTIVE.get(p);
        return f == null ? 0 : f.remaining();
    }

    public static boolean begin(ServerPlayer p) {
        int mode = mode(p);
        if (mode == 0) {
            p.sendSystemMessage(Component.translatable("cofire.focus.realm"));
            return false;
        }
        if (ACTIVE.containsKey(p)) return false;
        if (!ready(p, mode)) {
            p.sendSystemMessage(Component.translatable(mode == 1 ? "cofire.focus.crouch" : "cofire.focus.ready"));
            return false;
        }
        ACTIVE.put(p, new Focus(p.position(), p.position(), mode == 1 ? 60 : 20, mode));
        p.sendSystemMessage(Component.translatable(mode == 1 ? "cofire.focus.mode1" : mode == 2 ? "cofire.focus.mode2" : "cofire.focus.mode3"), true);
        return true;
    }

    private static void advance(ServerPlayer p) {
        Focus f = ACTIVE.get(p);
        if (f == null) return;
        boolean moved = f.mode() == 3 ? p.position().distanceToSqr(f.last()) > .15 * .15 : p.position().distanceToSqr(f.origin()) > .03 * .03;
        if (moved || !ready(p, f.mode()) || p.swinging || mode(p) != f.mode()) {
            stop(p);
            return;
        }
        if (f.remaining() > 1) {
            ACTIVE.put(p, new Focus(f.origin(), p.position(), f.remaining() - 1, f.mode()));
            return;
        }
        ACTIVE.remove(p);
        p.sendSystemMessage(report(p));
    }

    private static String decimal(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    private static Component report(ServerPlayer p) {
        Holder<Resource> resource = DailyAura.require(p).value().resource();
        Component max = ResourceService.resolveBounds(resource.value(), FormulaContext.of(p))
                .<Component>map(b -> Component.literal(decimal(b.max()))).orElseGet(() -> Component.translatable("cofire.focus.unknown"));
        double current = p.getData(SaturnAttachments.RESOURCE_HOLDER).get(resource);
        double toxicity = PillService.toxicity(p);
        MutableComponent msg = Component.translatable("cofire.focus.report", decimal(current), max, decimal(toxicity));
        int reserved = WatchMeals.ledger(p).locked();
        if (reserved > 0)
            msg.append(Component.translatable("cofire.focus.locked", reserved, decimal(Math.max(0, current - reserved))));
        boolean inspected = false;
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = p.getItemInHand(hand);
            Pill pill = ItemBindingService.resolvePill(p.registryAccess(), stack).effects().orElse(null);
            if (pill == null) continue;
            FormulaContext context = FormulaContext.of(p);
            double limit = pill.toxicityThreshold().evaluate(context);
            double next = Math.max(0, toxicity + pill.toxicityGain().evaluate(context));
            if (!Double.isFinite(limit) || !Double.isFinite(next)) continue;
            inspected = true;
            msg.append(Component.translatable("cofire.focus.dose", stack.getHoverName(), decimal(next), decimal(limit)));
            if (next >= limit)
                msg.append(Component.translatable("cofire.focus.overdose").withStyle(ChatFormatting.RED));
        }
        if (!inspected && toxicity > 0) msg.append(Component.translatable("cofire.focus.toxic"));
        int remaining = AlchemyMedicines.remainingPulses(p);
        if (remaining > 0) msg.append(Component.translatable("cofire.course.left", remaining));
        OngoingConsumption.Quote quote = OngoingConsumption.query(p);
        Identifier qi = HolderHelper.id(resource);
        for (OngoingConsumption.Rate rate : quote.rates()) {
            if (rate.kind() != OngoingConsumption.Kind.RESOURCE || !rate.target().equals(qi)) continue;
            Identifier source = rate.source();
            msg.append(Component.translatable("cofire.focus.rate",
                    Component.translatableWithFallback(source.toLanguageKey("cofire.drain"), source.toString()),
                    decimal(rate.perSecond())));
        }
        if (!quote.complete()) msg.append(Component.translatable("cofire.focus.drain"));
        for (MobEffectInstance effect : p.getActiveEffects())
            if (effect.isVisible() && effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL)
                msg.append(" · ").append(effect.getEffect().value().getDisplayName());
        return msg;
    }
}