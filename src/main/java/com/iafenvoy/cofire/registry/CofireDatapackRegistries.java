package com.iafenvoy.cofire.registry;

import com.iafenvoy.cofire.crafting.*;
import com.iafenvoy.cofire.forge.BalancePlan;
import com.iafenvoy.cofire.forge.ForgePlan;
import com.iafenvoy.cofire.forge.OpticPlan;
import com.iafenvoy.cofire.item.Coldwork;
import com.iafenvoy.cofire.voyage.VoyageRule;
import com.iafenvoy.cofire.world.FaunaGathering;
import com.iafenvoy.cofire.world.Flame;
import net.neoforged.neoforge.registries.DataPackRegistryEvent.NewRegistry;

public final class CofireDatapackRegistries {
    private CofireDatapackRegistries() {
    }

    public static void newDatapackRegistries(NewRegistry event) {
        event.dataPackRegistry(CofireResourceKeys.FORGE_PLAN, ForgePlan.CODEC);
        event.dataPackRegistry(CofireResourceKeys.SCRIPT_PATTERN, ScriptPattern.CODEC);
        event.dataPackRegistry(CofireResourceKeys.PAPER_STOCK, PaperStock.CODEC);
        event.dataPackRegistry(CofireResourceKeys.TRAVEL_PATTERN, TravelPattern.CODEC);
        event.dataPackRegistry(CofireResourceKeys.FORMULA, Formula.CODEC);
        event.dataPackRegistry(CofireResourceKeys.FLAME, Flame.CODEC, Flame.CODEC);
        event.dataPackRegistry(CofireResourceKeys.OPTIC_PLAN, OpticPlan.CODEC);
        event.dataPackRegistry(CofireResourceKeys.BALANCE_PLAN, BalancePlan.CODEC);
        event.dataPackRegistry(CofireResourceKeys.CRAFT_TOOL, CraftTools.Rule.CODEC);
        event.dataPackRegistry(CofireResourceKeys.COLDWORK_PLAN, Coldwork.Plan.CODEC);
        event.dataPackRegistry(CofireResourceKeys.MOORING, VoyageRule.CODEC);
        event.dataPackRegistry(CofireResourceKeys.ROUTE_MARKER, VoyageRule.CODEC);
        event.dataPackRegistry(CofireResourceKeys.FAUNA, FaunaGathering.CODEC, FaunaGathering.CODEC);
    }
}
