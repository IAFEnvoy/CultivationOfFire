package com.iafenvoy.cofiretest;

import com.iafenvoy.cofire.cultivation.DailyAura;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.mxt.attachment.CultivationAttachment;
import com.iafenvoy.mxt.attachment.TribulationAttachment;
import com.iafenvoy.mxt.data.Tribulation;
import com.iafenvoy.mxt.data.aura.Aura;
import com.iafenvoy.mxt.data.cultivation.Cultivation;
import com.iafenvoy.mxt.data.cultivation.RealmStage;
import com.iafenvoy.mxt.registry.MxtAttachments;
import com.iafenvoy.mxt.registry.MxtResourceKeys;
import com.iafenvoy.mxt.runtime.cultivation.CultivationMethodService;
import com.iafenvoy.mxt.runtime.cultivation.CultivationModeService;
import com.iafenvoy.mxt.runtime.cultivation.CultivationService;
import com.iafenvoy.mxt.runtime.tribulation.TribulationService;
import com.iafenvoy.mxt.runtime.world.AuraResult;
import com.iafenvoy.mxt.runtime.world.AuraService;
import com.iafenvoy.saturn.attachment.ResourceHolderAttachment;
import com.iafenvoy.saturn.data.resource.Resource;
import com.iafenvoy.saturn.registry.SaturnAttachments;
import com.iafenvoy.saturn.util.formula.FormulaContext;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.ServerAdvancementManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;

import java.util.*;

import static net.minecraft.world.InteractionHand.MAIN_HAND;
import static net.minecraft.world.InteractionHand.OFF_HAND;

/**
 * Advance the method clock, never the player's realm, progress or qi.
 */
public final class NaturalCultivationTests {
    static void run(GameTestHelper helper) {
        verify(helper.getLevel(), helper.absolutePos(new BlockPos(2, 2, 2)));
        helper.succeed();
    }

