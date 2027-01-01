package com.iafenvoy.cofire.item;

import com.iafenvoy.cofire.cultivation.DailyAura;
import com.iafenvoy.cofire.cultivation.RealmAccess;
import com.iafenvoy.cofire.world.WorldAccess;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NonNull;

import java.util.Optional;

public final class ShoreHook extends Item {
    public ShoreHook(Properties properties) {
        super(properties);
    }

    private static boolean allowed(ServerPlayer user, BlockPos at) {
        return WorldAccess.allows(user.level(), user, at, FormationProtection.Action.ATTACK_ENTITY);
    }

    private static void pull(ServerPlayer user, Monster target) {
        if (target.isPassenger() || target.isVehicle() || target.isBlocking()) return;
        ServerLevel world = user.level();
        Vec3 toward = user.position().subtract(target.position()).multiply(1, 0, 1);
        if (toward.lengthSqr() < .01) return;
        Vec3 step = toward.normalize().scale(.125);
        Vec3 origin = target.position();
        int count = 0;
        while (count < 8) {
            Vec3 next = origin.add(step.scale(count + 1));
            AABB swept = target.getBoundingBox().move(step.scale(count)).expandTowards(step);
            if (!world.hasChunksAt(BlockPos.containing(swept.minX, swept.minY, swept.minZ),
                    BlockPos.containing(swept.maxX, swept.maxY, swept.maxZ))
                    || !world.getWorldBorder().isWithinBounds(swept)
                    || !allowed(user, BlockPos.containing(next)) || !world.noCollision(target, swept)) break;
            count++;
        }
        if (count > 0) target.teleportTo(origin.x + step.x * count, origin.y, origin.z + step.z * count);
    }

    @Override
    public @NonNull InteractionResult use(@NonNull Level level, @NonNull Player player, @NonNull InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!(player instanceof ServerPlayer user)) return InteractionResult.SUCCESS;
        ItemStack blade = user.getMainHandItem();
        if (!user.isAlive() || user.isSpectator() || user.getCooldowns().isOnCooldown(blade))
            return InteractionResult.FAIL;
        if (user.isShiftKeyDown()) return WeaponRepair.mend(user);
        Vec3 eye = user.getEyePosition();
        Vec3 end = eye.add(user.getLookAngle().scale(2));
        Monster target = null;
        double nearest = Double.MAX_VALUE;
        for (Monster mob : level.getEntitiesOfClass(Monster.class, user.getBoundingBox().inflate(2))) {
            if (!mob.isAlive() || user.distanceTo(mob) > 2 || user.isAlliedTo(mob) || !user.hasLineOfSight(mob))
                continue;
            Optional<Vec3> hit = mob.getBoundingBox().clip(eye, end);
            if (hit.isPresent() && eye.distanceToSqr(hit.get()) < nearest) {
                nearest = eye.distanceToSqr(hit.get());
                target = mob;
            }
        }
        if (target == null || !allowed(user, target.blockPosition())) {
            user.sendSystemMessage(Component.translatable("cofire.hook.aim"), true);
            return InteractionResult.FAIL;
        }
        if (RealmAccess.current(user) == null || !DailyAura.pay(user, 2)) {
            user.sendSystemMessage(Component.translatable("cofire.hook.cost"), true);
            return InteractionResult.FAIL;
        }
        if (!target.hurtServer(user.level(), user.damageSources().playerAttack(user), 4)) {
            DailyAura.refund(user, 2);
            return InteractionResult.FAIL;
        }
        user.getCooldowns().addCooldown(blade, 140);
        blade.hurtAndBreak(1, user, EquipmentSlot.MAINHAND);
        if (target.isAlive()) pull(user, target);
        return InteractionResult.SUCCESS;
    }
}
