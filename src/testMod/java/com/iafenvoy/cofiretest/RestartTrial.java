package com.iafenvoy.cofiretest;

import com.iafenvoy.cofire.forge.Forge;
import com.iafenvoy.cofire.forge.ProofStand;
import com.iafenvoy.mxt.registry.MxtResourceKeys;
import com.iafenvoy.saturn.attachment.ResourceHolderAttachment;
import com.iafenvoy.saturn.data.resource.Resource;
import com.iafenvoy.saturn.registry.SaturnAttachments;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import org.jetbrains.annotations.NotNull;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

final class RestartTrial {
    private static final BlockPos AT = new BlockPos(8, 100, 8);
    private static final Path RECORD = Path.of("trial.txt");
    private static ServerPlayer smith;
    private static ProofStand.Trial rack;
    private static boolean resumed, verifyEmpty;
    private static int ticks;

    static void run(GameTestHelper helper) {
        try {
            start(helper.getLevel());
        } catch (Exception ex) {
            throw new IllegalStateException("restart setup", ex);
        }
        helper.onEachTick(() -> {
            if (rack == null) return;
            try {
                advance();
                if (rack == null) helper.succeed();
            } catch (Exception ex) {
                throw new IllegalStateException("restart assertion", ex);
            }
        });
    }

    private static Identifier id(String path) {
        return Identifier.parse("cofire:" + path);
    }

    private static void check(boolean ok, String reason) {
        if (!ok) throw new IllegalStateException(reason);
    }

    private static ServerPlayer player(ServerLevel world, String name) {
        FakePlayer p = FakePlayerFactory.get(world, new GameProfile(UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8)), name));
        p.setPos(AT.south(2).getCenter());
        return p;
    }

    private static void tap(ServerPlayer p, double x) {
        p.gameMode.useItemOn(p, p.level(), p.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(AT.getCenter().add(x, .5, 0), Direction.UP, AT, false));
    }

    private static void load() {
        tap(smith, 0);
        tap(smith, -.35);
        tap(smith, .35);
        check(rack.sides() == 3 && smith.getMainHandItem().isEmpty(), "load");
    }

    @SuppressWarnings("unchecked")
    private static <T> DataComponentType<T> key(String name) {
        return (DataComponentType<T>) BuiltInRegistries.DATA_COMPONENT_TYPE.getOptional(id(name)).orElseThrow();
    }

    private static void start(ServerLevel world) throws Exception {
        smith = player(world, "RestartSmith");
        world.setChunkForced(0, 0, true);
        resumed = Files.exists(RECORD);
        if (resumed) {
            List<@NotNull String> saved = Files.readAllLines(RECORD);
            rack = (ProofStand.Trial) world.getBlockEntity(AT);
            if (Files.exists(Path.of("verify-empty"))) {
                verifyEmpty = true;
                return;
            }
            check(rack.duration() == 660 && rack.elapsed() == Integer.parseInt(saved.get(0)) && rack.sides() == 3, "timing");
            check(rack.inspect().batch().orElseThrow().toString().equals(saved.get(1)), "batch mismatch");
            ServerPlayer stranger = player(world, "OtherSmith");
            tap(stranger, 0);
            check(stranger.getMainHandItem().isEmpty() && rack.sides() == 3, "foreign access");
            System.out.println("PROOF_RESTORED " + saved);
        } else {
            check(world.getBlockState(AT).isAir(), "occupied");
            world.setBlockAndUpdate(AT.below(), Blocks.STONE.defaultBlockState());
            world.setBlockAndUpdate(AT, BuiltInRegistries.BLOCK.getOptional(id("proof_stand")).orElseThrow().defaultBlockState());
            rack = (ProofStand.Trial) world.getBlockEntity(AT);
            ItemStack work = BuiltInRegistries.ITEM.getOptional(id("billet")).orElseThrow().getDefaultInstance();
            work.set(key("plan"), id("iron"));
            work.set(key("prep_ticks"), 660);
            work.set(key("shaping_ticks"), 1100);
            work.set(key("billet"), new Forge(20, 6, 6, 0, 0, 10, 0, 0, true, false));
            smith.setItemInHand(InteractionHand.MAIN_HAND, work);
            load();
        }
    }

    private static void advance() throws Exception {
        check(++ticks < 1200, "timeout");
        if (verifyEmpty) {
            check(rack.elapsed() == 0 && rack.sides() == 0 && rack.inspect().batch().isEmpty()
                    && rack.inspect().forge().isEmpty(), "completed work restored");
            tap(smith, 0);
            check(smith.getMainHandItem().isEmpty(), "duplicate after restart");
            System.out.println("PROOF_EMPTY " + Files.readAllLines(RECORD).get(1));
        } else if (!resumed) {
            if (rack.duration() == 440 && rack.elapsed() == 440) {
                tap(smith, 0);
                check(ProofStand.repairs(smith.getMainHandItem()) == 1, "no repair");
                smith.getMainHandItem().set(key("billet"), new Forge(20, 5, 7, 0, 0, 10, 0, 0, true, false));
                load();
            }
            if (rack.duration() != 660 || rack.elapsed() < 103) return;
            List<String> lines = List.of("" + rack.elapsed(), rack.inspect().batch().orElseThrow().toString());
            Files.write(RECORD, lines);
            System.out.println("PROOF_SAVED " + lines);
        } else {
            if (rack.elapsed() < rack.duration() - 1) return;
            ResourceHolderAttachment pool = smith.getData(SaturnAttachments.RESOURCE_HOLDER);
            Holder<Resource> qi = smith.level().registryAccess().lookupOrThrow(MxtResourceKeys.AURA).getOrThrow(ResourceKey.create(MxtResourceKeys.AURA, id("hearth"))).value().resource();
            pool.set(qi, 20);
            if (rack.elapsed() == rack.duration() - 1) {
                tap(smith, 0);
                check(smith.getMainHandItem().isEmpty() && pool.get(qi) == 20, "early claim");
                return;
            }
            ServerPlayer stranger = player(smith.level(), "OtherSmith");
            tap(stranger, 0);
            check(stranger.getMainHandItem().isEmpty() && rack.sides() == 3, "foreign claim");
            tap(smith, 0);
            check(smith.getMainHandItem().is(BuiltInRegistries.ITEM.getOptional(id("smoke_sword")).orElseThrow()) && pool.get(qi) == 2, "claim");
            smith.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            tap(smith, 0);
            check(smith.getMainHandItem().isEmpty() && pool.get(qi) == 2, "duplicate");
            Files.createFile(Path.of("verify-empty"));
            System.out.println("PROOF_CLAIMED 660 qi=2");
        }
        rack = null;
    }
}
