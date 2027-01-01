package com.iafenvoy.cofiretest;

import com.iafenvoy.mxt.data.aura.Aura;
import com.iafenvoy.mxt.item.SpiritStoneItem;
import com.iafenvoy.mxt.registry.MxtItems;
import com.iafenvoy.mxt.runtime.cultivation.ItemAuraService;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;

import java.util.function.Consumer;

import static com.iafenvoy.cofiretest.Tests.item;
import static net.minecraft.world.InteractionHand.MAIN_HAND;

final class CellTests {

    static void check(boolean ok, String why) {
        if (!ok) throw new IllegalStateException("cell " + why);
    }

    static void run(GameTestHelper h) {
        ServerLevel world = h.getLevel();
        BlockPos table = h.absolutePos(new BlockPos(2, 1, 2));
        BlockPos mill = table.west();

        Tests.room(world, table, Direction.EAST);
        TestSession session = TestSession.scribe(world, table);
        ServerPlayer p = session.player();
        EmbeddedChannel channel = session.channel();

        p.setShiftKeyDown(true);
        world.setBlockAndUpdate(mill, Blocks.GRINDSTONE.defaultBlockState());
        world.setBlockAndUpdate(table, Blocks.SMITHING_TABLE.defaultBlockState());
        Consumer<BlockPos> tap = pos -> p.gameMode.useItemOn(p, world, p.getMainHandItem(), MAIN_HAND,
                new BlockHitResult(pos.getCenter(), Direction.UP, pos, false));
        Item ore = BuiltInRegistries.ITEM.getOptional(Identifier.parse("mxt:spirit_stone_ore")).orElseThrow();
        SingleRecipeInput input = new SingleRecipeInput(new ItemStack(ore));
        ItemStack output = world.getServer().getRecipeManager().getRecipeFor(RecipeType.SMELTING, input, world)
                .orElseThrow().value().assemble(input);
        check(output.is(item("shard")) && output.getCount() == 1, "ore smelt");
        ItemStack stone = new ItemStack(MxtItems.SPIRIT_STONE.get(), 2);
        Holder<Aura> aura = ItemAuraService.type(world.registryAccess(), stone).orElseThrow();
        SpiritStoneItem.setStoredPerItem(stone, aura, 99);
        p.setItemInHand(MAIN_HAND, stone);
        tap.accept(mill);
        Inventory inv = p.getInventory();
        check(stone.getCount() == 2 && inv.countItem(item("shard")) == 0, "reject partial");
        SpiritStoneItem.setStoredPerItem(stone, aura, 100);
        tap.accept(mill);
        check(stone.getCount() == 1 && inv.countItem(item("shard")) == 10, "grind");
        inv.setSelectedSlot(1);
        check(p.getMainHandItem().is(item("shard")), "shard slot");
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(item("clay"), 2));
        tap.accept(table);
        h.runAfterDelay(479, () -> {
            tap.accept(table);
            check(inv.countItem(item("cell")) == 0 && p.getOffhandItem().getCount() == 2, "early");
        });
        h.runAfterDelay(480, () -> {
            tap.accept(table);
            tap.accept(table);
            check(inv.countItem(item("cell")) == 1 && inv.countItem(item("shard")) == 9 && p.getOffhandItem().getCount() == 1, "clay");
            p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            tap.accept(table);
        });
        h.runAfterDelay(960, () -> {
            p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(item("clay")));
            tap.accept(table);
            check(inv.countItem(item("cell")) == 1 && inv.countItem(item("shard")) == 9 && !p.getOffhandItem().isEmpty(), "cancel");
            p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(item("rough_3")));
            tap.accept(table);
        });
        h.runAfterDelay(1759, () -> {
            tap.accept(table);
            check(inv.countItem(item("cell")) == 1 && inv.countItem(item("shard")) == 9, "plate early");
        });
        h.runAfterDelay(1760, () -> {
            tap.accept(table);
            check(inv.countItem(item("cell")) == 2 && inv.countItem(item("shard")) == 8 && p.getOffhandItem().isEmpty(), "plate");
            channel.finishAndReleaseAll();
            h.succeed();
        });
    }
}
