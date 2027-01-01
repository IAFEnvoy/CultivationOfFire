package com.iafenvoy.cofiretest;

import com.iafenvoy.cofire.crafting.Workshop;
import com.iafenvoy.cofire.registry.CofireCriteriaTriggers;
import com.iafenvoy.cofire.registry.CofireResourceKeys;
import com.iafenvoy.cofire.world.Flame;
import com.iafenvoy.cofire.world.FlameGift;
import com.iafenvoy.cofire.world.FlameStudy;
import com.iafenvoy.mxt.registry.MxtAttachments;
import com.iafenvoy.saturn.advancement.IdentifierCriterionTrigger;
import com.mojang.authlib.GameProfile;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.storage.PlayerDataStorage;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static net.minecraft.world.InteractionHand.MAIN_HAND;
import static net.minecraft.world.InteractionHand.OFF_HAND;

final class FlameRestart {
    static void verify(MinecraftServer server) {
        ServerLevel world = server.overworld();
        NameAndId profile = NameAndId.createOffline("HundredFlames");
        TestSession session = TestSession.open(world, new GameProfile(profile.id(), profile.name()));
        try {
            verify(server, profile, session.player());
        } finally {
            session.player().getAdvancements().stopListening();
            session.channel().finishAndReleaseAll();
        }
    }

    private static void verify(MinecraftServer server, NameAndId profile, ServerPlayer player) {
        ServerLevel world = server.overworld();
        PlayerDataStorage storage = server.getPlayerList().getPlayerIo();
        Registry<Flame> registry = world.registryAccess().lookupOrThrow(CofireResourceKeys.FLAME);
        List<Identifier> ids = registry.keySet().stream().filter(id -> id.getNamespace().equals("cofire")).sorted(
                Comparator.comparingInt((Identifier id) -> registry.getValue(id).gift().orElseThrow().tier())
                        .thenComparing(Object::toString)).toList();
        if (ids.size() != 100) throw new IllegalStateException("missing definitions");
        Optional<CompoundTag> saved = storage.load(profile);
        AdvancementHolder challenge = server.getAdvancements().get(Identifier.parse("cofire:guide/seven_flames"));
        List<String> keys = challenge.value().criteria().keySet().stream().sorted().toList();
        PlayerAdvancements progress = player.getAdvancements();
        progress.reload(server.getAdvancements());
        IdentifierCriterionTrigger capture = CofireCriteriaTriggers.CAPTURE.get();
        if (saved.isEmpty()) {
            for (String key : keys.subList(0, 6)) capture.trigger(player, Identifier.parse("cofire:" + key));
            capture.trigger(player, Identifier.parse("cofire:" + keys.getFirst()));
            AdvancementProgress initial = progress.getOrStartProgress(challenge);
            if (keys.subList(0, 6).stream().anyMatch(k -> !initial.getCriterion(k).isDone()))
                throw new IllegalStateException("missing initial criteria");
            if (initial.isDone()) throw new IllegalStateException("duplicate seventh flame");
            progress.save();
            UseOnContext hit = new UseOnContext(player, MAIN_HAND, new BlockHitResult(BlockPos.ZERO.getCenter(), Direction.UP, BlockPos.ZERO, false));
            for (Workshop.Craft craft : Workshop.Craft.values())
                for (int n = 0; n < 12; n++)
                    Workshop.finish(hit, craft, UUID.randomUUID(), Items.PAPER.getDefaultInstance(), true);
            for (Identifier id : ids) {
                FlameGift gift = registry.getValue(id).gift().orElseThrow();
                FlameStudy study = gift.study().orElseThrow();
                player.getData(MxtAttachments.CULTIVATION).setRealmStage(study.realm());
                player.getData(MxtAttachments.TECHNIQUE).addLearnedTechnique(study.affinity());
                FlameGift.drawn(player, id);
                player.setItemInHand(OFF_HAND, gift.offering().value().getDefaultInstance());
                FlameGift.invoke(player, id);
                if (!player.getOffhandItem().isEmpty() || !FlameGift.active(player).orElseThrow().equals(id))
                    throw new IllegalStateException("recognition " + id);
            }
            storage.save(player);
            storage.load(profile).orElseThrow();
            System.out.println("FLAMES_SAVED " + ids.getLast());
        } else {
            player.load(TagValueInput.create(ProblemReporter.DISCARDING, world.registryAccess(), saved.get()));
            if (!FlameGift.known(player).equals(ids) || !FlameGift.active(player).orElseThrow().equals(ids.getLast()))
                throw new IllegalStateException("flame memory mismatch");
            AdvancementProgress restored = progress.getOrStartProgress(challenge);
            if (restored.isDone() || keys.subList(0, 6).stream().anyMatch(k -> !restored.getCriterion(k).isDone()))
                throw new IllegalStateException("six flame criteria lost");
            capture.trigger(player, Identifier.parse("cofire:" + keys.getLast()));
            if (!restored.isDone()) throw new IllegalStateException("seventh flame after restart");
            progress.save();
            System.out.println("SEVEN_FLAMES_RESTORED 6+1");
            FakePlayer visitor = FakePlayerFactory.get(world, new GameProfile(UUID.randomUUID(), "Guest"));
            for (Identifier id : ids) {
                FlameGift.invoke(player, id);
                if (!FlameGift.active(player).orElseThrow().equals(id) || !player.getOffhandItem().isEmpty())
                    throw new IllegalStateException("free switch " + id);
                visitor.setItemInHand(OFF_HAND, registry.getValue(id).gift().orElseThrow().offering().value().getDefaultInstance());
                FlameGift.invoke(visitor, id);
                if (visitor.getOffhandItem().isEmpty() || !FlameGift.known(visitor).isEmpty() || FlameGift.active(visitor).isPresent())
                    throw new IllegalStateException("foreign recognition " + id);
            }
            FlameGift.invoke(player, ids.getLast());
            if (FlameGift.active(player).isPresent() || !FlameGift.known(player).equals(ids))
                throw new IllegalStateException("rest lost recognition");
            System.out.println("FLAMES_RESTORED 100 " + ids.getLast());
        }
    }
}
