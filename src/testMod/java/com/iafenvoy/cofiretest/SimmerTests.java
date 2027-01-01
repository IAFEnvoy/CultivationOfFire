package com.iafenvoy.cofiretest;

import com.iafenvoy.cofire.crafting.CraftJournal;
import com.iafenvoy.cofire.crafting.Workshop;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.cofire.talisman.RainLamp;
import com.iafenvoy.cofire.world.Flame;
import com.iafenvoy.cofire.world.FlameGift;
import com.iafenvoy.cofire.world.FlameStudy;
import com.iafenvoy.mxt.registry.MxtAttachments;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

import java.util.ArrayList;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

import static com.iafenvoy.cofire.registry.CofireDataComponents.*;
import static net.minecraft.world.InteractionHand.MAIN_HAND;
import static net.minecraft.world.InteractionHand.OFF_HAND;

final class SimmerTests {

    static void run(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(2, 1, 2));
        BlockPos water = pos.east();
        level.setBlockAndUpdate(water, Blocks.WATER_CAULDRON.defaultBlockState());
        Identifier id = Identifier.parse("cofire:brook_4");
        Flame flame = Flame.lookupOrThrow(level.registryAccess(), id);
        Block lamp = BuiltInRegistries.BLOCK.getOptional(Identifier.parse("cofire:rain_lamp")).orElseThrow();
        level.setBlockAndUpdate(pos, lamp.defaultBlockState());
        level.setBlockAndUpdate(pos.below(), flame.foundation().value().defaultBlockState());
        level.setBlockAndUpdate(pos.west(), flame.neighbor().value().defaultBlockState());
        FakePlayer owner = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "LampKeeper"));
        owner.setPos(pos.south().getCenter());
        Consumer<Character> tap = side -> owner.gameMode.useItemOn(owner, level, owner.getMainHandItem(), MAIN_HAND,
                new BlockHitResult(pos.getCenter().add(side == 'E' ? .3 : -.3, .5, 0), Direction.UP, pos, false));
        owner.setItemInHand(MAIN_HAND, Items.CHARCOAL.getDefaultInstance());
        tap.accept('E');
        for (char c : flame.vents().toCharArray()) tap.accept(c);
        ArrayList<IntConsumer> trials = new ArrayList<>();
        for (int tick = 1; tick <= 103; tick++) {
            int t = tick;
            h.runAfterDelay(125 + t, () -> {
                if (trials.size() != 6) throw new IllegalStateException("missing simmer trials");
                trials.forEach(trial -> trial.accept(t));
            });
        }
        // A second batch would scorch at tick 93 if a replacement inherited heat.
        FakePlayer observer = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Relight"));
        ItemStack batch = CofireItems.POT.get().getDefaultInstance();
        batch.set(BREW.get(), 3);
        batch.set(FORMULA.get(), Identifier.parse("cofire:air_reed"));
        h.runAfterDelay(145, () -> {
            observer.setPos(pos.south().getCenter());
            observer.setItemInHand(MAIN_HAND, batch);
            observer.setShiftKeyDown(true);
            batch.getItem().onItemUseFirst(batch, new UseOnContext(observer, MAIN_HAND,
                    new BlockHitResult(pos.getCenter(), Direction.UP, pos, false)));
            observer.setShiftKeyDown(false);
        });
        for (int tick = 146; tick <= 239; tick++) {
            int at = tick;
            h.runAfterDelay(tick, () -> {
                if (at == 229) {
                    BlockState state = level.getBlockState(pos);
                    CompoundTag data = level.getBlockEntity(pos).saveWithFullMetadata(level.registryAccess());
                    BlockEntity replacement = BlockEntity.loadStatic(pos, state, data, level.registryAccess());
                    level.removeBlockEntity(pos);
                    level.setBlockEntity(Objects.requireNonNull(replacement));
                    if (RainLamp.activeId(level, pos).filter(id::equals).isEmpty())
                        throw new IllegalStateException("replacement not lit");
                }
                batch.getItem().inventoryTick(batch, level, observer, EquipmentSlot.MAINHAND);
                if (batch.get(BREW.get()) != 3) throw new IllegalStateException("heat carried across replacement");
            });
        }
        h.runAfterDelay(240, h::succeed);
        h.runAfterDelay(125, () -> {
            owner.setItemInHand(MAIN_HAND, Items.CHARCOAL.getDefaultInstance());
            tap.accept('E');
            if (!RainLamp.activeId(level, pos).orElseThrow().equals(id))
                throw new IllegalStateException("wrong lamp");
            for (int i = 0; i < 6; i++) {
                FakePlayer cook = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Simmer" + i));
                cook.setPos(pos.south().getCenter());
                if (i != 0) {
                    FlameStudy study = flame.gift().orElseThrow().study().orElseThrow();
                    cook.getData(MxtAttachments.CULTIVATION).setRealmStage(study.realm());
                    cook.getData(MxtAttachments.TECHNIQUE).addLearnedTechnique(study.affinity());
                    FlameGift.drawn(cook, id);
                    cook.setItemInHand(OFF_HAND, Items.CHARCOAL.getDefaultInstance());
                    FlameGift.invoke(cook, id);
                    if (!cook.getOffhandItem().isEmpty()) throw new IllegalStateException("gift");
                }
                ItemStack pot = (i == 1 ? CofireItems.PAN : CofireItems.POT).get().getDefaultInstance();
                Workshop.begin(pot);
                pot.set(BREW.get(), 3);
                pot.set(FORMULA.get(), Identifier.parse("cofire:air_reed"));
                if (i >= 4) pot.set(STABILITY.get(), 8);
                cook.setItemInHand(MAIN_HAND, pot);
                UseOnContext hit = new UseOnContext(cook, MAIN_HAND, new BlockHitResult(pos.getCenter(), Direction.UP, pos, false));
                cook.setShiftKeyDown(true);
                pot.getItem().onItemUseFirst(pot, hit);
                cook.setShiftKeyDown(false);
                int last = i < 2 ? 92 : i < 4 ? 94 : 102;
                boolean collect = i == 3 || i == 5;
                trials.add(t -> {
                    if (t > last + 1) return;
                    pot.getItem().inventoryTick(pot, level, cook, EquipmentSlot.MAINHAND);
                    if (t == last && collect) pot.getItem().onItemUseFirst(pot, hit);
                    int expected = collect && t >= last ? 4 : t > last ? 5 : 3;
                    if (pot.get(BREW.get()) != expected)
                        throw new IllegalStateException(cook.getName().getString() + " tick " + t + " expected " + expected + " got " + pot.get(BREW.get()));
                    if (t == last + 1) {
                        ItemStack replay = pot.copy();
                        BlockHitResult target = new BlockHitResult(water.getCenter(), Direction.UP, water, false);
                        UseOnContext take = new UseOnContext(cook, MAIN_HAND, target);
                        Identifier formula = Identifier.parse("cofire:air_reed");
                        cook.setItemInHand(OFF_HAND, Items.STICK.getDefaultInstance());
                        pot.getItem().onItemUseFirst(pot, take);
                        if (!ItemStack.matches(pot, replay) || Workshop.settled(level, pot))
                            throw new IllegalStateException("occupied hand settled batch");
                        cook.setItemInHand(OFF_HAND, ItemStack.EMPTY);
                        pot.getItem().onItemUseFirst(pot, take);
                        CraftJournal.Trials record = CraftJournal.of(cook).trials(formula);
                        if (record.lastHeat().size() != 1 || record.lastHeat().getFirst().stage() != 3
                                || record.lastHeat().getFirst().burnt() == collect
                                || record.lastHeat().getFirst().temperature() != (collect ? 460 : 465))
                            throw new IllegalStateException("condensation heat " + record);
                        if (cook.getOffhandItem().isEmpty() || record.successes() != (collect ? 1 : 0)
                                || record.failures() != (collect ? 0 : 1) || !Workshop.settled(level, replay))
                            throw new IllegalStateException("first payment " + record);
                        owner.setItemInHand(MAIN_HAND, replay);
                        owner.setItemInHand(OFF_HAND, ItemStack.EMPTY);
                        replay.getItem().onItemUseFirst(replay, new UseOnContext(owner, MAIN_HAND, target));
                        if (!owner.getOffhandItem().isEmpty() || replay.has(BREW.get()) || replay.has(FORMULA.get())
                                || replay.has(BATCH.get()) || replay.has(EXPERIENCE.get())
                                || !CraftJournal.of(owner).trials(formula).equals(new CraftJournal.Trials(0, 0)))
                            throw new IllegalStateException("duplicate batch rewarded");
                    }
                });
            }
        });
    }
}
