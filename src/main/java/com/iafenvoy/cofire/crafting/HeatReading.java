package com.iafenvoy.cofire.crafting;

import com.iafenvoy.cofire.registry.CofireDataComponents;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Actual temperatures at accepted steps, or at the instant a step burned.
 */
public record HeatReading(int stage, int temperature, boolean burnt) {
    private static final Codec<HeatReading> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.intRange(1, 6).fieldOf("stage").forGetter(HeatReading::stage),
            Codec.intRange(0, Integer.MAX_VALUE).fieldOf("temperature").forGetter(HeatReading::temperature),
            Codec.BOOL.fieldOf("burnt").forGetter(HeatReading::burnt)
    ).apply(i, HeatReading::new));
    public static final Codec<List<HeatReading>> HISTORY = CODEC.listOf(0, 4);

    public static void capture(ItemStack pot, int stage, double temperature, boolean burnt) {
        DataComponentType<List<HeatReading>> component = CofireDataComponents.HEAT_TRACE.get();
        ArrayList<HeatReading> readings = new ArrayList<>(pot.getOrDefault(component, List.of()));
        // A rescued batch can repeat a step. Keep only its latest pass.
        readings.removeIf(r -> r.stage == stage);
        if (readings.size() >= 4) readings.removeFirst();
        readings.add(new HeatReading(stage, (int) (burnt ? Math.ceil(temperature) : temperature), burnt));
        pot.set(component, List.copyOf(readings));
    }

    public static Component step(int stage) {
        return switch (stage) {
            case 1 -> Component.translatable("cofire.pot.extract");
            case 2 -> Component.translatable("cofire.pot.adjunct");
            case 6 -> Component.translatable("cofire.pot.catalyst");
            default -> Component.translatable("cofire.pot.condense");
        };
    }

    public static Component summary(String key, List<HeatReading> readings) {
        MutableComponent line = Component.translatable(key);
        for (HeatReading reading : readings) {
            MutableComponent value = Component.literal(" ").append(step(reading.stage)).append(" " + reading.temperature);
            if (reading.burnt) value.append(Component.translatable("cofire.journal.scorched")).withColor(0xff986b);
            line.append(value);
        }
        return line;
    }
}
