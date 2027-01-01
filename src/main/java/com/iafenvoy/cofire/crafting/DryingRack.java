package com.iafenvoy.cofire.crafting;

import com.iafenvoy.cofire.block.StillShapes;
import com.iafenvoy.cofire.cultivation.StudyStation;
import com.iafenvoy.cofire.item.TravelParty;
import com.iafenvoy.cofire.registry.CofireBlockEntities;
import com.iafenvoy.cofire.registry.CofireBlocks;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.cofire.world.WorldAccess;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.NonNull;

import java.util.*;

public final class DryingRack extends BaseEntityBlock {
    @Override
    protected @NonNull VoxelShape getShape(BlockState state, @NonNull BlockGetter level, @NonNull BlockPos pos, @NonNull CollisionContext context) {
        return state.is(CofireBlocks.WIDE_RACK.get()) ? StillShapes.WIDE_RACK : super.getShape(state, level, pos, context);
    }

    private static final IntegerProperty CLIPS = IntegerProperty.create("clips", 0, 6);
    private static final BooleanProperty READY = BooleanProperty.create("ready");

    public DryingRack(Properties p) {
        super(p);
        this.registerDefaultState(this.defaultBlockState().setValue(CLIPS, 0).setValue(READY, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(CLIPS, READY);
    }

    public static final MapCodec<DryingRack> CODEC = simpleCodec(DryingRack::new);

    @Override
    protected @NonNull MapCodec<DryingRack> codec() {
        return CODEC;
    }

    @Override
    protected @NonNull RenderShape getRenderShape(@NonNull BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(@NonNull BlockPos pos, @NonNull BlockState state) {
        return new Rack(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, @NonNull BlockState state, @NonNull BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, CofireBlockEntities.RACK.get(), Rack::tick);
    }

    public static Rack find(ServerLevel level, BlockPos table) {
        if (!ScriptDesk.formed(level, table)) return null;
        int distance = ScriptDesk.reach(level.getBlockState(table));
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos rack = table.relative(dir, distance);
            BlockPos mill = table.relative(dir.getOpposite(), distance);
            if (level.hasChunkAt(rack) && level.hasChunkAt(mill) && level.getBlockState(mill).getBlock() instanceof Inkstone
                    && level.getBlockEntity(rack) instanceof Rack holder) return holder;
        }
        return null;
    }

    @Override
    protected @NonNull InteractionResult useItemOn(@NonNull ItemStack stack, @NonNull BlockState state, @NonNull Level level,
                                                   @NonNull BlockPos pos, @NonNull Player player, @NonNull InteractionHand hand, @NonNull BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || !stack.is(Items.PAPER))
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        if (level instanceof ServerLevel server && canAccess(server, player, pos)
                && WorldAccess.allows(server, player, pos, FormationProtection.Action.ITEM_USE)
                && server.getBlockEntity(pos) instanceof Rack rack)
            rack.authorize(server, player, stack.get(DataComponents.CUSTOM_NAME));
        return InteractionResult.SUCCESS;
    }

    private static boolean canAccess(ServerLevel server, Player player, BlockPos pos) {
        return player.isAlive() && player.mayBuild() && !player.isSpectator()
                && player.level() == server && player.isWithinBlockInteractionRange(pos, 0)
                && WorldAccess.allows(server, player, pos, FormationProtection.Action.INTERACT);
    }

    @Override
    protected @NonNull InteractionResult useWithoutItem(@NonNull BlockState state, @NonNull Level level, @NonNull BlockPos pos, @NonNull Player player, @NonNull BlockHitResult hit) {
        if (level instanceof ServerLevel server && canAccess(server, player, pos)
                && player.getMainHandItem().isEmpty() && server.getBlockEntity(pos) instanceof Rack rack)
            rack.take(player, hit);
        return InteractionResult.SUCCESS;
    }

    private record Sheet(UUID owner, UUID batch, BlockPos table, ItemStack item, int remaining,
                         Optional<UUID> delegate) {
        static final Codec<Sheet> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("owner").forGetter(Sheet::owner), UUIDUtil.CODEC.fieldOf("batch").forGetter(Sheet::batch),
                BlockPos.CODEC.fieldOf("table").forGetter(Sheet::table), ItemStack.CODEC.fieldOf("item").forGetter(Sheet::item),
                Codec.intRange(0, 72000).fieldOf("remaining").forGetter(Sheet::remaining),
                UUIDUtil.CODEC.optionalFieldOf("delegate").forGetter(Sheet::delegate)).apply(i, Sheet::new));

