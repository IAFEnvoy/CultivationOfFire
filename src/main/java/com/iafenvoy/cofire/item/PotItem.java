package com.iafenvoy.cofire.item;

import com.iafenvoy.cofire.crafting.*;
import com.iafenvoy.cofire.forge.HeatForecast;
import com.iafenvoy.cofire.registry.CofireDataComponents;
import com.iafenvoy.cofire.registry.CofireResourceKeys;
import com.iafenvoy.cofire.talisman.RainLamp;
import com.iafenvoy.cofire.world.Flame;
import com.iafenvoy.cofire.world.FlameGift;
import com.iafenvoy.mxt.data.artifact.Artifact;
import com.iafenvoy.mxt.data.aura.Aura;
import com.iafenvoy.mxt.data.item.PillComponent;
import com.iafenvoy.mxt.registry.MxtDataComponents;
import com.iafenvoy.mxt.registry.MxtItems;
import com.iafenvoy.mxt.runtime.alchemy.AlchemyHeatService;
import com.iafenvoy.mxt.runtime.artifact.ArtifactService;
import com.iafenvoy.mxt.runtime.item.QualityService;
import com.iafenvoy.saturn.data.cost.CostPayment;
import com.iafenvoy.saturn.data.cost.context.CostContext;
import com.iafenvoy.saturn.runtime.resulting.Result;
import com.iafenvoy.saturn.util.DefinitionText;
import com.iafenvoy.saturn.util.matcher.ItemMatcher;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.NonNull;

import java.lang.ref.WeakReference;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;

import static com.iafenvoy.cofire.crafting.HeatReading.step;

public final class PotItem extends Item {
    private final boolean divided;

    public PotItem(Properties p, boolean divided) {
        super(p);
        this.divided = divided;
    }

    // Only the live, held pot receives heat. Reloading a stack leaves its paid batch intact.
    private record Heating(GlobalPos source, WeakReference<RainLamp.Seed> lamp,
                           Identifier flame, UUID cook, long tick, double temperature,
                           int heldTicks) {
    }

    private final WeakHashMap<ItemStack, Heating> heating = new WeakHashMap<>();

    public static final String AUX = "cofire:aux", REST = "cofire:hold_until", CAP = "cofire:hold_cap", REFED = "cofire:refed";

    public static double limitedHeat(ItemStack pot, long now, double heat) {
        CompoundTag tag = pot.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        long left = tag.getLongOr(REST, 0) - now;
        if (left <= 0 || heat <= 0) return heat;
        double cap = tag.getDoubleOr(CAP, heat);
        return tag.getBooleanOr("cofire:fixed_heat", false) ? cap : Math.min(heat, cap);
    }

    private static void clearBatch(ItemStack pot) {
        CustomData.update(DataComponents.CUSTOM_DATA, pot, t -> {
            t.remove(AUX);
            t.remove(REST);
            t.remove("cofire:fixed_heat");
            t.remove(CAP);
            t.remove(REFED);
        });
        pot.remove(CofireDataComponents.HEAT_TRACE.get());
        pot.remove(CofireDataComponents.GRADE.get());
        pot.remove(CofireDataComponents.FORMULA.get());
        pot.remove(CofireDataComponents.BREW.get());
        pot.remove(CofireDataComponents.BATCH.get());
    }

    private static boolean attended(Heating session, ServerLevel level, ServerPlayer cook) {
        GlobalPos source = session.source();
        long elapsed = level.getGameTime() - session.tick();
        return elapsed >= 0 && elapsed <= 1 && cook.isAlive() && cook.getUUID().equals(session.cook())
                && level.dimension().equals(source.dimension()) && level.isLoaded(source.pos())
                && cook.isWithinBlockInteractionRange(source.pos(), 0) && level.getBlockEntity(source.pos()) == session.lamp().get()
                && RainLamp.activeId(level, source.pos()).filter(session.flame()::equals).isPresent();
    }

    private void startHeating(ItemStack pot, ServerLevel level, UseOnContext ctx, Formula formula, int stage) {
        Player cook = ctx.getPlayer();
        BlockPos pos = ctx.getClickedPos();
        Optional<Identifier> flame = RainLamp.activeId(level, pos);
        if (flame.isEmpty() || !(level.getBlockEntity(pos) instanceof RainLamp.Seed lamp)) return;
        this.heating.put(pot, new Heating(GlobalPos.of(level.dimension(), pos), new WeakReference<>(lamp), flame.get(), cook.getUUID(), level.getGameTime(), 0, 0));
        Formula.Window window = formula.window(stage);
        cook.sendSystemMessage(Component.translatable("cofire.pot.start", step(stage), window.low(), window.high()));
    }

