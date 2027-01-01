package com.iafenvoy.cofire.world;

import com.iafenvoy.cofire.crafting.CraftJournal;
import com.iafenvoy.cofire.crafting.Workshop.Craft;
import com.iafenvoy.cofire.cultivation.RealmAccess;
import com.iafenvoy.mxt.data.cultivation.RealmStage;
import com.iafenvoy.mxt.data.cultivation.Technique;
import com.iafenvoy.mxt.registry.MxtAttachments;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public record FlameStudy(Holder<RealmStage> realm, Holder<Technique> affinity, Craft craft, int practice) {
    public static final Codec<FlameStudy> CODEC = RecordCodecBuilder.create(i -> i.group(
            RealmStage.CODEC.fieldOf("realm").forGetter(FlameStudy::realm),
            Technique.CODEC.fieldOf("affinity").forGetter(FlameStudy::affinity),
            Codec.STRING.validate(s -> Arrays.stream(Craft.values()).anyMatch(c -> c.name().equals(s))
                            ? DataResult.success(s)
                            : DataResult.error(() -> "Unknown craft " + s))
                    .xmap(Craft::valueOf, Craft::name).fieldOf("craft").forGetter(FlameStudy::craft),
            Codec.intRange(0, 10000).fieldOf("practice").forGetter(FlameStudy::practice)
    ).apply(i, FlameStudy::new));

    public record Check(boolean passed, MutableComponent message) {
    }

    public static Map<Craft, Integer> totals(Player player) {
        EnumMap<Craft, Integer> counts = new EnumMap<>(Craft.class);
        for (CraftJournal.Entry entry : CraftJournal.of(player).entries())
            counts.merge(entry.craft(), entry.successes(), Integer::sum);
        return counts;
    }

    private record Progress(boolean reached, boolean learned, boolean aligned, int done, int target) {
        boolean passed() {
            return this.reached && this.learned && this.done >= this.target;
        }
    }

    public boolean eligible(Player player, Map<Craft, Integer> counts) {
        return this.progress(player, counts).passed();
    }

    private Progress progress(Player player, Map<Craft, Integer> counts) {
        boolean reached = RealmAccess.atLeast(player, this.realm);
        List<Holder<Technique>> learned = player.getData(MxtAttachments.TECHNIQUE).learnedTechniques();
        boolean aligned = learned.contains(this.affinity);
        int target = aligned ? (this.practice + 1) / 2 : this.practice;
        return new Progress(reached, !learned.isEmpty(), aligned, counts.getOrDefault(this.craft, 0), target);
    }

    public Check check(Player player) {
        Progress state = this.progress(player, totals(player));
        String art = switch (this.craft) {
            case FORGING -> "cofire.flame.craft.forging";
            case ALCHEMY -> "cofire.flame.craft.alchemy";
            case INSCRIPTION -> "cofire.flame.craft.inscription";
        };
        MutableComponent message = Component.translatable(state.reached ? "cofire.flame.study.realm_met" : "cofire.flame.study.realm_needed")
                .append(Component.translatable(this.realm.unwrapKey().orElseThrow().identifier().toLanguageKey("mxt.realm_stage")))
                .append(Component.translatable(!state.learned
                        ? "cofire.flame.study.technique_needed" : "cofire.flame.study.technique_known"));
        if (this.practice > 0) message.append(Component.translatable("cofire.flame.study.practice",
                        Component.translatable(art), state.done, state.target))
                .append(Component.translatable(this.affinity.unwrapKey().orElseThrow().identifier().toLanguageKey("mxt.technique")))
                .append(Component.translatable(state.aligned
                        ? "cofire.flame.study.aligned" : "cofire.flame.study.alignment_needed"));
        return new Check(state.passed(), message);
    }
}
