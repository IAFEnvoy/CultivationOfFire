package com.iafenvoy.cofire.item;

import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.cofire.talisman.Ward;
import com.iafenvoy.cofire.world.TravelFinds;
import com.iafenvoy.cofire.world.WorldAccess;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import org.jspecify.annotations.NonNull;

import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

public final class WaymarkFind extends Item {
    public enum Kind {CLIFF_SILK, VOW_GOLD, SKY_IRON, RIFT_FROST, DAWN_SILK, PALE_MOTH}

    private final Kind kind;
    private static final String WARN = "cofire:wind_warning", SUN = "cofire:shore_sun", COVER = "cofire:shore_cover";

    private record Deposit(UUID barrelWorldToken, BlockPos pos, int slot,
                           WeakReference<BarrelBlockEntity> source, ItemStack goods, long dawn) {
    }

    private static final Map<ServerPlayer, Deposit> DEPOSITS = new WeakHashMap<>();
    private static final Map<Level, UUID> WORLDS = new WeakHashMap<>();

    public WaymarkFind(Properties props, Kind kind) {
        super(props);
        this.kind = kind;
    }

    private static InteractionResult say(ServerPlayer p, boolean consume, String key, Object... args) {
        if (consume) p.getMainHandItem().consume(1, p);
        p.sendSystemMessage(Component.translatable("cofire.sample." + key, args), true);
        return InteractionResult.SUCCESS;
    }

    static void newTracing(ServerPlayer p) {
        CompoundTag d = p.getPersistentData();
        d.putInt(SUN, 0);
        d.remove(COVER);
    }

    static boolean faded(ServerPlayer p) {
        return p.getPersistentData().getIntOr(SUN, 0) >= 12000;
    }

    private static boolean tied(ItemStack sail) {
        return sail.is(CofireItems.G_SAIL.get()) && sail.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                .copyTag().getBooleanOr(WARN, false);
    }

    static void tick(ServerPlayer p) {
        if (!p.isAlive() || p.isSpectator()) return;
        ServerLevel l = p.level();
        CompoundTag d = p.getPersistentData();
        long now = l.getGameTime();
        if (now % 6000 == 5940 && (tied(p.getMainHandItem()) || tied(p.getOffhandItem()))) {
            ItemStack sail = tied(p.getMainHandItem()) ? p.getMainHandItem() : p.getOffhandItem();
            Direction current = WindBag.inlet(l, p.blockPosition());
            Direction next = WindBag.inlet(l, p.blockPosition(), now + 60);
            if (current != null && next != null && next.getAxis() != current.getAxis()) {
                CustomData.update(DataComponents.CUSTOM_DATA, sail, t -> t.remove(WARN));
                say(p, false, "crosswind");
            }
        }
        if (p.tickCount % 20 != 0) return;
        if (d.contains(SUN) && !faded(p) && d.getLongOr(COVER, 0) <= now && l.dimension() == Level.OVERWORLD
                && (p.getMainHandItem().is(CofireItems.TRAVEL_DAWN_SCROLL.get()) || p.getOffhandItem().is(CofireItems.TRAVEL_DAWN_SCROLL.get()))
                && !l.isRaining() && Math.floorMod(l.getOverworldClockTime(), 24000) < 12000 && l.canSeeSky(p.blockPosition())) {
            d.putInt(SUN, d.getIntOr(SUN, 0) + 20);
            if (faded(p)) say(p, false, "sun");
        }
        BlockPos at = depositPosition(p);
        if (at != null && p.distanceToSqr(at.getCenter()) <= 1024)
            l.sendParticles(p, ParticleTypes.END_ROD, false, false, at.getX() + .5, at.getY() + 1.1, at.getZ() + .5, 4, .15, .1, .15, .01);
    }

    public static BlockPos depositPosition(ServerPlayer p) {
        ServerLevel l = p.level();
        Deposit mark = DEPOSITS.get(p);
        if (mark == null) return null;
        if (!mark.barrelWorldToken.equals(WORLDS.get(l)) || l.getOverworldClockTime() >= mark.dawn) {
            DEPOSITS.remove(p);
            return null;
        }
        if (!l.hasChunkAt(mark.pos)) return null;
        if (!(l.getBlockEntity(mark.pos) instanceof BarrelBlockEntity barrel) || mark.source.get() != barrel
                || barrel.getLootTable() != null || barrel.getItem(mark.slot) != mark.goods
                || mark.goods.isEmpty() || !WorldAccess.allows(l, p, mark.pos, FormationProtection.Action.INTERACT)) {
            DEPOSITS.remove(p);
            return null;
        }
        return mark.pos;
    }

