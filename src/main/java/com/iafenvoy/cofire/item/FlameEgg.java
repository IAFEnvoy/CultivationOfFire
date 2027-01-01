package com.iafenvoy.cofire.item;

import com.iafenvoy.cofire.registry.CofireDataComponents;
import com.iafenvoy.cofire.registry.CofireEntityTypes;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.cofire.world.Flame;
import com.iafenvoy.cofire.world.FloatingFlame;
import com.iafenvoy.cofire.world.WorldAccess;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.context.UseOnContext;
import org.jspecify.annotations.NonNull;

import java.util.List;

public final class FlameEgg extends Item {
    public FlameEgg(Properties properties) {
        super(properties);
    }

    public static ItemStack stack(Identifier id, Flame flame) {
        ItemStack stack = CofireItems.FLAME_EGG.get().getDefaultInstance();
        stack.set(CofireDataComponents.FLAME.get(), id);
        stack.set(DataComponents.ITEM_NAME, flame.displayName(id).copy().withColor(flame.color()));
        stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of(), List.of(flame.color())));
        return stack;
    }

    @Override
    public @NonNull InteractionResult useOn(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        if (player == null || !player.isCreative()) return InteractionResult.FAIL;
        if (!(ctx.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        Identifier id = ctx.getItemInHand().get(CofireDataComponents.FLAME.get());
        BlockPos pos = ctx.getClickedPos().relative(ctx.getClickedFace());
        if (id == null || Flame.lookup(level.registryAccess(), id).isEmpty() || !level.isInWorldBounds(pos)
                || !WorldAccess.allows(level, player, pos, FormationProtection.Action.PLACE,
                FormationProtection.Action.ITEM_USE) || !level.getWorldBorder().isWithinBounds(pos))
            return InteractionResult.FAIL;
        FloatingFlame flame = new FloatingFlame(CofireEntityTypes.FLOATING_FLAME.get(), level);
        flame.setFlame(id);
        flame.setPos(pos.getBottomCenter().add(0, .15, 0));
        if (!level.noCollision(flame) || !level.getEntitiesOfClass(FloatingFlame.class, flame.getBoundingBox()).isEmpty())
            return InteractionResult.FAIL;
        if (!level.isEmptyBlock(pos) || !level.addFreshEntity(flame)) return InteractionResult.FAIL;
        return InteractionResult.SUCCESS;
    }
}
