package com.iafenvoy.cofire.item;

import com.iafenvoy.cofire.cultivation.DailyAura;
import com.iafenvoy.cofire.cultivation.RealmAccess;
import com.iafenvoy.cofire.registry.CofireControlEffects;
import com.iafenvoy.cofire.registry.tag.CofireRealmStageTags;
import com.iafenvoy.cofire.world.WorldAccess;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NonNull;

import java.util.Optional;

public final class SpiderBow extends Item {
    public SpiderBow(Properties properties) {
        super(properties);
    }

    @Override
    public @NonNull InteractionResult use(@NonNull Level level, @NonNull Player player, @NonNull InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        ItemStack stack = p.getMainHandItem();
        if (!p.isAlive() || p.isSpectator() || p.getCooldowns().isOnCooldown(stack)) return InteractionResult.FAIL;
        if (p.isShiftKeyDown()) return WeaponRepair.mend(p);
        if (!RealmAccess.matches(p, CofireRealmStageTags.SPIDER_BOW)) {
            p.sendSystemMessage(Component.translatable("cofire.stringing.realm"), true);
            return InteractionResult.FAIL;
        }
        Vec3 eye = p.getEyePosition();
        Vec3 dir = p.getLookAngle();
        Vec3 end = eye.add(dir.scale(10));
        double range = 10;
        Monster target = null;
        for (Monster mob : level.getEntitiesOfClass(Monster.class, p.getBoundingBox().expandTowards(dir.scale(10)).inflate(1))) {
            if (!mob.isAlive() || p.isAlliedTo(mob)) continue;
            Optional<Vec3> hit = mob.getBoundingBox().clip(eye, end);
            if (hit.isEmpty()) continue;
            double distance = eye.distanceTo(hit.get());
            if (distance <= range && WorldAccess.clear(p, eye, hit.get())) {
                target = mob;
                range = distance;
            }
        }
        if (target == null || !level.mayInteract(p, target.blockPosition()) || FormationProtection.prevented(
                p.level(), FormationProtection.Action.ATTACK_ENTITY, target.blockPosition(), p.getUUID())) {
            p.sendSystemMessage(Component.translatable("cofire.stringing.aim"), true);
            return InteractionResult.FAIL;
        }
        if (!DailyAura.pay(p, 2)) {
            p.sendSystemMessage(Component.translatable("cofire.stringing.realm"), true);
            return InteractionResult.FAIL;
        }
        Arrow arrow = new Arrow(level, p,
                Items.ARROW.getDefaultInstance(), stack);
        if (!target.hurtServer(p.level(), p.damageSources().arrow(arrow, p), 7)) {
            DailyAura.refund(p, 2);
            return InteractionResult.FAIL;
        }
        p.getCooldowns().addCooldown(stack, 160);
        stack.hurtAndBreak(1, p, EquipmentSlot.MAINHAND);
        level.playSound(null, p.blockPosition(), SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 1, 1);
        for (double i = .5; i < range; i += .4) {
            Vec3 point = eye.add(dir.scale(i));
            p.level().sendParticles(ParticleTypes.CRIT, point.x, point.y, point.z, 1, 0, 0, 0, 0);
        }
        Vec3 flat = dir.multiply(1, 0, 1).normalize();
        Vec3 edge = target.getBoundingBox().getCenter().add(flat.scale(target.getBbWidth() / 2));
        if (target.isAlive() && flat.lengthSqr() > 0 && !WorldAccess.clear(p, edge, edge.add(flat))) {
            target.setDeltaMovement(target.getDeltaMovement().multiply(0, 1, 0));
            target.hurtMarked = true;
            target.addEffect(new MobEffectInstance(CofireControlEffects.PIN, 20), p);
        }
        return InteractionResult.SUCCESS;
    }
}
