package com.iafenvoy.cofire.crafting;

import com.iafenvoy.cofire.block.StillShapes;
import com.iafenvoy.cofire.item.PaperItem;
import com.iafenvoy.cofire.item.WindBag;
import com.iafenvoy.cofire.registry.CofireBlockEntities;
import com.iafenvoy.cofire.registry.CofireBlocks;
import com.iafenvoy.cofire.registry.CofireDataComponents;
import com.iafenvoy.cofire.registry.CofireItems;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.NonNull;

import java.util.UUID;

public final class ScriptDesk extends BaseEntityBlock {
    @Override
    protected @NonNull VoxelShape getShape(@NonNull BlockState state, @NonNull BlockGetter level, @NonNull BlockPos pos, @NonNull CollisionContext context) {
        return StillShapes.desk(limit(state) > 3, state.getValue(PAPER), state.getValue(PEN));
    }

    private static final BooleanProperty PAPER = BooleanProperty.create("paper");
    private static final BooleanProperty PEN = BooleanProperty.create("pen");

    public ScriptDesk(Properties properties) {
        super(properties);
        this.registerDefaultState(this.defaultBlockState().setValue(PAPER, false).setValue(PEN, false));
    }

    public static ScriptDesk wide(Properties properties) {
        return new ScriptDesk(properties.noOcclusion().strength(2.5F).sound(SoundType.WOOD)
                .pushReaction(PushReaction.BLOCK));
    }

    public static int limit(BlockState state) {
        return state.is(CofireBlocks.TIANYAN_DESK.get()) ? 9 : state.is(CofireBlocks.LINGWEN_DESK.get()) ? 6 : 3;
    }

    public static int reach(BlockState state) {
        return limit(state) > 3 ? 2 : 1;
    }

