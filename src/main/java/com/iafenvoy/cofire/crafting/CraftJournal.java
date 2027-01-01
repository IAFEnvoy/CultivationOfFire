package com.iafenvoy.cofire.crafting;

import com.iafenvoy.cofire.item.Coldwork;
import com.iafenvoy.cofire.registry.CofireAttachments;
import com.iafenvoy.cofire.registry.CofireDataComponents;
import com.iafenvoy.cofire.registry.CofireResourceKeys;
import com.iafenvoy.cofire.world.TravelFinds;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.*;

/**
 * Server-side knowledge. A lesson never grants a completed craft.
 */
public record CraftJournal(List<Entry> entries, List<UUID> recent, Map<Identifier, Trials> research) {
    public record Trials(int successes, int failures, List<HeatReading> lastHeat, List<HeatReading> lastSuccess) {
        public Trials {
            lastHeat = List.copyOf(lastHeat);
            lastSuccess = List.copyOf(lastSuccess);
        }

        public Trials(int successes, int failures) {
            this(successes, failures, List.of(), List.of());
        }

        public static final Codec<Trials> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(0, 10000).fieldOf("successes").forGetter(Trials::successes),
                Codec.intRange(0, 10000).fieldOf("failures").forGetter(Trials::failures),
                HeatReading.HISTORY.optionalFieldOf("last_heat", List.of()).forGetter(Trials::lastHeat),
                HeatReading.HISTORY.optionalFieldOf("last_success", List.of()).forGetter(Trials::lastSuccess)
        ).apply(i, Trials::new));
    }

    public CraftJournal(List<Entry> entries, List<UUID> recent) {
        this(entries, recent, Map.of());
    }

    public Trials trials(Identifier formula) {
        return this.research.getOrDefault(formula, new Trials(0, 0));
    }

    private CraftJournal trial(Identifier formula, boolean success, List<HeatReading> heat) {
        HashMap<Identifier, Trials> counts = new HashMap<>(this.research);
        Trials old = this.trials(formula);
        counts.put(formula, new Trials(Math.min(10000, old.successes + (success ? 1 : 0)),
                Math.min(10000, old.failures + (success ? 0 : 1)), heat, success && !heat.isEmpty() ? heat : old.lastSuccess));
        return new CraftJournal(this.entries, this.recent, counts);
    }

    public record Entry(Workshop.Craft craft, Identifier design, int successes) {
        public Component displayName() {
            if (this.craft == Workshop.Craft.FORGING)
                return BuiltInRegistries.ITEM.getOptional(this.design)
                        .map(item -> item.getDefaultInstance().getHoverName()).orElseGet(() -> Component.literal(this.design.toString()));
            String prefix = this.craft == Workshop.Craft.ALCHEMY ? "mxt.pill" : "mxt.talisman";
            return Component.translatableWithFallback(this.design.toLanguageKey(prefix), this.design.toString());
        }

        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.comapFlatMap(name -> Arrays.stream(Workshop.Craft.values()).filter(c -> c.name().equals(name)).findFirst()
                        .map(DataResult::success)
                        .orElseGet(() -> DataResult.error(() -> "Unknown craft " + name)), Workshop.Craft::name).fieldOf("craft").forGetter(Entry::craft),
                Identifier.CODEC.fieldOf("design").forGetter(Entry::design),
                Codec.intRange(0, 10000).fieldOf("successes").forGetter(Entry::successes)
        ).apply(i, Entry::new));
    }

    public static final MapCodec<CraftJournal> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Entry.CODEC.listOf().fieldOf("entries").forGetter(CraftJournal::entries),
            UUIDUtil.CODEC.listOf().fieldOf("recent").forGetter(CraftJournal::recent),
            Codec.unboundedMap(Identifier.CODEC, Trials.CODEC).optionalFieldOf("research", Map.of()).forGetter(CraftJournal::research)
    ).apply(i, CraftJournal::new));

    public CraftJournal {
        entries = List.copyOf(entries);
        recent = List.copyOf(recent);
        research = Map.copyOf(research);
    }

    public static CraftJournal of(Player player) {
        return player.getData(CofireAttachments.JOURNAL.get());
    }

    public Optional<Entry> find(Workshop.Craft craft, Identifier id) {
        return this.entries.stream().filter(e -> e.craft == craft && e.design.equals(id)).findFirst();
    }

    private CraftJournal update(Entry entry, List<UUID> batches) {
        ArrayList<Entry> list = new ArrayList<>(this.entries);
        list.removeIf(e -> e.craft == entry.craft && e.design.equals(entry.design));
        list.addFirst(entry);
        return new CraftJournal(list, batches, this.research);
    }

    public static boolean record(Player player, Workshop.Completion event, Identifier formula) {
        return record(player, event, formula, List.of());
    }

    static boolean record(Player player, Workshop.Completion event, Identifier formula, List<HeatReading> heat) {
        CraftJournal journal = of(player);
        if (journal.recent.contains(event.batch())) return false;
        if (formula != null && event.craft() == Workshop.Craft.ALCHEMY)
            journal = journal.trial(formula, event.successful(), heat);
        ArrayList<UUID> batches = new ArrayList<>(journal.recent);
        batches.addFirst(event.batch());
        if (batches.size() > 64) batches.removeLast();
        if (event.successful()) {
            int count = journal.find(event.craft(), event.design()).map(Entry::successes).orElse(0);
            Entry entry = new Entry(event.craft(), event.design(), Math.min(10000, count + 1));
            player.setData(CofireAttachments.JOURNAL.get(), journal.update(entry, batches));
            if (count == 2)
                player.sendSystemMessage(Component.translatable("cofire.journal.mastered", entry.displayName()));
        } else
            player.setData(CofireAttachments.JOURNAL.get(), new CraftJournal(journal.entries, batches, journal.research));
        return true;
    }

    private static void recall(Player player, Entry entry) {
        RegistryAccess registries = player.level().registryAccess();
        switch (entry.craft) {
            case INSCRIPTION -> registries.lookupOrThrow(CofireResourceKeys.SCRIPT_PATTERN).stream()
                    .filter(p -> p.inscription().is(entry.design)).limit(4)
                    .forEach(p -> player.sendSystemMessage(Component.translatable("cofire.journal.strokes", ScriptGrid.display(p.strokes()))));
            case ALCHEMY -> registries.lookupOrThrow(CofireResourceKeys.FORMULA).stream()
                    .filter(f -> f.result().is(entry.design)).limit(4)
                    .forEach(f -> player.sendSystemMessage(f.hintText(registries.lookupOrThrow(CofireResourceKeys.FORMULA).getKey(f))));
            case FORGING -> {
                if (TravelFinds.recall(player, entry.design)) return;
                Optional<Coldwork.Plan> plan = registries.lookupOrThrow(CofireResourceKeys.COLDWORK_PLAN).stream()
                        .filter(p -> p.product().is(entry.design)).findFirst();
                if (plan.isPresent()) {
                    player.sendSystemMessage(plan.get().hint());
                    return;
                }
                if (entry.design.getNamespace().equals("cofire")) {
                    int page = switch (entry.design.getPath()) {
                        case "arms_bank_hook" -> 111;
                        case "arms_spider_bow" -> 113;
                        case "arms_anchor_boots" -> 117;
                        case "arms_peak_chime" -> 121;
                        case "g_silence" -> 123;
                        case "arms_mind_pagoda" -> 125;
                        case "g_rule", "g_staff", "g_watch", "g_comb" -> 129;
                        case "g_wrap", "g_tag" -> 131;
                        default -> 0;
                    };
                    if (page > 0) {
                        String key = "cofire.notes." + page;
                        player.sendSystemMessage(Component.translatable(key + ".title").append(Component.translatable(key + ".body")));
                        return;
                    }
                    if (entry.design.getPath().equals("g_drum")) {
                        player.sendSystemMessage(Component.translatable("cofire.journal.drum"));
                        return;
                    }
                }
                registries.lookupOrThrow(CofireResourceKeys.OPTIC_PLAN).stream()
                        .filter(p -> p.product().is(entry.design)).limit(4)
                        .forEach(p -> player.sendSystemMessage(Component.translatable("cofire.journal.optic", p.blank().toString(), p.target().toString())));
                registries.lookupOrThrow(CofireResourceKeys.FORGE_PLAN).stream()
                        .filter(p -> !p.practice() && p.products().stream().anyMatch(h -> h.is(entry.design))).limit(4)
                        .forEach(p -> {
                            for (int n = 0; n < 4; n++)
                                if (p.products().get(n).is(entry.design)) {
                                    String shape = List.of("cofire.journal.sword", "cofire.journal.knife",
                                            "cofire.journal.pot", "cofire.journal.pan").get(n);
                                    player.sendSystemMessage(Component.translatable(shape, p.min(), p.max()));
                                }
                        });
            }
        }
    }

    public static boolean lecture(Player teacher, Player student) {
        CraftJournal journal = of(student);
        Optional<Entry> next = of(teacher).entries.stream().filter(e -> e.successes >= 3 && journal.find(e.craft, e.design).isEmpty()).findFirst();
        if (next.isEmpty()) return false;
        Entry e = next.get();
        student.setData(CofireAttachments.JOURNAL.get(), journal.update(new Entry(e.craft, e.design, 0), journal.recent));
        student.sendSystemMessage(Component.translatable("cofire.journal.learned", e.displayName()));
        recall(student, e);
        return true;
    }

    public static void study(Player player) {
        ItemStack paper = player.getOffhandItem();
        CraftJournal journal = of(player);
        Entry lesson = paper.get(CofireDataComponents.LESSON.get());
        Component text;
        if (lesson != null && paper.is(Items.PAPER)) {
            recall(player, lesson);
            if (journal.find(lesson.craft, lesson.design).isPresent())
                text = Component.translatable("cofire.journal.known");
            else {
                player.setData(CofireAttachments.JOURNAL.get(), journal.update(new Entry(lesson.craft, lesson.design, 0), journal.recent));
                paper.shrink(1);
                text = Component.translatable("cofire.journal.learned", lesson.displayName());
            }
        } else if (paper.is(Items.PAPER) && paper.getCount() == 1 && ItemStack.matches(paper, Items.PAPER.getDefaultInstance())) {
            Optional<Entry> latest = journal.entries.stream().filter(e -> e.successes >= 3).findFirst();
            if (latest.isEmpty()) text = Component.translatable("cofire.journal.required");
            else {
                Entry entry = latest.get();
                ItemStack copy = Items.PAPER.getDefaultInstance();
                copy.set(CofireDataComponents.LESSON.get(), new Entry(entry.craft, entry.design, 0));
                copy.set(DataComponents.ITEM_NAME, Component.translatable("cofire.journal.lesson", entry.displayName()));
                player.setItemInHand(InteractionHand.OFF_HAND, copy);
                text = Component.translatable("cofire.journal.copied");
            }
        } else if (!paper.isEmpty() && journal.find(Workshop.Craft.FORGING, paper.getItem().builtInRegistryHolder().key().identifier()).isPresent()) {
            Entry entry = journal.find(Workshop.Craft.FORGING, paper.getItem().builtInRegistryHolder().key().identifier()).orElseThrow();
            player.setData(CofireAttachments.JOURNAL.get(), journal.update(entry, journal.recent));
            recall(player, entry);
            text = Component.translatable("cofire.journal.entry", entry.displayName(), entry.successes);
        } else {
            journal.entries.stream().findFirst().ifPresent(e -> recall(player, e));
            journal.entries.stream().limit(8).forEach(e -> player.sendSystemMessage(Component.translatable("cofire.journal.entry", e.displayName(), e.successes)));
            text = Component.translatable("cofire.journal.recent");
        }
        player.sendSystemMessage(text);
    }
}
