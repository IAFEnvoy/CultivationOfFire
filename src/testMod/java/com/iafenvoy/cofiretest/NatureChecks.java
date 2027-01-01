package com.iafenvoy.cofiretest;

import com.iafenvoy.cofire.item.WindBag;
import com.iafenvoy.cofire.registry.CofireAttachments;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.mxt.registry.MxtAttachments;
import com.iafenvoy.mxt.runtime.formation.FormationWorldAttachment;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.IntStream;

final class NatureChecks {
    private static void check(boolean ok, String message) {
        if (!ok) throw new IllegalStateException("Nature " + message);
    }

    static boolean handled(ServerPlayer player, BlockPos pos) {
        BlockHitResult hit = new BlockHitResult(pos.getCenter(), Direction.UP, pos, false);
        PlayerInteractEvent.RightClickBlock event = new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, pos, hit);
        NeoForge.EVENT_BUS.post(event);
        return event.isCanceled();
    }

    static void tap(ServerPlayer player, BlockPos pos) {
        check(handled(player, pos), "unhandled " + player.getMainHandItem() + " at " + player.level().getBlockState(pos));
    }

    private static void contest(ServerPlayer first, BlockPos pos, Item tool, Item output, int cost) {
        TestSession other = TestSession.scribe(first.level(), pos);
        try {
            ServerPlayer p = other.player();
            p.setShiftKeyDown(true);
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(tool, 1 + cost));
            tap(p, pos);
            check(p.getMainHandItem().getCount() == 1 + cost && p.getInventory().countItem(output) == 0,
                    "second player claim " + output);
            System.out.println("COFIRE_SOURCE " + output + " count=1 cost=" + cost + " second=0");
        } finally {
            other.channel().finishAndReleaseAll();
        }
    }

    private static void gather(ServerPlayer player, BlockPos pos, Block block, Item tool, Supplier<Item> product, long time, Runnable prepare) {
        ServerLevel level = player.level();
        MinecraftServer server = level.getServer();
        Holder.Reference<WorldClock> clock = level.registryAccess().get(WorldClocks.OVERWORLD).orElseThrow();
        server.clockManager().setTotalTicks(clock, time);
        level.setBlock(pos, block.defaultBlockState(), 2);
        player.setPos(pos.south(2).getCenter());
        ItemStack held = new ItemStack(tool, tool == Items.CHARCOAL || tool == Items.GLASS_BOTTLE ? 2 : 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        int before = held.getCount();
        if (prepare != null) {
            tap(player, pos);
            check(held.getCount() == before && player.getInventory().countItem(product.get()) == 0, "premature " + product.get());
            prepare.run();
        }
        tap(player, pos);
        check(held.getCount() == 1 && player.getInventory().countItem(product.get()) == 1, "harvest " + product.get());
        tap(player, pos);
        check(held.getCount() == 1 && player.getInventory().countItem(product.get()) == 1, "duplicate " + product.get());
        if (block == Blocks.STONE) level.setBlock(pos, Blocks.ANDESITE.defaultBlockState(), 2);
        contest(player, pos, tool, product.get(), before - 1);
    }

    private static void survey(ServerPlayer player, BlockPos pos, Block block, Item trigger, Item tool, Supplier<Item> output) {
        ServerLevel level = player.level();
        ServerLevelData data = level.getServer().getWorldData().overworldData();
        long tick = level.getGameTime();
        BlockState old = level.getBlockState(pos.above());
        BlockState base = level.getBlockState(pos.below());
        level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 2);
        level.setBlock(pos, block.defaultBlockState(), 2);
        player.setPos(pos.south(2).getCenter());
        InteractionHand hand = InteractionHand.MAIN_HAND;
        ItemStack collector = new ItemStack(tool, tool == Items.GLASS_BOTTLE ? 2 : 1);
        player.setItemInHand(hand, collector);
        tap(player, pos);
        check(player.getInventory().countItem(output.get()) == 0, "missing event " + block);
        boolean water = trigger == Items.BUCKET;
        ItemStack starter = new ItemStack(trigger, water ? 1 : 2);
        player.setItemInHand(hand, starter);
        if (water) level.setBlock(pos.above(), Blocks.WATER.defaultBlockState(), 2);
        tap(player, pos);
        if (water) {
            check(level.getBlockState(pos.above()).is(Blocks.WATER), "kept water");
            level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 2);
            data.setGameTime(tick + 11999);
            tap(player, pos);
            data.setGameTime(tick + 12000);
            tap(player, pos);
            if (block == Blocks.NOTE_BLOCK) level.setBlock(pos.above(), Blocks.STONE.defaultBlockState(), 2);
        }
        tap(player, pos);
        check(starter.getCount() == 1, "trigger payment " + block + " trigger=" + trigger + " count=" + starter.getCount() + " pos=" + pos + " sky=" + level.canSeeSky(pos.above()) + " biome=" + level.getBiome(pos));
        long start = level.getGameTime();
        player.setItemInHand(hand, collector);
        data.setGameTime(start + 99);
        tap(player, pos);
        check(player.getInventory().countItem(output.get()) == 0, "early event " + block);
        data.setGameTime(start + 100);
        if (block == Blocks.DAYLIGHT_DETECTOR) {
            // The origin is at local X=15. East crosses the border, west stays in this chunk.
            for (int dx : new int[]{1, -11, -10}) {
                BlockPos target = pos.offset(dx, 0, 0);
                BlockState prior = level.getBlockState(target);
                BlockState support = level.getBlockState(target.below());
                try {
                    level.setBlock(target.below(), Blocks.STONE.defaultBlockState(), 2);
                    level.setBlock(target, block.defaultBlockState(), 2);
                    player.setPos(target.south(2).getCenter());
                    if (dx == -10) {
                        data.setGameTime(start + 24000);
                        tap(player, target);
                        check(player.getInventory().countItem(output.get()) == 0, "expired survey");
                        data.setGameTime(start + 23999);
                    }
                    tap(player, target);
                    check(player.getInventory().countItem(output.get()) == (dx == -10 ? 1 : 0), "survey range " + dx);
                } finally {
                    level.setBlock(target, prior, 2);
                    level.setBlock(target.below(), support, 2);
                }
            }
            player.setPos(pos.south(2).getCenter());
        }
        tap(player, pos);
        tap(player, pos);
        check(collector.getCount() == 1 && player.getInventory().countItem(output.get()) == 1, "event claim " + block);
        contest(player, pos, tool, output.get(), tool == Items.GLASS_BOTTLE ? 1 : 0);
        level.setBlock(pos.above(), old, 2);
        level.setBlock(pos.below(), base, 2);
    }

    private static void events(ServerPlayer player, BlockPos at) {
        ServerLevel level = player.level();
        MinecraftServer server = level.getServer();
        Holder.Reference<WorldClock> clock = level.registryAccess().get(WorldClocks.OVERWORLD).orElseThrow();
        BlockPos coast = at.atY(62);
        CommandSourceStack source = server.createCommandSourceStack().withLevel(level).withPosition(coast.getCenter());
        Identifier biome = level.getBiome(coast).unwrapKey().orElseThrow().identifier();
        BlockState old = level.getBlockState(coast);
        BlockState west = level.getBlockState(coast.west());
        try {
            server.getWorldData().overworldData().setGameTime(1000);
            server.clockManager().setTotalTicks(clock, 13000);
            // Natural lightning and the nine-bolt trial share one seasonal window per chunk.
            // Keep this fresh-window fixture away from the nearby breakthrough test structures.
            BlockPos ridge = IntStream.rangeClosed(2, 6).mapToObj(n -> at.north(n * 16))
                    .filter(pos -> level.getChunkAt(pos).getData(
                            CofireAttachments.NATURE_WINDOWS.get()).isEmpty())
                    .findFirst().orElseThrow();
            BlockState oldRidge = level.getBlockState(ridge);
            try {
                survey(player, ridge, Blocks.NOTE_BLOCK, Items.LIGHTNING_ROD, Items.STICK, CofireItems.NATURE_THUNDER);
            } finally {
                level.setBlock(ridge, oldRidge, 2);
            }
            survey(player, at, Blocks.WHITE_BANNER, Items.GHAST_TEAR, Items.WHITE_WOOL, CofireItems.NATURE_CALM);
            server.clockManager().setTotalTicks(clock, 6000);
            survey(player, at, Blocks.DAYLIGHT_DETECTOR, Items.TINTED_GLASS, Items.SPYGLASS, CofireItems.NATURE_SOLAR);
            level.setBlock(coast.west(), Blocks.WATER.defaultBlockState(), 2);
            server.getCommands().performPrefixedCommand(source, "fillbiome ~-6 ~-6 ~-6 ~6 ~6 ~6 minecraft:ocean");
            survey(player, coast, Blocks.LODESTONE, Items.ENDER_PEARL, Items.LEATHER, CofireItems.NATURE_TIDE);
            survey(player, coast, Blocks.NOTE_BLOCK, Items.BUCKET, Items.GLASS_BOTTLE, CofireItems.NATURE_SONG);
            server.getCommands().performPrefixedCommand(source, "fillbiome ~-6 ~-6 ~-6 ~6 ~6 ~6 minecraft:river");
            survey(player, coast, Blocks.MUD, Items.BUCKET, Items.BOWL, CofireItems.NATURE_FLOOD);
        } finally {
            level.setBlock(coast, old, 2);
            level.setBlock(coast.west(), west, 2);
            server.getCommands().performPrefixedCommand(source, "fillbiome ~-6 ~-6 ~-6 ~6 ~6 ~6 " + biome);
        }
    }

    private static void craftWind(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        InventoryMenu menu = player.inventoryMenu;
        int crafted = 0;
        for (DeferredItem<Item> source : List.of(CofireItems.NATURE_WIND, CofireItems.NATURE_SONG,
                CofireItems.NATURE_THUNDER, CofireItems.NATURE_TIDE)) {
            int slot = inventory.findSlotMatchingItem(source.get().getDefaultInstance());
            check(slot >= 0 && inventory.getItem(slot).getCount() == 1, "gathered " + source.get());
            for (int index : new int[]{slot < 9 ? InventoryMenu.USE_ROW_SLOT_START + slot : slot,
                    InventoryMenu.CRAFT_SLOT_START, InventoryMenu.RESULT_SLOT,
                    InventoryMenu.USE_ROW_SLOT_START + inventory.getSelectedSlot()})
                menu.clicked(index, 0, ContainerInput.PICKUP, player);
            crafted++;
            check(menu.getCarried().isEmpty() && menu.getSlot(InventoryMenu.CRAFT_SLOT_START).getItem().isEmpty()
                    && inventory.countItem(source.get()) == 0 && player.getMainHandItem().is(CofireItems.ROUGH_8.get())
                    && player.getMainHandItem().getCount() == crafted, "wind recipe " + source.get());
            System.out.println("WIND_CRAFT " + source.get() + " bags=" + crafted);
        }
    }

    static void fieldWind(ServerLevel level, BlockPos fern, BlockPos sand) {
        TestSession session = TestSession.scribe(level, fern);
        ServerPlayer player = session.player();
        MinecraftServer server = level.getServer();
        Holder.Reference<WorldClock> clock = level.registryAccess().get(WorldClocks.OVERWORLD).orElseThrow();
        ServerLevelData data = server.getWorldData().overworldData();
        long time = level.getGameTime(), day = level.getOverworldClockTime();
        try {
            player.setShiftKeyDown(true);
            server.clockManager().setTotalTicks(clock, 1000);
            check(level.getBlockState(fern).is(Blocks.FERN), "wild fern");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.LEATHER));
            player.setPos(fern.south().getCenter());
            tap(player, fern);
            check(player.getInventory().countItem(CofireItems.NATURE_WIND.get()) == 1, "gorge wind");
            System.out.println("WIND_FIELD fern=" + fern + " beach=" + sand);
            server.clockManager().setTotalTicks(clock, 14000);
            BlockPos ridge = fern.above();
            survey(player, ridge, Blocks.NOTE_BLOCK, Items.LIGHTNING_ROD, Items.STICK, CofireItems.NATURE_THUNDER);
            data.setGameTime(1000);
            survey(player, sand, Blocks.LODESTONE, Items.ENDER_PEARL, Items.LEATHER, CofireItems.NATURE_TIDE);
            survey(player, sand, Blocks.NOTE_BLOCK, Items.BUCKET, Items.GLASS_BOTTLE, CofireItems.NATURE_SONG);
            craftWind(player);
        } finally {
            data.setGameTime(time);
            server.clockManager().setTotalTicks(clock, day);
            session.channel().finishAndReleaseAll();
        }
    }

    private static void restoreBed(ServerPlayer player, BlockPos center) {
        ServerLevel level = player.level();
        Inventory inventory = player.getInventory();
        int flower = inventory.findSlotMatchingItem(CofireItems.NATURE_HONEY.get().getDefaultInstance());
        check(flower >= 0, "gathered flower rain");
        CraftingInput input = CraftingInput.of(1, 1, List.of(inventory.getItem(flower).copy()));
        ItemStack paste = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
                .orElseThrow().value().assemble(input);
        check(paste.is(CofireItems.ROUGH_6.get()) && paste.getCount() == 1, "soil recipe");
        LinkedHashMap<BlockPos, BlockState> saved = new LinkedHashMap<>();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-1, 0, -1), center.offset(2, 1, 1)))
            saved.put(pos.immutable(), level.getBlockState(pos));
        try {
            for (BlockPos pos : saved.keySet())
                level.setBlock(pos, (pos.getY() == center.getY() ? Blocks.DIRT : Blocks.AIR).defaultBlockState(), 2);
            level.setBlock(center, Blocks.COARSE_DIRT.defaultBlockState(), 2);
            level.setBlock(center.west(), Blocks.FARMLAND.defaultBlockState(), 2);
            level.setBlock(center.west().above(), Blocks.WHEAT.defaultBlockState(), 2);
            level.setBlock(center.north().above(), Blocks.STONE.defaultBlockState(), 2);
            level.setBlock(center.south(), Blocks.STONE.defaultBlockState(), 2);
            player.setPos(center.south(2).above().getBottomCenter());
            player.setItemInHand(InteractionHand.MAIN_HAND, paste.copyWithCount(2));
            Runnable apply = () -> player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(center.getCenter().add(0, .5, 0), Direction.UP, center, false));
            FormationWorldAttachment wards = level.getData(MxtAttachments.FORMATION_WORLD);
            BlockPos controller = center.east(5);
            check(wards.put(controller, WardTests.protection()), "guard bed");
            try {
                apply.run();
                check(player.getMainHandItem().getCount() == 2 && level.getBlockState(center).is(Blocks.COARSE_DIRT)
                        && level.getBlockState(center.west()).getValue(BlockStateProperties.MOISTURE) == 0, "blocked center");
            } finally {
                wards.remove(controller);
            }
            BlockPos edge = controller.east();
            check(wards.put(edge, WardTests.protection()), "guard next plot");
            try {
                apply.run();
                check(level.getBlockState(center.east()).is(Blocks.DIRT) && level.getBlockState(center.east(2)).is(Blocks.DIRT)
                        && level.getBlockState(center).getValue(BlockStateProperties.MOISTURE) == 7, "plot boundary");
            } finally {
                wards.remove(edge);
            }
            check(player.getMainHandItem().getCount() == 1, "soil dose");
            TestSession neighbor = TestSession.scribe(level, center);
            try {
                ServerPlayer other = neighbor.player();
                other.setItemInHand(InteractionHand.MAIN_HAND, paste.copyWithCount(2));
                for (BlockPos target : List.of(center, center.east())) {
                    other.gameMode.useItemOn(other, level, other.getMainHandItem(), InteractionHand.MAIN_HAND,
                            new BlockHitResult(target.getCenter().add(0, .5, 0), Direction.UP, target, false));
                    check(other.getMainHandItem().getCount() == (target.equals(center) ? 2 : 1), "shared bed " + target);
                }
            } finally {
                neighbor.channel().finishAndReleaseAll();
            }
            check(level.getBlockState(center.east(2)).is(Blocks.FARMLAND), "neighbor expanded plot");
            for (BlockPos pos : BlockPos.betweenClosed(center.offset(-1, 0, -1), center.offset(1, 0, 1))) {
                BlockState state = level.getBlockState(pos);
                if (pos.equals(center.north())) check(state.is(Blocks.DIRT), "covered dirt");
                else if (pos.equals(center.south())) check(state.is(Blocks.STONE), "stone");
                else
                    check(state.is(Blocks.FARMLAND) && state.getValue(BlockStateProperties.MOISTURE) == 7, "soil " + pos + " " + state);
            }
            check(level.getBlockState(center.west().above()).is(Blocks.WHEAT), "crop intact");
            apply.run();
            check(player.getMainHandItem().getCount() == 1, "repeat paste");
            craftWind(player);
            BlockPos air = center.above();
            for (Direction dir : Direction.Plane.HORIZONTAL)
                level.setBlock(air.relative(dir), Blocks.STONE.defaultBlockState(), 2);
            level.setBlock(air, Blocks.STONE.defaultBlockState(), 2);
            apply.run();
            check(player.getMainHandItem().getCount() == 4, "blocked bag");
            level.setBlock(air, Blocks.AIR.defaultBlockState(), 2);
            check(WindBag.inlet(level, air) == null, "sealed wind");
            apply.run();
            check(player.getMainHandItem().getCount() == 3, "calm bag");
            for (Direction side : List.of(Direction.EAST, Direction.WEST, Direction.NORTH)) {
                level.setBlock(air.relative(side), Blocks.AIR.defaultBlockState(), 2);
                check(WindBag.inlet(level, air) == side, "wind from " + side);
                apply.run();
                level.setBlock(air.relative(side), Blocks.STONE.defaultBlockState(), 2);
            }
            check(player.getMainHandItem().isEmpty(), "wind bags spent");
            System.out.println("WIND_USE blocked calm east west north left=0");
        } finally {
            saved.forEach((pos, state) -> level.setBlock(pos, state, 2));
        }
    }

    static void run(ServerPlayer player, BlockPos base) {
        ServerLevel level = player.level();
        MinecraftServer server = level.getServer();
        BlockPos at = new BlockPos((base.getX() & ~15) + 15, 165, base.getZ());
        BlockPos cave = at.atY(48);
        ServerLevelData data = server.getWorldData().overworldData();
        Holder.Reference<WorldClock> clock = level.registryAccess().get(WorldClocks.OVERWORLD).orElseThrow();
        long day = level.getOverworldClockTime(), now = level.getGameTime();
        float rain = level.getRainLevel(1);
        Vec3 oldPos = player.position();
        Identifier original = level.getBiome(at).unwrapKey().orElseThrow().identifier();
        CommandSourceStack source = server.createCommandSourceStack().withLevel(level).withPosition(at.getCenter());
        Consumer<String> biome = name -> server.getCommands().performPrefixedCommand(source,
                "fillbiome ~-6 ~-6 ~-6 ~6 ~6 ~6 " + name);
        LinkedHashMap<BlockPos, BlockState> old = new LinkedHashMap<>();
        for (BlockPos pos : List.of(at, at.below(), at.east().below(), at.east(2).below(), at.east(3), at.west(),
                cave, cave.below(), cave.above(), cave.west(), cave.east()))
            old.put(pos, level.getBlockState(pos));
        try {
            player.setShiftKeyDown(true);
            data.setGameTime(1000);
            level.setRainLevel(0);
            biome.accept("minecraft:plains");
            gather(player, at, Blocks.STONE, Items.GLASS_BOTTLE, CofireItems.NATURE_SPRING, 500,
                    () -> level.setBlock(at.below(), Blocks.WATER.defaultBlockState(), 2));
            gather(player, at, Blocks.LILY_PAD, Items.GLASS_BOTTLE, CofireItems.NATURE_DEW, 500, null);
            level.setBlock(at.below(), Blocks.DIRT.defaultBlockState(), 2);
            gather(player, at, Blocks.FERN, Items.LEATHER, CofireItems.NATURE_WIND, 3500,
                    () -> server.clockManager().setTotalTicks(clock, 3499));
            gather(player, at, Blocks.FLOWERING_AZALEA, Items.WHITE_WOOL, CofireItems.NATURE_HONEY, 1000,
                    () -> level.setBlock(at.west(), Blocks.BEE_NEST.defaultBlockState().setValue(BeehiveBlock.HONEY_LEVEL, 5), 2));
            gather(player, at, Blocks.SNOW_BLOCK, Items.SPYGLASS, CofireItems.NATURE_LIGHT, 6000, null);
            gather(player, at, Blocks.SNOW_BLOCK, Items.WHITE_WOOL, CofireItems.NATURE_CLOUD, 22000, () -> level.setRainLevel(1));
            level.setRainLevel(0);
            biome.accept("minecraft:desert");
            gather(player, at, Blocks.CAMPFIRE, Items.CHARCOAL, CofireItems.NATURE_HEAT, 11000, null);
            biome.accept("minecraft:river");
            level.setBlock(at.east().below(), Blocks.WATER.defaultBlockState(), 2);
            gather(player, at, Blocks.SUGAR_CANE, Items.GLASS_BOTTLE, CofireItems.NATURE_MIST, 21000, null);
            level.setBlock(at.east().below(), Blocks.WATER.defaultBlockState(), 2);
            level.setBlock(at.east(2).below(), Blocks.WATER.defaultBlockState(), 2);
            gather(player, at, Blocks.PRISMARINE, Items.SPYGLASS, CofireItems.NATURE_DAWN, 500,
                    () -> level.setBlock(at.east(3), Blocks.PRISMARINE.defaultBlockState(), 2));
            gather(player, at, Blocks.PACKED_ICE, Items.BOWL, CofireItems.NATURE_ICE, 6000, () -> data.setGameTime(216000));
            level.setBlock(cave.below(), Blocks.STONE.defaultBlockState(), 2);
            level.setBlock(cave.above(), Blocks.STONE.defaultBlockState(), 2);
            gather(player, cave, Blocks.POINTED_DRIPSTONE, Items.GLASS_BOTTLE, CofireItems.NATURE_MILK, 6000, null);
            gather(player, cave, Blocks.MAGMA_BLOCK, Items.FLOWER_POT, CofireItems.NATURE_FLAME, 11000,
                    () -> level.setBlock(cave.west(), Blocks.MAGMA_BLOCK.defaultBlockState(), 2));
            BlockState hot = Blocks.BLAST_FURNACE.defaultBlockState().setValue(BlockStateProperties.LIT, true);
            level.setBlock(cave.west(), hot, 2);
            gather(player, cave, Blocks.BLAST_FURNACE, Items.LANTERN, CofireItems.NATURE_SMOKE, 500,
                    () -> level.setBlock(cave.east(), hot, 2));
            events(player, at);
            restoreBed(player, at.above(5));
        } finally {
            player.setShiftKeyDown(false);
            player.setPos(oldPos);
            old.forEach((pos, state) -> level.setBlock(pos, state, 2));
            biome.accept(original.toString());
            level.setRainLevel(rain);
            data.setGameTime(now);
            server.clockManager().setTotalTicks(clock, day);
        }
    }
}
