package com.iafenvoy.cofire.registry;

import com.iafenvoy.cofire.alchemy.AlchemyMedicines;
import com.iafenvoy.cofire.alchemy.BrineGathering;
import com.iafenvoy.cofire.alchemy.DoseFeedback;
import com.iafenvoy.cofire.block.FurnaceRemoval;
import com.iafenvoy.cofire.block.RidgeSurvey;
import com.iafenvoy.cofire.block.StormWindow;
import com.iafenvoy.cofire.block.WaterSurvey;
import com.iafenvoy.cofire.crafting.*;
import com.iafenvoy.cofire.cultivation.*;
import com.iafenvoy.cofire.formation.BladeArray;
import com.iafenvoy.cofire.formation.FormationRest;
import com.iafenvoy.cofire.item.*;
import com.iafenvoy.cofire.talisman.*;
import com.iafenvoy.cofire.world.FaunaGathering;
import com.iafenvoy.cofire.world.FlameGift;
import com.iafenvoy.cofire.world.NatureGathering;
import com.iafenvoy.cofire.world.TravelFinds;
import com.iafenvoy.mxt.data.talisman.Talisman;
import com.iafenvoy.mxt.data.talisman.TalismanType;
import com.iafenvoy.mxt.event.*;
import com.iafenvoy.mxt.runtime.formation.FormationEvents;
import com.iafenvoy.mxt.runtime.talisman.TalismanService;
import com.iafenvoy.saturn.event.AbilityUseEvent;
import net.minecraft.core.Holder;
import net.minecraft.util.TriState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.VanillaGameEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionKnockbackEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public final class CofireEvents {
    private CofireEvents() {
    }

    static void register() {
        IEventBus events = NeoForge.EVENT_BUS;
        cultivation(events);
        gathering(events);
        talismans(events);
        equipmentAndWorkstations(events);
        trials(events);
    }

    private static void cultivation(IEventBus events) {
        events.addListener(EventPriority.LOWEST, LivingEntityUseItemEvent.Finish.class, DoseFeedback::finish);
        events.addListener(LivingEntityUseItemEvent.Tick.class, DoseFeedback::onLivingEntityUseItemTick);
        events.addListener(LivingEntityUseItemEvent.Stop.class, DoseFeedback::onLivingEntityUseItemStop);
        events.addListener(PlayerInteractEvent.RightClickBlock.class, CofireEvents::prioritizeTalisman);
        events.addListener(PlayerTickEvent.Post.class, ManualItem::display);
        events.addListener(PlayerInteractEvent.RightClickBlock.class, WatchMeals::onPlayerInteractRightClickBlock);
        events.addListener(PlayerTickEvent.Post.class, WatchMeals::onPlayerTickPost);
        events.addListener(PlayerInteractEvent.RightClickBlock.class, PracticeNotes::write);
        events.addListener(PlayerInteractEvent.RightClickBlock.class, LandSurvey::use);
        events.addListener(PlayerInteractEvent.RightClickBlock.class, HivePact::use);
        events.addListener(PlayerInteractEvent.RightClickBlock.class, MonthlyStudy::use);
        events.addListener(PlayerEvent.PlayerLoggedOutEvent.class, MonthlyStudy::onPlayerLoggedOut);
        events.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, MonthlyStudy::onPlayerChangedDimension);
        events.addListener(LivingDeathEvent.class, MonthlyStudy::onLivingDeath);
        events.addListener(ServerStoppedEvent.class, MonthlyStudy::onServerStopped);
        events.addListener(PlayerTickEvent.Post.class, MonthlyStudy::onPlayerTickPost);
        CofireServerKeys.register();
        events.addListener(PlayerTickEvent.Post.class, Introspection::onPlayerTickPost);
        events.addListener(AttackEntityEvent.class, FieldSigns.Shed::attack);
        events.addListener(LivingIncomingDamageEvent.class, FieldSigns.Shed::damage);
        events.addListener(EventPriority.LOW, LivingIncomingDamageEvent.class, GuardTools::guard);
        events.addListener(EventPriority.LOW, LivingIncomingDamageEvent.class, CraftTools::guardThorns);
        events.addListener(AttackEntityEvent.class, Introspection::onAttackEntity);
        events.addListener(LivingDamageEvent.Post.class, Introspection::onLivingDamagePost);
        events.addListener(PlayerEvent.PlayerLoggedOutEvent.class, Introspection::onPlayerLoggedOut);
        events.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, Introspection::onPlayerChangedDimension);
        events.addListener(TerminalCultivationEvent.class, FinalPractice::limit);
        events.addListener(EventPriority.LOWEST, TechniqueActivationEvent.class, Concealment::beforeTechnique);
        events.addListener(CollectConsumptionEvent.class, Concealment::quote);
        events.addListener(ItemEntityPickupEvent.Post.class, Concealment::pickHerb);
        events.addListener(EventPriority.LOWEST, PlayerInteractEvent.RightClickItem.class, Concealment::readBook);
        events.addListener(PlayerTickEvent.Post.class, Concealment::onPlayerTickPost);
        events.addListener(PlayerEvent.PlayerLoggedOutEvent.class, Concealment::onPlayerLoggedOut);
        events.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, Concealment::onPlayerChangedDimension);
        events.addListener(EntityTickEvent.Post.class, Concealment::onEntityTickPost);
        events.addListener(PlayerEvent.PlayerLoggedOutEvent.class, Whisper::onPlayerLoggedOut);
        events.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, Whisper::onPlayerChangedDimension);
        events.addListener(ServerTickEvent.Post.class, Whisper::onServerTickPost);
        events.addListener(ServerStoppedEvent.class, Whisper::onServerStopped);
        events.addListener(PlayerTickEvent.Post.class, TorchArt::tick);
        events.addListener(PlayerTickEvent.Post.class, ThunderArt::tick);
        events.addListener(EventPriority.HIGH, LivingDamageEvent.Pre.class, ThunderArt::protect);
        events.addListener(AbilityUseEvent.Post.class, ArtPractice::paid);
        events.addListener(PlayerTickEvent.Post.class, HealingArt::tick);
        events.addListener(PlayerEvent.PlayerLoggedOutEvent.class, HealingArt::leave);
        events.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, HealingArt::leave);
        events.addListener(PlayerEvent.PlayerLoggedOutEvent.class, MartialArt::leave);
        events.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, MartialArt::leave);
        events.addListener(PlayerTickEvent.Post.class, MartialArt::tick);
        events.addListener(LivingDamageEvent.Pre.class, MartialArt::damage);
        events.addListener(PlayerTickEvent.Post.class, ScriptArt::tick);
    }

    private static void gathering(IEventBus events) {
        events.addListener(EntityTickEvent.Pre.class, FeatherFall::descend);
        events.addListener(EntityJoinLevelEvent.class, StormWindow::strike);
        events.addListener(PlayerInteractEvent.RightClickBlock.class, RidgeSurvey::survey);
        events.addListener(PlayerInteractEvent.RightClickBlock.class, WaterSurvey::interact);
        events.addListener(LivingDamageEvent.Post.class, FaunaGathering::onLivingDamagePost);
        events.addListener(EventPriority.LOWEST, LivingDropsEvent.class, FaunaGathering::hunt);
        events.addListener(EventPriority.LOWEST, ItemFishedEvent.class, FaunaGathering::fish);
        events.addListener(PlayerInteractEvent.RightClickBlock.class, FaunaGathering::gatherBlock);
        events.addListener(PlayerInteractEvent.EntityInteractSpecific.class, FaunaGathering::interact);
        events.addListener(PlayerInteractEvent.RightClickBlock.class, NatureGathering::gather);
        events.addListener(PlayerInteractEvent.RightClickBlock.class, TravelFinds::click);
        events.addListener(PlayerTickEvent.Post.class, TravelFinds::onPlayerTickPost);
        events.addListener(LevelTickEvent.Post.class, TravelFinds::onLevelTickPost);
        events.addListener(PlayerTickEvent.Post.class, TravelGear::onPlayerTickPost);
        events.addListener(LivingDamageEvent.Post.class, TravelGear::onLivingDamagePost);
        events.addListener(PlayerEvent.PlayerLoggedOutEvent.class, TravelParty::onPlayerLoggedOut);
        events.addListener(PlayerTickEvent.Post.class, TravelParty::onPlayerTickPost);
    }

    private static void talismans(IEventBus events) {
        events.addListener(EntityTickEvent.Post.class, AshWall::strike);
        events.addListener(EntityTickEvent.Pre.class, AshWall::guard);
        events.addListener(EntityTickEvent.Post.class, TideSurvey::scan);
        events.addListener(EntityTickEvent.Post.class, LandSigns::scan);
        events.addListener(EntityTickEvent.Post.class, BankTrace::tick);
        events.addListener(LivingDamageEvent.Pre.class, Ward::intercept);
        events.addListener(PlayerTickEvent.Post.class, Ward::onPlayerTickPost);
        events.addListener(EntityTickEvent.Post.class, MudTrace::step);
        events.addListener(ServerTickEvent.Post.class, MudTrace::tick);
        events.addListener(ServerStoppedEvent.class, MudTrace::onServerStopped);
        events.addListener(ServerTickEvent.Post.class, FieldSigns::tick);
        events.addListener(ServerTickEvent.Post.class, FieldRite::tick);
        events.addListener(MobEffectEvent.Applicable.class, FieldRite::fumes);
        events.addListener(PlayerInteractEvent.RightClickItem.class, FieldWork::uncork);
        events.addListener(BlockEvent.EntityPlaceEvent.class, FieldWork::place);
        events.addListener(BreakBlockEvent.class, FieldWork::destroy);
        events.addListener(PlayerInteractEvent.RightClickBlock.class, FieldWork::open);
        events.addListener(PlayerTickEvent.Post.class, FieldWork::step);
        events.addListener(ServerStoppedEvent.class, FieldWork::stop);
        events.addListener(RegisterCommandsEvent.class, CofireCommands::commands);
        events.addListener(PlayerEvent.PlayerLoggedOutEvent.class, RiteConsent::leave);
        events.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, RiteConsent::leave);
        events.addListener(ServerTickEvent.Post.class, RiteConsent::tick);
        events.addListener(ServerStoppedEvent.class, RiteConsent::stop);
        events.addListener(EventPriority.LOWEST, LivingDamageEvent.Pre.class, RiteConsent::damage);
        events.addListener(PlayerContainerEvent.Open.class, FieldSigns::breakSeal);
        events.addListener(EntityTickEvent.Post.class, FieldSigns::unpin);
        events.addListener(ServerStoppedEvent.class, FieldSigns::onServerStopped);
        events.addListener(ServerStoppedEvent.class, FieldRite::stop);
    }

    private static void equipmentAndWorkstations(IEventBus events) {
        events.addListener(EntityMountEvent.class, SaltSatchel::onEntityMount);
        events.addListener(PlayerInteractEvent.EntityInteractSpecific.class, CraftTools::onEntityInteractSpecific);
        events.addListener(PlayerInteractEvent.RightClickBlock.class, CraftTools.ReturnBrush::bind);
        events.addListener(PlayerTickEvent.Post.class, CraftTools::onPlayerTickPost);
        events.addListener(PlayerInteractEvent.RightClickBlock.class, BrineGathering::gather);
        events.addListener(PlayerTickEvent.Pre.class, AlchemyMedicines::onPlayerTickPre);
        events.addListener(PlayerTickEvent.Post.class, AlchemyMedicines::onPlayerTickPost);
        events.addListener(LivingDamageEvent.Post.class, AlchemyMedicines::onLivingDamagePost);
        events.addListener(PlayerEvent.PlayerLoggedOutEvent.class, AlchemyMedicines::onPlayerLoggedOut);
        events.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, AlchemyMedicines::onPlayerChangedDimension);
        events.addListener(PlayerInteractEvent.RightClickBlock.class, CellWork::use);
        events.addListener(PlayerTickEvent.Post.class, CellWork::settle);
        events.addListener(PlayerInteractEvent.RightClickBlock.class, SilenceBanner::sew);
        events.addListener(PlayerTickEvent.Post.class, SilenceBanner::tick);
        events.addListener(VanillaGameEvent.class, SilenceBanner::step);
        events.addListener(EntityTickEvent.Post.class, MindPagoda::tick);
        events.addListener(MobEffectEvent.Applicable.class, MindPagoda::intercept);
        events.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, BladeArray::forget);
        events.addListener(PlayerEvent.PlayerLoggedOutEvent.class, BladeArray::forget);
        events.addListener(PlayerTickEvent.Post.class, BladeArray::onPlayerTickPost);
        events.addListener(PlayerInteractEvent.RightClickBlock.class, BladeArray::tap);
        events.addListener(FormationEvent.Activate.class, BladeArray::onFormationActivate);
        events.addListener(FormationEvent.Activate.class, FormationRest::reserve);
        events.addListener(LevelTickEvent.Pre.class, FormationRest::tick);
        events.addListener(FormationEvent.Deactivate.class, BladeArray::onFormationDeactivate);
        FormationEvents.register(BladeArray.ID, 1, BladeArray::pulse);
        events.addListener(PlayerInteractEvent.RightClickBlock.class, LensWork::use);
        events.addListener(PlayerInteractEvent.RightClickBlock.class, CoolingWork::use);
        events.addListener(PlayerInteractEvent.RightClickBlock.class, FieldTools::work);
        events.addListener(PlayerEvent.PlayerLoggedOutEvent.class, FieldTools::onPlayerLoggedOut);
        events.addListener(PlayerTickEvent.Post.class, FieldTools::onPlayerTickPost);
        events.addListener(EntityTickEvent.Post.class, FieldTools::onEntityTickPost);
        events.addListener(AttackEntityEvent.class, FieldTools::spar);
        events.addListener(PlayerInteractEvent.RightClickItem.class, FieldTools::watch);
        events.addListener(PlayerEvent.PlayerLoggedOutEvent.class, FieldRemedy::onPlayerLoggedOut);
        events.addListener(EntityMountEvent.class, FieldRemedy::onEntityMount);
        events.addListener(LivingDamageEvent.Post.class, FieldRemedy::onLivingDamagePost);
        events.addListener(PlayerTickEvent.Post.class, FieldRemedy::onPlayerTickPost);
        events.addListener(PlayerTickEvent.Pre.class, FieldRemedy::onPlayerTickPre);
        events.addListener(ServerStoppedEvent.class, RouteBuoy::onServerStopped);
        events.addListener(PlayerEvent.PlayerLoggedOutEvent.class, RouteBuoy::onPlayerLoggedOut);
        events.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, RouteBuoy::onPlayerChangedDimension);
        events.addListener(PlayerTickEvent.Post.class, RouteBuoy::onPlayerTickPost);
        events.addListener(PlayerInteractEvent.EntityInteractSpecific.class, KeelStone::onEntityInteractSpecific);
        events.addListener(ServerTickEvent.Pre.class, KeelStone::onServerTickPre);
        events.addListener(EntityTickEvent.Pre.class, KeelStone::onEntityTickPre);
        events.addListener(EntityTickEvent.Post.class, KeelStone::onEntityTickPost);
        events.addListener(ServerStoppedEvent.class, KeelStone::onServerStopped);
        events.addListener(EntityTickEvent.Post.class, SealClay::onEntityTickPost);
        events.addListener(EntityMountEvent.class, SealClay::onEntityMount);
        events.addListener(ItemTooltipEvent.class, Workshop::onItemTooltip);
        events.addListener(PlayerTickEvent.Post.class, FlameGift::onPlayerTickPost);
        events.addListener(LivingDamageEvent.Pre.class, FlameGift::damage);
        events.addListener(LevelTickEvent.Pre.class, FurnaceRemoval::onLevelTickPre);
    }

    private static void trials(IEventBus events) {
        events.addListener(LevelTickEvent.Post.class, WatchRelay::onLevelTickPost);
        events.addListener(PlayerTickEvent.Pre.class, WatchRelay::onPlayerTickPre);
        events.addListener(PlayerEvent.PlayerLoggedOutEvent.class, WatchRelay::onPlayerLoggedOut);
        events.addListener(LivingDeathEvent.class, WatchRelay::onLivingDeath);
        events.addListener(CultivationBreakEvent.Pre.class, SoloTrial::onCultivationBreakPre);
        events.addListener(CultivationBreakEvent.Post.class, SoloTrial::onCultivationBreakPost);
        events.addListener(EventPriority.HIGH, PlayerEvent.PlayerLoggedOutEvent.class, RealmAccess::leaving);
        events.addListener(EventPriority.HIGH, PlayerTickEvent.Pre.class, RealmAccess::beforeTick);
        events.addListener(PlayerTickEvent.Pre.class, SoloTrial::onPlayerTickPre);
        events.addListener(LivingDeathEvent.class, SoloTrial::onLivingDeath);
        events.addListener(PlayerEvent.PlayerLoggedOutEvent.class, SoloTrial::onPlayerLoggedOut);
        events.addListener(PlayerTickEvent.Post.class, FinalVow::onPlayerTickPost);
        events.addListener(EventPriority.LOWEST, VanillaGameEvent.class, StepSpring::record);
        events.addListener(PlayerInteractEvent.RightClickBlock.class, AnchorBoots::use);
        events.addListener(PlayerTickEvent.Post.class, AnchorBoots::onPlayerTickPost);
        events.addListener(EventPriority.HIGH, LivingKnockBackEvent.class, CraftTools.PillarRing::knock);
        events.addListener(EventPriority.HIGH, ExplosionKnockbackEvent.class, CraftTools.PillarRing::blast);
        events.addListener(LivingKnockBackEvent.class, FieldSigns.Ward::knock);
        events.addListener(LivingKnockBackEvent.class, FieldRite::knock);
        events.addListener(LivingDamageEvent.Pre.class, FieldSigns.Ward::damage);
        events.addListener(EntityJoinLevelEvent.class, FieldSigns.Veil::launch);
        events.addListener(EntityTickEvent.Post.class, FieldSigns.Veil::flight);
        events.addListener(ProjectileImpactEvent.class, FieldSigns.Ward::deflect);
        events.addListener(EventPriority.LOW, LivingKnockBackEvent.class, MovementTools::knock);
        events.addListener(EventPriority.LOW, ExplosionKnockbackEvent.class, MovementTools::blast);
        events.addListener(EventPriority.LOWEST, LivingKnockBackEvent.class, AnchorBoots::knock);
        events.addListener(EventPriority.LOWEST, ExplosionKnockbackEvent.class, AnchorBoots::blast);
    }

    private static void prioritizeTalisman(PlayerInteractEvent.RightClickBlock event) {
        // A binder in the off hand would otherwise suppress crouching desk interactions.
        if (event.getHand() == InteractionHand.MAIN_HAND && event.getItemStack().isEmpty()
                && event.getEntity().isShiftKeyDown() && !event.getEntity().getOffhandItem().isEmpty()
                && (event.getLevel().getBlockState(event.getPos()).getBlock() instanceof ScriptDesk
                || event.getLevel().getBlockState(event.getPos()).getBlock() instanceof ScriptDesk.Wing)) {
            event.setUseBlock(TriState.TRUE);
            return;
        }
        Holder<Talisman> inscription = TalismanService.inscribed(event.getItemStack());
        if (inscription == null) return;
        TalismanType type = inscription.value().type();
        Block block = event.getLevel().getBlockState(event.getPos()).getBlock();
        if (type instanceof FieldRite || (type instanceof Drizzle && block instanceof RainLamp) || (type instanceof Preserve && block instanceof ChestBlock))
            event.setUseBlock(TriState.FALSE);
    }
}
