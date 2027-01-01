package com.iafenvoy.cofire.item;

import com.iafenvoy.cofire.crafting.Workshop;
import com.iafenvoy.cofire.forge.ForgeQuality;
import com.iafenvoy.cofire.registry.CofireDataComponents;
import com.iafenvoy.cofire.registry.CofireResourceKeys;
import com.iafenvoy.mxt.data.quality.ItemQuality;
import com.iafenvoy.saturn.data.cost.Cost;
import com.iafenvoy.saturn.data.cost.CostPayment;
import com.iafenvoy.saturn.data.cost.builtin.ResourceCost;
import com.iafenvoy.saturn.data.cost.context.CostContext;
import com.iafenvoy.saturn.data.resource.Resource;
import com.iafenvoy.saturn.runtime.resulting.Result;
import com.iafenvoy.saturn.util.formula.NumberProvider;
import com.iafenvoy.saturn.util.formula.number.Constant;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.NonNull;

import java.util.List;
import java.util.UUID;

/**
 * Workpieces retain the paid plan and mechanical settings across transfers and restarts.
 */
public final class Coldwork extends Item {
    public enum Family implements StringRepresentable {
        STRING("string"), HINGE("hinge");
        private final String id;

        Family(String id) {
            this.id = id;
        }

        @Override
        public @NonNull String getSerializedName() {
            return this.id;
        }
    }

    public record Plan(Family family, int seconds, int left, int right, Holder<Item> product, Holder<Item> scrap,
                       List<Cost> costs, List<Holder<ItemQuality>> grades) {
        public static final Codec<Plan> CODEC = RecordCodecBuilder.create(i -> i.group(
                StringRepresentable.fromEnum(Family::values).fieldOf("family").forGetter(Plan::family),
                Codec.intRange(1, 3600).fieldOf("seconds").forGetter(Plan::seconds),
                Codec.intRange(1, 4).fieldOf("left").forGetter(Plan::left),
                Codec.intRange(1, 4).fieldOf("right").forGetter(Plan::right),
                BuiltInRegistries.ITEM.holderByNameCodec().fieldOf("product").forGetter(Plan::product),
                BuiltInRegistries.ITEM.holderByNameCodec().fieldOf("scrap").forGetter(Plan::scrap),
                Cost.LIST_CODEC.optionalFieldOf("costs", List.of()).forGetter(Plan::costs),
                ItemQuality.CODEC.listOf(4, 4).optionalFieldOf("grades", List.of()).forGetter(Plan::grades)
        ).apply(i, Plan::new));

        public Plan {
            costs = List.copyOf(costs);
            grades = List.copyOf(grades);
        }

        public Component hint() {
            Component fee = Component.translatable("cofire.coldwork.variable");
            if (this.costs.isEmpty()) fee = Component.translatable("cofire.coldwork.free");
            else if (this.costs.size() == 1 && this.costs.getFirst() instanceof ResourceCost(
                    Holder<Resource> resource,
                    NumberProvider amount
            )
                    && resource.is(CofireResourceKeys.HEARTH.identifier()) && amount instanceof Constant(
                    double value
            ))
                fee = Component.translatable("cofire.coldwork.qi", value);
            return Component.translatable("cofire.coldwork.plan", this.product.value().getDefaultInstance().getHoverName(),
                    fee, this.left, this.right, this.fitting() / 20.0, this.setting() / 20.0, this.trial() / 20.0, this.repair() / 20.0);
        }

        int fitting() {
            return this.seconds * 6;
        }

        int setting() {
            return this.seconds * 10;
        }

        int trial() {
            return this.seconds * 4;
        }

        int repair() {
            return this.seconds * 2;
        }
    }

