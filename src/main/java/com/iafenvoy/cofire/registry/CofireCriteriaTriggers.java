package com.iafenvoy.cofire.registry;

import com.iafenvoy.cofire.CultivationOfFire;
import com.iafenvoy.saturn.advancement.IdentifierCriterionTrigger;
import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class CofireCriteriaTriggers {
    private CofireCriteriaTriggers() {
    }

    public static final DeferredRegister<CriterionTrigger<?>> REGISTRY = DeferredRegister.create(BuiltInRegistries.TRIGGER_TYPES, CultivationOfFire.MOD_ID);
    public static final DeferredHolder<CriterionTrigger<?>, IdentifierCriterionTrigger> MEDITATE = REGISTRY.register("meditate", IdentifierCriterionTrigger::new);
    public static final DeferredHolder<CriterionTrigger<?>, IdentifierCriterionTrigger> CAPTURE = REGISTRY.register("capture_flame", IdentifierCriterionTrigger::new);
}
