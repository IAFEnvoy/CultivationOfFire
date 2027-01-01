package com.iafenvoy.cofire.formation;


import com.iafenvoy.cofire.crafting.LensWork;
import com.iafenvoy.cofire.cultivation.RealmAccess;
import com.iafenvoy.cofire.registry.CofireAttachments;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.cofire.world.WorldAccess;
import com.iafenvoy.mxt.data.cultivation.RealmStage;
import com.iafenvoy.mxt.data.formation.Formation;
import com.iafenvoy.mxt.event.FormationEvent;
import com.iafenvoy.mxt.registry.MxtAttachments;
import com.iafenvoy.mxt.registry.MxtResourceKeys;
import com.iafenvoy.mxt.runtime.formation.*;
import com.iafenvoy.saturn.registry.SaturnAttachments;
import com.iafenvoy.saturn.runtime.resulting.Result;
import com.iafenvoy.saturn.util.MiscUtil;
import com.iafenvoy.saturn.util.formula.FormulaContext;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.TriState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.math.BigDecimal;
import java.util.*;

public final class BladeArray {
    public static final Identifier ID = Identifier.parse("cofire:blade");

    public record Plan(ServerLevel level, BlockPos center, int step, long until, Direction entry,
                       LensWork.Reading reading, boolean measuring) {
    }

    public record Foot(BlockPos center, Direction side, long until) {
        BlockPos flag() {
            return this.center.relative(this.side, 2).above();
        }

        boolean visible(ServerLevel level) {
            BlockPos at = this.flag();
            return level.getGameTime() < this.until && level.hasChunkAt(this.center) && level.hasChunkAt(at)
                    && level.getBlockState(this.center).is(Blocks.CHISELED_STONE_BRICKS)
                    && level.isEmptyBlock(at) && level.isEmptyBlock(at.above()) && stone(level.getBlockState(at.below()));
        }

        void show(ServerPlayer p) {
            BlockPos at = this.flag();
            p.level().sendParticles(p, ParticleTypes.END_ROD, false, false, at.getX() + .5, at.getY() + .12, at.getZ() + .5, 5, .13, .03, .13, .006);
        }
    }

    public record Gate(Direction side, String owner) {
        public static final Codec<Gate> CODEC = RecordCodecBuilder.create(i -> i.group(
                Direction.CODEC.fieldOf("side").forGetter(Gate::side),
                Codec.STRING.fieldOf("owner").forGetter(Gate::owner)).apply(i, Gate::new));
    }

    private static void setEntry(ServerLevel level, BlockPos center, Gate entry) {
        HashMap<String, Gate> updated = new HashMap<>(level.getData(CofireAttachments.BLADE_ENTRIES.get()));
        String key = Long.toString(center.asLong());
        if (entry == null) updated.remove(key);
        else updated.put(key, entry);
        level.setData(CofireAttachments.BLADE_ENTRIES.get(), Map.copyOf(updated));
    }

    public static Direction entry(ServerLevel level, BlockPos center) {
        Gate gate = level.getData(CofireAttachments.BLADE_ENTRIES.get()).get(Long.toString(center.asLong()));
        return gate == null ? Direction.WEST : gate.side;
    }

    private static Direction flagAt(Direction first, int step) {
        return switch (step) {
            case 2 -> first.getOpposite();
            case 3 -> first.getCounterClockWise();
            case 4 -> first.getClockWise();
            default -> first;
        };
    }

    private static Component side(Direction dir) {
        return Component.translatable("talisman.cofire.direction." + dir.getName());
    }

    // Only this assembly may raise a blade array. A generic plate must not bypass the component check.
    private static final ThreadLocal<Plan> RAISING = new ThreadLocal<>();

    // Keep deferred returns in the overworld so the owner can reconnect in any dimension.
    public static final MapCodec<Map<UUID, Integer>> RETURN_CODEC = Codec.unboundedMap(
            UUIDUtil.STRING_CODEC, Codec.intRange(1, Integer.MAX_VALUE)).fieldOf("pending");

    private static void defer(ServerLevel level, UUID owner) {
        ServerLevel world = level.getServer().overworld();
        HashMap<UUID, Integer> pending = new HashMap<>(world.getData(CofireAttachments.BLADE_RETURNS.get()));
        pending.merge(owner, 1, Integer::sum);
        world.setData(CofireAttachments.BLADE_RETURNS.get(), Map.copyOf(pending));
    }

