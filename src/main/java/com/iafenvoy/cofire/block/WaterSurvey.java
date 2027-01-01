package com.iafenvoy.cofire.block;

import com.iafenvoy.cofire.alchemy.BrineGathering;
import com.iafenvoy.cofire.registry.CofireAttachments;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.cofire.world.WorldAccess;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import com.iafenvoy.saturn.util.HolderHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.Locale;
import java.util.Optional;

public final class WaterSurvey {
    private static final long SEASON = 72000;

    public static void interact(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !event.getEntity().isShiftKeyDown()) return;
        ItemStack stack = event.getItemStack();
        boolean brush = stack.is(Items.BRUSH);
        if (!brush && !stack.is(Items.BUCKET)) return;
        BlockPos pos = event.getPos();
        if (!event.getLevel().getBlockState(pos).is(brush ? Blocks.CALCITE : Blocks.BROWN_TERRACOTTA)) return;
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
        if (event.getEntity() instanceof ServerPlayer player)
            player.sendSystemMessage(sample(player, pos, brush), true);
    }

    public enum Reading {
        MARK, WAIT, MISSING, EARLY, DONE, CONFIRM, LATE, OTHER;

        public Component message(StormWindow line, long now, Component confirmation) {
            return switch (this) {
                case CONFIRM -> confirmation;
                case OTHER -> Component.translatable("cofire.water_survey.other", line.origin().toShortString());
                case EARLY ->
                        Component.translatable("cofire.water_survey.early", Math.ceilDiv(DELAY - (now - line.tick()), 20));
                default -> hint(this.name().toLowerCase(Locale.ROOT));
            };
        }
    }

    private static final long DELAY = 12000;

    private static Component hint(String key) {
        return Component.translatable("cofire.water_survey." + key);
    }

    public static Reading read(StormWindow line, StormWindow last, BlockPos pos, long now, boolean wet) {
        long season = now / SEASON;
        if (last != null && last.tick() / SEASON >= season) return Reading.DONE;
        boolean marked = line != null && line.tick() / SEASON == season;
        if (marked && !pos.equals(line.origin())) return Reading.OTHER;
        if (wet) {
            if (marked) return Reading.WAIT;
            return now % SEASON >= SEASON - DELAY ? Reading.LATE : Reading.MARK;
        }
        if (!marked) return Reading.MISSING;
        return now - line.tick() < DELAY ? Reading.EARLY : Reading.CONFIRM;
    }

    private static Component sample(ServerPlayer player, BlockPos pos, boolean brush) {
        ServerLevel level = player.level();
        if (level.dimension() != Level.OVERWORLD || !player.isAlive() || !player.gameMode.getGameModeForPlayer().isSurvival()
                || player.getEyePosition().distanceToSqr(pos.getCenter()) > 25 || !WorldAccess.allows(level, player, pos, FormationProtection.Action.INTERACT))
            return hint("denied");
        String biome = HolderHelper.id(level.getBiome(pos)).getPath();
        boolean river = biome.contains("river") || biome.contains("swamp");
        boolean wet = BrineGathering.wet(level, pos);
        boolean dry = (river || biome.contains("badlands") || biome.contains("desert"))
                && pos.getY() <= 76 && !wet
                // Skylight can still reflect water removed this tick, especially just after loading.
                && level.getHeight(Heightmap.Types.MOTION_BLOCKING,
                pos.getX(), pos.getZ()) <= pos.getY() + 1;
        LevelChunk chunk = level.getChunkAt(pos);
        StormWindow last = chunk.getData(CofireAttachments.DIVERTED.get()).orElse(null);
        long now = level.getGameTime();
        boolean covered = level.getFluidState(pos.above()).is(FluidTags.WATER);
        if (brush) {
            if (!dry || covered || Math.floorMod(level.getOverworldClockTime(), 24000) >= 12000) return hint("dry");
            if (last == null || now - last.tick() < 100 || now - last.tick() >= 24000 || pos.distSqr(last.origin()) > 100)
                return hint("absent");
            if (chunk.getData(CofireAttachments.SALT_COLLECTED.get()) == last.tick()) return hint("spent");
            if (!player.getInventory().add(CofireItems.NATURE_VEIN.get().getDefaultInstance())) return hint("full");
            chunk.setData(CofireAttachments.SALT_COLLECTED.get(), last.tick());
            player.getMainHandItem().hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
            return hint("salt");
        }
        if (!(river && wet) && !dry) return hint("site");
        StormWindow line = chunk.getData(CofireAttachments.WATER_LINE.get()).orElse(null);
        WaterSurvey.Reading result = read(line, last, pos, now, covered);
        if (result == Reading.MARK || result == Reading.CONFIRM)
            chunk.setData(result == Reading.MARK ? CofireAttachments.WATER_LINE.get() : CofireAttachments.DIVERTED.get(), Optional.of(new StormWindow(pos.immutable(), now)));
        return result.message(line, now, hint("confirm"));
    }
}
