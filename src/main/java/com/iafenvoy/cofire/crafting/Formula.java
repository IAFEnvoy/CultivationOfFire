package com.iafenvoy.cofire.crafting;

import com.iafenvoy.mxt.data.alchemy.MedicinalProperty;
import com.iafenvoy.mxt.data.item.Pill;
import com.iafenvoy.mxt.data.quality.ItemQuality;
import com.iafenvoy.mxt.runtime.alchemy.SpiritHerbService;
import com.iafenvoy.saturn.data.cost.Cost;
import com.iafenvoy.saturn.util.matcher.ItemMatcher;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;

public record Formula(List<ItemMatcher.Entry> entries, int priority, List<ItemMatcher.Entry> auxiliary,
                      List<ItemMatcher.Entry> catalyst,
                      Holder<MedicinalProperty> nature, Holder<Pill> result, String hint, boolean coolFirst,
                      int minimum, int maximum, List<Cost> costs, List<Holder<ItemQuality>> grades,
                      Optional<Schedule> schedule,
                      Optional<Conflict> conflict, Power power) implements ItemMatcher {
    public Component hintText(Identifier id) {
        return Component.translatableWithFallback(id.toLanguageKey("formula_hint"), this.hint);
    }

    public Component remedyText(Identifier id) {
        return this.conflict.map(c -> Component.translatableWithFallback(
                id.toLanguageKey("formula_remedy"), c.hint())).orElseGet(() ->
                Component.translatable("cofire.assay.missing"));
    }

    public record Power(double mainMinimum, double bonus, double clash) {
        static final Power DEFAULT = new Power(0, 2.5, 1.5);
        private static final Codec<Double> POSITIVE = Codec.doubleRange(0.000001, 1000000);
        static final Codec<Power> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.doubleRange(0, 1000000).optionalFieldOf("main_minimum", DEFAULT.mainMinimum).forGetter(Power::mainMinimum),
                POSITIVE.optionalFieldOf("bonus", DEFAULT.bonus).forGetter(Power::bonus),
                POSITIVE.optionalFieldOf("clash", DEFAULT.clash).forGetter(Power::clash)
        ).apply(i, Power::new));
    }

    public record Balance(double aligned, double opposed, boolean clash, boolean bonus) {
    }

    public Balance balance(SpiritHerbService.HerbPotency potency) {
        double aligned = Math.max(0, potency.properties().getOrDefault(this.nature, 0d));
        double opposed = this.conflict.map(c -> c.opposed(potency)).orElse(0d);
        return new Balance(aligned, opposed, opposed - aligned >= this.power.clash, aligned - opposed >= this.power.bonus);
    }

    public record Conflict(Holder<MedicinalProperty> property, List<ItemMatcher.Entry> remedy, String hint,
                           List<Holder<MedicinalProperty>> additional) {
        public Conflict {
            remedy = List.copyOf(remedy);
            additional = List.copyOf(additional);
        }

        public Conflict(Holder<MedicinalProperty> property, List<ItemMatcher.Entry> remedy, String hint) {
            this(property, remedy, hint, List.of());
        }

        boolean includes(Holder<MedicinalProperty> value) {
            return this.property.equals(value) || this.additional.contains(value);
        }

        double opposed(SpiritHerbService.HerbPotency potency) {
            double total = Math.max(0, potency.properties().getOrDefault(this.property, 0d));
            for (Holder<MedicinalProperty> other : this.additional)
                total += Math.max(0, potency.properties().getOrDefault(other, 0d));
            return total;
        }

        static final Codec<Conflict> CODEC = RecordCodecBuilder.<Conflict>create(i -> i.group(
                MedicinalProperty.CODEC.fieldOf("property").forGetter(Conflict::property),
                ENTRIES_CODEC.fieldOf("remedy").forGetter(Conflict::remedy),
                Codec.string(1, 80).fieldOf("hint").forGetter(Conflict::hint),
                MedicinalProperty.CODEC.listOf().optionalFieldOf("additional", List.of()).forGetter(Conflict::additional)
        ).apply(i, Conflict::new)).validate(c ->
                c.additional.contains(c.property) || new HashSet<>(c.additional).size() != c.additional.size() ?
                        DataResult.error(() -> "Duplicate opposing property") :
                        c.remedy.isEmpty() ?
                                DataResult.error(() -> "Missing conflict remedy") :
                                DataResult.success(c));
    }

    public record Window(int low, int high) {
        static final Codec<Window> CODEC = RecordCodecBuilder.<Window>create(i -> i.group(
                Codec.intRange(0, 2000).fieldOf("low").forGetter(Window::low),
                Codec.intRange(1, 2000).fieldOf("high").forGetter(Window::high)
        ).apply(i, Window::new)).validate(w -> w.low < w.high ? DataResult.success(w) :
                DataResult.error(() -> "Empty heating window"));
    }

    public record Schedule(Window extract, Window auxiliary, Window catalyst) {
        static final Codec<Schedule> CODEC = RecordCodecBuilder.create(i -> i.group(
                Window.CODEC.fieldOf("extract").forGetter(Schedule::extract),
                Window.CODEC.fieldOf("auxiliary").forGetter(Schedule::auxiliary),
                Window.CODEC.fieldOf("catalyst").forGetter(Schedule::catalyst)
        ).apply(i, Schedule::new));

        boolean ordered(int maximum) {
            return this.extract.low <= this.auxiliary.low && this.auxiliary.low <= this.catalyst.low
                    && this.extract.high <= this.auxiliary.high && this.auxiliary.high <= this.catalyst.high && this.catalyst.high <= maximum;
        }
    }

    public Window window(int stage) {
        if (stage == 3) return new Window(this.minimum, this.maximum);
        if (this.schedule.isEmpty()) return new Window(0, this.maximum);
        Schedule steps = this.schedule.get();
        return switch (stage) {
            case 1 -> steps.extract;
            case 2 -> steps.auxiliary;
            case 6 -> steps.catalyst;
            default -> throw new IllegalArgumentException("Not a heating step: " + stage);
        };
    }

    public static final Codec<Formula> CODEC = RecordCodecBuilder.<Formula>create(i -> i.group(
            ENTRIES_CODEC.fieldOf("main").forGetter(Formula::entries),
            Codec.INT.optionalFieldOf("priority", 0).forGetter(Formula::priority),
            ENTRIES_CODEC.fieldOf("auxiliary").forGetter(Formula::auxiliary),
            ENTRIES_CODEC.optionalFieldOf("catalyst", List.of()).forGetter(Formula::catalyst),
            MedicinalProperty.CODEC.fieldOf("nature").forGetter(Formula::nature),
            Pill.CODEC.fieldOf("result").forGetter(Formula::result),
            Codec.string(1, 128).fieldOf("hint").forGetter(Formula::hint),
            Codec.BOOL.optionalFieldOf("cool_first", false).forGetter(Formula::coolFirst),
            Codec.intRange(1, 2000).optionalFieldOf("min_heat", 1).forGetter(Formula::minimum),
            Codec.intRange(1, 2000).optionalFieldOf("max_heat", 2000).forGetter(Formula::maximum),
            Cost.LIST_CODEC.optionalFieldOf("costs", List.of()).forGetter(Formula::costs),
            ItemQuality.CODEC.listOf(4, 4).optionalFieldOf("grades", List.of()).forGetter(Formula::grades),
            Schedule.CODEC.optionalFieldOf("heating").forGetter(Formula::schedule),
            Conflict.CODEC.optionalFieldOf("conflict").forGetter(Formula::conflict),
            Power.CODEC.optionalFieldOf("power", Power.DEFAULT).forGetter(Formula::power)
    ).apply(i, Formula::new)).validate(f -> f.conflict.filter(c -> c.includes(f.nature)).isPresent() ?
            DataResult.error(() -> "Conflicting property equals formula nature") :
            f.minimum <= f.maximum && f.schedule.map(t -> t.ordered(f.maximum)).orElse(true) ? DataResult.success(f) :
                    DataResult.error(() -> "Inverted heat window"));

    public Formula {
        costs = List.copyOf(costs);
        grades = List.copyOf(grades);
        entries = List.copyOf(entries);
        auxiliary = List.copyOf(auxiliary);
        catalyst = List.copyOf(catalyst);
    }
}
