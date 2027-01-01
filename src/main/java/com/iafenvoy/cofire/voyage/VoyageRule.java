package com.iafenvoy.cofire.voyage;

import com.iafenvoy.saturn.data.cost.Cost;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.List;

public record VoyageRule(int cooldown, int lifetime, int radius, List<Cost> costs) {
    public VoyageRule {
        costs = List.copyOf(costs);
    }

    public static final Codec<VoyageRule> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.intRange(1, 72000).fieldOf("cooldown").forGetter(VoyageRule::cooldown),
            Codec.intRange(1, 72000).fieldOf("lifetime").forGetter(VoyageRule::lifetime),
            Codec.intRange(1, 64).fieldOf("radius").forGetter(VoyageRule::radius),
            Cost.LIST_CODEC.optionalFieldOf("costs", List.of()).forGetter(VoyageRule::costs)
    ).apply(i, VoyageRule::new));
}
