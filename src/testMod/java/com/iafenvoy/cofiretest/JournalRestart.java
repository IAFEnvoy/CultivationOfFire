package com.iafenvoy.cofiretest;

import com.iafenvoy.cofire.crafting.CraftJournal;
import com.iafenvoy.cofire.crafting.DryingRack;
import com.iafenvoy.cofire.crafting.HeatReading;
import com.iafenvoy.cofire.crafting.Workshop;
import com.iafenvoy.cofire.registry.CofireBlocks;
import com.iafenvoy.cofire.registry.CofireDataComponents;
import com.iafenvoy.mxt.data.cultivation.RealmStage;
import com.iafenvoy.mxt.data.item.PillComponent;
import com.iafenvoy.mxt.registry.MxtAttachments;
import com.iafenvoy.mxt.registry.MxtDataComponents;
import com.iafenvoy.mxt.registry.MxtItems;
import com.iafenvoy.mxt.registry.MxtResourceKeys;
import com.iafenvoy.saturn.attachment.ResourceHolderAttachment;
import com.iafenvoy.saturn.data.resource.Resource;
import com.iafenvoy.saturn.registry.SaturnAttachments;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.PlayerDataStorage;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

import static com.iafenvoy.cofiretest.AlchemyExpansionTests.ingredient;
import static net.minecraft.world.InteractionHand.MAIN_HAND;
import static net.minecraft.world.InteractionHand.OFF_HAND;

final class JournalRestart {
    private static final Identifier DEW = Identifier.parse("cofire:dew");
    private static final BlockPos FIRE = new BlockPos(8, 95, 8), HOT = FIRE.east(), WATER = FIRE.west();

    static void run(GameTestHelper helper) {
        verify(helper.getLevel().getServer());
        helper.succeed();
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new IllegalStateException("Journal restart: " + message);
    }

    private static void tap(ServerPlayer p, BlockPos pos) {
        ItemStack pot = p.getMainHandItem();
        pot.getItem().onItemUseFirst(pot, new UseOnContext(p, MAIN_HAND,
                new BlockHitResult(pos.getCenter(), Direction.UP, pos, false)));
    }