    private static void deliver(ServerPlayer player) {
        ServerLevel world = player.level().getServer().overworld();
        Map<UUID, Integer> ledger = world.getExistingDataOrNull(CofireAttachments.BLADE_RETURNS.get());
        if (ledger == null || ledger.isEmpty()) return;
        UUID id = player.getUUID();
        int owed = ledger.getOrDefault(id, 0);
        if (owed == 0 || !player.isAlive() || player.isSpectator()) return;
        ItemStack disc = CofireItems.ARR_PLATE.get().getDefaultInstance();
        if (player.getInventory().getSlotWithRemainingSpace(disc) < 0 && player.getInventory().getFreeSlot() < 0)
            return;
        if (!player.getInventory().add(disc)) return;
        HashMap<UUID, Integer> next = new HashMap<>(ledger);
        if (owed == 1) next.remove(id);
        else next.put(id, owed - 1);
        world.setData(CofireAttachments.BLADE_RETURNS.get(), Map.copyOf(next));
        tell(player, "returned", owed - 1);
    }

    public static void forget(PlayerEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            p.removeData(CofireAttachments.BLADE_FOOT.get());
            p.removeData(CofireAttachments.BLADE_PLAN.get());
            LensWork.clearEyeMark(p);
        }
    }

    public static void onPlayerTickPost(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 10 != 0) return;
        if (player.tickCount % 20 == 0) deliver(player);
        if (player.hasData(CofireAttachments.BLADE_FOOT.get()))
            player.getData(CofireAttachments.BLADE_FOOT.get()).ifPresent(foot -> {
                if (!player.isAlive() || !foot.visible(player.level()))
                    player.removeData(CofireAttachments.BLADE_FOOT.get());
                else foot.show(player);
            });
    }

    public static void onFormationActivate(FormationEvent.Activate event) {
        if (!event.is(ID)) return;
        Plan plan = RAISING.get();
        if (plan == null || plan.level != event.getLevel() || !plan.center.equals(event.getController()))
            event.setCanceled(true);
    }

    public static void onFormationDeactivate(FormationEvent.Deactivate event) {
        FormationInstance instance = event.getInstance();
        if (!event.is(ID)) return;
        setEntry(event.getLevel(), event.getController(), null);
        if (event.ageTicks() >= 120) return;
        ServerPlayer owner = instance.owner().map(event.getLevel().getServer().getPlayerList()::getPlayer).orElse(null);
        if (owner != null && owner.isAlive() && !owner.isRemoved()) {
            ItemStack plate = CofireItems.ARR_PLATE.get().getDefaultInstance();
            owner.getInventory().placeItemBackInInventory(plate, false);
            tell(owner, "broken");
        } else if (event.getLevel().hasChunkAt(event.getController())) {
            Block.popResource(event.getLevel(), event.getController().above(),
                    CofireItems.ARR_PLATE.get().getDefaultInstance());
        } else instance.owner().ifPresent(id -> defer(event.getLevel(), id));
    }

    private static void tell(ServerPlayer p, String key, Object... args) {
        p.sendSystemMessage(Component.translatable("cofire.blade." + key, args));
    }

    private static boolean stone(BlockState state) {
        return state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.STONE_BRICKS) || state.is(Blocks.SMOOTH_STONE);
    }

    private static void markFoot(ServerPlayer p, BlockPos center) {
        ServerLevel level = p.level();
        if (FormationProtection.prevented(level, FormationProtection.Action.ITEM_USE, center, p.getUUID())) return;
        Foot old = p.getData(CofireAttachments.BLADE_FOOT.get()).orElse(null);
        if (old != null && old.center.equals(center) && old.visible(level)) {
            old.show(p);
            tell(p, "marked", side(old.side), old.flag().toShortString());
            return;
        }
        for (Direction direction : List.of(Direction.WEST, Direction.EAST, Direction.SOUTH, Direction.NORTH)) {
            Foot foot = new Foot(center.immutable(), direction, level.getGameTime() + 1200);
            BlockPos at = foot.flag();
            if (!level.getWorldBorder().isWithinBounds(at) || !foot.visible(level)
                    || !WorldAccess.allows(level, p, at, FormationProtection.Action.INTERACT)) continue;
            p.setData(CofireAttachments.BLADE_FOOT.get(), Optional.of(foot));
            p.getMainHandItem().consume(1, p);
            foot.show(p);
            tell(p, "marked", side(direction), at.toShortString());
            return;
        }
        tell(p, "no_foot");
    }

    private static boolean site(ServerLevel level, BlockPos center, UUID actor) {
        for (int x = -2; x <= 2; x++)
            for (int z = -2; z <= 2; z++) {
                BlockPos floor = center.offset(x, 0, z);
                if (!level.hasChunkAt(floor) || !level.getWorldBorder().isWithinBounds(floor)) return false;
                BlockState state = level.getBlockState(floor);
                if (x == 0 && z == 0) {
                    if (!state.is(Blocks.CHISELED_STONE_BRICKS)) return false;
                } else if (!stone(state)) return false;
                BlockPos above = floor.above();
                boolean flag = x * x + z * z == 4;
                if (flag ? !level.getBlockState(above).is(Blocks.WHITE_BANNER) : !level.isEmptyBlock(above))
                    return false;
                if (!level.isEmptyBlock(above.above())) return false;
                if ((flag || x == 0 && z == 0) && FormationProtection.prevented(level, FormationProtection.Action.INTERACT,
                        flag ? above : floor, actor)) return false;
            }
        return true;
    }

    private static boolean qualified(ServerPlayer p) {
        Holder.Reference<RealmStage> rank = p.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE).get(Identifier.parse("cofire:jindan")).orElseThrow();
        return RealmAccess.atLeast(p, rank);
    }

    public static void beginMeasurement(ServerPlayer p) {
        Plan plan = p.getData(CofireAttachments.BLADE_PLAN.get()).filter(v -> v.level == p.level() && v.step >= 5 && p.level().getGameTime() < v.until).orElse(null);
        if (plan == null) return;
        long until = plan.step == 6 ? p.level().getGameTime() + 1200 : plan.until;
        p.setData(CofireAttachments.BLADE_PLAN.get(), Optional.of(new Plan(plan.level, plan.center, 5, until, plan.entry, null, true)));
        tell(p, "pending");
    }

    public static void bind(ServerPlayer p, LensWork.Reading pair) {
        Plan plan = p.getData(CofireAttachments.BLADE_PLAN.get()).filter(v -> v.level == p.level() && v.step == 5 && v.measuring && p.level().getGameTime() < v.until).orElse(null);
        if (plan == null) return;
        if (plan.center.distSqr(pair.first()) > 32 * 32 || plan.center.distSqr(pair.second()) > 32 * 32) {
            tell(p, "far");
            return;
        }
        p.setData(CofireAttachments.BLADE_PLAN.get(), Optional.of(new Plan(plan.level, plan.center, 5, plan.until, plan.entry, pair, false)));
        tell(p, "locked", pair.first().toShortString(), pair.second().toShortString());
    }

    public static void tap(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !event.getEntity().isShiftKeyDown()) return;
        BlockPos at = event.getPos();
        ItemStack stack = event.getItemStack();
        boolean marker = stack.is(CofireItems.ROUGH_4.get());
        boolean base = stack.is(CofireItems.ARR_BASE.get());
        boolean flag = stack.is(CofireItems.ARR_FLAG.get());
        BlockState state = event.getLevel().getBlockState(at);
        if (flag ? !state.is(Blocks.WHITE_BANNER) : !state.is(Blocks.CHISELED_STONE_BRICKS)) return;
        if (!marker && !base && !flag && !stack.isEmpty() && !stack.is(CofireItems.ARR_PLATE.get())
                && !stack.is(CofireItems.ARR_EYE.get()) && !stack.is(CofireItems.CELL.get())) return;
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        ServerLevel level = p.level();
        Plan plan = p.getData(CofireAttachments.BLADE_PLAN.get()).filter(v -> v.level == level && level.getGameTime() < v.until).orElse(null);
        Optional<FormationInstance> active = level.getData(MxtAttachments.FORMATION_WORLD).get(at).filter(v -> v.formation().equals(ID));
        if (!marker && !base && active.isEmpty() && plan == null) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!p.isAlive() || p.isSpectator() || !p.mayBuild() || !level.mayInteract(p, at)
                || p.getEyePosition().distanceToSqr(at.getCenter()) > 25) return;
        if (active.isPresent()) {
            if (stack.isEmpty() && FormationRelations.canDismantle(active.get(), p))
                FormationWorldService.deactivate(level, at);
            else tell(p, "busy");
            return;
        }
        if (stack.isEmpty() && plan != null && at.equals(plan.center)) {
            p.removeData(CofireAttachments.BLADE_PLAN.get());
            LensWork.clearEyeMark(p);
            tell(p, "cancel");
            return;
        }
        if (!p.gameMode.getGameModeForPlayer().isSurvival()) {
            tell(p, "survival");
            return;
        }
        if (marker) {
            markFoot(p, at);
            return;
        }
        if (!qualified(p)) {
            tell(p, "realm");
            return;
        }
        if (base) {
            if (!site(level, at, p.getUUID())) {
                tell(p, "site");
                return;
            }
            p.setData(CofireAttachments.BLADE_PLAN.get(), Optional.of(new Plan(level, at.immutable(), 0, level.getGameTime() + 1200, Direction.WEST, null, false)));
            tell(p, "plate");
            return;
        }
        BlockPos center = plan.center;
        int step = plan.step;
        Direction first = plan.entry;
        if (!site(level, center, p.getUUID())) {
            tell(p, "site");
            return;
        }
        if (plan.measuring && at.equals(center)) {
            tell(p, "pending");
            return;
        }
        if (step >= 5 && at.equals(center) && plan.reading != null && !plan.reading.matches(p)) {
            p.setData(CofireAttachments.BLADE_PLAN.get(), Optional.of(new Plan(level, center, 5, step == 6 ? level.getGameTime() + 1200 : plan.until, first, plan.reading, false)));
            tell(p, "changed");
            return;
        }
        if (step == 0 && at.equals(center) && stack.is(CofireItems.ARR_PLATE.get())) tell(p, "choose");
        else if (step >= 1 && step <= 4 && flag) {
            if (step == 1) {
                BlockPos delta = at.subtract(center.above());
                if (delta.getY() != 0 || delta.getX() * delta.getX() + delta.getZ() * delta.getZ() != 4) {
                    tell(p, "choose");
                    return;
                }
                first = delta.getX() == 0 ? (delta.getZ() < 0 ? Direction.NORTH : Direction.SOUTH)
                        : (delta.getX() < 0 ? Direction.WEST : Direction.EAST);
            }
            Direction needed = flagAt(first, step);
            if (!at.equals(center.relative(needed, 2).above())) {
                tell(p, "next", side(first), side(needed));
                return;
            }
            if (step == 4) {
                LensWork.clearEyeMark(p);
                tell(p, "eye");
            } else tell(p, "next", side(first), side(flagAt(first, step + 1)));
        } else if (step == 5 && at.equals(center) && stack.is(CofireItems.ARR_EYE.get())) {
            Formation definition = level.registryAccess().lookupOrThrow(MxtResourceKeys.FORMATION).getValue(ID);
            if (definition == null) {
                tell(p, "site");
                return;
            }
            double radius = MiscUtil.positive(definition.radius().evaluate(FormulaContext.of(p)));
            int count = targets(level, center, FormationOwners.of(p.getUUID()), radius, p.getScoreboardName()).size();
            tell(p, "preview", side(first), BigDecimal.valueOf(radius).stripTrailingZeros().toPlainString(), count);
        } else if (step == 6 && at.equals(center) && stack.is(CofireItems.CELL.get())) {
            activate(p, plan);
            return;
        } else {
            tell(p, "order");
            return;
        }
        level.sendParticles(ParticleTypes.END_ROD, at.getX() + .5, at.getY() + 1.1, at.getZ() + .5, 10, .1, .2, .1, .03);
        p.setData(CofireAttachments.BLADE_PLAN.get(), Optional.of(new Plan(level, center, step + 1, level.getGameTime() + (step == 5 ? 100 : 1200), first, plan.reading, false)));
    }

    private static void activate(ServerPlayer p, Plan plan) {
        ServerLevel level = p.level();
        Map<Item, Integer> needed = Map.of(CofireItems.ARR_BASE.get(), 1, CofireItems.ARR_PLATE.get(), 1, CofireItems.ARR_FLAG.get(), 4,
                CofireItems.ARR_EYE.get(), 1, CofireItems.CELL.get(), 1);
        ArrayList<ItemStack> payment = new ArrayList<>();
        for (Map.Entry<Item, Integer> entry : needed.entrySet()) {
            int left = entry.getValue();
            for (int i = 0; i < 36 && left > 0; i++) {
                ItemStack held = p.getInventory().getItem(i);
                if (!held.is(entry.getKey())) continue;
                int amount = Math.min(left, held.getCount());
                if (!p.hasInfiniteMaterials()) payment.add(held.copyWithCount(amount));
                left -= amount;
            }
            if (left > 0) {
                tell(p, "missing", entry.getKey().getDefaultInstance().getHoverName(), left);
                return;
            }
        }
        Formation definition = level.registryAccess().lookupOrThrow(MxtResourceKeys.FORMATION).getValue(ID);
        if (definition == null) {
            tell(p, "site");
            return;
        }
        RAISING.set(plan);
        try {
            Result<FormationInstance> result = FormationWorldService.activateWithMaterials(level, plan.center, ID, definition,
                    p.getData(SaturnAttachments.RESOURCE_HOLDER), FormulaContext.of(p), p.getUUID(), p.getInventory(), payment);
            if (result.getData().isEmpty()) {
                tell(p, "busy");
                return;
            }
            p.removeData(CofireAttachments.BLADE_PLAN.get());
            setEntry(level, plan.center, new Gate(plan.entry, p.getScoreboardName()));
            tell(p, "warning", side(plan.entry));
        } finally {
            RAISING.remove();
        }
    }

    public static List<Mob> activeTargets(ServerLevel level, BlockPos center) {
        FormationInstance instance = level.getData(MxtAttachments.FORMATION_WORLD).get(center).orElse(null);
        if (instance == null || !instance.formation().equals(ID)) return List.of();
        Gate gate = level.getData(CofireAttachments.BLADE_ENTRIES.get()).get(Long.toString(center.asLong()));
        String owner = instance.owner().map(level.getServer().getPlayerList()::getPlayer)
                .map(ServerPlayer::getScoreboardName).orElse(gate == null ? null : gate.owner);
        return targets(level, center, instance.owners(), instance.radius(), owner);
    }

    private static List<Mob> targets(ServerLevel level, BlockPos center, FormationOwners owners, double radius, String owner) {
        PlayerTeam team = owner == null ? null : level.getScoreboard().getPlayersTeam(owner);
        if (owners.ids().isEmpty()) return List.of();
        Vec3 origin = center.above().getCenter();
        return level.getEntitiesOfClass(Mob.class, new AABB(origin, origin).inflate(radius), mob ->
                mob instanceof Enemy && mob.isAlive() && mob.distanceToSqr(origin) <= radius * radius
                        && (team == null || !team.isAlliedTo(mob.getTeam()))
                        && owners.identify(level, mob) == TriState.FALSE
                        && !FormationProtection.prevented(level, FormationProtection.Action.ATTACK_ENTITY, mob.blockPosition(), owners.ids().getFirst()));
    }

    public static void pulse(FormationEvent.Pulse event) {
        ServerLevel level = event.getLevel();
        BlockPos center = event.getController();
        FormationInstance instance = event.getInstance();
        long age = event.ageTicks();
        UUID owner = instance.owner().orElse(null);
        if (owner == null || age > 120 || !site(level, center, owner)) {
            FormationWorldService.deactivate(level, center);
            return;
        }
        if (FormationRest.sleeping(level, center)) {
            if (age >= 120) FormationWorldService.deactivate(level, center);
            return;
        }
        if (event.due(ID, 5)) {
            Direction gate = entry(level, center);
            double offset = 2.0 * (1 - ((age - 1) % 40 + 1) / 40.0);
            level.sendParticles(ParticleTypes.END_ROD, center.getX() + .5 + gate.getStepX() * offset,
                    center.getY() + 1.55, center.getZ() + .5 + gate.getStepZ() * offset, 4, .08, .08, .08, .01);
            for (int i = 0; i < 24; i++) {
                double angle = i * Math.PI / 12;
                level.sendParticles(ParticleTypes.CRIT, center.getX() + .5 + Math.cos(angle) * instance.radius(),
                        center.getY() + 1.15, center.getZ() + .5 + Math.sin(angle) * instance.radius(), 1, .03, .04, .03, 0);
            }
        }
        if (!event.due(ID, 40)) return;
        for (Mob mob : activeTargets(level, center)) {
            mob.hurtServer(level, level.damageSources().magic(), 3);
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, mob.getX(), mob.getY() + .8, mob.getZ(), 1, 0, 0, 0, 0);
        }
        level.playSound(null, center, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.BLOCKS, 1, .8F);
        if (age == 120) FormationWorldService.deactivate(level, center);
    }
}
