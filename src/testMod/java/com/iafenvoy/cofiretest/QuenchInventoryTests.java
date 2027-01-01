package com.iafenvoy.cofiretest;

import com.iafenvoy.cofire.forge.Forge;
import com.iafenvoy.cofire.forge.Quench;
import com.iafenvoy.cofire.registry.CofireDataComponents;
import com.iafenvoy.cofire.registry.CofireItems;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

import java.util.List;
import java.util.UUID;

final class QuenchInventoryTests {

    static void run(GameTestHelper helper) {
        Forge billet = Forge.NEW;
        for (int i = 0; i < 6; i++) billet = billet.apply(Forge.Move.HEAT);
        Forge reserved = billet.apply(Forge.Move.WELD).apply(Forge.Move.PRESS_RIGHT)
                .apply(Forge.Move.RELIEVE).apply(Forge.Move.PRESS_LEFT).flip();
        if (reserved.cool(Forge.Medium.WATER).stress() != 0 || reserved.flip().cool(Forge.Medium.WATER).stress() == 0)
            throw new IllegalStateException("Water quench must compensate strain only on the prepared face");

        ServerLevel level = helper.getLevel();
        BlockPos bath = helper.absolutePos(new BlockPos(2, 1, 2));
        level.setBlockAndUpdate(bath, Blocks.CAULDRON.defaultBlockState());
        FakePlayer player = FakePlayerFactory.get(level,
                new GameProfile(UUID.randomUUID(), "FullPackSmith"));
        player.setPos(bath.getCenter().add(0, 1, 0));

        ItemStack work = CofireItems.BILLET.get().getDefaultInstance();
        work.set(CofireDataComponents.STATE.get(), new Forge(620, 5, 7, 0, 0, 12, 0, 0, true, false));
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++)
            player.getInventory().setItem(slot, Items.COBBLESTONE.getDefaultInstance());
        player.getInventory().setItem(player.getInventory().getSelectedSlot(), work);
        player.setItemInHand(InteractionHand.OFF_HAND, CofireItems.OIL.get().getDefaultInstance());

        ItemStack held = player.getMainHandItem();
        if (Quench.start(player, held, bath, player.getOffhandItem(), false))
            throw new IllegalStateException("oil quench preview must require confirmation");
        helper.runAfterDelay(6, () -> {
            if (!Quench.start(player, held, bath, player.getOffhandItem(), false))
                throw new IllegalStateException("oil quench confirmation was not accepted");
            if (!player.getOffhandItem().isEmpty()) throw new IllegalStateException("oil was not consumed");
            List<ItemEntity> bottles = level.getEntitiesOfClass(ItemEntity.class,
                    new AABB(bath).inflate(2), entity -> entity.getItem().is(Items.GLASS_BOTTLE));
            if (bottles.size() != 1 || bottles.getFirst().getItem().getCount() != 1)
                throw new IllegalStateException("full inventory lost the returned bottle");
            ItemStack restored = held.copy();
            Forge before = restored.get(CofireDataComponents.STATE.get());
            restored.set(CofireDataComponents.COOLING.get(), level.getGameTime() - 40);
            Quench.advance(restored, level, false, null);
            Forge expected = before;
            for (int i = 0; i < 3; i++) expected = expected.cool(Forge.Medium.AIR);
            if (!expected.equals(restored.get(CofireDataComponents.STATE.get())))
                throw new IllegalStateException("cooling did not catch up after saved chunk was unloaded");
            helper.succeed();
        });
    }
}
