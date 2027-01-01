package com.iafenvoy.cofire.world;

import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class WorldAccess {
    private WorldAccess() {
    }

    public static boolean allows(ServerLevel level, Player actor, BlockPos pos, FormationProtection.Action action) {
        return level.mayInteract(actor, pos) && !FormationProtection.prevented(level, action, pos, actor.getUUID());
    }

    public static boolean allows(ServerLevel level, Player actor, BlockPos pos, FormationProtection.Action first,
                                 FormationProtection.Action... additional) {
        if (!allows(level, actor, pos, first)) return false;
        for (FormationProtection.Action action : additional)
            if (FormationProtection.prevented(level, action, pos, actor.getUUID())) return false;
        return true;
    }

    public static boolean clear(Player actor, Vec3 from, Vec3 to) {
        return actor.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, actor))
                .getType() == HitResult.Type.MISS;
    }
}