    public static void verify(ServerLevel world, BlockPos pos) {
        TestSession session = TestSession.scribe(world, pos);
        ServerPlayer player = session.player();
        ServerAdvancementManager advancements = world.getServer().getAdvancements();
        player.getAdvancements().reload(advancements);
        try {
            ResourceKey<Recipe<?>> rough = ResourceKey.create(Registries.RECIPE,
                    Identifier.parse("cofire:rough_0"));
            check(!player.getRecipeBook().contains(rough), "rough recipe before ore");
            CriteriaTriggers.INVENTORY_CHANGED.trigger(player, player.getInventory(),
                    new ItemStack(CofireItems.ORE_SLAG.get()));
            check(player.getRecipeBook().contains(rough), "ore tag unlocks rough recipe");
            ItemStack paper = craft(world, 3, Items.SUGAR_CANE, Items.SUGAR_CANE, Items.SUGAR_CANE);
            check(paper.is(Items.PAPER) && paper.getCount() == 3, "paper");
            ItemStack book = craft(world, 2, paper.getItem(), paper.getItem(), paper.getItem(), Items.LEATHER);
            ItemStack manual = craft(world, 2, book.getItem(), smelt(world, Items.OAK_LOG));
            check(manual.is(CofireItems.MANUAL.get()), "manual");
            Item iron = smelt(world, Items.RAW_IRON);
            ItemStack ringing = craft(world, 3, iron, iron, Items.AMETHYST_SHARD);
            check(ringing.is(CofireItems.IRON.get()) && ringing.getCount() == 2, "ringing iron");
            ItemStack gold = craft(world, 3, Collections.nCopies(9, smelt(world, Items.RAW_GOLD)).toArray(Item[]::new));
            check(gold.is(Items.GOLD_BLOCK), "gold block");
            player.setItemInHand(MAIN_HAND, manual);
            Runnable use = () -> manual.getItem().use(world, player, MAIN_HAND);
            CultivationAttachment spirit = player.getData(MxtAttachments.CULTIVATION);
            ResourceHolderAttachment wallet = player.getData(SaturnAttachments.RESOURCE_HOLDER);
            Holder.Reference<Aura> aura = DailyAura.find(player).orElseThrow();
            Holder<Resource> resource = aura.value().resource();
            AuraResult zone = AuraService.getPositionAura(world, player.blockPosition());
            check(spirit.realmStage(aura) == null && spirit.cultivationProgress(aura) == 0 && wallet.get(resource) == 0, "fresh player");
            record Step(String realm, int progress, int qi, ItemStack offering) {
            }
            for (Step step : new Step[]{
                    new Step("lianqi", 10, 0, new ItemStack(Items.AMETHYST_SHARD)),
                    new Step("zhuji", 120, 20, ringing),
                    new Step("jindan", 240, 35, gold),
                    new Step("yuanying", 480, 45, new ItemStack(Items.ENDER_PEARL)),
                    new Step("huashen", 840, 55, new ItemStack(Items.BLAZE_ROD)),
                    new Step("heti", 600, 60, new ItemStack(Items.GHAST_TEAR)),
                    new Step("dongxu", 720, 65, new ItemStack(Items.ECHO_SHARD)),
                    new Step("hedao", 1800, 80, new ItemStack(Items.DRAGON_BREATH)),
                    new Step("dujie", 2400, 90, new ItemStack(Items.NETHER_STAR))}) {
                Holder<RealmStage> previous = spirit.realmStage(aura);
                player.setShiftKeyDown(false);
                use.run();
                Holder<Cultivation> method = spirit.cultivation().orElseThrow();
                int ticks = 0;
                int fullAt = 0;
                double qiAtFull = 0;
                long start = world.getGameTime();
                for (; spirit.cultivationProgress(aura) < step.progress || wallet.get(resource) < step.qi; ticks++) {
                    if (!spirit.cultivating() || ticks >= 96000)
                        throw new IllegalStateException("Stalled at " + step.realm + " progress=" + spirit.cultivationProgress(aura)
                                + " qi=" + wallet.get(resource) + " ticks=" + ticks);
                    FormulaContext context = FormulaContext.of(player);
                    CultivationMethodService.tick(player, spirit, wallet, zone, method, method.value(), start + ticks + 1,
                            context, () -> method.value().tickCondition().test(player, context));
                    if (fullAt == 0 && spirit.cultivationProgress(aura) >= step.progress) {
                        fullAt = ticks + 1;
                        qiAtFull = wallet.get(resource);
                        if (qiAtFull < step.qi) {
                            int held = step.offering.getCount();
                            player.setItemInHand(OFF_HAND, step.offering);
                            use.run();
                            player.setShiftKeyDown(true);
                            use.run();
                            check(!spirit.cultivating() && spirit.realmStage(aura) == previous
                                    && spirit.cultivationProgress(aura) == step.progress && wallet.get(resource) == qiAtFull
                                    && player.getOffhandItem().getCount() == held, "early breakthrough " + step.realm);
                            player.setShiftKeyDown(false);
                            use.run();
                            check(spirit.cultivating(), "resume " + step.realm);
                        }
                    }
                }
                double before = wallet.get(resource);
                int count = step.offering.getCount();
                player.setItemInHand(OFF_HAND, step.offering);
                player.setShiftKeyDown(true);
                use.run();
                check(spirit.cultivating() && spirit.realmStage(aura) == previous && wallet.get(resource) == before
                        && step.offering.getCount() == count, "active payment " + step.realm);
                player.setShiftKeyDown(false);
                use.run();
                player.setItemInHand(OFF_HAND, ItemStack.EMPTY);
                player.setShiftKeyDown(true);
                use.run();
                CultivationService.BreakthroughPreview blocked = CultivationService.preview(player, aura, FormulaContext.of(player));
                check(blocked.failure().isPresent() && blocked.costs().stream().flatMap(cost -> cost.items().stream())
                        .anyMatch(item -> item.item().create().is(step.offering.getItem()) && item.amount().equals("1"))
                        && spirit.realmStage(aura) == previous && spirit.cultivationProgress(aura) == step.progress
                        && wallet.get(resource) == before, "missing offering " + step.realm + " " + blocked);
                player.setItemInHand(OFF_HAND, step.offering);
                CultivationService.BreakthroughPreview status = CultivationService.preview(player, aura, FormulaContext.of(player));
                Identifier target = Identifier.parse("cofire:" + step.realm);
                check(!spirit.cultivating() && target.equals(status.nextRealm()) && status.failure().isEmpty()
                        && status.progress() == step.progress, "preview " + status);
                player.setShiftKeyDown(true);
                use.run();
                if (step.realm.equals("dujie")) {
                    check(spirit.realmStage(aura) == previous && wallet.get(resource) == before
                            && spirit.cultivationProgress(aura) == step.progress && player.getOffhandItem().getCount() == count
                            && player.getData(MxtAttachments.TRIBULATION).tribulation().isEmpty(), "unwarded final trial");
                    System.out.println("COFIRE_TRIAL ward=missing ticks=" + ticks + " qi=" + before + " progress=" + step.progress);
                    player.setItemInHand(OFF_HAND, ItemStack.EMPTY);
                    break;
                }
                check(spirit.realmStage(aura) != null && spirit.realmStage(aura).is(target)
                        && spirit.cultivationProgress(aura) == 0 && player.getOffhandItem().getCount() == count - 1
                        && Math.abs(before - wallet.get(resource) - step.qi) < 1e-6, "payment " + step.realm);
                AdvancementHolder goal = advancements.get(Identifier.parse("cofire:guide/realm_" + step.realm));
                check(goal != null && player.getAdvancements().getOrStartProgress(goal).isDone(), "advancement " + target);
                System.out.printf(Locale.ROOT, "COFIRE_ROUTE realm=%s ticks=%d progress=%d qi=%.3f after=%.3f fullAt=%d qiAtFull=%.3f%n",
                        step.realm, ticks, step.progress, before, wallet.get(resource), fullAt, qiAtFull);
                player.setItemInHand(OFF_HAND, ItemStack.EMPTY);
                if (!step.realm.equals("yuanying")) continue;
                TribulationAttachment trial = player.getData(MxtAttachments.TRIBULATION);
                Holder<Tribulation> thunder = trial.tribulation().orElseThrow();
                Holder<RealmStage> realm = spirit.realmStage(aura);
                double paidBalance = wallet.get(resource);
                int elapsed = 0, hits = 0;
                while (trial.tribulation().isPresent() && elapsed < 240) {
                    // This accelerated clock does not tick the player between lightning strikes.
                    if (player.invulnerableTime > 0) player.invulnerableTime--;
                    float health = player.getHealth();
                    TribulationService.tick(player, trial, thunder,
                            world.getGameTime() + ++elapsed, FormulaContext.of(player));
                    if (player.getHealth() < health) hits++;
                }
                System.out.println("COFIRE_THUNDER ticks=" + elapsed + " hits=" + hits + " health=" + player.getHealth());
                check(trial.tribulation().isEmpty() && player.isAlive() && hits == 3
                        && realm.equals(spirit.realmStage(aura)) && wallet.get(resource) == paidBalance, "yuanying thunder");
                Optional<Holder.Reference<Cultivation>> fixture = player.registryAccess().lookupOrThrow(MxtResourceKeys.CULTIVATION)
                        .get(Identifier.parse("cofire_test:separate"));
                if (fixture.isEmpty()) continue; // The integration pack exercises its own second method.
                Holder.Reference<Cultivation> other = fixture.get();
                double retained = wallet.get(resource), savedProgress = spirit.cultivationProgress(aura);
                CultivationModeService.startNamed(player, other);
                player.setShiftKeyDown(false);
                use.run();
                player.setShiftKeyDown(true);
                use.run();
                for (int tick = 1; tick <= 100; tick++)
                    CultivationMethodService.tick(player, spirit, wallet, zone, other, other.value(),
                            world.getGameTime() + tick, FormulaContext.of(player), () -> true);
                check(spirit.cultivating() && spirit.cultivation().orElseThrow().equals(other)
                        && !CultivationMethodService.handlesNaturalRegeneration(player, aura)
                        && wallet.get(resource) == retained && spirit.cultivationProgress(aura) == savedProgress, "shared method drain");
                CultivationModeService.stopIfCultivating(player);
                System.out.printf(Locale.ROOT, "COFIRE_OTHER_METHOD ticks=100 qi=%.3f progress=%.3f%n", retained, savedProgress);
            }
        } finally {
            player.getAdvancements().stopListening();
            session.channel().finishAndReleaseAll();
        }
    }

