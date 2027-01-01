package com.iafenvoy.cofire.crafting;

import com.iafenvoy.cofire.registry.CofireDataComponents;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.mxt.data.alchemy.SpiritHerb;
import com.iafenvoy.mxt.runtime.alchemy.SpiritHerbService;
import com.iafenvoy.saturn.util.formula.FormulaContext;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/**
 * Read-only potency checks shared by catalog, sampling and actual ingredient insertion.
 */
public final class HerbAssessment {
    private HerbAssessment() {
    }

    private static boolean usable(SpiritHerbService.HerbPotency p) {
        return p.placeable() && p.age() >= p.herb().value().growth().map(SpiritHerb.Growth::matureAge).orElse(1);
    }

    public record Main(boolean accepted, boolean fresh, Component message) {
    }

    public record Auxiliary(boolean accepted, boolean clash, boolean upgrade, Component message) {
    }

    public static Main main(Player player, Formula formula, ItemStack herb) {
        boolean soaked = herb.is(CofireItems.SPRIG.get());
        if (soaked && herb.getOrDefault(CofireDataComponents.EXPIRY.get(), 0L) <= player.level().getGameTime())
            return new Main(false, false, Component.translatable("cofire.assay.soak"));
        Optional<SpiritHerbService.HerbPotency> plant = SpiritHerbService.potency(player.registryAccess(), herb,
                SpiritHerbService.EffectChannel.MAIN, FormulaContext.of(player));
        if (plant.isEmpty()) return new Main(true, soaked, Component.translatable(soaked ?
                "cofire.assay.fresh" : "cofire.assay.normal"));
        SpiritHerbService.HerbPotency potency = plant.get();
        double strength = potency.properties().getOrDefault(formula.nature(), 0d);
        if (!usable(potency) || !(strength > 0 && strength >= formula.power().mainMinimum()))
            return new Main(false, false, Component.translatable("cofire.assay.weak",
                    potency.age(), strength, formula.power().mainMinimum()));
        boolean fresh = strength >= formula.power().bonus();
        return new Main(true, fresh, Component.translatable(fresh ? "cofire.assay.fresh" : "cofire.assay.normal"));
    }

    public static Auxiliary auxiliary(Player player, Formula formula, ItemStack herb, int grade) {
        Optional<SpiritHerbService.HerbPotency> sample = SpiritHerbService.potency(player.registryAccess(), herb,
                SpiritHerbService.EffectChannel.AUXILIARY, FormulaContext.of(player));
        if (sample.isEmpty()) return new Auxiliary(true, false, false, Component.translatable("cofire.assay.ordinary"));
        SpiritHerbService.HerbPotency potency = sample.get();
        if (!usable(potency)) return new Auxiliary(false, false, false,
                Component.translatable("cofire.assay.immature", potency.age()));
        Formula.Balance balance = formula.balance(potency);
        boolean upgrade = balance.bonus() && grade == 1;
        MutableComponent outcome = Component.translatable(balance.clash() ? "cofire.assay.clash" :
                upgrade ? "cofire.assay.upgrade" : "cofire.assay.steady");
        return new Auxiliary(true, balance.clash(), upgrade, Component.translatable("cofire.assay.balance",
                potency.age(), balance.aligned(), balance.opposed(), outcome, formula.power().bonus(), formula.power().clash()));
    }
}
