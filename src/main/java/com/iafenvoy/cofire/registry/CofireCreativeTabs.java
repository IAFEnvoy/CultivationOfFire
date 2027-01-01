package com.iafenvoy.cofire.registry;

import com.iafenvoy.cofire.CultivationOfFire;
import com.iafenvoy.cofire.item.FlameEgg;
import com.iafenvoy.cofire.world.Flame;
import com.iafenvoy.cofire.world.FlameGift;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public final class CofireCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> REGISTRY =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, CultivationOfFire.MOD_ID);
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> WORKSHOP = register("workshop", "formations");
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> LORE = register("lore", "alchemy");
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> ARMS = register("arms", "treasures");
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TOOLS = register("tools");
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MATERIALS = register("materials");
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> HERBS = register("herbs", "seeds");
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> ANIMALS = register("animals");
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> SOCIETY = register("society", "travel");

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> FLAMES = REGISTRY.register("flames",
            () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.cofire.flames"))
                    .icon(() -> CofireItems.FLAME_EGG.get().getDefaultInstance())
                    .displayItems((params, output) -> params.holders().lookup(CofireResourceKeys.FLAME).ifPresent(flames ->
                            flames.listElements().sorted(Comparator
                                            .comparingInt((Holder.Reference<Flame> h) ->
                                                    h.value().gift().map(FlameGift::tier).orElse(0))
                                            .thenComparing(h -> h.key().identifier()))
                                    .forEach(h -> output.accept(FlameEgg.stack(h.key().identifier(), h.value())))))
                    .build());

    private static DeferredHolder<CreativeModeTab, CreativeModeTab> register(String key, String... related) {
        ArrayList<String> groups = new ArrayList<>();
        groups.add(key);
        Collections.addAll(groups, related);
        return REGISTRY.register(key, () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.cofire." + key))
                .icon(() -> contents(groups).getFirst().getDefaultInstance())
                .displayItems((parameters, output) -> contents(groups).forEach(output::accept)).build());
    }

    private static List<Item> contents(List<String> groups) {
        return groups.stream().flatMap(tab -> CofireItems.REGISTRY.getEntries().stream()
                        .filter(entry -> tab.equals(CofireItems.GROUPS.getOrDefault(entry.getId(), "workshop"))))
                .map(entry -> (Item) entry.get()).toList();
    }
}