    private static void alternatives(ServerPlayer p, boolean second, ItemStack shared) {
        List<AlchemyExpansionTests.Recipe> routes = AlchemyExpansionTests.ALTERNATIVES;
        if (!shared.isEmpty()) {
            Holder.Reference<RealmStage> rank = p.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE)
                    .getOrThrow(ResourceKey.create(MxtResourceKeys.REALM_STAGE, Identifier.parse("cofire:zhuji")));
            p.getData(MxtAttachments.CULTIVATION).setRealmStage(rank);
            ResourceHolderAttachment wallet = p.getData(SaturnAttachments.RESOURCE_HOLDER);
            Holder<Resource> qi = rank.value().aura().value().resource();
            p.setItemInHand(MAIN_HAND, shared);
            for (int i = second ? 1 : 0; i < routes.size(); i += 2) {
                AlchemyExpansionTests.Recipe recipe = routes.get(i);
                wallet.set(qi, recipe.mana());
                p.setItemInHand(OFF_HAND, ingredient(recipe.main()));
                tap(p, FIRE);
                tap(p, FIRE);
                p.setItemInHand(OFF_HAND, ingredient(recipe.auxiliary()));
                tap(p, FIRE);
                p.setItemInHand(OFF_HAND, ingredient(recipe.catalyst()));
                tap(p, FIRE);
                tap(p, FIRE);
                tap(p, WATER);
                PillComponent pill = p.getOffhandItem().get(MxtDataComponents.PILL);
                check(pill != null && pill.pill().orElseThrow().is(Identifier.parse("cofire:" + recipe.key()))
                        && wallet.get(qi) == 0, "shared pot " + recipe.route());
                p.setItemInHand(OFF_HAND, ItemStack.EMPTY);
            }
            p.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
        }
        CraftJournal journal = CraftJournal.of(p);
        CraftJournal.Trials empty = new CraftJournal.Trials(0, 0);
        List<HeatReading> heat = List.of(new HeatReading(3, 400, false));
        CraftJournal.Trials success = new CraftJournal.Trials(1, 0, heat, heat);
        for (int i = 0; i < routes.size(); i++) {
            AlchemyExpansionTests.Recipe recipe = routes.get(i);
            CraftJournal.Trials trial = journal.trials(Identifier.parse("cofire:" + recipe.route()));
            check(trial.equals((i % 2 == 1) == second ? success : empty)
                            && empty.equals(journal.trials(Identifier.parse("cofire:" + recipe.key()))),
                    "recipe history " + p.getScoreboardName() + " " + recipe.route() + " " + trial);
        }
        System.out.println("JOURNAL_VARIANTS " + p.getScoreboardName() + " own=" + ((routes.size() + (second ? 0 : 1)) / 2) + " other=0 originals=0");
    }

    private static void clickRack(ServerPlayer p, BlockPos pos) {
        p.gameMode.useItemOn(p, p.level(), p.getMainHandItem(), MAIN_HAND,
                new BlockHitResult(pos.getCenter(), Direction.UP, pos, false));
    }

    private static void commissions(MinecraftServer server, String phase) {
        ServerLevel level = server.overworld();
        PlayerDataStorage storage = server.getPlayerList().getPlayerIo();
        List<NameAndId> profiles = List.of(NameAndId.createOffline("RackScribe"), NameAndId.createOffline("OldCourier"),
                NameAndId.createOffline("NewCourier"));
        List<FakePlayer> players = profiles.stream().map(profile -> {
            FakePlayer p = FakePlayerFactory.get(level, new GameProfile(profile.id(), profile.name()));
            storage.load(profile).ifPresent(tag -> p.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag)));
            level.addNewPlayer(p);
            return p;
        }).toList();
        FakePlayer owner = players.get(0);
        FakePlayer old = players.get(1);
        FakePlayer next = players.get(2);
        try {
            for (int i = 0; i < 2; i++) {
                BlockPos pos = FIRE.south(4).east(i * 2);
                DryingRack block = i == 0 ? CofireBlocks.DRYING_RACK.get() : CofireBlocks.WIDE_RACK.get();
                UUID batch = new UUID(193, i);
                for (FakePlayer p : players) p.setPos(pos.south().getCenter());
                if (phase.equals("JOURNAL_PENDING")) {
                    level.setBlockAndUpdate(pos, block.defaultBlockState());
                    DryingRack.Rack rack = (DryingRack.Rack) level.getBlockEntity(pos);
                    rack.hang(owner, pos, UUID.randomUUID(), new ItemStack(Items.PAPER), 0);
                    rack.hang(owner, pos, batch, new ItemStack(Items.MAP), 0);
                    clickRack(owner, pos);
                    check(owner.getMainHandItem().is(Items.PAPER) && rack.hasOutput(), "ready rack");
                    for (FakePlayer recipient : List.of(old, next)) {
                        ItemStack letter = new ItemStack(Items.PAPER);
                        letter.set(DataComponents.CUSTOM_NAME, Component.literal(recipient.getGameProfile().name()));
                        owner.setItemInHand(MAIN_HAND, letter);
                        clickRack(owner, pos);
                    }
                    owner.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
                    continue;
                }
                check(level.getBlockState(pos).is(block), "rack model restored");
                DryingRack.Rack rack = (DryingRack.Rack) level.getBlockEntity(pos);
                if (phase.equals("JOURNAL_COLLECTED")) {
                    check(rack.hasOutput() && !Workshop.settled(level, batch), "pending commission");
                    clickRack(old, pos);
                    check(old.getMainHandItem().isEmpty() && rack.hasOutput(), "superseded courier");
                    CompoundTag snapshot = rack.saveWithFullMetadata(level.registryAccess());
                    clickRack(next, pos);
                    check(next.getMainHandItem().is(Items.MAP) && !rack.hasOutput(), "restored authorization");
                    next.getInventory().setItem(6 + i, next.getMainHandItem());
                    next.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
                    level.removeBlockEntity(pos);
                    level.setBlockEntity(Objects.requireNonNull(BlockEntity.loadStatic(pos, level.getBlockState(pos),
                            snapshot, level.registryAccess())));
                }
                clickRack(next, pos);
                check(next.getMainHandItem().isEmpty() && next.getInventory().getItem(6 + i).is(Items.MAP)
                        && !((DryingRack.Rack) level.getBlockEntity(pos)).hasOutput()
                        && Workshop.settled(level, batch) && CraftJournal.of(owner).recent().contains(batch)
                        && !CraftJournal.of(next).recent().contains(batch), "rack rollback and attribution " + i);
            }
            for (FakePlayer p : players) storage.save(p);
            System.out.println("RACK_COMMISSION " + phase + " models=2");
        } finally {
            for (FakePlayer p : players) level.removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
        }
    }

    static void hotLamp(ServerLevel level, BlockPos pos) {
        Block lamp = BuiltInRegistries.BLOCK.getOptional(Identifier.parse("cofire:rain_lamp")).orElseThrow();
        IntegerProperty phase = (IntegerProperty) lamp.getStateDefinition().getProperty("phase");
        BlockState state = lamp.defaultBlockState().setValue(phase, 10);
        level.setBlockAndUpdate(pos, state);
        CompoundTag data = level.getBlockEntity(pos).saveWithFullMetadata(level.registryAccess());
        data.putString("seed", "cofire:abyss_10");
        level.removeBlockEntity(pos);
        level.setBlockEntity(Objects.requireNonNull(BlockEntity.loadStatic(pos, state, data, level.registryAccess())));
    }

    private static void verify(MinecraftServer server) {
        ServerLevel level = server.overworld();
        level.getChunkAt(FIRE);
        PlayerDataStorage storage = server.getPlayerList().getPlayerIo();
        NameAndId first = NameAndId.createOffline("DewCook");
        NameAndId second = NameAndId.createOffline("AshCook");
        boolean fresh = storage.load(first).isEmpty();
        check(fresh == storage.load(second).isEmpty(), "partial player data");
        if (fresh) {
            level.setBlockAndUpdate(FIRE, Blocks.CAMPFIRE.defaultBlockState());
            level.setBlockAndUpdate(WATER, Blocks.WATER_CAULDRON.defaultBlockState());
            hotLamp(level, HOT);
        }
        ItemStack shared = fresh ? ingredient("double_pot") : ItemStack.EMPTY;
        String marker = null;
        for (NameAndId profile : List.of(first, second)) {
            FakePlayer p = FakePlayerFactory.get(level, new GameProfile(profile.id(), profile.name()));
            storage.load(profile).ifPresent(tag -> p.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag)));
            p.setPos(FIRE.south().getCenter());
            boolean burnt = profile.equals(second);
            alternatives(p, burnt, shared);
            List<HeatReading> expected = List.of(new HeatReading(3, burnt ? 705 : 400, burnt));
            CraftJournal.Trials trials = new CraftJournal.Trials(burnt ? 0 : 1, burnt ? 1 : 0, expected, burnt ? List.of() : expected);
            CraftJournal.Trials empty = new CraftJournal.Trials(0, 0);
            String phase;
            if (fresh) {
                ItemStack pot = BuiltInRegistries.ITEM.getOptional(Identifier.parse("cofire:double_pot")).orElseThrow().getDefaultInstance();
                p.setItemInHand(MAIN_HAND, pot);
                p.setItemInHand(OFF_HAND, Items.DANDELION.getDefaultInstance());
                tap(p, FIRE);
                tap(p, FIRE);
                p.setItemInHand(OFF_HAND, Items.SWEET_BERRIES.getDefaultInstance());
                tap(p, FIRE);
                tap(p, burnt ? HOT : FIRE);
                check(expected.equals(pot.get(CofireDataComponents.HEAT_TRACE.get())), "pending " + profile);
                check(empty.equals(CraftJournal.of(p).trials(DEW)), "early payment");
                phase = "JOURNAL_PENDING";
            } else if (p.getMainHandItem().has(CofireDataComponents.BATCH.get())) {
                ItemStack pot = p.getMainHandItem();
                check(expected.equals(pot.get(CofireDataComponents.HEAT_TRACE.get())) && !Workshop.settled(level, pot), "restore unfinished");
                check(empty.equals(CraftJournal.of(p).trials(DEW)), "pending journal");
                p.getInventory().setItem(8, pot.copy());
                tap(p, WATER);
                ItemStack out = p.getOffhandItem();
                check(burnt ? out.is(MxtItems.ALCHEMY_DREGS.get()) : out.get(MxtDataComponents.PILL).pill().orElseThrow().is(DEW), "output");
                check(trials.equals(CraftJournal.of(p).trials(DEW)) && !pot.has(CofireDataComponents.HEAT_TRACE.get()), "commit");
                phase = "JOURNAL_COLLECTED";
            } else {
                check(trials.equals(CraftJournal.of(p).trials(DEW)), "personal history " + profile);
                ItemStack replay = p.getInventory().getItem(8);
                check(Workshop.settled(level, replay) && expected.equals(replay.get(CofireDataComponents.HEAT_TRACE.get())), "settled copy");
                p.setItemInHand(MAIN_HAND, replay.copy());
                p.setItemInHand(OFF_HAND, ItemStack.EMPTY);
                tap(p, WATER);
                check(p.getOffhandItem().isEmpty() && !p.getMainHandItem().has(CofireDataComponents.HEAT_TRACE.get())
                        && trials.equals(CraftJournal.of(p).trials(DEW)), "replay");
                phase = "JOURNAL_RESTORED";
            }
            check(marker == null || marker.equals(phase), "different phases");
            marker = phase;
            storage.save(p);
            storage.load(profile).orElseThrow();
        }
        commissions(server, marker);
        System.out.println(marker + " DewCook=400 AshCook=705");
    }
}
