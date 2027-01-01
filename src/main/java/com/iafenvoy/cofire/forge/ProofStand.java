package com.iafenvoy.cofire.forge;

import com.iafenvoy.cofire.block.StillShapes;
import com.iafenvoy.cofire.crafting.Workshop;
import com.iafenvoy.cofire.cultivation.StudyStation;
import com.iafenvoy.cofire.registry.CofireBlockEntities;
import com.iafenvoy.cofire.registry.CofireDataComponents;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.cofire.registry.CofireResourceKeys;
import com.iafenvoy.cofire.world.WorldAccess;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import com.iafenvoy.saturn.data.cost.CostPayment;
import com.iafenvoy.saturn.data.cost.context.CostContext;
import com.iafenvoy.saturn.runtime.resulting.Result;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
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
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.NonNull;

import java.util.Optional;
import java.util.UUID;

public final class ProofStand extends BaseEntityBlock {
    @Override
    protected @NonNull VoxelShape getShape(@NonNull BlockState state, @NonNull BlockGetter level, @NonNull BlockPos pos, @NonNull CollisionContext context) {
        return StillShapes.PROOF_STAND;
    }

    public static int repairs(ItemStack stack) {
        return stack.getOrDefault(CofireDataComponents.REPAIRS.get(), 0);
    }

    public static void knead(ItemStack work, Player user) {
        Forge state = work.get(CofireDataComponents.STATE.get());
        if (state == null) return;
        MutableComponent verdict = switch (state.inspect()) {
            case SWORD, KNIFE -> Component.translatable("cofire.proof.balance");
            case POT -> Component.translatable("cofire.proof.clear");
            case PAN -> Component.translatable("cofire.proof.leak");
            case SCRAP -> Component.translatable("cofire.proof.broken");
            case WORK ->
                    state.stress() != 0 ? Component.empty().append(ForgeText.bend(state.strain())).append(" · ").append(ForgeText.strain(state.strain())) :
                            Component.translatable(state.peak() >= 60 ? "cofire.proof.warm" : state.welded() ? "cofire.proof.thickness" : "cofire.proof.volume");
        };
        work.set(CofireDataComponents.STATE.get(), Forge.NEW);
        work.remove(CofireDataComponents.COOLING.get());
        work.remove(CofireDataComponents.BATCH.get());
        work.remove(CofireDataComponents.REPAIRS.get());
        work.remove(CofireDataComponents.REJECTED.get());
        user.sendSystemMessage(Component.translatable("cofire.proof.reset", verdict));
    }

    public ProofStand(Properties p) {
        super(p);
    }

    public static final MapCodec<ProofStand> CODEC = simpleCodec(ProofStand::new);

    @Override
    protected @NonNull MapCodec<ProofStand> codec() {
        return CODEC;
    }

