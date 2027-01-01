package com.iafenvoy.cofire.item;

import com.iafenvoy.cofire.crafting.Workshop;
import com.iafenvoy.cofire.forge.OpticPlan;
import com.iafenvoy.cofire.registry.CofireDataComponents;
import com.iafenvoy.cofire.registry.CofireResourceKeys;
import com.iafenvoy.saturn.data.cost.CostPayment;
import com.iafenvoy.saturn.data.cost.context.CostContext;
import com.iafenvoy.saturn.runtime.resulting.Result;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jspecify.annotations.NonNull;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class Optics extends Item {

    public Optics(Properties props) {
        super(props);
    }

    @Override
    public @NonNull InteractionResult onItemUseFirst(@NonNull ItemStack stack, UseOnContext ctx) {
        Player player = ctx.getPlayer();
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        if (player == null || ctx.getHand() != InteractionHand.MAIN_HAND || ctx.getClickedFace() != Direction.UP)
            return InteractionResult.PASS;
        boolean grind = level.getBlockState(pos).is(Blocks.GRINDSTONE);
        if (!grind && !level.getBlockState(pos).is(Blocks.SMITHING_TABLE)) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!player.mayBuild() || !level.mayInteract(player, pos) || stack.getCount() != 1)
            return InteractionResult.FAIL;
        if (Workshop.rejectSettled(ctx)) return InteractionResult.FAIL;
        Identifier key = stack.get(CofireDataComponents.PLAN.get());
        OpticPlan plan = key == null ? null : level.registryAccess().lookupOrThrow(CofireResourceKeys.OPTIC_PLAN).getValue(key);
        if (plan == null) {
            player.sendSystemMessage(Component.translatable("cofire.optics.missing"));
            return InteractionResult.FAIL;
        }
        ArrayList<Integer> height = new ArrayList<>(stack.getOrDefault(CofireDataComponents.SURFACE.get(), plan.blank()));
        for (int n = 0; n < 3; n++)
            if (height.get(n) > plan.blank().get(n) || height.get(n) < plan.target().get(n)) {
                player.sendSystemMessage(Component.translatable("cofire.optics.changed"));
                return InteractionResult.FAIL;
            }
        if (grind) {
            int zone = Math.clamp((int) ((ctx.getClickLocation().x - pos.getX()) * 3), 0, 2);
            int reduction = player.isShiftKeyDown() ? 2 : 1;
            int value = height.get(zone) - reduction;
            if (value < plan.target().get(zone)) return this.finish(ctx, plan.waste().value(), false);
            height.set(zone, value);
            Workshop.begin(stack);
            stack.set(CofireDataComponents.SURFACE.get(), List.copyOf(height));
            level.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, .55F, reduction == 2 ? .7F : 1.3F);
        } else if (height.equals(plan.target())) {
            if (CostPayment.pay(plan.costs(), CostContext.of(player, "cofire:polish")) instanceof Result.FailureResult<?>) {
                player.sendSystemMessage(Component.translatable("cofire.optics.qi"));
                return InteractionResult.SUCCESS;
            }
            return this.finish(ctx, plan.product().value(), true);
        }
        player.sendSystemMessage(Component.translatable("cofire.optics.grind", height.toString(), plan.target().toString()));
        return InteractionResult.SUCCESS;
    }

    private InteractionResult finish(UseOnContext ctx, Item item, boolean ok) {
        UUID batch = Workshop.begin(ctx.getItemInHand());
        ItemStack result = item.getDefaultInstance();
        Player player = ctx.getPlayer();
        player.setItemInHand(ctx.getHand(), result);
        Workshop.finish(ctx, Workshop.Craft.FORGING, batch, result, ok);
        player.sendSystemMessage(ok ? result.getHoverName() : Component.translatable("cofire.optics.broken"));
        return InteractionResult.SUCCESS;
    }

    public static final class Reader extends Item {
        private final boolean sonar;

        public Reader(Properties properties, boolean sonar) {
            super(properties.stacksTo(1));
            this.sonar = sonar;
        }

        @Override
        public @NonNull InteractionResult onItemUseFirst(@NonNull ItemStack stack, UseOnContext ctx) {
            Player player = ctx.getPlayer();
            Level level = ctx.getLevel();
            BlockPos pos = ctx.getClickedPos();
            if (player == null || ctx.getHand() != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            if (player.getCooldowns().isOnCooldown(stack) || !level.mayInteract(player, pos))
                return InteractionResult.FAIL;
            BlockState state = level.getBlockState(pos);
            Component message;
            if (this.sonar) {
                if (!state.isSolidRender()) return InteractionResult.FAIL;
                boolean hollow = false;
                for (int n = 1; n <= 2; n++) {
                    BlockPos sample = pos.relative(ctx.getClickedFace().getOpposite(), n);
                    if (!level.hasChunkAt(sample) || level.isOutsideBuildHeight(sample) || !level.mayInteract(player, sample))
                        return InteractionResult.FAIL;
                    if (level.getBlockState(sample).isAir()) {
                        hollow = true;
                        break;
                    }
                }
                message = Component.translatable(hollow ? "cofire.optics.hollow" : "cofire.optics.solid");
            } else if (level.getBlockEntity(pos) instanceof SignBlockEntity sign) {
                SignText text = sign.getText(sign.isFacingFrontText(player));
                message = Component.translatable(sign.isWaxed() ? "cofire.optics.wax" : "cofire.optics.plain").append(Component.translatable(text.hasGlowingText() ? "cofire.optics.glow" : "cofire.optics.ink"));
            } else if (state.hasProperty(BlockStateProperties.AXIS)) {
                message = Component.translatable("cofire.optics.axis", state.getValue(BlockStateProperties.AXIS).getName());
            } else message = Component.translatable("cofire.optics.none");
            player.getCooldowns().addCooldown(stack, 40);
            player.sendSystemMessage(message);
            return InteractionResult.SUCCESS;
        }
    }
}
