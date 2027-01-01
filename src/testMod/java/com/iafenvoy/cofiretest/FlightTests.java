package com.iafenvoy.cofiretest;

import com.iafenvoy.cofire.alchemy.AlchemyMedicines;
import com.iafenvoy.cofire.cultivation.RealmAccess;
import com.iafenvoy.cofire.registry.CofireAttachments;
import com.iafenvoy.cofire.registry.CofireControlEffects;
import com.iafenvoy.cofire.talisman.FeatherFall;
import com.iafenvoy.mxt.attachment.CultivationAttachment;
import com.iafenvoy.mxt.data.cultivation.Cultivation;
import com.iafenvoy.mxt.data.cultivation.RealmStage;
import com.iafenvoy.mxt.registry.MxtAttachments;
import com.iafenvoy.mxt.registry.MxtResourceKeys;
import com.iafenvoy.mxt.runtime.cultivation.CultivationMethodService;
import com.iafenvoy.mxt.runtime.cultivation.CultivationModeService;
import com.iafenvoy.mxt.runtime.flight.FreeFlightMotion;
import com.iafenvoy.mxt.runtime.flight.FreeFlightService;
import com.iafenvoy.mxt.runtime.resource.ResourceRegenStage;
import com.iafenvoy.mxt.runtime.world.AuraResult;
import com.iafenvoy.mxt.runtime.world.AuraService;
import com.iafenvoy.saturn.attachment.ResourceHolderAttachment;
import com.iafenvoy.saturn.data.resource.Resource;
import com.iafenvoy.saturn.event.CollectTickStagesEvent;
import com.iafenvoy.saturn.registry.SaturnAttachments;
import com.iafenvoy.saturn.util.formula.FormulaContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.PlayerDataStorage;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.ArrayList;
import java.util.function.Consumer;

