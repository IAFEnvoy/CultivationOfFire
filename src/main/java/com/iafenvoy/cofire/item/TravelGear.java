package com.iafenvoy.cofire.item;

import com.iafenvoy.cofire.cultivation.DailyAura;
import com.iafenvoy.cofire.registry.CofireControlEffects;
import com.iafenvoy.cofire.registry.CofireDataComponents;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.mxt.registry.MxtDataComponents;
import com.iafenvoy.saturn.registry.SaturnAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.NonNull;

import java.util.*;
import java.util.stream.LongStream;

public final class TravelGear extends Item {
    private static final String SPENT = "cofire:cushion_spent";
    private static final Set<ServerPlayer> SUBMERGED = Collections.newSetFromMap(new WeakHashMap<>());
    private static final String DRAW = "cofire:draw";
    private final String kind;
    private final Draw draw;

    record Draw(boolean distance, int low, int normal, int high) {
        int effect(int tier) {
            return tier == 0 ? this.low : tier == 2 ? this.high : this.normal;
        }

        static int cost(int tier) {
            return 1 + 2 * tier;
        }

        static double available(ServerPlayer player) {
            return DailyAura.find(player).map(aura -> player.getData(SaturnAttachments.RESOURCE_HOLDER)
                    .get(aura.value().resource())).orElse(0d);
        }

        InteractionResult select(ServerPlayer player, ItemStack stack, int tier) {
            CustomData.update(DataComponents.CUSTOM_DATA, stack, data -> data.putInt(DRAW, tier));
            double pool = available(player);
            for (int i = 0; i < 3; i++) {
                int cost = cost(i);
                Component balance = Component.translatable(pool >= cost ? "cofire.gear.left" : "cofire.gear.short",
                        Math.round(Math.abs(pool - cost) * 100) / 100d);
                player.sendSystemMessage(Component.translatable(this.distance ? "cofire.gear.blocks" : "cofire.gear.seconds",
                                Component.translatable("cofire.gear.draw." + i), cost, this.effect(i), balance)
                        .withColor(i == tier ? 0xffdc83 : 0xa8bcbf));
            }
            return tell(player, "selected", Component.translatable("cofire.gear.draw." + tier));
        }
    }

    private static final String POINT = "cofire:post", SHORE = "cofire:shore";

    private record Active(ServerLevel level, String kind, long end, Vec3 origin, Vec3 direction, BlockPos target,
                          int reach) {
    }

    private static final Map<ServerPlayer, Active> ACTIVE = new WeakHashMap<>();

    public TravelGear(Properties props, String kind) {
        super(props);
        this.kind = kind;
        this.draw = switch (kind) {
            case "mud_lamp", "frost_compass" -> new Draw(false, 12, 30, 42);
            case "echo_bucket" -> new Draw(false, 6, 12, 16);
            case "rain_step" -> new Draw(false, 1, 2, 3);
            case "cliff_sail", "ash_fan" -> new Draw(true, 3, 6, 8);
            case "glass_skiff" -> new Draw(true, 12, 24, 30);
            case "moth_coat" -> new Draw(false, 3, 6, 8);
            case "fire_kite" -> new Draw(true, 6, 12, 15);
            case "listening_ring" -> new Draw(true, 4, 8, 11);
            default -> null;
        };
    }

    public static void onPlayerTickPost(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        tick(p);
        if (p.tickCount % 4 == 0) FieldFind.current(p);
        WaymarkFind.tick(p);
        if (!p.isUnderWater()) SUBMERGED.remove(p);
        else if (SUBMERGED.add(p)) jolt(p, true);
    }

