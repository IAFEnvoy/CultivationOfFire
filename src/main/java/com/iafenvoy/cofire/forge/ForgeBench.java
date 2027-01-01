package com.iafenvoy.cofire.forge;

import com.iafenvoy.cofire.block.StillShapes;
import com.iafenvoy.cofire.crafting.LensWork;
import com.iafenvoy.cofire.crafting.Workshop;
import com.iafenvoy.cofire.cultivation.StudyStation;
import com.iafenvoy.cofire.cultivation.WorkshopArt;
import com.iafenvoy.cofire.item.BilletItem;
import com.iafenvoy.cofire.registry.CofireBlockEntities;
import com.iafenvoy.cofire.registry.CofireDataComponents;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.cofire.registry.CofireResourceKeys;
import com.iafenvoy.cofire.world.WorldAccess;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.NonNull;

import java.lang.ref.WeakReference;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

public final class ForgeBench extends BaseEntityBlock {
    @Override
    protected @NonNull VoxelShape getShape(@NonNull BlockState state, @NonNull BlockGetter level, @NonNull BlockPos pos, @NonNull CollisionContext context) {
        return StillShapes.FORGE_BENCH;
    }

    public ForgeBench(Properties p) {
        super(p);
    }

    public static final MapCodec<ForgeBench> CODEC = simpleCodec(ForgeBench::new);

    @Override
    protected @NonNull MapCodec<ForgeBench> codec() {
        return CODEC;
    }

