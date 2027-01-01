package com.iafenvoy.cofiretest;

import com.iafenvoy.cofire.crafting.CraftJournal;
import com.iafenvoy.cofire.crafting.Workshop;
import com.iafenvoy.cofire.cultivation.FinalVow;
import com.iafenvoy.cofire.cultivation.SoloTrial;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.mxt.attachment.CultivationAttachment;
import com.iafenvoy.mxt.attachment.TribulationAttachment;
import com.iafenvoy.mxt.data.Tribulation;
import com.iafenvoy.mxt.data.aura.Aura;
import com.iafenvoy.mxt.data.cultivation.RealmStage;
import com.iafenvoy.mxt.registry.MxtAttachments;
import com.iafenvoy.mxt.registry.MxtResourceKeys;
import com.iafenvoy.mxt.runtime.cultivation.CultivationService;
import com.iafenvoy.mxt.runtime.tribulation.TribulationService;
import com.iafenvoy.saturn.attachment.ResourceHolderAttachment;
import com.iafenvoy.saturn.data.resource.Resource;
import com.iafenvoy.saturn.registry.SaturnAttachments;
import com.iafenvoy.saturn.util.formula.FormulaContext;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.PlayerDataStorage;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

import java.util.Optional;
import java.util.UUID;

import static net.minecraft.world.InteractionHand.MAIN_HAND;
import static net.minecraft.world.InteractionHand.OFF_HAND;

final class VowRestart {
    static void run(GameTestHelper helper) {
        verify(helper.getLevel().getServer());
        helper.succeed();
    }

    private static void check(boolean ok, String reason) {
        if (!ok) throw new IllegalStateException("Vow restart: " + reason);
    }

