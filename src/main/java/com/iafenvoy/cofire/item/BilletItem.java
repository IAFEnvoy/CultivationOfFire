package com.iafenvoy.cofire.item;

import com.iafenvoy.cofire.crafting.Workshop;
import com.iafenvoy.cofire.forge.*;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.cofire.registry.CofireResourceKeys;
import com.iafenvoy.cofire.talisman.RainLamp;
import com.iafenvoy.cofire.world.Flame;
import com.iafenvoy.cofire.world.FlameGift;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.NonNull;

import java.util.function.Consumer;

import static com.iafenvoy.cofire.forge.Forge.Move.*;
import static com.iafenvoy.cofire.registry.CofireDataComponents.*;

public class BilletItem extends Item {
    @Override
    public void inventoryTick(@NonNull ItemStack stack, @NonNull ServerLevel level,
                              @NonNull Entity entity, EquipmentSlot slot) {
        if (entity instanceof ServerPlayer holder && holder.getMainHandItem() == stack)
            ForgeTime.tick(level, stack);
        if (entity instanceof ServerPlayer smith && smith.getOffhandItem() == stack
                && smith.getMainHandItem().is(CofireItems.SPLIT_TONGS.get())
                && !stack.has(COOLING.get()) && level.getGameTime() % 20 == 0) {
            Forge state = stack.get(STATE.get());
            Identifier id = stack.get(PLAN.get());
            ForgePlan plan = id == null ? null : level.registryAccess().lookupOrThrow(CofireResourceKeys.FORGE_PLAN).getValue(id);
            if (state != null && plan != null && state.peak() > 20 && !state.sealed() && !state.burnt()) {
                Forge next = state.second(Forge.Zone.ALL, Forge.Wind.CLOSED, plan.capacity(), plan.max());
                stack.set(STATE.get(), next);
                smith.sendSystemMessage(Component.translatable("cofire.tongs.lift", next.peak()), true);
            }
        }
        if (entity instanceof ServerPlayer player && stack.has(COOLING.get()))
            Quench.advance(stack, level, false, player.getMainHandItem() == stack ? player : null);
    }

    public BilletItem(Properties properties) {
        super(properties);
    }

