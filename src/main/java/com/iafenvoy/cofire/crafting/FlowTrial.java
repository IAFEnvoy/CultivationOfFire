package com.iafenvoy.cofire.crafting;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;

import java.util.Optional;

/**
 * The first trace survives corrections for comparison. An edit invalidates even a retraced line.
 */
public record FlowTrial(String first, String latest, int attempts, boolean edited, Optional<Identifier> design,
                        BlockPos table, Identifier dimension) {
    public static final Codec<FlowTrial> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.string(1, 12).fieldOf("first").forGetter(FlowTrial::first),
            Codec.string(1, 12).fieldOf("latest").forGetter(FlowTrial::latest),
            Codec.intRange(1, 2).fieldOf("attempts").forGetter(FlowTrial::attempts),
            Codec.BOOL.fieldOf("edited").forGetter(FlowTrial::edited),
            Identifier.CODEC.optionalFieldOf("design").forGetter(FlowTrial::design),
            BlockPos.CODEC.fieldOf("table").forGetter(FlowTrial::table),
            Identifier.CODEC.fieldOf("dimension").forGetter(FlowTrial::dimension)
    ).apply(i, FlowTrial::new));

    public boolean current(String path) {
        return !this.edited && this.latest.equals(path);
    }

    public FlowTrial invalidate() {
        return new FlowTrial(this.first, this.latest, this.attempts, true, Optional.empty(), this.table, this.dimension);
    }
}
