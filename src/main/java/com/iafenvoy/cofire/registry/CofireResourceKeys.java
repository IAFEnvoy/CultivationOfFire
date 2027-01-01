package com.iafenvoy.cofire.registry;

import com.iafenvoy.cofire.CultivationOfFire;
import com.iafenvoy.cofire.crafting.*;
import com.iafenvoy.cofire.forge.BalancePlan;
import com.iafenvoy.cofire.forge.ForgePlan;
import com.iafenvoy.cofire.forge.OpticPlan;
import com.iafenvoy.cofire.item.Coldwork;
import com.iafenvoy.cofire.voyage.VoyageRule;
import com.iafenvoy.cofire.world.FaunaGathering;
import com.iafenvoy.cofire.world.Flame;
import com.iafenvoy.mxt.data.aura.Aura;
import com.iafenvoy.mxt.registry.MxtResourceKeys;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;

public final class CofireResourceKeys {
    private CofireResourceKeys() {
    }

    public static final ResourceKey<Registry<ForgePlan>> FORGE_PLAN = create("forge_plan");
    public static final ResourceKey<Registry<ScriptPattern>> SCRIPT_PATTERN = create("script_pattern");
    public static final ResourceKey<Registry<PaperStock>> PAPER_STOCK = create("paper_stock");
    public static final ResourceKey<Registry<TravelPattern>> TRAVEL_PATTERN = create("travel_pattern");
    public static final ResourceKey<Registry<Formula>> FORMULA = create("formula");
    public static final ResourceKey<Registry<Flame>> FLAME = create("flame");
    public static final ResourceKey<Registry<OpticPlan>> OPTIC_PLAN = create("optic_plan");
    public static final ResourceKey<Registry<BalancePlan>> BALANCE_PLAN = create("balance_plan");
    public static final ResourceKey<Registry<CraftTools.Rule>> CRAFT_TOOL = create("craft_tool");
    public static final ResourceKey<Registry<Coldwork.Plan>> COLDWORK_PLAN = create("coldwork_plan");
    public static final ResourceKey<Registry<VoyageRule>> MOORING = create("mooring");
    public static final ResourceKey<Registry<VoyageRule>> ROUTE_MARKER = create("route_marker");
    public static final ResourceKey<Registry<FaunaGathering>> FAUNA = create("fauna");

    public static final ResourceKey<Aura> HEARTH = ResourceKey.create(MxtResourceKeys.AURA, Identifier.parse("cofire:hearth"));

    private static <T> ResourceKey<Registry<T>> create(String path) {
        return ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(CultivationOfFire.MOD_ID, path));
    }
}
