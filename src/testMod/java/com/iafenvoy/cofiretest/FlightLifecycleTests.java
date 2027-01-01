package com.iafenvoy.cofiretest;

import com.iafenvoy.cofire.cultivation.DailyAura;
import com.iafenvoy.cofire.cultivation.RealmAccess;
import com.iafenvoy.cofire.cultivation.WatchMeals;
import com.iafenvoy.mxt.attachment.CultivationAttachment;
import com.iafenvoy.mxt.attachment.MinorStageAttachment;
import com.iafenvoy.mxt.data.aura.Aura;
import com.iafenvoy.mxt.data.cultivation.RealmStage;
import com.iafenvoy.mxt.registry.MxtAttachments;
import com.iafenvoy.mxt.registry.MxtResourceKeys;
import com.iafenvoy.mxt.runtime.MxtSources;
import com.iafenvoy.mxt.runtime.cultivation.CultivationService;
import com.iafenvoy.mxt.runtime.cultivation.MinorStageService;
import com.iafenvoy.mxt.runtime.flight.FreeFlightEventBridge;
import com.iafenvoy.mxt.runtime.flight.FreeFlightPermission;
import com.iafenvoy.mxt.runtime.flight.FreeFlightService;
import com.iafenvoy.saturn.attachment.AbilityAttachment;
import com.iafenvoy.saturn.attachment.ResourceHolderAttachment;
import com.iafenvoy.saturn.data.ability.Ability;
import com.iafenvoy.saturn.data.resource.Resource;
import com.iafenvoy.saturn.registry.SaturnAttachments;
import com.iafenvoy.saturn.registry.SaturnResourceKeys;
import com.iafenvoy.saturn.runtime.Sources;
import com.iafenvoy.saturn.runtime.resulting.Result;
import com.iafenvoy.saturn.util.formula.FormulaContext;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.slf4j.Logger;

import java.util.Optional;
import java.util.UUID;

public final class FlightLifecycleTests {
    private static final String[] TIERS = "jindan yuanying huashen heti dongxu hedao dujie".split(" ");
    private static final Logger LOG = LogUtils.getLogger();

    static void run(GameTestHelper helper) {
        verify(helper.getLevel(), helper.absolutePos(new BlockPos(1, 2, 1)));
    }

    private static void check(boolean ok, String why) {
        if (!ok) throw new IllegalStateException("Flight lifecycle: " + why);
    }

    private static void expect(ServerPlayer player, String tier, int cap) {
        RealmAccess.reconcile(player);
        FreeFlightService.tick(player);
        AbilityAttachment grants = player.getData(SaturnAttachments.ABILITY_HOLDER);
        Registry<Ability> registry = player.registryAccess().lookupOrThrow(SaturnResourceKeys.ABILITY);
        for (String name : TIERS) {
            Holder.Reference<Ability> skill = registry.get(Identifier.parse("cofire:flight/" + name)).orElseThrow();
            check(grants.sources().of(skill).size() == (name.equals(tier) ? 1 : 0), tier + " grant " + name);
        }
        Holder<Resource> qi = DailyAura.find(player).orElseThrow().value().resource();
        ResourceHolderAttachment pool = player.getData(SaturnAttachments.RESOURCE_HOLDER);
        double maximum = pool.audit(qi).maxSnapshot();
        check(maximum == cap && pool.get(qi) <= cap, tier + " cap " + maximum + " expected " + cap);
        Holder<RealmStage> current = RealmAccess.current(player);
        LOG.info("LIFE46 realm={} flight={} cap={} qi={} forcedDescent={}", current == null ? "none" : current.getRegisteredName(),
                tier, maximum, pool.get(qi), FreeFlightService.motion(player).forcedDescent());
    }

    public static void verify(ServerLevel world, BlockPos at) {
        verify(world, at, true);
    }

    // Some modpacks attach network-only state to logged-in players. Their full
    // Clone event cannot be exercised with an offline FakePlayer.
    public static void verifyComponents(ServerLevel world, BlockPos at) {
        verify(world, at, false);
    }

