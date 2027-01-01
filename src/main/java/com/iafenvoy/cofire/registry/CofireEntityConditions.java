package com.iafenvoy.cofire.registry;

import com.iafenvoy.cofire.CultivationOfFire;
import com.iafenvoy.cofire.alchemy.AlchemyMedicines;
import com.iafenvoy.cofire.cultivation.*;
import com.iafenvoy.cofire.registry.tag.CofireCultivationTags;
import com.iafenvoy.mxt.registry.MxtAttachments;
import com.iafenvoy.saturn.data.condition.EntityCondition;
import com.iafenvoy.saturn.data.condition.SimpleConditions;
import com.iafenvoy.saturn.registry.SaturnRegistries;
import com.mojang.serialization.MapCodec;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class CofireEntityConditions {
    private CofireEntityConditions() {
    }

    public static final DeferredRegister<MapCodec<? extends EntityCondition>> REGISTRY = DeferredRegister.create(SaturnRegistries.ENTITY_CONDITION_TYPE, CultivationOfFire.MOD_ID);

    static {
        // MXT converts every eligible chain, including during a method with zero absorption.
        REGISTRY.register("hearth_method", () -> SimpleConditions.createEntity(ctx ->
                ctx.entity().getExistingData(MxtAttachments.CULTIVATION)
                        .map(spirit -> !spirit.cultivating() || spirit.cultivation().filter(m -> m.is(CofireCultivationTags.HEARTH_METHODS)).isPresent())
                        .orElse(true)));
        REGISTRY.register("using_free_flight", () -> SimpleConditions.createEntity(ctx ->
                ctx.entity() instanceof Player p
                        && RealmAccess.flying(p)));
    }

    public static final DeferredHolder<MapCodec<? extends EntityCondition>, MapCodec<AlchemyMedicines.CanWarm>> CAN_WARM = REGISTRY.register("can_warm", () -> AlchemyMedicines.CanWarm.CODEC);
    public static final DeferredHolder<MapCodec<? extends EntityCondition>, MapCodec<AlchemyMedicines.CourseGate>> CAN_DOSE_COURSE = REGISTRY.register("can_dose_course", () -> AlchemyMedicines.CourseGate.CODEC);
    public static final DeferredHolder<MapCodec<? extends EntityCondition>, MapCodec<AlchemyMedicines.ResourceRoom>> RESOURCE_ROOM = REGISTRY.register("resource_room", () -> AlchemyMedicines.ResourceRoom.CODEC);
    public static final DeferredHolder<MapCodec<? extends EntityCondition>, MapCodec<ReadyToAdvance>> READY_TO_ADVANCE = REGISTRY.register("ready_to_advance", () -> ReadyToAdvance.CODEC);
    public static final DeferredHolder<MapCodec<? extends EntityCondition>, MapCodec<ThunderArt.Ready>> THUNDER_READY = REGISTRY.register("thunder_ready", () -> ThunderArt.Ready.CODEC);
    public static final DeferredHolder<MapCodec<? extends EntityCondition>, MapCodec<TorchArt.Target>> TORCH_TARGET = REGISTRY.register("torch_target", () -> TorchArt.Target.CODEC);
    public static final DeferredHolder<MapCodec<? extends EntityCondition>, MapCodec<WorkshopArt.Ready>> WORKSHOP_READY = REGISTRY.register("workshop_ready", () -> WorkshopArt.Ready.CODEC);
}
