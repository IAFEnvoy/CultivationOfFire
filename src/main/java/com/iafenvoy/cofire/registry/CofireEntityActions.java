package com.iafenvoy.cofire.registry;

import com.iafenvoy.cofire.CultivationOfFire;
import com.iafenvoy.cofire.alchemy.AlchemyMedicines;
import com.iafenvoy.cofire.cultivation.ThunderArt;
import com.iafenvoy.cofire.cultivation.TorchArt;
import com.iafenvoy.cofire.cultivation.WorkshopArt;
import com.iafenvoy.cofire.world.NatureGathering;
import com.iafenvoy.saturn.data.action.EntityAction;
import com.iafenvoy.saturn.registry.SaturnRegistries;
import com.mojang.serialization.MapCodec;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class CofireEntityActions {
    private CofireEntityActions() {
    }

    public static final DeferredRegister<MapCodec<? extends EntityAction>> REGISTRY = DeferredRegister.create(SaturnRegistries.ENTITY_ACTION_TYPE, CultivationOfFire.MOD_ID);
    public static final DeferredHolder<MapCodec<? extends EntityAction>, MapCodec<AlchemyMedicines.Treatment>> DOSE_COURSE = REGISTRY.register("dose_course", () -> AlchemyMedicines.Treatment.CODEC);
    public static final DeferredHolder<MapCodec<? extends EntityAction>, MapCodec<AlchemyMedicines.Warm>> WARM = REGISTRY.register("warm", () -> AlchemyMedicines.Warm.CODEC);
    public static final DeferredHolder<MapCodec<? extends EntityAction>, MapCodec<AlchemyMedicines.Ration>> RATION = REGISTRY.register("ration", () -> AlchemyMedicines.Ration.CODEC);
    public static final DeferredHolder<MapCodec<? extends EntityAction>, MapCodec<ThunderArt.Cast>> THUNDER_ART = REGISTRY.register("thunder_art", () -> ThunderArt.Cast.CODEC);
    public static final DeferredHolder<MapCodec<? extends EntityAction>, MapCodec<TorchArt.Cast>> TORCH = REGISTRY.register("torch", () -> TorchArt.Cast.CODEC);
    public static final DeferredHolder<MapCodec<? extends EntityAction>, MapCodec<WorkshopArt.Cast>> WORKSHOP_ART = REGISTRY.register("workshop_art", () -> WorkshopArt.Cast.CODEC);
    public static final DeferredHolder<MapCodec<? extends EntityAction>, MapCodec<NatureGathering.NineComplete>> NINE_COMPLETE = REGISTRY.register("nine_complete", () -> NatureGathering.NineComplete.CODEC);
    public static final DeferredHolder<MapCodec<? extends EntityAction>, MapCodec<NatureGathering.TrialEcho>> TRIAL_ECHO = REGISTRY.register("trial_echo", () -> NatureGathering.TrialEcho.CODEC);
}