    private static void verify(ServerLevel world, BlockPos at, boolean fullClone) {
        GameProfile profile = new GameProfile(UUID.randomUUID(), "HearthLife");
        FakePlayer player = new FakePlayer(world, profile);
        FakePlayer respawn = new FakePlayer(world, profile);
        try {
            player.setGameMode(GameType.SURVIVAL);
            player.setPos(at.getCenter());
            player.setOnGround(true);
            Registry<RealmStage> registry = world.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE);
            Holder.Reference<Aura> aura = DailyAura.find(player).orElseThrow();
            Holder<Resource> qi = aura.value().resource();
            CultivationAttachment spirit = player.getData(MxtAttachments.CULTIVATION);
            MinorStageAttachment stages = player.getData(MxtAttachments.MINOR_STAGES);
            ResourceHolderAttachment pool = player.getData(SaturnAttachments.RESOURCE_HOLDER);
            Optional<Holder.Reference<RealmStage>> legacy = registry.get(Identifier.parse("kubejs:rbc/jindan"));
            AbilityAttachment abilities = player.getData(SaturnAttachments.ABILITY_HOLDER);
            for (String tier : TIERS) {
                Holder.Reference<Ability> old = world.registryAccess().lookupOrThrow(SaturnResourceKeys.ABILITY)
                        .get(Identifier.parse("cofire:flight/" + tier)).orElseThrow();
                abilities.grant(old, Sources.granted(MxtSources.Grant.REALM_STAGE, Identifier.parse("cofire:" + tier)));
            }
            pool.set(qi, 50);
            expect(player, "", 56);
            check(!FreeFlightPermission.owns(player), "stale mortal grants");
            legacy.ifPresent(old -> {
                Holder<Aura> other = old.value().aura();
                check(!other.equals(aura) && !other.value().resource().equals(qi), "aliased legacy pool");
                spirit.setRealmStage(old);
                MinorStageService.refresh(player, other, FormulaContext.of(player));
                pool.set(other.value().resource(), 37);
                expect(player, "", 56);
                check(!FreeFlightPermission.owns(player), "legacy-only flight");
            });
            stages.raiseMinorStageRecord(registry.get(Identifier.parse("cofire:lianqi")).orElseThrow(), 8);
            spirit.setRealmStage(registry.get(Identifier.parse("cofire:zhuji")).orElseThrow());
            expect(player, "", 84);
            player.getInventory().add(Items.GOLD_BLOCK.getDefaultInstance());
            spirit.setCultivationProgress(aura, 240);
            Result<Void> result = CultivationService.attempt(player, spirit, pool, aura, FormulaContext.of(player), () -> true);
            check(result.getFailure().isEmpty() && pool.get(qi) == 15, "breakthrough " + result.getFailure());
            expect(player, "jindan", 120);
            FreeFlightService.handleToggle(player, true);
            FreeFlightService.handleToggle(player, true);
            check(player.getAbilities().flying && pool.get(qi) == 10, "takeoff charged once");
            player.setOnGround(false);
            spirit.setRealmStage(registry.get(Identifier.parse("cofire:zhuji")).orElseThrow());
            expect(player, "", 84);
            check(FreeFlightService.motion(player).forcedDescent() > 0, "demotion in flight");
            player.setOnGround(true);
            FreeFlightService.tick(player);
            check(!player.getAbilities().flying && !FreeFlightPermission.owns(player), "demotion landing");
            int[] limits = {120, 164, 216, 276, 348, 428, 520};
            for (int i = 0; i < TIERS.length; i++) {
                Holder.Reference<RealmStage> target = registry.get(Identifier.parse("cofire:" + TIERS[i])).orElseThrow();
                spirit.setRealmStage(target);
                MinorStageService.refresh(player, aura, FormulaContext.of(player));
                expect(player, TIERS[i], limits[i]);
            }
            stages.raiseMinorStageRecord(spirit.realmStage(aura), 8);
            DailyAura.refund(player, 1000);
            expect(player, "dujie", 640);
            WatchMeals.start(player);
            check(WatchMeals.reserve(player) && WatchMeals.ledger(player).locked() == 160, "fast before demotion");
            spirit.setRealmStage(registry.get(Identifier.parse("cofire:jindan")).orElseThrow());
            expect(player, "jindan", 120);
            check(pool.get(qi) == 120 && pool.audit(qi).minSnapshot() == 0 && WatchMeals.ledger(player).running()
                    && WatchMeals.ledger(player).locked() == 0, "demotion clamp after fast");
            WatchMeals.cancel(player);
            FreeFlightService.handleToggle(player, true);
            check(player.getAbilities().flying && pool.get(qi) == 115, "takeoff after rollback");
            legacy.ifPresent(old -> check(pool.get(old.value().aura().value().resource()) == 37, "legacy debited"));
            LOG.info("LIFE46 legacy={} qi={} before death", legacy.isPresent(), pool.get(qi));
            respawn.setPos(at.getCenter());
            respawn.setGameMode(GameType.SURVIVAL);
            respawn.setOnGround(true);
            if (fullClone) EventHooks.onPlayerClone(respawn, player, true);
            else {
                respawn.copyAttachmentsFrom(player, true);
                FreeFlightEventBridge.clone(new PlayerEvent.Clone(respawn, player, true));
            }
            check(!FreeFlightPermission.owns(player), "old session after clone");
            expect(respawn, "jindan", 120);
            ResourceHolderAttachment newPool = respawn.getData(SaturnAttachments.RESOURCE_HOLDER);
            check(!respawn.getAbilities().flying && newPool.get(qi) == 115, "death carried motion or changed qi");
            respawn.getData(MxtAttachments.CULTIVATION).resetCultivation();
            expect(respawn, "", 56);
            check(!FreeFlightPermission.owns(respawn) && newPool.get(qi) == 56, "reset with historical records");
            respawn.getData(MxtAttachments.MINOR_STAGES).clearMinorStageRecords();
            expect(respawn, "", 56);
            check(!respawn.mayFly(), "reset retained flight");
            LOG.info("LIFE46 PASS fullClone={} historical records, reset, dual={}", fullClone, legacy.isPresent());
        } finally {
            FreeFlightService.reset(player);
            FreeFlightService.reset(respawn);
        }
    }
}
