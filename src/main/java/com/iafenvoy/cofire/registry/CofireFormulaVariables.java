package com.iafenvoy.cofire.registry;

import com.iafenvoy.cofire.CultivationOfFire;
import com.iafenvoy.cofire.cultivation.WatchMeals;
import com.iafenvoy.saturn.registry.SaturnRegistries;
import com.iafenvoy.saturn.util.formula.FormulaContext;
import com.iafenvoy.saturn.util.formula.FormulaVariable;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Set;

public final class CofireFormulaVariables {
    private CofireFormulaVariables() {
    }

    public static final DeferredRegister<FormulaVariable> REGISTRY = DeferredRegister.create(SaturnRegistries.FORMULA_VARIABLE, CultivationOfFire.MOD_ID);
    public static final DeferredHolder<FormulaVariable, FormulaVariable> RESERVED_QI = REGISTRY.register("reserved_qi", () -> new FormulaVariable() {
        @Override
        public Set<String> names() {
            return Set.of("cofire_reserved_qi");
        }

        @Override
        public double value(String key, String suffix, FormulaContext ctx) {
            Entity entity = ctx.caster() != null ? ctx.caster() : ctx.player();
            return entity instanceof ServerPlayer p ? WatchMeals.ledger(p).locked() : 0;
        }
    });
}
