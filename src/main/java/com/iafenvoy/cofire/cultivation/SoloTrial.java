package com.iafenvoy.cofire.cultivation;

import com.iafenvoy.cofire.registry.CofireAttachments;
import com.iafenvoy.cofire.registry.tag.CofireFormationTags;
import com.iafenvoy.cofire.registry.tag.CofireRealmStageTags;
import com.iafenvoy.mxt.attachment.CultivationAttachment;
import com.iafenvoy.mxt.attachment.TribulationAttachment;
import com.iafenvoy.mxt.data.Tribulation;
import com.iafenvoy.mxt.data.aura.Aura;
import com.iafenvoy.mxt.data.cultivation.RealmStage;
import com.iafenvoy.mxt.data.formation.Formation;
import com.iafenvoy.mxt.event.CultivationBreakEvent;
import com.iafenvoy.mxt.registry.MxtAttachments;
import com.iafenvoy.mxt.registry.MxtResourceKeys;
import com.iafenvoy.mxt.runtime.cultivation.CultivationService;
import com.iafenvoy.mxt.runtime.formation.FormationInstance;
import com.iafenvoy.mxt.runtime.formation.FormationStructureValidator;
import com.iafenvoy.mxt.runtime.tribulation.TribulationService;
import com.iafenvoy.saturn.util.formula.FormulaContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Optional;

public final class SoloTrial {
    private static final Identifier STORM = Identifier.parse("cofire:nine_thunders");

    private static boolean guarding(ServerPlayer p, GlobalPos ward) {
        ServerLevel level = p.level();
        BlockPos at = ward.pos();
        if (ward.dimension() != level.dimension() || !level.hasChunkAt(at) || WatchMeals.ledger(p).running())
            return false;
        BlockState fire = level.getBlockState(at.above());
        if (!(fire.getBlock() instanceof CampfireBlock) || !fire.getValue(CampfireBlock.LIT)) return false;
        FormationInstance instance = level.getData(MxtAttachments.FORMATION_WORLD).get(at).orElse(null);
        if (instance == null || instance.owner().filter(p.getUUID()::equals).isEmpty()) return false;
        Optional<Holder.Reference<Formation>> definition = level.registryAccess().lookupOrThrow(MxtResourceKeys.FORMATION).get(instance.formation());
        return definition.filter(h -> h.is(CofireFormationTags.RELIEF)).map(h -> FormationStructureValidator.of(h.value())
                .matches(level, at, h.value())).orElse(false);
    }

    public static void handOver(ServerPlayer p, BlockPos at) {
        GlobalPos ward = GlobalPos.of(p.level().dimension(), at.immutable());
        if (!eligible(p) || !guarding(p, ward)) {
            p.sendSystemMessage(Component.translatable("cofire.solo.ward"));
            return;
        }
        WatchRelay.release(p);
        p.setData(CofireAttachments.TRIAL_RELIEF.get(), Optional.of(ward));
        p.sendSystemMessage(Component.translatable("cofire.solo.handover"));
    }

    private static boolean relieved(ServerPlayer p, GlobalPos site) {
        if (WatchRelay.linked(p)) return WatchRelay.covers(p, site);
        return p.getData(CofireAttachments.TRIAL_RELIEF.get()).filter(ward -> ward.pos().distSqr(site.pos()) >= 256
                && ward.pos().distSqr(site.pos()) <= 2304 && guarding(p, ward)).isPresent();
    }

    private static boolean beforeFinal(Holder<RealmStage> stage) {
        return stage != null && stage.value().nextRealm().filter(h -> h.is(CofireRealmStageTags.FINAL_PRACTICE)).isPresent();
    }

    static boolean eligible(ServerPlayer p) {
        return beforeFinal(RealmAccess.current(p)) && !p.hasData(CofireAttachments.TRIAL_SITE.get())
                && !p.getData(CofireAttachments.TRIAL_PASSED.get());
    }

    static void reconcile(ServerPlayer p, Holder<RealmStage> stage) {
        if (beforeFinal(stage)) return;
        if (p.hasData(CofireAttachments.TRIAL_SITE.get())) abandon(p);
        p.removeData(CofireAttachments.TRIAL_PASSED.get());
        clearWard(p);
        WatchRelay.releaseOwner(p);
    }

    static void clearWard(ServerPlayer p) {
        p.removeData(CofireAttachments.TRIAL_RELIEF.get());
    }

    public static void onCultivationBreakPre(CultivationBreakEvent.Pre event) {
        if (event.getTarget().is(CofireRealmStageTags.FINAL_PRACTICE) && event.getContext().player() instanceof ServerPlayer p
                && (!p.getData(CofireAttachments.TRIAL_PASSED.get()) || WatchMeals.ledger(p).running()))
            event.setCanceled(true);
    }

