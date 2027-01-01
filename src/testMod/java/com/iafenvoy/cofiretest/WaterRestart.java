package com.iafenvoy.cofiretest;

import com.iafenvoy.cofire.block.StormWindow;
import com.iafenvoy.cofire.block.VeinSite;
import com.iafenvoy.cofire.registry.CofireAttachments;
import com.iafenvoy.cofire.registry.CofireItems;
import com.mojang.authlib.GameProfile;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.Optional;
import java.util.UUID;

final class WaterRestart {
    private static final BlockPos AT = new BlockPos(31, 65, 8);

    static void run(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel level = server.overworld();
        BlockState before = level.getBlockState(AT);
        run(level);
        echo(level, before.isAir() ? 1 : before.is(Blocks.BROWN_TERRACOTTA) ? 2 : 3);
        helper.succeed();
    }

    private static void check(boolean condition, String reason) {
        if (!condition) throw new IllegalStateException("Water restart: " + reason);
    }

    // Each boot uses a different player. The second boot advances the clock by 12100 ticks.
    private static void echo(ServerLevel level, int phase) {
        BlockPos pos = AT.west(5).above(35);
        Holder.Reference<WorldClock> clock = level.registryAccess().get(WorldClocks.OVERWORLD).orElseThrow();
        level.getServer().clockManager().setTotalTicks(clock, 16000);
        if (phase == 1) level.setBlockAndUpdate(pos, Blocks.NOTE_BLOCK.defaultBlockState());
        check(level.getGameTime() < 24000, "expired echo fixture");
        FaunaRestart.withGatherer(level, pos, player -> {
            Item tool = phase == 1 ? Items.LIGHTNING_ROD : Items.STICK;
            player.setItemInHand(InteractionHand.MAIN_HAND, tool.getDefaultInstance());
            NatureChecks.tap(player, pos);
            check(player.getMainHandItem().getCount() == (phase == 1 ? 0 : 1), "echo tool " + phase);
            check(player.getInventory().countItem(CofireItems.NATURE_THUNDER.get()) == (phase == 2 ? 1 : 0), "echo yield " + phase);
            System.out.println("THUNDER_RESTART " + phase + " " + player.getUUID() + " " + level.getGameTime());
        });
    }

    private static void run(ServerLevel level) {
        MinecraftServer server = level.getServer();
        ServerLevelData data = server.getWorldData().overworldData();
        level.getChunkAt(AT.east(8));
        LevelChunk chunk = level.getChunkAt(AT);
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "WaterSurveyor")) {
            @Override
            public void sendSystemMessage(Component message, boolean overlay) {
                System.out.println("WATER_MESSAGE " + level.getGameTime() + " " + message.getString());
            }
        };
        player.setPos(AT.south(2).getCenter());
        player.setShiftKeyDown(true);
        InteractionHand hand = InteractionHand.MAIN_HAND;
        player.setItemInHand(hand, Items.BUCKET.getDefaultInstance());
        Runnable tap = () -> player.gameMode.useItemOn(player, level, player.getMainHandItem(), hand,
                new BlockHitResult(AT.getCenter(), Direction.SOUTH, AT, false));
        Optional<StormWindow> line = chunk.getData(CofireAttachments.WATER_LINE.get());
        Optional<StormWindow> event = chunk.getData(CofireAttachments.DIVERTED.get());
        if (level.getBlockState(AT).isAir()) {
            check(line.isEmpty() && event.isEmpty(), "unexpected existing state");
            CommandSourceStack source = server.createCommandSourceStack().withLevel(level).withPosition(AT.getCenter());
            server.getCommands().performPrefixedCommand(source, "fillbiome ~-6 ~-6 ~-6 ~6 ~6 ~6 minecraft:river");
            check(level.getBiome(AT).is(Biomes.RIVER), "river fixture");
            level.setBlockAndUpdate(AT, Blocks.BROWN_TERRACOTTA.defaultBlockState());
            level.setBlockAndUpdate(AT.above(), Blocks.WATER.defaultBlockState());
            level.setBlockAndUpdate(AT.west(), Blocks.WATER.defaultBlockState());
            tap.run();
            StormWindow sample = chunk.getData(CofireAttachments.WATER_LINE.get()).orElseThrow();
            check(sample.origin().equals(AT) && sample.tick() == level.getGameTime(), "wrong sample");
            System.out.println("WATER_MARKED " + sample);
            return;
        }
        StormWindow sample = line.orElseThrow();
        check(sample.origin().equals(AT), "lost marker");
        Holder.Reference<WorldClock> clock = level.registryAccess().get(WorldClocks.OVERWORLD).orElseThrow();
        server.clockManager().setTotalTicks(clock, 6000);
        if (level.getBlockState(AT).is(Blocks.BROWN_TERRACOTTA)) {
            check(event.isEmpty(), "early event");
            level.setBlockAndUpdate(AT.above(), Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(AT.west(), Blocks.AIR.defaultBlockState());
            System.out.println("WATER_SITE " + level.getBiome(AT) + " sky=" + level.canSeeSky(AT.above()));
            data.setGameTime(sample.tick() + 11999);
            tap.run();
            check(chunk.getData(CofireAttachments.DIVERTED.get()).isEmpty(), "early confirmation");
            data.setGameTime(sample.tick() + 12000);
            tap.run();
            StormWindow diversion = chunk.getData(CofireAttachments.DIVERTED.get()).orElseThrow();
            check(diversion.tick() == sample.tick() + 12000, "wrong diversion time");
            level.setBlockAndUpdate(AT, Blocks.CALCITE.defaultBlockState());
            data.setGameTime(diversion.tick() + 100);
            player.setItemInHand(hand, Items.BRUSH.getDefaultInstance());
            tap.run();
            check(player.getInventory().countItem(CofireItems.NATURE_VEIN.get()) == 1, "salt missing");
            System.out.println("WATER_RESTORED_AND_CLAIMED " + diversion);
            return;
        }
        check(level.getBlockState(AT).is(Blocks.CALCITE), "marker changed");
        StormWindow diversion = event.orElseThrow();
        check(diversion.tick() == sample.tick() + 12000 && diversion.origin().equals(AT), "event mismatch");
        check(VeinSite.DIVERTED.ready(level, AT.east(2)), "cross chunk window missing");
        player.setItemInHand(hand, Items.BRUSH.getDefaultInstance());
        tap.run();
        check(player.getInventory().countItem(CofireItems.NATURE_VEIN.get()) == 0
                && player.getMainHandItem().getDamageValue() == 0, "duplicate salt");
        System.out.println("WATER_NO_DUPLICATE " + diversion);
    }
}
