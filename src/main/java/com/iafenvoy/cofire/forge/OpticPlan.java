package com.iafenvoy.cofire.forge;

import com.iafenvoy.saturn.data.cost.Cost;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;

import java.util.List;

public record OpticPlan(List<Integer> blank, List<Integer> target, List<Cost> costs, Holder<Item> product,
                        Holder<Item> waste) {
    private static final Codec<List<Integer>> HEIGHTS = Codec.intRange(1, 9).listOf(3, 3);
    public static final Codec<OpticPlan> CODEC = RecordCodecBuilder.<OpticPlan>create(i -> i.group(
            HEIGHTS.fieldOf("blank").forGetter(OpticPlan::blank),
            HEIGHTS.fieldOf("target").forGetter(OpticPlan::target),
            Cost.LIST_CODEC.fieldOf("costs").forGetter(OpticPlan::costs),
            BuiltInRegistries.ITEM.holderByNameCodec().fieldOf("product").forGetter(OpticPlan::product),
            BuiltInRegistries.ITEM.holderByNameCodec().fieldOf("waste").forGetter(OpticPlan::waste)
    ).apply(i, OpticPlan::new)).validate(plan -> {
        for (int n = 0; n < 3; n++)
            if (plan.blank.get(n) < plan.target.get(n)) return DataResult.error(() -> "Unreachable optical surface");
        if (plan.blank.equals(plan.target)) return DataResult.error(() -> "Already polished");
        return DataResult.success(plan);
    });

    public OpticPlan {
        blank = List.copyOf(blank);
        target = List.copyOf(target);
        costs = List.copyOf(costs);
    }
}