final class FlightTests {
    static void run(GameTestHelper helper) {
        FlightLifecycleTests.run(helper);
        CollectTickStagesEvent stages = new CollectTickStagesEvent();
        ResourceRegenStage.onCollectStages(stages);
        Consumer<LivingEntity> regen = stages.stages().getFirst().handler();
        ServerLevel world = helper.getLevel();
        helper.setBlock(new BlockPos(2, 1, 3), Blocks.STONE);
        ArrayList<TestSession> rigs = new ArrayList<>();
        record Tier(String name, int period, double speed, int climb) {
        }
        for (Tier tier : new Tier[]{new Tier("jindan", 20, 4.8, 3), new Tier("yuanying", 25, 7.2, 4),
                new Tier("huashen", 30, 10.4, 5), new Tier("heti", 40, 13.6, 6), new Tier("dongxu", 50, 17.6, 8),
                new Tier("hedao", 60, 22.4, 10), new Tier("dujie", 80, 28.8, 12)}) {
            TestSession rig = TestSession.scribe(world, helper.absolutePos(new BlockPos(2, 2, 2)));
            rigs.add(rig);
            ServerPlayer p = rig.player();
            Holder.Reference<RealmStage> realm = p.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE)
                    .get(Identifier.parse("cofire:" + tier.name)).orElseThrow();
            p.getData(MxtAttachments.CULTIVATION).setRealmStage(realm);
            ResourceHolderAttachment pool = p.getData(SaturnAttachments.RESOURCE_HOLDER);
            Holder<Resource> qi = realm.value().aura().value().resource();
            pool.set(qi, 30);
            RealmAccess.reconcile(p);
            FreeFlightService.tick(p);
            for (boolean sprint : new boolean[]{false, true}) {
                p.setSprinting(sprint);
                int price = sprint ? 6 : 5;
                pool.set(qi, price - .25);
                FreeFlightService.handleToggle(p, true);
                double denied = pool.get(qi);
                check(!p.getAbilities().flying && denied == price - .25, tier + " partial takeoff debit " + denied);
                pool.set(qi, price);
                FreeFlightService.handleToggle(p, true);
                double paid = pool.get(qi);
                check(p.getAbilities().flying && paid == 0, tier + " exact takeoff " + paid);
                FreeFlightService.handleToggle(p, false);
                System.out.println("COFIRE_FEE " + tier.name + " sprint=" + sprint + " rejectedBalance=" + denied + " exact=" + price + " remaining=" + paid);
            }
            p.setSprinting(false);
            pool.set(qi, 30);
            FreeFlightService.handleToggle(p, true);
            FreeFlightService.handleToggle(p, true);
            check(p.getAbilities().flying && pool.get(qi) == 25, tier + " takeoff " + pool.get(qi));
            regen.accept(p);
            check(pool.get(qi) == 25, tier + " ground flag");
            p.setOnGround(false);
            p.setPos(p.position().add(0, 6, 0));
            if (tier.name.equals("jindan")) practice(p, regen);
            long takeoff = world.getGameTime();
            // One real billing period per mode. Each update goes through MXT's movement budget.
            for (int tick = 1; tick <= 6 * tier.period; tick++) {
                int n = tick;
                helper.runAfterDelay(n, () -> {
                    int mode = (n - 1) / tier.period;
                    long elapsed = world.getGameTime() - takeoff;
                    check(elapsed == n, tier + " scheduled tick=" + n + " elapsed=" + elapsed);
                    FreeFlightMotion motion = FreeFlightService.motion(p);
                    p.setSprinting(mode == 1);
                    int sign = (n % 2 == 0 ? 1 : -1);
                    Vec3 input = switch (mode) {
                        case 0, 1 -> new Vec3(sign * 4, 0, 0);
                        case 3 -> new Vec3(0, 2, 0);
                        case 4 -> new Vec3(0, -2, 0);
                        default -> Vec3.ZERO;
                    };
                    Vec3 step = motion.constrain(input, p.getY(), mode == 1, mode == 2);
                    double speed = switch (mode) {
                        case 0 -> tier.speed;
                        case 1 -> tier.speed * 1.25;
                        case 3, 4 -> tier.climb;
                        default -> 0;
                    };
                    check(Math.abs(step.length() * 20 - speed) < 1e-5 && FreeFlightService.acceptMovement(p, p.position().add(step)),
                            tier + " movement " + mode + " at " + n + " " + step);
                    p.move(MoverType.SELF, step);
                    p.setKnownMovement(step);
                    check(!p.onGround(), tier + " collision " + n);
                    double beforeCharge = pool.get(qi);
                    FreeFlightService.tick(p);
                    double afterCharge = pool.get(qi);
                    regen.accept(p);
                    if (mode < 5 && n % tier.period != 0)
                        check(beforeCharge == pool.get(qi), tier + " off-cycle change tick=" + n + " before=" + beforeCharge + " billed=" + afterCharge + " now=" + pool.get(qi));
                    if (n % tier.period != 0) return;
                    if (mode < 5) {
                        double expected = 25 - 2 * (mode + 1) - (mode >= 1 ? 1 : 0);
                        check(pool.get(qi) == expected, tier + " mode " + mode + " qi=" + pool.get(qi) + " before=" + beforeCharge + " afterCharge=" + afterCharge + " elapsed=" + (world.getGameTime() - takeoff) + " expectedTick=" + n + " flying=" + p.getAbilities().flying);
                        if (mode == 4) pool.set(qi, 0);
                        return;
                    }
                    FreeFlightMotion fall = FreeFlightService.motion(p);
                    Vec3 down = fall.constrain(Vec3.ZERO, p.getY(), false, true);
                    check(down.y < 0 && fall.ascent() == 0 && pool.get(qi) == 0, tier + " exhaustion");
                    FreeFlightService.handleToggle(p, true);
                    check(FreeFlightService.motion(p).forcedDescent() > 0, tier + " descent bypass");
                    descend(helper, p, false, 0, () -> {
                        FreeFlightService.tick(p);
                        regen.accept(p);
                        check(!p.getAbilities().flying && pool.get(qi) > 0, tier + " recovery");
                        double recovered = pool.get(qi);
                        pool.set(qi, 30);
                        FreeFlightService.tick(p);
                        FreeFlightService.handleToggle(p, true);
                        p.move(MoverType.SELF, new Vec3(0, 6, 0));
                        check(!p.onGround() && p.getAbilities().flying, tier + " second ascent");
                        PlayerDataStorage storage = world.getServer().getPlayerList().getPlayerIo();
                        RealmAccess.leaving(new PlayerEvent.PlayerLoggedOutEvent(p));
                        FreeFlightService.logout(p);
                        storage.save(p);
                        TestSession next = TestSession.open(world, p.getGameProfile());
                        rigs.add(next);
                        ServerPlayer login = next.player();
                        login.load(TagValueInput.create(ProblemReporter.DISCARDING, world.registryAccess(),
                                storage.load(new NameAndId(p.getGameProfile())).orElseThrow()));
                        login.connection.markClientLoaded();
                        check(!login.onGround() && Math.abs(login.getY() - p.getY()) < .001, tier + " saved altitude");
                        RealmAccess.reconcile(login);
                        FreeFlightService.tick(login);
                        ResourceHolderAttachment saved = login.getData(SaturnAttachments.RESOURCE_HOLDER);
                        check(login.mayFly() && !login.getAbilities().flying && saved.get(qi) == 25,
                                tier + " reconnect " + saved.get(qi) + " may=" + login.mayFly() + " active=" + login.getAbilities().flying);
                        check(login.hasEffect(CofireControlEffects.FEATHER), tier + " reconnect protection");
                        FreeFlightService.handleToggle(login, true);
                        boolean airborne = login.getAbilities().flying;
                        check(!airborne, tier + " bypass before landing");
                        descend(helper, login, true, 0, () -> {
                            RealmAccess.reconcile(login);
                            check(!login.hasData(CofireAttachments.LANDING.get()), tier + " landing cleanup");
                            FreeFlightService.tick(login);
                            FreeFlightService.handleToggle(login, true);
                            check(login.getAbilities().flying && saved.get(qi) == 20, tier + " paid restart");
                            login.setOnGround(false);
                            login.setPos(login.position().add(0, 6, 0));
                            login.setSprinting(true);
                            login.setKnownMovement(new Vec3(.1, .1, 0));
                            saved.set(qi, 2.75);
                            helper.startSequence().thenExecuteAfter(tier.period, () -> {
                                FreeFlightService.tick(login);
                                double descent = FreeFlightService.motion(login).forcedDescent();
                                check(descent > 0 && saved.get(qi) == 2.75, tier + " insufficient sprint upkeep " + saved.get(qi));
                                System.out.println("COFIRE_SHORT " + tier.name + " remaining=" + saved.get(qi) + " descent=" + descent);
                            });
                            System.out.println("COFIRE_REJOIN " + tier.name + " airborne=" + airborne + " qi=" + saved.get(qi));
                            System.out.println("COFIRE_FLIGHT " + tier + " modes=23,20,18,16,14 descent=" + down.y + " ground=" + recovered);
                        });
                    });
                });
            }
        }
        helper.runAfterDelay(645, () -> {
            check(rigs.size() == 14 && rigs.stream().skip(7).allMatch(r -> FreeFlightService.motion(r.player()).forcedDescent() > 0), "unfinished landings");
            for (TestSession rig : rigs) {
                FreeFlightService.logout(rig.player());
                rig.channel().finishAndReleaseAll();
            }
            helper.succeed();
        });
    }

    private static void descend(GameTestHelper helper, ServerPlayer p, boolean reconnect, int ticks, Runnable landed) {
        check(ticks < 55, "landing timeout " + p.position());
        // Keep recursive landing steps out of the delayed-task map while GameTest iterates it.
        helper.startSequence().thenExecuteAfter(1, () -> {
            if (reconnect) {
                RealmAccess.reconcile(p);
                MobEffectInstance feather = p.getEffect(CofireControlEffects.FEATHER);
                check(feather != null && feather.tickServer(p.level(), p, () -> {
                }), "reconnect protection expired");
                p.setDeltaMovement(0, -.6, 0);
                FeatherFall.descend(new EntityTickEvent.Pre(p));
            } else {
                FreeFlightService.tick(p);
                p.setDeltaMovement(FreeFlightService.motion(p).constrain(Vec3.ZERO, p.getY(), false, true));
            }
            Vec3 step = p.getDeltaMovement();
            check(Math.abs(step.y + (reconnect ? .18 : .15)) < 1e-6, "descent speed " + step);
            p.move(MoverType.SELF, step);
            if (p.onGround()) {
                check(ticks >= 32 && p.isAlive(), "early collision " + ticks);
                System.out.println("COFIRE_LANDING reconnect=" + reconnect + " steps=" + (ticks + 1) + " y=" + p.getY());
                landed.run();
            } else descend(helper, p, reconnect, ticks + 1, landed);
        });
    }

    private static void practice(ServerPlayer p, Consumer<LivingEntity> regen) {
        RegistryAccess registries = p.registryAccess();
        p.getData(MxtAttachments.SPIRIT_IDENTITY).physiques().add(registries.lookupOrThrow(MxtResourceKeys.PHYSIQUE)
                .get(Identifier.parse("cofire:pulse")).orElseThrow());
        p.getData(MxtAttachments.TECHNIQUE).addLearnedTechnique(registries.lookupOrThrow(MxtResourceKeys.TECHNIQUE)
                .get(Identifier.parse("cofire:torch")).orElseThrow());
        p.setItemSlot(EquipmentSlot.FEET, Tests.item("arms_anchor_boots").getDefaultInstance());
        CultivationAttachment spirit = p.getData(MxtAttachments.CULTIVATION);
        Holder<Resource> qi = RealmAccess.current(p).value().aura().value().resource();
        ResourceHolderAttachment pool = p.getData(SaturnAttachments.RESOURCE_HOLDER);
        Holder.Reference<Cultivation> method = registries.lookupOrThrow(MxtResourceKeys.CULTIVATION).get(Identifier.parse("cofire:hearth")).orElseThrow();
        FormulaContext ctx = FormulaContext.of(p);
        AuraResult zone = AuraService.getPositionAura(p.level(), p.blockPosition());
        check(!new AlchemyMedicines.CourseGate(true).test(p, ctx), "airborne dose");
        regen.accept(p);
        check(pool.get(qi) == 25, "passive airborne regen");
        CultivationModeService.startNamed(p, method);
        check(spirit.cultivating(), "hearth start");
        for (int n = 1; n <= 100; n++) {
            CultivationMethodService.tick(p, spirit, pool, zone, method, method.value(), p.level().getGameTime() + n,
                    ctx, () -> method.value().tickCondition().test(p, ctx));
            regen.accept(p);
        }
        double after = pool.get(qi);
        check(after <= 25 && after >= 19.99, "flight cultivation " + after);
        CultivationModeService.stopIfCultivating(p);
        System.out.println("COFIRE_PRACTICE flight=25 after100=" + after);
        pool.set(qi, 25);
    }

    private static void check(boolean ok, String reason) {
        if (!ok) throw new IllegalStateException(reason);
    }
}