    @Override
    protected @NonNull RenderShape getRenderShape(@NonNull BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(@NonNull BlockPos pos, @NonNull BlockState state) {
        return new Trial(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level world, @NonNull BlockState state, @NonNull BlockEntityType<T> type) {
        return world.isClientSide() ? null : createTickerHelper(type, CofireBlockEntities.TRIAL.get(), Trial::tick);
    }

    @Override
    protected @NonNull InteractionResult useItemOn(@NonNull ItemStack held, @NonNull BlockState state, @NonNull Level world, @NonNull BlockPos pos, @NonNull Player user, @NonNull InteractionHand hand, @NonNull BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        return this.useWithoutItem(state, world, pos, user, hit);
    }

    @Override
    protected @NonNull InteractionResult useWithoutItem(@NonNull BlockState state, Level world, @NonNull BlockPos pos, @NonNull Player user, @NonNull BlockHitResult hit) {
        if (!world.isClientSide() && world.getBlockEntity(pos) instanceof Trial t) t.use(user, hit);
        return InteractionResult.SUCCESS;
    }

    public static final class Trial extends BlockEntity implements StudyStation {
        private ItemStack work = ItemStack.EMPTY;
        private UUID owner, delegate;

        @Override
        public int studyBonus(UUID smith, long now) {
            return smith.equals(this.owner) && this.sides == 3 && this.elapsed > 0 && this.elapsed < this.duration
                    && this.level instanceof ServerLevel server && !Workshop.settled(server, this.work) ? 1 : 0;
        }

        private int sides, elapsed;
        private static final int BASE = 60;
        private int duration = BASE;

        public int duration() {
            return this.duration;
        }

        public Trial(BlockPos pos, BlockState state) {
            super(CofireBlockEntities.TRIAL.get(), pos, state);
        }

        public Workshop.Snapshot inspect() {
            return Workshop.inspect(this.work);
        }

        public int sides() {
            return this.sides;
        }

        public int elapsed() {
            return this.elapsed;
        }

        private static void tick(Level level, BlockPos pos, BlockState block, Trial t) {
            if (t.sides == 0 || !(level instanceof ServerLevel world)) return;
            Forge state = t.work.get(CofireDataComponents.STATE.get());
            if (state == null) return;
            if (t.sides == 3 && t.elapsed < t.duration) {
                t.elapsed++;
                t.setChanged();
                if (t.elapsed == t.duration)
                    world.playSound(null, pos, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, .25f,
                            state.inspect() == Forge.Result.WORK ? .6f : 1.4f);
            }
            if (world.getGameTime() % 5 != 0) return;
            boolean mixed = !state.welded() && !state.sealed() && t.sides == 3 && t.elapsed >= t.duration - Math.min(BASE / 2, t.duration / 2);
            for (int side = 0; side < 2; side++) {
                if ((t.sides & (1 << side)) == 0) continue;
                double y = 1.12;
                if (state.welded()) {
                    int tilt = Math.clamp(state.imbalance() + state.strain().west() - state.strain().east(), -2, 2);
                    y += .045 * (side == 0 ? tilt : -tilt);
                }
                int color = state.welded() ? 0xffd074 : mixed ? 0xa879c8 : side == 0 ? 0x35c9fa : 0xff6853;
                world.sendParticles(new DustParticleOptions(color, .8f), pos.getX() + .22 + .56 * side, pos.getY() + y, pos.getZ() + .5, 6, .07, .015, .09, 0);
            }
        }

        private void clear() {
            this.duration = BASE;
            this.work = ItemStack.EMPTY;
            this.owner = this.delegate = null;
            this.sides = this.elapsed = 0;
            this.setChanged();
        }

        private void take(Player user) {
            if (this.delegate != null && !Workshop.withdrawDelegated((ServerLevel) this.level, this.work)) return;
            user.setItemInHand(InteractionHand.MAIN_HAND, this.work);
            this.clear();
        }

        private void use(Player user, BlockHitResult hit) {
            if (!(this.level instanceof ServerLevel world) || user.level() != world || !user.isAlive()
                    || user.isSpectator() || !user.mayBuild()
                    || !WorldAccess.allows(world, user, this.worldPosition, FormationProtection.Action.INTERACT, FormationProtection.Action.ITEM_USE)
                    || user.distanceToSqr(this.worldPosition.getCenter()) > 36 || !this.worldPosition.equals(hit.getBlockPos()))
                return;
            ItemStack held = user.getMainHandItem();
            if (this.work.isEmpty()) {
                Forge state = held.get(CofireDataComponents.STATE.get());
                if (!held.is(CofireItems.BILLET.get()) || held.getCount() != 1 || state == null || !held.has(CofireDataComponents.PLAN.get())) {
                    user.sendSystemMessage(Component.translatable("cofire.proof.cold"));
                    return;
                }
                if (this.level instanceof ServerLevel server && Workshop.settled(server, held)) {
                    user.sendSystemMessage(Component.translatable("cofire.proof.duplicate"));
                    return;
                }
                if (state.peak() >= 60 && state.inspect() != Forge.Result.SCRAP) {
                    user.sendSystemMessage(Component.translatable("cofire.proof.hot"));
                    return;
                }
                Forge old = held.get(CofireDataComponents.REJECTED.get());
                if (old != null && old.sameLoad(state) && state.inspect() != Forge.Result.SCRAP) {
                    user.sendSystemMessage(Component.translatable("cofire.proof.unchanged", 3 - repairs(held)));
                    return;
                }
                ForgePlan plan = this.level.registryAccess().lookupOrThrow(CofireResourceKeys.FORGE_PLAN).getValue(held.get(CofireDataComponents.PLAN.get()));
                if (plan == null) {
                    user.sendSystemMessage(Component.translatable("cofire.proof.missing"));
                    return;
                }
                if (!ForgeTime.canTest(user, held, state, plan)) return;
                int seconds = state.welded() ? plan.bladeSeconds() : plan.vesselSeconds();
                boolean scrap = state.inspect() == Forge.Result.SCRAP;
                int extra = repairs(held) == 0 || scrap ? 0 : 2 * seconds;
                this.duration = (scrap || plan.practice() ? BASE : 4 * seconds) + extra;
                if (extra > 0) user.sendSystemMessage(Component.translatable("cofire.proof.extra", extra));
                this.work = held.split(1);
                this.work.remove(CofireDataComponents.COOLING.get());
                this.owner = user.getUUID();
                Workshop.begin(this.work);
                this.sides = this.elapsed = 0;
                this.setChanged();
                user.sendSystemMessage(Component.translatable(state.inspect() == Forge.Result.SCRAP ? "cofire.proof.scrap" : state.welded() ? "cofire.proof.weights" : "cofire.proof.fill"));
                return;
            }
            boolean proxy = !user.getUUID().equals(this.owner);
            boolean paper = !proxy && held.is(Items.PAPER);
            if ((proxy && !Workshop.delegated(world, this.work.get(CofireDataComponents.BATCH.get()), this.delegate, user.getUUID())) || (!paper && !held.isEmpty())) {
                user.sendSystemMessage(Component.translatable("cofire.proof.owner"));
                return;
            }
            if (this.level instanceof ServerLevel server && Workshop.settled(server, this.work)) {
                this.clear();
                user.sendSystemMessage(Component.translatable("cofire.proof.stale"));
                return;
            }
            if ((paper || proxy) && (hit.getDirection() != Direction.UP || this.sides != 3 || this.elapsed < this.duration))
                return;
            if (hit.getDirection() != Direction.UP) {
                this.take(user);
                return;
            }
            double x = hit.getLocation().x - this.worldPosition.getX();
            if (x < 0 || x > 1 || ((paper || proxy) && (x < 1.0 / 3 || x > 2.0 / 3))) return;
            Forge state = this.work.get(CofireDataComponents.STATE.get());
            if (state == null) {
                if (paper || proxy) return;
                this.take(user);
                return;
            }
            if (state.inspect() != Forge.Result.SCRAP) {
                int side = x < 1.0 / 3 ? 1 : x > 2.0 / 3 ? 2 : 0;
                if (side != 0) {
                    if ((this.sides & side) == 0) {
                        this.sides |= side;
                        this.setChanged();
                        this.level.playSound(null, this.worldPosition, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, .3f, side == 1 ? .9f : 1.2f);
                    }
                    user.sendSystemMessage(this.sides == 3 ? Component.translatable("cofire.proof.loaded", Math.ceilDiv(this.duration - this.elapsed, 20)) : Component.translatable(side == 1 ? "cofire.proof.west" : "cofire.proof.east"));
                    return;
                }
                if (this.sides != 3 || this.elapsed < this.duration) {
                    user.sendSystemMessage(this.sides != 3 ? Component.translatable("cofire.proof.incomplete") : Component.translatable("cofire.proof.wait", Math.ceilDiv(this.duration - this.elapsed, 20)));
                    return;
                }
            }
            Identifier id = this.work.get(CofireDataComponents.PLAN.get());
            ForgePlan plan = id == null ? null : this.level.registryAccess().lookupOrThrow(CofireResourceKeys.FORGE_PLAN)
                    .get(ResourceKey.create(CofireResourceKeys.FORGE_PLAN, id)).map(Holder::value).orElse(null);
            if (plan == null) {
                user.sendSystemMessage(Component.translatable("cofire.proof.retrieve"));
                return;
            }
            Forge.Result result = state.inspect();
            boolean success = result != Forge.Result.SCRAP && result != Forge.Result.WORK;
            if ((proxy || paper) && (!success || plan.practice())) return;
            if (paper) {
                Component name = held.get(DataComponents.CUSTOM_NAME);
                if (name == null) {
                    this.delegate = null;
                    user.sendSystemMessage(Component.translatable("cofire.proof.revoked"));
                } else {
                    Optional<ServerPlayer> target = Workshop.recipient(world, user, name);
                    if (target.isEmpty()) return;
                    this.delegate = target.get().getUUID();
                    target.get().sendSystemMessage(Component.translatable("cofire.proof.invited", user.getName(), this.worldPosition.toShortString()));
                    user.sendSystemMessage(Component.translatable("cofire.proof.granted", target.get().getName()));
                }
                Workshop.assign(world, Workshop.begin(this.work), this.delegate);
                this.setChanged();
                return;
            }
            Player smith = proxy ? world.getPlayerByUUID(this.owner) : user;
            if (smith == null || !smith.isAlive() || smith.isSpectator()) {
                user.sendSystemMessage(Component.translatable("cofire.proof.absent"));
                return;
            }
            if (plan.practice()) {
                knead(this.work, user);
                this.take(user);
                return;
            }
            int count = repairs(this.work);
            if (result == Forge.Result.WORK && count < 2) {
                this.work.set(CofireDataComponents.REPAIRS.get(), count + 1);
                this.work.set(CofireDataComponents.REJECTED.get(), state);
                MutableComponent reason = state.stress() > 0 ? Component.translatable("cofire.proof.relieve", ForgeText.strain(state.strain())) :
                        state.welded() ? Component.translatable("cofire.proof.adjust", state.tip(), 18 - state.tip() - state.heel(), state.heel()) :
                                Component.translatable("cofire.proof.equal", state.left(), state.right());
                user.sendSystemMessage(Component.translatable("cofire.proof.repair", reason, count + 1));
                this.take(user);
                return;
            }
            ItemStack output = success ? plan.make(state, count) : plan.products().get(4).value().getDefaultInstance();
            if (success && !plan.costs().isEmpty() && CostPayment.pay(plan.costs(), CostContext.of(smith, "cofire:forging")) instanceof Result.FailureResult<?>) {
                user.sendSystemMessage(Component.translatable("cofire.proof.cost"));
                return;
            }
            UUID batch = Workshop.begin(this.work);
            user.setItemInHand(InteractionHand.MAIN_HAND, output);
            this.clear();
            Workshop.finish(new UseOnContext(smith, InteractionHand.MAIN_HAND, hit), Workshop.Craft.FORGING, batch, output, success);
            user.sendSystemMessage(Component.translatable(!success ? "cofire.proof.ruined" : result == Forge.Result.PAN ? "cofire.proof.pan" : result == Forge.Result.POT ? "cofire.proof.clear" : "cofire.proof.balance").append(" · ").append(output.getHoverName()));
        }

        @Override
        protected void saveAdditional(@NonNull ValueOutput out) {
            super.saveAdditional(out);
            out.store("work", ItemStack.OPTIONAL_CODEC, this.work);
            if (this.owner != null) out.store("owner", UUIDUtil.CODEC, this.owner);
            if (this.delegate != null) out.store("delegate", UUIDUtil.CODEC, this.delegate);
            out.putInt("sides", this.sides);
            out.putInt("duration", this.duration);
            out.putInt("elapsed", this.elapsed);
        }

        @Override
        protected void loadAdditional(@NonNull ValueInput in) {
            super.loadAdditional(in);
            this.work = in.read("work", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
            this.owner = in.read("owner", UUIDUtil.CODEC).orElse(null);
            this.delegate = this.owner == null ? null : in.read("delegate", UUIDUtil.CODEC).orElse(null);
            this.sides = Math.clamp(in.getIntOr("sides", 0), 0, 3);
            this.duration = Math.clamp(in.getIntOr("duration", BASE), 4, 21600);
            this.elapsed = this.sides == 3 ? Math.clamp(in.getIntOr("elapsed", 0), 0, this.duration) : 0;
        }

        @Override
        public void preRemoveSideEffects(@NonNull BlockPos pos, @NonNull BlockState state) {
            if (this.level != null && !this.level.isClientSide() && !this.work.isEmpty()) {
                ItemStack item = this.work;
                this.clear();
                if (this.level instanceof ServerLevel server && !Workshop.settled(server, item))
                    popResource(this.level, pos, item);
            }
            super.preRemoveSideEffects(pos, state);
        }
    }
}
