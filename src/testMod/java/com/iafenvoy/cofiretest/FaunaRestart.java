package com.iafenvoy.cofiretest;

import com.iafenvoy.cofire.registry.CofireItems;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.cow.MushroomCow;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ServerLevelData;

import java.util.UUID;
import java.util.function.Consumer;

final class FaunaRestart {
    private static final BlockPos AT = new BlockPos(8, 100, 8);
    private static final UUID RESCUED = new UUID(43, 1), WOUNDED = new UUID(43, 2), FRESH = new UUID(43, 3);
    private static int ticks;

    static void run(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.setChunkForced(0, 0, true);
        level.getChunkAt(AT);
        helper.onEachTick(() -> {
            if (++ticks < 20) return;
            if (!level.getBlockState(AT.below()).isAir() && level.getEntity(FRESH) == null) {
                check(ticks < 200, "animals did not reload");
                return;
            }
            run(level);
            helper.succeed();
        });
    }

    private static void check(boolean ok, String reason) {
        if (!ok) throw new IllegalStateException("Fauna restart: " + reason);
    }

    private static LivingEntity spawn(ServerLevel level, UUID id, int offset) {
        MushroomCow cow = EntityType.MOOSHROOM.create(level, EntitySpawnReason.COMMAND);
        cow.setUUID(id);
        cow.setPos(AT.offset(offset, 0, 0).getBottomCenter());
        cow.setNoAi(true);
        cow.setPersistenceRequired();
        cow.setHealth(4);
        check(level.addFreshEntity(cow), "spawn");
        return cow;
    }

    private static void run(ServerLevel level) {
        withGatherer(level, AT, player -> test(level, player));
    }

    static void withGatherer(ServerLevel level, BlockPos site, Consumer<ServerPlayer> work) {
        MinecraftServer server = level.getServer();
        TestSession session = TestSession.open(level, new GameProfile(UUID.randomUUID(), "Gatherer"));
        ServerPlayer player = session.player();
        EmbeddedChannel channel = session.channel();
        try {
            player.connection.markClientLoaded();
            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            player.setPos(site.south(2).getBottomCenter());
            player.setShiftKeyDown(true);
            work.accept(player);
        } finally {
            channel.finishAndReleaseAll();
        }
    }

    private static void test(ServerLevel level, ServerPlayer player) {
        MinecraftServer server = level.getServer();
        ServerLevelData data = server.getWorldData().overworldData();
        InteractionHand hand = InteractionHand.MAIN_HAND;
        ItemStack salve = new ItemStack(CofireItems.POULTICE_0.get(), 4);
        player.setItemInHand(hand, salve);
        Pig pig = EntityType.PIG.create(level, EntitySpawnReason.COMMAND);
        pig.setPos(AT.getBottomCenter());
        BlockState floor = level.getBlockState(AT.below());
        if (floor.isAir()) {
            CommandSourceStack source = server.createCommandSourceStack().withLevel(level).withPosition(AT.getCenter());
            server.getCommands().performPrefixedCommand(source, "fillbiome ~-6 ~-6 ~-6 ~6 ~6 ~6 minecraft:forest");
            for (BlockPos pos : BlockPos.betweenClosed(AT.offset(-3, -1, -3), AT.offset(3, -1, 3)))
                level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
            LivingEntity first = spawn(level, RESCUED, -1);
            LivingEntity second = spawn(level, WOUNDED, 1);
            spawn(level, FRESH, 0);
            check(second.hurtServer(level, level.damageSources().playerAttack(player), 1), "wound");
            FaunaChecks.touch(player, first);
            check(first.getHealth() == 8 && salve.getCount() == 3, "rescue");
            pig.hurtServer(level, level.damageSources().playerAttack(player), 100);
            check(player.getInventory().countItem(CofireItems.BEAST_BOAR_B.get()) == 1, "hunt");
            System.out.println("FAUNA_MARKED " + level.getGameTime());
            return;
        }
        LivingEntity first = (LivingEntity) level.getEntity(RESCUED);
        LivingEntity second = (LivingEntity) level.getEntity(WOUNDED);
        LivingEntity third = (LivingEntity) level.getEntity(FRESH);
        check(first.getHealth() == 8 && second.getHealth() == 3, "persisted health");
        boolean middle = floor.is(Blocks.STONE);
        check(middle || floor.is(Blocks.CALCITE), "unknown phase");
        check(level.getGameTime() / 72000 == (middle ? 0 : 1), "clock");
        FaunaChecks.touch(player, third);
        check(salve.getCount() == 4, "chunk quota after reload");
        data.setGameTime(middle ? 72000 : 144000);
        FaunaChecks.touch(player, first);
        FaunaChecks.touch(player, second);
        check(salve.getCount() == 4 && first.getHealth() == 8 && second.getHealth() == 3, "care lock");
        FaunaChecks.touch(player, third);
        check(salve.getCount() == (middle ? 3 : 4) && third.getHealth() == 8, "second rescue");
        ItemStack brush = Items.BRUSH.getDefaultInstance();
        player.setItemInHand(hand, brush);
        FaunaChecks.touch(player, pig);
        check(brush.getDamageValue() == (middle ? 0 : 1), "hunt rest");
        if (middle) {
            level.setBlockAndUpdate(AT.below(), Blocks.CALCITE.defaultBlockState());
            System.out.println("FAUNA_RESTORED " + level.getGameTime());
        } else {
            check(player.getInventory().countItem(CofireItems.BEAST_BOAR_A.get()) == 1, "recovery");
            System.out.println("FAUNA_RECOVERED " + level.getGameTime());
        }
    }
}
