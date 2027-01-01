package com.iafenvoy.cofire.forge;

import com.iafenvoy.cofire.registry.CofireBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * The stick points at four valve columns. Draw the sections they reach, independent of the anvil grid.
 */
public final class ForgeAim {
    private static final DustParticleOptions HIGH = new DustParticleOptions(0xff8542, .34f);
    private static final DustParticleOptions LOW = new DustParticleOptions(0xffd878, .34f);
    private static final DustParticleOptions HOLD = new DustParticleOptions(0x6cf8ce, .34f);
    private static final DustParticleOptions OFF = new DustParticleOptions(0xafbcde, .34f);

    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.screen != null || mc.isPaused() || mc.player.tickCount % 3 != 0
                || !mc.player.getMainHandItem().is(Items.STICK)
                || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
        BlockPos pos = hit.getBlockPos();
        if (!mc.level.getBlockState(pos).is(CofireBlocks.FORGE_BENCH.get())) return;
        Forge.Zone zone = ForgeBench.target(hit.getLocation().x - pos.getX());
        Forge.Wind mode = ForgeBench.vent(hit.getDirection(), hit.getLocation().z - pos.getZ());
        DustParticleOptions color = switch (mode) {
            case HIGH -> HIGH;
            case LOW -> LOW;
            case HOLD -> HOLD;
            case CLOSED -> OFF;
        };
        for (int i = 0; i < 3; i++) {
            if (mode != Forge.Wind.CLOSED && zone != Forge.Zone.ALL && i != zone.ordinal()) continue;
            for (int dot = 0; dot < 5; dot++)
                mc.level.addParticle(color, pos.getX() + .07 + i / 3.0 + dot * .046,
                        pos.getY() + 1.035, pos.getZ() + .96, 0, 0, 0);
        }
    }
}