    static void firstRealm(ServerPlayer player, ItemStack shard, ItemStack charcoal) {
        ServerLevel level = player.level();
        Holder.Reference<Aura> aura = DailyAura.find(player).orElseThrow();
        CultivationAttachment spirit = player.getData(MxtAttachments.CULTIVATION);
        ResourceHolderAttachment wallet = player.getData(SaturnAttachments.RESOURCE_HOLDER);
        Holder<Resource> qi = aura.value().resource();
        AuraResult zone = AuraService.getPositionAura(level, player.blockPosition());
        CraftingInput grid = CraftingInput.of(2, 1, List.of(Items.BOOK.getDefaultInstance(), charcoal));
        ItemStack manual = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level).orElseThrow().value().assemble(grid);
        check(manual.is(CofireItems.MANUAL.get()) && spirit.realmStage(aura) == null && wallet.get(qi) == 0, "field start");
        player.setItemInHand(MAIN_HAND, manual);
        player.setItemInHand(OFF_HAND, ItemStack.EMPTY);
        Runnable use = () -> manual.getItem().use(level, player, MAIN_HAND);
        long start = level.getGameTime();
        int ticks = 0;
        for (int stage = 0; stage < 2; stage++) {
            player.setShiftKeyDown(false);
            use.run();
            Holder<Cultivation> method = spirit.cultivation().orElseThrow();
            while (stage == 0 ? spirit.cultivationProgress(aura) < 10 : wallet.get(qi) < 21) {
                check(spirit.cultivating() && ++ticks < 24000, "field cultivation stalled " + ticks + " qi=" + wallet.get(qi));
                FormulaContext ctx = FormulaContext.of(player);
                CultivationMethodService.tick(player, spirit, wallet, zone, method, method.value(), start + ticks, ctx,
                        () -> method.value().tickCondition().test(player, ctx));
            }
            use.run();
            check(!spirit.cultivating(), "field stop");
            if (stage == 0) {
                player.setItemInHand(OFF_HAND, shard);
                player.setShiftKeyDown(true);
                use.run();
                check(player.getOffhandItem().isEmpty() && spirit.realmStage(aura) != null, "field breakthrough");
                System.out.println("FIELD_LIANQI ticks=" + ticks + " qi=" + wallet.get(qi));
            }
        }
        System.out.println("FIELD_QI totalTicks=" + ticks + " qi=" + wallet.get(qi));
    }

    private static Item smelt(ServerLevel level, Item raw) {
        SingleRecipeInput input = new SingleRecipeInput(new ItemStack(raw));
        return level.getServer().getRecipeManager().getRecipeFor(RecipeType.SMELTING, input, level)
                .orElseThrow(() -> new IllegalStateException("Cannot smelt " + raw)).value().assemble(input).getItem();
    }

    private static ItemStack craft(ServerLevel level, int width, Item... parts) {
        CraftingInput input = CraftingInput.of(width, parts.length / width, Arrays.stream(parts).map(ItemStack::new).toList());
        return level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
                .orElseThrow(() -> new IllegalStateException("Cannot craft " + input)).value().assemble(input);
    }

    private static void check(boolean condition, String reason) {
        if (!condition) throw new IllegalStateException("Natural cultivation · " + reason);
    }
}
