package com.iafenvoy.cofire.world;

import com.iafenvoy.cofire.registry.CofireResourceKeys;
import com.iafenvoy.saturn.data.cost.Cost;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Data-pack definition for one discoverable otherworldly flame.
 */
public record Flame(String name, Holder<Block> foundation, Holder<Block> neighbor, boolean moisture,
                    String vents, int temperature, int rate, int boost, boolean steady, boolean rescue, boolean reveal,
                    List<Cost> bondCosts, int color, Optional<FlameGift> gift, boolean directionalDrying) {
    public Flame(String name, Holder<Block> foundation, Holder<Block> neighbor, boolean moisture,
                 String vents, int temperature, int rate, int boost, boolean steady, boolean rescue, boolean reveal,
                 List<Cost> bondCosts) {
        this(name, foundation, neighbor, moisture, vents, temperature, rate, boost, steady, rescue, reveal, bondCosts, 0x65e8fa, Optional.empty(), false);
    }

    public Flame {
        bondCosts = List.copyOf(bondCosts);
    }

    /**
     * Lists all data-pack flame definitions in registry order. The stream is empty when the registry is unavailable.
     */
    public static Stream<Flame> values(RegistryAccess access) {
        Objects.requireNonNull(access, "access");
        return access.lookup(CofireResourceKeys.FLAME).map(Registry::stream).orElseGet(Stream::empty);
    }

    /**
     * Returns a data-pack flame definition without exposing the internal lamp state.
     */
    public static Optional<Flame> lookup(RegistryAccess access, Identifier id) {
        Objects.requireNonNull(access, "access");
        Objects.requireNonNull(id, "id");
        return access.lookup(CofireResourceKeys.FLAME).flatMap(registry -> registry.get(ResourceKey.create(CofireResourceKeys.FLAME, id))).map(Holder.Reference::value);
    }

    /**
     * Looks up a flame and reports a useful error when a required data-pack entry is absent.
     */
    public static Flame lookupOrThrow(RegistryAccess access, Identifier id) {
        return lookup(access, id).orElseThrow(() -> new IllegalArgumentException("Missing cofire flame: " + id));
    }

    /**
     * Localized display name for a data-pack flame.
     */
    public Component displayName(Identifier id) {
        return Component.translatableWithFallback(id.toLanguageKey("flame"), this.name);
    }

    public static final Codec<Flame> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.string(1, 32).fieldOf("name").forGetter(Flame::name),
            BuiltInRegistries.BLOCK.holderByNameCodec().fieldOf("foundation").forGetter(Flame::foundation),
            BuiltInRegistries.BLOCK.holderByNameCodec().fieldOf("neighbor").forGetter(Flame::neighbor),
            Codec.BOOL.fieldOf("moisture").forGetter(Flame::moisture),
            Codec.string(3, 3).validate(s -> s.matches("[EW]{3}") ? DataResult.success(s)
                    : DataResult.error(() -> "Expected three E/W vents")).fieldOf("vents").forGetter(Flame::vents),
            Codec.intRange(1, 2000).fieldOf("temperature").forGetter(Flame::temperature),
            Codec.intRange(1, 40).fieldOf("rate").forGetter(Flame::rate),
            Codec.intRange(0, 100).fieldOf("boost").forGetter(Flame::boost),
            Codec.BOOL.fieldOf("steady").forGetter(Flame::steady),
            Codec.BOOL.fieldOf("rescue").forGetter(Flame::rescue),
            Codec.BOOL.optionalFieldOf("reveal", false).forGetter(Flame::reveal),
            Cost.LIST_CODEC.optionalFieldOf("bond_costs", List.of()).forGetter(Flame::bondCosts),
            Codec.intRange(0, 0xffffff).optionalFieldOf("color", 0x65e8fa).forGetter(Flame::color),
            FlameGift.CODEC.optionalFieldOf("gift").forGetter(Flame::gift),
            Codec.BOOL.optionalFieldOf("directional_drying", false).forGetter(Flame::directionalDrying)
    ).apply(i, Flame::new));
}

