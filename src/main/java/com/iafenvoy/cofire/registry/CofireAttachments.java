package com.iafenvoy.cofire.registry;

import com.iafenvoy.cofire.CultivationOfFire;
import com.iafenvoy.cofire.block.FurnaceRemoval;
import com.iafenvoy.cofire.block.StormWindow;
import com.iafenvoy.cofire.crafting.*;
import com.iafenvoy.cofire.cultivation.*;
import com.iafenvoy.cofire.formation.BladeArray;
import com.iafenvoy.cofire.formation.FormationRest;
import com.iafenvoy.cofire.item.MindPagoda;
import com.iafenvoy.cofire.item.SilenceBanner;
import com.iafenvoy.cofire.talisman.BankTrace;
import com.iafenvoy.cofire.talisman.Ward;
import com.iafenvoy.cofire.world.FlameGift;
import com.iafenvoy.cofire.world.TravelFinds;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.*;

public final class CofireAttachments {
    private CofireAttachments() {
    }

    public static final DeferredRegister<AttachmentType<?>> REGISTRY = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, CultivationOfFire.MOD_ID);

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Boolean>> LANDING = REGISTRY.register(
            "landing", () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL.fieldOf("pending")).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<RealmAccess.Snapshot>> LAST_HEARTH = REGISTRY.register(
            "last_hearth", () -> AttachmentType.builder(() -> new RealmAccess.Snapshot(null, -1)).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Optional<StormWindow>>> METEOR_WINDOW = REGISTRY.register(
            "meteor_window", () -> AttachmentType.<Optional<StormWindow>>builder(Optional::empty).serialize(StormWindow.CODEC.optionalFieldOf("meteor")).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Long>> METEOR_SEASON = REGISTRY.register(
            "meteor_season", () -> AttachmentType.builder(() -> -1L).serialize(Codec.LONG.fieldOf("season")).copyOnDeath().build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Optional<StormWindow>>> FAULT_WINDOW = REGISTRY.register(
            "fault_window", () -> AttachmentType.<Optional<StormWindow>>builder(Optional::empty).serialize(StormWindow.CODEC.optionalFieldOf("fault")).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Long>> FAULT_SEASON = REGISTRY.register(
            "fault_season", () -> AttachmentType.builder(() -> -1L).serialize(Codec.LONG.fieldOf("season")).copyOnDeath().build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<List<FormationRest.Rest>>> FORMATION_RESTS = REGISTRY.register(
            "formation_rests", () -> AttachmentType.<List<FormationRest.Rest>>builder(() -> List.of())
                    .serialize(FormationRest.Rest.CODEC.listOf().fieldOf("rests")).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<List<FurnaceRemoval.Pending>>> FURNACE_REMOVALS = REGISTRY.register(
            "furnace_removals", () -> AttachmentType.<List<FurnaceRemoval.Pending>>builder(() -> List.of()).serialize(FurnaceRemoval.Pending.CODEC.listOf().fieldOf("parts")).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Long>> METEOR_COLLECTED = REGISTRY.register(
            "meteor_collected", () -> AttachmentType.builder(() -> -1L).serialize(Codec.LONG.fieldOf("tick")).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Optional<StormWindow>>> STORM_WINDOW = REGISTRY.register(
            "storm_window", () -> AttachmentType.<Optional<StormWindow>>builder(Optional::empty).serialize(StormWindow.CODEC.optionalFieldOf("strike")).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Optional<StormWindow>>> WATER_LINE = REGISTRY.register(
            "water_line", () -> AttachmentType.<Optional<StormWindow>>builder(Optional::empty).serialize(StormWindow.CODEC.optionalFieldOf("sample")).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Optional<StormWindow>>> DIVERTED = REGISTRY.register(
            "diverted", () -> AttachmentType.<Optional<StormWindow>>builder(Optional::empty).serialize(StormWindow.CODEC.optionalFieldOf("sample")).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Long>> SALT_COLLECTED = REGISTRY.register(
            "salt_collected", () -> AttachmentType.builder(() -> -1L).serialize(Codec.LONG.fieldOf("tick")).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Optional<CellWork.Job>>> CELL_JOB = REGISTRY.register(
            "cell_job", () -> AttachmentType.<Optional<CellWork.Job>>builder(Optional::empty).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Optional<CellWork.MoldJob>>> CAST_JOB = REGISTRY.register(
            "cast_job", () -> AttachmentType.<Optional<CellWork.MoldJob>>builder(Optional::empty).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Optional<CellWork.Inspection>>> BOLT_INSPECTION = REGISTRY.register(
            "bolt_inspection", () -> AttachmentType.<Optional<CellWork.Inspection>>builder(Optional::empty).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Optional<CellWork.Glaze>>> GLAZE_JOB = REGISTRY.register(
            "glaze_job", () -> AttachmentType.<Optional<CellWork.Glaze>>builder(Optional::empty).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Optional<CoolingWork.Mark>>> COOLING_JOB = REGISTRY.register(
            "cooling_job", () -> AttachmentType.<Optional<CoolingWork.Mark>>builder(Optional::empty).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<CraftJournal>> JOURNAL = REGISTRY.register(
            "journal", () -> AttachmentType.builder(() -> new CraftJournal(List.of(), List.of())).serialize(CraftJournal.CODEC).copyOnDeath().build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Optional<CraftTools.Grip>>> PILLAR_GRIP = REGISTRY.register(
            "pillar_grip", () -> AttachmentType.<Optional<CraftTools.Grip>>builder(Optional::empty).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Optional<CraftTools.Sample>>> SCALE_SAMPLE = REGISTRY.register(
            "scale_sample", () -> AttachmentType.<Optional<CraftTools.Sample>>builder(Optional::empty).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Optional<FieldTools.Job>>> FIELD_TOOL_JOB = REGISTRY.register(
            "field_tool_job", () -> AttachmentType.<Optional<FieldTools.Job>>builder(Optional::empty).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Optional<FieldTools.Sample>>> STRIDE_SAMPLE = REGISTRY.register(
            "stride_sample", () -> AttachmentType.<Optional<FieldTools.Sample>>builder(Optional::empty).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Optional<LensWork.Mark>>> LENS_MARK = REGISTRY.register(
            "lens_mark", () -> AttachmentType.<Optional<LensWork.Mark>>builder(Optional::empty).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Map<String, UUID>>> DELEGATES = REGISTRY.register(
            "workshop_delegates", () -> AttachmentType.<Map<String, UUID>>builder(() -> new HashMap<>())
                    .serialize(Codec.unboundedMap(Codec.STRING, UUIDUtil.CODEC).<Map<String, UUID>>xmap(HashMap::new, Map::copyOf).fieldOf("delegates")).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<LinkedHashSet<UUID>>> SETTLED = REGISTRY.register(
            "settled", () -> AttachmentType.<LinkedHashSet<UUID>>builder(() -> new LinkedHashSet<>()).serialize(UUIDUtil.CODEC.listOf().xmap(LinkedHashSet::new, List::copyOf).fieldOf("batches")).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Optional<FinalVow.Vow>>> FINAL_VOW = REGISTRY.register(
            "final_vow", () -> AttachmentType.<Optional<FinalVow.Vow>>builder(Optional::empty).serialize(FinalVow.Vow.CODEC.optionalFieldOf("vow")).copyOnDeath().build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Optional<FinalVow.Request>>> VOW_REQUEST = REGISTRY.register(
            "vow_request", () -> AttachmentType.<Optional<FinalVow.Request>>builder(Optional::empty).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Optional<HivePact.Pact>>> HIVE_PACT = REGISTRY.register(
            "hive_pact", () -> AttachmentType.<Optional<HivePact.Pact>>builder(Optional::empty).serialize(HivePact.Pact.CODEC.optionalFieldOf("pact")).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Map<String, Long>>> HIVE_CLAIMS = REGISTRY.register(
            "hive_claims", () -> AttachmentType.<Map<String, Long>>builder(Map::of).serialize(Codec.unboundedMap(Codec.STRING, Codec.LONG).fieldOf("claims")).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Optional<LandSurvey.Reading>>> LAND_READING = REGISTRY.register(
            "land_reading", () -> AttachmentType.<Optional<LandSurvey.Reading>>builder(Optional::empty).serialize(LandSurvey.Reading.CODEC.optionalFieldOf("reading")).copyOnDeath().build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Map<String, Long>>> LAND_SLOTS = REGISTRY.register(
            "land_slots", () -> AttachmentType.<Map<String, Long>>builder(Map::of).serialize(Codec.unboundedMap(Codec.STRING, Codec.LONG).fieldOf("slots")).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<MonthlyStudy.Book>> MONTHLY_STUDY = REGISTRY.register(
            "monthly_study", () -> AttachmentType.builder(() -> new MonthlyStudy.Book(0, 0, 0, "", 0, -1, 0, 0)).serialize(MonthlyStudy.Book.CODEC).copyOnDeath().build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<MonthlyStudy.Quote>> STUDY_QUOTE = REGISTRY.register(
            "study_quote", () -> AttachmentType.builder(() -> new MonthlyStudy.Quote(null, null, 0, -1)).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Optional<PollenTrail.Trail>>> POLLEN_TRAIL = REGISTRY.register(
            "pollen_trail", () -> AttachmentType.<Optional<PollenTrail.Trail>>builder(Optional::empty).serialize(PollenTrail.Trail.CODEC.optionalFieldOf("trail")).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<PracticeNotes.History>> PRACTICE_HISTORY = REGISTRY.register(
            "practice_history", () -> AttachmentType.builder(() -> new PracticeNotes.History(Optional.empty(), Optional.empty())).serialize(PracticeNotes.History.CODEC).copyOnDeath().build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Optional<PracticeNotes.Draft>>> PRACTICE_DRAFT = REGISTRY.register(
            "practice_draft", () -> AttachmentType.<Optional<PracticeNotes.Draft>>builder(Optional::empty).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Optional<GlobalPos>>> TRIAL_SITE = REGISTRY.register(
            "trial_site", () -> AttachmentType.<Optional<GlobalPos>>builder(Optional::empty).serialize(GlobalPos.CODEC.optionalFieldOf("site")).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Optional<GlobalPos>>> TRIAL_RELIEF = REGISTRY.register(
            "trial_relief", () -> AttachmentType.<Optional<GlobalPos>>builder(Optional::empty).serialize(GlobalPos.CODEC.optionalFieldOf("ward")).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Boolean>> TRIAL_PASSED = REGISTRY.register(
            "trial_passed", () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL.fieldOf("passed")).copyOnDeath().build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<WatchMeals.Ledger>> WATCH_MEALS = REGISTRY.register(
            "watch_meals", () -> AttachmentType.builder(() -> new WatchMeals.Ledger(0, 0, 0, 0, 0, 0)).serialize(WatchMeals.Ledger.CODEC).copyOnDeath().build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Map<BlockPos, WatchRelay.Offer>>> WATCH_OFFERS = REGISTRY.register(
            "watch_offers", () -> AttachmentType.<Map<BlockPos, WatchRelay.Offer>>builder(() -> new HashMap<>()).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Optional<WatchRelay.Link>>> WATCH_LINK = REGISTRY.register(
            "watch_link", () -> AttachmentType.<Optional<WatchRelay.Link>>builder(Optional::empty).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Optional<BladeArray.Foot>>> BLADE_FOOT = REGISTRY.register(
            "blade_foot", () -> AttachmentType.<Optional<BladeArray.Foot>>builder(Optional::empty).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Map<String, BladeArray.Gate>>> BLADE_ENTRIES = REGISTRY.register(
            "blade_entries", () -> AttachmentType.<Map<String, BladeArray.Gate>>builder(Map::of).serialize(Codec.unboundedMap(Codec.STRING, BladeArray.Gate.CODEC).fieldOf("entries")).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Optional<BladeArray.Plan>>> BLADE_PLAN = REGISTRY.register(
            "blade_plan", () -> AttachmentType.<Optional<BladeArray.Plan>>builder(Optional::empty).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Map<UUID, Integer>>> BLADE_RETURNS = REGISTRY.register(
            "blade_returns", () -> AttachmentType.<Map<UUID, Integer>>builder(Map::of).serialize(BladeArray.RETURN_CODEC).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Optional<MindPagoda.Ward>>> PAGODA_WARD = REGISTRY.register(
            "pagoda_ward", () -> AttachmentType.<Optional<MindPagoda.Ward>>builder(Optional::empty).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<UUID>> SATCHEL_TRIP = REGISTRY.register(
            "satchel_trip", () -> AttachmentType.builder(UUID::randomUUID).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Optional<SilenceBanner.Stitch>>> BANNER_STITCH = REGISTRY.register(
            "banner_stitch", () -> AttachmentType.<Optional<SilenceBanner.Stitch>>builder(Optional::empty).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<SilenceBanner.Field>> BANNER_UNTIL = REGISTRY.register(
            "banner_until", () -> AttachmentType.builder(() -> new SilenceBanner.Field(0, false)).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Optional<BankTrace.Mark>>> BANK_TRACE = REGISTRY.register(
            "bank_trace", () -> AttachmentType.<Optional<BankTrace.Mark>>builder(Optional::empty).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Optional<Ward.Pending>>> WARD = REGISTRY.register(
            "ward", () -> AttachmentType.<Optional<Ward.Pending>>builder(Optional::empty).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Long>> FAUNA_LAST = REGISTRY.register(
            "fauna_last", () -> AttachmentType.builder(() -> -1L).serialize(Codec.LONG.fieldOf("season")).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Map<Identifier, Long>>> FAUNA_TAKEN = REGISTRY.register(
            "fauna_taken", () -> AttachmentType.<Map<Identifier, Long>>builder(Map::of).serialize(Codec.unboundedMap(Identifier.CODEC, Codec.LONG).fieldOf("groups")).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Boolean>> FAUNA_CARE_CLOSED = REGISTRY.register(
            "fauna_care_closed", () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL.fieldOf("closed")).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Map<Identifier, Long>>> FAUNA_HUNTED = REGISTRY.register(
            "fauna_hunted", () -> AttachmentType.<Map<Identifier, Long>>builder(Map::of).serialize(Codec.unboundedMap(Identifier.CODEC, Codec.LONG).fieldOf("groups")).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Long>> STAG_RITE_SEASON = REGISTRY.register(
            "stag_rite_season", () -> AttachmentType.builder(() -> -1L).serialize(Codec.LONG.fieldOf("season")).copyOnDeath().build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Map<String, Long>>> FIRE_SOURCES = REGISTRY.register(
            "fire_sources", () -> AttachmentType.<Map<String, Long>>builder(Map::of).serialize(Codec.unboundedMap(Codec.STRING, Codec.LONG).fieldOf("until")).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<FlameGift.Memory>> FLAME_MEMORY = REGISTRY.register(
            "flame_memory", () -> AttachmentType.builder(() -> new FlameGift.Memory(List.of(), List.of(), Optional.empty(), 0))
                    .serialize(FlameGift.Memory.CODEC).copyOnDeath()
                    // Only the summoned flame is public. Keep recognition history server-side.
                    .sync(ByteBufCodecs.optional(Identifier.STREAM_CODEC)
                            .map(id -> new FlameGift.Memory(List.of(), List.of(), id, 0), FlameGift.Memory::active)).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Integer>> FLAME_MEND_TICKS = REGISTRY.register(
            "flame_mend_ticks", () -> AttachmentType.builder(() -> 0).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Map<String, StormWindow>>> NATURE_WINDOWS = REGISTRY.register(
            "nature_windows", () -> AttachmentType.<Map<String, StormWindow>>builder(Map::of).serialize(Codec.unboundedMap(Codec.STRING, StormWindow.CODEC).fieldOf("windows")).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Map<String, Long>>> NATURE_RITES = REGISTRY.register(
            "nature_rites", () -> AttachmentType.<Map<String, Long>>builder(Map::of).serialize(Codec.unboundedMap(Codec.STRING, Codec.LONG).fieldOf("seasons")).copyOnDeath().build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Map<String, Long>>> NATURE_TAKEN = REGISTRY.register(
            "nature_taken", () -> AttachmentType.<Map<String, Long>>builder(Map::of).serialize(Codec.unboundedMap(Codec.STRING, Codec.LONG).fieldOf("seasons")).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Optional<TravelFinds.Trail>>> TRAVEL_TRAIL = REGISTRY.register(
            "travel_trail", () -> AttachmentType.<Optional<TravelFinds.Trail>>builder(Optional::empty).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Optional<TravelFinds.Work>>> TRAVEL_WORK = REGISTRY.register(
            "travel_work", () -> AttachmentType.<Optional<TravelFinds.Work>>builder(Optional::empty).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Map<String, Long>>> TRAVEL_CLAIM = REGISTRY.register(
            "travel_claim", () -> AttachmentType.<Map<String, Long>>builder(Map::of).serialize(Codec.unboundedMap(Codec.STRING, Codec.LONG).fieldOf("claims")).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Optional<TravelFinds.Prep>>> TRAVEL_PREP = REGISTRY.register(
            "travel_prep", () -> AttachmentType.<Optional<TravelFinds.Prep>>builder(Optional::empty).build());
}
