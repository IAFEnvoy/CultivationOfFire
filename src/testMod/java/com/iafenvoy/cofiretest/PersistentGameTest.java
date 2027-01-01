package com.iafenvoy.cofiretest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;

/**
 * Run one GameTest in a persistent test world. The process boundary is part of the scenario.
 */
final class PersistentGameTest {
    static void install(IEventBus bus, String world) {
        Consumer<GameTestHelper> body = switch (world) {
            case "natural-survey" -> NaturalSurvey::run;
            case "proof-reload" -> ReloadTrial::run;
            case "land-restart" -> LandRestart::run;
            case "pagoda-restart" -> PagodaRestart::run;
            case "blade-restart" -> BladeRestart::run;
            case "history-restart" -> SettlementHistoryTests::restart;
            case "water-restart" -> WaterRestart::run;
            case "vow-restart" -> VowRestart::run;
            case "fauna-restart" -> FaunaRestart::run;
            case "satchel-restart" -> SatchelRestart::run;
            case "journal-restart" -> JournalRestart::run;
            case "furnace-restart" -> FurnaceRestart::run;
            case "proof-restart" -> RestartTrial::run;
            default -> throw new IllegalArgumentException(world);
        };
        if (!Path.of("").toAbsolutePath().endsWith(Path.of("build", world)))
            throw new IllegalStateException("Wrong test directory for " + world);
        int timeout = world.equals("natural-survey") ? 2800 : 1500;
        Tests.scenario(bus, world, timeout, body);
        NeoForge.EVENT_BUS.addListener(ServerStartedEvent.class, event -> {
            ServerLevel level = event.getServer().overworld();
            Holder.Reference<GameTestInstance> test = level.registryAccess().lookupOrThrow(Registries.TEST_INSTANCE)
                    .get(Identifier.parse("cofire_test:" + world)).orElseThrow();
            GameTestInfo info = new GameTestInfo(test, Rotation.NONE, level, RetryOptions.noRetries());
            // Keep the empty GameTest structure away from the saved fixtures at the origin.
            GameTestRunner runner = GameTestRunner.Builder.fromInfo(List.of(info), level)
                    .newStructureSpawner(new StructureGridSpawner(new BlockPos(512, 224, 512), 1, false)).build();
            runner.start();
            NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, tick -> {
                if (!info.isDone() && tick.getServer().getTickCount() < timeout + 300) return;
                if (!info.hasSucceeded()) throw new IllegalStateException("GameTest failed " + world, info.getError());
                try {
                    Files.writeString(Path.of("gametest.passed"), world);
                } catch (IOException error) {
                    throw new UncheckedIOException(error);
                }
                System.out.println("COFIRE_GAMETEST_PASS " + world);
                tick.getServer().halt(false);
            });
        });
    }
}
