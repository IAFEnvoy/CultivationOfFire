package com.iafenvoy.cofire.item;

import com.iafenvoy.cofire.cultivation.RealmAccess;
import com.iafenvoy.mxt.data.cultivation.RealmStage;
import com.iafenvoy.mxt.registry.MxtResourceKeys;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.NonNull;

import java.util.Comparator;
import java.util.List;

import static com.iafenvoy.cofire.registry.CofireControlEffects.PIN;
import static com.iafenvoy.cofire.registry.CofireControlEffects.SILENCE;

public final class PeakChime extends Item {
    public PeakChime(Properties props) {
        super(props);
    }

    private boolean allowed(ServerPlayer p, ItemStack stack) {
        if (!p.isAlive() || p.isSpectator() || p.getCooldowns().isOnCooldown(stack)
                || FormationProtection.prevented(p.level(), FormationProtection.Action.ITEM_USE, p.blockPosition(), p.getUUID()))
            return false;
        Holder<RealmStage> stage = RealmAccess.current(p);
        if (stage == null || !stage.is(ResourceKey.create(MxtResourceKeys.REALM_STAGE, Identifier.parse("cofire:dujie")))) {
            p.sendSystemMessage(Component.translatable("cofire.chime.realm"), true);
            return false;
        }
        if (p.hasEffect(SILENCE)) {
            p.sendSystemMessage(Component.translatable("cofire.chime.silent"), true);
            return false;
        }
        return true;
    }

    @Override
    public @NonNull InteractionResult use(Level level, @NonNull Player user, @NonNull InteractionHand hand) {
        if (level.isClientSide() && user.hasEffect(SILENCE)) return InteractionResult.FAIL;
        if (user instanceof ServerPlayer p && !this.allowed(p, user.getItemInHand(hand))) return InteractionResult.FAIL;
        user.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public int getUseDuration(@NonNull ItemStack stack, @NonNull LivingEntity user) {
        return 40;
    }

    @Override
    public @NonNull ItemUseAnimation getUseAnimation(@NonNull ItemStack stack) {
        return ItemUseAnimation.BOW;
    }

    @Override
    public void onUseTick(@NonNull Level level, @NonNull LivingEntity user, @NonNull ItemStack stack, int remaining) {
        if (!(user instanceof ServerPlayer p)) return;
        if (p.hasEffect(SILENCE)) {
            p.stopUsingItem();
            p.sendSystemMessage(Component.translatable("cofire.chime.silent"), true);
        } else if (remaining % 10 == 0) {
            level.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
                    SoundSource.PLAYERS, 1, 1.6F - remaining * .02F);
        }
    }

    public static boolean releaseBinding(LivingEntity target) {
        MobEffectInstance pin = target.getEffect(PIN);
        if (pin == null || !target.removeEffect(PIN)) return false;
        if (pin.getAmplifier() > 0)
            target.addEffect(new MobEffectInstance(PIN, pin.getDuration(), pin.getAmplifier() - 1,
                    pin.isAmbient(), pin.isVisible(), pin.showIcon()));
        return true;
    }

    public static boolean bound(LivingEntity target) {
        return target.hasEffect(PIN);
    }

    @Override
    public @NonNull ItemStack finishUsingItem(@NonNull ItemStack stack, @NonNull Level level, @NonNull LivingEntity user) {
        if (!(user instanceof ServerPlayer p) || !this.allowed(p, stack)) return stack;
        List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(5),
                t -> t.isAlive() && !t.isSpectator() && (t == p || p.isAlliedTo(t) && p.hasLineOfSight(t)) && p.distanceToSqr(t) <= 25
                        && (bound(t) || t.getHealth() < t.getMaxHealth())
                        && !FormationProtection.prevented(p.level(), FormationProtection.Action.ITEM_USE, t.blockPosition(), p.getUUID()));
        targets.sort(Comparator.comparing((LivingEntity t) -> !bound(t)).thenComparingDouble(p::distanceToSqr));
        int n = Math.min(3, targets.size());
        for (int i = 0; i < n; i++) {
            LivingEntity target = targets.get(i);
            releaseBinding(target);
            target.heal(8);
            p.level().sendParticles(ParticleTypes.HAPPY_VILLAGER, target.getX(), target.getEyeY(), target.getZ(), 8, .3, .3, .3, .02);
        }
        p.sendSystemMessage(Component.translatable("cofire.chime.relief", n), true);
        p.getCooldowns().addCooldown(stack, 360);
        stack.hurtAndBreak(1, p, p.getUsedItemHand() == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
        return stack;
    }
}