    private static void verify(MinecraftServer server) {
        ServerLevel world = server.overworld();
        BlockPos stone = new BlockPos(8, 95, 8);
        world.getChunkAt(stone);
        NameAndId profile = NameAndId.createOffline("VowKeeper");
        FakePlayer p = FakePlayerFactory.get(world, new GameProfile(profile.id(), profile.name()));
        PlayerDataStorage storage = server.getPlayerList().getPlayerIo();
        Optional<CompoundTag> saved = storage.load(profile);
        saved.ifPresent(tag -> p.load(TagValueInput.create(ProblemReporter.DISCARDING, world.registryAccess(), tag)));
        CultivationAttachment spirit = p.getData(MxtAttachments.CULTIVATION);
        Registry<RealmStage> realms = world.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE);
        Holder.Reference<RealmStage> hedao = realms.get(Identifier.parse("cofire:hedao")).orElseThrow();
        Holder.Reference<RealmStage> dujie = realms.get(Identifier.parse("cofire:dujie")).orElseThrow();
        Holder<Aura> aura = hedao.value().aura();
        Holder<Resource> qi = aura.value().resource();
        ResourceHolderAttachment wallet = p.getData(SaturnAttachments.RESOURCE_HOLDER);
        TribulationAttachment trial = p.getData(MxtAttachments.TRIBULATION);
        FormulaContext ctx = FormulaContext.of(p);
        if (FinalVow.current(p).filter(v -> v.path() == FinalVow.Path.TEACH).isPresent()) {
            classroom(server, p, stone);
            return;
        }
        String marker;
        if (saved.isEmpty()) {
            world.setBlockAndUpdate(stone, Blocks.LODESTONE.defaultBlockState());
            p.setPos(stone.above().getBottomCenter());
            spirit.setRealmStage(hedao);
            spirit.setCultivationProgress(aura, 2400);
            p.setItemInHand(MAIN_HAND, Items.NETHER_STAR.getDefaultInstance());
            BlockPos ward = StudyTests.relief(p);
            check(SoloTrial.handle(p, aura), "start");
            Holder<Tribulation> storm = trial.tribulation().orElseThrow();
            for (int n = 1; n <= 800 && trial.tribulation().isPresent(); n++) {
                p.setHealth(p.getMaxHealth());
                TribulationService.tick(p, trial, storm, world.getGameTime() + n, ctx);
            }
            StudyTests.removeRelief(world, ward);
            check(trial.tribulation().isEmpty() && !SoloTrial.handle(p, aura), "proof");
            marker = "VOW_PROOF";
        } else if (hedao.equals(spirit.realmStage(aura))) {
            check(spirit.cultivationProgress(aura) == 2400 && p.getMainHandItem().is(Items.NETHER_STAR)
                    && wallet.get(qi) == 90 && !SoloTrial.handle(p, aura), "restore proof");
            CultivationService.attempt(p, spirit, wallet, aura, ctx, () -> true);
            check(dujie.equals(spirit.realmStage(aura)) && wallet.get(qi) == 0 && p.getMainHandItem().isEmpty()
                    && trial.tribulation().isEmpty(), "pay once");
            check(CultivationService.addProgress(p, aura, 3100, ctx) == 3000, "cap");
            FinalVow.choose(p, stone);
            FinalVow.choose(p, stone);
            check(FinalVow.current(p).orElseThrow().path() == FinalVow.Path.STAY, "stay");
            p.setItemInHand(OFF_HAND, Items.FEATHER.getDefaultInstance());
            FinalVow.choose(p, stone);
            marker = "VOW_ANCHOR";
        } else {
            check(dujie.equals(spirit.realmStage(aura)) && spirit.cultivationProgress(aura) == 3000
                    && CultivationService.minorStage(aura, spirit, ctx) == 8 && wallet.get(qi) == 0
                    && p.getOffhandItem().is(Items.FEATHER) && world.getBlockState(stone).is(Blocks.LODESTONE), "restored cap");
            FinalVow.Vow vow = FinalVow.current(p).orElseThrow();
            if (vow.path() == FinalVow.Path.STAY) {
                check(vow.anchor().orElseThrow().pos().equals(stone), "anchor");
                FinalVow.choose(p, stone);
                check(FinalVow.current(p).orElseThrow().equals(vow), "pending leaked");
                FinalVow.choose(p, stone);
                check(FinalVow.current(p).orElseThrow().path() == FinalVow.Path.ASCEND, "ascend");
                marker = "VOW_ASCEND";
            } else {
                check(vow.path() == FinalVow.Path.ASCEND && vow.anchor().isEmpty(), "restored ascent");
                spirit.setRealmStage(hedao);
                spirit.setCultivationProgress(aura, 2400);
                wallet.set(qi, 90);
                p.setItemInHand(MAIN_HAND, Items.NETHER_STAR.getDefaultInstance());
                CultivationService.attempt(p, spirit, wallet, aura, ctx, () -> true);
                check(hedao.equals(spirit.realmStage(aura)) && wallet.get(qi) == 90, "proof replay");
                spirit.setRealmStage(dujie);
                spirit.setCultivationProgress(aura, 3000);
                wallet.set(qi, 0);
                p.setItemInHand(MAIN_HAND, Items.AIR.getDefaultInstance());
                train(p, stone, "iron_sword");
                marker = "VOW_RESTORED";
            }
        }
        storage.save(p);
        storage.load(profile).orElseThrow();
        System.out.println(marker + " " + profile.id());
    }

    private static void train(ServerPlayer p, BlockPos stone, String item) {
        Identifier id = Identifier.parse("minecraft:" + item);
        for (int n = 0; n < 3; n++)
            CraftJournal.record(p, new Workshop.Completion(UUID.randomUUID(), Workshop.Craft.FORGING,
                    p.getUUID(), p.level().dimension().identifier(), stone, id, id, true, p.level().getGameTime()), null);
        p.setItemInHand(OFF_HAND, Items.BOOK.getDefaultInstance());
        FinalVow.choose(p, stone);
        FinalVow.choose(p, stone);
        check(FinalVow.current(p).orElseThrow().path() == FinalVow.Path.TEACH, "teacher oath");
    }

    private static void classroom(MinecraftServer server, ServerPlayer teacher, BlockPos stone) {
        ServerLevel world = server.overworld();
        PlayerDataStorage storage = server.getPlayerList().getPlayerIo();
        NameAndId pupil = NameAndId.createOffline("VowPupil");
        FakePlayer student = FakePlayerFactory.get(world, new GameProfile(pupil.id(), pupil.name()));
        Optional<CompoundTag> saved = storage.load(pupil);
        Identifier sword = Identifier.parse("minecraft:iron_sword");
        Identifier axe = Identifier.parse("minecraft:iron_axe");
        check(CraftJournal.of(teacher).find(Workshop.Craft.FORGING, sword).orElseThrow().successes() == 3
                && FinalVow.current(teacher).orElseThrow().anchor().orElseThrow().pos().equals(stone), "teacher restored");
        if (saved.isPresent()) {
            student.load(TagValueInput.create(ProblemReporter.DISCARDING, world.registryAccess(), saved.get()));
            CraftJournal journal = CraftJournal.of(student);
            check(journal.entries().size() == 2 && journal.find(Workshop.Craft.FORGING, sword).orElseThrow().successes() == 0
                    && journal.find(Workshop.Craft.FORGING, axe).orElseThrow().successes() == 0
                    && FinalVow.current(student).isEmpty(), "student knowledge restored");
            System.out.println("VOW_PUPIL " + pupil.id());
            return;
        }
        student.setPos(stone.south().getCenter());
        student.setItemInHand(MAIN_HAND, CofireItems.MANUAL.get().getDefaultInstance());
        student.setItemInHand(OFF_HAND, Items.PAPER.getDefaultInstance());
        student.setShiftKeyDown(true);
        Runnable read = () -> student.gameMode.useItemOn(student, world, student.getMainHandItem(), MAIN_HAND,
                new BlockHitResult(stone.getCenter(), Direction.UP, stone, false));
        read.run();
        check(CraftJournal.of(student).entries().isEmpty(), "absent teacher");
        FakePlayer second = FakePlayerFactory.get(world, new GameProfile(UUID.randomUUID(), "SecondTeacher"));
        second.setPos(stone.north().getCenter());
        Holder.Reference<RealmStage> rank = world.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE).get(Identifier.parse("cofire:dujie")).orElseThrow();
        CultivationAttachment spirit = second.getData(MxtAttachments.CULTIVATION);
        spirit.setRealmStage(rank);
        spirit.setCultivationProgress(rank.value().aura(), 3000);
        train(second, stone, "iron_axe");
        world.addNewPlayer(teacher);
        world.addNewPlayer(second);
        try {
            check(world.players().contains(teacher) && world.players().contains(second), "teacher listing");
            read.run();
            check(CraftJournal.of(student).entries().size() == 1, "one lesson per use");
            read.run();
            read.run();
            check(CraftJournal.of(student).entries().size() == 2 && student.getOffhandItem().is(Items.PAPER), "second teacher");
            storage.save(student);
            System.out.println("VOW_CLASS " + pupil.id());
        } finally {
            world.removePlayerImmediately(second, Entity.RemovalReason.DISCARDED);
            world.removePlayerImmediately(teacher, Entity.RemovalReason.DISCARDED);
        }
    }
}
