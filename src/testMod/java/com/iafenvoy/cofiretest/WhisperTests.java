package com.iafenvoy.cofiretest;

import com.iafenvoy.cofire.cultivation.Concealment;
import com.iafenvoy.cofire.cultivation.Whisper;
import com.iafenvoy.mxt.data.cultivation.RealmStage;
import com.iafenvoy.mxt.registry.MxtAttachments;
import com.iafenvoy.mxt.registry.MxtResourceKeys;
import com.iafenvoy.saturn.attachment.ResourceHolderAttachment;
import com.iafenvoy.saturn.data.resource.Resource;
import com.iafenvoy.saturn.registry.SaturnAttachments;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.*;
import java.util.function.Consumer;

final class WhisperTests {
    private static class Listener extends FakePlayer {
        final List<String> messages = new ArrayList<>();

        Listener(ServerLevel world, String name, BlockPos pos) {
            super(world, new GameProfile(UUID.randomUUID(), name));
            this.setPos(pos.getCenter());
        }

        @Override
        public void sendSystemMessage(Component text) {
            this.messages.add(text.getString());
        }
    }

    static void run(ServerLevel level, BlockPos at) {
        Listener a = new Listener(level, "North", at);
        Listener b = new Listener(level, "South", at.south(6));
        Listener c = new Listener(level, "West", at.west(2));
        Listener d = new Listener(level, "East", at.east(2));
        Map<String, Listener> players = Map.of("North", a, "South", b, "West", c, "East", d);
        Whisper session = new Whisper();
        record Query(Listener who, String input, int tick, int expected) {
        }
        Consumer<Query> run = q -> {
            int result = session.handle(q.who, q.input, players::get, q.tick);
            if (result != q.expected)
                throw new IllegalStateException("whisper " + q + " returned " + result + " " + q.who.messages);
        };
        run.accept(new Query(a, "invite South", 0, 0));
        Holder.Reference<RealmStage> rank = level.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE).getOrThrow(ResourceKey.create(MxtResourceKeys.REALM_STAGE, Identifier.parse("cofire:hedao")));
        a.getData(MxtAttachments.CULTIVATION).setRealmStage(rank);
        ResourceHolderAttachment pool = a.getData(SaturnAttachments.RESOURCE_HOLDER);
        Holder<Resource> qi = rank.value().aura().value().resource();
        pool.set(qi, 100);
        run.accept(new Query(a, "send South secret", 1, 0));
        run.accept(new Query(a, "invite South", 2, 1));
        if (b.messages.size() != 1 || b.messages.getFirst().contains("secret")) throw new IllegalStateException("leak");
        run.accept(new Query(b, "deny North", 3, 1));
        int before = b.messages.size();
        run.accept(new Query(a, "invite South", 65, 0));
        if (b.messages.size() != before) throw new IllegalStateException("rejected popup");
        run.accept(new Query(b, "allow North", 66, 1));
        run.accept(new Query(a, "invite South", 67, 1));
        run.accept(new Query(b, "accept North", 68, 1));
        run.accept(new Query(a, "invite West", 128, 1));
        run.accept(new Query(c, "accept North", 129, 1));
        run.accept(new Query(a, "invite East", 190, 1));
        run.accept(new Query(d, "accept North", 191, 1));
        d.setPos(at.east(25).getCenter());
        int out = d.messages.size();
        pool.set(qi, 17);
        run.accept(new Query(a, "send South,West,East secret", 192, 0));
        pool.set(qi, 18);
        run.accept(new Query(a, "send South,West,East secret", 193, 2));
        run.accept(new Query(a, "send South,West,East secret", 193, 0));
        if (pool.get(qi) != 6 || d.messages.size() != out || !b.messages.getLast().endsWith("secret") || !c.messages.getLast().endsWith("secret"))
            throw new IllegalStateException("partial delivery");
        pool.set(qi, 100);
        run.accept(new Query(a, "send South again", 252, 0));
        run.accept(new Query(a, "send South " + "字".repeat(31), 253, 0));
        run.accept(new Query(a, "send South " + "字".repeat(30), 253, 1));
        BlockPos wall = at.south(3).above(2);
        BlockState old = level.getBlockState(wall);
        level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
        try {
            run.accept(new Query(a, "echo South", 254, 1));
            run.accept(new Query(a, "send South blocked", 313, 0));
            run.accept(new Query(b, "echo North", 314, 1));
            run.accept(new Query(a, "send South blocked", 315, 0));
            level.setBlockAndUpdate(wall, old);
            session.sample(id -> id.equals(a.getUUID()) ? a : b, 340);
            level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
            run.accept(new Query(a, "send South echo", 440, 1));
            run.accept(new Query(a, "send South stale", 500, 0));
        } finally {
            level.setBlockAndUpdate(wall, old);
        }
        session.disconnect(b.getUUID());
        run.accept(new Query(a, "send South disconnected", 510, 0));
        if (pool.get(qi) != 88) throw new IllegalStateException("unexpected whisper charge");
        try (AutoCloseable gate = Whisper.restrict(p -> p == c)) {
            run.accept(new Query(a, "send West embargo", 520, 0));
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
        a.setOnGround(true);
        Set<UUID> sensing = new HashSet<>();
        try (AutoCloseable gate = Concealment.restrict(p -> sensing.contains(p.getUUID()))) {
            sensing.add(a.getUUID());
            Concealment.toggle(a);
            if (Concealment.focusing(a)) throw new IllegalStateException("conflict at start");
            sensing.clear();
            Concealment.toggle(a);
            if (!Concealment.focusing(a) || Concealment.active(a)) throw new IllegalStateException("preparing");
            sensing.add(a.getUUID());
            Concealment.onPlayerTickPost(new PlayerTickEvent.Post(a));
            if (Concealment.focusing(a) || pool.get(qi) != 88)
                throw new IllegalStateException("interrupted preparation");
            sensing.clear();
            Concealment.toggle(a);
            for (int t = 0; t < 79; t++) Concealment.onPlayerTickPost(new PlayerTickEvent.Post(a));
            if (!Concealment.active(a)) throw new IllegalStateException("missing sustained state");
            sensing.add(a.getUUID());
            Concealment.onPlayerTickPost(new PlayerTickEvent.Post(a));
            if (Concealment.focusing(a) || pool.get(qi) != 72)
                throw new IllegalStateException("upkeep before conflict");
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
        pool.set(qi, 88);
        Concealment.toggle(a);
        for (int t = 0; t < 60; t++)
            NeoForge.EVENT_BUS.post(
                    new PlayerTickEvent.Post(a));
        int received = c.messages.size();
        run.accept(new Query(a, "confirm West premature", 600, 0));
        run.accept(new Query(a, "send West wait", 601, 0));
        if (!Concealment.active(a) || pool.get(qi) != 72 || c.messages.size() != received)
            throw new IllegalStateException("premature disclosure");
        run.accept(new Query(a, "confirm West expired", 802, 0));
        run.accept(new Query(a, "send West wait", 803, 0));
        run.accept(new Query(a, "confirm West ready", 804, 1));
        if (Concealment.active(a) || pool.get(qi) != 66 || c.messages.size() != received + 1
                || !c.messages.getLast().endsWith("ready")) throw new IllegalStateException("confirmed send");
        run.accept(new Query(a, "send West duplicate", 805, 0));
    }
}