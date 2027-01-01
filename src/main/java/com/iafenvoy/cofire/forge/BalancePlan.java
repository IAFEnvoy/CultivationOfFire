package com.iafenvoy.cofire.forge;

import com.iafenvoy.mxt.data.quality.ItemQuality;
import com.iafenvoy.saturn.data.cost.Cost;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * The registry key defaults to the blank item id. A paid rig retains its targets until delivery.
 */
public record BalancePlan(int seconds, int tension, int beam, Holder<Item> product, Holder<Item> frame,
                          List<Cost> costs,
                          List<Holder<ItemQuality>> grades, int durabilityBonus) {
    public BalancePlan(int seconds, int tension, int beam, Holder<Item> product, Holder<Item> frame, List<Cost> costs) {
        this(seconds, tension, beam, product, frame, costs, List.of(), 0);
    }

    public static final Codec<BalancePlan> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.intRange(1, 3600).fieldOf("seconds").forGetter(BalancePlan::seconds),
            Codec.intRange(1, 3).fieldOf("tension").forGetter(BalancePlan::tension),
            Codec.intRange(-2, 2).fieldOf("beam").forGetter(BalancePlan::beam),
            BuiltInRegistries.ITEM.holderByNameCodec().fieldOf("product").forGetter(BalancePlan::product),
            BuiltInRegistries.ITEM.holderByNameCodec().fieldOf("frame").forGetter(BalancePlan::frame),
            Cost.LIST_CODEC.optionalFieldOf("costs", List.of()).forGetter(BalancePlan::costs),
            ItemQuality.CODEC.listOf(4, 4).optionalFieldOf("grades", List.of()).forGetter(BalancePlan::grades),
            Codec.intRange(0, 100).optionalFieldOf("perfect_durability_percent", 0).forGetter(BalancePlan::durabilityBonus)
    ).apply(i, BalancePlan::new));

    public BalancePlan {
        costs = List.copyOf(costs);
        grades = List.copyOf(grades);
    }

    public ItemStack make(boolean pass, int repairs) {
        ItemStack result = (pass ? this.product : this.frame).value().getDefaultInstance();
        if (pass) ForgeQuality.apply(result, this.grades, 100 - 8 * repairs, this.durabilityBonus);
        return result;
    }

    public int preparation() {
        return this.seconds * 6;
    }

    public int assembly() {
        return this.seconds * 10;
    }

    public int trial() {
        return this.seconds * 4;
    }

    public int repair() {
        return this.seconds * 2;
    }
}
