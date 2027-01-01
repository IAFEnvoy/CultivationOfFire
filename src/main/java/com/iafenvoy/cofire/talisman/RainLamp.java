package com.iafenvoy.cofire.talisman;

import com.iafenvoy.cofire.block.BerryStill;
import com.iafenvoy.cofire.block.LotusFurnace;
import com.iafenvoy.cofire.block.StillShapes;
import com.iafenvoy.cofire.item.FlameGuard;
import com.iafenvoy.cofire.registry.*;
import com.iafenvoy.cofire.world.FireSources;
import com.iafenvoy.cofire.world.Flame;
import com.iafenvoy.cofire.world.FlameGift;
import com.iafenvoy.cofire.world.WorldAccess;
import com.iafenvoy.mxt.api.AlchemyHeatSource;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import com.iafenvoy.saturn.data.cost.CostPayment;
import com.iafenvoy.saturn.data.cost.context.CostContext;
import com.iafenvoy.saturn.runtime.resulting.Result;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.NonNull;

import java.util.EnumMap;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * 0 empty, 1..3 breaths, 4 dormant, 5..10 burning.
 */
public final class RainLamp extends BaseEntityBlock implements AlchemyHeatSource {
    @Override
    protected @NonNull VoxelShape getShape(@NonNull BlockState state, @NonNull BlockGetter level, @NonNull BlockPos pos, @NonNull CollisionContext context) {
        return StillShapes.RAIN_LAMP;
    }

    private static final IntegerProperty PHASE = IntegerProperty.create("phase", 0, 10);

    public static final class Seed extends BlockEntity {
        private Identifier id;
        private UUID owner, collector;
        private int reduction;
        private BlockPos source;

        public Seed(BlockPos pos, BlockState state) {
            super(CofireBlockEntities.SEED.get(), pos, state);
        }

        public Identifier flameId() {
            return this.id;
        }

        @Override
        public @NonNull CompoundTag getUpdateTag(HolderLookup.@NonNull Provider registries) {
            CompoundTag tag = new CompoundTag();
            if (this.id != null) tag.putString("seed", this.id.toString());
            return tag;
        }

        @Override
        public ClientboundBlockEntityDataPacket getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }

        void set(Identifier key) {
            this.id = key;
            this.reduction = 0;
            this.setChanged();
        }

        @Override
        protected void saveAdditional(@NonNull ValueOutput out) {
            super.saveAdditional(out);
            if (this.reduction > 0) out.putInt("reduction", this.reduction);
            if (this.owner != null) out.store("owner", UUIDUtil.CODEC, this.owner);
            if (this.collector != null) out.store("collector", UUIDUtil.CODEC, this.collector);
            if (this.source != null) out.store("source", BlockPos.CODEC, this.source);
            if (this.id != null) out.store("seed", Identifier.CODEC, this.id);
        }

