package com.iafenvoy.cofire.block;

import com.iafenvoy.cofire.crafting.Formula;
import com.iafenvoy.cofire.crafting.HerbAssessment;
import com.iafenvoy.cofire.crafting.Workshop;
import com.iafenvoy.cofire.item.PotItem;
import com.iafenvoy.cofire.registry.CofireBlockEntities;
import com.iafenvoy.cofire.registry.CofireDataComponents;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.cofire.registry.CofireResourceKeys;
import com.iafenvoy.cofire.talisman.RainLamp;
import com.iafenvoy.cofire.world.WorldAccess;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import com.iafenvoy.saturn.util.matcher.ItemMatcher;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.NonNull;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class LotusFurnace extends BaseEntityBlock {
    private static final IntegerProperty SMALL = IntegerProperty.create("part", 0, 1);
    private static final IntegerProperty LARGE = IntegerProperty.create("part", 0, 26);
    private static final BooleanProperty OPEN = BlockStateProperties.OPEN;

    public static final class Large extends LotusFurnace {
        public Large(Properties properties) {
            super(properties);
        }

        public static final MapCodec<Large> CODEC = simpleCodec(Large::new);

        @Override
        protected @NonNull MapCodec<Large> codec() {
            return CODEC;
        }
    }

    public LotusFurnace(Properties properties) {
        super(properties);
        this.registerDefaultState(this.defaultBlockState().setValue(this.part(), 0).setValue(OPEN, true));
    }

    public static final MapCodec<LotusFurnace> CODEC = simpleCodec(LotusFurnace::new);

    @Override
    protected @NonNull MapCodec<? extends LotusFurnace> codec() {
        return CODEC;
    }

    private IntegerProperty part() {
        return this instanceof Large ? LARGE : SMALL;
    }

    private int count() {
        return this instanceof Large ? 18 : 1;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(this.part(), OPEN);
    }

    @Override
    protected @NonNull RenderShape getRenderShape(@NonNull BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(@NonNull BlockPos pos, BlockState state) {
        return state.getValue(this.part()) == 0 ? new Batch(pos, state) : null;
    }

    @Override
    protected @NonNull VoxelShape getShape(BlockState state, @NonNull BlockGetter level, @NonNull BlockPos pos, @NonNull CollisionContext context) {
        return StillShapes.furnace(this instanceof Large, state.getValue(OPEN), state.getValue(this.part()));
    }

    private BlockPos offset(int i) {
        if (!(this instanceof Large)) return new BlockPos(0, i, 0);
        int index = i == 0 ? 4 : i == 4 ? 0 : i;
        return new BlockPos(index % 3 - 1, index / 9, index / 3 % 3 - 1);
    }

    private boolean matches(Level level, BlockPos pos, int i) {
        if (!level.hasChunkAt(pos)) return false;
        BlockState state = level.getBlockState(pos);
        return state.is(this) && state.getValue(this.part()) == i;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Level level = ctx.getLevel();
        BlockPos base = ctx.getClickedPos();
        Player player = ctx.getPlayer();
        if (player == null) return null;
        Block source = level.getBlockState(base.below()).getBlock();
        boolean valid = source instanceof CampfireBlock || source instanceof RainLamp;
        for (int i = 0; valid && i < this.count(); i++) {
            BlockPos at = base.offset(this.offset(i));
            valid = level.hasChunkAt(at) && !level.isOutsideBuildHeight(at) && level.getWorldBorder().isWithinBounds(at)
                    && level.getBlockState(at).isAir() && level.mayInteract(player, at)
                    && player.mayUseItemAt(at, Direction.UP, ctx.getItemInHand())
                    && level.isUnobstructed(this.defaultBlockState().setValue(this.part(), i), at, CollisionContext.of(player));
        }
        if (!valid && !level.isClientSide()) player.sendSystemMessage(Component.translatable(
                this instanceof Large ? "cofire.ding.large" : "cofire.ding.small"));
        return valid ? this.defaultBlockState() : null;
    }

    @Override
    public void setPlacedBy(Level level, @NonNull BlockPos pos, @NonNull BlockState state, LivingEntity by, @NonNull ItemStack stack) {
        if (level.isClientSide()) return;
        for (int i = 1; i < this.count(); i++)
            level.setBlock(pos.offset(this.offset(i)), state.setValue(this.part(), i), UPDATE_ALL);
        if (by instanceof Player player)
            player.sendSystemMessage(Component.translatable("cofire.ding.help", this instanceof Large ? 2 : 1));
    }

    boolean samePart(BlockState a, BlockState b) {
        return a.getValue(this.part()).equals(b.getValue(this.part()));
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
        BlockPos base = pos.subtract(this.offset(state.getValue(this.part())));
        FurnaceRemoval.dismantle(level, base, () -> {
            for (int i = 0; i < (this instanceof Large ? 27 : 2); i++) {
                BlockPos at = base.offset(this.offset(i));
                FurnaceRemoval.removePart(level, base, at, state.setValue(this.part(), i));
            }
        });
    }

    @Override
    protected @NonNull InteractionResult useItemOn(@NonNull ItemStack stack, @NonNull BlockState state, @NonNull Level level, @NonNull BlockPos pos, @NonNull Player player, @NonNull InteractionHand hand, @NonNull BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        return this.operate(state, level, pos, player, hit.getDirection(), hit.getLocation().y());
    }

    @Override
    protected @NonNull InteractionResult useWithoutItem(@NonNull BlockState state, @NonNull Level level, @NonNull BlockPos pos, @NonNull Player player, BlockHitResult hit) {
        return this.operate(state, level, pos, player, hit.getDirection(), hit.getLocation().y());
    }

    public boolean art(ServerPlayer p, BlockPos pos, BlockState state, int move, boolean execute) {
        return this.applyHeat(p, pos, state, move, execute, 40);
    }

    public boolean holdFire(ServerPlayer p, BlockPos pos, BlockState state, boolean execute) {
        return this.applyHeat(p, pos, state, 4, execute, 100);
    }

    private boolean applyHeat(ServerPlayer p, BlockPos pos, BlockState state, int move, boolean execute, int duration) {
        if (move < 3 || move > 5) return false;
        ServerLevel level = p.level();
        BlockPos base = pos.subtract(this.offset(state.getValue(this.part())));
        if (!(level.getBlockEntity(base) instanceof Batch batch) || !p.getUUID().equals(batch.owner)
                || batch.stage() == 0 || batch.stage() == 4 || batch.stage() == 5) return false;
        for (int i = 0; i < this.count(); i++) {
            BlockPos at = base.offset(this.offset(i));
            if (!level.hasChunkAt(at) || !this.matches(level, at, i) || !WorldAccess.allows(level, p, at, FormationProtection.Action.INTERACT))
                return false;
        }
        ItemStack pot = batch.pot;
        Identifier id = pot.get(CofireDataComponents.FORMULA.get());
        Formula recipe = id == null ? null : level.registryAccess().lookupOrThrow(CofireResourceKeys.FORMULA).getValue(id);
        if (recipe == null || Workshop.settled(level, pot)) return false;
        BlockPos source = base.below();
        BlockState fire = level.getBlockState(source);
        boolean lamp = RainLamp.lit(fire);
        boolean lit = lamp || fire.getBlock() instanceof CampfireBlock && fire.getValue(CampfireBlock.LIT);
        double heat = lit ? PotItem.limitedHeat(pot, level.getGameTime(), PotItem.sourceHeat(level, source, lamp)) : 0;
        DataComponentType<CustomData> data = DataComponents.CUSTOM_DATA;
        CompoundTag tag = pot.getOrDefault(data, CustomData.EMPTY).copyTag();
        if (move == 3) {
            if (execute)
                p.sendSystemMessage(Component.translatable("cofire.art.heat", (int) heat, recipe.minimum(), recipe.maximum(),
                        Component.translatable(heat < recipe.minimum() ? "cofire.art.cold" : heat > recipe.maximum() ? "cofire.art.hot" : "cofire.art.fit")));
            return true;
        }
        if (move == 4) {
            if (!lit || batch.stage() == 7 || tag.contains(PotItem.REST)) return false;
            if (execute) CustomData.update(data, pot, t -> {
                t.putLong(PotItem.REST, level.getGameTime() + duration);
                t.putDouble(PotItem.CAP, heat);
                if (duration == 100) t.putBoolean("cofire:fixed_heat", true);
            });
        } else {
            ItemStack herb = p.getOffhandItem();
            int count = this instanceof Large ? 2 : 1;
            if (batch.stage() != 7 && batch.stage() != 6 && batch.stage() != 3 || !state.getValue(OPEN)
                    || tag.contains(PotItem.REFED) || herb.getCount() < count
                    || !tag.getStringOr(PotItem.AUX, "").equals(BuiltInRegistries.ITEM.getKey(herb.getItem()).toString())
                    || !ItemMatcher.matches(recipe.auxiliary(), herb)) return false;
            HerbAssessment.Auxiliary assessment = HerbAssessment.auxiliary(p, recipe, herb, pot.getOrDefault(CofireDataComponents.GRADE.get(), 1));
            if (!assessment.accepted() || assessment.clash() || batch.stage() != 7 && !assessment.upgrade())
                return false;
            if (execute) {
                herb.consume(count, p);
                CustomData.update(data, pot, t -> t.putBoolean(PotItem.REFED, true));
                if (assessment.upgrade()) pot.set(CofireDataComponents.GRADE.get(), 2);
                if (batch.stage() == 7) pot.set(CofireDataComponents.BREW.get(), recipe.catalyst().isEmpty() ? 3 : 6);
            }
        }
        if (execute) {
            batch.setChanged();
            if (move == 4 && duration == 100) p.sendSystemMessage(Component.translatable("cofire.art.fixed_heat"));
            else p.sendSystemMessage(Component.translatable(move == 4 ? "cofire.art.hold" : "cofire.art.refeed"), true);
        }
        return true;
    }

    private InteractionResult operate(BlockState state, Level level, BlockPos pos, Player player, Direction face, double hitY) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(level instanceof ServerLevel server) || !player.isAlive() || !player.mayBuild() || player.isSpectator())
            return InteractionResult.FAIL;
        int cell = state.getValue(this.part());
        BlockPos base = pos.subtract(this.offset(cell));
        for (int i = 0; i < this.count(); i++) {
            BlockPos at = base.offset(this.offset(i));
            if (!level.hasChunkAt(at) || !this.matches(level, at, i)
                    || !WorldAccess.allows(server, player, at, FormationProtection.Action.INTERACT, FormationProtection.Action.ITEM_USE)) {
                player.sendSystemMessage(Component.translatable("cofire.still.incomplete"));
                return InteractionResult.FAIL;
            }
        }
        if (!(level.getBlockEntity(base) instanceof Batch batch) || !WorldAccess.allows(server, player, base.below(), FormationProtection.Action.INTERACT))
            return InteractionResult.FAIL;
        boolean open = level.getBlockState(base).getValue(OPEN);
        double lidHeight = this instanceof Large ? 1 : (open ? 7 : 5) / 16.0;
        boolean lid = player.getMainHandItem().isEmpty() && hitY >= base.getY() + lidHeight;
        boolean ready = batch.stage() == 4 || batch.stage() == 5;
        Player artisan = player;
        if (batch.owner != null && !batch.owner.equals(player.getUUID())) {
            if (!ready || !open || lid || !player.getMainHandItem().isEmpty() || !Workshop.delegated(server, batch.pot.get(CofireDataComponents.BATCH.get()), batch.delegate, player.getUUID())) {
                player.sendSystemMessage(Component.translatable("cofire.bench.other"));
                return InteractionResult.SUCCESS;
            }
            artisan = server.getPlayerByUUID(batch.owner);
            if (artisan == null || !artisan.isAlive() || artisan.isSpectator()) {
                player.sendSystemMessage(Component.translatable("cofire.ding.absent"));
                return InteractionResult.SUCCESS;
            }
        } else if (ready && player.getUUID().equals(batch.owner) && player.getMainHandItem().is(Items.PAPER)) {
            Component name = player.getMainHandItem().get(DataComponents.CUSTOM_NAME);
            if (name == null) {
                batch.delegate = null;
                player.sendSystemMessage(Component.translatable("cofire.ding.revoked"));
            } else {
                Optional<ServerPlayer> target = Workshop.recipient(server, player, name);
                if (target.isEmpty()) return InteractionResult.SUCCESS;
                batch.delegate = target.get().getUUID();
                target.get().sendSystemMessage(Component.translatable("cofire.ding.invited", player.getName(), base.toShortString()));
                player.sendSystemMessage(Component.translatable("cofire.ding.granted", target.get().getName()));
            }
            Workshop.assign(server, Workshop.begin(batch.pot), batch.delegate);
            batch.setChanged();
            return InteractionResult.SUCCESS;
        }
        if (player.getMainHandItem().is(CofireItems.SALT_GLAZE.get())) {
            if (batch.glaze == null) {
                Direction side = face.getAxis().isHorizontal() ? face : player.getDirection().getOpposite();
                BlockPos outside = base.relative(side, this instanceof Large ? 2 : 1);
                if (!level.hasChunkAt(outside) || !level.getFluidState(outside).isEmpty()) {
                    player.sendSystemMessage(Component.translatable("cofire.glaze.wet"));
                    return InteractionResult.SUCCESS;
                }
                batch.glaze = side;
                batch.setChanged();
                player.getMainHandItem().consume(1, player);
                level.scheduleTick(base, this, 10);
            }
            this.inspect(server, base, batch, player);
            return InteractionResult.SUCCESS;
        }
        if (RainLamp.igniter(player.getMainHandItem())) return RainLamp.kindle(player, base.below());
        if (lid) {
            for (int i = 0; i < this.count(); i++) {
                BlockPos at = base.offset(this.offset(i));
                level.setBlock(at, level.getBlockState(at).setValue(OPEN, !open), UPDATE_CLIENTS);
            }
            level.playSound(null, base, open ? SoundEvents.IRON_TRAPDOOR_CLOSE : SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, .7F, .8F);
            player.sendSystemMessage(Component.translatable(open ? "cofire.ding.closed" : "cofire.ding.opened"));
            return InteractionResult.SUCCESS;
        }
        BlockPos heat = base.below();
        BlockHitResult hit = new BlockHitResult(heat.getCenter(), Direction.UP, heat, false);
        ItemStack pot = batch.pot;
        InteractionResult result = ((PotItem) pot.getItem()).brew(pot, new UseOnContext(player, InteractionHand.MAIN_HAND, hit),
                this instanceof Large ? 2 : 1, open, artisan);
        batch.owner = pot.has(CofireDataComponents.BREW.get()) ? artisan.getUUID() : null;
        if (batch.owner == null) batch.delegate = null;
        batch.setChanged();
        return result;
    }

    @Override
    protected void tick(@NonNull BlockState state, ServerLevel level, @NonNull BlockPos pos, @NonNull RandomSource random) {
        if (level.getBlockEntity(pos) instanceof Batch batch && batch.glazed()) {
            this.inspect(level, pos, batch, null);
            if (batch.glazed()) level.scheduleTick(pos, this, batch.stage() == 0 ? 10 : 4);
        }
    }

    private void inspect(ServerLevel level, BlockPos base, Batch batch, Player reader) {
        Direction side = batch.glaze;
        BlockPos outside = base.relative(side, this instanceof Large ? 2 : 1);
        if (!level.hasChunkAt(outside)) return;
        if (level.getFluidState(outside).is(FluidTags.WATER)) {
            batch.glaze = null;
            batch.setChanged();
            level.playSound(null, outside, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, .3F, 1.5F);
            return;
        }
        BlockPos source = base.below();
        BlockState state = level.getBlockState(source);
        boolean lamp = RainLamp.lit(state);
        boolean lit = lamp || state.getBlock() instanceof CampfireBlock && state.getValue(CampfireBlock.LIT);
        double heat = lit ? PotItem.sourceHeat(level, source, lamp) : 0;
        heat = PotItem.limitedHeat(batch.pot, level.getGameTime(), heat);
        Identifier id = batch.pot.get(CofireDataComponents.FORMULA.get());
        Formula recipe = id == null ? null : level.registryAccess().lookupOrThrow(CofireResourceKeys.FORMULA).getValue(id);
        boolean hot = recipe != null && heat > recipe.maximum();
        boolean cold = recipe != null && heat < recipe.minimum();
        if (reader != null) {
            reader.sendSystemMessage(Component.translatable("cofire.glaze.read", (int) heat));
            if (recipe != null)
                reader.sendSystemMessage(Component.translatable("cofire.glaze.range", recipe.minimum(), recipe.maximum()));
        }
        if (!lit || recipe == null) return;
        boolean large = this instanceof Large;
        double inset = large ? .46 : .52;
        Vec3 point = outside.getCenter().add(-inset * side.getStepX(), large ? .56 : .16, -inset * side.getStepZ());
        DustParticleOptions dust = hot ? OVER : cold ? LOW : STEADY;
        for (int i = -2; i <= 2; i++) level.sendParticles(dust, point.x, point.y + i * .08, point.z, 1, 0, 0, 0, 0);
    }

    private static final DustParticleOptions LOW = new DustParticleOptions(0x49DAFF, .60F);
    private static final DustParticleOptions STEADY = new DustParticleOptions(0xFFFADE, .60F);
    private static final DustParticleOptions OVER = new DustParticleOptions(0xFF5428, .60F);

    public static final class Batch extends BlockEntity {
        private ItemStack pot = CofireItems.POT.get().getDefaultInstance();
        private UUID owner, delegate;
        private Direction glaze;

        public boolean glazed() {
            return this.glaze != null;
        }

        public Batch(BlockPos pos, BlockState state) {
            super(CofireBlockEntities.BATCH.get(), pos, state);
        }

        public int stage() {
            return this.pot.getOrDefault(CofireDataComponents.BREW.get(), 0);
        }

        @Override
        protected void saveAdditional(@NonNull ValueOutput output) {
            super.saveAdditional(output);
            if (this.glazed()) output.store("glaze", Direction.CODEC, this.glaze);
            output.store("vessel", ItemStack.CODEC, this.pot);
            if (this.owner != null) output.store("owner", UUIDUtil.CODEC, this.owner);
            if (this.delegate != null) output.store("delegate", UUIDUtil.CODEC, this.delegate);
        }

        @Override
        protected void loadAdditional(@NonNull ValueInput input) {
            super.loadAdditional(input);
            this.glaze = input.read("glaze", Direction.CODEC).filter(d -> d.getAxis().isHorizontal()).orElse(null);
            this.pot = input.read("vessel", ItemStack.CODEC).filter(s -> s.is(CofireItems.POT.get())).orElseGet(() -> CofireItems.POT.get().getDefaultInstance());
            this.owner = this.stage() == 0 ? null : input.read("owner", UUIDUtil.CODEC).orElse(null);
            this.delegate = this.owner == null ? null : input.read("delegate", UUIDUtil.CODEC).orElse(null);
        }
    }
}
