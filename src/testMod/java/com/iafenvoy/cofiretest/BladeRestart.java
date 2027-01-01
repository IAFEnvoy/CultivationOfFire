package com.iafenvoy.cofiretest;

import com.iafenvoy.cofire.formation.BladeArray;
import com.iafenvoy.cofire.registry.CofireAttachments;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.mxt.registry.MxtAttachments;
import com.iafenvoy.mxt.runtime.formation.FormationWorldAttachment;
import com.iafenvoy.mxt.runtime.formation.FormationWorldService;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.storage.PlayerDataStorage;
import net.minecraft.world.level.storage.TagValueInput;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;

import static com.iafenvoy.cofiretest.WardTests.check;

final class BladeRestart {
    // The east banner lies across the chunk boundary, far from spawn and the test structure.
    private static final BlockPos AT = new BlockPos(4111, 100, 4104);

    static void run(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FormationWorldAttachment arrays = level.getData(MxtAttachments.FORMATION_WORLD);
        NameAndId profile = NameAndId.createOffline("BladeKeeper");
        PlayerDataStorage storage = level.getServer().getPlayerList().getPlayerIo();
        Optional<CompoundTag> saved = storage.load(profile);
        BlockPos east = AT.east(2).above();
        check(!level.hasChunkAt(AT) && !level.hasChunkAt(east), "blade fixture loaded on boot");
        if (arrays.get(AT).isPresent()) {
            check(BladeArray.entry(level, AT) == Direction.EAST, "saved east entrance");
            check(FormationWorldService.deactivate(level, AT), "offline teardown");
            check(!level.hasChunkAt(AT) && !level.hasChunkAt(east), "teardown forced chunks");
            check(level.getData(CofireAttachments.BLADE_RETURNS.get()).getOrDefault(profile.id(), 0) == 1, "missing refund");
            System.out.println("BLADE_DEFERRED unloaded");
        } else {
            TestSession session = TestSession.open(level, new GameProfile(profile.id(), profile.name()));
            ServerPlayer p = session.player();
            try {
                p.connection.markClientLoaded();
                if (saved.isEmpty()) {
                    List<BlockPos> flags = BladeChecks.setup(p, AT);
                    BiConsumer<Integer, BlockPos> hit = BladeChecks.hits(p);
                    hit.accept(0, AT);
                    hit.accept(1, AT);
                    for (int index : new int[]{1, 0, 3, 2}) hit.accept(2, flags.get(index));
                    hit.accept(3, AT);
                    hit.accept(4, AT);
                    check(arrays.get(AT).isPresent() && BladeArray.entry(level, AT) == Direction.EAST, "east gate");
                    p.setPos(8, 100, 8);
                    storage.save(p);
                    System.out.println("BLADE_SAVED east");
                } else {
                    p.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), saved.get()));
                    Item plate = CofireItems.ARR_PLATE.get();
                    check(p.getInventory().countItem(plate) == 0, "plate not charged");
                    for (int tick : new int[]{20, 40}) {
                        p.tickCount = tick;
                        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(p));
                        check(p.getInventory().countItem(plate) == 1, "delivery count");
                    }
                    check(!level.getData(CofireAttachments.BLADE_RETURNS.get()).containsKey(profile.id()), "pending refund");
                    check(!level.hasChunkAt(AT) && !level.hasChunkAt(east), "delivery forced chunks");
                    System.out.println("BLADE_RETURNED once");
                }
            } finally {
                session.channel().finishAndReleaseAll();
            }
        }
        helper.succeed();
    }
}
