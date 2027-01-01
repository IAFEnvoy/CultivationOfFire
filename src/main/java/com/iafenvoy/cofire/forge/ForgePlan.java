package com.iafenvoy.cofire.forge;

import com.iafenvoy.cofire.registry.CofireDataComponents;
import com.iafenvoy.mxt.data.quality.ItemQuality;
import com.iafenvoy.saturn.data.cost.Cost;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public record ForgePlan(int min, int max, int step, boolean practice, List<Holder<Item>> products,
                        List<Holder<ItemQuality>> grades, int capacity, List<Cost> costs,
                        int bladeSeconds, int vesselSeconds, int durabilityBonus, int stabilityTicks) {
    public ForgePlan(int min, int max, int step, boolean practice, List<Holder<Item>> products, List<Holder<ItemQuality>> grades, int capacity, List<Cost> costs, int bladeSeconds, int vesselSeconds, int durabilityBonus) {
        this(min, max, step, practice, products, grades, capacity, costs, bladeSeconds, vesselSeconds, durabilityBonus, 0);
    }

    public ForgePlan(int min, int max, int step, boolean practice, List<Holder<Item>> products, List<Holder<ItemQuality>> grades, int capacity, List<Cost> costs) {
        this(min, max, step, practice, products, grades, capacity, costs, 110, 100, 0);
    }

    public ForgePlan(int min, int max, int step, boolean practice, List<Holder<Item>> products, List<Holder<ItemQuality>> grades, int capacity) {
        this(min, max, step, practice, products, grades, capacity, List.of());
    }

    public ForgePlan(int min, int max, int step, boolean practice, List<Holder<Item>> products, List<Holder<ItemQuality>> grades) {
        this(min, max, step, practice, products, grades, 6);
    }

    public static final Codec<ForgePlan> CODEC = RecordCodecBuilder.<ForgePlan>create(i -> i.group(
            Codec.intRange(60, 800).fieldOf("plastic_min").forGetter(ForgePlan::min),
            Codec.intRange(60, 800).fieldOf("plastic_max").forGetter(ForgePlan::max),
            Codec.intRange(1, 300).fieldOf("heat_step").forGetter(ForgePlan::step),
            Codec.BOOL.optionalFieldOf("practice", false).forGetter(ForgePlan::practice),
            BuiltInRegistries.ITEM.holderByNameCodec().listOf().fieldOf("products").forGetter(ForgePlan::products),
            ItemQuality.CODEC.listOf().fieldOf("grades").forGetter(ForgePlan::grades),
            Codec.intRange(1, 120).optionalFieldOf("thermal_capacity", 6).forGetter(ForgePlan::capacity),
            Cost.LIST_CODEC.optionalFieldOf("delivery_costs", List.of()).forGetter(ForgePlan::costs),
            Codec.intRange(1, 3600).optionalFieldOf("blade_seconds", 110).forGetter(ForgePlan::bladeSeconds),
            Codec.intRange(1, 3600).optionalFieldOf("vessel_seconds", 100).forGetter(ForgePlan::vesselSeconds),
            Codec.intRange(0, 100).optionalFieldOf("perfect_durability_percent", 0).forGetter(ForgePlan::durabilityBonus),
            Codec.intRange(0, 40).optionalFieldOf("perfect_stability_ticks", 0).forGetter(ForgePlan::stabilityTicks)
    ).apply(i, ForgePlan::new)).validate(p -> {
        if (p.products.size() != 5 || (p.grades.size() != 3 && p.grades.size() != 4) || p.min > p.max)
            return DataResult.error(() -> "Expected five products, three or four qualities and an ordered heat range");
        for (int n = 1; n <= 24; n++) {
            int temp = Math.min(800, 20 + n * p.step);
            if (temp >= p.min && temp <= p.max) return DataResult.success(p);
        }
        return DataResult.error(() -> "Plastic range unreachable by heating");
    });

    public ForgePlan {
        products = List.copyOf(products);
        grades = List.copyOf(grades);
        costs = List.copyOf(costs);
    }

    public ItemStack make(Forge state) {
        return this.make(state, 0);
    }

    ItemStack make(Forge state, int repairs) {
        if (this.practice) return ItemStack.EMPTY;
        int index = switch (state.inspect()) {
            case SWORD -> 0;
            case KNIFE -> 1;
            case POT -> 2;
            case PAN -> 3;
            case SCRAP -> 4;
            case WORK -> throw new IllegalArgumentException("Unfinished");
        };
        ItemStack result = this.products.get(index).value().getDefaultInstance();
        if (index != 4) {
            boolean flawed = state.cracks() > 0 || index == 3;
            int score = 100 - 8 * repairs - 15 * state.cracks() - (index == 3 ? 10 : 0);
            boolean perfect = ForgeQuality.apply(result, this.grades, score, this.durabilityBonus);
            if (perfect && index == 2 && this.stabilityTicks > 0 && !result.isDamageableItem())
                result.set(CofireDataComponents.STABILITY.get(), this.stabilityTicks);
            if (flawed && result.isDamageableItem()) result.setDamageValue(result.getMaxDamage() / 2);
        }
        return result;
    }
}
