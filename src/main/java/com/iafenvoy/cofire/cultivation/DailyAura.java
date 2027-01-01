package com.iafenvoy.cofire.cultivation;

import com.iafenvoy.cofire.registry.CofireResourceKeys;
import com.iafenvoy.mxt.data.aura.Aura;
import com.iafenvoy.mxt.registry.MxtResourceKeys;
import com.iafenvoy.saturn.attachment.ResourceHolderAttachment;
import com.iafenvoy.saturn.data.resource.Resource;
import com.iafenvoy.saturn.registry.SaturnAttachments;
import com.iafenvoy.saturn.runtime.resource.ResourceService;
import com.iafenvoy.saturn.runtime.resource.ResourceTransactions;
import com.iafenvoy.saturn.runtime.resulting.Result;
import com.iafenvoy.saturn.util.formula.FormulaContext;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.player.Player;

import java.util.Map;
import java.util.Optional;

public final class DailyAura {
    private DailyAura() {
    }

    public static Optional<Holder.Reference<Aura>> find(Player player) {
        return player.registryAccess().lookupOrThrow(MxtResourceKeys.AURA).get(CofireResourceKeys.HEARTH);
    }

    static Holder.Reference<Aura> require(Player player) {
        return player.registryAccess().lookupOrThrow(MxtResourceKeys.AURA).getOrThrow(CofireResourceKeys.HEARTH);
    }

    public static boolean pay(Player player, double amount) {
        return pay(player, amount, false);
    }

    public static void refund(Player player, double amount) {
        Holder<Resource> resource = require(player).value().resource();
        ResourceService.change(player.getData(SaturnAttachments.RESOURCE_HOLDER), resource, amount,
                FormulaContext.of(player).withResource(resource));
    }

    public static boolean pay(Player p, double qi, boolean simulate) {
        if (p.level().isClientSide()) return false;
        ResourceHolderAttachment pool = p.getData(SaturnAttachments.RESOURCE_HOLDER);
        Holder<Resource> resource = require(p).value().resource();
        ResourceTransactions.Evaluation bill = ResourceTransactions.Evaluation.of(Map.of(resource, qi));
        return !(ResourceTransactions.tryConsume(pool, bill, FormulaContext.of(p), simulate) instanceof Result.FailureResult<?>);
    }
}
