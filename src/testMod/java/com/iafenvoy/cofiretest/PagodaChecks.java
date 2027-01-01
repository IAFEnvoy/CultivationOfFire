package com.iafenvoy.cofiretest;

import com.iafenvoy.cofire.registry.CofireItems;
import net.minecraft.server.ServerScoreboard;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.UUID;

import static com.iafenvoy.cofire.registry.CofireControlEffects.SILENCE;
import static net.minecraft.world.InteractionHand.MAIN_HAND;

final class PagodaChecks {
    static void guard(ServerLevel world, ServerPlayer smith, ItemStack tower) {
        ServerScoreboard board = world.getScoreboard();
        PlayerTeam team = board.addPlayerTeam("tower" + UUID.randomUUID().toString().substring(0, 6));
        Cow cow = EntityType.COW.create(world, EntitySpawnReason.COMMAND);
        Vec3 edge = smith.position().add(4, 0, 0);
        cow.setPos(edge);
        try {
            if (!world.addFreshEntity(cow)) throw new AssertionError("pagoda spawn");
            board.addPlayerToTeam(smith.getScoreboardName(), team);
            board.addPlayerToTeam(cow.getScoreboardName(), team);
            Runnable renew = () -> {
                for (int i = 0; i < 340; i++) smith.getCooldowns().tick();
                tower.use(world, smith, MAIN_HAND);
            };
            tower.use(world, smith, MAIN_HAND);
            if (tower.getDamageValue() != 1 || !smith.getCooldowns().isOnCooldown(tower))
                throw new AssertionError("pagoda cost");
            cow.addEffect(new MobEffectInstance(SILENCE, 70));
            if (!cow.hasEffect(SILENCE) || cow.getEffect(SILENCE).getDuration() != 30)
                throw new AssertionError("70 to 30");
            cow.removeEffect(SILENCE);
            cow.addEffect(new MobEffectInstance(SILENCE, 20));
            if (!cow.hasEffect(SILENCE)) throw new AssertionError("only first silence");
            cow.removeEffect(SILENCE);
            renew.run();
            cow.addEffect(new MobEffectInstance(SILENCE, 40));
            if (cow.hasEffect(SILENCE)) throw new AssertionError("40 to zero");
            renew.run();
            cow.setPos(edge.add(.01, 0, 0));
            cow.addEffect(new MobEffectInstance(SILENCE, 30));
            if (!cow.hasEffect(SILENCE)) throw new AssertionError("outside pagoda");
            cow.removeEffect(SILENCE);
            cow.setPos(edge);
            renew.run();
            cow.setPos(smith.position().add(2, 0, 0));
            smith.setShiftKeyDown(true);
            ItemStack flag = CofireItems.G_SILENCE.get().getDefaultInstance();
            smith.setItemInHand(MAIN_HAND, flag);
            flag.use(world, smith, MAIN_HAND);
            for (int i = 0; i < 3; i++)
                NeoForge.EVENT_BUS.post(
                        new PlayerTickEvent.Post(smith));
            if (!smith.hasEffect(SILENCE) || cow.hasEffect(SILENCE)) throw new AssertionError("repeated banner pulse");
        } finally {
            cow.discard();
            board.removePlayerTeam(team);
        }
    }
}