    // A wing shared by two centres must never dispatch a click to an arbitrary owner.
    public static BlockPos center(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof Wing)) return table(state) ? pos : null;
        BlockPos found = null;
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 0, 1))) {
            if (!level.hasChunkAt(at) || limit(level.getBlockState(at)) == 3) continue;
            if (found != null) return null;
            found = at.immutable();
        }
        return found;
    }

    public static boolean formed(Level level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) return false;
        BlockState state = level.getBlockState(pos);
        if (limit(state) == 3) return table(state);
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-2, 0, -2), pos.offset(2, 0, 2))) {
            if (at.equals(pos)) continue;
            if (!level.hasChunkAt(at)) return false;
            BlockState neighbor = level.getBlockState(at);
            if (Math.abs(at.getX() - pos.getX()) <= 1 && Math.abs(at.getZ() - pos.getZ()) <= 1) {
                if (!(neighbor.getBlock() instanceof Wing)) return false;
            } else if (limit(neighbor) > 3) return false;
        }
        return true;
    }

    public static final class Wing extends Block {
        @Override
        protected @NonNull VoxelShape getShape(@NonNull BlockState state, @NonNull BlockGetter level, @NonNull BlockPos pos, @NonNull CollisionContext context) {
            return StillShapes.DESK_WING;
        }

        public static final MapCodec<Wing> CODEC = simpleCodec(Wing::new);

        @Override
        protected @NonNull MapCodec<Wing> codec() {
            return CODEC;
        }

        public Wing(Properties props) {
            super(props.noOcclusion().strength(2).sound(SoundType.WOOD));
        }

        @Override
        protected @NonNull InteractionResult useItemOn(@NonNull ItemStack stack, @NonNull BlockState state, @NonNull Level level, @NonNull BlockPos pos,
                                                       @NonNull Player player, @NonNull InteractionHand hand, @NonNull BlockHitResult hit) {
            if (hand != InteractionHand.MAIN_HAND || stack.getItem() instanceof WindBag) return InteractionResult.PASS;
            return this.useWithoutItem(state, level, pos, player, hit);
        }

        @Override
        protected @NonNull InteractionResult useWithoutItem(@NonNull BlockState state, @NonNull Level level, @NonNull BlockPos pos, @NonNull Player player, @NonNull BlockHitResult hit) {
            BlockPos at = center(level, pos);
            if (at == null) return InteractionResult.PASS;
            return interact(level, at, player, hit);
        }
    }

    public static boolean table(BlockState state) {
        return state.is(Blocks.CARTOGRAPHY_TABLE) || state.getBlock() instanceof ScriptDesk;
    }

    public static final MapCodec<ScriptDesk> CODEC = simpleCodec(ScriptDesk::new);

    @Override
    protected @NonNull MapCodec<ScriptDesk> codec() {
        return CODEC;
    }

    @Override
    protected @NonNull RenderShape getRenderShape(@NonNull BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PAPER, PEN);
    }

    @Override
    public BlockEntity newBlockEntity(@NonNull BlockPos pos, @NonNull BlockState state) {
        return new Desk(pos, state);
    }

    @Override
    protected @NonNull InteractionResult useItemOn(ItemStack stack, @NonNull BlockState state, @NonNull Level level, @NonNull BlockPos pos,
                                                   @NonNull Player player, @NonNull InteractionHand hand, @NonNull BlockHitResult hit) {
        if (stack.getItem() instanceof WindBag) return InteractionResult.PASS;
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        return this.useWithoutItem(state, level, pos, player, hit);
    }

    @Override
    protected @NonNull InteractionResult useWithoutItem(@NonNull BlockState state, @NonNull Level level, @NonNull BlockPos pos, @NonNull Player player, @NonNull BlockHitResult hit) {
        return interact(level, pos, player, hit);
    }

    private static InteractionResult interact(Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server && player.mayBuild() && !player.isSpectator() && server.mayInteract(player, pos)
                && server.mayInteract(player, hit.getBlockPos()) && server.getBlockEntity(pos) instanceof Desk desk) {
            if (!formed(server, pos) && (hit.getDirection() == Direction.UP || !player.getMainHandItem().isEmpty()))
                player.sendSystemMessage(Component.translatable("cofire.desk.incomplete"));
            else desk.use(server, player, hit);
        }
        return InteractionResult.SUCCESS;
    }

    public static final class Desk extends BlockEntity {
        private ItemStack paper = ItemStack.EMPTY, pen = ItemStack.EMPTY;
        private UUID owner;
        private int selected;

        public int grid() {
            int max = limit(this.getBlockState());
            return this.selected == 3 || this.selected == 6 && max >= 6 ? this.selected : max;
        }

        public boolean penLoaded() {
            return !this.pen.isEmpty();
        }

        public Desk(BlockPos pos, BlockState state) {
            super(CofireBlockEntities.DESK.get(), pos, state);
        }

        public boolean ownedBy(Player player) {
            return player.getUUID().equals(this.owner);
        }

        public ItemStack sheet() {
            return this.paper;
        }

        private boolean owesTip() {
            return !this.paper.isEmpty() && !this.pen.isEmpty() && !this.paper.has(CofireDataComponents.BRUSH_PAID.get())
                    && !this.paper.getOrDefault(CofireDataComponents.INK.get(), "").isEmpty();
        }

        private void payTip(ServerLevel world, Player player) {
            if (!this.paper.isEmpty()) this.paper.set(CofireDataComponents.BRUSH_PAID.get(), true);
            this.pen.hurtAndBreak(1, world, null, item -> {
            });
            if (player != null) player.sendSystemMessage(Component.translatable("cofire.desk.tips",
                    this.pen.isEmpty() ? 0 : this.pen.getMaxDamage() - this.pen.getDamageValue()));
        }

        private void use(ServerLevel world, Player player, BlockHitResult hit) {
            if (this.owner != null && !this.owner.equals(player.getUUID())) {
                player.sendSystemMessage(Component.translatable("cofire.bench.other"));
                return;
            }
            ItemStack held = player.getMainHandItem();
            if (held.isEmpty() && this.owner == null && player.isShiftKeyDown() && limit(this.getBlockState()) > 3) {
                this.selected = this.grid() == 3 ? limit(this.getBlockState()) : this.grid() - 3;
                player.sendSystemMessage(Component.translatable("cofire.desk.grid", this.grid(), this.grid()));
            } else if (!held.isEmpty()) {
                if (held.is(CofireItems.BRUSH.get()) && this.pen.isEmpty()) this.pen = held.split(1);
                else if (this.paper.isEmpty() && held.getItem() instanceof PaperItem && PaperStock.lookup(world.registryAccess(), held).isPresent()
                        && !Workshop.settled(world, held)) {
                    String path = held.getOrDefault(CofireDataComponents.INK.get(), "");
                    if (!path.isEmpty() && ScriptGrid.size(path) != this.grid()) {
                        player.sendSystemMessage(Component.translatable("cofire.desk.grid", this.grid(), this.grid()));
                        return;
                    }
                    this.paper = held.split(1);
                } else {
                    player.sendSystemMessage(Component.translatable("cofire.desk.load"));
                    return;
                }
                this.owner = player.getUUID();
                player.sendSystemMessage(Component.translatable("cofire.desk.help"));
            } else if (hit.getDirection() != Direction.UP && this.owner != null) {
                if (!this.paper.isEmpty()) {
                    if (this.owesTip()) this.payTip(world, player);
                    player.setItemInHand(InteractionHand.MAIN_HAND, this.paper);
                    this.paper = ItemStack.EMPTY;
                } else {
                    player.setItemInHand(InteractionHand.MAIN_HAND, this.pen);
                    this.pen = ItemStack.EMPTY;
                }
            } else if (this.paper.getItem() instanceof PaperItem item && !this.pen.isEmpty()) {
                boolean started = this.owesTip();
                // Project the model's paper surface and wings onto the logical drawing plane.
                Vec3 center = this.worldPosition.getCenter();
                Vec3 offset = hit.getLocation().subtract(center);
                int width = limit(this.getBlockState()) > 3 ? 3 : 1;
                hit = new BlockHitResult(center.add(offset.x / width, .5, offset.z / width),
                        Direction.UP, this.worldPosition, false);
                item.draw(new UseOnContext(player, InteractionHand.MAIN_HAND, hit), this.paper, this.pen);
                if (started && this.paper.isEmpty() && !this.pen.isEmpty()) this.payTip(world, player);
            } else {
                player.sendSystemMessage(Component.translatable("cofire.desk.load"));
                return;
            }
            if (this.paper.isEmpty() && this.pen.isEmpty()) this.owner = null;
            this.setChanged();
            BlockState state = this.getBlockState();
            BlockState next = state.setValue(PAPER, !this.paper.isEmpty()).setValue(PEN, !this.pen.isEmpty());
            if (next != state) world.setBlock(this.worldPosition, next, UPDATE_CLIENTS);
            else world.sendBlockUpdated(this.worldPosition, state, state, UPDATE_CLIENTS);
        }

        @Override
        protected void saveAdditional(@NonNull ValueOutput out) {
            super.saveAdditional(out);
            out.putInt("grid", this.grid());
            out.store("paper", ItemStack.OPTIONAL_CODEC, this.paper);
            out.store("pen", ItemStack.OPTIONAL_CODEC, this.pen);
            if (this.owner != null) out.store("owner", UUIDUtil.CODEC, this.owner);
        }

        @Override
        protected void loadAdditional(@NonNull ValueInput in) {
            super.loadAdditional(in);
            this.selected = in.getIntOr("grid", 0);
            this.paper = in.read("paper", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
            this.pen = in.read("pen", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
            this.owner = in.read("owner", UUIDUtil.CODEC).orElse(null);
        }

        @Override
        public ClientboundBlockEntityDataPacket getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }

        @Override
        public @NonNull CompoundTag getUpdateTag(HolderLookup.@NonNull Provider registries) {
            return this.saveWithoutMetadata(registries);
        }

        @Override
        public void preRemoveSideEffects(@NonNull BlockPos pos, @NonNull BlockState state) {
            if (this.level instanceof ServerLevel server) {
                if (this.owesTip()) this.payTip(server, null);
                popResource(server, pos, this.paper);
                popResource(server, pos, this.pen);
                this.paper = this.pen = ItemStack.EMPTY;
            }
            super.preRemoveSideEffects(pos, state);
        }
    }
}
