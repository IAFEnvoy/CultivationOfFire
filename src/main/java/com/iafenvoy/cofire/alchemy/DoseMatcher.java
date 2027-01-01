package com.iafenvoy.cofire.alchemy;

import com.iafenvoy.mxt.data.item.Pill;
import com.iafenvoy.mxt.data.item.PillComponent;
import com.iafenvoy.mxt.registry.MxtDataComponents;
import com.iafenvoy.saturn.util.matcher.ItemMatcher;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.Holder;
import net.minecraft.world.item.ItemStack;

/**
 * A binding can select one inscribed dose even though all doses share the same item.
 */
public record DoseMatcher(Holder<Pill> pill) implements ItemMatcher.Entry {
    public static final MapCodec<DoseMatcher> CODEC = Pill.CODEC.fieldOf("pill").xmap(DoseMatcher::new, DoseMatcher::pill);

    @Override
    public boolean matches(ItemStack stack) {
        PillComponent component = stack.get(MxtDataComponents.PILL);
        return component != null && component.pill().filter(this.pill::equals).isPresent();
    }

    @Override
    public boolean itemLevel() {
        return false;
    }

    @Override
    public MapCodec<? extends ItemMatcher.Entry> codec() {
        return CODEC;
    }
}