    public record Work(int phase, int left, int right, int repairs, long ready) {
        public static final Codec<Work> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(1, 3).fieldOf("phase").forGetter(Work::phase),
                Codec.intRange(0, 4).fieldOf("left").forGetter(Work::left),
                Codec.intRange(0, 4).fieldOf("right").forGetter(Work::right),
                Codec.intRange(0, 2).fieldOf("repairs").forGetter(Work::repairs),
                Codec.LONG.fieldOf("ready").forGetter(Work::ready)
        ).apply(i, Work::new));
    }

    public Coldwork(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static Work inspect(ItemStack stack) {
        return stack.get(CofireDataComponents.COLDWORK.get());
    }

    @Override
    public @NonNull InteractionResult use(@NonNull Level level, @NonNull Player player, @NonNull InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !player.isShiftKeyDown()) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        ItemStack stack = player.getMainHandItem();
        Work work = inspect(stack);
        Plan plan = work == null ? level.registryAccess().lookupOrThrow(CofireResourceKeys.COLDWORK_PLAN)
                .getValue(stack.getItem().builtInRegistryHolder().key().identifier()) : stack.get(CofireDataComponents.COLDWORK_PLAN.get());
        player.sendSystemMessage(plan == null ? Component.translatable("cofire.coldwork.missing") : plan.hint());
        if (work != null && plan != null)
            player.sendSystemMessage(Component.translatable("cofire.coldwork.status", work.phase(), work.left(), work.right(),
                    work.repairs(), Math.max(0, work.ready() - level.getGameTime()) / 20.0));
        return InteractionResult.SUCCESS;
    }

    @Override
    public @NonNull InteractionResult onItemUseFirst(@NonNull ItemStack stack, UseOnContext use) {
        Level level = use.getLevel();
        BlockPos at = use.getClickedPos();
        BlockState block = level.getBlockState(at);
        boolean bench = block.is(Blocks.FLETCHING_TABLE);
        if ((!bench && !block.is(Blocks.SMITHING_TABLE)) || use.getHand() != InteractionHand.MAIN_HAND
                || use.getClickedFace() != Direction.UP || use.getPlayer() == null) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(use.getPlayer() instanceof ServerPlayer player) || player.isSpectator() || !player.mayBuild()
                || !level.mayInteract(player, at) || !player.isWithinBlockInteractionRange(at, 0)
                || stack.getCount() != 1 || player.getMainHandItem() != stack) return InteractionResult.FAIL;
        if (Workshop.rejectSettled(use)) return InteractionResult.FAIL;

        Work work = stack.get(CofireDataComponents.COLDWORK.get());
        Plan plan = stack.get(CofireDataComponents.COLDWORK_PLAN.get());
        double x = use.getClickLocation().x - at.getX() - .5;
        boolean center = Math.abs(x) < .17;
        long now = level.getGameTime();
        if (work == null) {
            if (!bench || !center || player.isShiftKeyDown())
                return tell(player, Component.translatable("cofire.coldwork.center"));
            Identifier id = stack.getItem().builtInRegistryHolder().key().identifier();
            plan = level.registryAccess().lookupOrThrow(CofireResourceKeys.COLDWORK_PLAN).getValue(id);
            if (plan == null) return tell(player, Component.translatable("cofire.coldwork.missing"));
            if (!plan.costs().isEmpty() && CostPayment.pay(plan.costs(), CostContext.of(player, "cofire:coldwork")) instanceof Result.FailureResult<?>)
                return tell(player, Component.translatable("cofire.coldwork.cost"));
            Workshop.begin(stack);
            stack.set(CofireDataComponents.COLDWORK_PLAN.get(), plan);
            stack.set(CofireDataComponents.COLDWORK.get(), new Work(1, 0, 0, 0, now + plan.fitting()));
            return tell(player, Component.translatable("cofire.coldwork.start", plan.fitting()));
        }
        if (plan == null || !stack.has(CofireDataComponents.BATCH.get()))
            return tell(player, Component.translatable("cofire.coldwork.batch"));
        if (bench) {
            if (work.phase() == 3) return tell(player, Component.translatable("cofire.coldwork.test"));
            if (work.phase() == 1 && now < work.ready())
                return tell(player, Component.translatable("cofire.coldwork.align", (work.ready() - now)));
            if (center) return readings(player, plan, work, now);
            int step = player.isShiftKeyDown() ? -1 : 1;
            int left = Math.max(0, work.left() + (x < 0 ? step : 0));
            int right = Math.max(0, work.right() + (x > 0 ? step : 0));
            if (left > 4 || right > 4)
                return settle(use, plan, work, false, plan.family() == Family.STRING ? Component.translatable("cofire.coldwork.snap") : Component.translatable("cofire.coldwork.jam"));
            Work tuned = new Work(2, left, right, work.repairs(), work.phase() == 1 ? now + plan.setting() : work.ready());
            stack.set(CofireDataComponents.COLDWORK.get(), tuned);
            level.playSound(null, at, SoundEvents.TRIPWIRE_CLICK_ON, SoundSource.BLOCKS, .5F, .7F + .15F * (x < 0 ? left : right));
            return readings(player, plan, tuned, now);
        }
        if (!center) return tell(player, Component.translatable("cofire.coldwork.bench"));
        if (work.phase() == 1) return tell(player, Component.translatable("cofire.coldwork.adjust"));
        if (now < work.ready())
            return tell(player, Component.translatable("cofire.coldwork.wait", (work.ready() - now)));
        if (work.phase() == 2) {
            if (!player.isShiftKeyDown())
                return tell(player, plan.family() == Family.STRING ? Component.translatable("cofire.coldwork.draw") : Component.translatable("cofire.coldwork.reset"));
            stack.set(CofireDataComponents.COLDWORK.get(), new Work(3, work.left(), work.right(), work.repairs(), now + plan.trial()));
            return tell(player, Component.translatable("cofire.coldwork.trial", plan.trial()));
        }
        if (player.isShiftKeyDown()) return tell(player, Component.translatable("cofire.coldwork.release"));
        boolean pass = work.left() == plan.left() && work.right() == plan.right();
        if (pass || work.repairs() == 2)
            return settle(use, plan, work, pass, Component.translatable("cofire.coldwork.spent"));
        stack.set(CofireDataComponents.COLDWORK.get(), new Work(2, work.left(), work.right(), work.repairs() + 1, now + plan.repair()));
        return tell(player, plan.family() == Family.STRING ? Component.translatable("cofire.coldwork.uneven") : Component.translatable("cofire.coldwork.stuck"));
    }

    private static InteractionResult readings(ServerPlayer player, Plan plan, Work w, long now) {
        Component axes = plan.family() == Family.STRING ? Component.translatable("cofire.coldwork.string") : Component.translatable("cofire.coldwork.pin");
        return tell(player, Component.translatable("cofire.coldwork.progress", axes, w.left(), w.right(), plan.left(), plan.right(), Math.max(0, w.ready() - now)));
    }

    private static InteractionResult settle(UseOnContext ctx, Plan plan, Work work, boolean pass, Component failure) {
        ItemStack result = (pass ? plan.product() : plan.scrap()).value().getDefaultInstance();
        if (pass) ForgeQuality.apply(result, plan.grades(), 100 - 8 * work.repairs(), 0);
        UUID batch = Workshop.begin(ctx.getItemInHand());
        ctx.getPlayer().setItemInHand(ctx.getHand(), result);
        Workshop.finish(ctx, Workshop.Craft.FORGING, batch, result, pass);
        return tell((ServerPlayer) ctx.getPlayer(), pass ? Component.translatable("cofire.coldwork.success", result.getHoverName()) : Component.translatable("cofire.coldwork.failure", failure));
    }

    private static InteractionResult tell(ServerPlayer player, Component message) {
        player.sendSystemMessage(Component.translatable("cofire.coldwork.title", message), true);
        return InteractionResult.SUCCESS;
    }
}