    @Override
    protected @NonNull RenderShape getRenderShape(@NonNull BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, @NonNull BlockState state, @NonNull BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, CofireBlockEntities.JOB.get(), Job::tick);
    }

    @Override
    public BlockEntity newBlockEntity(@NonNull BlockPos pos, @NonNull BlockState state) {
        return new Job(pos, state);
    }

    @Override
    protected @NonNull InteractionResult useItemOn(@NonNull ItemStack stack, @NonNull BlockState state, @NonNull Level level, @NonNull BlockPos pos, @NonNull Player player, @NonNull InteractionHand hand, @NonNull BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (stack.isEmpty()) return this.useWithoutItem(state, level, pos, player, hit);
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof Job job)
            if (stack.is(CofireItems.TEXT_BLUEPRINT.get())) job.readPlan(player);
            else if (job.paused()) return InteractionResult.SUCCESS;
            else if (job.freeForge(player, hit)) return InteractionResult.SUCCESS;
            else if (stack.is(Items.PAPER)) job.assign(player, stack);
            else if (stack.is(Items.CLOCK)) job.togglePreheat(player);
            else if (job.preheating()) job.remind(player);
            else if (stack.is(CofireItems.SPARE_CAST.get())) job.insulate(player, stack);
            else if (stack.is(CofireItems.SPLIT_TONGS.get())) job.transfer(player);
            else if (stack.is(Items.STICK)) job.adjust(player, hit);
            else if (stack.is(Items.SHEARS)) job.turn(player);
            else if (stack.is(CofireItems.ARMS_JOIN_MAUL.get())) job.work(player, hit);
            else if (stack.is(Items.GLASS_BOTTLE) || stack.is(CofireItems.OIL.get())) job.cool(player, stack);
            else job.loadBillet(player);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected @NonNull InteractionResult useWithoutItem(@NonNull BlockState state, Level level, @NonNull BlockPos pos, @NonNull Player player, @NonNull BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof Job job)
            job.work(player, hit);
        return InteractionResult.SUCCESS;
    }

    public static Forge.Zone target(double x) {
        return x < .25 ? Forge.Zone.WEST : x < .5 ? Forge.Zone.CENTER : x < .75 ? Forge.Zone.EAST : Forge.Zone.ALL;
    }

    public static Forge.Wind vent(Direction face, double z) {
        if (face != Direction.UP) return Forge.Wind.CLOSED;
        return z < 1.0 / 3 ? Forge.Wind.HIGH : z < 2.0 / 3 ? Forge.Wind.LOW : Forge.Wind.HOLD;
    }

    public static final class Job extends BlockEntity implements StudyStation, WorkshopArt {
        private static final String REST = "cofire:forge_rest", MEND = "cofire:forge_mend";
        private long revealUntil;

        private boolean paused() {
            if (this.level == null || this.work.isEmpty()) return false;
            return this.work.getOrDefault(DataComponents.CUSTOM_DATA,
                    CustomData.EMPTY).copyTag().getLongOr(REST, 0) > this.level.getGameTime();
        }

        @Override
        public boolean applyArt(ServerPlayer p, int move, boolean execute) {
            if (move < 0 || move > 2 || !this.allowed(p) || !p.getUUID().equals(this.owner) || this.remaining > 0 || this.paused()
                    || this.preheating() || this.work.has(CofireDataComponents.COOLING.get())) return false;
            Forge state = this.work.get(CofireDataComponents.STATE.get());
            Identifier id = this.work.get(CofireDataComponents.PLAN.get());
            if (state == null || id == null || state.sealed() || state.inspect() == Forge.Result.SCRAP) return false;
            ForgePlan plan = this.level.registryAccess().lookupOrThrow(CofireResourceKeys.FORGE_PLAN).getValue(id);
            if (plan == null) return false;
            if (move == 0) {
                if (execute) {
                    this.revealUntil = this.level.getGameTime() + 60;
                    p.sendSystemMessage(Component.translatable("cofire.art.read", ForgeText.strain(state.strain()),
                            state.cracks(), state.coldest(), state.peak(), plan.min(), plan.max()));
                }
                return true;
            }
            DataComponentType<CustomData> data = DataComponents.CUSTOM_DATA;
            CompoundTag tag = this.work.getOrDefault(data, CustomData.EMPTY).copyTag();
            if (move == 1) {
                if (tag.contains(REST) || state.peak() <= 20) return false;
                if (execute)
                    CustomData.update(data, this.work, t -> t.putLong(REST, this.level.getGameTime() + 40));
            } else {
                int slot = p.getInventory().findSlotMatchingItem(CofireItems.IRON.get().getDefaultInstance());
                if (slot < 0 || tag.contains(MEND) || state.cracks() != 1 || state.coldest() < plan.min() || state.peak() > plan.max())
                    return false;
                if (execute) {
                    p.getInventory().getItem(slot).consume(1, p);
                    this.work.set(CofireDataComponents.STATE.get(), state.mend());
                    CustomData.update(data, this.work, t -> t.putBoolean(MEND, true));
                }
            }
            if (execute) {
                this.setChanged();
                p.sendSystemMessage(Component.translatable(move == 1 ? "cofire.art.rest" : "cofire.art.mend"), true);
            }
            return true;
        }

        private long lastFuelUse = -1;

        @Override
        public int studyBonus(UUID smith, long now) {
            return smith.equals(this.owner) && !this.work.isEmpty() && this.level instanceof ServerLevel server
                    && !Workshop.settled(server, this.work) && this.lastFuelUse >= 0 && now >= this.lastFuelUse && now - this.lastFuelUse < 20 ? 3 : 0;
        }

        private ItemStack work = ItemStack.EMPTY;
        private UUID owner, delegate;
        private Forge.Wind wind = Forge.Wind.CLOSED;
        private Forge.Zone zone = Forge.Zone.ALL;
        private int elapsed, holding;
        private Forge.Zone relaxing;
        private Forge.Move pending;
        private int remaining, weight;

        public int pressTicks() {
            return this.remaining;
        }

        private static boolean canGrip(Player player, ItemStack tool, Forge state) {
            int limit;
            if (tool.is(CofireItems.SPLIT_TONGS.get())) limit = 800;
            else if (tool.is(Items.SHEARS)) limit = 780;
            else if (tool.is(CofireItems.COOL_WRAP.get())) limit = 620;
            else {
                player.sendSystemMessage(Component.translatable("cofire.bench.hot"));
                return false;
            }
            if (state.peak() <= limit) return true;
            player.sendSystemMessage(Component.translatable("cofire.tongs.limit", state.peak(), tool.getHoverName(), limit));
            return false;
        }

        private void turn(Player player) {
            if (!this.allowed(player) || !player.getUUID().equals(this.owner) || this.remaining > 0) return;
            Forge current = this.work.get(CofireDataComponents.STATE.get());
            if (current == null || !this.furnace()) {
                player.sendSystemMessage(Component.translatable("cofire.bench.turn"));
                return;
            }
            if (!canGrip(player, player.getMainHandItem(), current)) return;
            Forge next = current.flip();
            if (current == next) return;
            this.work.set(CofireDataComponents.STATE.get(), next);
            this.holding = 0;
            this.setChanged();
            this.report(player, next);
        }

        private void finishPress() {
            Forge current = this.work.get(CofireDataComponents.STATE.get());
            Identifier id = this.work.get(CofireDataComponents.PLAN.get());
            Forge.Move move = this.pending;
            this.pending = null;
            this.holding = 0;
            if (current == null || id == null) return;
            ForgePlan plan = this.level.registryAccess().lookupOrThrow(CofireResourceKeys.FORGE_PLAN)
                    .get(ResourceKey.create(CofireResourceKeys.FORGE_PLAN, id)).map(Holder::value).orElse(null);
            if (plan == null) return;
            Forge next = current.apply(move, plan.min(), plan.max(), plan.step(), this.weight);
            this.work.set(CofireDataComponents.STATE.get(), next);
            this.level.playSound(null, this.worldPosition, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, .45F, this.weight == 2 ? .72F : 1.2F);
            if (this.owner != null && this.level.getPlayerByUUID(this.owner) instanceof Player user) {
                MutableComponent shape = next.welded() ? Component.translatable("cofire.bench.thickness", next.tip(), 18 - next.tip() - next.heel(), next.heel())
                        : Component.translatable("cofire.bench.volume", next.left(), next.right());
                Forge.Strain strain = next.strain();
                MutableComponent prefix = current == next ? Component.translatable("cofire.bench.limit") : next.cracks() > current.cracks()
                        ? Component.translatable("cofire.bench.cracked") : Component.empty();
                user.sendSystemMessage(prefix.append(Component.translatable("cofire.bench.shape", shape,
                        face(strain), strain.west(), strain.center(), strain.east(), next.cracks())));
                if (plan.practice()) {
                    user.sendSystemMessage(Component.translatable("cofire.bench.practice", ForgeText.bend(strain)));
                }
                this.report(user, next);
            }
        }

        // A timer is an operator command. Reloading the bench leaves the paid heat intact but disarms it.
        private int preheatTicks;
        private WeakReference<Player> operator;

        private boolean preheating() {
            return this.preheatTicks > 0;
        }

        private void remind(Player player) {
            if (player instanceof ServerPlayer server)
                server.sendSystemMessage(Component.translatable("cofire.preheat.active"), true);
        }

        private boolean assembled() {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos stove = this.worldPosition.relative(side);
                BlockPos bath = this.worldPosition.relative(side.getOpposite());
                if (this.level.hasChunkAt(stove) && this.level.hasChunkAt(bath)
                        && this.level.getBlockState(stove).is(Blocks.FURNACE)
                        && this.level.getBlockState(stove.above()).is(Blocks.BRICK_WALL)
                        && this.level.getBlockState(bath).is(Blocks.WATER_CAULDRON)) return true;
            }
            return false;
        }

        private void togglePreheat(Player player) {
            if (!this.allowed(player)) return;
            if (this.work.isEmpty() || !player.getUUID().equals(this.owner)) {
                player.sendSystemMessage(Component.translatable(this.work.isEmpty() ? "cofire.bench.load" : "cofire.bench.other"));
                return;
            }
            if (this.preheating()) {
                this.preheatTicks = 0;
                player.sendSystemMessage(Component.translatable("cofire.preheat.cancel"));
                return;
            }
            if (this.remaining > 0 || this.controlled || this.work.has(CofireDataComponents.COOLING.get())) {
                player.sendSystemMessage(Component.translatable("cofire.preheat.busy"));
                return;
            }
            this.preheat(player, false);
        }

        private void preheat(Player player, boolean advance) {
            this.preheatTicks = 0;
            if (!this.assembled()) {
                player.sendSystemMessage(Component.translatable("cofire.preheat.layout"));
                return;
            }
            Forge current = this.work.get(CofireDataComponents.STATE.get());
            Identifier key = this.work.get(CofireDataComponents.PLAN.get());
            ForgePlan plan = key == null ? null : this.level.registryAccess().lookupOrThrow(CofireResourceKeys.FORGE_PLAN)
                    .get(ResourceKey.create(CofireResourceKeys.FORGE_PLAN, key)).map(Holder::value).orElse(null);
            if (plan == null || current == null || current.sealed() || current.inspect() == Forge.Result.SCRAP) {
                player.sendSystemMessage(Component.translatable("cofire.preheat.invalid"));
                return;
            }
            if (current.coldest() < plan.min()) {
                Forge next = current.apply(Forge.Move.HEAT, plan.min(), plan.max(), plan.step());
                if (next.equals(current) || next.peak() > plan.max()) {
                    player.sendSystemMessage(Component.translatable("cofire.preheat.limit"));
                    return;
                }
                if (!advance) {
                    this.operator = new WeakReference<>(player);
                    this.preheatTicks = 20;
                    this.remind(player);
                    return;
                }
                this.work.set(CofireDataComponents.STATE.get(), next);
                this.setChanged();
                if (next.secondsLeft() < current.secondsLeft()) this.lastFuelUse = this.level.getGameTime();
                current = next;
                if (this.level instanceof ServerLevel server)
                    glow(server, this.worldPosition, .5, next.heat(), plan);
                if (current.coldest() < plan.min()) {
                    this.preheatTicks = 20;
                    if (player instanceof ServerPlayer viewer)
                        viewer.sendSystemMessage(Component.translatable("cofire.preheat.progress", current.coldest(), plan.min(), current.fuel()), true);
                    return;
                }
            }
            player.sendSystemMessage(Component.translatable(current.peak() > plan.max() ? "cofire.preheat.limit" : "cofire.preheat.ready",
                    current.coldest(), current.peak()));
        }

        private boolean controlled, sandBed;

        private BlockPos adjacent(Block block) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos at = this.worldPosition.relative(side);
                if (this.level.hasChunkAt(at) && this.level.getBlockState(at).is(block)) return at;
            }
            return null;
        }

        private void cool(Player player, ItemStack tool) {
            if (!this.allowed(player) || !player.getUUID().equals(this.owner) || this.remaining > 0) return;
            Forge.Medium medium = Quench.select(tool, this.adjacent(Blocks.SAND) != null);
            BlockPos bath = switch (medium) {
                case WATER -> this.adjacent(Blocks.WATER_CAULDRON);
                case OIL -> this.adjacent(Blocks.CAULDRON);
                default -> this.worldPosition;
            };
            if (bath == null) {
                player.sendSystemMessage(Component.translatable(medium == Forge.Medium.WATER ? "cofire.bench.water" : "cofire.bench.empty"));
                return;
            }
            if (Quench.start(player, this.work, bath, tool, medium == Forge.Medium.SAND)) {
                this.stop();
                this.sandBed = medium == Forge.Medium.SAND;
                this.setChanged();
            }
        }

        public Forge.Wind wind() {
            return this.wind;
        }

        public Forge.Zone zone() {
            return this.zone;
        }

        private final SpiderBowForging bow = new SpiderBowForging();
        private final BankHookForging hook = new BankHookForging();
        private final JawForging jaws = new JawForging();
        private final EchoForging echo = new EchoForging();

        private boolean freeForge(Player player, BlockHitResult hit) {
            if (!this.work.isEmpty() || !this.allowed(player) || hit.getDirection() != Direction.UP) return false;
            BlockPos source = this.worldPosition.below();
            BlockState fire = this.level.getBlockState(source);
            boolean permitted = WorldAccess.allows((ServerLevel) this.level, player, source, FormationProtection.Action.INTERACT);
            if (player instanceof ServerPlayer smith
                    && LensWork.mount(smith, hit, permitted && FreeForge.hot(fire))) {
                this.echo.reset();
                return true;
            }
            if (PagodaFitting.strike(player, hit)) return true;
            if (ChimeFitting.strike(player, hit)) return true;
            if (BootFitting.strike(player, hit)) return true;
            if (this.bow.strike(player, hit, permitted && FreeForge.hot(fire))) return true;
            if (this.hook.strike(player, hit, permitted && FreeForge.hot(fire))) return true;
            if (this.jaws.strike(player, hit, permitted && FreeForge.hot(fire))) return true;
            if (this.echo.strike(player, hit, permitted && FreeForge.hot(fire))) return true;
            return FreeForge.strike(player, hit, fire, permitted);
        }

        private boolean furnace() {
            if (FreeForge.hot(this.level.getBlockState(this.worldPosition.below()))) return true;
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos at = this.worldPosition.relative(side);
                if (this.level.hasChunkAt(at) && this.level.getBlockState(at).is(Blocks.FURNACE)) return true;
            }
            return false;
        }

        private int insulatedTicks;

        private void insulate(Player player, ItemStack cast) {
            if (!this.allowed(player) || !player.getUUID().equals(this.owner)) return;
            Forge current = this.work.get(CofireDataComponents.STATE.get());
            DataComponentType<CustomData> key = DataComponents.CUSTOM_DATA;
            CustomData tag = this.work.getOrDefault(key, CustomData.EMPTY);
            if (current == null || !this.controlled || current.sealed() || current.peak() <= 20 || this.wind != Forge.Wind.CLOSED
                    || current.inspect() == Forge.Result.SCRAP || this.work.has(CofireDataComponents.COOLING.get())) {
                player.sendSystemMessage(Component.translatable("cofire.cast.site"));
                return;
            }
            if (tag.copyTag().getBooleanOr("cofire:cast_used", false)) {
                player.sendSystemMessage(Component.translatable("cofire.cast.used"));
                return;
            }
            CustomData.update(key, this.work, t -> t.putBoolean("cofire:cast_used", true));
            this.insulatedTicks = 100;
            cast.consume(1, player);
            this.setChanged();
            player.sendSystemMessage(Component.translatable("cofire.cast.fit"));
        }

        private void stop() {
            this.insulatedTicks = 0;
            this.wind = Forge.Wind.CLOSED;
            this.preheatTicks = 0;
            this.sandBed = false;
            this.controlled = false;
            this.elapsed = this.holding = this.remaining = 0;
            this.pending = null;
            this.relaxing = null;
        }

        private void adjust(Player player, BlockHitResult hit) {
            if (!this.allowed(player) || !player.getUUID().equals(this.owner) || !this.work.has(CofireDataComponents.STATE.get()))
                return;
            Forge state = this.work.get(CofireDataComponents.STATE.get());
            if (state.sealed() || state.inspect() == Forge.Result.SCRAP) return;
            Vec3 point = hit.getLocation().subtract(this.worldPosition.getX(), this.worldPosition.getY(), this.worldPosition.getZ());
            if (point.x < 0 || point.x > 1 || point.z < 0 || point.z > 1 || point.y < 0 || point.y > 1) return;
            Forge.Wind mode = vent(hit.getDirection(), point.z);
            if (mode != Forge.Wind.CLOSED && (!this.furnace() || state.secondsLeft() == 0)) {
                player.sendSystemMessage(Component.translatable("cofire.bench.fuel"));
                return;
            }
            Forge.Zone target = target(point.x);
            if (mode != this.wind || this.zone != target) this.holding = 0;
            if (this.work.has(CofireDataComponents.COOLING.get()) && mode == Forge.Wind.CLOSED) return;
            this.work.remove(CofireDataComponents.COOLING.get());
            this.sandBed = false;
            this.controlled = true;
            this.wind = mode;
            this.zone = target;
            this.setChanged();
            this.report(player, state);
        }

        private void report(Player player, Forge state) {
            if (!state.burnt() && player instanceof ServerPlayer viewer
                    && Quench.previewing(viewer, this.work)) return;
            MutableComponent mode = Component.translatable("cofire.bench." + this.wind.name().toLowerCase(Locale.ROOT));
            MutableComponent target = Component.translatable("cofire.bench." + this.zone.name().toLowerCase(Locale.ROOT));
            Forge.Strain strain = state.strain();
            MutableComponent report = Component.translatable("cofire.bench.report", target, mode, state.west(), state.heat(), state.east(),
                    state.secondsLeft(), state.westBurn(), state.centerBurn(), state.eastBurn(), face(strain),
                    strain.west(), strain.center(), strain.east());
            if (this.remaining > 0) report.append(Component.translatable("cofire.bench.pending", this.remaining));
            if (player instanceof ServerPlayer server)
                server.sendSystemMessage(state.burnt() ? Component.translatable("cofire.bench.burnt") : report, true);
        }

        private static Component face(Forge.Strain strain) {
            return Component.translatable(strain.flipped() ? "cofire.quench.back" : "cofire.quench.front");
        }

        private static void glow(ServerLevel world, BlockPos pos, double offset, int heat, ForgePlan plan) {
            if (heat <= 20) return;
            int color = heat > plan.max() ? 0xfff1b4 : heat >= plan.min() ? 0xff9728 : 0x9d3325;
            DustParticleOptions dust = new DustParticleOptions(color, .85f);
            world.sendParticles(dust, pos.getX() + offset, pos.getY() + 1.08, pos.getZ() + .5, 5, .052, .02, .08, 0);
        }

        private static void tick(Level world, BlockPos pos, BlockState block, Job job) {
            if (world instanceof ServerLevel server && job.discardSettled(server)) return;
            if (job.revealUntil > world.getGameTime() && world.getGameTime() % 5 == 0 && job.owner != null
                    && world.getPlayerByUUID(job.owner) instanceof ServerPlayer p) {
                Forge f = job.work.get(CofireDataComponents.STATE.get());
                if (f != null) {
                    int[] load = {f.strain().west(), f.strain().center(), f.strain().east()};
                    for (int i = 0; i < 3; i++)
                        if (load[i] != 0) p.level().sendParticles(p,
                                ParticleTypes.CRIT, false, false,
                                pos.getX() + (i + .5) / 3, pos.getY() + 1.1, pos.getZ() + (load[i] > 0 ? .75 : .25), Math.abs(load[i]), .04, .03, .04, .01);
                }
            }
            if (job.paused()) return;
            if (ForgeTime.tick(world, job.work)) job.setChanged();
            job.bow.tick(world, pos);
            job.hook.tick(world, pos);
            job.echo.tick(world, pos, job::allowed);
            if (job.preheating() && --job.preheatTicks == 0) {
                Player operator = job.operator.get();
                if (operator != null && operator.isAlive() && operator.getUUID().equals(job.owner) && job.allowed(operator))
                    job.preheat(operator, true);
            }
            if (world instanceof ServerLevel server && job.advanceCooling(server, pos, true)) job.setChanged();
            if (job.remaining > 0) {
                job.setChanged();
                if (--job.remaining == 0) job.finishPress();
                if (job.controlled) job.holding = 0;
                job.advanceHeat(world, pos, true);
            } else job.advanceHeat(world, pos, false);
        }

        private boolean advanceCooling(ServerLevel server, BlockPos pos, boolean report) {
            Long due = this.work.get(CofireDataComponents.COOLING.get());
            if (due == null || server.getGameTime() < due) return false;
            if (this.sandBed && this.adjacent(Blocks.SAND) == null) this.sandBed = false;
            Player viewer = report && this.owner != null ? server.getPlayerByUUID(this.owner) : null;
            Quench.advance(this.work, server, this.sandBed, viewer != null && viewer.distanceToSqr(pos.getCenter()) <= 64 ? viewer : null);
            return true;
        }

        private void advanceHeat(Level world, BlockPos pos, boolean pressing) {
            if (!this.controlled) return;
            Forge current = this.work.get(CofireDataComponents.STATE.get());
            if (current == null || current.sealed() || current.inspect() == Forge.Result.SCRAP) {
                this.stop();
                this.setChanged();
                return;
            }
            this.setChanged();
            boolean insulated = this.insulatedTicks > 0;
            if (insulated) this.insulatedTicks--;
            if (++this.elapsed < 20) {
                if (!pressing && this.wind == Forge.Wind.HOLD && current.stress() != 0) this.hold(current);
                return;
            }
            this.elapsed = 0;
            Identifier key = this.work.get(CofireDataComponents.PLAN.get());
            ForgePlan plan = key == null ? null : world.registryAccess().lookupOrThrow(CofireResourceKeys.FORGE_PLAN)
                    .get(ResourceKey.create(CofireResourceKeys.FORGE_PLAN, key)).map(Holder::value).orElse(null);
            if (plan == null) {
                this.stop();
                return;
            }
            if (current.secondsLeft() == 0 || !this.furnace()) this.wind = Forge.Wind.CLOSED;
            Forge next = current.second(this.zone, this.wind, plan.capacity(), plan.max(), insulated);
            if (next.secondsLeft() < current.secondsLeft()) this.lastFuelUse = world.getGameTime();
            this.work.set(CofireDataComponents.STATE.get(), next);
            if (!pressing && this.wind == Forge.Wind.HOLD) next = this.hold(next);
            else this.holding = 0;
            if (world instanceof ServerLevel server) {
                glow(server, pos, .18, next.west(), plan);
                glow(server, pos, .5, next.heat(), plan);
                glow(server, pos, .82, next.east(), plan);
            }
            if (next.secondsLeft() == 0) this.wind = Forge.Wind.CLOSED;
            if (next.burnt() || this.remaining == 0 && this.wind == Forge.Wind.CLOSED && next.peak() == 20) this.stop();
            if (this.owner != null && world.getPlayerByUUID(this.owner) instanceof Player user && user.distanceToSqr(pos.getCenter()) <= 64)
                this.report(user, next);
        }

        private Forge hold(Forge state) {
            Identifier key = this.work.get(CofireDataComponents.PLAN.get());
            if (key == null) return state;
            ForgePlan plan = this.level.registryAccess().lookupOrThrow(CofireResourceKeys.FORGE_PLAN)
                    .get(ResourceKey.create(CofireResourceKeys.FORGE_PLAN, key)).map(Holder::value).orElse(null);
            if (plan == null) return state;
            Forge.Zone target = state.reliefTarget(this.zone, plan.min(), plan.max());
            if (this.relaxing != target) {
                this.holding = 0;
                this.relaxing = target;
            }
            if (target == null || ++this.holding < 60) return state;
            this.holding = 0;
            Forge next = state.relieve(target, plan.min(), plan.max());
            this.work.set(CofireDataComponents.STATE.get(), next);
            if (this.owner != null && this.level.getPlayerByUUID(this.owner) instanceof Player user)
                this.report(user, next);
            return next;
        }

        public Job(BlockPos pos, BlockState state) {
            super(CofireBlockEntities.JOB.get(), pos, state);
        }

        public Workshop.Snapshot inspect() {
            return Workshop.inspect(this.work);
        }

        private boolean allowed(Player player) {
            return this.level instanceof ServerLevel server && !this.isRemoved() && player.level() == server && player.isAlive()
                    && player.distanceToSqr(this.worldPosition.getCenter()) <= 36 && player.mayBuild()
                    && !player.isSpectator() && WorldAccess.allows(server, player, this.worldPosition,
                    FormationProtection.Action.INTERACT, FormationProtection.Action.ITEM_USE) && !this.discardSettled(server);
        }

        private void readPlan(Player player) {
            if (!this.allowed(player)) return;
            if (!this.work.isEmpty() && !player.getUUID().equals(this.owner)) {
                player.sendSystemMessage(Component.translatable("cofire.bench.other"));
                return;
            }
            ItemStack sample = this.work.isEmpty() ? player.getOffhandItem() : this.work;
            if (sample.isEmpty()) sample = CofireItems.BILLET.get().getDefaultInstance();
            Identifier id = sample.get(CofireDataComponents.PLAN.get());
            ForgePlan plan = id == null ? null : player.registryAccess().lookupOrThrow(CofireResourceKeys.FORGE_PLAN).getValue(id);
            Forge state = sample.get(CofireDataComponents.STATE.get());
            if (plan == null || state == null) {
                player.sendSystemMessage(Component.translatable("cofire.plan.sample"));
                return;
            }
            player.sendSystemMessage(Component.translatable("cofire.plan.range", sample.getHoverName(), plan.min(), plan.max(), plan.step()));
            if (plan.practice()) player.sendSystemMessage(Component.translatable("cofire.plan.practice"));
            else {
                if (state.inspect() != Forge.Result.SCRAP) ForgeTime.report(player, sample, state, plan);
                List<Component> names = plan.products().stream().limit(4).map(p -> p.value().getDefaultInstance().getHoverName()).toList();
                if (state.welded() || state.left() + state.right() == 0)
                    player.sendSystemMessage(Component.translatable("cofire.plan.blades", names.get(0), names.get(1)));
                if (!state.welded())
                    player.sendSystemMessage(Component.translatable("cofire.plan.pots", names.get(2), names.get(3)));
            }
            Component shape = state.welded() ? Component.translatable("cofire.bench.thickness", state.tip(), 18 - state.tip() - state.heel(), state.heel())
                    : Component.translatable("cofire.bench.volume", state.left(), state.right());
            player.sendSystemMessage(Component.translatable("cofire.plan.current", shape, ForgeText.strain(state.strain()),
                    state.west(), state.heat(), state.east(), state.cracks()));
        }

        private void transfer(Player player) {
            if (!this.allowed(player)) return;
            if (player.distanceToSqr(this.worldPosition.getCenter()) > 12.25) {
                player.sendSystemMessage(Component.translatable("cofire.tongs.range"));
                return;
            }
            ItemStack carried = player.getOffhandItem();
            if (this.work.isEmpty()) {
                this.loadBillet(player, carried);
                return;
            }
            if (!player.getUUID().equals(this.owner)) {
                player.sendSystemMessage(Component.translatable("cofire.bench.other"));
                return;
            }
            if (carried.is(Items.STICK) && this.remaining == 0 && !this.work.has(CofireDataComponents.COOLING.get())) {
                this.turn(player);
                return;
            }
            if (!carried.isEmpty() || this.remaining > 0 || this.work.has(CofireDataComponents.COOLING.get())) {
                player.sendSystemMessage(Component.translatable("cofire.tongs.busy"));
                return;
            }
            Forge state = this.work.get(CofireDataComponents.STATE.get());
            if (state == null || this.work.getCount() != 1 || !this.work.is(CofireItems.BILLET.get())) return;
            if (!canGrip(player, player.getMainHandItem(), state)) return;
            this.release(player, InteractionHand.OFF_HAND);
            player.sendSystemMessage(Component.translatable("cofire.tongs.lift", state.peak()));
        }

        private boolean readyForPickup() {
            Forge state = this.work.get(CofireDataComponents.STATE.get());
            return state != null && state.peak() < 60 && !this.work.has(CofireDataComponents.COOLING.get())
                    && !this.preheating() && this.remaining == 0 && this.work.is(CofireItems.BILLET.get());
        }

        private void assign(Player player, ItemStack paper) {
            if (!this.allowed(player) || !player.getUUID().equals(this.owner)) return;
            Component name = paper.get(DataComponents.CUSTOM_NAME);
            if (name == null) {
                this.delegate = null;
                player.sendSystemMessage(Component.translatable("cofire.bench.revoked"));
            } else {
                if (!this.readyForPickup()) {
                    player.sendSystemMessage(Component.translatable("cofire.bench.cold_only"));
                    return;
                }
                Optional<ServerPlayer> target = Workshop.recipient((ServerLevel) this.level, player, name);
                if (target.isEmpty()) return;
                this.delegate = target.get().getUUID();
                target.get().sendSystemMessage(Component.translatable("cofire.bench.invited", player.getName(), this.worldPosition.toShortString()));
                player.sendSystemMessage(Component.translatable("cofire.bench.granted", target.get().getName()));
            }
            Workshop.assign((ServerLevel) this.level, Workshop.begin(this.work), this.delegate);
            this.setChanged();
        }

        private boolean discardSettled(ServerLevel server) {
            if (this.work.isEmpty() || !Workshop.settled(server, this.work)) return false;
            this.clearWork();
            return true;
        }

        private void release(Player player, InteractionHand hand) {
            if (this.delegate != null && !Workshop.withdrawDelegated((ServerLevel) this.level, this.work)) return;
            player.setItemInHand(hand, this.work);
            this.clearWork();
        }

        private void clearWork() {
            this.work = ItemStack.EMPTY;
            this.revealUntil = 0;
            this.stop();
            this.owner = this.delegate = null;
            this.setChanged();
        }

        public void loadBillet(Player player) {
            this.loadBillet(player, player.getMainHandItem());
        }

        private void loadBillet(Player player, ItemStack stack) {
            if (!this.allowed(player)) return;
            if (!this.work.isEmpty() || !stack.is(CofireItems.BILLET.get()) || stack.getCount() != 1 || !stack.has(CofireDataComponents.STATE.get())) {
                player.sendSystemMessage(Component.translatable(this.work.isEmpty() ? "cofire.bench.billet" : "cofire.bench.busy"));
                return;
            }
            if (Workshop.settled((ServerLevel) this.level, stack)) {
                player.sendSystemMessage(Component.translatable("cofire.proof.duplicate"));
                return;
            }
            this.stop();
            this.delegate = null;
            this.owner = player.getUUID();
            this.bow.reset();
            this.hook.reset();
            this.jaws.reset();
            this.echo.reset();
            this.lastFuelUse = -1;
            this.work = stack.split(1);
            Workshop.begin(this.work);
            this.setChanged();
            player.sendSystemMessage(Component.translatable("cofire.bench.help"));
        }

        public void work(Player player, BlockHitResult hit) {
            if (this.paused()) return;
            boolean maul = player.getMainHandItem().is(CofireItems.ARMS_JOIN_MAUL.get());
            if (!this.allowed(player) || (!maul && !player.getMainHandItem().isEmpty()) || !this.worldPosition.equals(hit.getBlockPos()))
                return;
            if (Workshop.delegated((ServerLevel) this.level, this.work.get(CofireDataComponents.BATCH.get()), this.delegate, player.getUUID()) && !maul && hit.getDirection().getAxis().isHorizontal()
                    && this.readyForPickup()) {
                this.release(player, InteractionHand.MAIN_HAND);
                return;
            }
            if (this.work.isEmpty() || this.owner != null && !player.getUUID().equals(this.owner)) {
                player.sendSystemMessage(Component.translatable(this.work.isEmpty() ? "cofire.bench.load" : "cofire.bench.other"));
                return;
            }
            Vec3 point = hit.getLocation().subtract(this.worldPosition.getX(), this.worldPosition.getY(), this.worldPosition.getZ());
            if (this.preheating()) {
                this.remind(player);
                return;
            }
            int cell = Math.clamp((int) (point.z * 3), 0, 2) * 3 + Math.clamp((int) (point.x * 3), 0, 2);
            if (this.remaining > 0) {
                player.sendSystemMessage(Component.translatable("cofire.bench.press", this.remaining));
                return;
            }
            if (maul && (hit.getDirection() != Direction.UP || cell != 3 && cell != 5)) {
                player.sendSystemMessage(Component.translatable("cofire.plan.maul"));
                return;
            }
            if (hit.getDirection() != Direction.UP || cell == 8) {
                Forge hot = this.work.get(CofireDataComponents.STATE.get());
                ItemStack cloth = player.getOffhandItem();
                if (hot != null && hot.peak() >= 60 && !canGrip(player, cloth, hot)) return;
                if (hot != null && hot.peak() >= 60 && cloth.is(CofireItems.COOL_WRAP.get())) {
                    cloth.consume(1, player);
                    if (player.isOnFire()) {
                        player.sendSystemMessage(Component.translatable("cofire.wrap.burn"));
                        return;
                    }
                    player.sendSystemMessage(Component.translatable("cofire.wrap.lift"));
                }
                this.release(player, InteractionHand.MAIN_HAND);
                return;
            }
            Forge current = this.work.get(CofireDataComponents.STATE.get());
            if (current == null) {
                player.sendSystemMessage(Component.translatable("cofire.bench.side"));
                return;
            }
            Forge.Move move = switch (cell) {
                case 0 -> Forge.Move.HEAT;
                case 1 -> Forge.Move.RELIEVE;
                case 2 -> Forge.Move.COOL;
                case 3 -> player.isShiftKeyDown() ? Forge.Move.RETURN_LEFT : Forge.Move.PRESS_LEFT;
                case 4 -> Forge.Move.WELD;
                case 5 -> player.isShiftKeyDown() ? Forge.Move.RETURN_RIGHT : Forge.Move.PRESS_RIGHT;
                case 6 -> Forge.Move.SEAL;
                default -> Forge.Move.TEST;
            };
            if (this.controlled && cell < 2) {
                player.sendSystemMessage(Component.translatable("cofire.bench.control"));
                return;
            }
            if (move == Forge.Move.COOL) {
                this.cool(player, ItemStack.EMPTY);
                return;
            }
            if (cell < 2 && !this.furnace()) {
                player.sendSystemMessage(Component.translatable("cofire.bench.furnace"));
                return;
            }
            if (move == Forge.Move.PRESS_LEFT || move == Forge.Move.PRESS_RIGHT ||
                    move == Forge.Move.RETURN_LEFT || move == Forge.Move.RETURN_RIGHT) {
                if (current.sealed() || current.inspect() == Forge.Result.SCRAP) return;
                if (!ForgeTime.canShape(player, this.work, current, move)) return;
                this.holding = 0;
                this.pending = move;
                this.weight = maul || player.getOffhandItem().is(Items.IRON_INGOT) ? 2 : 1;
                this.remaining = 20 * this.weight;
                this.setChanged();
                this.report(player, current);
                return;
            }
            BilletItem.operate(new UseOnContext(player, InteractionHand.MAIN_HAND, hit), this.work, current, move, output -> {
                this.stop();
                this.work = output;
                this.setChanged();
            });
            this.setChanged();
            this.level.playSound(null, this.worldPosition, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, .35F, 1.2F);
        }

        @Override
        protected void saveAdditional(@NonNull ValueOutput output) {
            super.saveAdditional(output);
            if (this.controlled) {
                output.putInt("wind", this.wind.ordinal());
                output.putInt("zone", this.zone.ordinal());
                output.putInt("elapsed", this.elapsed);
                output.putInt("hold_ticks", this.holding);
                output.putInt("insulated_ticks", this.insulatedTicks);
            }
            if (this.remaining > 0) {
                output.putInt("press_ticks", this.remaining);
                output.putInt("press_weight", this.weight);
                output.putString("press_move", this.pending.name());
            }
            if (this.relaxing != null) output.putInt("relaxing", this.relaxing.ordinal());
            if (this.sandBed) output.putBoolean("sand_bed", true);
            output.store("work", ItemStack.OPTIONAL_CODEC, this.work);
            if (this.owner != null) output.store("owner", UUIDUtil.CODEC, this.owner);
            if (this.delegate != null) output.store("delegate", UUIDUtil.CODEC, this.delegate);
        }

        @Override
        protected void loadAdditional(@NonNull ValueInput input) {
            super.loadAdditional(input);
            this.stop();
            int mode = input.getIntOr("wind", -1), target = input.getIntOr("zone", -1);
            if (mode >= 0 && mode < Forge.Wind.values().length && target >= 0 && target < Forge.Zone.values().length) {
                this.wind = Forge.Wind.values()[mode];
                this.zone = Forge.Zone.values()[target];
                this.controlled = true;
                this.elapsed = Math.clamp(input.getIntOr("elapsed", 0), 0, 19);
                this.holding = Math.clamp(input.getIntOr("hold_ticks", 0), 0, 59);
                this.insulatedTicks = Math.clamp(input.getIntOr("insulated_ticks", 0), 0, 100);
            }
            int selected = input.getIntOr("relaxing", -1);
            if (this.controlled && selected >= 0 && selected < 3) this.relaxing = Forge.Zone.values()[selected];
            int count = input.getIntOr("press_ticks", 0);
            this.weight = input.getIntOr("press_weight", 0);
            if ((this.weight == 1 || this.weight == 2) && count > 0 && count <= 20 * this.weight) {
                String move = input.getStringOr("press_move", "");
                for (Forge.Move candidate : new Forge.Move[]{Forge.Move.PRESS_LEFT, Forge.Move.PRESS_RIGHT, Forge.Move.RETURN_LEFT, Forge.Move.RETURN_RIGHT}) {
                    if (candidate.name().equals(move)) {
                        this.pending = candidate;
                        this.remaining = count;
                    }
                }
            }
            this.work = input.read("work", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
            this.sandBed = this.work.has(CofireDataComponents.COOLING.get()) && input.getBooleanOr("sand_bed", false);
            this.owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
            this.delegate = this.owner == null ? null : input.read("delegate", UUIDUtil.CODEC).orElse(null);
        }

        @Override
        public void preRemoveSideEffects(@NonNull BlockPos pos, @NonNull BlockState state) {
            if (this.level instanceof ServerLevel server && !this.work.isEmpty() && !this.discardSettled(server)) {
                // Settle elapsed sand cooling before the workpiece loses contact with the bed.
                this.advanceCooling(server, pos, false);
                ItemStack released = this.work;
                this.work = ItemStack.EMPTY;
                popResource(this.level, pos, released);
            }
            super.preRemoveSideEffects(pos, state);
        }
    }
}