    private static void previewAuxiliary(Player player, Formula formula, ItemStack herb, int grade) {
        if (!ItemMatcher.matches(formula.auxiliary(), herb)) {
            player.sendSystemMessage(Component.translatable("cofire.assay.incompatible"));
            return;
        }
        HerbAssessment.Auxiliary result = HerbAssessment.auxiliary(player, formula, herb, grade);
        player.sendSystemMessage(result.message());
        if (result.clash())
            player.sendSystemMessage(formula.remedyText(player.registryAccess().lookupOrThrow(CofireResourceKeys.FORMULA).getKey(formula)));
    }

    private static boolean canHeat(int stage) {
        return stage == 1 || stage == 2 || stage == 6 || stage == 3;
    }

    private static void scorch(Player cook, Formula formula, int stage, double heat, boolean skipped) {
        Formula.Window window = formula.window(stage);
        MutableComponent next = Component.translatable(skipped ? "cofire.pot.skipped" : "cofire.pot.earlier");
        cook.sendSystemMessage(Component.translatable("cofire.pot.over", step(stage), (int) Math.ceil(heat),
                window.low(), window.high(), next).withColor(0xff986b));

    }

    @Override
    public void inventoryTick(@NonNull ItemStack pot, @NonNull ServerLevel level, @NonNull Entity entity, EquipmentSlot slot) {
        Heating session = this.heating.get(pot);
        if (session == null) return;
        if (!(entity instanceof ServerPlayer cook) || cook.getMainHandItem() != pot || !attended(session, level, cook)
                || !canHeat(pot.getOrDefault(CofireDataComponents.BREW.get(), 0))) {
            this.heating.remove(pot);
            return;
        }
        long now = level.getGameTime();
        if (now == session.tick()) return;
        BlockPos source = session.source().pos();
        Identifier id = pot.get(CofireDataComponents.FORMULA.get());
        Formula formula = id == null ? null : level.registryAccess().lookupOrThrow(CofireResourceKeys.FORMULA).getValue(id);
        double rate = AlchemyHeatService.heatingPerTick(level, source);
        double ceiling = AlchemyHeatService.maxTemperature(level, source);
        if (formula == null || rate <= 0 || ceiling <= 0) {
            this.heating.remove(pot);
            return;
        }
        double temp = Math.min(ceiling, session.temperature() + rate);
        int stage = pot.get(CofireDataComponents.BREW.get());
        Formula.Window window = formula.window(stage);
        int used = session.heldTicks();
        boolean condensing = stage == 3 && this.divided;
        int vesselTicks = condensing ? pot.getOrDefault(CofireDataComponents.STABILITY.get(), 0) : 0;
        int flameTicks = condensing ? FlameGift.atLamp(cook, source, FlameGift.Kind.SIMMER) : 0;
        int reserve = Math.max(0, vesselTicks + flameTicks - used);
        // Hold the last valid temperature only. A skipped window is still a failed batch.
        if (temp > window.high() && reserve > 0 && session.temperature() >= window.low() && session.temperature() <= window.high()) {
            temp = session.temperature();
            used++;
            reserve--;
        }
        if (temp > window.high()) {
            this.heating.remove(pot);
            pot.set(CofireDataComponents.BREW.get(), 5);
            HeatReading.capture(pot, stage, temp, true);
            scorch(cook, formula, stage, temp, session.temperature() < window.low());
            cook.sendSystemMessage(Component.translatable("cofire.pot.burnt"));
            return;
        }
        this.heating.put(pot, new Heating(session.source(), session.lamp(), session.flame(), session.cook(), now, temp, used));
        boolean ready = temp >= window.low();
        if (now % 4 == 0 || ready && (session.temperature() < window.low() || Math.min(ceiling, temp + rate) > window.high())) {
            MutableComponent line = Component.translatable("cofire.pot.meter", step(stage), (int) temp, window.low(), window.high());
            if (used > 0) line.append(Component.translatable("cofire.pot.hold"));
            else {
                if (vesselTicks > 0) line.append(Component.translatable("cofire.pot.vessel", vesselTicks));
                if (flameTicks > 0) line.append(Component.translatable("cofire.pot.flame", flameTicks));
            }
            HeatForecast.Hint hint = HeatForecast.hint(temp, rate, ceiling, window.low(), window.high(), reserve);
            MutableComponent forecast = Component.translatable("cofire.pot." + hint.key(), hint.ticks());
            line.append(" ").append(forecast.withColor(!ready ? 0xffdd88 : temp + rate > window.high() && ceiling > window.high()
                    ? 0xff8866 : 0x83ffc3));
            cook.sendSystemMessage(line, true);
        }
    }

