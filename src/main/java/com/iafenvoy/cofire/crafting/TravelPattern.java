package com.iafenvoy.cofire.crafting;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Optional server-side overrides keyed by the finished travel item.
 */
public record TravelPattern(String cells, int seconds, int qi, int gatherSeconds, int trialCell, int trialSeconds) {
    public TravelPattern(String cells, int seconds, int qi, int gatherSeconds) {
        this(cells, seconds, qi, gatherSeconds, 5, 2);
    }

    private static final Codec<String> CELLS = Codec.STRING.validate(s -> s.matches("[1-9]{1,24}")
            ? DataResult.success(s) : DataResult.error(() -> "Expected 1 to 24 cells numbered 1 to 9"));
    public static final Codec<TravelPattern> CODEC = RecordCodecBuilder.create(i -> i.group(
            CELLS.fieldOf("cells").forGetter(TravelPattern::cells),
            Codec.intRange(1, 3600).fieldOf("seconds").forGetter(TravelPattern::seconds),
            Codec.intRange(0, 10000).fieldOf("qi").forGetter(TravelPattern::qi),
            Codec.intRange(1, 3600).fieldOf("gather_seconds").forGetter(TravelPattern::gatherSeconds),
            Codec.intRange(1, 9).optionalFieldOf("trial_cell", 5).forGetter(TravelPattern::trialCell),
            Codec.intRange(1, 60).optionalFieldOf("trial_seconds", 2).forGetter(TravelPattern::trialSeconds)
    ).apply(i, TravelPattern::new));

    /**
     * Offsets are measured in blocks from the center of a correct cell.
     */
    public static int precision(double dx, double dz) {
        double deviation = Math.max(Math.abs(dx), Math.abs(dz));
        if (deviation <= 1.0 / 16) return 100;
        if (deviation <= 1.0 / 10) return 85;
        if (deviation <= .14) return 65;
        return 45;
    }

    /**
     * One-based step number. The last stroke always falls exactly on the finish tick.
     */
    public long unlock(long finish, int number) {
        if (number < 1 || number > this.cells.length()) throw new IllegalArgumentException("Invalid stroke " + number);
        return finish - 20L * this.seconds * (this.cells.length() - number) / this.cells.length();
    }
}