    public static void onCultivationBreakPost(CultivationBreakEvent.Post event) {
        if (event.getTarget().is(CofireRealmStageTags.FINAL_PRACTICE) && event.getContext().player() instanceof ServerPlayer p)
            p.removeData(CofireAttachments.TRIAL_PASSED.get());
    }

    public static void onPlayerTickPre(PlayerTickEvent.Pre event) {
        if (event.getEntity() instanceof ServerPlayer p && p.hasData(CofireAttachments.TRIAL_SITE.get())) checkSite(p);
    }

    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && p.hasData(CofireAttachments.TRIAL_SITE.get())) abandon(p);
    }

    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && p.hasData(CofireAttachments.TRIAL_SITE.get())) abandon(p);
    }

    private static boolean alone(ServerPlayer p, GlobalPos site) {
        return p.isAlive() && !p.isSpectator() && site.dimension() == p.level().dimension()
                && site.pos().closerToCenterThan(p.position(), 8)
                && p.level().players().stream().noneMatch(other -> other != p && other.isAlive() && !other.isSpectator()
                && site.pos().closerToCenterThan(other.position(), 16));
    }

    public static boolean handle(ServerPlayer p, Holder<Aura> aura) {
        CultivationAttachment spirit = p.getData(MxtAttachments.CULTIVATION);
        Holder<RealmStage> current = spirit.realmStage(aura);
        if (!beforeFinal(current))
            return false;
        if (WatchMeals.ledger(p).running()) {
            p.sendSystemMessage(Component.translatable("cofire.solo.watch"));
            return true;
        }
        if (p.getData(CofireAttachments.TRIAL_PASSED.get())) return false;
        TribulationAttachment trial = p.getData(MxtAttachments.TRIBULATION);
        if (trial.tribulation().isPresent() || spirit.cultivating()) {
            p.sendSystemMessage(Component.translatable("cofire.solo.busy"));
            return true;
        }
        FormulaContext ctx = FormulaContext.of(p);
        if (CultivationService.preview(p, aura, ctx).failure().isPresent()) return false;
        GlobalPos site = GlobalPos.of(p.level().dimension(), p.blockPosition());
        if (!alone(p, site)) {
            p.sendSystemMessage(Component.translatable("cofire.solo.clear"));
            return true;
        }
        if (!relieved(p, site)) {
            p.sendSystemMessage(Component.translatable("cofire.solo.ward"));
            return true;
        }
        Optional<Holder.Reference<Tribulation>> storm = p.registryAccess().lookupOrThrow(MxtResourceKeys.TRIBULATION).get(STORM);
        if (storm.isEmpty()) {
            p.sendSystemMessage(Component.translatable("cofire.solo.missing"));
            return true;
        }
        TribulationService.start(p, trial, storm.get(), p.level().getGameTime(), ctx)
                .ifFailure(f -> p.sendSystemMessage(f.message()));
        if (trial.tribulation().filter(h -> h.is(STORM)).isPresent()) {
            p.setData(CofireAttachments.TRIAL_SITE.get(), Optional.of(site));
            p.sendSystemMessage(Component.translatable("cofire.solo.start"));
        }
        return true;
    }

    private static void abandon(ServerPlayer p) {
        p.removeData(CofireAttachments.TRIAL_SITE.get());
        TribulationAttachment trial = p.getData(MxtAttachments.TRIBULATION);
        if (trial.tribulation().filter(h -> h.is(STORM)).isPresent()) TribulationService.cancel(trial);
        p.sendSystemMessage(Component.translatable("cofire.solo.fail"));
    }

    public static void checkSite(ServerPlayer p) {
        if (p.getData(MxtAttachments.TRIBULATION).tribulation().filter(h -> h.is(STORM)).isEmpty()
                || p.getData(CofireAttachments.TRIAL_SITE.get()).filter(s -> alone(p, s) && relieved(p, s)).isEmpty())
            abandon(p);
    }

    public static boolean finish(ServerPlayer p) {
        if (!beforeFinal(RealmAccess.current(p))
                || p.getData(CofireAttachments.TRIAL_SITE.get()).filter(s -> alone(p, s) && relieved(p, s)).isEmpty()) {
            abandon(p);
            return false;
        }
        p.removeData(CofireAttachments.TRIAL_SITE.get());
        p.removeData(CofireAttachments.TRIAL_RELIEF.get());
        WatchRelay.release(p);
        p.setData(CofireAttachments.TRIAL_PASSED.get(), true);
        p.sendSystemMessage(Component.translatable("cofire.solo.pass"));
        return true;
    }
}
