package com.iafenvoy.cofiretest;

import com.iafenvoy.cofire.cultivation.RealmAccess;
import com.iafenvoy.cofire.registry.CofireCreativeTabs;
import com.iafenvoy.cofire.registry.CofireDataComponents;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.cofire.registry.CofireResourceKeys;
import com.iafenvoy.mxt.attachment.CultivationAttachment;
import com.iafenvoy.mxt.attachment.TechniqueAttachment;
import com.iafenvoy.mxt.data.cultivation.RealmStage;
import com.iafenvoy.mxt.data.cultivation.Technique;
import com.iafenvoy.mxt.data.progression.Progression;
import com.iafenvoy.mxt.registry.MxtAttachments;
import com.iafenvoy.mxt.registry.MxtDataComponents;
import com.iafenvoy.mxt.registry.MxtResourceKeys;
import com.iafenvoy.mxt.runtime.cultivation.TechniqueService;
import com.iafenvoy.mxt.runtime.progression.ProgressionService;
import com.iafenvoy.saturn.data.ability.Ability;
import com.iafenvoy.saturn.util.formula.FormulaContext;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.*;

final class CatalogChecks {
    static void verify(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FakePlayer student = new FakePlayer(level,
                new GameProfile(UUID.randomUUID(), "ArtStudent"));
        CultivationAttachment cultivation = student.getData(MxtAttachments.CULTIVATION);
        TechniqueAttachment study = student.getData(MxtAttachments.TECHNIQUE);
        Registry<RealmStage> ranks = level.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE);
        Registry<Technique> techniques = level.registryAccess().lookupOrThrow(MxtResourceKeys.TECHNIQUE);
        List<String> manuals = List.of("torch", "school_script", "school_forge", "school_alchemy", "school_body", "school_sword", "school_heal", "school_thunder", "school_balance", "school_ward");
        // Order matters for the first two manuals.
        for (String id : manuals) {
            Technique technique = techniques.getOrThrow(ResourceKey.create(MxtResourceKeys.TECHNIQUE, Identifier.parse("cofire:" + id))).value();
            String[] spec = switch (id) {
                case "torch" -> new String[]{"lianqi", "cofire:ringing_iron", "charcoal", "flint"};
                case "school_script" -> new String[]{"zhuji", "cofire:brush", "paper", "ink_sac"};
                case "school_forge" -> new String[]{"zhuji", "cofire:ringing_iron", "iron_ingot", "charcoal"};
                case "school_alchemy" -> new String[]{"jindan", "blaze_powder", "glass_bottle", "gold_ingot"};
                case "school_body" -> new String[]{"jindan", "shield", "stone", "gold_ingot"};
                case "school_sword" -> new String[]{"yuanying", "iron_sword", "ender_pearl", "prismarine_shard"};
                case "school_heal" -> new String[]{"huashen", "ghast_tear", "honey_bottle", "poppy"};
                case "school_balance" ->
                        new String[]{"dongxu", "honey_bottle", "glistering_melon_slice", "golden_carrot"};
                case "school_ward" -> new String[]{"hedao", "shield", "magma_cream", "echo_shard"};
                case "school_thunder" -> new String[]{"heti", "cofire:bolt_glass", "lightning_rod", "lightning_rod"};
                default -> throw new AssertionError(id);
            };
            ArrayList<ItemStack> input = new ArrayList<>();
            input.add(Items.BOOK.getDefaultInstance());
            for (int i = 1; i < 4; i++)
                input.add(BuiltInRegistries.ITEM.getOptional(Identifier.parse(spec[i])).orElseThrow().getDefaultInstance());
            CraftingInput grid = CraftingInput.of(2, 2, input);
            ItemStack book = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level)
                    .orElseThrow(() -> new IllegalStateException("Manual recipe " + id)).value().assemble(grid);
            Holder<Technique> written = book.get(MxtDataComponents.TECHNIQUE);
            if (written == null || written.value() != technique || book.getCount() != 1)
                throw new IllegalStateException("Manual output " + id);
            Holder.Reference<RealmStage> required = ranks.getOrThrow(ResourceKey.create(MxtResourceKeys.REALM_STAGE, Identifier.parse("cofire:" + spec[0])));
            // The same student starts untrained, then attempts the second manual at the previous realm.
            if (id.equals("torch") && RealmAccess.atLeast(student, required))
                throw new IllegalStateException("Uninitiated access");
            if (id.equals("school_script") || id.equals("school_balance") || id.equals("school_ward")) {
                TechniqueService.learn(student, study, written, FormulaContext.of(student));
                if (study.learnedTechniques().contains(written)) throw new IllegalStateException("Below gate " + id);
            }
            cultivation.setRealmStage(required);
            if (id.equals("school_script") && (!RealmAccess.atLeast(student, required)
                    || !RealmAccess.atLeastRank(student, 2) || RealmAccess.atLeastRank(student, 3)))
                throw new IllegalStateException("Realm rank " + id);
            TechniqueService.learn(student, study, written,
                    FormulaContext.of(student));
            if (!study.learnedTechniques().contains(written)) throw new IllegalStateException("Cannot learn " + id);
            Holder<Progression> step = technique.entryLevel().orElseThrow();
            for (int rank = 1; rank <= 5; rank++) {
                List<Holder<Ability>> moves = ProgressionService.grantedAbilities(technique, step, level.registryAccess());
                int expected = 1 + (rank >= 2 && !id.equals("torch") ? 1 : 0) + (rank == 5 ? 1 : 0);
                if (moves.size() != expected || moves.stream().anyMatch(a -> !a.isBound()))
                    throw new IllegalStateException("Missing technique moves " + id + " rank " + rank);
                if (rank < 5) step = step.value().next().orElseThrow();
            }
        }
        if (study.learnedTechniques().size() != manuals.size()) throw new IllegalStateException("Manual coexistence");
        HashSet<Item> seen = new HashSet<>();
        Collection<DeferredHolder<CreativeModeTab, ? extends CreativeModeTab>> tabs = CofireCreativeTabs.REGISTRY.getEntries();
        if (tabs.size() != 9) throw new IllegalStateException("Tab count " + tabs.size());
        for (DeferredHolder<CreativeModeTab, ? extends CreativeModeTab> entry : tabs) {
            CreativeModeTab tab = entry.get();
            if (tab.getIconItem().isEmpty()) throw new IllegalStateException("Missing icon " + entry.getId());
            tab.buildContents(new CreativeModeTab.ItemDisplayParameters(
                    level.enabledFeatures(), false, level.registryAccess()));
            if (tab.getDisplayItems().isEmpty()) throw new IllegalStateException("Empty tab " + entry.getId());
            if (tab == CofireCreativeTabs.FLAMES.get()) {
                seen.add(CofireItems.FLAME_EGG.get());
                HashSet<Identifier> ids = new HashSet<>();
                for (ItemStack stack : tab.getDisplayItems()) {
                    Identifier key = stack.get(CofireDataComponents.FLAME.get());
                    if (key == null || !ids.add(key) || !stack.is(CofireItems.FLAME_EGG.get()))
                        throw new IllegalStateException("Invalid flame egg " + stack);
                }
                if (!ids.equals(level.registryAccess().lookupOrThrow(CofireResourceKeys.FLAME).keySet()))
                    throw new IllegalStateException("Incomplete flame tab");
                continue;
            }
            for (ItemStack stack : tab.getDisplayItems())
                if (!seen.add(stack.getItem())) throw new IllegalStateException("Duplicate creative entry " + stack);
        }
        for (Item item : BuiltInRegistries.ITEM) {
            Identifier id = BuiltInRegistries.ITEM.getKey(item);
            if (id.getNamespace().equals("cofire") && (!seen.contains(item) || id.getPath().contains("/")))
                throw new IllegalStateException("Missing or nested item " + id);
        }
        helper.succeed();
    }
}
