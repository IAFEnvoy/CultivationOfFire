package com.iafenvoy.cofire.item;

import com.iafenvoy.cofire.talisman.RainLamp;
import com.iafenvoy.cofire.world.WorldAccess;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.NonNull;

import static com.iafenvoy.cofire.registry.CofireDataComponents.EMBER_UNTIL;

public final class FlameGuard extends Item {
    public FlameGuard(Properties props) {
        super(props);
    }

    private static boolean extinguish(ItemStack stack, ServerLevel world, Entity carrier) {
        Long until = stack.get(EMBER_UNTIL.get());
        if (until == null || !carrier.isInWater() && world.getGameTime() < until) return false;
        stack.remove(EMBER_UNTIL.get());
        stack.remove(DataComponents.ENCHANTMENT_GLINT_OVERRIDE);
        stack.set(DataComponents.MAX_STACK_SIZE, 64);
        if (carrier instanceof ServerPlayer p) p.sendSystemMessage(Component.translatable("cofire.guard.out"), true);
        return true;
    }

    @Override
    public void inventoryTick(@NonNull ItemStack stack, @NonNull ServerLevel level, @NonNull Entity carrier, EquipmentSlot slot) {
        extinguish(stack, level, carrier);
    }

    @Override
    public boolean onEntityItemUpdate(@NonNull ItemStack stack, ItemEntity drop) {
        if (drop.level() instanceof ServerLevel level) extinguish(stack, level, drop);
        return false;
    }

    public static boolean ready(Player p) {
        ItemStack held = p.getMainHandItem();
        if (!(p.level() instanceof ServerLevel level) || extinguish(held, level, p)) return false;
        if (held.has(EMBER_UNTIL.get())) return true;
        p.sendSystemMessage(Component.translatable("cofire.guard.empty"));
        return false;
    }

    @Override
    public @NonNull InteractionResult useOn(UseOnContext ctx) {
        BlockPos at = ctx.getClickedPos();
        BlockState state = ctx.getLevel().getBlockState(at);
        if (!(state.getBlock() instanceof CampfireBlock) || ctx.getHand() != InteractionHand.MAIN_HAND)
            return InteractionResult.PASS;
        if (ctx.getLevel().isClientSide()) return InteractionResult.SUCCESS;
        if (!(ctx.getPlayer() instanceof ServerPlayer p) || !p.isAlive() || p.isSpectator() || !p.mayBuild()
                || !p.isWithinBlockInteractionRange(at, 0)) return InteractionResult.FAIL;
        ServerLevel level = p.level();
        ItemStack stack = ctx.getItemInHand();
        if (stack.has(EMBER_UNTIL.get()) || !state.getValue(CampfireBlock.LIT)) return RainLamp.kindle(p, at);
        if (p.isInWater() || !WorldAccess.allows(level, p, at, FormationProtection.Action.INTERACT, FormationProtection.Action.ITEM_USE)
                || !level.setBlockAndUpdate(at, state.setValue(CampfireBlock.LIT, false)))
            return InteractionResult.FAIL;
        ItemStack spare = stack.getCount() > 1 ? stack.split(stack.getCount() - 1) : ItemStack.EMPTY;
        stack.set(EMBER_UNTIL.get(), level.getGameTime() + 600);
        stack.set(DataComponents.MAX_STACK_SIZE, 1);
        stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        p.getInventory().placeItemBackInInventory(spare, false);
        p.sendSystemMessage(Component.translatable("cofire.guard.take"), true);
        return InteractionResult.SUCCESS;
    }
}