    @Override
    public @NonNull InteractionResult onItemUseFirst(@NonNull ItemStack held, UseOnContext ctx) {
        Player player = ctx.getPlayer();
        if (player == null || ctx.getHand() != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        return this.brew(held, ctx, 0, false);
    }

    // A placed furnace keeps its own vessel and uses the main hand for every ingredient.
    public InteractionResult brew(ItemStack pot, UseOnContext ctx, int capacity, boolean open) {
        return this.brew(pot, ctx, capacity, open, ctx.getPlayer());
    }

    public InteractionResult brew(ItemStack pot, UseOnContext ctx, int capacity, boolean open, Player artisan) {
        Player player = ctx.getPlayer();
        boolean placed = capacity > 0;
        int amount = Math.max(1, capacity);
        BlockState block = ctx.getLevel().getBlockState(ctx.getClickedPos());
        boolean rain = RainLamp.lit(block);
        boolean fire = rain || block.getBlock() instanceof CampfireBlock && block.getValue(CampfireBlock.LIT);
        if (!placed && !fire && !block.is(Blocks.WATER_CAULDRON)) return InteractionResult.PASS;
        if (!(ctx.getLevel() instanceof ServerLevel server)) return InteractionResult.SUCCESS;
        if (!player.mayBuild() || !server.mayInteract(player, ctx.getClickedPos()) || pot.getCount() != 1)
            return InteractionResult.FAIL;
        Flame flame = rain ? RainLamp.active(ctx.getLevel(), ctx.getClickedPos()) : null;
        if (rain && flame == null) return InteractionResult.FAIL;
        double heat = fire ? sourceHeat(server, ctx.getClickedPos(), rain) : 0;
        if (placed) heat = limitedHeat(pot, server.getGameTime(), heat);
        Optional<Holder.Reference<Artifact>> artifact = ArtifactService.definition(ctx.getLevel().registryAccess(), pot);
        if (artifact.isPresent() && !ArtifactService.mayUse(pot, artifact.get(), player.getUUID())) {
            player.sendSystemMessage(Component.translatable("cofire.pot.owner"));
            return InteractionResult.FAIL;
        }
        int stage = pot.getOrDefault(CofireDataComponents.BREW.get(), 0);
        if (Workshop.settled(server, pot)) {
            this.heating.remove(pot);
            clearBatch(pot);
            player.sendSystemMessage(Component.translatable("cofire.pot.settled"));
            return InteractionResult.SUCCESS;
        }
        ItemStack herb = placed ? player.getMainHandItem() : player.getOffhandItem();
        Registry<Formula> registry = ctx.getLevel().registryAccess().lookupOrThrow(CofireResourceKeys.FORMULA);
        Identifier id = pot.get(CofireDataComponents.FORMULA.get());
        Formula formula = id == null ? null : registry.getValue(id);
        if (stage != 0 && formula == null) stage = 5;
        if (placed) {
            boolean cool = stage == 4 || stage == 5 || stage == 7 || stage == 1 && formula.coolFirst();
            boolean needsOpen = stage != 3 && (stage != 1 || cool);
            if (open != needsOpen) {
                player.sendSystemMessage(Component.translatable(needsOpen ? "cofire.ding.open" : "cofire.ding.close"));
                return InteractionResult.SUCCESS;
            }
            if (!cool && !fire) {
                player.sendSystemMessage(Component.translatable("cofire.ding.fire"));
                return InteractionResult.SUCCESS;
            }
            if (cool) {
                fire = false;
                rain = false;
            }
            if ((stage == 0 || stage == 2 || stage == 6 || stage == 7) && !herb.isEmpty() && herb.getCount() < amount) {
                player.sendSystemMessage(Component.translatable("cofire.ding.amount", amount));
                return InteractionResult.SUCCESS;
            }
            if ((stage == 1 || stage == 3) && !herb.isEmpty() && !(stage == 3 && herb.is(Items.CHARCOAL))) {
                player.sendSystemMessage(Component.translatable("cofire.ding.empty"));
                return InteractionResult.SUCCESS;
            }
        }
        boolean preview = stage == 2 && !fire && player.isShiftKeyDown() && !herb.isEmpty();
        if (preview) {
            previewAuxiliary(player, formula, herb, pot.getOrDefault(CofireDataComponents.GRADE.get(), 1));
            return InteractionResult.SUCCESS;
        }
        Heating session = this.heating.get(pot);
        if (session != null && (!canHeat(stage) || !rain || !session.source().pos().equals(ctx.getClickedPos())
                || !(player instanceof ServerPlayer cook) || !attended(session, server, cook))) {
            this.heating.remove(pot);
            session = null;
        }
        if (session != null) {
            heat = session.temperature();
            Formula.Window window = formula.window(stage);
            if (heat < window.low()) {
                player.sendSystemMessage(Component.translatable("cofire.pot.early", step(stage), (int) heat, window.low(), window.high()));
                return InteractionResult.SUCCESS;
            }
            if (heat > window.high()) {
                HeatReading.capture(pot, stage, heat, true);
                scorch(player, formula, stage, heat, false);
                this.heating.remove(pot);
                stage = 5;
            } else if (stage == 3) this.heating.remove(pot);
        } else if (!placed && rain && canHeat(stage) && player.isShiftKeyDown() && !(stage == 1 && formula.coolFirst())) {
            this.startHeating(pot, server, ctx, formula, stage);
            return InteractionResult.SUCCESS;
        }
        if (stage == 7 && (fire || !herb.isEmpty())) {
            Formula.Conflict conflict = formula.conflict().orElse(null);
            if (fire || conflict == null || !ItemMatcher.matches(conflict.remedy(), herb)) {
                player.sendSystemMessage(Component.translatable(placed ? "cofire.ding.stopped" : "cofire.assay.stopped", formula.remedyText(id)));
                return InteractionResult.SUCCESS;
            }
            herb.shrink(amount);
            int grade = pot.getOrDefault(CofireDataComponents.GRADE.get(), 1);
            pot.set(CofireDataComponents.GRADE.get(), Math.max(0, grade - 1));
            stage = formula.catalyst().isEmpty() ? 3 : 6;
        } else if (stage == 5 && rain && flame.rescue() && this.divided && player.isShiftKeyDown() && formula != null) {
            Optional<Holder<Aura>> charge = artifact.stream().flatMap(a -> a.value().spiritCapacity().keySet().stream())
                    .filter(a -> ArtifactService.stored(pot, a) >= 5).findFirst();
            if (charge.isEmpty()) {
                player.sendSystemMessage(Component.translatable("cofire.pot.recover"));
                return InteractionResult.SUCCESS;
            }
            ArtifactService.consumeEnergy(pot, charge.get(), 5);
            pot.set(CofireDataComponents.GRADE.get(), 0);
            stage = 2;
        } else if (stage == 0) {
            formula = ItemMatcher.find(registry, herb).orElse(null);
            if (!fire || formula == null) {
                FormulaIndex.show(player, pot, registry, fire ? ItemStack.EMPTY : herb);
                return InteractionResult.SUCCESS;
            }
            HerbAssessment.Main main = HerbAssessment.main(player, formula, herb);
            if (!main.accepted()) {
                player.sendSystemMessage(main.message());
                return InteractionResult.SUCCESS;
            }
            boolean fresh = main.fresh();
            if (CostPayment.pay(formula.costs(), CostContext.of(player, "cofire:alchemy")) instanceof Result.FailureResult<?>) {
                player.sendSystemMessage(Component.translatable("cofire.assay.cost"));
                return InteractionResult.SUCCESS;
            }
            pot.set(CofireDataComponents.GRADE.get(), fresh ? 2 : 1);
            pot.set(CofireDataComponents.FORMULA.get(), registry.getKey(formula));
            herb.shrink(amount);
            stage = fresh && !formula.coolFirst() ? 2 : 1;
            if (!placed && rain && player.isShiftKeyDown() && !formula.coolFirst()) {
                Workshop.begin(pot);
                pot.set(CofireDataComponents.BREW.get(), stage);
                this.startHeating(pot, server, ctx, formula, stage);
                return InteractionResult.SUCCESS;
            }
        } else if (stage == 1) {
            if (session != null) HeatReading.capture(pot, stage, heat, false);
            stage = fire == formula.coolFirst() ? 5 : 2;
        } else if ((stage == 2 || stage == 6) && fire) {
            if (session != null && player.isShiftKeyDown() && herb.isEmpty()) {
                Inventory inventory = player.getInventory();
                int offset = stage == 2 ? 1 : 2;
                herb = inventory.getItem((inventory.getSelectedSlot() + offset) % 9);
            }
            if (!ItemMatcher.matches(stage == 2 ? formula.auxiliary() : formula.catalyst(), herb)) {
                player.sendSystemMessage(Component.translatable("cofire.assay.mismatch", formula.hintText(id)));
                return InteractionResult.SUCCESS;
            }
            boolean clash = false;
            if (stage == 2) {
                HerbAssessment.Auxiliary assessment = HerbAssessment.auxiliary(player, formula, herb, pot.getOrDefault(CofireDataComponents.GRADE.get(), 1));
                player.sendSystemMessage(assessment.message());
                if (!assessment.accepted()) return InteractionResult.SUCCESS;
                clash = assessment.clash();
                if (placed) {
                    String itemId = BuiltInRegistries.ITEM.getKey(herb.getItem()).toString();
                    CustomData.update(DataComponents.CUSTOM_DATA, pot,
                            t -> t.putString(AUX, itemId));
                }
                if (assessment.upgrade()) pot.set(CofireDataComponents.GRADE.get(), 2);
            }
            herb.shrink(amount);
            player.getInventory().setChanged();
            if (session != null) HeatReading.capture(pot, stage, heat, false);
            if (clash) {
                this.heating.remove(pot);
                stage = 7;
            } else stage = stage == 2 && !formula.catalyst().isEmpty() ? 6 : 3;
        } else if (fire) {
            if (stage == 3) {
                if (heat < formula.minimum() && !rain && herb.is(Items.CHARCOAL)
                        && (!placed || limitedHeat(pot, server.getGameTime(), heat + 100) >= heat + 100)
                        && herb.getCount() >= amount && heat + 100 >= formula.minimum() && heat + 100 <= formula.maximum()) {
                    herb.shrink(amount);
                    heat += 100;
                }
                if (heat < formula.minimum()) {
                    player.sendSystemMessage(Component.translatable("cofire.pot.weak", (int) heat, formula.minimum(), formula.maximum()));
                    return InteractionResult.SUCCESS;
                }
                HeatReading.capture(pot, stage, heat, heat > formula.maximum());
                if (heat > formula.maximum()) scorch(player, formula, stage, heat, false);
                stage = heat > formula.maximum() ? 5 : 4;
                int grade = pot.getOrDefault(CofireDataComponents.GRADE.get(), 1);
                if (stage == 4 && this.divided && grade > 0 && heat >= formula.minimum() + (formula.maximum() - formula.minimum()) * .25
                        && heat <= formula.maximum() - (formula.maximum() - formula.minimum()) * .25)
                    pot.set(CofireDataComponents.GRADE.get(), Math.min(3, grade + 1));
            } else if (stage == 4 && !this.divided && (!rain || !flame.steady())) stage = 5;
        } else {
            if (!herb.isEmpty()) {
                player.sendSystemMessage(Component.translatable(placed ? "cofire.ding.empty" : "cofire.pot.empty"));
                return InteractionResult.SUCCESS;
            }
            ItemStack result = MxtItems.ALCHEMY_DREGS.get().getDefaultInstance();
            if (stage == 4) {
                result = MxtItems.PILL.get().getDefaultInstance();
                result.set(MxtDataComponents.PILL, PillComponent.ofPill(formula.result()));
                if (!formula.grades().isEmpty())
                    QualityService.set(result, formula.grades().get(pot.getOrDefault(CofireDataComponents.GRADE.get(), 1)));
            } else stage = 5;
            if (stage == 4 && amount > 1 && result.getMaxStackSize() < amount
                    && player.getInventory().getNonEquipmentItems().stream().filter(ItemStack::isEmpty).count() < amount) {
                player.sendSystemMessage(Component.translatable("cofire.ding.space"));
                return InteractionResult.SUCCESS;
            }
            UUID batch = Workshop.begin(pot);
            List<HeatReading> trace = pot.getOrDefault(CofireDataComponents.HEAT_TRACE.get(), List.of());
            clearBatch(pot);
            if (stage == 4)
                pot.set(CofireDataComponents.EXPERIENCE.get(), Math.min(10000, pot.getOrDefault(CofireDataComponents.EXPERIENCE.get(), 0) + 1));
            if (placed) {
                boolean stack = stage == 4 && amount > 1 && result.getMaxStackSize() >= amount;
                player.setItemInHand(InteractionHand.MAIN_HAND, stack ? result.copyWithCount(amount) : result);
                if (stage == 4 && amount > 1 && !stack) {
                    ItemStack extra = result.copyWithCount(amount - 1);
                    player.getInventory().placeItemBackInInventory(extra, false);
                }
            } else player.setItemInHand(InteractionHand.OFF_HAND, result);
            UseOnContext credit = artisan == player ? ctx : new UseOnContext(artisan, InteractionHand.MAIN_HAND,
                    new BlockHitResult(ctx.getClickedPos().getCenter(), Direction.UP, ctx.getClickedPos(), false));
            Workshop.finish(credit, Workshop.Craft.ALCHEMY, batch, result, stage == 4, formula == null ? null : id, trace);
            if (formula != null) {
                CraftJournal.Trials trials = CraftJournal.of(artisan).trials(id);
                MutableComponent report = DefinitionText.nameOrId(formula.result()).copy()
                        .append(Component.translatable(stage == 4 ? "cofire.pot.success" : "cofire.pot.failure"))
                        .append(Component.translatable("cofire.pot.record", trials.successes(), trials.failures()));
                if (trials.successes() + trials.failures() == 1)
                    report.append(Component.translatable("cofire.pot.learned"));
                artisan.sendSystemMessage(report);
                if (stage == 5 && !trials.lastSuccess().isEmpty())
                    artisan.sendSystemMessage(HeatReading.summary("cofire.journal.last_success", trials.lastSuccess()));
            }
            return InteractionResult.SUCCESS;
        }
        Workshop.begin(pot);
        pot.set(CofireDataComponents.BREW.get(), stage);
        if (session != null && canHeat(stage)) return InteractionResult.SUCCESS;
        if (placed) {
            player.sendSystemMessage(switch (stage) {
                case 1 -> Component.translatable(formula.coolFirst() ? "cofire.ding.cool" : "cofire.ding.extract");
                case 2, 6 ->
                        Component.translatable("cofire.ding.add", amount, formula.hintText(registry.getKey(formula)));
                case 7 -> Component.translatable("cofire.ding.stopped", formula.remedyText(id));
                case 3 -> Component.translatable("cofire.ding.heat", formula.minimum(), formula.maximum(), (int) heat);
                case 4 -> Component.translatable("cofire.ding.collect");
                default -> Component.translatable("cofire.ding.waste");
            });
            return InteractionResult.SUCCESS;
        }
        player.sendSystemMessage(switch (stage) {
            case 1 -> Component.translatable(formula.coolFirst() ? "cofire.assay.cold" : "cofire.assay.extract");
            case 2 -> Component.translatable("cofire.assay.add", formula.hintText(registry.getKey(formula)));
            case 6 -> Component.translatable("cofire.assay.catalyst", formula.hintText(registry.getKey(formula)));
            case 7 -> Component.translatable("cofire.assay.stopped", formula.remedyText(id));
            case 3 -> Component.translatable("cofire.assay.heat", formula.minimum(), formula.maximum(), (int) heat);
            case 4 -> Component.translatable(this.divided ? "cofire.assay.collect" : "cofire.assay.collect_now");
            default -> Component.translatable("cofire.assay.ruined");
        });
        return InteractionResult.SUCCESS;
    }

    public static double sourceHeat(ServerLevel level, BlockPos source, boolean lamp) {
        double heat = AlchemyHeatService.maxTemperature(level, source);
        return heat <= 0 && !lamp ? 400 : heat;
    }
}
