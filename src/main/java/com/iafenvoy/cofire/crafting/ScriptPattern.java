package com.iafenvoy.cofire.crafting;

import com.iafenvoy.cofire.registry.CofireDataComponents;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.mxt.data.quality.ItemQuality;
import com.iafenvoy.mxt.data.talisman.Talisman;
import com.iafenvoy.saturn.data.condition.EntityCondition;
import com.iafenvoy.saturn.data.cost.Cost;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

public record ScriptPattern(String strokes, Holder<Talisman> inscription, List<Cost> costs,
                            List<Holder<ItemQuality>> grades, boolean enclosure, boolean split, int dryTicks,
                            List<EntityCondition> conditions, String requirement,
                            Optional<Holder<Item>> edging,
                            Optional<Holder<Item>> substrate,
                            Optional<Holder<Item>> binder,
                            Optional<Holder<Item>> sample, List<String> bridges, String pigment,
                            Optional<Holder<Item>> layeredSubstrate) {
    public ScriptPattern(String strokes, Holder<Talisman> inscription, List<Cost> costs, List<Holder<ItemQuality>> grades,
                         boolean enclosure, boolean split, int dryTicks, List<EntityCondition> conditions, String requirement,
                         Optional<Holder<Item>> edging,
                         Optional<Holder<Item>> substrate,
                         Optional<Holder<Item>> binder,
                         Optional<Holder<Item>> sample, List<String> bridges, String pigment) {
        this(strokes, inscription, costs, grades, enclosure, split, dryTicks, conditions, requirement, edging, substrate, binder, sample, bridges, pigment, Optional.empty());
    }

    public boolean layered(ItemStack stack) {
        return this.layeredSubstrate.filter(stack::is).isPresent();
    }

    public ScriptPattern(String strokes, Holder<Talisman> inscription, List<Cost> costs, List<Holder<ItemQuality>> grades,
                         boolean enclosure, boolean split, int dryTicks, List<EntityCondition> conditions, String requirement,
                         Optional<Holder<Item>> edging,
                         Optional<Holder<Item>> substrate,
                         Optional<Holder<Item>> binder,
                         Optional<Holder<Item>> sample) {
        this(strokes, inscription, costs, grades, enclosure, split, dryTicks, conditions, requirement, edging, substrate, binder, sample, List.of(), "any");
    }

    public boolean acceptsInk(ItemStack stack) {
        return this.pigment.equals("any") || this.pigment.equals("sig_ink") == stack.getOrDefault(CofireDataComponents.SMOKE_INK.get(), false);
    }

    public boolean accepts(ItemStack stack) {
        return this.acceptsInk(stack) && (this.layered(stack) || this.substrate.map(stack::is).orElseGet(() -> stack.is(CofireItems.PAPER.get())));
    }

    public boolean bound(ItemStack stack) {
        return Objects.equals(stack.get(CofireDataComponents.BINDER.get()), this.binder.map(h -> h.unwrapKey().orElseThrow().identifier()).orElse(null));
    }

    public ScriptPattern(String strokes, Holder<Talisman> inscription, List<Cost> costs, List<Holder<ItemQuality>> grades, boolean enclosure, boolean split, int dryTicks, List<EntityCondition> conditions, String requirement) {
        this(strokes, inscription, costs, grades, enclosure, split, dryTicks, conditions, requirement, Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());
    }

    public ScriptPattern(String strokes, Holder<Talisman> inscription, List<Cost> costs, List<Holder<ItemQuality>> grades, boolean enclosure, boolean split, int dryTicks) {
        this(strokes, inscription, costs, grades, enclosure, split, dryTicks, List.of(), "cofire.paper.requirement");
    }

    public ScriptPattern {
        bridges = List.copyOf(bridges);
        conditions = List.copyOf(conditions);
        costs = List.copyOf(costs);
        grades = List.copyOf(grades);
    }

    public static final Codec<ScriptPattern> CODEC = RecordCodecBuilder.<ScriptPattern>create(i -> i.group(
            ScriptGrid.CODEC.fieldOf("strokes").forGetter(ScriptPattern::strokes),
            Talisman.CODEC.fieldOf("inscription").forGetter(ScriptPattern::inscription),
            Cost.LIST_CODEC.optionalFieldOf("costs", List.of()).forGetter(ScriptPattern::costs),
            ItemQuality.CODEC.listOf(4, 4).optionalFieldOf("grades", List.of()).forGetter(ScriptPattern::grades),
            Codec.BOOL.optionalFieldOf("enclosure", false).forGetter(ScriptPattern::enclosure),
            Codec.BOOL.optionalFieldOf("split", false).forGetter(ScriptPattern::split),
            Codec.intRange(1, 72000).optionalFieldOf("dry_ticks", 80).forGetter(ScriptPattern::dryTicks),
            EntityCondition.CODEC.listOf().optionalFieldOf("conditions", List.of()).forGetter(ScriptPattern::conditions),
            Codec.string(1, 96).optionalFieldOf("requirement", "cofire.paper.requirement").forGetter(ScriptPattern::requirement),
            BuiltInRegistries.ITEM.holderByNameCodec().optionalFieldOf("edging").forGetter(ScriptPattern::edging),
            BuiltInRegistries.ITEM.holderByNameCodec().optionalFieldOf("substrate").forGetter(ScriptPattern::substrate),
            BuiltInRegistries.ITEM.holderByNameCodec().optionalFieldOf("binder").forGetter(ScriptPattern::binder),
            BuiltInRegistries.ITEM.holderByNameCodec().optionalFieldOf("sample").forGetter(ScriptPattern::sample),
            Codec.string(2, 12).listOf(0, 8).optionalFieldOf("bridges", List.of()).forGetter(ScriptPattern::bridges),
            Codec.STRING.optionalFieldOf("pigment", "any").forGetter(ScriptPattern::pigment),
            BuiltInRegistries.ITEM.holderByNameCodec().optionalFieldOf("layered_substrate").forGetter(ScriptPattern::layeredSubstrate)
    ).apply(i, ScriptPattern::new)).validate(p -> List.of("any", "cinnabar", "sig_ink").contains(p.pigment) && !(p.split && p.enclosure) && valid(p.strokes) && !p.strokes.contains("B") && !p.strokes.contains("J")
            && (p.layeredSubstrate.isEmpty() || !p.bridges.isEmpty() && !p.layeredSubstrate.equals(p.substrate)
            && (p.substrate.isPresent() || p.layeredSubstrate.get().value() != CofireItems.PAPER.get()))
            && p.bridges.stream().allMatch(p::validBridge) && p.routes().contains(p.strokes) ? DataResult.success(p) : DataResult.error(() -> "Invalid route " + p.strokes));

    // A complete circuit visits every rim cell once before returning to the entry knot.
    private static final List<String> CIRCUITS = circuits();

    private static List<String> circuits() {
        String rim = "12369874";
        ArrayList<String> paths = new ArrayList<>();
        for (int entry = 1; entry < 8; entry += 2) {
            for (int direction : new int[]{1, -1}) {
                StringBuilder path = new StringBuilder("5");
                for (int step = 0; step <= 8; step++)
                    path.append(rim.charAt(Math.floorMod(entry + direction * step, 8)));
                paths.add(path.append('^').toString());
            }
        }
        return List.copyOf(paths);
    }

    private static final List<String> DRAINS = List.of("2W47v569v", "2W69v547v");
    private static final List<String> BARRIERS = List.of("8W41v563v", "8W63v541v");

    public static boolean drains(String path) {
        return DRAINS.contains(path) || BARRIERS.contains(path);
    }

    private boolean validBridge(String route) {
        if (!this.split || !route.startsWith("5") || route.indexOf('B') < 0 || !valid(route)) return false;
        int fork = route.indexOf('|');
        return fork > 0 && route.indexOf('B') > fork && route.lastIndexOf('5') == 0
                && SplitFlow.routes(this.strokes).stream().anyMatch(r -> r.startsWith(route.substring(0, fork + 1)))
                && SplitFlow.read(route).test() == SplitFlow.State.PASS;
    }

    public List<String> routes() {
        if (this.split) {
            List<String> base = SplitFlow.routes(this.strokes);
            return this.bridges.isEmpty() ? base : Stream.concat(base.stream(), this.bridges.stream()).toList();
        }
        return BARRIERS.contains(this.strokes) ? BARRIERS : DRAINS.contains(this.strokes) ? DRAINS : this.enclosure ? CIRCUITS : List.of(this.strokes);
    }

    public static boolean outward(char node, double x, double z) {
        return switch (node) {
            case '1', '2', '3' -> z < .1;
            case '4' -> x < .1;
            case '6' -> x > .9;
            case '7', '8', '9' -> z > .9;
            default -> false;
        };
    }

    public static boolean completeLoop(String path) {
        return path.length() >= 10 && CIRCUITS.contains(path.substring(0, 10) + "^");
    }

    public static String diagnosis(String path) {
        for (String route : CIRCUITS) {
            String loop = route.substring(0, 10);
            if (path.equals(loop)) return "cofire.paper.closed";
            if (path.startsWith(loop + "5")) return "cofire.paper.inward";
        }
        return null;
    }

    public static boolean valid(String path) {
        if (path.isEmpty() || path.length() > 32) return false;
        if (ScriptGrid.size(path) > 3) return ScriptGrid.valid(path);
        if (path.indexOf('W') >= 0 || path.indexOf('v') >= 0)
            return BARRIERS.stream().anyMatch(s -> s.startsWith(path)) || "8W41v541v".startsWith(path) || "8W63v563v".startsWith(path) || DRAINS.stream().anyMatch(s -> s.startsWith(path)) ||
                    "2W47v547v".startsWith(path) || "2W69v569v".startsWith(path);
        int prev = -1;
        for (int i = 0; i < path.length(); i++) {
            char token = path.charAt(i);
            if (token == '|') {
                if (i < 3 || path.indexOf('|') != i || path.charAt(0) != '5' || !SplitFlow.opposite(path.charAt(1), path.charAt(i - 1)))
                    return false;
                prev = path.charAt(1) - '1';
                continue;
            }
            if (token == '!')
                return path.contains("|") && SplitFlow.opposite(path.charAt(1), path.charAt(i - 1)) && i == path.length() - 1;
            if (token == '^') return prev % 2 == 1 && i == path.length() - 1;
            if (token == 'B' || token == 'J') {
                if (path.indexOf('|') < 0 || path.indexOf('|') >= i || path.indexOf(token) != i
                        || path.indexOf('B') >= 0 && path.indexOf('J') >= 0) return false;
                token = '5';
            }
            int next = token - '1';
            if (next < 0 || next > 8) return false;
            if (prev >= 0 && Math.max(Math.abs(prev / 3 - next / 3), Math.abs(prev % 3 - next % 3)) != 1) return false;
            prev = next;
        }
        return true;
    }
}