        Sheet step(boolean spoiled) {
            return new Sheet(this.owner, this.batch, this.table, spoiled ? CofireItems.WASTE_PAPER.get().getDefaultInstance() : this.item, spoiled ? 0 : this.remaining - 1, Optional.empty());
        }
    }

    public static final class Rack extends BlockEntity implements StudyStation {
        private long lastStep = -1;
        private boolean reconcile;
        private final List<UUID> progressing = new ArrayList<>(6);

        @Override
        public int studyBonus(UUID owner, long now) {
            if (this.lastStep < 0 || now < this.lastStep || now - this.lastStep > 1) return 0;
            for (Sheet clip : this.clips)
                if (this.progressing.contains(clip.batch) && clip.owner.equals(owner) && clip.remaining > 0)
                    return this.capacity() == 6 ? 2 : 1;
            return 0;
        }

        private final List<Sheet> clips = new ArrayList<>(3);
        private Sheet output;
        private final Set<UUID> warned = new HashSet<>();

        public Rack(BlockPos pos, BlockState state) {
            super(CofireBlockEntities.RACK.get(), pos, state);
        }

        public List<Integer> remaining() {
            return this.clips.stream().map(Sheet::remaining).toList();
        }

        public boolean hasOutput() {
            return this.output != null;
        }

        public int capacity() {
            return this.getBlockState().is(CofireBlocks.WIDE_RACK.get()) ? 6 : 3;
        }

        public boolean full() {
            return this.clips.size() >= this.capacity();
        }

        public void hang(Player player, BlockPos pos, UUID batch, ItemStack result, int duration) {
            this.clips.add(new Sheet(player.getUUID(), batch, pos.immutable(), result, duration, Optional.empty()));
            this.refresh();
            player.sendSystemMessage(Component.translatable("cofire.rack.hang", duration));
        }

        private void refresh() {
            this.setChanged();
            BlockState state = this.getBlockState();
            if (this.level != null && (state.getValue(CLIPS) != this.clips.size() || state.getValue(READY) == (this.output == null)))
                this.level.setBlockAndUpdate(this.worldPosition, state.setValue(CLIPS, this.clips.size()).setValue(READY, this.output != null));
        }

        private void moveReady() {
            if (this.output != null) return;
            for (int i = 0; i < this.clips.size(); i++)
                if (this.clips.get(i).remaining == 0) {
                    this.output = this.clips.remove(i);
                    return;
                }
        }

        private static void tick(Level level, BlockPos pos, BlockState state, Rack rack) {
            if (rack.reconcile) rack.discardSettled();
            if (rack.clips.isEmpty()) return;
            rack.lastStep = level.getGameTime();
            rack.progressing.clear();
            boolean changed = false;
            for (int i = 0; i < rack.clips.size(); i++) {
                Sheet s = rack.clips.get(i);
                if (s.remaining == 0) continue;
                BlockPos mill = s.table.offset(s.table.subtract(pos));
                if (!level.hasChunkAt(s.table) || !level.hasChunkAt(mill)) continue;
                boolean rain = level.isRainingAt(pos.above());
                if (rain && TravelParty.sheltered(level.getPlayerByUUID(s.owner), pos))
                    rain = false;
                int distance = s.table.distManhattan(pos);
                if (distance == 2 && (!level.hasChunkAt(s.table.offset(-2, 0, -2)) || !level.hasChunkAt(s.table.offset(2, 0, 2))
                        || !level.hasChunkAt(s.table.offset(2, 0, -2)) || !level.hasChunkAt(s.table.offset(-2, 0, 2))))
                    continue;
                boolean ruined = rain || distance != ScriptDesk.reach(level.getBlockState(s.table)) || !ScriptDesk.formed(level, s.table)
                        || !(level.getBlockState(mill).getBlock() instanceof Inkstone);
                if (!ruined) rack.progressing.add(s.batch);
                rack.clips.set(i, s.step(ruined));
                changed = true;
            }
            if (changed) {
                rack.moveReady();
                rack.refresh();
            }
        }

        private void discardSettled() {
            if (!(this.level instanceof ServerLevel server)) return;
            this.reconcile = false;
            boolean changed = this.clips.removeIf(sheet -> Workshop.settled(server, sheet.batch));
            if (this.output != null && Workshop.settled(server, this.output.batch)) {
                this.output = null;
                changed = true;
            }
            if (!changed) return;
            this.warned.removeIf(id -> Workshop.settled(server, id));
            this.moveReady();
            this.refresh();
        }

        private void authorize(ServerLevel server, Player player, Component name) {
            this.discardSettled();
            Sheet sheet = this.output;
            if (sheet == null || !sheet.owner.equals(player.getUUID()) || sheet.remaining != 0) {
                player.sendSystemMessage(Component.translatable("cofire.rack.no_output"));
                return;
            }
            Optional<UUID> delegate = Optional.empty();
            if (name != null) {
                Optional<ServerPlayer> recipient = Workshop.recipient(server, player, name);
                if (recipient.isEmpty()) return;
                delegate = Optional.of(recipient.get().getUUID());
                recipient.get().sendSystemMessage(Component.translatable("cofire.rack.invited",
                        player.getName(), sheet.item.getHoverName(), this.worldPosition.toShortString()));
                player.sendSystemMessage(Component.translatable("cofire.rack.granted", sheet.item.getHoverName(), recipient.get().getName()));
            } else player.sendSystemMessage(Component.translatable("cofire.rack.revoked"));
            Workshop.assign(server, sheet.batch, delegate.orElse(null));
            this.output = new Sheet(sheet.owner, sheet.batch, sheet.table, sheet.item, 0, delegate);
            this.setChanged();
        }

        private void take(Player player, BlockHitResult hit) {
            this.discardSettled();
            UUID user = player.getUUID();
            Sheet sheet = null;
            Player artisan = player;
            if (this.output != null && this.output.remaining == 0 && Workshop.delegated((ServerLevel) this.level,
                    this.output.batch, this.output.delegate.orElse(null), user)) {
                artisan = this.level.getPlayerByUUID(this.output.owner);
                if (artisan == null || !artisan.isAlive() || artisan.isSpectator()) {
                    player.sendSystemMessage(Component.translatable("cofire.rack.absent"));
                    if (this.clips.stream().noneMatch(s -> s.owner.equals(user))) return;
                    artisan = player;
                } else {
                    sheet = this.output;
                    this.output = null;
                }
            } else if (this.output != null && this.output.owner.equals(user)) {
                sheet = this.output;
                this.output = null;
            }
            if (sheet == null) {
                for (int i = 0; i < this.clips.size(); i++) {
                    Sheet entry = this.clips.get(i);
                    if (entry.owner.equals(user) && entry.remaining == 0) {
                        sheet = this.clips.remove(i);
                        break;
                    }
                }
            }
            if (sheet == null) {
                for (int i = 0; i < this.clips.size(); i++) {
                    Sheet entry = this.clips.get(i);
                    if (!entry.owner.equals(user)) continue;
                    if (player.isShiftKeyDown() && this.warned.contains(entry.batch)) {
                        sheet = this.clips.remove(i).step(true);
                        break;
                    }
                    this.warned.add(entry.batch);
                    player.sendSystemMessage(Component.translatable("cofire.rack.remaining", entry.remaining));
                    return;
                }
            }
            if (sheet == null) {
                player.sendSystemMessage(Component.translatable("cofire.rack.occupied", this.clips.size(), this.capacity()));
                return;
            }
            this.warned.remove(sheet.batch);
            this.moveReady();
            this.refresh();
            if (Workshop.settled((ServerLevel) this.level, sheet.batch)) {
                player.sendSystemMessage(Component.translatable("cofire.rack.settled"));
                return;
            }
            player.setItemInHand(InteractionHand.MAIN_HAND, sheet.item);
            Workshop.finish(new UseOnContext(artisan, InteractionHand.MAIN_HAND, hit), Workshop.Craft.INSCRIPTION,
                    sheet.batch, sheet.item, !sheet.item.is(CofireItems.WASTE_PAPER.get()));
        }

        @Override
        protected void saveAdditional(@NonNull ValueOutput out) {
            super.saveAdditional(out);
            out.store("clips", Sheet.CODEC.listOf(0, this.capacity()), this.clips);
            if (this.output != null) out.store("output", Sheet.CODEC, this.output);
        }

        @Override
        protected void loadAdditional(@NonNull ValueInput in) {
            super.loadAdditional(in);
            this.warned.clear();
            this.clips.clear();
            this.clips.addAll(in.read("clips", Sheet.CODEC.listOf(0, this.capacity())).orElse(List.of()));
            this.output = in.read("output", Sheet.CODEC).orElse(null);
            // A restored chunk can predate a payout already recorded in the world.
            this.reconcile = true;
        }

        @Override
        public void preRemoveSideEffects(@NonNull BlockPos pos, @NonNull BlockState state) {
            if (this.level instanceof ServerLevel server) {
                ArrayList<Sheet> items = new ArrayList<>(this.clips);
                this.clips.clear();
                if (this.output != null) {
                    items.add(this.output);
                    this.output = null;
                }
                for (Sheet sheet : items)
                    if (Workshop.retire(server, sheet.batch))
                        popResource(server, pos, sheet.remaining > 0 ? CofireItems.WASTE_PAPER.get().getDefaultInstance() : sheet.item);
            }
            super.preRemoveSideEffects(pos, state);
        }
    }
}
