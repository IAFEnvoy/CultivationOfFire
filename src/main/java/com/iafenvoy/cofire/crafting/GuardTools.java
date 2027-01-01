package com.iafenvoy.cofire.crafting;

import com.iafenvoy.cofire.registry.CofireControlEffects;
import com.iafenvoy.cofire.talisman.FieldSigns;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.jspecify.annotations.NonNull;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

public abstract class GuardTools extends CraftTools.Tool {
    private record Guard(ServerLevel level, ItemStack held, long until, UUID opponent) {
        boolean valid(ServerPlayer p) {
            return p.isAlive() && !p.isSpectator() && p.level() == this.level && this.level.getGameTime() < this.until
                    && p.getMainHandItem() == this.held && (!(this.held.getItem() instanceof Fork) || p.getUseItem() == this.held);
        }
    }

    private static final WeakHashMap<ServerPlayer, Guard> active = new WeakHashMap<>();
    private static final ThreadLocal<Boolean> redirecting = ThreadLocal.withInitial(() -> false);

    private GuardTools(Properties properties) {
        super(properties, 64);
    }

    public static final class Shield extends GuardTools {
        public Shield(Properties properties) {
            super(properties);
        }
    }

    public static final class Fork extends GuardTools {
        public Fork(Properties properties) {
            super(properties);
        }
    }

    public static final class Hammer extends GuardTools {
        public Hammer(Properties properties) {
            super(properties);
        }

        @Override
        public @NonNull ItemStack finishUsingItem(@NonNull ItemStack stack, @NonNull Level level, @NonNull LivingEntity user) {
            if (!(user instanceof ServerPlayer p)) return stack;
            CraftTools.Rule rule = this.ready(p, stack, true);
            if (rule == null || !permitted(p, p) || !this.pay(p, stack, rule)) return stack;
            LivingEntity foe = FieldSigns.aimedEnemy(p, 3);
            MobEffectInstance buff = foe == null ? null : foe.getEffect(MobEffects.RESISTANCE);
            if (buff != null && !buff.isInfiniteDuration() && permitted(p, foe) && foe.removeEffect(MobEffects.RESISTANCE)) {
                if (buff.getAmplifier() > 0) foe.addEffect(new MobEffectInstance(MobEffects.RESISTANCE,
                        buff.getDuration(), buff.getAmplifier() - 1, buff.isAmbient(), buff.isVisible(), buff.showIcon()));
                this.tell(p, "cofire.tool.crack");
            } else {
                p.addEffect(new MobEffectInstance(CofireControlEffects.PIN, 20));
                this.tell(p, "cofire.tool.miss");
            }
            return stack;
        }
    }

    @Override
    public int getUseDuration(@NonNull ItemStack stack, @NonNull LivingEntity user) {
        return this instanceof Hammer ? 20 : 100;
    }

    @Override
    public @NonNull ItemUseAnimation getUseAnimation(@NonNull ItemStack stack) {
        return ItemUseAnimation.BOW;
    }

    @Override
    public @NonNull InteractionResult use(@NonNull Level level, @NonNull Player user, @NonNull InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (user instanceof ServerPlayer p) {
            ItemStack stack = p.getMainHandItem();
            CraftTools.Rule rule = this.ready(p, stack, true);
            if (rule == null || !permitted(p, p)) return InteractionResult.FAIL;
            if (!(this instanceof Hammer)) {
                if (!this.pay(p, stack, rule)) return InteractionResult.FAIL;
                active.put(p, new Guard(p.level(), stack, level.getGameTime() + 60, null));
                if (this instanceof Shield) return this.tell(p, "cofire.tool.guard");
            }
        }
        if (this instanceof Shield) return InteractionResult.SUCCESS;
        user.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    private static boolean permitted(ServerPlayer p, LivingEntity target) {
        return CraftTools.allowed(p, target.blockPosition(), FormationProtection.Action.ITEM_USE);
    }

    static void tick(ServerPlayer p) {
        Guard g = active.get(p);
        if (g != null && !g.valid(p)) active.remove(p);
    }

    public static void guard(LivingIncomingDamageEvent event) {
        if (event.getAmount() <= 0 || active.isEmpty() || redirecting.get()) return;
        LivingEntity victim = event.getEntity();
        DamageSource source = event.getSource();
        if (source.getDirectEntity() instanceof AbstractArrow && victim instanceof ServerPlayer ally) {
            for (Map.Entry<ServerPlayer, Guard> entry : active.entrySet()) {
                ServerPlayer p = entry.getKey();
                Guard g = entry.getValue();
                if (!(g.held.getItem() instanceof Shield) || !g.valid(p) || p == ally || p.level() != ally.level()
                        || !p.isAlliedTo(ally) || p.distanceToSqr(ally) > 1 || !p.hasLineOfSight(ally)
                        || p.getLookAngle().dot(ally.position().subtract(p.position()).normalize()) > -.5
                        || !permitted(p, ally) || source.getEntity() == p
                        || source.getEntity() instanceof ServerPlayer shooter && !shooter.canHarmPlayer(p)) continue;
                active.remove(p);
                redirecting.set(true);
                try {
                    if (p.hurtServer(p.level(), source, event.getAmount())) event.setCanceled(true);
                } finally {
                    redirecting.remove();
                }
                return;
            }
        }
        if (!(source.getDirectEntity() instanceof LivingEntity attacker) || source.getEntity() != attacker) return;
        for (Map.Entry<ServerPlayer, Guard> entry : active.entrySet()) {
            Guard g = entry.getValue();
            ServerPlayer p = entry.getKey();
            if (g.opponent != null && (attacker == p || attacker.getUUID().equals(g.opponent)) && g.valid(p)
                    && p.level() == attacker.level()) {
                event.setCanceled(true);
                return;
            }
        }
        if (!(victim instanceof ServerPlayer p)) return;
        Guard g = active.get(p);
        if (g == null || g.opponent != null || !(g.held.getItem() instanceof Fork fork) || !g.valid(p)
                || !FieldSigns.hostile(p, attacker) || !p.hasLineOfSight(attacker) || p.distanceToSqr(attacker) > 9
                || p.getLookAngle().dot(attacker.position().subtract(p.position()).normalize()) < .5
                || !permitted(p, attacker)) return;
        active.put(p, new Guard(p.level(), g.held, p.level().getGameTime() + 40, attacker.getUUID()));
        event.setCanceled(true);
        fork.tell(p, "cofire.tool.parry");
    }
}
