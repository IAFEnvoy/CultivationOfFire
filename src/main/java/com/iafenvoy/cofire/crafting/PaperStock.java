package com.iafenvoy.cofire.crafting;

import com.iafenvoy.cofire.item.PaperItem;
import com.iafenvoy.cofire.registry.CofireDataComponents;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.cofire.registry.CofireResourceKeys;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.List;
import java.util.Optional;

/**
 * A paper stock is keyed by the inked carrier. Reject ambiguous blank inputs before spending ink.
 */
public record PaperStock(Ingredient blank, int capacity, int moisture) {
    public static final Codec<PaperStock> CODEC = RecordCodecBuilder.create(i -> i.group(
            Ingredient.CODEC.fieldOf("blank").forGetter(PaperStock::blank),
            Codec.intRange(1, 32).fieldOf("capacity").forGetter(PaperStock::capacity),
            Codec.intRange(1, 3).fieldOf("moisture").forGetter(PaperStock::moisture)
    ).apply(i, PaperStock::new));

    public int limit(ItemStack paper) {
        return Math.min(this.capacity, paper.getOrDefault(CofireDataComponents.SMOKE_INK.get(), false) ? 16 : 12);
    }

    public static Optional<PaperStock> lookup(RegistryAccess access, ItemStack inked) {
        return Optional.ofNullable(access.lookupOrThrow(CofireResourceKeys.PAPER_STOCK).getValue(BuiltInRegistries.ITEM.getKey(inked.getItem())));
    }

    public static Optional<ItemStack> dip(RegistryAccess access, ItemStack blank) {
        List<Holder.Reference<PaperStock>> matches = access.lookupOrThrow(CofireResourceKeys.PAPER_STOCK).listElements().filter(h -> h.value().blank().test(blank)).limit(2).toList();
        if (matches.size() != 1) return Optional.empty();
        return BuiltInRegistries.ITEM.getOptional(matches.getFirst().key().identifier())
                .filter(i -> i instanceof PaperItem && i != CofireItems.BRUSH.get()).map(Item::getDefaultInstance);
    }
}