    @Override
    public @NonNull InteractionResult onItemUseFirst(@NonNull ItemStack stack, UseOnContext ctx) {
        if (ctx.getHand() != InteractionHand.MAIN_HAND || ctx.getPlayer() == null || ctx.getPlayer().isShiftKeyDown()
                || this.kind != Kind.VOW_GOLD && this.kind != Kind.PALE_MOTH) return InteractionResult.PASS;
        if (ctx.getLevel().isClientSide()) return InteractionResult.SUCCESS;
        if (!(ctx.getPlayer() instanceof ServerPlayer p) || !p.isAlive() || p.isSpectator() || !p.mayBuild())
            return InteractionResult.FAIL;
        ServerLevel l = p.level();
        BlockPos pos = ctx.getClickedPos();
        if (!p.isWithinBlockInteractionRange(pos, 0) || !WorldAccess.allows(l, p, pos, FormationProtection.Action.INTERACT))
            return InteractionResult.FAIL;
        if (this.kind == Kind.VOW_GOLD) {
            long left = TravelFinds.steleWear(l, pos);
            if (left < 0) return say(p, false, "stele");
            return say(p, true, left == 0 ? "fresh" : "worn", left);
        }
        ItemStack held = p.getOffhandItem();
        if (l.dimension() != Level.OVERWORLD || held.isEmpty() || !(l.getBlockEntity(pos) instanceof BarrelBlockEntity barrel)
                || barrel.getLootTable() != null || !barrel.canOpen(p)) return say(p, false, "barrel");
        for (int i = 0; i < barrel.getContainerSize(); i++) {
            if (!barrel.getItem(i).isEmpty() || !barrel.canPlaceItem(i, held)) continue;
            ItemStack goods = held.split(1);
            barrel.setItem(i, goods);
            barrel.setChanged();
            long time = l.getOverworldClockTime();
            DEPOSITS.put(p, new Deposit(WORLDS.computeIfAbsent(l, k -> UUID.randomUUID()), pos.immutable(), i, new WeakReference<>(barrel), barrel.getItem(i),
                    time + 24000 - Math.floorMod(time, 24000)));
            return say(p, true, "marked");
        }
        return say(p, false, "barrel");
    }

    @Override
    public @NonNull InteractionResult use(@NonNull Level level, @NonNull Player user, @NonNull InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || user.isShiftKeyDown()) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(user instanceof ServerPlayer p) || p.isSpectator() || !p.isAlive()) return InteractionResult.FAIL;
        CompoundTag d = p.getPersistentData();
        ItemStack off = p.getOffhandItem();
        return switch (this.kind) {
            case CLIFF_SILK -> {
                if (!off.is(CofireItems.G_SAIL.get()) || tied(off)) yield say(p, false, "sail");
                CustomData.update(DataComponents.CUSTOM_DATA, off, t -> t.putBoolean(WARN, true));
                yield say(p, true, "tied");
            }
            case RIFT_FROST -> {
                BlockPos end = WindSail.destination(p);
                if (end == null || !level.hasChunkAt(end) || end.distSqr(p.blockPosition()) > 1024)
                    yield say(p, false, "survey");
                yield say(p, true, WindSail.room(p, end) ? "room" : "blocked");
            }
            case DAWN_SILK -> {
                if (!off.is(CofireItems.TRAVEL_DAWN_SCROLL.get()) || !d.contains(SUN) || faded(p)
                        || d.getLongOr(COVER, 0) > level.getGameTime()) yield say(p, false, "tracing");
                d.putLong(COVER, level.getGameTime() + 72000);
                yield say(p, true, "covered");
            }
            case SKY_IRON -> Ward.mend(p) ? say(p, true, "mended") : say(p, false, "fuse");
            case VOW_GOLD -> say(p, false, "stele");
            case PALE_MOTH -> say(p, false, "barrel");
        };
    }
}
