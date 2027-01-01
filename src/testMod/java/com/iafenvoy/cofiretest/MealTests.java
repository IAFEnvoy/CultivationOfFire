package com.iafenvoy.cofiretest;

import com.iafenvoy.cofire.cultivation.DailyAura;
import com.iafenvoy.cofire.cultivation.WatchMeals;
import com.iafenvoy.cofire.cultivation.Whisper;
import com.iafenvoy.cofire.registry.CofireRationSources;
import com.iafenvoy.mxt.attachment.CultivationAttachment;
import com.iafenvoy.mxt.data.cultivation.RealmStage;
import com.iafenvoy.mxt.registry.MxtAttachments;
import com.iafenvoy.mxt.registry.MxtResourceKeys;
import com.iafenvoy.saturn.attachment.ResourceHolderAttachment;
import com.iafenvoy.saturn.data.cost.CostPayment;
import com.iafenvoy.saturn.data.cost.Debit;
import com.iafenvoy.saturn.data.cost.builtin.ResourceCost;
import com.iafenvoy.saturn.data.cost.context.CostContext;
import com.iafenvoy.saturn.data.resource.Resource;
import com.iafenvoy.saturn.registry.SaturnAttachments;
import com.iafenvoy.saturn.runtime.resource.ResourceService;
import com.iafenvoy.saturn.runtime.resulting.Result;
import com.iafenvoy.saturn.util.formula.FormulaContext;
import com.iafenvoy.saturn.util.formula.number.Constant;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.*;
import java.util.function.IntConsumer;

final class MealTests {
    private static void check(boolean value, String message) {
        if (!value) throw new IllegalStateException("watch " + message);
    }

