package com.iafenvoy.cofire.block;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import org.jspecify.annotations.NonNull;

import java.util.List;

public final class VeinBlock extends Block {
    public enum Tool {
        PICK1(Items.WOODEN_PICKAXE, Items.GOLDEN_PICKAXE, Items.COPPER_PICKAXE, Items.STONE_PICKAXE, Items.IRON_PICKAXE, Items.DIAMOND_PICKAXE, Items.NETHERITE_PICKAXE),
        PICK2(Items.STONE_PICKAXE, Items.COPPER_PICKAXE, Items.IRON_PICKAXE, Items.DIAMOND_PICKAXE, Items.NETHERITE_PICKAXE),
        PICK3(Items.IRON_PICKAXE, Items.DIAMOND_PICKAXE, Items.NETHERITE_PICKAXE),
        AXE1(Items.WOODEN_AXE, Items.GOLDEN_AXE, Items.COPPER_AXE, Items.STONE_AXE, Items.IRON_AXE, Items.DIAMOND_AXE, Items.NETHERITE_AXE),
        AXE3(Items.IRON_AXE, Items.DIAMOND_AXE, Items.NETHERITE_AXE),
        SHOVEL1(Items.WOODEN_SHOVEL, Items.GOLDEN_SHOVEL, Items.COPPER_SHOVEL, Items.STONE_SHOVEL, Items.IRON_SHOVEL, Items.DIAMOND_SHOVEL, Items.NETHERITE_SHOVEL),
        SHOVEL3(Items.IRON_SHOVEL, Items.DIAMOND_SHOVEL, Items.NETHERITE_SHOVEL),
        SHEARS(Items.SHEARS), BRUSH(Items.BRUSH), STRING(Items.STRING), BOTTLE(Items.GLASS_BOTTLE),
        COMPASS(Items.COMPASS), EMPTY();

        private final List<Item> allowed;

        Tool(Item... items) {
            this.allowed = List.of(items);
        }

        boolean accepts(ItemStack held) {
            return this == EMPTY ? held.isEmpty() : this.allowed.contains(held.getItem());
        }

        public boolean mineable() {
            return this.allowed.size() > 1;
        }

        Component label() {
            if (this == EMPTY) return Component.translatable("cofire.vein.empty");
            Component name = this.allowed.getFirst().getDefaultInstance().getHoverName();
            return this.allowed.size() > 1 ? Component.translatable("cofire.vein.minimum", name) : name;
        }
    }

    private final VeinSite site;
    private final Tool tool;
    private final DeferredItem<Item> product;

    public VeinBlock(Properties properties, Tool tool, VeinSite site, DeferredItem<Item> product) {
        super(properties);
        this.tool = tool;
        this.site = site;
        this.product = product;
    }

    private boolean blocked(Level level, BlockPos pos, Player player) {
        if (this.site.ready(level, pos)) return false;
        if (player instanceof ServerPlayer server)
            server.sendSystemMessage(Component.translatable(this.site.hint()), true);
        return true;
    }

    public static void beforeBreak(BreakBlockEvent event) {
        if (event.getState().getBlock() instanceof VeinBlock vein && !event.getPlayer().isCreative()
                && event.getLevel() instanceof Level level && vein.blocked(level, event.getPos(), event.getPlayer()))
            event.setCanceled(true);
    }

    @Override
    protected @NonNull List<ItemStack> getDrops(@NonNull BlockState state, LootParams.Builder params) {
        BlockPos pos = BlockPos.containing(params.getParameter(LootContextParams.ORIGIN));
        return this.site.ready(params.getLevel(), pos) ? super.getDrops(state, params) : List.of();
    }

    @Override
    protected void attack(@NonNull BlockState state, @NonNull Level level, @NonNull BlockPos pos, @NonNull Player player) {
        if (player instanceof ServerPlayer server && !player.isCreative()
                && (!this.tool.mineable() || !this.tool.accepts(player.getMainHandItem())))
            server.sendSystemMessage(Component.translatable("cofire.vein.hint", this.tool.label()), true);
    }

    @Override
    protected @NonNull InteractionResult useItemOn(@NonNull ItemStack held, @NonNull BlockState state, @NonNull Level level, @NonNull BlockPos pos,
                                                   @NonNull Player player, @NonNull InteractionHand hand, @NonNull BlockHitResult hit) {
        if (!this.tool.accepts(held)) {
            if (player instanceof ServerPlayer server)
                server.sendSystemMessage(Component.translatable("cofire.vein.hint", this.tool.label()), true);
            return InteractionResult.SUCCESS;
        }
        if (!player.mayBuild()) return InteractionResult.FAIL;
        if (this.blocked(level, pos, player)) return InteractionResult.SUCCESS;
        if (!level.isClientSide() && level.getBlockState(pos).is(this) && level.destroyBlock(pos, false, player)) {
            if (!player.isCreative()) {
                if (held.isDamageableItem())
                    held.hurtAndBreak(1, player, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
                else if (this.tool == Tool.STRING || this.tool == Tool.BOTTLE) held.shrink(1);
                ItemStack result = this.product.get().getDefaultInstance();
                player.getInventory().placeItemBackInInventory(result, false);
            }
        }
        return InteractionResult.SUCCESS;
    }
}
