package com.iafenvoy.cofire.item;

import com.iafenvoy.cofire.cultivation.RealmAccess;
import com.iafenvoy.cofire.registry.CofireAttachments;
import com.iafenvoy.cofire.registry.tag.CofireRealmStageTags;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.jspecify.annotations.NonNull;

import java.lang.ref.WeakReference;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static com.iafenvoy.cofire.registry.CofireControlEffects.SILENCE;

public final class MindPagoda extends Item {
    public record Ward(WeakReference<ServerPlayer> owner, long end, UUID banner) {
    }

    public MindPagoda(Properties props) {
        super(props);
    }

    private static Ward current(LivingEntity target) {
        if (!target.hasData(CofireAttachments.PAGODA_WARD.get())) return null;
        Ward ward = target.getData(CofireAttachments.PAGODA_WARD.get()).orElse(null);
        if (ward == null) return null;
        ServerPlayer p = ward.owner.get();
        if (p == null || !p.isAlive() || p.isSpectator() || !target.isAlive() || target.isSpectator()
                || target.level() != p.level() || target.level().getGameTime() >= ward.end
                || target.distanceToSqr(p) > 16 || target != p && !p.isAlliedTo(target)) {
            target.removeData(CofireAttachments.PAGODA_WARD.get());
            return null;
        }
        return ward;
    }

    public static void tick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity t) || !(t.level() instanceof ServerLevel world)
                || world.isClientSide() || !t.hasData(CofireAttachments.PAGODA_WARD.get())) return;
        if (current(t) != null && world.getGameTime() % 8 == 0)
            world.sendParticles(ParticleTypes.END_ROD, t.getX(), t.getEyeY() + .3, t.getZ(), 3, .25, .05, .25, 0);
    }

    public static void intercept(MobEffectEvent.Applicable e) {
        MobEffectInstance effect = e.getEffectInstance();
        LivingEntity t = e.getEntity();
        if (!effect.getEffect().equals(SILENCE) || effect.isInfiniteDuration() || t.hasEffect(SILENCE)
                || e.getResult() == MobEffectEvent.Applicable.Result.DO_NOT_APPLY || !e.getApplicationResult()) return;
        Ward ward = current(t);
        if (ward == null || ward.banner != null) return;
        t.removeData(CofireAttachments.PAGODA_WARD.get());
        e.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        if (effect.getDuration() > 40) t.addEffect(new MobEffectInstance(SILENCE, effect.getDuration() - 40,
                effect.getAmplifier(), effect.isAmbient(), effect.isVisible(), effect.showIcon()), e.getEffectSource());
    }

    // A banner refreshes every few ticks. Treat one continuous field as one silence.
    static boolean blocksBanner(LivingEntity t, ServerPlayer source) {
        Ward ward = current(t);
        if (ward == null) return false;
        if (ward.banner != null) return ward.banner.equals(source.getUUID());
        if (t.hasEffect(SILENCE)) return false;
        t.setData(CofireAttachments.PAGODA_WARD.get(), Optional.of(new Ward(ward.owner, t.level().getGameTime() + 40, source.getUUID())));
        return true;
    }

    @Override
    public @NonNull InteractionResult use(@NonNull Level level, @NonNull Player user, @NonNull InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!(user instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        ItemStack stack = p.getMainHandItem();
        if (!p.isAlive() || p.isSpectator() || p.getCooldowns().isOnCooldown(stack)
                || FormationProtection.prevented(p.level(), FormationProtection.Action.ITEM_USE, p.blockPosition(), p.getUUID()))
            return InteractionResult.FAIL;
        if (!RealmAccess.matches(p, CofireRealmStageTags.MIND_PAGODA)) {
            p.sendSystemMessage(Component.translatable("cofire.pagoda.realm"), true);
            return InteractionResult.FAIL;
        }
        LivingEntity target = p;
        if (!p.isShiftKeyDown()) {
            List<LivingEntity> allies = level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(4),
                    t -> t != p && t.isAlive() && !t.isSpectator() && p.isAlliedTo(t) && p.distanceToSqr(t) <= 16
                            && p.hasLineOfSight(t) && current(t) == null
                            && !FormationProtection.prevented(p.level(), FormationProtection.Action.ITEM_USE, t.blockPosition(), p.getUUID()));
            target = allies.stream().min(Comparator.comparingDouble(p::distanceToSqr)).orElse(p);
        }
        if (current(target) != null) return InteractionResult.FAIL;
        target.setData(CofireAttachments.PAGODA_WARD.get(), Optional.of(new Ward(new WeakReference<>(p), level.getGameTime() + 60, null)));
        p.getCooldowns().addCooldown(stack, 340);
        stack.hurtAndBreak(1, p, EquipmentSlot.MAINHAND);
        p.sendSystemMessage(Component.translatable("cofire.pagoda.ward", target.getDisplayName()), true);
        return InteractionResult.SUCCESS;
    }
}
