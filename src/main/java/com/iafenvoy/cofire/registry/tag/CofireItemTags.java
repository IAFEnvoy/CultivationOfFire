package com.iafenvoy.cofire.registry.tag;

import com.iafenvoy.cofire.CultivationOfFire;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

public final class CofireItemTags {
    private CofireItemTags() {
    }

    public static final TagKey<Item> CINNABAR = create("cinnabar");
    public static final TagKey<Item> CLOTH_BINDERS = create("cloth_binders");
    public static final TagKey<Item> COOLING_HERBS = create("cooling_herbs");
    public static final TagKey<Item> SCROLLS = create("scrolls");
    public static final TagKey<Item> DRY_GOODS = create("dry_goods");
    public static final TagKey<Item> ECHO_IRON = create("echo/iron");
    public static final TagKey<Item> ECHO_REED = create("echo/reed");
    public static final TagKey<Item> GRIND_0 = create("grind_0");
    public static final TagKey<Item> GRIND_2 = create("grind_2");
    public static final TagKey<Item> GRIND_3 = create("grind_3");
    public static final TagKey<Item> GRIND_4 = create("grind_4");
    public static final TagKey<Item> GRIND_5 = create("grind_5");
    public static final TagKey<Item> GRIND_6 = create("grind_6");
    public static final TagKey<Item> GRIND_7 = create("grind_7");
    public static final TagKey<Item> LENS_DEW = create("lens/dew");
    public static final TagKey<Item> LENS_HERBS = create("lens/herbs");
    public static final TagKey<Item> OPEN_FLAME = create("open_flame");
    public static final TagKey<Item> POULTICE_HERBS = create("poultice_herbs");
    public static final TagKey<Item> ROUGH_1 = create("rough/1");
    public static final TagKey<Item> WATCH_RATIONS = create("watch_rations");

    public static TagKey<Item> rough(int index) {
        return create("rough/" + index);
    }

    private static TagKey<Item> create(String path) {
        return TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(CultivationOfFire.MOD_ID, path));
    }
}
