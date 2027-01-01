package com.iafenvoy.cofiretest;

import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.cofire.registry.CofireResourceKeys;
import com.iafenvoy.cofire.registry.tag.CofireItemTags;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.cow.MushroomCow;
import net.minecraft.world.entity.animal.dolphin.Dolphin;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

final class FaunaChecks {
    private static void check(boolean ok, String key) {
        if (!ok) throw new IllegalStateException("Fauna " + key);
    }

    static void touch(ServerPlayer player, LivingEntity target) {
        PlayerInteractEvent.EntityInteractSpecific event = new PlayerInteractEvent.EntityInteractSpecific(player, InteractionHand.MAIN_HAND, target, Vec3.ZERO);
        NeoForge.EVENT_BUS.post(event);
        check(event.isCanceled(), "interaction");
    }

    private static void step(LivingEntity mob, BlockPos floor) {
        mob.setPos(floor.above().getBottomCenter());
        mob.setOnGround(true);
        NeoForge.EVENT_BUS.post(new EntityTickEvent.Post(mob));
    }

    private static void compareTracks(ServerPlayer player, BlockPos at) {
        ServerLevel level = player.level();
        Goat goat = EntityType.GOAT.create(level, EntitySpawnReason.COMMAND);
        Cow cow = EntityType.COW.create(level, EntitySpawnReason.COMMAND);
        LinkedHashMap<BlockPos, BlockState> saved = new LinkedHashMap<>();
        ItemStack hand = player.getMainHandItem();
        Vec3 origin = player.position();
        boolean grounded = player.onGround();
        try {
            for (int i = -1; i <= 2; i++) {
                BlockPos pos = at.east(i);
                saved.put(pos, level.getBlockState(pos));
                level.setBlockAndUpdate(pos, Blocks.MUD.defaultBlockState());
            }
            player.setPos(at.south(2).above().getBottomCenter());
            ItemStack paste = new ItemStack(CofireItems.ROUGH_14.get(), 2);
            player.setItemInHand(InteractionHand.MAIN_HAND, paste);
            Runnable use = () -> player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(at.getCenter().add(0, .5, 0), Direction.UP, at, false));
            use.run();
            check(paste.getCount() == 2, "empty mud");
            step(goat, at.west());
            step(goat, at);
            step(cow, at.east(2));
            step(cow, at.east());
            use.run();
            check(paste.getCount() == 2, "mixed species");
            step(goat, at.east());
            use.run();
            check(paste.getCount() == 1, "matching goat tracks");
            level.setBlockAndUpdate(at.east(), Blocks.STONE.defaultBlockState());
            use.run();
            check(paste.getCount() == 1, "dry second footprint");
            level.setBlockAndUpdate(at.east(), Blocks.MUD.defaultBlockState());
            step(player, at.east(2));
            step(player, at.east());
            step(player, at);
            player.setPos(at.south(2).above().getBottomCenter());
            use.run();
            check(paste.getCount() == 1, "player footprints must not match");
            Goat second = EntityType.GOAT.create(level, EntitySpawnReason.COMMAND);
            step(second, at.west());
            step(second, at);
            step(goat, at.east(2));
            step(goat, at.east());
            use.run();
            check(player.getMainHandItem().isEmpty(), "two distinct goats match");
        } finally {
            saved.forEach(level::setBlockAndUpdate);
            player.setItemInHand(InteractionHand.MAIN_HAND, hand);
            player.setPos(origin);
            player.setOnGround(grounded);
        }
    }

    static void run(ServerPlayer player, BlockPos base) {
        ServerLevel level = player.level();
        check(level.registryAccess().lookupOrThrow(CofireResourceKeys.FAUNA).stream().count() == 30, "registry");
        BlockPos at = new BlockPos((base.getX() & ~15) + 15, 130, base.getZ());
        Goat goat = EntityType.GOAT.create(level, EntitySpawnReason.COMMAND);
        Goat other = EntityType.GOAT.create(level, EntitySpawnReason.COMMAND);
        goat.setPos(at.getCenter());
        other.setPos(at.getCenter());
        player.setPos(at.south(2).getCenter());
        player.setShiftKeyDown(true);
        InteractionHand hand = InteractionHand.MAIN_HAND;
        ItemStack shears = Items.SHEARS.getDefaultInstance();
        player.setItemInHand(hand, shears);
        touch(player, goat);
        check(shears.getDamageValue() == 0, "unnamed");
        goat.setCustomName(Component.literal("Cloud"));
        goat.setAge(-100);
        touch(player, goat);
        check(shears.getDamageValue() == 0, "young");
        goat.setAge(0);
        touch(player, goat);
        touch(player, goat);
        check(shears.getDamageValue() == 1 && player.getInventory().countItem(CofireItems.BEAST_GOAT_B.get()) == 1, "named adult");
        player.setItemInHand(hand, CofireItems.SALT.get().getDefaultInstance());
        touch(player, other);
        check(player.getMainHandItem().is(CofireItems.SALT.get()), "chunk group");
        goat.setPos(at.east().getCenter());
        touch(player, goat);
        check(player.getMainHandItem().is(CofireItems.SALT.get()), "moved individual");
        other.setPos(at.east().getCenter());
        touch(player, other);
        check(player.getInventory().countItem(CofireItems.BEAST_GOAT_A.get()) == 1
                && player.getInventory().countItem(CofireItems.SALT.get()) == 0, "fresh chunk");
        compareTracks(player, at.above(12));
        care(player, at);
        harvest(player, at);
        wreck(player, at.atY(63));
        player.setShiftKeyDown(false);
    }

    private static void care(ServerPlayer player, BlockPos at) {
        ServerLevel level = player.level();
        MinecraftServer server = level.getServer();
        TagKey<Item> tag = CofireItemTags.POULTICE_HERBS;
        HolderSet.Named<Item> herbs = BuiltInRegistries.ITEM.getOrThrow(tag);
        check(herbs.size() == 12, "salve ingredients");
        for (Holder<Item> herb : herbs) {
            CraftingInput input = CraftingInput.of(2, 1, List.of(
                    herb.value().getDefaultInstance(), Items.BOWL.getDefaultInstance()));
            ItemStack output = server.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
                    .orElseThrow().value().assemble(input);
            check(output.is(CofireItems.POULTICE_0.get()) && output.getCount() == 1, "salve recipe " + herb);
        }
        CommandSourceStack source = server.createCommandSourceStack().withLevel(level).withPosition(at.getCenter());
        Identifier original = level.getBiome(at).unwrapKey().orElseThrow().identifier();
        try {
            server.getCommands().performPrefixedCommand(source, "fillbiome ~-6 ~-6 ~-6 ~6 ~6 ~6 minecraft:forest");
            for (int i = 0; i < 2; i++) {
                Pig pig = EntityType.PIG.create(level, EntitySpawnReason.COMMAND);
                pig.setPos(at.getCenter());
                pig.hurtServer(level, level.damageSources().playerAttack(player), 100);
                check(player.getInventory().countItem(CofireItems.BEAST_BOAR_B.get()) == 1, "hunt quota");
            }
            ItemStack brush = Items.BRUSH.getDefaultInstance();
            player.setItemInHand(InteractionHand.MAIN_HAND, brush);
            Pig pig = EntityType.PIG.create(level, EntitySpawnReason.COMMAND);
            pig.setPos(at.getCenter());
            touch(player, pig);
            check(brush.getDamageValue() == 0, "shared hunt quota");
            player.setItemInHand(InteractionHand.MAIN_HAND, Items.IRON_AXE.getDefaultInstance());
            Wolf wolf = EntityType.WOLF.create(level, EntitySpawnReason.COMMAND);
            wolf.setPos(at.getCenter());
            wolf.hurtServer(level, level.damageSources().playerAttack(player), 100);
            check(player.getInventory().countItem(CofireItems.BEAST_WOLF_B.get()) == 1, "axe hunt");
            ItemStack salve = new ItemStack(CofireItems.POULTICE_0.get(), 3);
            player.setItemInHand(InteractionHand.MAIN_HAND, salve);
            MushroomCow cow = EntityType.MOOSHROOM.create(level, EntitySpawnReason.COMMAND);
            cow.setPos(at.getCenter());
            touch(player, cow);
            check(salve.getCount() == 3, "healthy");
            check(cow.hurtServer(level, level.damageSources().playerAttack(player), 2), "hurt");
            float after = cow.getHealth();
            touch(player, cow);
            check(salve.getCount() == 3 && cow.getHealth() == after, "player wound");
            MushroomCow wild = EntityType.MOOSHROOM.create(level, EntitySpawnReason.COMMAND);
            wild.setPos(at.getCenter());
            wild.setHealth(2);
            touch(player, wild);
            check(wild.getHealth() == 6 && salve.getCount() == 2
                    && player.getInventory().countItem(CofireItems.BEAST_DEER_B.get()) == 1, "heal and grant");
            touch(player, wild);
            check(wild.getHealth() == 6 && salve.getCount() == 2, "no repeat");
            ServerLevelData data = server.getWorldData().overworldData();
            long now = level.getGameTime();
            try {
                data.setGameTime(now + 72000);
                touch(player, wild);
                touch(player, cow);
                check(wild.getHealth() == 6 && cow.getHealth() == after && salve.getCount() == 2, "permanent care lock");
                MushroomCow fresh = EntityType.MOOSHROOM.create(level, EntitySpawnReason.COMMAND);
                fresh.setPos(at.getCenter());
                fresh.setHealth(2);
                touch(player, fresh);
                check(fresh.getHealth() == 6 && salve.getCount() == 1, "new season care");
                player.setItemInHand(InteractionHand.MAIN_HAND, brush);
                touch(player, pig);
                check(brush.getDamageValue() == 0, "post-hunt rest");
                data.setGameTime(now + 144000);
                touch(player, pig);
                check(brush.getDamageValue() == 1 && player.getInventory().countItem(CofireItems.BEAST_BOAR_A.get()) == 1,
                        "post-hunt recovery");
            } finally {
                data.setGameTime(now);
            }
            server.getCommands().performPrefixedCommand(source, "fillbiome ~-6 ~-6 ~-6 ~6 ~6 ~6 minecraft:river");
            BlockState old = level.getBlockState(at.below());
            ItemStack off = player.getOffhandItem();
            FishingHook hook = new FishingHook(player, level, 0, 0);
            try {
                hook.setPos(at.getCenter());
                level.setBlockAndUpdate(at.below(), Blocks.WATER.defaultBlockState());
                player.setItemInHand(InteractionHand.OFF_HAND, Items.BOWL.getDefaultInstance());
                ItemStack salmon = Items.SALMON.getDefaultInstance();
                ItemStack cod = Items.COD.getDefaultInstance();
                NeoForge.EVENT_BUS.post(new ItemFishedEvent(List.of(cod, salmon), 1, hook));
                check(salmon.isEmpty() && !cod.isEmpty() && player.getOffhandItem().is(Items.BOWL)
                        && player.getInventory().countItem(CofireItems.BEAST_CARP_B.get()) == 1, "fishing conversion");
                ItemStack second = Items.SALMON.getDefaultInstance();
                NeoForge.EVENT_BUS.post(new ItemFishedEvent(List.of(second), 1, hook));
                check(!second.isEmpty(), "fishing quota");
            } finally {
                hook.discard();
                player.setItemInHand(InteractionHand.OFF_HAND, off);
                level.setBlockAndUpdate(at.below(), old);
            }
        } finally {
            server.getCommands().performPrefixedCommand(source, "fillbiome ~-6 ~-6 ~-6 ~6 ~6 ~6 " + original);
        }
    }

    private static void click(ServerPlayer player, BlockPos pos) {
        BlockHitResult hit = new BlockHitResult(pos.getCenter(), Direction.UP, pos, false);
        PlayerInteractEvent.RightClickBlock event = new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, pos, hit);
        NeoForge.EVENT_BUS.post(event);
        check(event.isCanceled(), "harvest click");
    }

    private static void harvest(ServerPlayer player, BlockPos pos) {
        ServerLevel level = player.level();
        MinecraftServer server = level.getServer();
        Holder.Reference<WorldClock> clock = level.registryAccess().get(WorldClocks.OVERWORLD).orElseThrow();
        ServerLevelData data = server.getWorldData().overworldData();
        long tick = level.getGameTime(), time = level.getOverworldClockTime();
        BlockState old = level.getBlockState(pos);
        BlockState other = level.getBlockState(pos.east());
        BlockState below = level.getBlockState(pos.below());
        BlockState full = Blocks.BEE_NEST.defaultBlockState().setValue(BeehiveBlock.HONEY_LEVEL, 5);
        try {
            ItemStack shears = Items.SHEARS.getDefaultInstance();
            player.setItemInHand(InteractionHand.MAIN_HAND, shears);
            level.setBlockAndUpdate(pos, Blocks.BEE_NEST.defaultBlockState());
            click(player, pos);
            check(shears.getDamageValue() == 0, "empty nest");
            level.setBlockAndUpdate(pos, full);
            level.setBlockAndUpdate(pos.below(), Blocks.CAMPFIRE.defaultBlockState());
            click(player, pos);
            check(shears.getDamageValue() == 0 && level.getBlockState(pos).equals(full), "smoke");
            level.setBlockAndUpdate(pos.below(), below);
            click(player, pos);
            check(shears.getDamageValue() == 1 && level.getBlockState(pos).getValue(BeehiveBlock.HONEY_LEVEL) == 0
                    && player.getInventory().countItem(CofireItems.BEAST_BEE_A.get()) == 1, "wax");
            level.setBlockAndUpdate(pos, full);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            click(player, pos);
            check(level.getBlockState(pos).equals(full), "nest shared quota");
            level.setBlockAndUpdate(pos.east(), full);
            click(player, pos.east());
            check(player.getInventory().countItem(CofireItems.BEAST_BEE_B.get()) == 1, "fuzz");
            level.setBlockAndUpdate(pos, Blocks.BONE_BLOCK.defaultBlockState());
            level.setBlockAndUpdate(pos.east(), Blocks.BONE_BLOCK.defaultBlockState());
            ItemStack mane = new ItemStack(CofireItems.BEAST_STAG_B.get(), 2);
            player.setItemInHand(InteractionHand.MAIN_HAND, mane);
            data.setGameTime(216000);
            server.clockManager().setTotalTicks(clock, 3500);
            click(player, pos);
            check(mane.getCount() == 2, "late rite");
            server.clockManager().setTotalTicks(clock, 3499);
            click(player, pos);
            click(player, pos.east());
            check(mane.getCount() == 1 && player.getInventory().countItem(CofireItems.BEAST_STAG_A.get()) == 1, "winter rite");
        } finally {
            data.setGameTime(tick);
            server.clockManager().setTotalTicks(clock, time);
            level.setBlockAndUpdate(pos, old);
            level.setBlockAndUpdate(pos.east(), other);
            level.setBlockAndUpdate(pos.below(), below);
        }
    }

    private static void wreck(ServerPlayer player, BlockPos pos) {
        ServerLevel level = player.level();
        MinecraftServer server = level.getServer();
        Identifier original = level.getBiome(pos).unwrapKey().orElseThrow().identifier();
        CommandSourceStack source = server.createCommandSourceStack().withLevel(level).withPosition(pos.getCenter());
        BlockState old = level.getBlockState(pos.below());
        try {
            server.getCommands().performPrefixedCommand(source, "fillbiome ~-6 ~-6 ~-6 ~6 ~6 ~6 minecraft:ocean");
            level.setBlock(pos.below(), Blocks.WATER.defaultBlockState(), 2);
            for (int i = 0; i < 4; i++) {
                Dolphin dolphin = EntityType.DOLPHIN.create(level, EntitySpawnReason.COMMAND);
                dolphin.setPos(pos.getCenter());
                if (i == 0)
                    check(dolphin.hurtServer(level, level.damageSources().playerAttack(player), 1), "wounded dolphin");
                ArrayList<ItemEntity> drops = new ArrayList<>();
                NeoForge.EVENT_BUS.post(new LivingDropsEvent(dolphin, i == 1 ? level.damageSources().fall() : level.damageSources().drown(), drops, false));
                check(i == 2 ? drops.size() == 1 && drops.getFirst().getItem().is(CofireItems.BEAST_WHALE_A.get()) : drops.isEmpty(), "wreck " + i);
            }
        } finally {
            level.setBlock(pos.below(), old, 2);
            server.getCommands().performPrefixedCommand(source, "fillbiome ~-6 ~-6 ~-6 ~6 ~6 ~6 " + original);
        }
    }
}
