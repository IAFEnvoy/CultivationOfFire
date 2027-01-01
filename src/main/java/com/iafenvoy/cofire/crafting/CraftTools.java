package com.iafenvoy.cofire.crafting;

import com.iafenvoy.cofire.alchemy.BrineGathering;
import com.iafenvoy.cofire.block.VeinBlock;
import com.iafenvoy.cofire.item.KeelStone;
import com.iafenvoy.cofire.item.TravelParty;
import com.iafenvoy.cofire.item.WindBag;
import com.iafenvoy.cofire.registry.CofireAttachments;
import com.iafenvoy.cofire.registry.CofireBlocks;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.cofire.registry.CofireResourceKeys;
import com.iafenvoy.cofire.world.WorldAccess;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import com.iafenvoy.saturn.data.condition.EntityCondition;
import com.iafenvoy.saturn.data.cost.Cost;
import com.iafenvoy.saturn.data.cost.CostPayment;
import com.iafenvoy.saturn.data.cost.context.CostContext;
import com.iafenvoy.saturn.runtime.resulting.Result;
import com.iafenvoy.saturn.util.formula.FormulaContext;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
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
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.ExplosionKnockbackEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.NonNull;

import java.util.*;

public final class CraftTools {
    public record Rule(int cooldown, List<Cost> costs, List<EntityCondition> conditions) {
        public Rule {
            costs = List.copyOf(costs);
            conditions = List.copyOf(conditions);
        }

