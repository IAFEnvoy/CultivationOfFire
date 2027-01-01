package com.iafenvoy.cofire.talisman;

import com.iafenvoy.cofire.registry.tag.CofireBlockTags;
import com.iafenvoy.cofire.world.WorldAccess;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.*;

public final class FieldWork {
    private record Door(ServerLevel level, BlockPos base) {
    }

    private record Owner(UUID player, long until) {
    }

    private static final Map<Door, Owner> doors = new LinkedHashMap<>();

    private static Door door(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!state.is(BlockTags.WOODEN_DOORS)) return null;
        return new Door(level, state.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos);
    }

    public static void place(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        Door door = door(p.level(), event.getPos());
        if (door == null) return;
        doors.put(door, new Owner(p.getUUID(), 0));
        if (doors.size() > 4096) doors.remove(doors.keySet().iterator().next());
    }

    public static void destroy(BreakBlockEvent event) {
        if (event.getLevel() instanceof ServerLevel level) doors.remove(door(level, event.getPos()));
    }

    public static void open(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        Owner owner = doors.get(door(level, event.getPos()));
        if (owner != null && owner.until > level.getGameTime()) event.setCanceled(true);
    }

    public static void stop(ServerStoppedEvent event) {
        doors.clear();
        steps.clear();
    }

    private static final long STEP_TIMEOUT = 40;

    private static final class Steps {
        final ItemStack shoes;
        final ServerLevel world;
        final ArrayDeque<Long> times = new ArrayDeque<>();
        BlockPos at;

        Steps(ServerPlayer p, ItemStack shoes) {
            this.shoes = shoes;
            this.world = p.level();
            this.at = p.blockPosition();
        }
    }

    private static final Map<ServerPlayer, Steps> steps = new WeakHashMap<>();

    public static void step(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !p.onGround() || p.isPassenger()) return;
        ItemStack shoes = p.getItemBySlot(EquipmentSlot.FEET);
        Steps history = steps.get(p);
        if (history == null || history.shoes != shoes || history.world != p.level()) {
            steps.put(p, new Steps(p, shoes));
            return;
        }
        if (p.blockPosition().equals(history.at)) return;
        long now = p.level().getGameTime();
        if (history.at.distSqr(p.blockPosition()) > 3 || !history.times.isEmpty() && now - history.times.getLast() > STEP_TIMEOUT)
            history.times.clear();
        history.at = p.blockPosition();
        if (history.times.size() == 6) history.times.removeFirst();
        history.times.addLast(now);
    }

    private static final String CORK = "cofire:cork";

    public static boolean sealed(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getBooleanOr(CORK, false);
    }

    public static void uncork(PlayerInteractEvent.RightClickItem event) {
        ItemStack stack = event.getItemStack();
        if (!sealed(stack)) return;
        if (event.getEntity() instanceof ServerPlayer)
            CustomData.update(DataComponents.CUSTOM_DATA, stack, data -> data.remove(CORK));
        event.setCanceled(true);
    }

    static Runnable resolve(ServerPlayer p, String key) {
        ServerLevel level = p.level();
        ItemStack stack = p.getOffhandItem();
        switch (key) {
            case "sg_cork" -> {
                PotionContents potion = stack.get(DataComponents.POTION_CONTENTS);
                if (potion == null || sealed(stack) || stack.getCount() != 1 || !(stack.getItem() instanceof PotionItem))
                    return null;
                for (MobEffectInstance effect : potion.getAllEffects())
                    if (effect.getEffect().equals(MobEffects.POISON))
                        return () -> CustomData.update(DataComponents.CUSTOM_DATA, stack, data -> data.putBoolean(CORK, true));
                return null;
            }
            case "sg_scent" -> {
                boolean near = BlockPos.betweenClosedStream(p.blockPosition().offset(-2, -1, -2), p.blockPosition().offset(2, 0, 2))
                        .anyMatch(at -> level.hasChunkAt(at) && level.getFluidState(at).is(FluidTags.WATER));
                if (!near) return null;
                List<Wolf> trackers = level.getEntitiesOfClass(Wolf.class, p.getBoundingBox().inflate(16),
                        wolf -> wolf.getTarget() == p && !wolf.hasLineOfSight(p) && !wolf.isTame());
                return trackers.isEmpty() ? null : () -> trackers.forEach(wolf -> {
                    wolf.setTarget(null);
                    wolf.getNavigation().stop();
                });
            }
            case "sg_rinse" -> {
                if (!stack.is(Items.BUCKET) || stack.getCount() != 1) return null;
                Vec3 from = p.getEyePosition();
                BlockHitResult ray = level.clip(new ClipContext(from, from.add(p.getLookAngle().scale(5)),
                        ClipContext.Block.COLLIDER, ClipContext.Fluid.SOURCE_ONLY, p));
                BlockPos surface = ray.getBlockPos();
                if (ray.getType() != HitResult.Type.BLOCK || !level.getBlockState(surface).is(Blocks.WATER)
                        || !level.getFluidState(surface).isSource() || !WorldAccess.allows(level, p, surface, FormationProtection.Action.INTERACT))
                    return null;
                BlockPos bed = surface.below();
                while (surface.getY() - bed.getY() < 16 && level.getFluidState(bed).is(FluidTags.WATER))
                    bed = bed.below();
                if (!level.getBlockState(bed).is(CofireBlockTags.TURBID_BED)) return null;
                return () -> p.setItemInHand(InteractionHand.OFF_HAND, Items.WATER_BUCKET.getDefaultInstance());
            }
            case "sync_slip" -> {
                Steps h = steps.get(p);
                if (h == null || h.times.size() != 6 || level.getGameTime() - h.times.getLast() > STEP_TIMEOUT
                        || h.shoes != p.getItemBySlot(EquipmentSlot.FEET) || h.world != level)
                    return null;
                Long[] t = h.times.toArray(Long[]::new);
                long[] intervals = new long[5];
                for (int i = 0; i < 5; i++) intervals[i] = t[i + 1] - t[i];
                long median = Arrays.stream(intervals).sorted().toArray()[2];
                for (int i = 0; i < 5; i++)
                    if (Math.abs(intervals[i] - median) > 1) {
                        MutableComponent msg = Component.translatable("cofire.rite.beat", i + 2);
                        return () -> p.sendSystemMessage(msg, false);
                    }
                return () -> p.sendSystemMessage(Component.translatable("cofire.rite.steady"), false);
            }
            case "sg_clean" -> {
                if (!(stack.getItem() instanceof BlockItem item) || stack.getCount() != 1) return null;
                Optional<Block> prev = WeatheringCopper.getPrevious(item.getBlock());
                if (prev.isEmpty() || prev.get().asItem() == Items.AIR) return null;
                return () -> p.setItemInHand(InteractionHand.OFF_HAND, stack.transmuteCopy(prev.get().asItem()));
            }
        }
        BlockHitResult hit = FieldSigns.aimBlock(p, 5);
        if (hit == null) return null;
        BlockPos pos = hit.getBlockPos();
        if (!WorldAccess.allows(level, p, pos, FormationProtection.Action.INTERACT)) return null;
        BlockState state = level.getBlockState(pos);
        if (key.equals("sg_lock")) {
            Door door = door(level, pos);
            Owner owner = doors.get(door);
            if (owner == null || !owner.player.equals(p.getUUID()) || state.getValue(DoorBlock.OPEN)
                    || owner.until > level.getGameTime()) return null;
            return () -> doors.put(door, new Owner(p.getUUID(), level.getGameTime() + 400));
        }
        if (key.equals("sg_rub") && stack.is(Items.PAPER) && stack.getCount() == 1
                && (state.is(Blocks.CHISELED_STONE_BRICKS) || state.is(Blocks.CHISELED_DEEPSLATE)
                || state.is(Blocks.CHISELED_SANDSTONE) || state.is(Blocks.CHISELED_TUFF))) {
            MutableComponent mark = Component.translatable("cofire.rite.rubbing", state.getBlock().getName());
            return () -> stack.set(DataComponents.ITEM_NAME, mark);
        }
        return null;
    }
}
