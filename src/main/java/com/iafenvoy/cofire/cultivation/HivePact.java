package com.iafenvoy.cofire.cultivation;

import com.iafenvoy.cofire.registry.CofireAttachments;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.cofire.world.WorldAccess;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public final class HivePact {
    public record Pact(String owner, long season, long position) {
        public static final Codec<Pact> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("owner").forGetter(Pact::owner),
                Codec.LONG.fieldOf("season").forGetter(Pact::season),
                Codec.LONG.fieldOf("position").forGetter(Pact::position)).apply(i, Pact::new));
    }

    // The pact follows the hive entity. A replaced box cannot bypass the site's seasonal limit.

    private static void tell(ServerPlayer player, String key, Object... args) {
        player.sendSystemMessage(Component.translatable("cofire.hive." + key, args));
    }

    private static boolean flowers(Level world, BlockPos pos) {
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-4, -4, -4), pos.offset(4, 4, 4)))
            if (at.distSqr(pos) <= 16 && world.hasChunkAt(at) && world.getBlockState(at).is(BlockTags.FLOWERS))
                return true;
        return false;
    }

    public static void use(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !event.getEntity().isShiftKeyDown()
                || event.getEntity() instanceof FakePlayer || event.getLevel().dimension() != Level.OVERWORLD) return;
        ItemStack tool = event.getItemStack();
        boolean sign = tool.is(Items.HONEYCOMB);
        if (!sign && !tool.is(Items.BRUSH)) return;
        BlockPos pos = event.getPos();
        BlockState state = event.getLevel().getBlockState(pos);
        if (!state.is(Blocks.BEEHIVE)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!(event.getEntity() instanceof ServerPlayer p) || !p.gameMode.getGameModeForPlayer().isSurvival()
                || !p.isAlive() || !p.mayBuild() || p.getEyePosition().distanceToSqr(pos.getCenter()) > 25) return;
        ServerLevel world = p.level();
        if (!WorldAccess.allows(world, p, pos, FormationProtection.Action.INTERACT))
            return;
        BlockEntity hive = world.getBlockEntity(pos);
        if (hive == null) return;
        long season = world.getGameTime() / 72000;
        LevelChunk chunk = world.getChunkAt(pos);
        Map<String, Long> claims = chunk.getData(CofireAttachments.HIVE_CLAIMS.get());
        String key = Long.toString(pos.asLong());
        if (claims.getOrDefault(key, -1L) >= season) {
            if (sign || !PollenTrail.show(p, pos, season)) tell(p, "spent");
            return;
        }
        Optional<Pact> pact = hive.getData(CofireAttachments.HIVE_PACT.get()).filter(c -> c.season == season && c.position == pos.asLong());
        if (pact.isPresent() && !pact.get().owner.equals(p.getStringUUID())) {
            tell(p, "owner");
            return;
        }
        int honey = state.getValue(BeehiveBlock.HONEY_LEVEL);
        if (!flowers(world, pos)) {
            tell(p, "flower");
            return;
        }
        if (sign) {
            if (pact.isPresent()) {
                tell(p, "wait", honey);
                return;
            }
            if (honey != 0) {
                tell(p, "empty");
                return;
            }
            hive.setData(CofireAttachments.HIVE_PACT.get(), Optional.of(new Pact(p.getStringUUID(), season, pos.asLong())));
            hive.setChanged();
            tool.consume(1, p);
            tell(p, "signed");
            return;
        }
        if (pact.isEmpty()) {
            tell(p, "missing");
            return;
        }
        if (honey < 5) {
            tell(p, "wait", honey);
            return;
        }
        if (!world.setBlockAndUpdate(pos, state.setValue(BeehiveBlock.HONEY_LEVEL, 0))) return;
        hive.removeData(CofireAttachments.HIVE_PACT.get());
        hive.setChanged();
        HashMap<String, Long> next = new HashMap<>(claims);
        next.values().removeIf(last -> last < season);
        next.put(key, season);
        chunk.setData(CofireAttachments.HIVE_CLAIMS.get(), Map.copyOf(next));
        tool.hurtAndBreak(1, p, EquipmentSlot.MAINHAND);
        ItemStack bread = CofireItems.BEE_BREAD.get().getDefaultInstance();
        p.getInventory().placeItemBackInInventory(bread, false);
        tell(p, "done");
        MonthlyStudy.witnessHive(p);
        PollenTrail.discover(p, pos, season);
    }
}
