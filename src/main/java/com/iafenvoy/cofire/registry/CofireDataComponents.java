package com.iafenvoy.cofire.registry;

import com.iafenvoy.cofire.CultivationOfFire;
import com.iafenvoy.cofire.crafting.CraftJournal;
import com.iafenvoy.cofire.crafting.FlowTrial;
import com.iafenvoy.cofire.crafting.HeatReading;
import com.iafenvoy.cofire.crafting.InkState;
import com.iafenvoy.cofire.forge.BalancePlan;
import com.iafenvoy.cofire.forge.Forge;
import com.iafenvoy.cofire.item.Coldwork;
import com.iafenvoy.cofire.item.SoundingPole.Rig;
import com.mojang.serialization.Codec;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.UUID;

public final class CofireDataComponents {
    public static final DeferredRegister.DataComponents REGISTRY = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, CultivationOfFire.MOD_ID);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> TEMPER = REGISTRY.registerComponentType("temper", b -> b.persistent(Codec.intRange(1, 3)));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Identifier>> FLAME = REGISTRY.registerComponentType("flame", b -> b.persistent(Identifier.CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> REPAIRS = REGISTRY.registerComponentType("repairs", b -> b.persistent(Codec.intRange(0, 2)));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Forge>> REJECTED = REGISTRY.registerComponentType("failed_load", b -> b.persistent(Forge.CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> STABILITY = REGISTRY.registerComponentType("stability_ticks", b -> b.persistent(Codec.intRange(1, 40)));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> BEVEL = REGISTRY.registerComponentType("bevel", b -> b.persistent(Codec.intRange(1, 3)));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Identifier>> EDGE = REGISTRY.registerComponentType("pressed_edge", b -> b.persistent(Identifier.CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Identifier>> PLAN = REGISTRY.registerComponentType("plan", b -> b.persistent(Identifier.CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> PREP_TICKS = REGISTRY.registerComponentType("prep_ticks", b -> b.persistent(Codec.intRange(0, 21600)));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> SHAPING_TICKS = REGISTRY.registerComponentType("shaping_ticks", b -> b.persistent(Codec.intRange(0, 36000)));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Forge>> STATE = REGISTRY.registerComponentType("billet", b -> b.persistent(Forge.CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> EXPIRY = REGISTRY.registerComponentType("expiry", b -> b.persistent(Codec.LONG));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> PRESERVED = REGISTRY.registerComponentType("preserved", b -> b.persistent(Codec.BOOL));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<FlowTrial>> TRIAL = REGISTRY.registerComponentType("flow_trial", b -> b.persistent(FlowTrial.CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> SMOKE_INK = REGISTRY.registerComponentType("smoke_ink", b -> b.persistent(Codec.BOOL));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> BRUSH_PAID = REGISTRY.registerComponentType("brush_paid", b -> b.persistent(Codec.BOOL));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> INK = REGISTRY.registerComponentType("ink", b -> b.persistent(Codec.string(0, 32)));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<List<HeatReading>>> HEAT_TRACE =
            REGISTRY.registerComponentType("heat_trace", b -> b.persistent(HeatReading.HISTORY));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Identifier>> FORMULA = REGISTRY.registerComponentType("formula", b -> b.persistent(Identifier.CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> GRADE =
            REGISTRY.registerComponentType("brew_grade", b -> b.persistent(Codec.intRange(0, 3)));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Identifier>> QUERY = REGISTRY.registerComponentType("formula_query", b -> b.persistent(Identifier.CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> QUERY_PAGE = REGISTRY.registerComponentType("formula_query_page", b -> b.persistent(Codec.intRange(0, Integer.MAX_VALUE)));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> PAGE = REGISTRY.registerComponentType("formula_page", b -> b.persistent(Codec.intRange(0, Integer.MAX_VALUE)));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> BREW = REGISTRY.registerComponentType("brew", b -> b.persistent(Codec.intRange(0, 7)));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> WATER_UNTIL = REGISTRY.registerComponentType("water_until", b -> b.persistent(Codec.LONG));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<InkState>> INK_STATE = REGISTRY.registerComponentType("ink_state", b -> b.persistent(InkState.CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> DILUTION = REGISTRY.registerComponentType("ink_dilution", b -> b.persistent(Codec.intRange(-1, 1)));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Identifier>> BINDER = REGISTRY.registerComponentType("binder", b -> b.persistent(Identifier.CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> EMBER_UNTIL = REGISTRY.registerComponentType("ember_until", b -> b.persistent(Codec.LONG));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> COOLING = REGISTRY.registerComponentType("cooling", b -> b.persistent(Codec.LONG));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Rig>> RIG = REGISTRY.registerComponentType("pole_rig", b -> b.persistent(Rig.CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<BalancePlan>> PROFILE = REGISTRY.registerComponentType("balance_snapshot", b -> b.persistent(BalancePlan.CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Identifier>> DESIGN = REGISTRY.registerComponentType("balance_plan", b -> b.persistent(Identifier.CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<List<Integer>>> SURFACE = REGISTRY.registerComponentType("surface",
            b -> b.persistent(Codec.intRange(1, 9).listOf(3, 3)));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CraftJournal.Entry>> LESSON = REGISTRY.registerComponentType("lesson", b -> b.persistent(CraftJournal.Entry.CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<UUID>> BATCH = REGISTRY.registerComponentType("batch", b -> b.persistent(UUIDUtil.CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> EXPERIENCE = REGISTRY.registerComponentType("practice", b -> b.persistent(Codec.intRange(0, 10000)));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Coldwork.Plan>> COLDWORK_PLAN = REGISTRY.registerComponentType("coldwork_plan", b -> b.persistent(Coldwork.Plan.CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Coldwork.Work>> COLDWORK = REGISTRY.registerComponentType("coldwork", b -> b.persistent(Coldwork.Work.CODEC));
}
