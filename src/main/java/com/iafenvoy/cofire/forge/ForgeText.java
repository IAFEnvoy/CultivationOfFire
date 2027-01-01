package com.iafenvoy.cofire.forge;

import net.minecraft.network.chat.Component;

public final class ForgeText {
    private ForgeText() {
    }

    public static Component bend(Forge.Strain strain) {
        boolean positive = strain.west() > 0 || strain.center() > 0 || strain.east() > 0;
        boolean negative = strain.west() < 0 || strain.center() < 0 || strain.east() < 0;
        return Component.translatable(positive ? (negative ? "cofire.bench.mixed" : "cofire.bench.positive")
                : (negative ? "cofire.bench.negative" : "cofire.bench.straight"));
    }

    public static Component strain(Forge.Strain s) {
        return Component.translatable("cofire.proof.strain", Component.translatable(s.flipped()
                ? "cofire.quench.back" : "cofire.quench.front"), s.west(), s.center(), s.east());
    }
}
