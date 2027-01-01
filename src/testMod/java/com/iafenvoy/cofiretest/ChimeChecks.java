package com.iafenvoy.cofiretest;

import net.minecraft.server.ServerScoreboard;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.scores.PlayerTeam;

import java.util.ArrayList;
import java.util.UUID;

import static com.iafenvoy.cofire.registry.CofireControlEffects.PIN;

final class ChimeChecks {
    static void relief(ServerLevel world, ServerPlayer player, ItemStack bell) {
        ServerScoreboard board = world.getScoreboard();
        PlayerTeam team = board.addPlayerTeam("chime" + UUID.randomUUID().toString().substring(0, 6));
        ArrayList<LivingEntity> group = new ArrayList<>();
        try {
            board.addPlayerToTeam(player.getScoreboardName(), team);
            for (int i = 0; i < 6; i++) {
                Cow ally = EntityType.COW.create(world, EntitySpawnReason.COMMAND);
                ally.setPos(player.position().add(new double[]{1, 2, 3, 5, 5.1, .5}[i], 0, 0));
                if (!world.addFreshEntity(ally)) throw new AssertionError("chime target spawn");
                group.add(ally);
                if (i < 5) board.addPlayerToTeam(ally.getScoreboardName(), team);
                ally.setHealth(1);
                ally.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 20, i == 1 ? 255 : 1));
                if (i == 0 || i >= 3) ally.addEffect(new MobEffectInstance(PIN, 20, i == 0 ? 1 : 0));
            }
            bell.use(world, player, InteractionHand.MAIN_HAND);
            bell.finishUsingItem(world, player);
            for (int i = 0; i < 6; i++) {
                LivingEntity target = group.get(i);
                if (target.getHealth() != (i == 0 || i == 1 || i == 3 ? 9 : 1) || !target.hasEffect(MobEffects.SLOWNESS)
                        || target.hasEffect(PIN) != (i == 0 || i >= 4)
                        || i == 0 && target.getEffect(PIN).getAmplifier() != 0)
                    throw new AssertionError("chime target " + i + " health " + target.getHealth());
            }
            if (bell.getDamageValue() != 1 || !player.getCooldowns().isOnCooldown(bell))
                throw new AssertionError("chime cost");
        } finally {
            player.stopUsingItem();
            group.forEach(Entity::discard);
            board.removePlayerTeam(team);
        }
    }
}