    public static void onLivingDamagePost(LivingDamageEvent.Post e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getHealthDamage() > 0 &&
                (e.getSource().is(DamageTypeTags.IS_FALL)
                        || e.getSource().is(DamageTypeTags.IS_EXPLOSION)
                        || e.getSource().is(DamageTypes.FLY_INTO_WALL)))
            jolt(p, false);
    }

    private static boolean spent(ItemStack bag) {
        return bag.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getBooleanOr(SPENT, false);
    }

    private static void jolt(ServerPlayer p, boolean water) {
        if (!p.isAlive() || p.isCreative() || p.isSpectator()) return;
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack bag = inv.getItem(i);
            if (!bag.is(CofireItems.TRAVEL_MARROW_BOX.get())) continue;
            ArrayList<ItemStack> slots = new ArrayList<>(bag.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY)
                    .nonEmptyItemCopyStream().toList());
            if (slots.isEmpty()) continue;
            if (!water && !spent(bag)) {
                CustomData.update(DataComponents.CUSTOM_DATA, bag, t -> t.putBoolean(SPENT, true));
                tell(p, "cushion");
                continue;
            }
            ItemStack loose = slots.removeLast();
            bag.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(slots));
            if (p.drop(loose, false) == null && !inv.add(loose)) {
                slots.add(loose);
                bag.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(slots));
            } else {
                if (slots.isEmpty()) bag.hurtAndBreak(1, p.level(), p, broken -> {
                });
                tell(p, water ? "soaked" : "spilled");
            }
        }
    }

    private boolean storage() {
        return switch (this.kind) {
            case "wax_case", "brine_jar", "marrow_box", "seed_cask" -> true;
            default -> false;
        };
    }

    @Override
    public boolean isCombineRepairable(@NonNull ItemStack stack) {
        return !this.storage() && super.isCombineRepairable(stack);
    }

    @Override
    public boolean canFitInsideContainerItems() {
        return !this.storage();
    }

    static InteractionResult tell(ServerPlayer p, String key, Object... args) {
        p.sendSystemMessage(Component.translatable("cofire.gear." + key, args), true);
        return InteractionResult.SUCCESS;
    }

    private InteractionResult pack(ServerPlayer p, ItemStack bag) {
        ItemStack held = p.getOffhandItem();
        ArrayList<ItemStack> slots = new ArrayList<>(bag.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItemCopyStream().toList());
        boolean box = this.kind.equals("marrow_box");
        if (box && !p.isShiftKeyDown() && (held.is(CofireItems.HIDE.get()) || held.is(CofireItems.LINING_HIDE.get())) && spent(bag)) {
            CustomData.update(DataComponents.CUSTOM_DATA, bag, t -> t.remove(SPENT));
            held.consume(1, p);
            return tell(p, "reline");
        }
        if (p.isShiftKeyDown()) {
            MutableComponent text = Component.empty();
            if (box)
                text.append(Component.translatable(spent(bag) ? "cofire.gear.bare" : "cofire.gear.padded")).append(" ");
            for (ItemStack s : slots) text.append(s.getHoverName()).append(" ");
            return tell(p, "list", slots.size(), text);
        }
        if (held.isEmpty()) {
            if (slots.isEmpty()) return tell(p, "empty");
            ItemStack first = slots.removeLast();
            ItemStack second = this.kind.equals("brine_jar") && !slots.isEmpty() ? slots.removeLast() : ItemStack.EMPTY;
            bag.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(slots));
            p.setItemInHand(InteractionHand.OFF_HAND, first);
            if (!second.isEmpty() && !p.getInventory().add(second)) p.drop(second, false);
            // Settle wear only once the last item is safely out of the container.
            if (slots.isEmpty()) wear(p, bag, 5);
            return tell(p, "out");
        }
        if (!held.getItem().canFitInsideContainerItems() || held.has(DataComponents.CONTAINER)
                || held.has(DataComponents.BUNDLE_CONTENTS)) return tell(p, "wrong");
        int cap = this.kind.equals("wax_case") || this.kind.equals("seed_cask") ? 3 : 2;
        if (slots.size() >= cap) return tell(p, "full");
        Identifier key = BuiltInRegistries.ITEM.getKey(held.getItem());
        String path = key.getNamespace().equals("cofire") ? key.getPath() : "";
        boolean same = slots.isEmpty() || slots.getFirst().is(held.getItem());
        boolean ok = switch (this.kind) {
            case "wax_case" ->
                    same && (path.startsWith("herb_") || held.is(CofireItems.SPRIG.get()) || held.has(MxtDataComponents.HERB_AGE));
            case "brine_jar" -> (slots.isEmpty() || ItemStack.isSameItemSameComponents(slots.getFirst(), held))
                    && (held.is(Items.POTION) || Set.of("poultice_1", "poultice_3", "poultice_5").contains(path));
            case "marrow_box" ->
                    held.is(Items.GLASS_BOTTLE) || held.is(Items.GLASS) || Set.of("clear_lens", "bolt_glass", "find_river_glass", "ore_void").contains(path);
            case "seed_cask" ->
                    Set.of("poultice_2", "poultice_4", "poultice_7").contains(path) && slots.stream().noneMatch(s -> s.is(held.getItem()));
            default -> false;
        };
        if (!ok) return tell(p, this.kind);
        if (slots.isEmpty() && !DailyAura.pay(p, 3)) return tell(p, "qi_cost");
        slots.add(held.copyWithCount(1));
        if (this.kind.equals("wax_case")) {
            long end = p.level().getGameTime() + 12000;
            for (ItemStack s : slots) end = Math.min(end, s.getOrDefault(CofireDataComponents.EXPIRY.get(), end));
            for (ItemStack s : slots) s.set(CofireDataComponents.EXPIRY.get(), end);
        }
        bag.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(slots));
        held.shrink(1);
        return tell(p, "in", slots.size(), cap);
    }

    private static void wear(ServerPlayer p, ItemStack tool, int ticks) {
        p.getCooldowns().addCooldown(tool, ticks);
        tool.hurtAndBreak(1, p, EquipmentSlot.MAINHAND);
    }

    private static boolean wet(ServerLevel l, BlockPos pos) {
        return l.hasChunkAt(pos) && l.getFluidState(pos).is(FluidTags.WATER);
    }

    private static int shoreline(ServerLevel l, BlockPos pos) {
        int mask = 0;
        for (int z = -2; z <= 2; z++)
            for (int x = -2; x <= 2; x++) mask = (mask << 1) | (wet(l, pos.offset(x, 0, z)) ? 1 : 0);
        return mask;
    }

    @Override
    public @NonNull InteractionResult useOn(UseOnContext ctx) {
        if (ctx.getHand() != InteractionHand.MAIN_HAND || !(this.kind.equals("dawn_scroll") || this.kind.equals("frost_compass")))
            return InteractionResult.PASS;
        if (!(ctx.getPlayer() instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        if (p.isSpectator() || p.level().dimension() != Level.OVERWORLD) return InteractionResult.FAIL;
        BlockPos at = ctx.getClickedPos();
        ItemStack stack = ctx.getItemInHand();
        if (this.kind.equals("frost_compass")) {
            if (!p.level().getBlockState(at).is(BlockTags.FENCES)) return tell(p, "post");
            CompoundTag data = p.getPersistentData();
            long[] posts = data.getLongArray(POINT).orElse(new long[0]);
            data.putLongArray(POINT, LongStream.concat(LongStream.of(at.asLong()),
                    Arrays.stream(posts)).distinct().limit(32).toArray());
            return tell(p, "marked");
        }
        int mask = shoreline(p.level(), at);
        if (mask == 0 || mask == 33554431) return tell(p, "bank");
        CompoundTag data = p.getPersistentData();
        boolean same = data.getLongOr(SHORE, Long.MIN_VALUE) == at.asLong();
        int old = data.getIntOr(SHORE + "_mask", 0);
        if (same && WaymarkFind.faded(p)) {
            data.remove(SHORE);
            return tell(p, "faded");
        }
        if (same && !DailyAura.pay(p, 3)) return tell(p, "qi_cost");
        if (!same) WaymarkFind.newTracing(p);
        data.putLong(SHORE, at.asLong());
        data.putInt(SHORE + "_mask", mask);
        if (!same) return tell(p, "record");
        wear(p, stack, 20);
        return tell(p, "diff", Integer.bitCount(mask ^ old));
    }

    private static void point(ServerPlayer p, Vec3 pos) {
        p.level().sendParticles(p, ParticleTypes.END_ROD, false, false, pos.x, pos.y, pos.z, 1, .04, .04, .04, 0);
    }

    private static boolean visible(ServerPlayer p, BlockPos at) {
        BlockHitResult hit = p.level().clip(new ClipContext(p.getEyePosition(), at.getCenter(), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(at);
    }

    private static void tick(ServerPlayer p) {
        Active a = ACTIVE.get(p);
        if (a == null) return;
        ServerLevel l = p.level();
        if (!p.isAlive() || p.isSpectator() || l != a.level || l.getGameTime() >= a.end) {
            ACTIVE.remove(p);
            return;
        }
        switch (a.kind) {
            case "mud_lamp" -> {
                if (p.tickCount % 10 != 0 || TravelParty.dark(p) || !(p.getMainHandItem().is(CofireItems.TRAVEL_MUD_LAMP.get()) || p.getOffhandItem().is(CofireItems.TRAVEL_MUD_LAMP.get())))
                    return;
                for (BlockPos at : BlockPos.betweenClosed(p.blockPosition().offset(-4, -2, -4), p.blockPosition().offset(4, 1, 4)))
                    if (at.distSqr(p.blockPosition()) <= 16 && l.hasChunkAt(at) && l.getBlockState(at).is(Blocks.MUD) && visible(p, at))
                        point(p, at.getCenter().add(0, .55, 0));
            }
            case "frost_compass" -> {
                if (p.tickCount % 5 != 0 || !l.hasChunkAt(a.target) || !l.getBlockState(a.target).is(BlockTags.FENCES))
                    return;
                point(p, p.getEyePosition().add(a.target.getCenter().subtract(p.getEyePosition()).normalize().scale(1.5)));
            }
            case "rain_step", "cliff_sail" -> {
                boolean sail = a.kind.equals("cliff_sail");
                double remaining = sail ? a.reach - p.position().subtract(a.origin).horizontalDistance() : 0;
                if (p.onGround() || p.isInWater() || p.isPassenger() || p.isFallFlying() || (sail &&
                        (remaining <= 1e-6 || p.getLookAngle().dot(a.direction) <= 0))) {
                    ACTIVE.remove(p);
                    return;
                }
                Vec3 v = p.getDeltaMovement();
                if (v.y >= 0) return;
                double speed = Math.min(.29, remaining);
                p.setDeltaMovement(sail ? a.direction.x * speed : v.x, Math.max(v.y, -.09), sail ? a.direction.z * speed : v.z);
                p.hurtMarked = true;
                p.fallDistance = 0;
            }
            case "echo_bucket" -> {
                if (!p.isUnderWater()) {
                    ACTIVE.remove(p);
                    return;
                }
                p.setAirSupply(Math.min(p.getMaxAirSupply(), p.getAirSupply() + 1));
            }
        }
    }

    @Override
    public @NonNull InteractionResult use(@NonNull Level level, @NonNull Player user, @NonNull InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(user instanceof ServerPlayer p) || p.isSpectator() || !p.isAlive()) return InteractionResult.FAIL;
        ItemStack stack = p.getMainHandItem();
        if (this.storage()) return this.pack(p, stack);
        ServerLevel l = p.level();
        BlockPos pos = p.blockPosition();
        if (this.draw == null) {
            if (this.kind.equals("dawn_scroll")) return tell(p, "bank");
            return TravelParty.use(p, stack, this.kind, 3, 0);
        }
        if (p.getCooldowns().isOnCooldown(stack) || stack.getDamageValue() >= stack.getMaxDamage())
            return InteractionResult.FAIL;
        int tier = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getIntOr(DRAW, 1);
        if (tier < 0 || tier > 2) tier = 1;
        if (p.isShiftKeyDown()) return this.draw.select(p, stack, (tier + 1) % 3);
        int effect = this.draw.effect(tier), cost = Draw.cost(tier);
        int timer = 0, cooldown = 100;
        BlockPos target = null;
        switch (this.kind) {
            case "mud_lamp" -> {
                timer = 20 * effect;
                cooldown = 600;
            }
            case "echo_bucket" -> {
                if (!p.isUnderWater() || p.hasEffect(MobEffects.WATER_BREATHING)) return tell(p, "dive");
                timer = 20 * effect;
                cooldown = 1440;
            }
            case "rain_step", "cliff_sail" -> {
                if (p.onGround() || p.isPassenger() || p.isFallFlying() || p.isInWater() || p.getDeltaMovement().y >= 0)
                    return tell(p, "fall");
                timer = this.kind.equals("rain_step") ? 20 * effect : (int) Math.ceil(effect / .29) + 1;
                cooldown = timer + 200;
            }
            case "frost_compass" -> {
                if (l.dimension() != Level.OVERWORLD) return tell(p, "post");
                target = Arrays.stream(p.getPersistentData().getLongArray(POINT).orElse(new long[0])).mapToObj(BlockPos::of)
                        .filter(b -> l.hasChunkAt(b) && l.getBlockState(b).is(BlockTags.FENCES))
                        .min(Comparator.comparingDouble(b -> b.distSqr(pos))).orElse(null);
                if (target == null) return tell(p, "post");
                timer = 20 * effect;
            }
            case "fire_kite" -> {
                if (l.isRainingAt(pos)) return tell(p, "rain");
                double best = effect * effect + 1;
                for (BlockPos at : BlockPos.betweenClosed(pos.offset(-effect, -effect, -effect), pos.offset(effect, effect, effect))) {
                    double d = pos.distSqr(at);
                    if (d >= best || !l.hasChunkAt(at)) continue;
                    BlockState block = l.getBlockState(at);
                    if (!(block.getBlock() instanceof CampfireBlock || block.getBlock() instanceof AbstractFurnaceBlock)
                            || !block.getValue(BlockStateProperties.LIT) || !l.getBlockState(at.above()).isAir() || FieldFind.smothered(l, at))
                        continue;
                    target = at.immutable();
                    best = d;
                }
                if (target == null) return tell(p, "smoke", effect);
                if (!DailyAura.pay(p, cost)) return tell(p, "draw_cost", cost, Draw.available(p));
                point(p, target.above().getCenter());
                wear(p, stack, 100);
                return tell(p, "vent", target.getX() - pos.getX(), target.getY() - pos.getY(), target.getZ() - pos.getZ());
            }
            case "listening_ring" -> {
                if (p.hasEffect(CofireControlEffects.SILENCE)) return tell(p, "mute");
                ServerPlayer ally = l.players().stream().filter(t -> t != p && t.isAlive() && !t.isSpectator() && p.isAlliedTo(t)
                                && t.isShiftKeyDown() && t.distanceToSqr(p) <= effect * effect && p.hasLineOfSight(t) && !t.hasEffect(CofireControlEffects.SILENCE))
                        .min(Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
                if (ally == null) return tell(p, "consent", effect);
                if (!DailyAura.pay(p, cost)) return tell(p, "draw_cost", cost, Draw.available(p));
                ally.connection.send(new ClientboundSoundPacket(SoundEvents.NOTE_BLOCK_CHIME, SoundSource.PLAYERS, ally.getX(), ally.getY(), ally.getZ(), 1, .65f, p.getRandom().nextLong()));
                tell(ally, "retreat");
            }
            default -> {
                return TravelParty.use(p, stack, this.kind, cost, effect);
            }
        }
        if (timer > 0) {
            if (ACTIVE.containsKey(p)) return tell(p, "busy");
            if (!DailyAura.pay(p, cost)) return tell(p, "draw_cost", cost, Draw.available(p));
            Vec3 look = p.getLookAngle();
            ACTIVE.put(p, new Active(l, this.kind, l.getGameTime() + timer, p.position(), new Vec3(look.x, 0, look.z).normalize(), target, effect));
        }
        wear(p, stack, cooldown);
        return tell(p, "active", stack.getHoverName());
    }
}