    @Override
    public @NonNull InteractionResult onItemUseFirst(@NonNull ItemStack held, UseOnContext ctx) {
        Player player = ctx.getPlayer();
        if (player == null) return InteractionResult.PASS;
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        BlockState block = level.getBlockState(pos);
        ItemStack stack = ctx.getItemInHand();
        Forge current = stack.get(STATE.get());
        if (current == null || stack.getCount() != 1) return InteractionResult.FAIL;
        boolean back = player.isShiftKeyDown();
        Forge.Move move;
        if (RainLamp.lit(block)) move = HEAT;
        else if (block.is(Blocks.BLAST_FURNACE) || block.is(Blocks.FURNACE))
            move = back ? RELIEVE : HEAT;
        else if (block.is(Blocks.WATER_CAULDRON) || block.is(Blocks.CAULDRON)) {
            if (ctx.getHand() != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
            if (!level.isClientSide()) Quench.start(player, stack, pos, player.getOffhandItem(), false);
            return InteractionResult.SUCCESS;
        } else if (block.is(Blocks.SMITHING_TABLE)) move = back ? SEAL : TEST;
        else if (block.is(BlockTags.ANVIL)) {
            double x = ctx.getClickLocation().x - pos.getX();
            move = x < 0.35 ? (back ? RETURN_LEFT : PRESS_LEFT) : x > 0.65 ? (back ? RETURN_RIGHT : PRESS_RIGHT) : WELD;
        } else return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        return operate(ctx, stack, current, move, result -> player.setItemInHand(ctx.getHand(), result));
    }

    public static InteractionResult operate(UseOnContext ctx, ItemStack stack, Forge current, Forge.Move move, Consumer<ItemStack> commit) {
        Level level = ctx.getLevel();
        Player player = ctx.getPlayer();
        Identifier id = stack.get(PLAN.get());
        ForgePlan plan = id == null ? null : level.registryAccess().lookupOrThrow(CofireResourceKeys.FORGE_PLAN)
                .get(ResourceKey.create(CofireResourceKeys.FORGE_PLAN, id)).map(Holder::value).orElse(null);
        if (plan == null) {
            player.sendSystemMessage(Component.translatable("cofire.billet.missing"));
            return InteractionResult.FAIL;
        }
        if (!ForgeTime.canShape(player, stack, current, move))
            return InteractionResult.SUCCESS;
        int step = plan.step();
        if (move == HEAT && RainLamp.lit(level.getBlockState(ctx.getClickedPos()))) {
            Flame flame = RainLamp.active(level, ctx.getClickedPos());
            if (flame == null) return InteractionResult.FAIL;
            int margin = FlameGift.atLamp(player, ctx.getClickedPos(), FlameGift.Kind.TEMPER);
            boolean gentle = margin > 0 && player.isShiftKeyDown();
            if (!gentle && flame.steady() && current.heat() >= plan.min()) move = RELIEVE;
            else {
                step += flame.boost();
                // The standard 100-degree step and 20-degree cooling otherwise skip small tolerances.
                if (gentle) step = Math.min(step, step * 3 / 5 + margin);
                // The same heat step reaches all three sections, including a hotter end.
                int remaining = plan.max() - current.peak();
                if (remaining > 0 && step > remaining && step - remaining <= margin) step = remaining;
            }
        }
        Forge next = current.apply(move, plan.min(), plan.max(), step);
        if (move == HEAT && !current.equals(next)) stack.remove(COOLING.get());
        if (move == TEST && plan.practice() && level.getBlockState(ctx.getClickedPos()).is(Blocks.SMITHING_TABLE)) {
            ProofStand.knead(stack, player);
            return InteractionResult.SUCCESS;
        }
        if (move == TEST) {
            player.sendSystemMessage(Component.translatable("cofire.billet.test"));
            return InteractionResult.SUCCESS;
        }
        if (!stack.has(BATCH.get())) {
            MutableComponent intro = plan.practice() ? Component.translatable("cofire.billet.practice") : Component.empty();
            player.sendSystemMessage(intro.append(Component.translatable("cofire.billet.range", plan.min(), plan.max())));
        }
        if (!next.equals(current)) Workshop.begin(stack);
        stack.set(STATE.get(), next);
        MutableComponent shape = next.welded() ? Component.translatable("cofire.billet.blade", next.tip(), 18 - next.tip() - next.heel(), next.heel())
                : Component.translatable("cofire.bench.volume", next.left(), next.right());
        if (next.sealed()) shape.append(Component.translatable("cofire.billet.divided"));
        String hint = next.burnt() ? "cofire.billet.burnt" : next.cracks() == 2 ? "cofire.billet.broken" :
                next.sealed() ? "cofire.billet.ready" : next.stress() != 0 ? "cofire.billet.anneal" :
                        next.peak() < 60 && !next.welded() && next.left() > 0 ? "cofire.billet.divide" :
                                next.coldest() < plan.min() ? "cofire.billet.cold" : next.peak() > plan.max() ? "cofire.billet.hot" :
                                        next.welded() ? "cofire.billet.profile" : "cofire.billet.weld";
        player.sendSystemMessage(Component.translatable("cofire.billet.status", shape, next.west(), next.heat(),
                next.east(), next.secondsLeft(), ForgeText.strain(next.strain()), next.cracks()));
        if (plan.practice() && !next.strain().equals(current.strain()))
            player.sendSystemMessage(Component.translatable("cofire.billet.turn", ForgeText.bend(next.strain())));
        if (next.equals(current) || current.heat() < plan.min() && next.heat() >= plan.min() || next.peak() < 60 || next.cracks() > 0)
            player.sendSystemMessage(Component.translatable(hint));
        return InteractionResult.SUCCESS;
    }
}

