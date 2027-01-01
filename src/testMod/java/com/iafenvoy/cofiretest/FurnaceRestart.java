package com.iafenvoy.cofiretest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

final class FurnaceRestart {
    private static final BlockPos FIRE = new BlockPos(4111, 160, 4104);

    static void run(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos active = new BlockPos(40, 145, 36);
        BlockPos marker = new BlockPos(8, 100, 8);
        Block gold = Blocks.GOLD_BLOCK;
        boolean legacy = level.getBlockState(marker).is(Blocks.DIAMOND_BLOCK);
        if (legacy || level.getBlockState(marker).is(Blocks.EMERALD_BLOCK)) {
            level.setChunkForced(2, 2, true);
            helper.runAfterDelay(240, () -> {
                for (int size = 1; size <= 2; size++)
                    AlchemyExpansionTests.upgradeStill(level, active.above((size - 1) * 10), size, legacy);
                level.setBlockAndUpdate(marker, Blocks.EMERALD_BLOCK.defaultBlockState());
                level.setChunkForced(2, 2, false);
                System.out.println(legacy ? "PUBLIC_BREWS_COLLECTED sizes=1,2" : "PRIVATE_BREWS_RESTORED sizes=1,2");
                helper.succeed();
            });
            return;
        }
        if (level.getBlockState(marker).is(gold)) {
            AlchemyExpansionTests.resumeHotWork(level, active.above(20));
            level.setChunkForced(2, 2, true);
            AlchemyExpansionTests.inspectPair(level, FIRE);
            helper.runAfterDelay(2, () -> {
                AlchemyExpansionTests.verifyPair(level, FIRE);
                System.out.println("FURNACE_RESTORED no duplicate loot, remnants cleared, glass and water intact");
            });
            helper.runAfterDelay(240, () -> {
                AlchemyExpansionTests.storedWork(level, active.above(20), true);
                AlchemyExpansionTests.forgeTransfer(level, active.above(40), true);
                AlchemyExpansionTests.restartRacks(level, active.above(55), true);
                AlchemyExpansionTests.restartWine(level, active, 2, true);
                AlchemyExpansionTests.restartWine(level, active.above(10), 1, true);
                AlchemyExpansionTests.activeFurnaces(level, active, 2, true, true);
                AlchemyExpansionTests.activeFurnaces(level, active.above(10), 1, true);
                AlchemyExpansionTests.commissionedFurnaces(level, active.below(10), true);
                level.setChunkForced(2, 2, false);
                System.out.println("ACTIVE_RESTORED owner, pills, still timer and full inventory");
                helper.succeed();
            });
        } else {
            AlchemyExpansionTests.installPair(level, FIRE);
            helper.runAfterDelay(400, () -> {
                AlchemyExpansionTests.tearDownPair(level, FIRE);
                level.getChunk(active);
                AlchemyExpansionTests.storedWork(level, active.above(20), false);
                AlchemyExpansionTests.forgeTransfer(level, active.above(40), false);
                AlchemyExpansionTests.activeFurnaces(level, active, 2, false);
                AlchemyExpansionTests.activeFurnaces(level, active.above(10), 1, false);
                AlchemyExpansionTests.restartRacks(level, active.above(55), false);
                AlchemyExpansionTests.restartWine(level, active, 2, false);
                AlchemyExpansionTests.restartWine(level, active.above(10), 1, false);
                AlchemyExpansionTests.commissionedFurnaces(level, active.below(10), false);
                level.setBlockAndUpdate(marker, gold.defaultBlockState());
                System.out.println("FURNACE_PENDING east unloaded after teardown");
                helper.succeed();
            });
        }
    }
}
