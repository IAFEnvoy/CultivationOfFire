package com.iafenvoy.cofire.block;

import com.iafenvoy.cofire.crafting.Workshop;
import com.iafenvoy.cofire.cultivation.StudyStation;
import com.iafenvoy.cofire.registry.CofireBlockEntities;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.cofire.talisman.RainLamp;
import com.iafenvoy.cofire.world.WorldAccess;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.NonNull;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

// Parts 0/2 are the boiler, 1/3 the condenser and 4/5 the feed tank. Facing points from fire to water.
public final class BerryStill extends Block implements EntityBlock {
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 5);
    private static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 3);
    private final int capacity;

    public BerryStill(Properties properties) {
        this(properties, 1);
    }

    public BerryStill(Properties properties, int capacity) {
        super(properties);
        this.capacity = capacity;
        this.registerDefaultState(this.defaultBlockState().setValue(PART, 0).setValue(FACING, Direction.EAST));
    }

    public static final MapCodec<BerryStill> CODEC = simpleCodec(BerryStill::new);

    @Override
    protected @NonNull MapCodec<BerryStill> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART, FACING, STAGE);
    }

    @Override
    protected @NonNull VoxelShape getShape(BlockState state, @NonNull BlockGetter level, @NonNull BlockPos pos, @NonNull CollisionContext context) {
        return StillShapes.get(this.capacity > 1, state.getValue(PART), state.getValue(FACING));
    }

    private static final int[] ACTIVE_PARTS = {0, 1, 4};

    private static BlockPos cell(BlockPos base, Direction facing, int part) {
        return part >= 4 ? base.relative(facing.getOpposite()).above(part - 4) : base.relative(facing, part & 1).above(part >> 1);
    }

    private static BlockPos origin(BlockPos pos, BlockState state) {
        int part = state.getValue(PART);
        return pos.subtract(cell(BlockPos.ZERO, state.getValue(FACING), part));
    }

    private static boolean water(Level level, BlockPos pos) {
        return level.hasChunkAt(pos) && level.getBlockState(pos).is(Blocks.WATER_CAULDRON);
    }

    private static boolean hot(BlockState state) {
        return state.getBlock() instanceof CampfireBlock && state.getValue(CampfireBlock.LIT) || RainLamp.lit(state);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Level level = ctx.getLevel();
        BlockPos base = ctx.getClickedPos();
        Player player = ctx.getPlayer();
        if (player == null) return null;
        BlockState source = level.getBlockState(base.below());
        if (hot(source) || RainLamp.dormant(source)
                || source.getBlock() instanceof CampfireBlock && !source.getValue(CampfireBlock.WATERLOGGED)) {
            Direction face = ctx.getHorizontalDirection().getClockWise();
            for (int n = 0; n < 4; n++, face = face.getClockWise()) {
                if (!water(level, base.relative(face).below())) continue;
                BlockState state = this.defaultBlockState().setValue(FACING, face);
                boolean clear = true;
                for (int i : ACTIVE_PARTS) {
                    BlockPos at = cell(base, face, i);
                    if (!level.hasChunkAt(at) || level.isOutsideBuildHeight(at) || !level.getWorldBorder().isWithinBounds(at)
                            || !level.getBlockState(at).isAir() || !level.mayInteract(player, at)
                            || !player.mayUseItemAt(at, Direction.UP, ctx.getItemInHand())
                            || !level.isUnobstructed(state.setValue(PART, i), at, CollisionContext.of(player))) {
                        clear = false;
                        break;
                    }
                }
                if (clear) return state;
            }
        }
        if (!level.isClientSide()) player.sendSystemMessage(Component.translatable("cofire.still.place"));
        return null;
    }

    @Override
    public void setPlacedBy(Level level, @NonNull BlockPos pos, @NonNull BlockState state, LivingEntity by, @NonNull ItemStack stack) {
        if (level.isClientSide()) return;
        Direction face = state.getValue(FACING);
        for (int i : ACTIVE_PARTS) if (i != 0) level.setBlock(cell(pos, face, i), state.setValue(PART, i), UPDATE_ALL);
    }

    static boolean samePart(BlockState a, BlockState b) {
        return clean(a) == clean(b);
    }

    @Override
    protected @NonNull List<ItemStack> getDrops(@NonNull BlockState state,
                                                LootParams.@NonNull Builder params) {
        return FurnaceRemoval.pending(state, params) ? List.of() : super.getDrops(state, params);
    }

    @Override
    protected void affectNeighborsAfterRemoval(@NonNull BlockState state, @NonNull ServerLevel level, @NonNull BlockPos pos, boolean moved) {
        super.affectNeighborsAfterRemoval(state, level, pos, moved);
        if (level.getBlockState(pos).is(this)) return;
        BlockPos base = origin(pos, state);
        FurnaceRemoval.dismantle(level, base, () -> {
            for (int i = 0; i < 6; i++) {
                BlockPos at = cell(base, state.getValue(FACING), i);
                FurnaceRemoval.removePart(level, base, at, state.setValue(PART, i));
            }
        });
    }

    @Override
    public BlockEntity newBlockEntity(@NonNull BlockPos pos, @NonNull BlockState state) {
        return state.getValue(PART) == 0 ? new Brew(pos, state) : null;
    }

    public static final class Brew extends BlockEntity implements StudyStation {
        private UUID batch, owner, delegate;

        public Brew(BlockPos pos, BlockState state) {
            super(CofireBlockEntities.STILL.get(), pos, state);
        }

        @Override
        public int studyBonus(UUID brewer, long now) {
            if (!brewer.equals(this.owner) || this.batch == null || !(this.level instanceof ServerLevel server))
                return 0;
            BlockState state = this.getBlockState();
            if (state.getValue(PART) != 0 || state.getValue(STAGE) != 2 || Workshop.settled(server, this.batch))
                return 0;
            BlockPos bath = this.worldPosition.relative(state.getValue(FACING)).below();
            return water(server, bath) && hot(server.getBlockState(this.worldPosition.below())) ? 1 : 0;
        }

        private void reset(Player brewer) {
            this.batch = brewer == null ? null : UUID.randomUUID();
            this.owner = brewer == null ? null : brewer.getUUID();
            this.delegate = null;
            this.setChanged();
        }

        private void assign(ServerLevel level, Player player, ItemStack paper) {
            Component name = paper.get(DataComponents.CUSTOM_NAME);
            if (name == null) {
                this.delegate = null;
                player.sendSystemMessage(Component.translatable("cofire.still.revoked"));
            } else {
                Optional<ServerPlayer> target = Workshop.recipient(level, player, name);
                if (target.isEmpty()) return;
                this.delegate = target.get().getUUID();
                target.get().sendSystemMessage(Component.translatable("cofire.still.invited",
                        player.getName(), this.worldPosition.toShortString()));
                player.sendSystemMessage(Component.translatable("cofire.still.granted", target.get().getName()));
            }
            Workshop.assign(level, this.batch, this.delegate);
            this.setChanged();
        }

        @Override
        protected void saveAdditional(@NonNull ValueOutput out) {
            super.saveAdditional(out);
            if (this.batch != null) out.store("batch", UUIDUtil.CODEC, this.batch);
            if (this.owner != null) out.store("owner", UUIDUtil.CODEC, this.owner);
            if (this.delegate != null) out.store("delegate", UUIDUtil.CODEC, this.delegate);
        }

        @Override
        protected void loadAdditional(@NonNull ValueInput in) {
            super.loadAdditional(in);
            this.batch = in.read("batch", UUIDUtil.CODEC).orElse(null);
            this.owner = in.read("owner", UUIDUtil.CODEC).orElse(null);
            this.delegate = in.read("delegate", UUIDUtil.CODEC).orElse(null);
        }
    }

    public record Ports(BlockPos fire, BlockPos water, boolean cold) {
    }

    public static Ports ports(Level level, BlockPos pos, BlockState state, Player player) {
        if (!(level instanceof ServerLevel server)) return null;
        BlockPos base = origin(pos, state);
        Direction dir = state.getValue(FACING);
        for (int i : ACTIVE_PARTS) {
            BlockPos at = cell(base, dir, i);
            if (!level.hasChunkAt(at) || clean(level.getBlockState(at)) != state.setValue(STAGE, 0).setValue(PART, i)
                    || !WorldAccess.allows(server, player, at, FormationProtection.Action.INTERACT, FormationProtection.Action.ITEM_USE))
                return null;
        }
        BlockPos fire = base.below();
        BlockPos bath = fire.relative(dir);
        if (!WorldAccess.allows(server, player, fire, FormationProtection.Action.INTERACT)
                || !WorldAccess.allows(server, player, bath, FormationProtection.Action.INTERACT)) return null;
        return new Ports(fire, bath, state.getValue(PART) == 1 || state.getValue(PART) == 3);
    }

    public static boolean ready(Level level, Ports ports, Player player) {
        if (ports == null || !water(level, ports.water())) {
            player.sendSystemMessage(Component.translatable(ports == null ? "cofire.still.incomplete" : "cofire.still.water"));
            return false;
        }
        if (!ports.cold() && !hot(level.getBlockState(ports.fire()))) {
            player.sendSystemMessage(Component.translatable("cofire.still.fire"));
            return false;
        }
        return true;
    }

    private static BlockState clean(BlockState state) {
        return state.getBlock() instanceof BerryStill ? state.setValue(STAGE, 0) : state;
    }

    @Override
    protected void tick(BlockState state, @NonNull ServerLevel level, @NonNull BlockPos pos, @NonNull RandomSource random) {
        if (state.getValue(PART) != 0 || state.getValue(STAGE) != 2) return;
        BlockPos bath = pos.relative(state.getValue(FACING)).below();
        if (!water(level, bath) || !hot(level.getBlockState(pos.below()))) {
            level.scheduleTick(pos, this, 200);
            return;
        }
        level.setBlockAndUpdate(pos, state.setValue(STAGE, 3));
        level.sendParticles(ParticleTypes.CLOUD, pos.getX() + .5, pos.getY() + 1.8, pos.getZ() + .5, 6, .15, .1, .15, .01);
    }

    @Override
    protected @NonNull InteractionResult useItemOn(@NonNull ItemStack stack, @NonNull BlockState state, @NonNull Level level, @NonNull BlockPos pos, @NonNull Player player, @NonNull InteractionHand hand, @NonNull BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        return this.interact(state, level, pos, player, stack);
    }

    @Override
    protected @NonNull InteractionResult useWithoutItem(@NonNull BlockState state, @NonNull Level level, @NonNull BlockPos pos, @NonNull Player player, @NonNull BlockHitResult hit) {
        return this.interact(state, level, pos, player, ItemStack.EMPTY);
    }

    private InteractionResult interact(BlockState state, Level level, BlockPos pos, Player player, ItemStack stack) {
        if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
        if (!player.isAlive() || !player.mayBuild() || player.isSpectator()) return InteractionResult.FAIL;
        BerryStill.Ports ports = ports(level, pos, state, player);
        if (ports == null) {
            player.sendSystemMessage(Component.translatable("cofire.still.incomplete"));
            return InteractionResult.FAIL;
        }
        BlockPos base = ports.fire().above();
        BlockState core = level.getBlockState(base);
        int stage = core.getValue(STAGE);
        if (!(level.getBlockEntity(base) instanceof Brew brew)) return InteractionResult.FAIL;
        if (stage != 0 && brew.batch != null && Workshop.settled(server, brew.batch)) {
            brew.reset(null);
            level.setBlockAndUpdate(base, core.setValue(STAGE, 0));
            player.sendSystemMessage(Component.translatable("cofire.pot.settled"));
            return InteractionResult.SUCCESS;
        }
        if (RainLamp.igniter(stack)) {
            if (ports.cold()) player.sendSystemMessage(Component.translatable("cofire.core.side"));
            else return RainLamp.kindle(player, ports.fire());
            return InteractionResult.SUCCESS;
        }
        // Pre-ownership worlds can finish their existing public batch.
        if (stage != 0 && brew.owner != null) {
            if (!player.getUUID().equals(brew.owner)) {
                if (!Workshop.delegated(server, brew.batch, brew.delegate, player.getUUID()) || stage != 3 || !ports.cold() || !stack.is(Items.GLASS_BOTTLE)) {
                    player.sendSystemMessage(Component.translatable("cofire.bench.other"));
                    return InteractionResult.SUCCESS;
                }
            } else if (stack.is(Items.PAPER)) {
                brew.assign(server, player, stack);
                return InteractionResult.SUCCESS;
            }
        }
        if (!ready(level, ports, player)) return InteractionResult.SUCCESS;
        if (stage == 3 && ports.cold() && stack.is(Items.GLASS_BOTTLE) && stack.getCount() >= this.capacity) {
            BlockState bath = level.getBlockState(ports.water());
            if (bath.getValue(LayeredCauldronBlock.LEVEL) < this.capacity) {
                player.sendSystemMessage(Component.translatable("cofire.still.refill", this.capacity));
                return InteractionResult.SUCCESS;
            }
            ItemStack wine = new ItemStack(CofireItems.BERRY_WINE.get(), this.capacity);
            Inventory inventory = player.getInventory();
            boolean freesHand = stack.getCount() == this.capacity && !player.hasInfiniteMaterials();
            if (!freesHand && inventory.getFreeSlot() < 0 && inventory.getNonEquipmentItems().stream()
                    .filter(slot -> ItemStack.isSameItemSameComponents(slot, wine))
                    .mapToInt(slot -> slot.getMaxStackSize() - slot.getCount()).sum() < this.capacity) {
                player.sendSystemMessage(Component.translatable("cofire.still.full", this.capacity));
                return InteractionResult.SUCCESS;
            }
            if (brew.batch != null && !Workshop.retire(server, brew.batch)) return InteractionResult.FAIL;
            brew.reset(null);
            level.setBlockAndUpdate(base, core.setValue(STAGE, 0));
            for (int i = 0; i < this.capacity; i++)
                LayeredCauldronBlock.lowerFillLevel(level.getBlockState(ports.water()), level, ports.water());
            stack.consume(this.capacity, player);
            inventory.placeItemBackInInventory(wine, false);
            stage = 0;
        } else if (!ports.cold() && stage < 2 && stack.is(stage == 0 ? Items.WHEAT : Items.SWEET_BERRIES) && stack.getCount() >= this.capacity) {
            if (stage == 0) brew.reset(player);
            stack.consume(this.capacity, player);
            level.setBlockAndUpdate(base, core.setValue(STAGE, ++stage));
            if (stage == 2) level.scheduleTick(base, this, 200);
        }
        player.sendSystemMessage(Component.translatable("cofire.still.stage." + stage, this.capacity));
        return InteractionResult.SUCCESS;
    }
}

