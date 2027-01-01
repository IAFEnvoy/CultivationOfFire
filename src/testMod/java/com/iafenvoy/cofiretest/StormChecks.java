package com.iafenvoy.cofiretest;

import com.iafenvoy.cofire.block.StormWindow;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

public final class StormChecks {
    public static void run(ServerLevel level, BlockPos vein) {
        long now = level.getGameTime();
        BlockPos origin = (vein.getX() & 15) < 8 ? vein.west(10) : vein.east(10);
        for (int age : new int[]{99, 100, 2399, 2400, 100}) {
            StormWindow.record(level, origin, now - age);
            boolean open = age >= 100 && age < 2400;
            if (StormWindow.ready(level, vein) != open || StormWindow.ready(level, vein.above()))
                throw new IllegalStateException("lightning radius or cooldown " + age);
        }
    }
}