        public static final Codec<Rule> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(1, 72000).fieldOf("cooldown").forGetter(Rule::cooldown),
                Cost.LIST_CODEC.optionalFieldOf("costs", List.of()).forGetter(Rule::costs),
                EntityCondition.CODEC.listOf().optionalFieldOf("conditions", List.of()).forGetter(Rule::conditions)
        ).apply(i, Rule::new));
    }

    private static final String OWNER = "cofire:boat_owner";

    public record Sample(ServerLevel level, ItemStack held, ItemStack reference, long until) {
        boolean valid(ServerPlayer p) {
            return p.level() == this.level && p.isAlive() && !p.isSpectator() && p.getMainHandItem() == this.held && this.level.getGameTime() < this.until;
        }
    }

    public static void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getItemStack().getItem() instanceof BoatHook)
                || !(e.getTarget() instanceof AbstractBoat boat)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (e.getEntity() instanceof ServerPlayer player) BoatHook.pull(player, e.getItemStack(), boat);
    }

    public static void guardThorns(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getAmount() <= 0
                || !(event.getSource().is(DamageTypes.CACTUS) || event.getSource().is(DamageTypes.SWEET_BERRY_BUSH)))
            return;
        ItemStack glove = player.getOffhandItem();
        if (!glove.is(CofireItems.G_GLOVE.get()) || player.getCooldowns().isOnCooldown(glove)) return;
        event.setCanceled(true);
        player.getCooldowns().addCooldown(glove, 200);
    }

    public static void onPlayerTickPost(PlayerTickEvent.Post e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            ThresholdChime.tick(p);
            CombatTools.tick(p);
            GuardTools.tick(p);
            MovementTools.tick(p);
            WindLamp.tick(p);
            ReturnBrush.checkRoute(p);
            if (p.getMainHandItem().getItem() instanceof WatchLamp watch && p.level().getGameTime() % 10 == 0)
                watch.read(p, false);
        }
        if (e.getEntity() instanceof ServerPlayer player && player.hasData(CofireAttachments.SCALE_SAMPLE.get())
                && player.getData(CofireAttachments.SCALE_SAMPLE.get()).filter(s -> s.valid(player)).isEmpty())
            player.removeData(CofireAttachments.SCALE_SAMPLE.get());
        if (e.getEntity() instanceof ServerPlayer player && player.hasData(CofireAttachments.PILLAR_GRIP.get())
                && !PillarRing.held(player)) player.removeData(CofireAttachments.PILLAR_GRIP.get());
    }

    static boolean allowed(ServerPlayer player, BlockPos at, FormationProtection.Action action) {
        ServerLevel world = player.level();
        return !world.isOutsideBuildHeight(at) && world.isLoaded(at) && world.getWorldBorder().isWithinBounds(at)
                && WorldAccess.allows(world, player, at, action);
    }

    abstract static class Tool extends Item {

        Tool(Properties properties, int durability) {
            super(durability == 0 ? properties.stacksTo(1) : properties.durability(durability));
        }

        EquipmentSlot slot() {
            return EquipmentSlot.MAINHAND;
        }

        Rule ready(ServerPlayer p, ItemStack stack, boolean operating) {
            if (p.getItemBySlot(this.slot()) != stack || stack.isEmpty() || !p.isAlive() || p.isSpectator())
                return null;
            Rule rule = p.registryAccess().lookupOrThrow(CofireResourceKeys.CRAFT_TOOL).getValue(stack.getItem().builtInRegistryHolder().key().identifier());
            if (rule == null) {
                this.tell(p, "cofire.tool.missing");
                return null;
            }
            if (rule.conditions().stream().anyMatch(c -> !c.test(p, FormulaContext.of(p)))) {
                this.tell(p, "cofire.tool.realm");
                return null;
            }
            if (operating && (p.getCooldowns().isOnCooldown(stack) || stack.getDamageValue() >= stack.getMaxDamage())) {
                this.tell(p, "cofire.tool.cooldown");
                return null;
            }
            return rule;
        }

        boolean pay(ServerPlayer p, ItemStack stack, Rule rule) {
            if (!rule.costs().isEmpty() && CostPayment.pay(rule.costs(), CostContext.of(p, "cofire:craft_tool")) instanceof Result.FailureResult<?>) {
                this.tell(p, "cofire.tool.qi");
                return false;
            }
            stack.setDamageValue(stack.getDamageValue() + 1);
            p.getCooldowns().addCooldown(stack, rule.cooldown());
            return true;
        }

        InteractionResult tell(ServerPlayer p, String message) {
            p.sendSystemMessage(Component.translatable(this.getDescriptionId()).append(" · ").append(Component.translatable(message)), true);
            return InteractionResult.SUCCESS;
        }
    }

    public static final class ReturnBrush extends Tool {
        private record Route(ServerLevel world, List<BlockPos> points) {
        }

        private static final WeakHashMap<ServerPlayer, Route> routes = new WeakHashMap<>();

        public ReturnBrush(Properties properties) {
            super(properties, 48);
        }

        public static void bind(PlayerInteractEvent.RightClickBlock event) {
            Player user = event.getEntity();
            if (event.getHand() != InteractionHand.MAIN_HAND || !user.isShiftKeyDown()
                    || !event.getItemStack().is(CofireItems.REED_PAPER.get())
                    || !user.getOffhandItem().is(CofireItems.CINNABAR_MATERIAL.get())
                    || !user.level().getBlockState(event.getPos()).is(Blocks.LOOM)) return;
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            if (!(user instanceof ServerPlayer p) || !p.isAlive() || p.isSpectator() || !p.mayBuild()
                    || !p.isWithinBlockInteractionRange(event.getPos(), 0)
                    || !allowed(p, event.getPos(), FormationProtection.Action.ITEM_USE)) return;
            Inventory inventory = p.getInventory();
            int slot = inventory.findSlotMatchingItem(CofireItems.CORD.get().getDefaultInstance());
            if (slot < 0) {
                p.sendSystemMessage(Component.translatable("cofire.tool.brush_need"), true);
                return;
            }
            inventory.getItem(slot).consume(1, p);
            p.getOffhandItem().consume(1, p);
            p.getMainHandItem().consume(1, p);
            ItemStack blank = CofireItems.CHALK_BLANK.get().getDefaultInstance();
            if (p.getMainHandItem().isEmpty()) p.setItemInHand(InteractionHand.MAIN_HAND, blank);
            else inventory.placeItemBackInInventory(blank, false);
        }

        private static Route checkRoute(ServerPlayer p) {
            Route route = routes.get(p);
            if (route != null && (route.world != p.level() || !p.isAlive() || p.isSpectator()
                    || p.level().canSeeSky(p.blockPosition().above()))) {
                routes.remove(p);
                return null;
            }
            return route;
        }

        private static boolean junction(ServerPlayer p, BlockPos at) {
            if (!p.onGround() || p.isPassenger() || p.getAbilities().flying || p.level().canSeeSky(at.above()))
                return false;
            int exits = 0;
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos next = at.relative(d);
                if (allowed(p, next, FormationProtection.Action.ITEM_USE)
                        && p.level().noCollision(p, p.getBoundingBox().move(d.getStepX(), 0, d.getStepZ()))
                        && ++exits == 3) return true;
            }
            return false;
        }

        private static void show(ServerPlayer p, BlockPos at, int number) {
            p.sendSystemMessage(Component.translatable("cofire.tool.brush_point", number, at.getX(), at.getY(), at.getZ()));
        }

        @Override
        public @NonNull InteractionResult use(@NonNull Level level, @NonNull Player player, @NonNull InteractionHand hand) {
            if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
            if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
            ItemStack brush = p.getMainHandItem();
            Route route = checkRoute(p);
            if (p.isShiftKeyDown()) {
                if (route == null) return this.tell(p, "cofire.tool.brush_empty");
                for (int i = route.points.size() - 1; i >= 0; i--) show(p, route.points.get(i), i + 1);
                return InteractionResult.SUCCESS;
            }
            BlockPos at = p.blockPosition().immutable();
            if (!allowed(p, at, FormationProtection.Action.ITEM_USE) || !junction(p, at))
                return this.tell(p, "cofire.tool.brush_fork");
            if (route == null) route = new Route(p.level(), new ArrayList<>(3));
            int prior = route.points.indexOf(at);
            if (prior < 0) {
                if (route.points.size() == 3) return this.tell(p, "cofire.tool.brush_full");
                Rule rule = this.ready(p, brush, true);
                if (rule == null || !this.pay(p, brush, rule)) return InteractionResult.FAIL;
                prior = route.points.size();
                route.points.add(at);
                routes.put(p, route);
            }
            show(p, at, prior + 1);
            return InteractionResult.SUCCESS;
        }
    }

    public static final class WindLamp extends Tool {
        private record Flame(ServerLevel level, ItemStack lamp, long until) {
        }

        private static final WeakHashMap<ServerPlayer, Flame> burning = new WeakHashMap<>();

        public WindLamp(Properties properties) {
            super(properties, 48);
        }

        @Override
        public @NonNull InteractionResult use(@NonNull Level level, @NonNull Player player, @NonNull InteractionHand hand) {
            if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
            if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
            ItemStack lamp = p.getMainHandItem();
            Rule rule = this.ready(p, lamp, true);
            if (rule == null || !allowed(p, p.blockPosition(), FormationProtection.Action.ITEM_USE) || !this.pay(p, lamp, rule))
                return InteractionResult.FAIL;
            burning.put(p, new Flame(p.level(), lamp, level.getGameTime() + 100));
            tick(p);
            return InteractionResult.SUCCESS;
        }

        private static void tick(ServerPlayer p) {
            Flame flame = burning.get(p);
            if (flame == null) return;
            long left = flame.until - p.level().getGameTime();
            if (left <= 0 || p.level() != flame.level || p.getMainHandItem() != flame.lamp || !p.isAlive() || p.isSpectator()) {
                burning.remove(p);
                return;
            }
            if (left % 5 != 0 || !allowed(p, p.blockPosition(), FormationProtection.Action.ITEM_USE)) return;
            Direction from = WindBag.inlet(p.level(), p.blockPosition());
            Vec3 base = p.getEyePosition().add(p.getLookAngle().scale(.65)).add(0, -.35, 0);
            for (int i = 0; i < 4; i++) {
                Vec3 point = from == null ? base : base.add(from.getStepX() * i * .09, 0, from.getStepZ() * i * .09);
                p.level().sendParticles(ParticleTypes.SMALL_FLAME, point.x, point.y + i * .05, point.z, 1, 0, 0, 0, 0);
            }
            p.sendSystemMessage(Component.translatable("cofire.tool.draft",
                    Component.translatable("cofire.wind." + (from == null ? "calm" : from.getName()))), true);
        }
    }

    public static final class WatchLamp extends Tool {
        private static final String SITE = "cofire:watch_site", WORLD = "cofire:watch_world", END = "cofire:watch_end";

        public WatchLamp(Properties properties) {
            super(properties, 48);
        }

        private static boolean lantern(ServerPlayer p, BlockPos at) {
            if (!at.closerToCenterThan(p.position(), 6) || !allowed(p, at, FormationProtection.Action.ITEM_USE))
                return false;
            BlockState state = p.level().getBlockState(at);
            return state.is(Blocks.LANTERN) || state.is(Blocks.SOUL_LANTERN);
        }

        @Override
        public @NonNull InteractionResult onItemUseFirst(@NonNull ItemStack lamp, UseOnContext ctx) {
            if (ctx.getHand() != InteractionHand.MAIN_HAND || !ctx.isSecondaryUseActive())
                return InteractionResult.PASS;
            BlockPos at = ctx.getClickedPos();
            BlockState target = ctx.getLevel().getBlockState(at);
            if (!target.is(Blocks.LANTERN) && !target.is(Blocks.SOUL_LANTERN)) return InteractionResult.PASS;
            if (!(ctx.getPlayer() instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
            if (!lantern(p, at)) return InteractionResult.PASS;
            Rule rule = this.ready(p, lamp, true);
            if (rule == null || !this.pay(p, lamp, rule)) return InteractionResult.FAIL;
            CustomData.update(DataComponents.CUSTOM_DATA, lamp, tag -> {
                tag.putLong(SITE, at.asLong());
                tag.putString(WORLD, p.level().dimension().identifier().toString());
                tag.putLong(END, p.level().getGameTime() + 1200);
            });
            return this.tell(p, "cofire.tool.watch_set");
        }

        @Override
        public @NonNull InteractionResult use(@NonNull Level level, @NonNull Player player, @NonNull InteractionHand hand) {
            if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
            if (player instanceof ServerPlayer p) this.read(p, true);
            return InteractionResult.SUCCESS;
        }

        private void read(ServerPlayer p, boolean manual) {
            ItemStack lamp = p.getMainHandItem();
            if (!p.isAlive() || p.isSpectator()) return;
            CompoundTag tag = lamp.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
            if (!tag.contains(END)) {
                if (manual) p.sendSystemMessage(Component.translatable("cofire.tool.watch_empty"), true);
                return;
            }
            long left = tag.getLongOr(END, 0) - p.level().getGameTime();
            if (!manual && (left > 200 || left <= -10)) return;
            BlockPos at = BlockPos.of(tag.getLongOr(SITE, 0));
            if (!p.level().dimension().identifier().toString().equals(tag.getStringOr(WORLD, "")) || !lantern(p, at)) {
                if (manual) p.sendSystemMessage(Component.translatable("cofire.tool.watch_away"), true);
                return;
            }
            if (left <= 0) p.sendSystemMessage(Component.translatable("cofire.tool.watch_now"), true);
            else p.sendSystemMessage(Component.translatable("cofire.tool.watch_left", (left + 19) / 20), true);
            if (!manual) p.level().sendParticles(ParticleTypes.END_ROD, at.getX() + .5, at.getY() + .7, at.getZ() + .5,
                    6, .08, .1, .08, .01);
        }
    }

    public static final class ReadyQuiver extends Tool {
        public ReadyQuiver(Properties properties) {
            super(properties, 0);
        }

        @Override
        public boolean canFitInsideContainerItems() {
            return false;
        }

        @Override
        public @NonNull InteractionResult use(@NonNull Level level, @NonNull Player player, @NonNull InteractionHand hand) {
            if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
            if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
            ItemStack bag = p.getMainHandItem(), off = p.getOffhandItem();
            if (p.isSpectator() || !p.isAlive() || bag.getCount() != 1) return InteractionResult.FAIL;
            ArrayList<ItemStack> slots = new ArrayList<>(bag.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY)
                    .nonEmptyItemCopyStream().toList());
            if (slots.size() > 9 || slots.stream().anyMatch(s -> !ordinary(s))) return InteractionResult.FAIL;
            if (!off.isEmpty() && !ordinary(off)) return this.tell(p, "cofire.tool.load");
            if (p.isShiftKeyDown() && off.isEmpty()) {
                // Manual unloading stays available after a realm regression.
                if (!slots.isEmpty()) p.setItemInHand(InteractionHand.OFF_HAND, slots.removeLast());
            } else {
                Rule rule = this.ready(p, bag, false);
                if (rule == null || p.getCooldowns().isOnCooldown(bag)) return InteractionResult.FAIL;
                if (p.isShiftKeyDown()) {
                    for (ItemStack slot : slots) {
                        int n = Math.min(off.getCount(), slot.getMaxStackSize() - slot.getCount());
                        if (n > 0) {
                            slot.grow(n);
                            off.shrink(n);
                        }
                    }
                    if (!off.isEmpty() && slots.size() < 9) slots.add(off.split(off.getCount()));
                } else {
                    if (slots.isEmpty() || off.getCount() >= 16) return this.tell(p, "cofire.tool.load");
                    ItemStack filled = off.copy();
                    while (!slots.isEmpty() && filled.getCount() < 16) {
                        ItemStack last = slots.getLast();
                        ItemStack taken = last.split(16 - filled.getCount());
                        if (filled.isEmpty()) filled = taken;
                        else filled.grow(taken.getCount());
                        if (last.isEmpty()) slots.removeLast();
                    }
                    p.setItemInHand(InteractionHand.OFF_HAND, filled);
                }
                p.getCooldowns().addCooldown(bag, rule.cooldown());
            }
            bag.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(slots));
            p.sendSystemMessage(Component.translatable("cofire.tool.arrows", slots.stream().mapToInt(ItemStack::getCount).sum()), true);
            return InteractionResult.SUCCESS;
        }

        private static boolean ordinary(ItemStack stack) {
            return ItemStack.isSameItemSameComponents(stack, Items.ARROW.getDefaultInstance());
        }
    }

    public static final class ThresholdChime extends Tool {
        private record Watch(ServerLevel level, BlockPos at, boolean eastWest, long expires,
                             HashMap<UUID, Vec3> prior) {
        }

        private static final WeakHashMap<ServerPlayer, Watch> watches = new WeakHashMap<>();

        public ThresholdChime(Properties properties) {
            super(properties, 48);
        }

        @Override
        public @NonNull InteractionResult onItemUseFirst(@NonNull ItemStack stack, UseOnContext ctx) {
            if (ctx.getHand() != InteractionHand.MAIN_HAND || ctx.getClickedFace() != Direction.UP)
                return InteractionResult.PASS;
            if (!(ctx.getPlayer() instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
            BlockPos floor = ctx.getClickedPos();
            Rule rule = this.ready(p, stack, true);
            if (rule == null || !p.isWithinBlockInteractionRange(floor, 0) || !visible(p, floor)
                    || !p.level().getBlockState(floor).isFaceSturdy(p.level(), floor, Direction.UP)
                    || !this.pay(p, stack, rule)) return InteractionResult.FAIL;
            watches.put(p, new Watch(p.level(), floor.above(), p.getDirection().getAxis() == Direction.Axis.X,
                    p.level().getGameTime() + 600, new HashMap<>()));
            tick(p);
            return this.tell(p, "cofire.tool.marked");
        }

        private static void tick(ServerPlayer p) {
            Watch w = watches.get(p);
            if (w == null) return;
            if (!p.isAlive() || p.level() != w.level || w.level.getGameTime() >= w.expires
                    || !w.level.isLoaded(w.at) || !w.level.getBlockState(w.at.below()).isFaceSturdy(w.level, w.at.below(), Direction.UP)) {
                watches.remove(p);
                return;
            }
            Vec3 center = w.at.getCenter();
            AABB line = new AABB(w.at).inflate(0, .25, 0);
            HashMap<UUID, Vec3> next = new HashMap<>();
            for (Entity e : w.level.getEntities(p, line.inflate(2), e -> e.isAlive() && !e.isSpectator()
                    && (e instanceof LivingEntity && e.getBbHeight() >= 1 || e instanceof FallingBlockEntity || e instanceof AbstractMinecart))) {
                Vec3 b = e.position().subtract(center);
                next.put(e.getUUID(), b);
                Vec3 a = w.prior.get(e.getUUID());
                if (a == null) continue;
                double before = w.eastWest ? a.x : a.z, after = w.eastWest ? b.x : b.z;
                if ((before < 0) == (after < 0)) continue;
                Vec3 hit = center.add(a.lerp(b, before / (before - after)));
                if (!line.contains(hit)) continue;
                watches.remove(p);
                w.level.playSound(null, w.at, SoundEvents.BELL_BLOCK,
                        SoundSource.BLOCKS, 1, 1.3F);
                p.sendSystemMessage(Component.translatable("cofire.tool.crossing", w.at.getX(), w.at.getY(), w.at.getZ()), true);
                return;
            }
            w.prior.clear();
            w.prior.putAll(next);
        }
    }

    public static final class DustMask extends Tool {
        private record Filter(ItemStack mask, long until) {
        }

        private static final WeakHashMap<ServerPlayer, Filter> filters = new WeakHashMap<>();

        @Override
        EquipmentSlot slot() {
            return EquipmentSlot.HEAD;
        }

        public DustMask(Properties properties) {
            super(properties.equippable(EquipmentSlot.HEAD), 32);
        }

        public static boolean filter(ServerPlayer p) {
            ItemStack stack = p.getItemBySlot(EquipmentSlot.HEAD);
            if (!(stack.getItem() instanceof DustMask mask)) return false;
            long now = p.level().getGameTime();
            Filter active = filters.get(p);
            if (active != null && active.mask == stack && now < active.until) return true;
            Rule rule = mask.ready(p, stack, true);
            if (rule == null || !mask.pay(p, stack, rule)) return false;
            filters.put(p, new Filter(stack, now + 240));
            mask.tell(p, "cofire.tool.filter");
            return true;
        }
    }

    private static boolean visible(ServerPlayer p, BlockPos at) {
        return allowed(p, at, FormationProtection.Action.ITEM_USE)
                && p.level().clip(new ClipContext(p.getEyePosition(), at.getCenter(),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p)).getBlockPos().equals(at);
    }

    public static final class MeditationMat extends Tool {
        public MeditationMat(Properties properties) {
            super(properties, 48);
        }

        @Override
        public @NonNull InteractionResult use(@NonNull Level level, @NonNull Player player, @NonNull InteractionHand hand) {
            if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
            if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
            ItemStack mat = p.getMainHandItem();
            Rule rule = this.ready(p, mat, true);
            if (rule == null || !this.pay(p, mat, rule)) return InteractionResult.FAIL;
            for (BlockPos at : BlockPos.withinManhattan(p.blockPosition(), 5, 3, 5)) {
                if (!level.isLoaded(at) || at.distSqr(p.blockPosition()) > 25) continue;
                BlockState state = level.getBlockState(at);
                if ((state.getBlock() instanceof AbstractFurnaceBlock && state.getValue(BlockStateProperties.LIT)
                        || state.is(Blocks.NOTE_BLOCK) && state.getValue(BlockStateProperties.POWERED)
                        || state.is(Blocks.JUKEBOX) && level.getBlockEntity(at) instanceof JukeboxBlockEntity box
                        && box.getSongPlayer().isPlaying()) && visible(p, at)) {
                    p.sendSystemMessage(Component.translatable("cofire.tool.noise", state.getBlock().getName(),
                            at.getX(), at.getY(), at.getZ()), true);
                    return InteractionResult.SUCCESS;
                }
            }
            return this.tell(p, "cofire.tool.quiet");
        }
    }

    public static final class StrataMirror extends Tool {
        private record Face(ServerLevel level, BlockPos pos, ItemStack mirror, long until) {
        }

        private static final WeakHashMap<ServerPlayer, Face> samples = new WeakHashMap<>();

        public StrataMirror(Properties properties) {
            super(properties, 48);
        }

        @Override
        public @NonNull InteractionResult onItemUseFirst(@NonNull ItemStack stack, UseOnContext use) {
            if (use.getHand() != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
            BlockPos at = use.getClickedPos();
            BlockState state = use.getLevel().getBlockState(at);
            if (!(state.getBlock() instanceof VeinBlock) && !state.is(CofireBlocks.RINGING_ORE.get())
                    && !state.is(CofireBlocks.CINNABAR_ORE.get()) && !state.is(Tags.Blocks.ORES))
                return InteractionResult.PASS;
            if (!(use.getPlayer() instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
            Rule rule = this.ready(p, stack, true);
            if (rule == null || !p.isWithinBlockInteractionRange(at, 0) || !visible(p, at))
                return InteractionResult.FAIL;
            Face first = samples.get(p);
            long now = p.level().getGameTime();
            if (first == null || first.level != p.level() || first.mirror != stack || now >= first.until || p.isShiftKeyDown()) {
                samples.put(p, new Face(p.level(), at.immutable(), stack, now + 600));
                return this.tell(p, "cofire.tool.sample");
            }
            if (first.pos.equals(at)) return this.tell(p, "cofire.tool.sample");
            if (!this.pay(p, stack, rule)) return InteractionResult.FAIL;
            samples.remove(p);
            return this.tell(p, first.pos.getY() == at.getY() ? "cofire.tool.same" : "cofire.tool.different");
        }
    }

    public static final class Raincutter extends Tool {
        public Raincutter(Properties properties) {
            super(properties, 64);
        }

        @Override
        public @NonNull InteractionResult use(@NonNull Level level, @NonNull Player player, @NonNull InteractionHand hand) {
            if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
            if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
            ItemStack stack = p.getMainHandItem();
            Rule rule = this.ready(p, stack, true);
            if (rule == null) return InteractionResult.FAIL;
            Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
            List<Arrow> arrows = p.level().getEntitiesOfClass(Arrow.class, new AABB(eye, eye).inflate(3), arrow ->
                    arrow.isAlive() && arrow.getOwner() != p && arrow.getPickupItemStackOrigin().is(Items.ARROW)
                            && arrow.distanceToSqr(eye) <= 9 && arrow.position().subtract(eye).dot(look) > 0
                            && arrow.getDeltaMovement().dot(eye.subtract(arrow.position())) > 0
                            && allowed(p, arrow.blockPosition(), FormationProtection.Action.ITEM_USE) && p.hasLineOfSight(arrow));
            if (arrows.isEmpty()) return this.tell(p, "cofire.tool.no_arrows");
            if (!this.pay(p, stack, rule)) return InteractionResult.FAIL;
            arrows.sort(Comparator.comparingDouble(a -> a.distanceToSqr(eye)));
            for (Arrow arrow : arrows.subList(0, Math.min(2, arrows.size()))) {
                p.level().sendParticles(ParticleTypes.CRIT, arrow.getX(), arrow.getY(), arrow.getZ(), 6, .1, .1, .1, .04);
                arrow.discard();
            }
            p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP,
                    SoundSource.PLAYERS, .8F, 1.1F);
            return InteractionResult.SUCCESS;
        }
    }

    public static final class GardenTool extends Tool {
        private final boolean brush;

        public GardenTool(Properties properties, boolean brush) {
            super(properties, 48);
            this.brush = brush;
        }

        private static boolean editable(ServerPlayer player, BlockPos at) {
            return player.isWithinBlockInteractionRange(at, 0) && allowed(player, at, FormationProtection.Action.INTERACT)
                    && WorldAccess.allows(player.level(), player, at, FormationProtection.Action.ITEM_USE,
                    FormationProtection.Action.BREAK, FormationProtection.Action.PLACE);
        }

        @Override
        public @NonNull InteractionResult onItemUseFirst(@NonNull ItemStack stack, UseOnContext ctx) {
            if (ctx.getHand() != InteractionHand.MAIN_HAND || ctx.getPlayer() == null) return InteractionResult.PASS;
            if (!(ctx.getPlayer() instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
            Rule rule = this.ready(p, stack, true);
            BlockPos pos = ctx.getClickedPos();
            if (rule == null || !p.mayBuild() || !editable(p, pos)) return InteractionResult.FAIL;
            ServerLevel world = p.level();
            BlockState crop = world.getBlockState(pos);
            if (!crop.hasProperty(CofireBlocks.POLLINATED) || !crop.getValue(BlockStateProperties.PERSISTENT))
                return this.tell(p, "cofire.garden.planted");
            BlockPos source = pos.below();
            if (this.brush) {
                if (crop.getValue(CofireBlocks.POLLINATED)) return this.tell(p, "cofire.garden.done");
                source = null;
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    BlockPos near = pos.relative(side);
                    if (editable(p, near) && world.getBlockState(near).is(Blocks.FLOWERING_AZALEA)) {
                        source = near;
                        break;
                    }
                }
                if (source == null) return this.tell(p, "cofire.garden.flower");
            } else {
                long time = Math.floorMod(world.getOverworldClockTime(), 24000);
                if (world.dimension() != Level.OVERWORLD || time < 5000 || time >= 7000
                        || world.isRaining() || !world.canSeeSky(pos.above()))
                    return this.tell(p, "cofire.garden.sun");
                if (!editable(p, source) || !world.getBlockState(source).is(Blocks.FARMLAND)
                        || world.getBlockState(source).getValue(BlockStateProperties.MOISTURE) != 0)
                    return this.tell(p, "cofire.garden.dry");
            }
            BlockState old = world.getBlockState(source);
            BlockState next = this.brush ? Blocks.AZALEA.defaultBlockState() : old.setValue(BlockStateProperties.MOISTURE, 1);
            if (!next.canSurvive(world, source) || !this.pay(p, stack, rule)) return InteractionResult.FAIL;
            if (!world.setBlockAndUpdate(source, next)) return InteractionResult.FAIL;
            if (this.brush && (world.getBlockState(pos) != crop || !world.setBlockAndUpdate(pos, crop.setValue(CofireBlocks.POLLINATED, true)))) {
                world.setBlockAndUpdate(source, old);
                return InteractionResult.FAIL;
            }
            world.sendParticles(this.brush ? ParticleTypes.HAPPY_VILLAGER : ParticleTypes.SPLASH,
                    pos.getX() + .5, pos.getY() + .55, pos.getZ() + .5, 6, .2, .1, .2, 0);
            return this.tell(p, this.brush ? "cofire.garden.pollinated" : "cofire.garden.shaded");
        }
    }

    public static final class RainCape extends Tool {
        public RainCape(Properties properties) {
            super(properties, 24);
        }

        @Override
        public @NonNull InteractionResult use(@NonNull Level level, @NonNull Player user, @NonNull InteractionHand hand) {
            if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
            if (!(user instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
            ItemStack cape = p.getMainHandItem();
            Rule rule = this.ready(p, cape, true);
            if (rule == null) return InteractionResult.FAIL;
            if (p.isInWater()) return this.tell(p, "cofire.cape.water");
            if (!this.pay(p, cape, rule)) return InteractionResult.FAIL;
            TravelParty.cover(p);
            return this.tell(p, "cofire.cape.cover");
        }
    }

    public static final class Probe extends Tool {
        private final boolean dew;

        public Probe(Properties properties, boolean dew) {
            super(properties, 48);
            this.dew = dew;
        }

        @Override
        public @NonNull InteractionResult onItemUseFirst(@NonNull ItemStack stack, UseOnContext ctx) {
            if (ctx.getHand() != InteractionHand.MAIN_HAND || ctx.getPlayer() == null) return InteractionResult.PASS;
            if (!(ctx.getPlayer() instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
            BlockPos pos = ctx.getClickedPos();
            Rule rule = this.ready(p, stack, true);
            if (rule == null || !p.isWithinBlockInteractionRange(pos, 0) || !allowed(p, pos, FormationProtection.Action.INTERACT))
                return InteractionResult.FAIL;
            ServerLevel world = p.level();
            BlockState state = world.getBlockState(pos);
            String result;
            if (this.dew) {
                if (world.dimension() != Level.OVERWORLD || Math.floorMod(world.getOverworldClockTime(), 24000) >= 2000)
                    return this.tell(p, "cofire.probe.dawn");
                if (ctx.getClickedFace() != Direction.UP || !state.isFaceSturdy(world, pos, Direction.UP)
                        || !state.getFluidState().isEmpty() || !world.getFluidState(pos.above()).isEmpty() || !world.canSeeSky(pos.above()))
                    return this.tell(p, "cofire.probe.sky");
                boolean salty = world.getBiome(pos).unwrapKey()
                        .map(key -> BrineGathering.coastal(key.identifier().getPath(), pos.getY())).orElse(false);
                result = salty ? "cofire.probe.salt" : "cofire.probe.fresh";
            } else {
                if (!state.is(Blocks.DECORATED_POT) || !p.getBoundingBox().inflate(1).intersects(new AABB(pos)))
                    return this.tell(p, "cofire.probe.pot");
                result = state.getValue(BlockStateProperties.WATERLOGGED) ? "cofire.probe.wet" : "cofire.probe.dry";
            }
            if (!this.pay(p, stack, rule)) return InteractionResult.FAIL;
            return this.tell(p, result);
        }
    }

    public record Grip(ServerLevel level, BlockPos foot, ItemStack ring) {
        boolean valid(ServerPlayer p) {
            if (p.level() != this.level || p.getMainHandItem() != this.ring || this.ring.isEmpty() || !p.isAlive() || p.isSpectator()
                    || !p.getBoundingBox().inflate(.125, 0, .125).intersects(new AABB(this.foot).expandTowards(0, 1, 0))
                    || !this.level.isLoaded(this.foot)) return false;
            BlockState state = this.level.getBlockState(this.foot);
            return state.getOptionalValue(BlockStateProperties.AXIS).orElse(null) == Direction.Axis.Y
                    && (state.is(BlockTags.LOGS) || state.is(Blocks.QUARTZ_PILLAR) || state.is(Blocks.PURPUR_PILLAR)
                    || state.is(Blocks.BASALT) || state.is(Blocks.POLISHED_BASALT))
                    && this.level.getBlockState(this.foot.above()) == state;
        }
    }

    public static final class PillarRing extends Tool {
        public PillarRing(Properties properties) {
            super(properties, 24);
        }

        private static boolean held(ServerPlayer p) {
            return p.hasData(CofireAttachments.PILLAR_GRIP.get())
                    && p.getData(CofireAttachments.PILLAR_GRIP.get()).filter(g -> g.valid(p)).isPresent();
        }

        private static boolean release(ServerPlayer p) {
            if (!held(p)) return false;
            p.removeData(CofireAttachments.PILLAR_GRIP.get());
            p.sendSystemMessage(Component.translatable("cofire.brace.spent"), true);
            return true;
        }

        public static void knock(LivingKnockBackEvent event) {
            if (event.getStrength() > 0 && event.getEntity() instanceof ServerPlayer p && release(p))
                event.setCanceled(true);
        }

        public static void blast(ExplosionKnockbackEvent event) {
            if (event.getKnockbackVelocity().lengthSqr() > 0 && event.getAffectedEntity() instanceof ServerPlayer p && release(p))
                event.setKnockbackVelocity(Vec3.ZERO);
        }

        @Override
        public @NonNull InteractionResult onItemUseFirst(@NonNull ItemStack stack, UseOnContext ctx) {
            if (ctx.getHand() != InteractionHand.MAIN_HAND || ctx.getPlayer() == null) return InteractionResult.PASS;
            if (!(ctx.getPlayer() instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
            if (held(p)) return this.tell(p, "cofire.brace.ready");
            BlockPos hit = ctx.getClickedPos();
            Rule rule = this.ready(p, stack, true);
            if (rule == null || !p.isWithinBlockInteractionRange(hit, 0) || !allowed(p, hit, FormationProtection.Action.INTERACT))
                return InteractionResult.FAIL;
            Grip grip = new Grip(p.level(), hit, stack);
            if (!grip.valid(p)) grip = new Grip(p.level(), hit.below(), stack);
            if (!grip.valid(p)) return this.tell(p, "cofire.brace.need");
            if (!this.pay(p, stack, rule)) return InteractionResult.FAIL;
            p.setData(CofireAttachments.PILLAR_GRIP.get(), Optional.of(grip));
            return this.tell(p, "cofire.brace.ready");
        }
    }

    public static final class MoonNet extends Tool {
        public static final String MIXED = "cofire:mixed_throwers";

        public MoonNet(Properties properties) {
            super(properties, 32);
        }

        private static boolean reachable(ServerPlayer player, ItemEntity drop) {
            if (!drop.isAlive() || drop.hasPickUpDelay() || drop.getOwner() != player || player.distanceToSqr(drop) > 16
                    || drop.getPersistentData().getBooleanOr(MIXED, false)
                    || drop.getTarget() != null && !player.getUUID().equals(drop.getTarget())) return false;
            ServerLevel world = player.level();
            BlockPos at = drop.blockPosition();
            if (!world.getFluidState(at).is(FluidTags.WATER)) at = at.below();
            FluidState fluid = world.getFluidState(at);
            return fluid.is(FluidTags.WATER) && world.getFluidState(at.above()).isEmpty()
                    && Math.abs(drop.getY() - at.getY() - fluid.getHeight(world, at)) <= .35
                    && player.hasLineOfSight(drop) && allowed(player, drop.blockPosition(), FormationProtection.Action.ENTITY_INTERACT);
        }

        @Override
        public @NonNull InteractionResult use(@NonNull Level level, @NonNull Player user, @NonNull InteractionHand hand) {
            if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
            if (!(user instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
            ItemStack net = p.getMainHandItem();
            Rule rule = this.ready(p, net, true);
            if (rule == null || !allowed(p, p.blockPosition(), FormationProtection.Action.ITEM_USE))
                return InteractionResult.FAIL;
            ItemEntity drop = level.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(4), e -> reachable(p, e))
                    .stream().min(Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
            if (drop == null) return this.tell(p, "cofire.net.empty");
            Inventory inventory = p.getInventory();
            if (inventory.getFreeSlot() < 0 && inventory.getSlotWithRemainingSpace(drop.getItem()) < 0)
                return this.tell(p, "cofire.net.full");
            int count = drop.getItem().getCount();
            if (!rule.costs().isEmpty() && !this.pay(p, net, rule)) return InteractionResult.FAIL;
            drop.playerTouch(p);
            if (rule.costs().isEmpty() && (!drop.isAlive() || drop.getItem().getCount() < count))
                this.pay(p, net, rule);
            return InteractionResult.SUCCESS;
        }
    }

    public static final class BoatHook extends Tool {
        public BoatHook(Properties properties) {
            super(properties, 16);
        }

        @Override
        public @NonNull InteractionResult use(@NonNull Level level, @NonNull Player user, @NonNull InteractionHand hand) {
            if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
            if (user instanceof ServerPlayer p) {
                Vec3 eye = p.getEyePosition();
                Vec3 ray = p.getLookAngle().scale(5);
                EntityHitResult hit = ProjectileUtil.getEntityHitResult(p, eye, eye.add(ray), p.getBoundingBox().expandTowards(ray).inflate(1),
                        e -> e instanceof AbstractBoat, 25);
                if (hit != null) return pull(p, p.getMainHandItem(), (AbstractBoat) hit.getEntity());
                return this.tell(p, "cofire.tool.aim");
            }
            return InteractionResult.SUCCESS;
        }

        static InteractionResult pull(ServerPlayer p, ItemStack stack, AbstractBoat boat) {
            BoatHook tool = (BoatHook) stack.getItem();
            Rule rule = tool.ready(p, stack, true);
            if (rule == null) return InteractionResult.FAIL;
            if (p.isPassenger() || !boat.isAlive() || boat.level() != p.level() || p.distanceToSqr(boat) > 25
                    || !p.hasLineOfSight(boat) || !allowed(p, boat.blockPosition(), FormationProtection.Action.ENTITY_INTERACT)
                    || boat.isVehicle() || KeelStone.isMoored(boat) || !water(p.level(), boat.blockPosition()))
                return tool.tell(p, "cofire.tool.path");
            if (!p.getStringUUID().equals(boat.getPersistentData().getStringOr(OWNER, "")))
                return tool.tell(p, "cofire.tool.owner");
            Vec3 toward = p.position().subtract(boat.position()).multiply(1, 0, 1);
            int steps = Math.clamp((int) Math.floor((toward.length() - 1.5) / .2), 0, 17);
            Vec3 step = toward.normalize().scale(.2);
            Vec3 origin = boat.position();
            int distance = 0;
            for (int i = 1; i <= steps; i++) {
                Vec3 delta = step.scale(i);
                AABB swept = boat.getBoundingBox().expandTowards(delta);
                if (!p.level().getWorldBorder().isWithinBounds(swept)
                        || !p.level().hasChunksAt(BlockPos.containing(swept.minX, swept.minY, swept.minZ), BlockPos.containing(swept.maxX, swept.maxY, swept.maxZ))
                        || !p.level().noCollision(boat, swept)
                        || !water(p.level(), BlockPos.containing(origin.add(delta)))
                        || !allowed(p, BlockPos.containing(origin.add(delta)), FormationProtection.Action.ENTITY_INTERACT))
                    break;
                distance = i;
            }
            if (distance == 0) return tool.tell(p, "cofire.tool.blocked");
            if (!tool.pay(p, stack, rule)) return InteractionResult.FAIL;
            boat.move(MoverType.SELF, step.scale(distance));
            boat.setDeltaMovement(0, boat.getDeltaMovement().y, 0);
            boat.setPaddleState(false, false);
            boat.needsSync = true;
            p.level().sendParticles(ParticleTypes.SPLASH, boat.getX(), boat.getY(), boat.getZ(), 8, .35, .06, .35, .02);
            return tool.tell(p, "cofire.tool.towed");
        }

        private static boolean water(ServerLevel level, BlockPos pos) {
            return level.getFluidState(pos).is(FluidTags.WATER) || level.getFluidState(pos.below()).is(FluidTags.WATER);
        }
    }

    public static final class TravelScale extends Tool {
        public TravelScale(Properties properties) {
            super(properties, 16);
        }

        @Override
        public @NonNull InteractionResult use(@NonNull Level level, @NonNull Player user, @NonNull InteractionHand hand) {
            if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
            if (!(user instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
            ItemStack stack = p.getMainHandItem();
            Rule rule = this.ready(p, stack, !p.isShiftKeyDown());
            if (rule == null || !allowed(p, p.blockPosition(), FormationProtection.Action.ITEM_USE))
                return InteractionResult.FAIL;
            ItemStack off = p.getOffhandItem();
            if (off.isEmpty() || off.getMaxStackSize() <= 1) return this.tell(p, "cofire.tool.goods");
            if (p.isShiftKeyDown()) {
                p.setData(CofireAttachments.SCALE_SAMPLE.get(), Optional.of(new Sample(p.level(), stack, off.copy(), p.level().getGameTime() + 600)));
                return this.tell(p, "cofire.tool.recorded");
            }
            Sample first = p.getData(CofireAttachments.SCALE_SAMPLE.get()).filter(s -> s.valid(p)).orElse(null);
            if (first == null || !ItemStack.isSameItemSameComponents(off, first.reference()))
                return this.tell(p, "cofire.tool.match");
            if (!this.pay(p, stack, rule)) return InteractionResult.FAIL;
            p.removeData(CofireAttachments.SCALE_SAMPLE.get());
            int order = Integer.compare(off.getCount(), first.reference().getCount());
            return this.tell(p, order == 0 ? "cofire.tool.equal" : order > 0 ? "cofire.tool.heavy" : "cofire.tool.light");
        }
    }

    public static final class FlowNeedle extends Tool {
        public FlowNeedle(Properties properties) {
            super(properties, 32);
        }

        @Override
        public @NonNull InteractionResult onItemUseFirst(@NonNull ItemStack stack, UseOnContext ctx) {
            if (ctx.getHand() != InteractionHand.MAIN_HAND || ctx.getPlayer() == null) return InteractionResult.PASS;
            if (!(ctx.getPlayer() instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
            Rule rule = this.ready(p, stack, true);
            BlockPos hit = ctx.getClickedPos();
            if (rule == null || !p.isWithinBlockInteractionRange(hit, 0) || !allowed(p, hit, FormationProtection.Action.INTERACT))
                return InteractionResult.FAIL;
            ServerLevel world = p.level();
            BlockPos at = world.getFluidState(hit).is(FluidTags.WATER) ? hit : hit.relative(ctx.getClickedFace());
            if (!allowed(p, at, FormationProtection.Action.INTERACT) || !world.getFluidState(at).is(FluidTags.WATER)
                    || !world.getBlockState(at).getCollisionShape(world, at).isEmpty())
                return this.tell(p, "cofire.tool.edge");
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos neighbor = at.relative(side);
                if (!world.isLoaded(neighbor) || !world.isLoaded(neighbor.below()))
                    return this.tell(p, "cofire.tool.unloaded");
            }
            if (!this.pay(p, stack, rule)) return InteractionResult.FAIL;
            Vec3 flow = world.getFluidState(at).getFlow(world, at).multiply(1, 0, 1);
            if (flow.lengthSqr() < .000001) return this.tell(p, "cofire.tool.still");
            Vec3 vec = flow.normalize();
            Vec3 tip = at.getCenter().add(0, .6, 0);
            DustParticleOptions color = new DustParticleOptions(0x66E6CC, .55F);
            for (int i = 0; i < 7; i++) {
                Vec3 point = tip.add(vec.scale(.12 * i));
                world.sendParticles(p, color, false, false, point.x, point.y, point.z, 1, 0, 0, 0, 0);
            }
            return this.tell(p, (Math.abs(vec.x) >= Math.abs(vec.z) ? (vec.x > 0 ? "cofire.tool.east" : "cofire.tool.west") : (vec.z > 0 ? "cofire.tool.south" : "cofire.tool.north")));
        }
    }
}
