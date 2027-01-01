package com.iafenvoy.cofiretest;

import com.google.gson.JsonElement;
import com.iafenvoy.cofire.crafting.CraftJournal;
import com.iafenvoy.cofire.crafting.DryingRack;
import com.iafenvoy.cofire.crafting.Workshop;
import com.iafenvoy.cofire.cultivation.*;
import com.iafenvoy.cofire.cultivation.MonthlyStudy.Book;
import com.iafenvoy.cofire.registry.CofireAttachments;
import com.iafenvoy.cofire.registry.CofireBlocks;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.mxt.attachment.CultivationAttachment;
import com.iafenvoy.mxt.attachment.TribulationAttachment;
import com.iafenvoy.mxt.data.Tribulation;
import com.iafenvoy.mxt.data.aura.Aura;
import com.iafenvoy.mxt.data.cultivation.Cultivation;
import com.iafenvoy.mxt.data.cultivation.RealmStage;
import com.iafenvoy.mxt.data.cultivation.SpiritRoot;
import com.iafenvoy.mxt.data.formation.Formation;
import com.iafenvoy.mxt.registry.MxtAttachments;
import com.iafenvoy.mxt.registry.MxtDataComponents;
import com.iafenvoy.mxt.registry.MxtResourceKeys;
import com.iafenvoy.mxt.runtime.alchemy.SpiritHerbGrowthService;
import com.iafenvoy.mxt.runtime.cultivation.CultivationMethodService;
import com.iafenvoy.mxt.runtime.cultivation.CultivationService;
import com.iafenvoy.mxt.runtime.cultivation.ItemAuraService;
import com.iafenvoy.mxt.runtime.formation.FormationInstance;
import com.iafenvoy.mxt.runtime.formation.FormationWorldAttachment;
import com.iafenvoy.mxt.runtime.formation.FormationWorldService;
import com.iafenvoy.mxt.runtime.tribulation.TribulationService;
import com.iafenvoy.mxt.runtime.world.AuraResult;
import com.iafenvoy.mxt.runtime.world.AuraService;
import com.iafenvoy.saturn.attachment.ResourceHolderAttachment;
import com.iafenvoy.saturn.data.resource.Resource;
import com.iafenvoy.saturn.registry.SaturnAttachments;
import com.iafenvoy.saturn.util.formula.FormulaContext;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.PlayerDataStorage;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import static com.iafenvoy.cofire.cultivation.MonthlyStudy.bonus;
import static com.iafenvoy.cofiretest.Tests.item;
import static net.minecraft.world.InteractionHand.MAIN_HAND;
import static net.minecraft.world.InteractionHand.OFF_HAND;

final class StudyTests {

    static void check(boolean ok, String why) {
        if (!ok) throw new IllegalStateException("study " + why);
    }

    private static TestSession visitor(ServerLevel world, BlockPos table) {
        TestSession session = TestSession.scribe(world, table);
        ServerPlayer p = session.player();

        p.setShiftKeyDown(true);

        return session;
    }

