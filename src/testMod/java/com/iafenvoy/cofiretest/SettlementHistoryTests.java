package com.iafenvoy.cofiretest;

import com.iafenvoy.cofire.crafting.CraftJournal;
import com.iafenvoy.cofire.crafting.Workshop;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Objects;
import java.util.UUID;

import static net.minecraft.world.InteractionHand.MAIN_HAND;

final class SettlementHistoryTests {
    private static final int CRAFTS = 8193;

    static void run(GameTestHelper helper) {
        exercise(helper.getLevel());
        helper.succeed();
    }

    private static UUID exercise(ServerLevel level) {
        FakePlayer player = FakePlayerFactory.get(level,
                new GameProfile(UUID.randomUUID(), "BatchAuditor"));
        BlockPos station = BlockPos.ZERO;
        UseOnContext context = new UseOnContext(player, MAIN_HAND,
                new BlockHitResult(station.getCenter(), Direction.UP, station, false));
        UUID oldest = null;
        UUID newest = null;

        for (int i = 0; i < CRAFTS; i++) {
            UUID batch = Workshop.begin(Items.STICK.getDefaultInstance());
            if (oldest == null) oldest = batch;
            newest = batch;
            Workshop.finish(context, Workshop.Craft.FORGING, batch, Items.PAPER.getDefaultInstance(), true);
        }

        if (!Workshop.settled(level, oldest) || !Workshop.settled(level, newest))
            throw new IllegalStateException("settlement history lost a batch after the previous 8192-entry limit");
        Identifier design = Items.PAPER.builtInRegistryHolder().key().identifier();
        int count = CraftJournal.of(player).find(Workshop.Craft.FORGING, design).orElseThrow().successes();
        if (count != CRAFTS) throw new IllegalStateException("unexpected initial craft count " + count);

        Workshop.finish(context, Workshop.Craft.FORGING, oldest, Items.PAPER.getDefaultInstance(), true);
        int afterReplay = CraftJournal.of(player).find(Workshop.Craft.FORGING, design).orElseThrow().successes();
        if (afterReplay != CRAFTS)
            throw new IllegalStateException("old settled batch awarded another completion " + afterReplay);
        return oldest;
    }

    static void restart(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        Path record = Path.of("oldest.txt").toAbsolutePath();
        try {
            if (!record.getParent().endsWith("history-restart")) throw new IllegalStateException("wrong directory");
            FlameRestart.verify(server);
            if (Files.notExists(record)) {
                UUID oldest = exercise(server.overworld());
                Files.writeString(record, oldest.toString());
                System.out.println("HISTORY_CREATED " + oldest);
            } else {
                UUID oldest = UUID.fromString(Files.readString(record));
                ServerLevel nether = Objects.requireNonNull(server.getLevel(Level.NETHER));
                FakePlayer other = FakePlayerFactory.get(nether,
                        new GameProfile(UUID.randomUUID(), "ReplayVisitor"));
                UseOnContext context = new UseOnContext(other, MAIN_HAND,
                        new BlockHitResult(BlockPos.ZERO.getCenter(), Direction.UP, BlockPos.ZERO, false));
                ArrayList<Workshop.Completion> notices = new ArrayList<>();
                try (AutoCloseable subscription = Workshop.subscribe(notices::add)) {
                    if (!Workshop.settled(nether, oldest)) throw new IllegalStateException("lost oldest");
                    Workshop.finish(context, Workshop.Craft.FORGING, oldest, Items.PAPER.getDefaultInstance(), true);
                    if (!notices.isEmpty() || !CraftJournal.of(other).entries().isEmpty())
                        throw new IllegalStateException("duplicate after restart");
                    UUID fresh = UUID.randomUUID();
                    Workshop.finish(context, Workshop.Craft.FORGING, fresh, Items.PAPER.getDefaultInstance(), true);
                    if (notices.size() != 1 || !notices.getFirst().batch().equals(fresh)
                            || !Workshop.settled(server.overworld(), fresh))
                        throw new IllegalStateException("new batch rejected");
                }
                System.out.println("HISTORY_RESTORED " + oldest);
            }
        } catch (Exception failure) {
            throw new IllegalStateException("history restart " + failure, failure);
        }
        helper.succeed();
    }
}
