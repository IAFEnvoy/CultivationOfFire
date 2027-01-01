package com.iafenvoy.cofiretest;

import com.iafenvoy.cofire.block.RidgeSurvey;
import com.iafenvoy.cofire.block.StormWindow;
import com.iafenvoy.cofire.block.VeinSite;
import com.iafenvoy.cofire.block.WaterSurvey;
import com.iafenvoy.cofire.block.WaterSurvey.Reading;
import com.iafenvoy.cofire.registry.CofireAttachments;
import com.mojang.authlib.GameProfile;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.clock.ServerClockManager;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import org.jspecify.annotations.NonNull;

import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import static com.iafenvoy.cofiretest.Tests.item;

final class VeinChecks {
    private static void check(boolean pass, String label) {
        if (!pass) throw new IllegalStateException("Vein " + label);
    }

    static void run(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos base = helper.absolutePos(new BlockPos(2, 1, 2));
        check(!VeinSite.night(12999) && VeinSite.night(13000) && VeinSite.night(22499)
                && !VeinSite.night(22500) && VeinSite.night(37000), "night boundaries");
        int count = 0;
        for (Identifier id : BuiltInRegistries.BLOCK.keySet()) {
            if (!id.getNamespace().equals("cofire") || !id.getPath().startsWith("rbc_vein/")) continue;
            String name = id.getPath().substring("rbc_vein/".length());
            PlacedFeature placed = level.registryAccess().lookupOrThrow(Registries.PLACED_FEATURE)
                    .getOrThrow(ResourceKey.create(Registries.PLACED_FEATURE, id)).value();
            check(placed.feature().is(id), "feature " + id);
            Item tool = switch (name) {
                case "slag" -> Items.WOODEN_PICKAXE;
                case "red", "wood", "shell" -> Items.STONE_PICKAXE;
                case "iron", "blue", "fault", "ring", "join" -> Items.IRON_PICKAXE;
                case "sand" -> Items.BRUSH;
                case "water" -> Items.WOODEN_SHOVEL;
                case "earth" -> Items.IRON_SHOVEL;
                case "fire", "lace", "root", "ember", "void" -> Items.SHEARS;
                case "pole" -> Items.WOODEN_AXE;
                case "spring", "axis" -> Items.IRON_AXE;
                case "gap" -> Items.STRING;
                case "hollow" -> Items.GLASS_BOTTLE;
                case "bolt" -> Items.AIR;
                case "night" -> Items.COMPASS;
                default -> throw new IllegalStateException(name);
            };
            BlockPos pos = name.equals("ring") ? new BlockPos((base.getX() & ~15) + 15, 65, base.getZ()) : (name.equals("night") || name.equals("fault")) ? new BlockPos((base.getX() & ~15) + 15, 150, base.getZ()) :
                    name.equals("axis") ? new BlockPos((base.getX() & ~15) + 14, base.getY() + 12, base.getZ()) : base;
            BlockHitResult hit = new BlockHitResult(pos.getCenter(), Direction.UP, pos, false);
            var miner = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Prospector")) {
                Component hint;

                @Override
                public void sendSystemMessage(@NonNull Component message) {
                    this.hint = message;
                }
            };
            miner.setPos(pos.south().getCenter());
            Block block = BuiltInRegistries.BLOCK.getOptional(id).orElseThrow();
            level.setBlockAndUpdate(pos, block.defaultBlockState());
            Item product = item(name.equals("bolt") ? "bolt_glass" : "ore_" + name);
            InteractionHand hand = InteractionHand.MAIN_HAND;
            miner.setItemInHand(hand, (tool == Items.IRON_PICKAXE ? Items.STONE_PICKAXE : Items.STICK).getDefaultInstance());
            miner.gameMode.useItemOn(miner, level, miner.getMainHandItem(), hand, hit);
            check(level.getBlockState(pos).is(block) && miner.getInventory().countItem(product) == 0, "wrong tool " + name);
            BlockState state = level.getBlockState(pos);
            check(Block.getDrops(state, level, pos, null, miner, miner.getMainHandItem()).isEmpty(), "wrong mining tool " + name);
            HashMap<BlockPos, BlockState> saved = new HashMap<>();
            BiConsumer<BlockPos, BlockState> put = (at, value) -> {
                saved.putIfAbsent(at, level.getBlockState(at));
                level.setBlock(at, value, 2);
            };
            Holder.Reference<WorldClock> clock = level.registryAccess().get(WorldClocks.OVERWORLD).orElseThrow();
            ServerClockManager clocks = level.getServer().clockManager();
            long oldTime = level.getOverworldClockTime();
            try {
                if (Set.of("blue", "ember", "join", "axis", "night", "fault", "bolt", "ring").contains(name)) {
                    if (name.equals("night")) clocks.setTotalTicks(clock, 12999);
                    for (Direction side : Direction.Plane.HORIZONTAL)
                        put.accept(pos.relative(side), Blocks.STONE.defaultBlockState());
                    if (name.equals("blue")) put.accept(pos.west(), Blocks.AIR.defaultBlockState());
                    if (name.equals("ember")) put.accept(pos.east(), Blocks.CAMPFIRE.defaultBlockState());
                    if (name.equals("join")) {
                        put.accept(pos.west(), Blocks.AIR.defaultBlockState());
                        put.accept(pos.east(), Blocks.AIR.defaultBlockState());
                    }
                    if (name.equals("axis")) {
                        put.accept(pos.east(3), Blocks.PRISMARINE.defaultBlockState());
                        put.accept(pos.east().below(), Blocks.WATER.defaultBlockState());
                    }
                    miner.setItemInHand(hand, tool.getDefaultInstance());
                    miner.gameMode.useItemOn(miner, level, miner.getMainHandItem(), hand, hit);
                    check(level.getBlockState(pos).is(block) && miner.getMainHandItem().getDamageValue() == 0
                            && miner.getInventory().countItem(product) == 0, "environment refused " + name);
                    check(Block.getDrops(state, level, pos, null, miner, miner.getMainHandItem()).isEmpty(), "no bypass " + name);
                    BreakBlockEvent attempt = new BreakBlockEvent(level, pos, state, miner);
                    NeoForge.EVENT_BUS.post(attempt);
                    check(attempt.isCanceled(), "blocked break " + name);
                    switch (name) {
                        case "ring" -> {
                            BlockPos target = pos.east(2);
                            StormWindow line = new StormWindow(target, 1000);
                            check(WaterSurvey.read(null, null, target, 1000, true) == Reading.MARK, "mark");
                            check(WaterSurvey.read(line, null, target, 12999, false) == Reading.EARLY, "half day");
                            check(WaterSurvey.read(line, null, target, 13000, false) == Reading.CONFIRM, "confirm");
                            for (boolean wet : new boolean[]{false, true}) {
                                Reading other = WaterSurvey.read(line, null, pos, 13000, wet);
                                check(other == Reading.OTHER && other.message(line, 13000, Component.empty())
                                        .getContents() instanceof TranslatableContents hint
                                        && hint.getArgs()[0].equals(target.toShortString()), "relocate original marker");
                            }
                            check(WaterSurvey.read(line, null, target, 72000, false) == Reading.MISSING, "old season");
                            check(WaterSurvey.read(null, null, target, 60000, true) == Reading.LATE, "late season");
                            check(WaterSurvey.read(line, line, target, 13000, false) == Reading.DONE, "shared quota");
                            LevelChunk chunk = level.getChunkAt(target);
                            AttachmentType<Optional<StormWindow>> key = CofireAttachments.DIVERTED.get();
                            String origin = level.getBiome(target).unwrapKey().orElseThrow().identifier().toString();
                            CommandSourceStack source = level.getServer().createCommandSourceStack().withLevel(level).withPosition(target.getCenter());
                            Consumer<String> biome = biomeId -> level.getServer().getCommands().performPrefixedCommand(
                                    source, "fillbiome ~-6 ~-6 ~-6 ~6 ~6 ~6 " + biomeId);
                            try {
                                biome.accept("minecraft:river");
                                check(level.getBiome(target).is(Biomes.RIVER), "river fixture");
                                put.accept(target, Blocks.BROWN_TERRACOTTA.defaultBlockState());
                                put.accept(target.above(), Blocks.WATER.defaultBlockState());
                                put.accept(target.east(), Blocks.WATER.defaultBlockState());
                                miner.setShiftKeyDown(true);
                                miner.setItemInHand(hand, Items.BUCKET.getDefaultInstance());
                                BlockHitResult sample = new BlockHitResult(target.getCenter(), Direction.WEST, target, false);
                                Runnable measure = () -> miner.gameMode.useItemOn(miner, level, miner.getMainHandItem(), hand, sample);
                                measure.run();
                                check(chunk.getData(CofireAttachments.WATER_LINE.get()).isPresent() && miner.getMainHandItem().is(Items.BUCKET)
                                        && level.getBlockState(target.above()).is(Blocks.WATER), "waterline retained");
                                put.accept(target.above(), Blocks.AIR.defaultBlockState());
                                put.accept(target.east(), Blocks.AIR.defaultBlockState());
                                measure.run();
                                check(chunk.getData(key).isEmpty(), "early recheck");
                                chunk.setData(CofireAttachments.WATER_LINE.get(), Optional.of(new StormWindow(target, level.getGameTime() - 12000)));
                                measure.run();
                                check(chunk.getData(key).isPresent() && !VeinSite.DIVERTED.ready(level, pos), "recheck starts delay");
                                put.accept(target, Blocks.CALCITE.defaultBlockState());
                                miner.setItemInHand(hand, Items.BRUSH.getDefaultInstance());
                                clocks.setTotalTicks(clock, 6000);
                                measure.run();
                                check(miner.getMainHandItem().getDamageValue() == 0, "early brush");
                                chunk.setData(key, Optional.of(new StormWindow(target, level.getGameTime() - 100)));
                                measure.run();
                                measure.run();
                                check(miner.getInventory().countItem(item("nature_vein")) == 1
                                        && miner.getMainHandItem().getDamageValue() == 1, "one salt per diversion");
                            } finally {
                                miner.setShiftKeyDown(false);
                                clocks.setTotalTicks(clock, oldTime);
                                chunk.removeData(CofireAttachments.WATER_LINE.get());
                                biome.accept(origin);
                            }
                            for (int age : new int[]{99, 24000, 23999, 100}) {
                                chunk.setData(key, Optional.of(new StormWindow(target, level.getGameTime() - age)));
                                check(VeinSite.DIVERTED.ready(level, pos) == (age >= 100 && age < 24000), "diversion age " + age);
                            }
                        }
                        case "fault" -> {
                            BlockPos target = pos.east(2);
                            LevelChunk chunk = level.getChunkAt(target);
                            AttachmentType<Optional<StormWindow>> key = RidgeSurvey.Rite.FAULT.last.get();
                            put.accept(target, Blocks.CHISELED_DEEPSLATE.defaultBlockState());
                            BlockHitResult survey = new BlockHitResult(target.getCenter(), Direction.UP, target, false);
                            miner.setShiftKeyDown(true);
                            miner.setItemInHand(hand, new ItemStack(Items.AMETHYST_SHARD, 3));
                            Runnable use = () -> miner.gameMode.useItemOn(miner, level, miner.getMainHandItem(), hand, survey);
                            use.run();
                            use.run();
                            check(miner.getMainHandItem().getCount() == 2 && chunk.getData(key).isPresent(), "fault survey once");
                            miner.setShiftKeyDown(false);
                            for (int age : new int[]{99, 24000, 23999, 100}) {
                                chunk.setData(key, Optional.of(new StormWindow(target, level.getGameTime() - age)));
                                check(VeinSite.FAULT.ready(level, pos) == (age >= 100 && age < 24000), "fault age " + age);
                            }
                            check(!VeinSite.NIGHT.ready(level, pos), "fault cannot activate meteor");
                        }
                        case "bolt" -> StormChecks.run(level, pos);
                        case "night" -> {
                            BlockPos target = pos.east(2);
                            LevelChunk chunk = level.getChunkAt(target);
                            AttachmentType<Optional<StormWindow>> key = RidgeSurvey.Rite.METEOR.last.get();
                            chunk.removeData(key);
                            put.accept(target, Blocks.CRYING_OBSIDIAN.defaultBlockState());
                            BlockHitResult survey = new BlockHitResult(target.getCenter(), Direction.UP, target, false);
                            miner.setShiftKeyDown(true);
                            miner.setItemInHand(hand, new ItemStack(Items.FIRE_CHARGE, 3));
                            Runnable use = () -> miner.gameMode.useItemOn(miner, level, miner.getMainHandItem(), hand, survey);
                            use.run();
                            check(miner.getMainHandItem().getCount() == 3, "day survey");
                            clocks.setTotalTicks(clock, 13000);
                            check(!VeinSite.NIGHT.ready(level, pos), "night alone");
                            put.accept(target.above(2), Blocks.STONE.defaultBlockState());
                            use.run();
                            check(miner.getMainHandItem().getCount() == 3, "roof survey");
                            put.accept(target.above(2), Blocks.AIR.defaultBlockState());
                            use.run();
                            use.run();
                            check(miner.getMainHandItem().getCount() == 2 && chunk.getData(key).isPresent(), "survey once");
                            miner.setItemInHand(hand, Items.LANTERN.getDefaultInstance());
                            use.run();
                            Item cold = item("nature_sky");
                            check(miner.getInventory().countItem(cold) == 0 && Tests.hasTranslation(miner.hint, "cofire.meteor.settling"), "starfire too early");
                            for (int age : new int[]{99, 24000, 23999, 100}) {
                                chunk.setData(key, Optional.of(new StormWindow(target, level.getGameTime() - age)));
                                check(VeinSite.NIGHT.ready(level, pos) == (age >= 100 && age < 24000), "meteor age " + age);
                                if (age == 99 || age == 24000) {
                                    use.run();
                                    check(Tests.hasTranslation(miner.hint, age == 99 ? "cofire.meteor.settling" : "cofire.meteor.absent")
                                            && miner.getInventory().countItem(cold) == 0, "invalid lantern age " + age);
                                }
                            }
                            check(VeinSite.NIGHT.ready(level, target.west(10)) && !VeinSite.NIGHT.ready(level, target.west(11)), "meteor radius");
                            FakePlayer other = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Stargazer"));
                            other.setPos(miner.position());
                            other.setShiftKeyDown(true);
                            other.setItemInHand(hand, Items.LANTERN.getDefaultInstance());
                            for (int i = 1; i < 36; i++)
                                other.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
                            Runnable collect = () -> other.gameMode.useItemOn(other, level, other.getMainHandItem(), hand, survey);
                            collect.run();
                            check(other.getInventory().countItem(cold) == 0, "full inventory");
                            clocks.setTotalTicks(clock, 23000);
                            use.run();
                            check(Tests.hasTranslation(miner.hint, "cofire.meteor.daylight")
                                    && miner.getInventory().countItem(cold) == 0, "daylight lantern");
                            clocks.setTotalTicks(clock, 22999);
                            use.run();
                            use.run();
                            other.getInventory().setItem(1, ItemStack.EMPTY);
                            collect.run();
                            check(miner.getInventory().countItem(cold) == 1 && miner.getMainHandItem().is(Items.LANTERN)
                                    && other.getInventory().countItem(cold) == 0, "one starfire per event");
                            miner.setShiftKeyDown(false);
                            clocks.setTotalTicks(clock, 23000);
                            check(!VeinSite.NIGHT.ready(level, pos), "dawn");
                            clocks.setTotalTicks(clock, 22999);
                        }
                        case "blue" -> put.accept(pos.south(), Blocks.AIR.defaultBlockState());
                        case "ember" ->
                                put.accept(pos.east(), Blocks.CAMPFIRE.defaultBlockState().setValue(BlockStateProperties.LIT, false));
                        case "join" -> put.accept(pos.north(), Blocks.CALCITE.defaultBlockState());
                        case "axis" -> put.accept(pos.east(2).below(), Blocks.WATER.defaultBlockState());
                    }
                }
                List<ItemStack> mined = Block.getDrops(state, level, pos, null, miner, tool.getDefaultInstance());
                if (tool.getDefaultInstance().isDamageableItem() && tool != Items.BRUSH && tool != Items.SHEARS)
                    check(mined.size() == 1 && mined.getFirst().is(product), "mined " + name);
                else check(mined.isEmpty(), "special tool requires interaction " + name);
                miner.setItemInHand(hand, tool.getDefaultInstance());
                miner.gameMode.useItemOn(miner, level, miner.getMainHandItem(), hand, hit);
                check(level.getBlockState(pos).isAir() && miner.getInventory().countItem(product) == 1, "yield " + name);
                if (tool.getDefaultInstance().isDamageableItem())
                    check(miner.getMainHandItem().getDamageValue() == 1, "wear " + name);
                if (tool == Items.STRING || tool == Items.GLASS_BOTTLE)
                    check(miner.getInventory().countItem(tool) == 0, "spent " + name);
                if (name.equals("iron") || name.equals("red")) {
                    SingleRecipeInput input = new SingleRecipeInput(product.getDefaultInstance());
                    for (RecipeType<? extends AbstractCookingRecipe> type : List.of(RecipeType.SMELTING, RecipeType.BLASTING)) {
                        ItemStack out = level.getServer().getRecipeManager().getRecipeFor(type, input, level).orElseThrow().value().assemble(input);
                        check(out.is(item(name.equals("iron") ? "ringing_iron" : "cinnabar")), "smelting " + name);
                    }
                }
                if (name.equals("night")) check(miner.getMainHandItem().is(Items.COMPASS), "compass retained");
            } finally {
                if (name.equals("night")) {
                    level.getChunkAt(pos.east(2)).removeData(RidgeSurvey.Rite.METEOR.last.get());
                    clocks.setTotalTicks(clock, oldTime);
                }
                if (name.equals("ring")) level.getChunkAt(pos.east(2)).removeData(CofireAttachments.DIVERTED.get());
                if (name.equals("fault")) level.getChunkAt(pos.east(2)).removeData(RidgeSurvey.Rite.FAULT.last.get());
                saved.forEach((at, value) -> level.setBlock(at, value, 2));
            }
            count++;
        }
        check(count == 24, "count");
    }
}