    static void run(GameTestHelper h) {
        ServerLevel world = h.getLevel();
        BlockPos table = h.absolutePos(new BlockPos(2, 1, 2));
        Tests.room(world, table, Direction.EAST);
        TestSession first = visitor(world, table);
        ServerPlayer p = first.player();
        EmbeddedChannel channel = first.channel();
        world.setBlockAndUpdate(table.below(), Blocks.STONE.defaultBlockState());
        world.setBlockAndUpdate(table, Blocks.WHITE_CARPET.defaultBlockState());
        Consumer<BlockPos> tap = pos -> p.gameMode.useItemOn(p, world, p.getMainHandItem(), MAIN_HAND,
                new BlockHitResult(pos.getCenter(), Direction.UP, pos, false));

        CultivationAttachment spirit = p.getData(MxtAttachments.CULTIVATION);
        Holder.Reference<RealmStage> rank = world.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE).get(Identifier.parse("cofire:lianqi")).orElseThrow();
        Holder<Aura> aura = rank.value().aura();
        spirit.setRealmStage(rank);
        spirit.setCultivationProgress(aura, 0);
        ItemStack bread = new ItemStack(Items.BREAD, 6);
        ItemStack shard = new ItemStack(item("shard"), 8);
        check(ItemAuraService.find(p, shard).isEmpty(), "automatic shard fuel");
        p.setItemInHand(MAIN_HAND, shard);
        tap.accept(table);
        check(shard.getCount() == 8 && spirit.cultivationProgress(aura) == 0, "unpaid");
        p.setItemInHand(MAIN_HAND, bread);
        tap.accept(table);
        tap.accept(table);
        check(bread.getCount() == 5, "one ration");
        p.setItemInHand(MAIN_HAND, shard);
        long before = world.getGameTime();
        Runnable fast = () -> {
            p.setPos(table.getBottomCenter().add(0, .0625, 0));
            p.setOnGround(true);
            p.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
            p.setItemInHand(OFF_HAND, new ItemStack(Items.CLOCK));
            tap.accept(table);
            tap.accept(table);
        };
        pulse(p, 20);
        double daily = 3.5 / 36000;
        check(Math.abs(spirit.cultivationProgress(aura) - daily) < 1e-8, "daily beat");
        p.setPos(table.getBottomCenter().add(0, .0625, 0));
        p.setOnGround(true);
        p.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
        tap.accept(table);
        tap.accept(table);
        pulse(p, 20);
        double normal = 9d / 36000;
        check(Math.abs(spirit.cultivationProgress(aura) - daily - normal) < 1e-8, "normal beat");
        TestSession second = visitor(world, table);
        ServerPlayer other = second.player();
        other.setPos(table.getBottomCenter().add(0, .0625, 0));
        other.setOnGround(true);
        CultivationAttachment otherSpirit = other.getData(MxtAttachments.CULTIVATION);
        otherSpirit.setRealmStage(rank);
        otherSpirit.setCultivationProgress(aura, 0);
        Runnable click = () -> other.gameMode.useItemOn(other, world, other.getMainHandItem(), MAIN_HAND,
                new BlockHitResult(table.getCenter(), Direction.UP, table, false));
        other.setItemInHand(MAIN_HAND, new ItemStack(Items.BREAD));
        click.run();
        other.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
        click.run();
        click.run();
        pulse(other, 20);
        check(Math.abs(otherSpirit.cultivationProgress(aura) - daily) < 1e-8, "exclusive seat");
        p.setPos(table.south().getCenter());
        pulse(p, 21);
        click.run();
        click.run();
        pulse(other, 20);
        check(Math.abs(otherSpirit.cultivationProgress(aura) - daily - normal) < 1e-8, "reclaim seat");
        world.setBlockAndUpdate(table, Blocks.AIR.defaultBlockState());
        pulse(other, 1);
        world.setBlockAndUpdate(table, Blocks.WHITE_CARPET.defaultBlockState());
        second.channel().finishAndReleaseAll();
        check(Math.abs(spirit.cultivationProgress(aura) - 2 * daily - normal) < 1e-8, "left seat");
        fast.run();
        p.setHealth(10);
        pulse(p, 20);
        check(Math.abs(spirit.cultivationProgress(aura) - 2 * daily - normal) < 1e-8, "injury");
        p.setHealth(p.getMaxHealth());
        fast.run();
        pulse(p, 2999);
        p.setItemInHand(MAIN_HAND, shard);
        tap.accept(table);
        tap.accept(table);
        check(shard.getCount() == 8, "early");
        pulse(p, 1);
        double mixed = 9 + 2 * (daily - normal);
        check(Math.abs(spirit.cultivationProgress(aura) - mixed) < 1e-7, "mixed " + spirit.cultivationProgress(aura));
        tap.accept(table);
        check(shard.getCount() == 8, "preview");
        tap.accept(table);
        tap.accept(table);
        check(shard.getCount() == 7 && Math.abs(spirit.cultivationProgress(aura) - mixed * 1.25) < 1e-6, "one slot");
        spirit.setRealmStage(rank.value().nextRealm().orElseThrow());
        spirit.setCultivationProgress(aura, 0);
        p.setItemInHand(MAIN_HAND, bread);
        tap.accept(table);
        fast.run();
        pulse(p, 3000);
        p.setItemInHand(MAIN_HAND, shard);
        tap.accept(table);
        tap.accept(table);
        check(shard.getCount() == 6 && Math.abs(spirit.cultivationProgress(aura) - 9.45) < 1e-6, "lower rank");
        check(bonus("cofire:lianqi", 10, 10, 29.75, 50) == .25, "year remainder");
        check(bonus("cofire:lianqi", 10, 10, 30, 50) == 0, "year full");
        check(bonus("cofire:lianqi", 10, 10, 0, 10.125) == .125, "threshold");
        check(bonus("cofire:lianqi", 15, 3, 0, 50) == 3, "item cap");
        check(bonus("cofire:jindan", 10, 10, 0, 50) == 0, "two ranks below");
        spirit.setRealmStage(rank.value().nextRealm().orElseThrow().value().nextRealm().orElseThrow());
        spirit.setCultivationProgress(aura, 0);
        p.setItemInHand(MAIN_HAND, bread);
        tap.accept(table);
        fast.run();
        pulse(p, 3000);
        p.setItemInHand(MAIN_HAND, shard);
        tap.accept(table);
        tap.accept(table);
        check(shard.getCount() == 6 && Math.abs(spirit.cultivationProgress(aura) - 9) < 1e-6, "reject stale offering");
        p.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
        tap.accept(table);
        tap.accept(table);
        check(Math.abs(spirit.cultivationProgress(aura) - 9) < 1e-6, "empty hand");
        p.setItemInHand(MAIN_HAND, bread);
        tap.accept(table);
        fast.run();
        pulse(p, 40);
        check(Math.abs(spirit.cultivationProgress(aura) - 9 - 3 * normal - daily) < 1e-6, "partial cap " + spirit.cultivationProgress(aura));
        check(bread.getCount() == 2 && world.getGameTime() == before, "rations or clock");
        Holder.Reference<SpiritRoot> plain = world.registryAccess().lookupOrThrow(MxtResourceKeys.SPIRIT_ROOT).get(Identifier.parse("cofire:plain")).orElseThrow();
        p.getData(MxtAttachments.SPIRIT_IDENTITY).setSpiritRoots(List.of(plain));
        double last = spirit.cultivationProgress(aura);
        pulse(p, 20);
        check(Math.abs(spirit.cultivationProgress(aura) - last - daily * 1.04) < 1e-8, "root rate");
        BlockPos furnace = table.east();
        world.setBlockAndUpdate(furnace.above(2), Blocks.STONE.defaultBlockState());
        world.setBlockAndUpdate(furnace, Blocks.BLAST_FURNACE.defaultBlockState());
        ItemStack charcoal = new ItemStack(Items.CHARCOAL, 3);
        p.setItemInHand(MAIN_HAND, charcoal);
        tap.accept(furnace);
        check(charcoal.getCount() == 3 && LandSurvey.rate(p) == 1, "cold furnace");
        world.setBlockAndUpdate(furnace, Blocks.BLAST_FURNACE.defaultBlockState().setValue(BlockStateProperties.LIT, true));
        tap.accept(furnace);
        check(charcoal.getCount() == 2 && LandSurvey.rate(p) == 1.2, "cave survey " + charcoal + " " + world.dimension() + " sky=" + world.canSeeSky(furnace.above()) + " " + world.getBlockState(furnace) + " effect=" + p.hasEffect(MobEffects.FIRE_RESISTANCE) + " shift=" + p.isShiftKeyDown());
        p.removeEffect(MobEffects.FIRE_RESISTANCE);
        tap.accept(furnace);
        check(charcoal.getCount() == 2 && !p.hasEffect(MobEffects.FIRE_RESISTANCE), "survey cooldown");
        check(LandSurvey.rateAt(p, Level.OVERWORLD, furnace.above(8), before + 23999) == 1.2, "eight blocks");
        check(LandSurvey.rateAt(p, Level.OVERWORLD, furnace.above(8).east(), before) == 1, "outside");
        check(LandSurvey.rateAt(p, Level.NETHER, furnace, before) == 1, "dimension");
        check(LandSurvey.rateAt(p, Level.OVERWORLD, furnace, before + 24000) == 1, "expiry");
        last = spirit.cultivationProgress(aura);
        pulse(p, 20);
        check(Math.abs(spirit.cultivationProgress(aura) - last - daily * 1.04 * 1.2) < 1e-8, "land and root");
        TestSession third = visitor(world, table);
        ServerPlayer monk = third.player();
        monk.setPos(table.getBottomCenter().add(0, .0625, 0));
        monk.setOnGround(true);
        CultivationAttachment monkSpirit = monk.getData(MxtAttachments.CULTIVATION);
        monkSpirit.setRealmStage(rank);
        monkSpirit.setCultivationProgress(aura, 0);
        Consumer<BlockPos> action = pos -> monk.gameMode.useItemOn(monk, world, monk.getMainHandItem(), MAIN_HAND,
                new BlockHitResult(pos.getCenter(), Direction.UP, pos, false));
        monk.setItemInHand(MAIN_HAND, new ItemStack(Items.CHARCOAL, 2));
        action.accept(furnace);
        check(monk.getMainHandItem().getCount() == 2 && LandSurvey.rate(monk) == 1, "shared survey use");
        BlockPos secondFurnace = table.north();
        world.setBlockAndUpdate(secondFurnace.above(2), Blocks.STONE.defaultBlockState());
        world.setBlockAndUpdate(secondFurnace, world.getBlockState(furnace));
        action.accept(secondFurnace);
        check(LandSurvey.rate(monk) == 1.2, "independent adjacent site");
        monk.setItemInHand(MAIN_HAND, new ItemStack(Items.BREAD));
        action.accept(table);
        check(monk.getMainHandItem().isEmpty(), "monk start " + world.getBlockState(table) + " " + monk.onGround() + " " + monk.isShiftKeyDown());
        monk.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
        monk.setItemInHand(OFF_HAND, new ItemStack(Items.CLOCK));
        action.accept(table);
        action.accept(table);
        pulse(monk, 20);
        check(Math.abs(monkSpirit.cultivationProgress(aura) - .072) < 1e-6, "survey first beat " + monkSpirit.cultivationProgress(aura) + " rate " + LandSurvey.rate(monk));
        pulse(monk, 2980);
        check(Math.abs(monkSpirit.cultivationProgress(aura) - 10.8) < 1e-6, "survey fast retreat " + monkSpirit.cultivationProgress(aura) + " rate " + LandSurvey.rate(monk));
        monk.setItemInHand(MAIN_HAND, new ItemStack(item("shard"), 2));
        action.accept(table);
        action.accept(table);
        check(Math.abs(monkSpirit.cultivationProgress(aura) - 13.5) < 1e-6 && monk.getMainHandItem().getCount() == 1, "survey bonus once");
        monkSpirit.setRealmStage(monk.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE).get(Identifier.parse("cofire:zhuji")).orElseThrow());
        monkSpirit.setCultivationProgress(aura, 0);
        BlockPos hearth = table.south();
        world.setBlockAndUpdate(hearth.above(2), Blocks.STONE.defaultBlockState());
        world.setBlockAndUpdate(hearth, world.getBlockState(furnace));
        for (int month = 0; month < 2; month++) {
            monk.setItemInHand(MAIN_HAND, new ItemStack(Items.BREAD));
            action.accept(table);
            monk.removeEffect(MobEffects.FIRE_RESISTANCE);
            monk.setItemInHand(OFF_HAND, new ItemStack(item("ember_core")));
            monk.setItemInHand(MAIN_HAND, new ItemStack(Items.CHARCOAL));
            action.accept(hearth);
            check(monk.getMainHandItem().isEmpty() == (month == 0) && monk.getOffhandItem().getCount() == 1, "witness cooldown");
            monk.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
            monk.setItemInHand(OFF_HAND, new ItemStack(Items.CLOCK));
            action.accept(table);
            action.accept(table);
            pulse(monk, 3000);
            monk.setItemInHand(MAIN_HAND, new ItemStack(item("ember_core"), 2));
            action.accept(table);
            action.accept(table);
            double expected = month == 0 ? 13.5 : 24.84;
            check(Math.abs(monkSpirit.cultivationProgress(aura) - expected) < 1e-6 && monk.getMainHandItem().getCount() == 1,
                    "verified month " + month + " progress " + monkSpirit.cultivationProgress(aura));
        }
        third.channel().finishAndReleaseAll();
        BlockPos soil = table.west();
        BlockPos crop = soil.above();
        world.setBlockAndUpdate(soil, Blocks.FARMLAND.defaultBlockState());
        world.setBlockAndUpdate(crop, CofireBlocks.CROP_HERB_STITCH.get().defaultBlockState()
                .setValue(BlockStateProperties.PERSISTENT, true).setValue(CofireBlocks.POLLINATED, true));
        world.getChunkAt(crop).getData(MxtAttachments.HERB_CHUNK).set(crop, 2, world.getGameTime());
        p.setItemInHand(MAIN_HAND, new ItemStack(Items.WOODEN_HOE));
        tap.accept(soil);
        check(LandSurvey.rate(p) == 1.2, "unclipped");
        p.setItemInHand(MAIN_HAND, new ItemStack(Items.SHEARS));
        tap.accept(crop);
        tap.accept(crop);
        check(p.getInventory().countItem(item("herb_stitch")) == 1 && p.getMainHandItem().getDamageValue() == 1, "clip once");
        check(world.getBlockState(crop).getValue(CofireBlocks.CLIPPED)
                && !world.getBlockState(crop).getValue(CofireBlocks.POLLINATED)
                && p.getInventory().countItem(item("sow_herb_stitch")) == 0, "clipping resets pollen without extra seed");
        boolean aged = false;
        for (int n = 0; n < 36; n++) {
            ItemStack stack = p.getInventory().getItem(n);
            if (stack.is(item("herb_stitch"))) aged = stack.getOrDefault(MxtDataComponents.HERB_AGE, 0) == 2;
        }
        check(aged && SpiritHerbGrowthService.ageAt(world, crop, world.getBlockState(crop)).orElseThrow() == 0, "clipped age");
        p.setItemInHand(MAIN_HAND, new ItemStack(Items.WOODEN_HOE));
        tap.accept(soil);
        check(LandSurvey.rate(p) == 1.1 && p.hasEffect(MobEffects.HASTE), "herb plot replaces cave");
        channel.finishAndReleaseAll();
        migration(world, table);
        finalTrial(world, table);
        hivePact(world, table);
        TestSession fourth = visitor(world, table);
        ServerPlayer smith = fourth.player();
        smith.setPos(table.getBottomCenter());
        smith.setOnGround(true);
        CultivationAttachment cultivation = smith.getData(MxtAttachments.CULTIVATION);
        cultivation.setRealmStage(smith.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE).get(Identifier.parse("cofire:jindan")).orElseThrow());
        cultivation.setCultivationProgress(aura, 0);
        BlockPos bench = table.east();
        BlockPos fire = bench.below();
        world.setBlockAndUpdate(fire, Blocks.CAMPFIRE.defaultBlockState());
        world.setBlockAndUpdate(bench, CofireBlocks.FORGE_BENCH.get().defaultBlockState());
        Runnable study = () -> smith.gameMode.useItemOn(smith, world, smith.getMainHandItem(), MAIN_HAND,
                new BlockHitResult(table.getCenter(), Direction.UP, table, false));
        smith.setItemInHand(MAIN_HAND, new ItemStack(Items.BREAD));
        study.run();
        check(smith.getMainHandItem().isEmpty(), "jindan start");
        smith.setShiftKeyDown(false);
        smith.setItemInHand(MAIN_HAND, new ItemStack(item("alloy")));
        smith.setItemInHand(OFF_HAND, new ItemStack(item("ember_core")));
        Runnable fold = () -> {
            for (double x : new double[]{0, -.35, .35})
                smith.gameMode.useItemOn(smith, world, smith.getMainHandItem(), MAIN_HAND,
                        new BlockHitResult(bench.getCenter().add(x, .5, 0), Direction.UP, bench, false));
        };
        fold.run();
        world.setBlockAndUpdate(fire, Blocks.AIR.defaultBlockState());
        h.runAfterDelay(5, () -> {
            check(smith.getMainHandItem().is(item("alloy")) && smith.getOffhandItem().is(item("ember_core")), "interrupted reforge");
            world.setBlockAndUpdate(fire, Blocks.CAMPFIRE.defaultBlockState());
            fold.run();
        });
        h.runAfterDelay(61, () -> check(smith.getMainHandItem().is(item("alloy")), "no early marrow"));
        h.runAfterDelay(68, () -> {
            check(smith.getMainHandItem().is(item("marrow")) && smith.getOffhandItem().isEmpty(), "marrow after holding");
            ItemStack marrow = smith.getMainHandItem();
            smith.setShiftKeyDown(true);
            smith.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
            smith.setItemInHand(OFF_HAND, new ItemStack(Items.CLOCK));
            study.run();
            study.run();
            pulse(smith, 3000);
            smith.setItemInHand(MAIN_HAND, new ItemStack(item("clay")));
            study.run();
            study.run();
            check(smith.getMainHandItem().is(item("clay")), "wrong offering");
            smith.setItemInHand(MAIN_HAND, marrow);
            study.run();
            study.run();
            check(smith.getMainHandItem().isEmpty() && Math.abs(cultivation.cultivationProgress(aura) - 11.25) < 1e-6,
                    "marrow settlement " + cultivation.cultivationProgress(aura));
            BlockPos desk = table.above(2);
            BlockPos upper = desk.above();
            Tests.room(world, desk, Direction.EAST);
            Tests.room(world, upper, Direction.EAST);
            BlockPos wide = upper.east();
            world.setBlockAndUpdate(wide, BuiltInRegistries.BLOCK.getOptional(Identifier.parse("cofire:wide_drying_rack")).orElseThrow().defaultBlockState());
            DryingRack.Rack smallRack = (DryingRack.Rack) world.getBlockEntity(desk.east());
            DryingRack.Rack bigRack = (DryingRack.Rack) world.getBlockEntity(wide);
            check(StudyStation.highest(smith).value() == 0, "idle racks");
            smallRack.hang(smith, desk, UUID.randomUUID(), new ItemStack(Items.PAPER), 15);
            bigRack.hang(smith, upper, UUID.randomUUID(), new ItemStack(Items.PAPER), 8);
            smith.setItemInHand(MAIN_HAND, new ItemStack(Items.BREAD));
            study.run();
            check(smith.getMainHandItem().isEmpty(), "station month");
            h.runAfterDelay(4, () -> {
                StudyStation.Bonus best = StudyStation.highest(smith);
                check(best.pos().equals(wide) && best.value() == 2 && StudyStation.highest(p).value() == 0, "owner and maximum");
                check(best.applied(14.5) == .5 && best.rate(14.5) == 15 && best.applied(16) == 0, "station cap");
                smith.setPos(table.west(9).getCenter());
                check(StudyStation.highest(smith).value() == 0, "station range");
                smith.setPos(table.getBottomCenter());
                smith.setOnGround(true);
                pulse(smith, 20);
                check(Math.abs(cultivation.cultivationProgress(aura) - 11.25 - 12 * .35 / 36000) < 1e-8, "station day credit");
            });
            h.runAfterDelay(11, () -> check(StudyStation.highest(smith).value() == 1, "wide ready"));
            h.runAfterDelay(19, () -> {
                check(StudyStation.highest(smith).value() == 0, "all ready");
                fourth.channel().finishAndReleaseAll();
                h.succeed();
            });
        });
    }

    @SuppressWarnings("unchecked")
    private static void migration(ServerLevel world, BlockPos table) {
        AttachmentType<Book> key = (AttachmentType<Book>) NeoForgeRegistries.ATTACHMENT_TYPES
                .getValue(Identifier.parse("cofire:monthly_study"));
        TestSession visitor = visitor(world, table);
        ServerPlayer p = visitor.player();
        CultivationAttachment spirit = p.getData(MxtAttachments.CULTIVATION);
        Holder.Reference<RealmStage> rank = p.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE).get(Identifier.parse("cofire:lianqi")).orElseThrow();
        Holder<Aura> aura = rank.value().aura();
        spirit.setRealmStage(rank);
        spirit.setCultivationProgress(aura, 0);
        Codec<Book> codec = Book.CODEC.codec();
        NbtOps ops = NbtOps.INSTANCE;
        long today = world.getServer().overworld().getGameTime() / 24000;
        long year = today / 360;
        CompoundTag legacy = new CompoundTag();
        legacy.putString("realm", "cofire:lianqi");
        legacy.putLong("year", year);
        legacy.putDouble("spent", 29.75);
        legacy.putInt("ticks", 12000);
        Runnable tap = () -> p.gameMode.useItemOn(p, world, p.getMainHandItem(), MAIN_HAND,
                new BlockHitResult(table.getCenter(), Direction.UP, table, false));
        ItemStack shard = new ItemStack(item("shard"), 4);
        p.setItemInHand(MAIN_HAND, shard);
        p.setData(key, codec.parse(ops, legacy).getOrThrow());
        tap.run();
        Book half = p.getData(key);
        check(half.ticks() == 360000 && half.base() == 1.75 && half.spent() == 29.75 && half.proofs() == 0, "half legacy month");
        p.setData(key, codec.parse(ops, codec.encodeStart(ops, half).getOrThrow()).getOrThrow());
        tap.run();
        check(spirit.cultivationProgress(aura) == 1.75 && shard.getCount() == 4, "migration paid once");
        legacy.putInt("ticks", 0);
        spirit.setCultivationProgress(aura, 0);
        p.setData(key, codec.parse(ops, legacy).getOrThrow());
        tap.run();
        check(spirit.cultivationProgress(aura) == 3.5 && shard.getCount() == 4, "legacy ready preview");
        tap.run();
        check(spirit.cultivationProgress(aura) == 3.75 && p.getData(key).spent() == 30 && shard.getCount() == 3, "legacy annual remainder");
        tap.run();
        check(shard.getCount() == 3 && spirit.cultivationProgress(aura) == 3.75, "settled once");
        Book lastDay = new Book(1234, 0, 30, "cofire:zhuji", 2.5, 359, 1440000, 3);
        Book next = lastDay.dated(360);
        check(next.year() == 1 && next.day() == 360 && next.spent() == 0 && next.fast() == 0
                && next.proofs() == 3 && next.ticks() == 1234 && next.base() == 2.5, "year rollover");
        Book tomorrow = next.dated(361);
        check(tomorrow.proofs() == 3 && tomorrow.year() == 1, "proof survives day");
        legacy.putLong("year", year - 1);
        legacy.putDouble("spent", 30);
        legacy.putInt("ticks", 24001);
        p.setData(key, codec.parse(ops, legacy).getOrThrow());
        tap.run();
        check(p.getData(key).ticks() == 720000 && p.getData(key).base() == 0 && p.getData(key).spent() == 0
                && spirit.cultivationProgress(aura) == 3.75, "legacy invalid remainder");
        p.setData(key, new Book(0, year - 1, 30, "cofire:lianqi", 3.5, today - 360, 4800, 0));
        tap.run();
        check(p.getData(key).year() == year && p.getData(key).fast() == 0 && p.getData(key).spent() == 0 && shard.getCount() == 3, "persist rollover");
        tap.run();
        check(shard.getCount() == 2 && p.getData(key).spent() == .875, "new year credit");
        Book ready = new Book(0, 0, 0, "cofire:lianqi", 3.5, 358, 4800, 0);
        check(ready.sameSettlement(ready.dated(359)) && !ready.sameSettlement(ready.dated(360)), "preview across year");
        p.setData(key, new Book(0, year, 1, "cofire:lianqi", 3.5, today, 0, 0));
        tap.run();
        p.setData(key, new Book(0, year, 2, "cofire:lianqi", 3.5, today, 0, 0));
        tap.run();
        check(shard.getCount() == 2 && p.getData(key).spent() == 2, "stale quote replaced");
        tap.run();
        check(shard.getCount() == 1 && p.getData(key).spent() == 2.875, "replacement quote settled");
        BlockState original = world.getBlockState(table);
        world.setBlockAndUpdate(table, Blocks.CRAFTING_TABLE.defaultBlockState());
        ItemStack paper = new ItemStack(CofireItems.REED_PAPER.get(), 2);
        ItemStack ink = new ItemStack(CofireItems.CINNABAR_MATERIAL.get(), 2);
        AttachmentType<Optional<PracticeNotes.Draft>> draft = CofireAttachments.PRACTICE_DRAFT.get();
        p.setItemInHand(MAIN_HAND, paper);
        p.setItemInHand(OFF_HAND, ItemStack.EMPTY);
        tap.run();
        check(p.getData(draft).isEmpty() && paper.getCount() == 2, "missing cinnabar");
        p.setItemInHand(OFF_HAND, ink);
        tap.run();
        PracticeNotes.Draft pending = p.getData(draft).orElseThrow();
        tap.run();
        check(pending.ready() == world.getGameTime() + 400 && ink.getCount() == 2 && paper.getCount() == 2, "drying notes");
        p.setData(draft, Optional.of(new PracticeNotes.Draft(pending.desk(), world.getGameTime())));
        for (int slot = 0; slot < 36; slot++)
            if (p.getInventory().getItem(slot).isEmpty())
                p.getInventory().setItem(slot, new ItemStack(Items.STONE, 64));
        tap.run();
        List<ItemEntity> notes = world.getEntitiesOfClass(ItemEntity.class,
                p.getBoundingBox().inflate(2), e -> e.getItem().is(CofireItems.TEXT_PRACTICE.get()));
        check(notes.size() == 1 && ink.getCount() == 1 && paper.getCount() == 1 && p.getData(draft).isEmpty(), "full inventory notes");
        ItemStack copy = notes.getFirst().getItem().copy();
        notes.getFirst().discard();
        CompoundTag snapshot = copy.get(DataComponents.CUSTOM_DATA).copyTag().getCompound("cofire:practice").orElseThrow();
        AttachmentType<PracticeNotes.History> history = CofireAttachments.PRACTICE_HISTORY.get();
        check(PracticeNotes.History.CODEC.codec().parse(ops, snapshot).getOrThrow().equals(p.getData(history)), "notes snapshot");
        TestSession reader = visitor(world, table);
        ServerPlayer other = reader.player();
        other.setItemInHand(MAIN_HAND, copy);
        other.setShiftKeyDown(false);
        copy.use(world, other, MAIN_HAND);
        check(other.getData(history).latest().isEmpty(), "reading must not transfer cultivation");
        other.setShiftKeyDown(true);
        other.setItemInHand(OFF_HAND, new ItemStack(Items.PAPER));
        copy.use(world, other, MAIN_HAND);
        check(other.getOffhandItem().is(Items.PAPER), "guide consumed paper");
        check(other.getPersistentData().contains("cofire:guide_flame") && !p.getPersistentData().contains("cofire:guide_flame"), "personal flame guide");
        reader.channel().finishAndReleaseAll();
        world.setBlockAndUpdate(table, original);
        visitor.channel().finishAndReleaseAll();
    }

    static BlockPos relief(ServerPlayer p) {
        ServerLevel world = p.level();
        BlockPos at = p.blockPosition().above(20);
        Identifier id = Identifier.parse("cofire:ward");
        Holder.Reference<Formation> ward = p.registryAccess().lookupOrThrow(MxtResourceKeys.FORMATION).get(id).orElseThrow();
        world.setBlockAndUpdate(at, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
        for (Direction d : Direction.Plane.HORIZONTAL)
            world.setBlockAndUpdate(at.relative(d, 2), Blocks.POLISHED_ANDESITE.defaultBlockState());
        world.setBlockAndUpdate(at.above(), Blocks.CAMPFIRE.defaultBlockState());
        ResourceHolderAttachment wallet = p.getData(SaturnAttachments.RESOURCE_HOLDER);
        Holder<Resource> qi = p.registryAccess().lookupOrThrow(MxtResourceKeys.AURA).get(Identifier.parse("cofire:hearth")).orElseThrow().value().resource();
        wallet.set(qi, 108);
        FormationWorldService.activate(world, at, id, ward.value(), wallet,
                FormulaContext.of(p), p.getUUID()).getData().orElseThrow();
        check(wallet.get(qi) == 90, "relief cost");
        ItemStack old = p.getMainHandItem();
        Vec3 start = p.position();
        boolean crouch = p.isShiftKeyDown();
        p.setPos(at.north(2).getBottomCenter());
        p.setShiftKeyDown(true);
        p.setItemInHand(MAIN_HAND, CofireItems.MANUAL.get().getDefaultInstance());
        p.gameMode.useItemOn(p, world, p.getMainHandItem(), MAIN_HAND,
                new BlockHitResult(at.getCenter().add(0, 0, -0.5), Direction.NORTH, at, false));
        p.setItemInHand(MAIN_HAND, old);
        p.setShiftKeyDown(crouch);
        p.setPos(start);
        return at;
    }

    static void removeRelief(ServerLevel world, BlockPos at) {
        FormationWorldService.deactivate(world, at);
        world.removeBlock(at.above(), false);
        world.removeBlock(at, false);
        for (Direction d : Direction.Plane.HORIZONTAL) world.removeBlock(at.relative(d, 2), false);
    }

    private static void trialRecovery(ServerPlayer original, boolean death, boolean passed) {
        ServerLevel world = original.level();
        TestSession session = TestSession.open(world, original.getGameProfile());
        ServerPlayer restored = session.player();
        try {
            if (death) {
                EventHooks.onPlayerClone(restored, original, true);
            } else {
                NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(original));
                PlayerDataStorage storage = world.getServer().getPlayerList().getPlayerIo();
                storage.save(original);
                restored.load(TagValueInput.create(ProblemReporter.DISCARDING, world.registryAccess(),
                        storage.load(new NameAndId(original.getGameProfile())).orElseThrow()));
            }
            Holder.Reference<RealmStage> rank = world.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE).get(Identifier.parse("cofire:hedao")).orElseThrow();
            Holder<Aura> aura = rank.value().aura();
            CultivationAttachment spirit = restored.getData(MxtAttachments.CULTIVATION);
            check(rank.equals(spirit.realmStage(aura)) && spirit.cultivationProgress(aura) == 2400
                    && restored.getData(SaturnAttachments.RESOURCE_HOLDER).get(aura.value().resource()) == 90, "trial balance");
            check(!restored.hasData(CofireAttachments.TRIAL_SITE.get())
                    && restored.getData(MxtAttachments.TRIBULATION).tribulation().isEmpty()
                    && restored.getData(CofireAttachments.TRIAL_PASSED.get()) == passed, "trial recovery");
            if (!death) {
                restored.connection.markClientLoaded();
                ResourceHolderAttachment wallet = restored.getData(SaturnAttachments.RESOURCE_HOLDER);
                FormulaContext ctx = FormulaContext.of(restored);
                check(restored.getMainHandItem().is(Items.NETHER_STAR), "lost offering");
                CultivationService.attempt(restored, spirit, wallet, aura, ctx, () -> true);
                if (passed) {
                    check(spirit.realmStage(aura).is(Identifier.parse("cofire:dujie"))
                            && !restored.hasData(CofireAttachments.TRIAL_PASSED.get())
                            && restored.getMainHandItem().isEmpty() && wallet.get(aura.value().resource()) == 0
                            && restored.getData(MxtAttachments.TRIBULATION).tribulation().isEmpty(), "redeem proof after reload");
                } else {
                    check(rank.equals(spirit.realmStage(aura)) && wallet.get(aura.value().resource()) == 90
                            && restored.getMainHandItem().is(Items.NETHER_STAR), "unearned breakthrough after logout");
                    check(SoloTrial.handle(restored, aura) && restored.getData(MxtAttachments.TRIBULATION)
                            .tribulation().isPresent(), "restart after disk reload");
                    spirit.setRealmStage(world.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE)
                            .get(Identifier.parse("cofire:dongxu")).orElseThrow());
                    RealmAccess.reconcile(restored);
                    check(restored.getData(MxtAttachments.TRIBULATION).tribulation().isEmpty()
                            && !restored.hasData(CofireAttachments.TRIAL_SITE.get())
                            && !restored.hasData(CofireAttachments.TRIAL_RELIEF.get()), "live trial survived demotion");
                }
            } else if (passed) {
                RealmAccess.reconcile(restored);
                check(restored.getData(CofireAttachments.TRIAL_PASSED.get()), "lost proof in same realm");
                spirit.resetCultivation();
                RealmAccess.reconcile(restored);
                spirit.setRealmStage(rank);
                spirit.setCultivationProgress(aura, 2400);
                RealmAccess.reconcile(restored);
                restored.setItemInHand(MAIN_HAND, new ItemStack(Items.NETHER_STAR));
                ResourceHolderAttachment wallet = restored.getData(SaturnAttachments.RESOURCE_HOLDER);
                wallet.set(aura.value().resource(), 90);
                CultivationService.attempt(restored, spirit, wallet, aura,
                        FormulaContext.of(restored), () -> true);
                check(rank.equals(spirit.realmStage(aura)) && wallet.get(aura.value().resource()) == 90
                        && restored.getMainHandItem().is(Items.NETHER_STAR)
                        && !restored.getData(CofireAttachments.TRIAL_PASSED.get()), "old proof redeemed after reset");
            }
            System.out.println("COFIRE_TRIAL_RECOVERY death=" + death + " passed=" + passed);
        } finally {
            session.channel().finishAndReleaseAll();
        }
    }

    private static void finalTrial(ServerLevel world, BlockPos table) {
        TestSession guest = visitor(world, table);
        ServerPlayer p = guest.player();
        CultivationAttachment spirit = p.getData(MxtAttachments.CULTIVATION);
        Holder.Reference<RealmStage> rank = p.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE).get(Identifier.parse("cofire:hedao")).orElseThrow();
        Holder<Aura> aura = rank.value().aura();
        spirit.setRealmStage(rank);
        spirit.setCultivationProgress(aura, 2400);
        ResourceHolderAttachment wallet = p.getData(SaturnAttachments.RESOURCE_HOLDER);
        wallet.set(aura.value().resource(), 90);
        p.setItemInHand(MAIN_HAND, new ItemStack(Items.NETHER_STAR));
        FormulaContext ctx = FormulaContext.of(p);
        CultivationService.attempt(p, spirit, wallet, aura, ctx, () -> true);
        TribulationAttachment trial = p.getData(MxtAttachments.TRIBULATION);
        check(trial.tribulation().isEmpty() && spirit.realmStage(aura).equals(rank), "cannot bypass solo");
        check(SoloTrial.handle(p, aura) && trial.tribulation().isEmpty(), "relief required");
        TestSession helper = visitor(world, table);
        ServerPlayer keeper = helper.player();
        BlockPos fire = table.above(20);
        Vec3 start = p.position();
        world.setBlockAndUpdate(fire, Blocks.CAMPFIRE.defaultBlockState());
        p.setPos(fire.north().getBottomCenter());
        keeper.setPos(fire.south().getBottomCenter());
        Consumer<ServerPlayer> tap = who -> {
            who.setShiftKeyDown(true);
            who.setItemInHand(MAIN_HAND, CofireItems.MANUAL.get().getDefaultInstance());
            who.gameMode.useItemOn(who, world, who.getMainHandItem(), MAIN_HAND,
                    new BlockHitResult(fire.getCenter(), Direction.UP, fire, false));
            who.setShiftKeyDown(false);
        };
        WatchMeals.start(p);
        tap.accept(p);
        tap.accept(keeper);
        tap.accept(p);
        tap.accept(keeper);
        check(WatchMeals.ledger(p).running() && !WatchMeals.ledger(keeper).running(), "withdrawn offer");
        tap.accept(p);
        tap.accept(keeper);
        check(WatchMeals.ledger(p).running() && !WatchMeals.ledger(keeper).running(), "consent pending");
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(keeper));
        TestSession reconnect = TestSession.open(world, keeper.getGameProfile());
        try {
            ServerPlayer returning = reconnect.player();
            returning.connection.markClientLoaded();
            returning.setGameMode(GameType.SURVIVAL);
            returning.setPos(keeper.position());
            tap.accept(returning);
            check(WatchMeals.ledger(p).running() && !WatchMeals.ledger(returning).running(), "stale consent after reconnect");
            NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(returning));
        } finally {
            reconnect.channel().finishAndReleaseAll();
        }
        tap.accept(keeper);
        check(WatchMeals.ledger(p).running(), "fresh consent required");
        keeper.setPos(fire.south(6).getCenter());
        WatchRelay.onLevelTickPost(
                new LevelTickEvent.Post(() -> true, world));
        keeper.setPos(fire.south().getBottomCenter());
        tap.accept(keeper);
        check(WatchMeals.ledger(p).running() && !WatchMeals.ledger(keeper).running(), "stale consent after leaving fire");
        WatchRelay.onLivingDeath(
                new LivingDeathEvent(keeper, keeper.damageSources().generic()));
        tap.accept(keeper);
        check(WatchMeals.ledger(p).running() && !WatchMeals.ledger(keeper).running(), "stale consent after death");
        tap.accept(keeper);
        check(!WatchMeals.ledger(p).running() && WatchMeals.ledger(keeper).running(), "shift transferred");
        RealmAccess.reconcile(keeper);
        p.setPos(start);
        p.setItemInHand(MAIN_HAND, new ItemStack(Items.NETHER_STAR));
        check(SoloTrial.handle(p, aura) && trial.tribulation().isPresent(), "companion covers");
        TestSession bystander = visitor(world, table);
        ServerPlayer other = bystander.player();
        other.setPos(start.add(16, 0, 0));
        world.addNewPlayer(other);
        try {
            SoloTrial.checkSite(p);
            check(trial.tribulation().isPresent(), "observer outside perimeter");
            other.setGameMode(GameType.SPECTATOR);
            other.setPos(start.add(1, 0, 0));
            SoloTrial.checkSite(p);
            check(trial.tribulation().isPresent(), "spectator interrupted storm");
            other.setGameMode(GameType.SURVIVAL);
            SoloTrial.checkSite(p);
            check(trial.tribulation().isEmpty() && SoloTrial.handle(p, aura) && trial.tribulation().isEmpty()
                    && wallet.get(aura.value().resource()) == 90 && p.getMainHandItem().is(Items.NETHER_STAR), "intrusion");
            other.setPos(start.add(16, 0, 0));
            check(SoloTrial.handle(p, aura) && trial.tribulation().isPresent(), "retry after intrusion");
            System.out.println("COFIRE_RELAY consentReset=logout,distance,death intrusion=blocked spectator=ignored retry=ok");
        } finally {
            world.removePlayerImmediately(other, Entity.RemovalReason.DISCARDED);
            bystander.channel().finishAndReleaseAll();
        }
        keeper.setPos(fire.south(7).getBottomCenter());
        SoloTrial.checkSite(p);
        check(trial.tribulation().isEmpty() && spirit.cultivationProgress(aura) == 2400, "keeper left");
        WatchMeals.cancel(keeper);
        keeper.setPos(fire.south().getBottomCenter());
        check(SoloTrial.handle(p, aura) && trial.tribulation().isEmpty(), "closed shift cannot cover");
        helper.channel().finishAndReleaseAll();
        world.removeBlock(fire, false);
        BlockPos ward = relief(p);
        WatchMeals.start(p);
        check(SoloTrial.handle(p, aura) && trial.tribulation().isEmpty(), "no simultaneous watch");
        WatchMeals.cancel(p);
        check(SoloTrial.handle(p, aura) && trial.tribulation().isPresent(), "start solo");
        world.setBlockAndUpdate(ward.above(), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        SoloTrial.checkSite(p);
        check(trial.tribulation().isEmpty(), "extinguished relief");
        world.setBlockAndUpdate(ward.above(), Blocks.CAMPFIRE.defaultBlockState());
        check(SoloTrial.handle(p, aura) && trial.tribulation().isPresent(), "relit");
        world.removeBlock(ward.east(2), false);
        SoloTrial.checkSite(p);
        check(trial.tribulation().isEmpty(), "broken relief foot");
        world.setBlockAndUpdate(ward.east(2), Blocks.POLISHED_ANDESITE.defaultBlockState());
        check(SoloTrial.handle(p, aura) && trial.tribulation().isPresent(), "repaired foot");

        SoloTrial.onLivingDeath(new LivingDeathEvent(p, p.damageSources().generic()));
        trialRecovery(p, true, false);
        check(trial.tribulation().isEmpty() && !p.hasData(CofireAttachments.TRIAL_SITE.get())
                && SoloTrial.handle(p, aura) && trial.tribulation().isPresent(), "retry after death event");
        trialRecovery(p, false, false);
        check(trial.tribulation().isEmpty() && !p.hasData(CofireAttachments.TRIAL_SITE.get())
                && SoloTrial.handle(p, aura) && trial.tribulation().isPresent(), "retry after logout event");

        Vec3 origin = p.position();
        p.setPos(origin.add(10, 0, 0));
        SoloTrial.checkSite(p);
        check(trial.tribulation().isEmpty() && spirit.cultivationProgress(aura) == 2400
                && wallet.get(aura.value().resource()) == 90 && p.getMainHandItem().is(Items.NETHER_STAR), "retry intact");
        p.setPos(origin);
        check(SoloTrial.handle(p, aura), "retry");
        Holder<Tribulation> storm = trial.tribulation().orElseThrow();
        int hits = 0, lastHit = 0;
        for (int t = 1; t <= 800 && trial.tribulation().isPresent(); t++) {
            if (p.invulnerableTime > 0) p.invulnerableTime--;
            float hp = p.getHealth();
            TribulationService.tick(p, trial, storm, world.getGameTime() + t, ctx);
            if (p.getHealth() < hp) {
                int delay = hits % 3 == 0 ? 100 : 44 - 10 * (hits / 3);
                check(t - lastHit >= delay && t - lastHit <= delay + 2, "storm interval " + (t - lastHit));
                lastHit = t;
                check(hp - p.getHealth() == 2 + hits / 3, "wave damage " + hits);
                hits++;
                if (hits == 3 || hits == 6) {
                    ItemStack potion = PotionContents.createItemStack(Items.POTION,
                            Potions.STRONG_HEALING);
                    check(potion.finishUsingItem(world, p).is(Items.GLASS_BOTTLE), "healing potion consumed");
                }
            }
        }
        removeRelief(world, ward);
        check(hits == 9 && trial.tribulation().isEmpty() && p.isAlive(), "nine bolts resolved " + hits);
        System.out.println("COFIRE_NINE retries=death,logout,leave hits=" + hits + " health=" + p.getHealth());
        trialRecovery(p, true, true);
        trialRecovery(p, false, true);
        wallet.set(aura.value().resource(), 0);
        CultivationService.attempt(p, spirit, wallet, aura, ctx, () -> true);
        check(spirit.realmStage(aura).equals(rank) && !SoloTrial.handle(p, aura), "keep proof on refusal");
        wallet.set(aura.value().resource(), 90);
        CultivationService.attempt(p, spirit, wallet, aura, ctx, () -> true);
        check(trial.tribulation().isEmpty() && p.getMainHandItem().isEmpty()
                && wallet.get(aura.value().resource()) == 0, "one payment without another storm");
        check(CultivationService.remainingProgressForChain(spirit, aura, ctx) == 3000, "terminal room");
        Holder.Reference<Cultivation> method = p.registryAccess().lookupOrThrow(MxtResourceKeys.CULTIVATION)
                .get(Identifier.parse("cofire:hearth")).orElseThrow();
        AuraResult zone = AuraService.getPositionAura(world, p.blockPosition());
        long now = world.getGameTime();
        wallet.set(aura.value().resource(), 10);
        CultivationMethodService.start(spirit, method, method.value(), now, () -> true);
        for (int t = 1; t <= 20; t++)
            CultivationMethodService.tick(p, spirit, wallet, zone, method, method.value(), now + t, ctx, () -> true);
        check(spirit.cultivationProgress(aura) > 0 && spirit.cultivationProgress(aura) < 2, "terminal breathing");
        for (int i = 1; i <= 8; i++) {
            int threshold = (3000 * i + 8) / 9;
            double amount = threshold - 1 - spirit.cultivationProgress(aura);
            check(Math.abs(CultivationService.addProgressForChain(spirit, aura, amount, ctx) - amount) < 1e-7
                    && CultivationService.minorStage(aura, spirit, ctx) == i - 1, "before cut " + i);
            check(CultivationService.addProgress(p, aura, 1, ctx) == 1
                    && CultivationService.minorStage(aura, spirit, ctx) == i, "after cut " + i);
        }
        check(CultivationService.addProgress(p, aura, 500, ctx) == 333
                && CultivationService.remainingProgressForChain(spirit, aura, ctx) == 0
                && CultivationService.addProgressForChain(spirit, aura, 1, ctx) == 0
                && spirit.cultivationProgress(aura) == 3000
                && CultivationService.preview(p, aura, ctx).nextRealm() == null, "terminal cap");
        double before = wallet.get(aura.value().resource());
        for (int t = 21; t <= 30; t++)
            CultivationMethodService.tick(p, spirit, wallet, zone, method, method.value(), now + t, ctx, () -> true);
        check(spirit.cultivating() && wallet.get(aura.value().resource()) >= before
                && spirit.cultivationProgress(aura) == 3000, "no qi drain at cap");
        CultivationMethodService.stop(p, spirit, method, method.value(), now + 30);
        BlockPos stone = table.east();
        BlockState saved = world.getBlockState(stone);
        world.setBlockAndUpdate(stone, Blocks.LODESTONE.defaultBlockState());
        p.setItemInHand(MAIN_HAND, CofireItems.MANUAL.get().getDefaultInstance());
        p.setShiftKeyDown(true);
        Runnable choose = () -> p.gameMode.useItemOn(p, world, p.getMainHandItem(), MAIN_HAND,
                new BlockHitResult(stone.getCenter(), Direction.UP, stone, false));
        choose.run();
        spirit.setCultivationProgress(aura, 2999);
        choose.run();
        spirit.setCultivationProgress(aura, 3000);
        choose.run();
        check(FinalVow.current(p).isEmpty(), "no early confirmation");
        choose.run();
        check(FinalVow.current(p).orElseThrow().anchor().orElseThrow().pos().equals(stone), "stay anchored");
        p.setItemInHand(OFF_HAND, new ItemStack(Items.FEATHER));
        choose.run();
        WatchMeals.start(p);
        FormationWorldAttachment wards = world.getData(MxtAttachments.FORMATION_WORLD);
        BlockPos center = stone.south(5);
        FormationInstance vowWard = WardTests.protection();
        check(wards.put(center, vowWard), "ward at vow anchor");
        try {
            FinalVow.protect(p);
            check(!p.hasEffect(MobEffects.FIRE_RESISTANCE), "ward suspends watch");
            FinalVow.choose(p, stone);
            check(!p.hasData(CofireAttachments.VOW_REQUEST.get()), "ward cancels confirmation");
        } finally {
            wards.remove(center);
        }
        world.setBlockAndUpdate(stone, Blocks.AIR.defaultBlockState());
        FinalVow.protect(p);
        check(!p.hasEffect(MobEffects.FIRE_RESISTANCE), "missing anchor suspends watch");
        world.setBlockAndUpdate(stone, Blocks.LODESTONE.defaultBlockState());
        FinalVow.protect(p);
        check(p.hasEffect(MobEffects.FIRE_RESISTANCE), "stay guards watch");
        p.removeEffect(MobEffects.FIRE_RESISTANCE);
        choose.run();
        WatchMeals.cancel(p);
        FinalVow.protect(p);
        check(!p.hasEffect(MobEffects.FIRE_RESISTANCE), "off duty");
        choose.run();
        check(FinalVow.current(p).orElseThrow().path() == FinalVow.Path.STAY, "watch blocks confirmation");
        choose.run();
        FinalVow.Vow vow = FinalVow.current(p).orElseThrow();
        check(vow.path() == FinalVow.Path.ASCEND && vow.anchor().isEmpty() && spirit.cultivationProgress(aura) == 3000, "ascend");
        p.setOnGround(false);
        p.getMainHandItem().getItem().use(world, p, MAIN_HAND);
        check(p.hasEffect(MobEffects.SLOW_FALLING), "ascended glide");
        JsonElement encoded = FinalVow.Vow.CODEC.encodeStart(JsonOps.INSTANCE, vow).getOrThrow();
        check(FinalVow.Vow.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow().equals(vow), "vow codec");
        p.setItemInHand(OFF_HAND, new ItemStack(Items.BOOK));
        choose.run();
        choose.run();
        check(FinalVow.current(p).orElseThrow().equals(vow), "untrained teacher");
        Identifier design = Identifier.parse("minecraft:iron_sword");
        for (int n = 0; n < 3; n++)
            CraftJournal.record(p, new Workshop.Completion(UUID.randomUUID(), Workshop.Craft.FORGING,
                    p.getUUID(), world.dimension().identifier(), table, design, design, true, now), null);
        choose.run();
        choose.run();
        GlobalPos anchor = FinalVow.current(p).orElseThrow().anchor().orElseThrow();
        TestSession pupil = visitor(world, table);
        ServerPlayer student = pupil.player();
        student.setItemInHand(OFF_HAND, new ItemStack(Items.PAPER));
        student.setItemInHand(MAIN_HAND, CofireItems.MANUAL.get().getDefaultInstance());
        Runnable attend = () -> student.gameMode.useItemOn(student, world, student.getMainHandItem(), MAIN_HAND,
                new BlockHitResult(stone.getCenter(), Direction.UP, stone, false));
        Vec3 home = p.position();
        world.addNewPlayer(p);
        try {
            p.setPos(stone.above(10).getCenter());
            attend.run();
            check(CraftJournal.of(student).entries().isEmpty(), "teacher away");
            p.setPos(home);
            check(wards.put(center, vowWard), "ward at lecture");
            try {
                attend.run();
                check(!FinalVow.canAttend(p, student, anchor) && CraftJournal.of(student).entries().isEmpty(),
                        "protected lecture");
            } finally {
                wards.remove(center);
            }
            attend.run();
            attend.run();
            check(CraftJournal.of(student).entries().size() == 1 && student.getOffhandItem().is(Items.PAPER)
                    && CraftJournal.of(student).find(Workshop.Craft.FORGING, design).orElseThrow().successes() == 0, "lesson only");
            student.setPos(stone.above(10).getCenter());
            check(!FinalVow.canAttend(p, student, anchor), "outside lecture");
        } finally {
            world.removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
            pupil.channel().finishAndReleaseAll();
        }
        world.setBlockAndUpdate(stone, saved);
        guest.channel().finishAndReleaseAll();
    }

    private static void hivePact(ServerLevel world, BlockPos table) {
        TestSession keeper = visitor(world, table);
        TestSession other = visitor(world, table);
        ServerPlayer p = keeper.player();
        p.setPos(table.getBottomCenter());
        p.setOnGround(true);
        CultivationAttachment spirit = p.getData(MxtAttachments.CULTIVATION);
        Holder.Reference<RealmStage> rank = p.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE).get(Identifier.parse("cofire:yuanying")).orElseThrow();
        Holder<Aura> aura = rank.value().aura();
        spirit.setRealmStage(rank);
        spirit.setCultivationProgress(aura, 0);
        BlockPos box = table.north();
        BlockPos flower = box.east();
        BlockState empty = Blocks.BEEHIVE.defaultBlockState();
        IntegerProperty honey = BeehiveBlock.HONEY_LEVEL;
        world.setBlockAndUpdate(box, empty);
        BiConsumer<ServerPlayer, BlockPos> use = (who, pos) ->
                who.gameMode.useItemOn(who, world, who.getMainHandItem(), MAIN_HAND, new BlockHitResult(pos.getCenter(), Direction.UP, pos, false));
        p.setItemInHand(MAIN_HAND, new ItemStack(Items.BREAD));
        use.accept(p, table);
        check(p.getMainHandItem().isEmpty(), "hive month");
        ItemStack comb = new ItemStack(Items.HONEYCOMB, 3);
        p.setItemInHand(MAIN_HAND, comb);
        use.accept(p, box);
        check(comb.getCount() == 3, "no flowers");
        world.setBlockAndUpdate(flower.below(), Blocks.DIRT.defaultBlockState());
        world.setBlockAndUpdate(flower, Blocks.POPPY.defaultBlockState());
        world.setBlockAndUpdate(box, empty.setValue(honey, 5));
        use.accept(p, box);
        check(comb.getCount() == 3, "pre-filled hive");
        world.setBlockAndUpdate(box, empty);
        use.accept(p, box);
        use.accept(p, box);
        check(comb.getCount() == 2, "sign once");
        ItemStack brush = new ItemStack(Items.BRUSH);
        p.setItemInHand(MAIN_HAND, brush);
        world.setBlockAndUpdate(box, empty.setValue(honey, 4));
        use.accept(p, box);
        check(brush.getDamageValue() == 0 && world.getBlockState(box).getValue(honey) == 4, "immature honey");
        world.setBlockAndUpdate(box, empty.setValue(honey, 5));
        other.player().setItemInHand(MAIN_HAND, new ItemStack(Items.BRUSH));
        use.accept(other.player(), box);
        check(world.getBlockState(box).getValue(honey) == 5, "owner only");
        BlockState wild = CofireBlocks.CROP_HERB_STITCH.get().defaultBlockState().setValue(BlockStateProperties.AGE_3, 3);
        BlockPos target = box.above(3);
        world.setBlockAndUpdate(box.above(), wild.setValue(BlockStateProperties.PERSISTENT, true));
        world.setBlockAndUpdate(box.above(2), wild.setValue(BlockStateProperties.AGE_3, 2));
        world.setBlockAndUpdate(target, wild);
        world.setBlockAndUpdate(target.above(), wild);
        check(PollenTrail.nearest(p, box).orElseThrow().equals(target), "nearest ripe wild herb");
        use.accept(p, box);
        use.accept(p, box);
        check(world.getBlockState(target) == wild, "trail preserves herb");
        world.setBlockAndUpdate(target, Blocks.AIR.defaultBlockState());
        use.accept(p, box);
        Item bread = item("bee_bread");
        check(world.getBlockState(box).getValue(honey) == 0 && p.getInventory().countItem(bread) == 1 && brush.getDamageValue() == 1, "tend");
        world.setBlockAndUpdate(box, Blocks.AIR.defaultBlockState());
        world.setBlockAndUpdate(box, empty);
        p.setItemInHand(MAIN_HAND, comb);
        use.accept(p, box);
        check(comb.getCount() == 2, "season claim after replacement");
        p.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
        p.setItemInHand(OFF_HAND, new ItemStack(Items.CLOCK));
        use.accept(p, table);
        use.accept(p, table);
        pulse(p, 3000);
        int slot = p.getInventory().findSlotMatchingItem(bread.getDefaultInstance());
        p.setItemInHand(MAIN_HAND, p.getInventory().removeItem(slot, 1));
        use.accept(p, table);
        check(p.getMainHandItem().is(bread), "preview hive");
        use.accept(p, table);
        check(p.getMainHandItem().isEmpty() && Math.abs(spirit.cultivationProgress(aura) - 11.25) < 1e-6, "hive settlement " + spirit.cultivationProgress(aura));
        keeper.channel().finishAndReleaseAll();
        other.channel().finishAndReleaseAll();
    }

    private static void pulse(ServerPlayer player, int n) {
        PlayerTickEvent.Post event = new PlayerTickEvent.Post(player);
        for (int i = 0; i < n; i++) NeoForge.EVENT_BUS.post(event);
    }
}

