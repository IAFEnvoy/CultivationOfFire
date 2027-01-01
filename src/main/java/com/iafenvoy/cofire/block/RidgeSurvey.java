package com.iafenvoy.cofire.block;

import com.iafenvoy.cofire.registry.CofireAttachments;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.cofire.world.WorldAccess;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.Optional;

public final class RidgeSurvey {
    private static final long SEASON = 72000;

    public enum Rite {
        METEOR("meteor", CofireAttachments.METEOR_WINDOW, CofireAttachments.METEOR_SEASON), FAULT("fault", CofireAttachments.FAULT_WINDOW, CofireAttachments.FAULT_SEASON);

        final String key;
        public final DeferredHolder<AttachmentType<?>, AttachmentType<Optional<StormWindow>>> last;
        private final DeferredHolder<AttachmentType<?>, AttachmentType<Long>> used;

        Rite(String key, DeferredHolder<AttachmentType<?>, AttachmentType<Optional<StormWindow>>> last,
             DeferredHolder<AttachmentType<?>, AttachmentType<Long>> used) {
            this.key = key;
            this.last = last;
            this.used = used;
        }

        private boolean harvestTime(Level level) {
            long time = Math.floorMod(level.getOverworldClockTime(), 24000);
            return this == FAULT || time >= 13000 && time < 23000;
        }

        public boolean ready(Level level, BlockPos pos) {
            return this.harvestTime(level) && StormWindow.nearby(level, pos, this.last.get(), 24000);
        }
    }

    public static void survey(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !event.getEntity().isShiftKeyDown()) return;
        ItemStack stack = event.getItemStack();
        boolean lantern = stack.is(Items.LANTERN);
        Rite rite;
        if (stack.is(Items.AMETHYST_SHARD)) rite = Rite.FAULT;
        else if (lantern || stack.is(Items.FIRE_CHARGE)) rite = Rite.METEOR;
        else return;
        Block target = rite == Rite.FAULT ? Blocks.CHISELED_DEEPSLATE : Blocks.CRYING_OBSIDIAN;
        if (!event.getLevel().getBlockState(event.getPos()).is(target)) return;
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
        if (event.getEntity() instanceof ServerPlayer player)
            player.sendSystemMessage(Component.translatable("cofire." + rite.key + "." + attempt(player, event.getPos(), rite, lantern)));
    }

    private static String attempt(ServerPlayer player, BlockPos pos, Rite rite, boolean lantern) {
        ServerLevel level = player.level();
        if (!player.isAlive() || !player.gameMode.getGameModeForPlayer().isSurvival()
                || player.getEyePosition().distanceToSqr(pos.getCenter()) > 25 || !WorldAccess.allows(level, player, pos, FormationProtection.Action.INTERACT))
            return "denied";
        boolean mountain = rite == Rite.FAULT && level.getBiome(pos).is(BiomeTags.IS_MOUNTAIN);
        if (level.dimension() != Level.OVERWORLD || (!mountain && pos.getY() < 88) || !level.canSeeSky(pos.above())
                || level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) > pos.getY() + 1)
            return "site";
        if (lantern && !rite.harvestTime(level)) return "daylight";
        if (!lantern && rite == Rite.METEOR && !VeinSite.night(level.getOverworldClockTime())) return "site";
        LevelChunk chunk = level.getChunkAt(pos);
        long now = level.getGameTime(), season = now / SEASON;
        if (lantern) {
            StormWindow meteor = chunk.getData(rite.last.get()).orElse(null);
            if (meteor == null || pos.distSqr(meteor.origin()) > 100 || now - meteor.tick() >= 24000) return "absent";
            if (now - meteor.tick() < 100) return "settling";
            if (chunk.getData(CofireAttachments.METEOR_COLLECTED.get()) == meteor.tick()) return "empty";
            if (!player.getInventory().add(CofireItems.NATURE_SKY.get().getDefaultInstance())) return "full";
            chunk.setData(CofireAttachments.METEOR_COLLECTED.get(), meteor.tick());
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 12, 0.2, 0.2, 0.2, 0.02);
            return "caught";
        }
        if (player.getData(rite.used.get()) >= season || chunk.getData(rite.last.get()).filter(
                last -> last.tick() / SEASON >= season || now - last.tick() < 24000).isPresent()) return "spent";
        chunk.setData(rite.last.get(), Optional.of(new StormWindow(pos.immutable(), now)));
        player.setData(rite.used.get(), season);
        player.getMainHandItem().shrink(1);
        level.sendParticles(rite == Rite.FAULT ? ParticleTypes.CRIT : ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 1.5, pos.getZ() + 0.5, 32, 0.4, 0.7, 0.4, 0.04);
        return "success";
    }
}
