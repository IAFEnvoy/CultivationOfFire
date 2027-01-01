package com.iafenvoy.cofire.forge;

import com.iafenvoy.cofire.crafting.Workshop;
import com.iafenvoy.cofire.registry.CofireDataComponents;
import com.iafenvoy.cofire.registry.CofireItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Preview is intentionally lost on logout. Only the actual cooling schedule belongs to the workpiece.
 */
public final class Quench {
    // Holding consumes charcoal even when the forecast has not changed.
    private record Forecast(int west, int center, int east, Forge.Strain strain, int tip, int heel, int left, int right,
                            boolean welded, int cracks, int westBurn, int centerBurn, int eastBurn) {
        static Forecast of(Forge f) {
            return new Forecast(f.west(), f.heat(), f.east(), f.strain(), f.tip(), f.heel(), f.left(), f.right(),
                    f.welded(), f.cracks(), f.westBurn(), f.centerBurn(), f.eastBurn());
        }
    }

    private record Preview(GlobalPos bath, Forge.Medium medium, Forecast forecast,
                           UUID batch, long at) {
    }

    private static final Map<Player, Preview> previews = new WeakHashMap<>();

    private static final int CONFIRM_TICKS = 100;

    static boolean previewing(ServerPlayer player, ItemStack work) {
        Preview preview = previews.get(player);
        if (preview == null || !preview.batch.equals(work.get(CofireDataComponents.BATCH.get()))) return false;
        long elapsed = player.level().getGameTime() - preview.at;
        if (elapsed < 0 || elapsed > CONFIRM_TICKS || !preview.bath.dimension().equals(player.level().dimension())) {
            previews.remove(player);
            return false;
        }
        ItemStack tool = player.getMainHandItem();
        return select(tool, false) == preview.medium;
    }

    public static Forge.Medium select(ItemStack tool, boolean sand) {
        if (tool.is(Items.GLASS_BOTTLE)) return Forge.Medium.WATER;
        if (tool.is(CofireItems.OIL.get())) return Forge.Medium.OIL;
        return sand ? Forge.Medium.SAND : Forge.Medium.AIR;
    }

    public static boolean start(Player user, ItemStack work, BlockPos bath, ItemStack tool, boolean sand) {
        if (!(user instanceof ServerPlayer player) || player.isSpectator() || !player.mayBuild()
                || !player.level().hasChunkAt(bath) || !player.level().mayInteract(player, bath)) return false;
        ServerLevel level = player.level();
        Forge state = work.get(CofireDataComponents.STATE.get());
        if (state == null || state.peak() < 60 || state.sealed() || state.inspect() == Forge.Result.SCRAP) return false;
        if (work.has(CofireDataComponents.COOLING.get())) {
            player.sendSystemMessage(Component.translatable("cofire.quench.out", status(state)), true);
            return false;
        }
        Forge.Medium medium = select(tool, sand);
        Forge next = state.cool(medium);
        if (next == state) {
            player.sendSystemMessage(Component.translatable("cofire.quench.limit"));
            return false;
        }
        BlockState block = level.getBlockState(bath);
        if (medium == Forge.Medium.WATER || medium == Forge.Medium.OIL) {
            boolean water = medium == Forge.Medium.WATER;
            if (!block.is(water ? Blocks.WATER_CAULDRON : Blocks.CAULDRON)) {
                player.sendSystemMessage(Component.translatable(water ? "cofire.quench.need_water" : "cofire.quench.need_empty"));
                return false;
            }
            long now = level.getGameTime();
            GlobalPos place = GlobalPos.of(level.dimension(), bath.immutable());
            Forecast forecast = Forecast.of(next);
            Preview prior = previews.get(player);
            UUID batch = Workshop.begin(work);
            if (prior == null || prior.medium != medium || !prior.bath.equals(place) || !prior.forecast.equals(forecast)
                    || !prior.batch.equals(batch) || now < prior.at || now - prior.at > CONFIRM_TICKS) {
                previews.put(player, new Preview(place, medium, forecast, batch, now));
                boolean changed = prior != null && prior.medium == medium && prior.bath.equals(place)
                        && prior.batch.equals(batch) && !prior.forecast.equals(forecast);
                MutableComponent cost = Component.translatable(water ? "cofire.quench.water" : "cofire.quench.oil");
                player.sendSystemMessage(Component.empty(), true);
                player.sendSystemMessage(Component.translatable(changed ? "cofire.quench.updated" : "cofire.quench.preview",
                        cost, status(next)));
                return false;
            }
            if (now - prior.at < 5) return false;
            previews.remove(player);
            if (water) {
                int count = block.getValue(LayeredCauldronBlock.LEVEL);
                BlockState replacement = count == 1 ? Blocks.CAULDRON.defaultBlockState() : block.setValue(LayeredCauldronBlock.LEVEL, count - 1);
                if (!level.setBlockAndUpdate(bath, replacement)) return false;
            } else {
                tool.shrink(1);
                ItemStack bottle = Items.GLASS_BOTTLE.getDefaultInstance();
                player.getInventory().placeItemBackInInventory(bottle, false);
            }
            work.set(CofireDataComponents.STATE.get(), next);
            level.sendParticles(ParticleTypes.CLOUD, bath.getX() + .5, bath.getY() + 1, bath.getZ() + .5, 12, .16, .1, .16, .035);
            level.playSound(null, bath, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, .6f, 1.4f);
            player.sendSystemMessage(Component.translatable("cofire.quench.after", status(next)));
        } else {
            previews.remove(player);
            player.sendSystemMessage(Component.translatable("cofire.quench.next", cooling(sand), status(next)));
        }
        if (work.get(CofireDataComponents.STATE.get()).peak() > 20)
            work.set(CofireDataComponents.COOLING.get(), level.getGameTime() + 20);
        return true;
    }

    public static void advance(ItemStack work, ServerLevel level, boolean sand, Player player) {
        Long due = work.get(CofireDataComponents.COOLING.get());
        if (due == null || level.getGameTime() < due) return;
        Forge current = work.get(CofireDataComponents.STATE.get());
        if (current == null) {
            work.remove(CofireDataComponents.COOLING.get());
            return;
        }
        long now = level.getGameTime();
        int steps = 0;
        boolean finished = false;
        while (due <= now && steps++ < 128) {
            Forge next = current.cool(sand ? Forge.Medium.SAND : Forge.Medium.AIR);
            if (next.equals(current) || next.peak() == 20) {
                current = next;
                finished = true;
                break;
            }
            current = next;
            due += 20;
        }
        work.set(CofireDataComponents.STATE.get(), current);
        if (finished) work.remove(CofireDataComponents.COOLING.get());
        else work.set(CofireDataComponents.COOLING.get(), due <= now ? now + 20 : due);
        if (player instanceof ServerPlayer server) {
            MutableComponent mode = current.peak() < 60 ? Component.translatable(current.stress() == 0 ? "cofire.quench.ready" : "cofire.quench.reheat") : cooling(sand);
            server.sendSystemMessage(mode.append(" · ").append(status(current)), true);
        }
    }

    private static MutableComponent cooling(boolean sand) {
        return Component.translatable(sand ? "cofire.quench.sand" : "cofire.quench.air");
    }

    private static Component status(Forge state) {
        Forge.Strain strain = state.strain();
        return Component.translatable("cofire.quench.status", state.west(), state.heat(), state.east(),
                Component.translatable(strain.flipped() ? "cofire.quench.back" : "cofire.quench.front"),
                strain.west(), strain.center(), strain.east());
    }
}
