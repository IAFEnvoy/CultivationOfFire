package com.iafenvoy.cofire.crafting;

import com.iafenvoy.cofire.registry.CofireDataComponents;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.cofire.registry.tag.CofireItemTags;
import com.iafenvoy.cofire.talisman.RainLamp;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.NonNull;

import java.util.Optional;

/**
 * A bucket supplies twelve measures. Ground pigment cannot be recovered as raw material.
 */
public final class Inkstone extends Block {
    private static final IntegerProperty WATER = IntegerProperty.create("measures", 0, 12);
    private static final BooleanProperty SMOKE = BooleanProperty.create("smoke_ink");
    private static final BooleanProperty READY = BooleanProperty.create("ground");

    public static InteractionResult adjust(ServerLevel level, BlockPos pos, Player player, ItemStack paper) {
        if (player.isSpectator() || player.getMainHandItem() != paper || !player.isWithinBlockInteractionRange(pos, 0)
                || PaperStock.lookup(level.registryAccess(), paper).isEmpty()) return InteractionResult.FAIL;
        int grade = paper.getOrDefault(CofireDataComponents.DILUTION.get(), 0);
        BlockState state = level.getBlockState(pos);
        if (player.getOffhandItem().isEmpty()) {
            if (grade >= 1) return tell(player, "cofire.inkstone.thin");
            int water = state.getValue(WATER);
            if (water < 1) return tell(player, "cofire.inkstone.water");
            if (!level.setBlockAndUpdate(pos, state.setValue(WATER, water - 1))) return InteractionResult.FAIL;
            grade++;
        } else if (player.getOffhandItem().is(CofireItems.BRUSH.get())) {
            if (grade <= -1) return tell(player, "cofire.inkstone.thick");
            boolean lit = false;
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos near = pos.relative(side);
                if (level.isLoaded(near) && RainLamp.active(level, near) != null) {
                    lit = true;
                    break;
                }
            }
            if (!lit) return tell(player, "cofire.inkstone.lamp");
            grade--;
        } else return tell(player, "cofire.inkstone.adjust");
        paper.set(CofireDataComponents.DILUTION.get(), grade);
        level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, .5f, 1.2f);
        return tell(player, (grade < 0 ? "cofire.inkstone.dark" : grade > 0 ? "cofire.inkstone.light" : "cofire.inkstone.normal"));
    }

    private static InteractionResult tell(Player player, String text) {
        player.sendSystemMessage(Component.translatable(text));
        return InteractionResult.SUCCESS;
    }

    public Inkstone(Properties properties) {
        super(properties);
        this.registerDefaultState(this.defaultBlockState().setValue(WATER, 0).setValue(READY, false).setValue(SMOKE, false));
    }

    public static final MapCodec<Inkstone> CODEC = simpleCodec(Inkstone::new);

    @Override
    protected @NonNull MapCodec<Inkstone> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(WATER, READY, SMOKE);
    }

    @Override
    protected @NonNull InteractionResult useItemOn(@NonNull ItemStack stack, @NonNull BlockState state, @NonNull Level level, @NonNull BlockPos pos,
                                                   @NonNull Player player, @NonNull InteractionHand hand, @NonNull BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
        if (!player.mayBuild() || !server.mayInteract(player, pos) || player.isSpectator())
            return InteractionResult.FAIL;
        int water = state.getValue(WATER);
        boolean ready = state.getValue(READY);
        if (stack.is(Items.WATER_BUCKET)) {
            if (water == 0 && stack.getCount() == 1 && server.setBlockAndUpdate(pos, state.setValue(WATER, 12))) {
                if (!player.hasInfiniteMaterials()) player.setItemInHand(hand, Items.BUCKET.getDefaultInstance());
                server.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, .65F, 1);
                water = 12;
            }
        } else if ((stack.is(CofireItemTags.CINNABAR) || stack.is(CofireItems.SIG_INK.get())) && !ready && water > 0) {
            if (server.setBlockAndUpdate(pos, state.setValue(WATER, water - 1).setValue(READY, true).setValue(SMOKE, stack.is(CofireItems.SIG_INK.get())))) {
                stack.consume(1, player);
                server.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, .5F, 1.4F);
                water--;
                ready = true;
            }
        } else if (ready && !stack.isEmpty()) {
            Optional<ItemStack> inked = PaperStock.dip(server.registryAccess(), stack);
            if (inked.isEmpty()) {
                player.sendSystemMessage(Component.translatable("cofire.inkstone.source"));
                return InteractionResult.SUCCESS;
            }
            if (stack.getCount() != 1) {
                player.sendSystemMessage(Component.translatable("cofire.inkstone.paper"));
                return InteractionResult.SUCCESS;
            }
            if (server.setBlockAndUpdate(pos, state.setValue(READY, false).setValue(SMOKE, false))) {
                if (state.getValue(SMOKE)) inked.get().set(CofireDataComponents.SMOKE_INK.get(), true);
                player.setItemInHand(hand, inked.get());
                PaperStock stock = PaperStock.lookup(server.registryAccess(), inked.get()).orElseThrow();
                player.sendSystemMessage(Component.translatable(state.getValue(SMOKE) ? "cofire.inkstone.smoke" : "cofire.inkstone.red", stock.limit(inked.get())));
                server.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, .7F, 1);
                ready = false;
            }
        }
        player.sendSystemMessage(Component.translatable(ready ? "cofire.inkstone.ready" :
                water == 0 ? "cofire.inkstone.fill" : "cofire.inkstone.mix", water));
        return InteractionResult.SUCCESS;
    }
}
