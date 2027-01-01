package com.iafenvoy.cofire.crafting;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * Ink paid and scars survive erasing, logout and passing the paper to another player.
 */
public record InkState(int spent, int blots, int scrapes, int penalty, long dries, List<Integer> moisture,
                       long firstDry) {
    public InkState(int spent, int blots, int scrapes, int penalty, long dries, List<Integer> moisture) {
        this(spent, blots, scrapes, penalty, dries, moisture, 0);
    }

    public InkState {
        moisture = List.copyOf(moisture);
    }

    public InkState(int spent, int blots, int scrapes, int penalty, long dries) {
        this(spent, blots, scrapes, penalty, dries, List.of());
    }

    public static final Codec<InkState> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.intRange(0, 32).fieldOf("spent").forGetter(InkState::spent),
            Codec.intRange(0, 1).fieldOf("blots").forGetter(InkState::blots),
            Codec.intRange(0, 1).fieldOf("scrapes").forGetter(InkState::scrapes),
            Codec.intRange(0, 128).fieldOf("penalty").forGetter(InkState::penalty),
            Codec.LONG.fieldOf("dries").forGetter(InkState::dries),
            Codec.intRange(1, 3).listOf(0, 32).optionalFieldOf("moisture", List.of()).forGetter(InkState::moisture),
            Codec.LONG.optionalFieldOf("first_dry", 0L).forGetter(InkState::firstDry)
    ).apply(i, InkState::new));

    public int left(int capacity) {
        return capacity - this.spent - 2 * this.scrapes;
    }

    public int grade() {
        int score = 100 - 6 * this.blots - 12 * this.scrapes - this.penalty;
        return score >= 95 ? 3 : score >= 80 ? 2 : score >= 60 ? 1 : 0;
    }

    public static int drySeconds(int humidity, boolean exposedRain) {
        return humidity + (exposedRain ? 1 : 0);
    }

    public InkState stroke(int humidity, long now, boolean exposedRain, boolean first) {
        ArrayList<Integer> history = new ArrayList<>(this.moisture);
        history.add(humidity);
        long dry = now + drySeconds(humidity, exposedRain) * 20L;
        return new InkState(this.spent + 1, this.blots, this.scrapes, this.penalty + 2 * Math.abs(2 - humidity), dry, history, first ? dry : this.firstDry);
    }

    public InkState erase(boolean wet) {
        return new InkState(this.spent, wet ? 1 : this.blots, wet ? this.scrapes : 1, this.penalty, this.dries, this.moisture, this.firstDry);
    }
}
