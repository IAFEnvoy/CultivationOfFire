package com.iafenvoy.cofire.crafting;

import com.iafenvoy.cofire.alchemy.DoseFeedback;
import com.iafenvoy.cofire.registry.CofireDataComponents;
import com.iafenvoy.saturn.util.matcher.ItemMatcher;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class FormulaIndex {
    private FormulaIndex() {
    }

    private record Match(Formula formula, List<Component> roles) {
    }

    private static Match match(Formula f, ItemStack sample, Identifier pill) {
        if (sample.isEmpty()) return new Match(f, List.of());
        ArrayList<Component> roles = new ArrayList<>();
        if (pill != null && f.result().is(pill)) roles.add(Component.translatable("cofire.index.result"));
        if (ItemMatcher.matches(f, sample)) roles.add(Component.translatable("cofire.index.main"));
        if (ItemMatcher.matches(f.auxiliary(), sample)) roles.add(Component.translatable("cofire.index.adjunct"));
        if (ItemMatcher.matches(f.catalyst(), sample)) roles.add(Component.translatable("cofire.index.catalyst"));
        if (f.conflict().filter(c -> ItemMatcher.matches(c.remedy(), sample)).isPresent())
            roles.add(Component.translatable("cofire.index.remedy"));
        return new Match(f, roles);
    }

    public static void show(Player player, ItemStack pot, Registry<Formula> registry, ItemStack sample) {
        boolean search = !sample.isEmpty();
        Identifier pill = DoseFeedback.pillId(sample).orElse(null);
        List<Match> matches = registry.stream().map(f -> match(f, sample, pill))
                .filter(m -> !search || !m.roles.isEmpty())
                .sorted(Comparator.comparing(m -> registry.getKey(m.formula).toString())).toList();
        if (matches.isEmpty()) {
            player.sendSystemMessage(search ? Component.translatable("cofire.index.none", sample.getHoverName())
                    : Component.translatable("cofire.index.empty"));
            return;
        }
        DataComponentType<Integer> cursor = search ? CofireDataComponents.QUERY_PAGE.get() : CofireDataComponents.PAGE.get();
        int last = pot.getOrDefault(cursor, -1);
        if (search) {
            Identifier query = pill == null ? BuiltInRegistries.ITEM.getKey(sample.getItem()) : pill.withPrefix("pill/");
            if (!query.equals(pot.get(CofireDataComponents.QUERY.get()))) last = -1;
            pot.set(CofireDataComponents.QUERY.get(), query);
        }
        int count = matches.size();
        int page = player.isShiftKeyDown() ? Math.floorMod(last < 0 ? -1 : last - 1, count) : (int) (((long) last + 1) % count);
        pot.set(cursor, page);
        Match selected = matches.get(page);
        Formula f = selected.formula;
        Identifier id = registry.getKey(f);
        MutableComponent name = Component.translatableWithFallback(f.result().unwrapKey().orElseThrow().identifier().toLanguageKey("mxt.pill"),
                f.result().unwrapKey().orElseThrow().identifier().toString());
        player.sendSystemMessage(Component.translatable("cofire.journal.page", page + 1, count, name).withColor(0xffdc83));
        if (search) player.sendSystemMessage(Component.translatable("cofire.index.role", sample.getHoverName(),
                ComponentUtils.formatList(selected.roles, c -> c)));
        if (search && ItemMatcher.matches(f, sample)) {
            if (ItemMatcher.find(registry, sample).orElse(null) != f)
                player.sendSystemMessage(Component.translatable("cofire.assay.priority"));
            else player.sendSystemMessage(HerbAssessment.main(player, f, sample).message());
        }
        if (search && ItemMatcher.matches(f.auxiliary(), sample)) {
            HerbAssessment.Auxiliary assessment = HerbAssessment.auxiliary(player, f, sample, 1);
            player.sendSystemMessage(assessment.message());
            if (assessment.clash()) player.sendSystemMessage(f.remedyText(id));
        }
        player.sendSystemMessage(f.hintText(id));
        CraftJournal.Trials trials = CraftJournal.of(player).trials(id);
        if (!trials.lastHeat().isEmpty())
            player.sendSystemMessage(HeatReading.summary("cofire.journal.last_heat", trials.lastHeat()));
        if (!trials.lastSuccess().isEmpty() && !trials.lastSuccess().equals(trials.lastHeat()))
            player.sendSystemMessage(HeatReading.summary("cofire.journal.last_success", trials.lastSuccess()));
        MutableComponent line = Component.translatable("cofire.journal.trials", trials.successes(), trials.failures());
        if (trials.successes() > 0 || trials.failures() > 0) {
            for (int step : new int[]{1, 2, 6}) {
                if (step == 1 && f.coolFirst() || step == 6 && f.catalyst().isEmpty()) continue;
                Formula.Window w = f.window(step);
                String key = switch (step) {
                    case 1 -> "cofire.journal.stage1";
                    case 2 -> "cofire.journal.stage2";
                    default -> "cofire.journal.stage6";
                };
                line.append(Component.translatable(key, w.low(), w.high()));
            }
        }
        player.sendSystemMessage(line.append(Component.translatable("cofire.journal.condense", f.minimum(), f.maximum())));
        player.sendSystemMessage(Component.translatable(search ? "cofire.index.reset" : "cofire.index.help").withColor(0xa8bcbf));
    }
}