    static void run(ServerLevel level, BlockPos at) {
        FakePlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "CookWatch"));
        FakePlayer guest = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Port"));
        Map<String, FakePlayer> guests = Map.of("CookWatch", player, "Port", guest);
        player.setPos(at.getCenter());
        guest.setPos(at.east().getCenter());
        Whisper whisper = new Whisper();
        Holder.Reference<RealmStage> rank = level.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE).getOrThrow(ResourceKey.create(MxtResourceKeys.REALM_STAGE, Identifier.parse("cofire:jindan")));
        CultivationAttachment spirit = player.getData(MxtAttachments.CULTIVATION);
        spirit.setRealmStage(rank);
        Holder<Resource> resource = rank.value().aura().value().resource();
        ResourceHolderAttachment pool = player.getData(SaturnAttachments.RESOURCE_HOLDER);
        FormulaContext ctx = FormulaContext.of(player);
        IntConsumer advance = count -> {
            for (int t = 0; t < count; t++) NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
        };
        Inventory inv = player.getInventory();
        inv.setItem(0, new ItemStack(Items.BREAD, 4));
        WatchMeals.start(player);
        pool.set(resource, 29);
        check(!WatchMeals.reserve(player), "insufficient");
        pool.set(resource, 40);
        check(WatchMeals.reserve(player) && !WatchMeals.reserve(player), "duplicate");
        check(WatchMeals.ledger(player).locked() == 30 && pool.get(resource) == 40, "quarter");
        check(whisper.handle(player, "invite Port", guests::get, 1) == 1 && whisper.handle(guest, "accept CookWatch", guests::get, 2) == 1, "invite");
        check(whisper.handle(player, "send Port ready", guests::get, 3) == 1 && pool.get(resource) == 34, "payment");
        check(whisper.handle(player, "send Port blocked", guests::get, 63) == 0 && pool.get(resource) == 34, "floor");
        ResourceCost cost = new ResourceCost(resource, new Constant(12));
        Result<List<Debit>> result = CostPayment.pay(List.of(cost),
                CostContext.of(player, "cofire:forging"));
        check(result instanceof Result.FailureResult<?> && pool.get(resource) == 34, "crafting reserve");
        check(!DailyAura.pay(player, 5) && pool.get(resource) == 34, "equipment reserve");
        check(DailyAura.pay(player, 4) && pool.get(resource) == 30, "exact spendable balance");
        DailyAura.refund(player, 4);
        check(pool.get(resource) == 34 && WatchMeals.ledger(player).locked() == 30, "attack refund");
        advance.accept(1199);
        check(WatchMeals.ledger(player).pending() == 30, "early meal");
        advance.accept(1);
        check(WatchMeals.ledger(player).skipped() == 1 && !WatchMeals.reserve(player) && inv.getItem(0).getCount() == 4, "first");
        WatchMeals.cancel(player);
        check(inv.getItem(0).getCount() == 3 && WatchMeals.ledger(player).locked() == 0 && pool.get(resource) == 34, "cancel");
        WatchMeals.start(player);
        check(WatchMeals.reserve(player), "real meal reset");
        WatchMeals.cancel(player);
        check(pool.get(resource) == 34 && inv.getItem(0).getCount() == 3, "cancel before meal");
        spirit.setRealmStage(rank.value().nextRealm().orElseThrow());
        pool.set(resource, 100);
        WatchMeals.start(player);
        check(WatchMeals.reserve(player), "second rank");
        advance.accept(1200);
        check(WatchMeals.reserve(player) && WatchMeals.ledger(player).locked() == 82, "two quarters");
        check(WatchMeals.withdraw(player) && !WatchMeals.withdraw(player)
                && WatchMeals.ledger(player).locked() == 41 && WatchMeals.ledger(player).ticks() == 2400
                && pool.get(resource) == 100 && inv.getItem(0).getCount() == 3, "withdraw second only");
        check(WatchMeals.reserve(player), "rebook");
        Codec<WatchMeals.Ledger> codec = WatchMeals.Ledger.CODEC.codec();
        Tag encoded = codec.encodeStart(NbtOps.INSTANCE, WatchMeals.ledger(player)).getOrThrow();
        check(codec.parse(NbtOps.INSTANCE, encoded).getOrThrow().equals(WatchMeals.ledger(player)), "ledger save");
        ResourceService.change(pool, resource, 200, FormulaContext.of(player));
        check(pool.get(resource) == 164, "regen ceiling");
        advance.accept(2400);
        check(pool.get(resource) == 164 && WatchMeals.ledger(player).locked() == 0 && WatchMeals.ledger(player).streak() == 2
                && inv.getItem(0).getCount() == 3, "natural end");
        WatchMeals.start(player);
        check(!WatchMeals.reserve(player), "split watch");
        advance.accept(1200);
        check(WatchMeals.reserve(player) && inv.getItem(0).getCount() == 2, "actual meal");
        advance.accept(1200);
        inv.setItem(0, ItemStack.EMPTY);
        WatchMeals.cancel(player);
        check(WatchMeals.ledger(player).missed() == 1 && pool.get(resource) == 164, "emergency");
        ArrayList<FakePlayer> crew = new ArrayList<>();
        for (int n = 0; n < 5; n++) {
            FakePlayer sailor = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Watch" + n));
            sailor.setPos(at.getCenter());
            sailor.getData(MxtAttachments.CULTIVATION).setRealmStage(rank);
            sailor.getData(SaturnAttachments.RESOURCE_HOLDER).set(resource, 40);
            sailor.getInventory().setItem(0, Items.BREAD.getDefaultInstance());
            crew.add(sailor);
        }
        SimpleContainer store = new SimpleContainer(3);
        store.setItem(1, new ItemStack(Items.BREAD, 4));
        WatchMeals.Assignment assignment = new WatchMeals.Assignment(Identifier.parse("cofire_test:ferry"), UUID.randomUUID());
        HashSet<UUID> served = new HashSet<>();
        try (AutoCloseable access = CofireRationSources.register(assignment.source(), (who, shift, meal) -> {
            check(shift.equals(assignment.shift()) && meal == 1 && crew.contains(who), "roster");
            check(served.add(who.getUUID()), "duplicate issue");
            return Optional.of(store);
        })) {
            for (FakePlayer sailor : crew)
                check(WatchMeals.startShared(sailor, assignment) && !WatchMeals.startShared(sailor, assignment), "double shift");
            FakePlayer captain = crew.getFirst();
            check(WatchMeals.reserve(captain), "shared fast");
            Tag saved = codec.encodeStart(NbtOps.INSTANCE, WatchMeals.ledger(captain)).getOrThrow();
            check(codec.parse(NbtOps.INSTANCE, saved).getOrThrow().assignment().orElseThrow().equals(assignment), "saved roster");
            for (int t = 0; t < 1200; t++)
                for (FakePlayer sailor : crew) NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(sailor));
            check(store.isEmpty() && served.size() == 4 && !served.contains(captain.getUUID()), "four portions");
            for (FakePlayer sailor : crew)
                check(WatchMeals.ledger(sailor).missed() == 0 && sailor.getInventory().getItem(0).getCount() == 1, "no personal debit");
            store.setItem(1, Items.BREAD.getDefaultInstance());
            WatchMeals.cancel(captain);
            check(captain.getInventory().getItem(0).isEmpty() && store.getItem(1).getCount() == 1, "personal settlement");
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
        FakePlayer abandoned = crew.getLast();
        for (int t = 0; t < 1200; t++) NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(abandoned));
        check(WatchMeals.ledger(abandoned).missed() == 1 && abandoned.getInventory().getItem(0).getCount() == 1, "no unauthorised fallback");
    }
}