        @Override
        protected void loadAdditional(@NonNull ValueInput in) {
            super.loadAdditional(in);
            this.reduction = Math.clamp(in.getIntOr("reduction", 0), 0, 1999);
            this.owner = in.read("owner", UUIDUtil.CODEC).orElse(null);
            this.collector = in.read("collector", UUIDUtil.CODEC).orElse(null);
            this.source = in.read("source", BlockPos.CODEC).orElse(null);
            this.id = in.read("seed", Identifier.CODEC).orElse(null);
        }
    }

    public static final MapCodec<RainLamp> CODEC = simpleCodec(RainLamp::new);

    @Override
    protected @NonNull MapCodec<RainLamp> codec() {
        return CODEC;
    }

    @Override
    protected @NonNull RenderShape getRenderShape(@NonNull BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(@NonNull BlockPos pos, @NonNull BlockState state) {
        return new Seed(pos, state);
    }

    public static Flame active(Level level, BlockPos pos) {
        if (!lit(level.getBlockState(pos)) || !(level.getBlockEntity(pos) instanceof Seed seed) || seed.id == null)
            return null;
        return Flame.lookup(level.registryAccess(), seed.id).orElse(null);
    }

    /**
     * Returns the data-pack identifier of the burning flame, if this lamp is lit.
     */
    public static Optional<Identifier> activeId(Level level, BlockPos pos) {
        if (!lit(level.getBlockState(pos)) || !(level.getBlockEntity(pos) instanceof Seed seed) || seed.id == null)
            return Optional.empty();
        return Flame.lookup(level.registryAccess(), seed.id).map(ignored -> seed.id);
    }

    public RainLamp(Properties properties) {
        super(properties.strength(1.5F).sound(SoundType.DECORATED_POT).noOcclusion()
                .lightLevel(s -> s.getValue(PHASE) > 4 ? 12 : s.getValue(PHASE) == 1 || s.getValue(PHASE) == 3 ? 7 : 0));
        this.registerDefaultState(this.defaultBlockState().setValue(PHASE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(PHASE);
    }

    public static boolean dormant(BlockState state) {
        return state.getBlock() instanceof RainLamp && state.getValue(PHASE) == 4;
    }

    public static boolean visible(BlockState state) {
        int phase = state.getValue(PHASE);
        return phase == 1 || phase == 3 || phase > 4;
    }

    public static boolean lit(BlockState state) {
        return state.getBlock() instanceof RainLamp && state.getValue(PHASE) > 4;
    }

    public static boolean cool(ServerPlayer player, BlockPos pos, int amount, boolean commit) {
        ServerLevel level = player.level();
        Flame flame = active(level, pos);
        if (flame == null || flame.temperature() <= amount || !(level.getBlockEntity(pos) instanceof Seed seed)
                || seed.reduction != 0 || seed.owner != null && !seed.owner.equals(player.getUUID())) return false;
        if (commit) {
            seed.reduction = amount;
            seed.setChanged();
            level.sendParticles(ParticleTypes.SPLASH, pos.getX() + .5, pos.getY() + 1, pos.getZ() + .5, 24, .25, .15, .25, .04);
            level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, .5F, 1.3F);
            player.sendSystemMessage(Component.translatable("cofire.flame.lamp.cool", flame.displayName(seed.id), flame.temperature() - amount));
        }
        return true;
    }

    @Override
    public double maxTemperature(BlockState state, ServerLevel level, BlockPos pos) {
        Flame f = active(level, pos);
        return f == null || !(level.getBlockEntity(pos) instanceof Seed seed) ? 0 : Math.max(1, f.temperature() - seed.reduction);
    }

    @Override
    public double heatingPerTick(BlockState state, ServerLevel level, BlockPos pos) {
        Flame f = active(level, pos);
        return f == null ? 0 : f.rate();
    }

    private enum Match {READY, DRY, SPENT, FLOWING, MISSING}

    private record Site(Flame flame, Match match, BlockPos source, long ticks) {
        Component hint() {
            MutableComponent neighbor = this.flame.neighbor().value().getName();
            return switch (this.match) {
                case MISSING -> Component.translatable("cofire.flame.lamp.need_neighbor");
                case FLOWING -> Component.translatable("cofire.flame.lamp.flowing", neighbor);
                case SPENT -> Component.translatable("cofire.flame.lamp.spent", neighbor, (this.ticks + 19) / 20);
                case DRY -> Component.translatable("cofire.flame.lamp.dry", neighbor);
                case READY -> throw new IllegalStateException("Ready site has no failure hint");
            };
        }
    }

    private static boolean matchesMaterial(BlockState state, Block required) {
        return state.is(required)
                || required == Blocks.COPPER_BLOCK && state.is(Blocks.WAXED_COPPER_BLOCK)
                || required == Blocks.LIGHTNING_ROD && state.is(Blocks.WAXED_LIGHTNING_ROD);
    }

    private static boolean matchesNeighbor(BlockState state, Block required) {
        return matchesMaterial(state, required)
                || required == Blocks.TORCH && state.is(Blocks.WALL_TORCH)
                || required == Blocks.DRAGON_HEAD && state.is(Blocks.DRAGON_WALL_HEAD);
    }

    private static boolean moist(ServerLevel world, BlockPos pos) {
        if (world.isDarkOutside() && world.isRainingAt(pos.above())) return true;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos near = pos.relative(side);
            if (!world.hasChunkAt(near)) continue;
            BlockState pot = world.getBlockState(near);
            if (!pot.is(Blocks.WATER_CAULDRON) || pot.getValue(LayeredCauldronBlock.LEVEL) != 3) continue;
            BlockState tip = world.getBlockState(near.above());
            if (tip.is(Blocks.POINTED_DRIPSTONE) && tip.getValue(PointedDripstoneBlock.TIP_DIRECTION) == Direction.DOWN)
                return true;
        }
        return false;
    }

    private static Site inspect(ServerLevel world, BlockPos pos, Flame flame, BlockPos source) {
        if (source == null || source.getY() != pos.getY() || source.distManhattan(pos) != 1
                || !world.hasChunkAt(source) || !matchesNeighbor(world.getBlockState(source), flame.neighbor().value()))
            return new Site(flame, Match.MISSING, null, 0);
        FluidState fluid = world.getFluidState(source);
        if (!fluid.isEmpty() && !fluid.isSource()) return new Site(flame, Match.FLOWING, source, 0);
        long remaining = FireSources.remaining(world, source).orElseThrow();
        if (remaining != 0) return new Site(flame, Match.SPENT, source, remaining);
        return new Site(flame, flame.moisture() && !moist(world, pos) ? Match.DRY : Match.READY, source, 0);
    }

    private static Direction aim(BlockHitResult hit) {
        Vec3 offset = hit.getLocation().subtract(hit.getBlockPos().getCenter());
        double x = Math.abs(offset.x), z = Math.abs(offset.z);
        if (Math.max(x, z) < .0625 || Math.abs(x - z) < 1e-6) return null;
        if (x > z) return offset.x > 0 ? Direction.EAST : Direction.WEST;
        return offset.z > 0 ? Direction.SOUTH : Direction.NORTH;
    }

    public static boolean igniter(ItemStack stack) {
        return stack.is(CofireItems.ROUGH_7.get()) || stack.is(CofireItems.COAL_CAP.get());
    }

    /**
     * Reach an installed heat source through the validated body of a furnace.
     */
    public static InteractionResult kindle(Player player, BlockPos pos) {
        if (!(player.level() instanceof ServerLevel level) || !player.isAlive() || player.isSpectator()
                || !player.mayBuild() || !level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)
                || !igniter(player.getMainHandItem())
                || !WorldAccess.allows(level, player, pos, FormationProtection.Action.INTERACT, FormationProtection.Action.ITEM_USE))
            return InteractionResult.FAIL;
        if (player.getMainHandItem().is(CofireItems.COAL_CAP.get())
                && !FlameGuard.ready(player)) return InteractionResult.FAIL;
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof CampfireBlock && !state.getValue(CampfireBlock.LIT)
                && !state.getValue(CampfireBlock.WATERLOGGED)) {
            if (!level.setBlockAndUpdate(pos, state.setValue(CampfireBlock.LIT, true))) return InteractionResult.FAIL;
            level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1, 1);
        } else if (state.getBlock() instanceof RainLamp lamp && dormant(state)
                && level.getBlockEntity(pos) instanceof Seed seed && seed.id != null
                && Flame.lookup(level.registryAccess(), seed.id).isPresent()
                && !level.getBlockTicks().hasScheduledTick(pos, lamp)) {
            if (seed.owner != null && !player.getUUID().equals(seed.owner)) {
                player.sendSystemMessage(Component.translatable("cofire.flame.lamp.owner_only"));
                return InteractionResult.SUCCESS;
            }
            seed.set(seed.id);
            lamp.change(level, pos, 10);
            level.scheduleTick(pos, lamp, 200);
        } else {
            player.sendSystemMessage(Component.translatable("cofire.core.cold"));
            return InteractionResult.SUCCESS;
        }
        player.getMainHandItem().consume(1, player);
        player.sendSystemMessage(Component.translatable("cofire.core.lit"));
        return InteractionResult.SUCCESS;
    }

    public static ItemStack vial(Identifier id, Flame flame) {
        ItemStack stack = CofireItems.FIRE_VIAL.get().getDefaultInstance();
        stack.set(CofireDataComponents.FLAME.get(), id);
        int color = flame == null ? 0xaaaaaa : flame.color();
        MutableComponent name = flame == null ? Component.translatable("cofire.flame.vial_unknown", id) :
                Component.translatable("cofire.flame.vial_name", flame.displayName(id));
        stack.set(DataComponents.ITEM_NAME, name.withColor(color));
        stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(
                List.of(), List.of(), List.of(), List.of(color)));
        return stack;
    }

    private void change(ServerLevel world, BlockPos pos, int phase) {
        if (phase == 0 && world.getBlockEntity(pos) instanceof Seed seed) {
            seed.source = null;
            seed.owner = null;
            seed.collector = null;
            seed.set(null);
        }
        boolean exhausted = phase == 4 && lit(world.getBlockState(pos));
        world.setBlockAndUpdate(pos, this.defaultBlockState().setValue(PHASE, phase));
        if (exhausted) {
            Block vessel = world.getBlockState(pos.above()).getBlock();
            if (vessel instanceof LotusFurnace) {
                double radius = vessel instanceof LotusFurnace.Large ? 1.55 : .55;
                for (Direction side : Direction.Plane.HORIZONTAL)
                    world.sendParticles(ParticleTypes.SMOKE, pos.getX() + .5 + radius * side.getStepX(),
                            pos.getY() + 1.15, pos.getZ() + .5 + radius * side.getStepZ(), 5, .06, .05, .06, .025);
            } else {
                world.sendParticles(ParticleTypes.SMOKE, pos.getX() + .5, pos.getY() + 1.05, pos.getZ() + .5,
                        8, .13, .04, .13, .025);
            }
            world.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, .5F, 1.3F);
            return;
        }
        ParticleOptions particle = ParticleTypes.SMOKE;
        if (phase > 0 && world.getBlockEntity(pos) instanceof Seed seed && seed.id != null) {
            Optional<Flame> definition = Flame.lookup(world.registryAccess(), seed.id);
            if (definition.isPresent())
                particle = new DustParticleOptions(definition.get().color(), 1.15f);
        }
        world.sendParticles(particle,
                pos.getX() + .5, pos.getY() + 1.05, pos.getZ() + .5, 6, .13, .04, .13, .01);
        world.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, .7F, phase % 2 == 1 ? 1.5F : .8F);
    }

    public static void showSources(Player player, Flame flame) {
        for (Holder<Block> block : List.of(flame.foundation(), flame.neighbor()))
            showSource(player, block.unwrapKey().orElseThrow().identifier(), block.value().getName());
        flame.gift().map(FlameGift::offering).ifPresent(item ->
                showSource(player, item.unwrapKey().orElseThrow().identifier(), item.value().getDefaultInstance().getHoverName()));
    }

    private static void showSource(Player player, Identifier id, Component name) {
        MutableComponent hint = Component.translatableWithFallback(id.toLanguageKey("cofire.source"), id.toString());
        player.sendSystemMessage(Component.translatable("cofire.flame.lamp.source", name, hint));
    }

    public static Component describe(Player player, Identifier candidateId, Flame candidate) {
        MutableComponent candidateText = Component.literal("").append(candidate.displayName(candidateId))
                .append(Component.translatable("cofire.flame.separator")).withColor(candidate.color())
                .append(candidate.neighbor().value().getName())
                .append(candidate.moisture() ? Component.translatable("cofire.flame.lamp.moisture_required") : Component.empty())
                .append(Component.translatable("cofire.flame.lamp.vents",
                        vent(candidate.vents().charAt(0)), vent(candidate.vents().charAt(1)), vent(candidate.vents().charAt(2))));
        return candidateText
                .append(candidate.gift().map(g -> Component.translatable("cofire.flame.separator")
                        .append(g.description()).append(Component.translatable("cofire.flame.separator"))
                        .append(g.status(player, candidateId))).orElse(Component.empty()));
    }

    private static Component vent(char direction) {
        return Component.translatable(direction == 'E' ? "cofire.flame.direction.east" : "cofire.flame.direction.west");
    }

    @Override
    protected @NonNull InteractionResult useItemOn(@NonNull ItemStack stack, @NonNull BlockState state, @NonNull Level level, @NonNull BlockPos pos,
                                                   @NonNull Player player, @NonNull InteractionHand hand, @NonNull BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (hit.getDirection() == Direction.UP && stack.getItem() instanceof BlockItem vessel
                && (vessel.getBlock() instanceof LotusFurnace
                || vessel.getBlock() instanceof BerryStill)) return InteractionResult.PASS;
        if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
        if (!player.mayBuild() || !server.mayInteract(player, pos)) return InteractionResult.FAIL;
        if (igniter(stack)) return kindle(player, pos);
        int phase = state.getValue(PHASE);
        if (!(level.getBlockEntity(pos) instanceof Seed seed)) return InteractionResult.FAIL;
        Registry<Flame> registry = level.registryAccess().lookupOrThrow(CofireResourceKeys.FLAME);
        if (stack.is(CofireItems.FIRE_VIAL.get())) {
            Identifier key = stack.get(CofireDataComponents.FLAME.get());
            if (phase != 0 || key == null || registry.getValue(key) == null || stack.getCount() != 1) {
                player.sendSystemMessage(Component.translatable("cofire.flame.lamp.valid_vial_required"));
                return InteractionResult.SUCCESS;
            }
            seed.set(key);
            seed.source = null;
            if (player.isCreative()) {
                this.change(server, pos, 10);
                server.scheduleTick(pos, this, 200);
                return InteractionResult.SUCCESS;
            }
            this.change(server, pos, 4);
            player.setItemInHand(hand, Items.GLASS_BOTTLE.getDefaultInstance());
            player.sendSystemMessage(Component.translatable("cofire.flame.lamp.seed_inserted"));
            return InteractionResult.SUCCESS;
        }
        if (phase >= 4 && seed.id != null) {
            boolean mine = player.getUUID().equals(seed.owner);
            if (stack.is(Items.BOOK)) {
                Flame definition = registry.getValue(seed.id);
                if (definition == null)
                    player.sendSystemMessage(Component.translatable("cofire.flame.lamp.missing_definition"));
                else {
                    MutableComponent stateText = Component.translatable(phase == 4 ? "cofire.flame.lamp.sleeping" : "cofire.flame.lamp.burning");
                    MutableComponent ownerText = Component.translatable(mine ? "cofire.flame.lamp.owned_by_you"
                            : seed.owner == null ? "cofire.flame.lamp.unclaimed" : "cofire.flame.lamp.owned_by_other");
                    player.sendSystemMessage(Component.translatable("cofire.flame.lamp.status",
                            definition.displayName(seed.id), stateText, ownerText).withColor(definition.color()));
                    definition.gift().ifPresent(g -> player.sendSystemMessage(g.description()
                            .append(Component.translatable("cofire.flame.separator")).append(g.status(player, seed.id))));
                }
                return InteractionResult.SUCCESS;
            }
            if (stack.is(Items.QUARTZ)) {
                if (mine) {
                    seed.owner = null;
                    seed.setChanged();
                }
                player.sendSystemMessage(Component.translatable(mine
                        ? "cofire.flame.lamp.released" : "cofire.flame.lamp.owner_only"));
                return InteractionResult.SUCCESS;
            }
            if (stack.is(Items.AMETHYST_SHARD) || stack.is(Items.EMERALD)) {
                Flame definition = registry.getValue(seed.id);
                if (stack.is(Items.EMERALD)) {
                    if (definition == null || definition.gift().isEmpty()) return InteractionResult.PASS;
                    player.sendSystemMessage(!mine ? Component.translatable("cofire.flame.lamp.claim_first")
                            : phase == 4 ? Component.translatable("cofire.flame.lamp.refuel_first") :
                            FlameGift.invoke(player, seed.id));
                    return InteractionResult.SUCCESS;
                }
                Component notice;
                if (seed.owner != null) notice = Component.translatable(mine
                        ? "cofire.flame.lamp.owned_release" : "cofire.flame.lamp.already_owned");
                else if (definition == null)
                    notice = Component.translatable("cofire.flame.lamp.missing_definition_short");
                else if (CostPayment.pay(definition.bondCosts(), CostContext.of(player, "cofire:bond")) instanceof Result.FailureResult<?>)
                    notice = Component.translatable("cofire.flame.lamp.claim_cost_missing");
                else {
                    seed.owner = player.getUUID();
                    seed.setChanged();
                    notice = Component.translatable("cofire.flame.lamp.claimed", definition.displayName(seed.id));
                }
                player.sendSystemMessage(notice);
                return InteractionResult.SUCCESS;
            }
            if (seed.owner != null && !mine && stack.is(Items.GLASS_BOTTLE)) {
                player.sendSystemMessage(Component.translatable("cofire.flame.lamp.borrow_only"));
                return InteractionResult.SUCCESS;
            }
        }
        if (phase >= 4 && stack.is(Items.GLASS_BOTTLE) && seed.id != null) {
            if (stack.getCount() != 1 || !ItemStack.matches(stack, Items.GLASS_BOTTLE.getDefaultInstance())) {
                player.sendSystemMessage(Component.translatable("cofire.flame.lamp.single_bottle"));
                return InteractionResult.SUCCESS;
            }
            ItemStack vial = vial(seed.id, registry.getValue(seed.id));
            seed.set(null);
            seed.source = null;
            this.change(server, pos, 0);
            player.setItemInHand(hand, vial);
            return InteractionResult.SUCCESS;
        }
        if (phase == 0 && stack.is(Items.BOOK)) {
            BlockState base = server.getBlockState(pos.below());
            List<Flame> candidates = registry.stream().filter(f -> matchesMaterial(base, f.foundation().value())).toList();
            if (candidates.isEmpty()) {
                player.sendSystemMessage(Component.translatable("cofire.flame.lamp.available_foundations")
                        .append(ComponentUtils.formatList(
                                registry.stream().map(f -> f.foundation().value()).distinct().toList(), Block::getName)));
            }
            if (player.getOffhandItem().is(Items.PAPER)) {
                Stream<Holder<Block>> blocks = candidates.isEmpty()
                        ? registry.stream().map(Flame::foundation)
                        : candidates.stream().map(Flame::neighbor);
                blocks.distinct().forEach(block -> showSource(player, block.unwrapKey().orElseThrow().identifier(),
                        block.value().getName()));
                candidates.stream().flatMap(f -> f.gift().stream()).map(FlameGift::offering).distinct()
                        .forEach(item -> showSource(player, item.unwrapKey().orElseThrow().identifier(),
                                item.value().getDefaultInstance().getHoverName()));
                return InteractionResult.SUCCESS;
            }
            player.sendSystemMessage(Component.translatable("cofire.flame.lamp.routes"));
            for (Flame candidate : candidates) {
                Identifier candidateId = registry.getKey(candidate);
                player.sendSystemMessage(describe(player, candidateId, candidate));
            }
            return InteractionResult.SUCCESS;
        }
        BlockState baseState = server.getBlockState(pos.below());
        Site site = null;
        if (phase == 0 && stack.is(Items.CHARCOAL)) {
            List<Flame> candidates = registry.stream().filter(f -> matchesMaterial(baseState, f.foundation().value())).toList();
            EnumMap<Direction, Flame> choices = new EnumMap<>(Direction.class);
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos near = pos.relative(side);
                if (!server.hasChunkAt(near)) continue;
                BlockState neighbor = server.getBlockState(near);
                for (Flame candidate : candidates)
                    if (matchesNeighbor(neighbor, candidate.neighbor().value())) choices.putIfAbsent(side, candidate);
            }
            if (!choices.isEmpty()) {
                Direction side = choices.size() == 1 ? choices.keySet().iterator().next() : aim(hit);
                if (side == null || !choices.containsKey(side)) {
                    player.sendSystemMessage(Component.translatable("cofire.flame.lamp.choose_side"));
                    return InteractionResult.SUCCESS;
                }
                site = inspect(server, pos, choices.get(side), pos.relative(side));
            } else if (!candidates.isEmpty()) site = new Site(candidates.getFirst(), Match.MISSING, null, 0);
        }
        Flame flame = phase == 0 ? (site == null ? null : site.flame())
                : seed.id == null ? null : registry.getValue(seed.id);
        if (phase != 0 && flame == null) {
            player.sendSystemMessage(Component.translatable("cofire.flame.lamp.missing_definition"));
            return InteractionResult.SUCCESS;
        }
        Component message;
        if (phase == 0 || phase == 4) {
            if (!stack.is(Items.CHARCOAL))
                message = phase == 0 ? Component.translatable("cofire.flame.lamp.instructions") :
                        Component.translatable("cofire.flame.lamp.sleeping_hint", flame.displayName(seed.id));
            else if (phase == 0 && site == null)
                message = Component.translatable("cofire.flame.lamp.need_base", baseState.getBlock().getName());
            else if (phase == 0 && site.match() != Match.READY) message = site.hint();
            else if (server.getBlockTicks().hasScheduledTick(pos, this))
                message = Component.translatable("cofire.flame.lamp.wait_for_breath");
            else {
                if (phase == 0) {
                    seed.source = site.source();
                    seed.collector = player.getUUID();
                }
                seed.set(registry.getKey(flame));
                stack.shrink(1);
                this.change(server, pos, phase == 0 ? 1 : 10);
                server.scheduleTick(pos, this, phase == 0 ? 120 : 200);
                message = phase == 0 ? Component.translatable("cofire.flame.lamp.draw", flame.displayName(registry.getKey(flame)),
                        vent(flame.vents().charAt(0)), vent(flame.vents().charAt(1)), vent(flame.vents().charAt(2))) :
                        Component.translatable("cofire.flame.lamp.refueled", flame.displayName(registry.getKey(flame)));
            }
        } else if (phase <= 3) {
            if (!player.getUUID().equals(seed.collector))
                message = Component.translatable("cofire.flame.lamp.collector_only");
            else if (!stack.isEmpty()) message = Component.translatable("cofire.flame.lamp.empty_hand");
            else {
                boolean east = hit.getLocation().x - pos.getX() >= .5;
                Site current = seed.source != null && matchesMaterial(baseState, flame.foundation().value())
                        ? inspect(server, pos, flame, seed.source) : null;
                if (east != (flame.vents().charAt(phase - 1) == 'E') || current == null || current.match() != Match.READY) {
                    this.change(server, pos, 0);
                    if (current == null)
                        message = Component.translatable("cofire.flame.lamp.restore_base", flame.foundation().value().getName());
                    else message = switch (current.match()) {
                        case SPENT ->
                                Component.translatable("cofire.flame.lamp.contested", (current.ticks() + 19) / 20);
                        case MISSING ->
                                Component.translatable("cofire.flame.lamp.restore_source", flame.neighbor().value().getName());
                        case DRY, FLOWING -> current.hint();
                        case READY ->
                                Component.translatable("cofire.flame.lamp.wrong_vent", phase, vent(flame.vents().charAt(phase - 1)));
                    };
                } else if (phase == 3 && !FireSources.trySpend(server, seed.source)) {
                    this.change(server, pos, 0);
                    message = Component.translatable("cofire.flame.lamp.draw_failed");
                } else {
                    if (phase == 3) {
                        FlameGift.drawn(player, seed.id);
                        seed.source = null;
                        seed.collector = null;
                        seed.setChanged();
                    }
                    this.change(server, pos, phase + 1);
                    if (phase == 3 && player instanceof ServerPlayer collector)
                        CofireCriteriaTriggers.CAPTURE.get().trigger(collector, seed.id);
                    message = phase < 3 ? Component.translatable("cofire.flame.lamp.next_breath",
                            vent(flame.vents().charAt(phase))) :
                            Component.translatable("cofire.flame.lamp.drawn", flame.displayName(seed.id));
                }
            }
        } else if (stack.isEmpty() && flame.gift().isPresent()) {
            FlameGift gift = flame.gift().get();
            player.sendSystemMessage(gift.status(player, seed.id));
            player.sendSystemMessage(Component.translatable("cofire.flame.lamp.heat",
                    flame.displayName(seed.id), (int) this.maxTemperature(state, server, pos), (phase - 4) * 10,
                    gift.description()).withColor(flame.color()));
            return InteractionResult.SUCCESS;
        } else message = Component.translatable("cofire.flame.lamp.heat_plain",
                flame.displayName(seed.id), (int) this.maxTemperature(state, server, pos), (phase - 4) * 10);
        player.sendSystemMessage(message);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void tick(BlockState state, @NonNull ServerLevel level, @NonNull BlockPos pos, @NonNull RandomSource random) {
        int phase = state.getValue(PHASE);
        if (phase >= 1 && phase <= 3) this.change(level, pos, 0);
        if (phase > 4) {
            this.change(level, pos, phase - 1);
            if (phase > 5) level.scheduleTick(pos, this, 200);
        }
    }
}

