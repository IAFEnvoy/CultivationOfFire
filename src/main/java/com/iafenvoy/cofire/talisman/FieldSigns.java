package com.iafenvoy.cofire.talisman;

import com.iafenvoy.cofire.crafting.MovementTools;
import com.iafenvoy.cofire.item.PeakChime;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.mxt.data.talisman.TalismanType;
import com.iafenvoy.mxt.data.talisman.TalismanUse;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.arrow.SpectralArrow;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.*;
import java.util.function.Predicate;

public final class FieldSigns {
    // Temporary field marks use their original level and stop if the anchor chunk unloads.
    private record Mark(ServerLevel level, BlockPos at, long until, double range) {
    }

    private static final Map<UUID, Mark> TRIPS = new HashMap<>();
    private static final Map<UUID, Mark> SMOKE = new HashMap<>();
    private static final Map<UUID, Mark> SHORE = new HashMap<>();
    private static final Map<UUID, Mark> LAMPS = new HashMap<>();

    private record SealMark(UUID caster, ServerLevel level, BlockPos at) {
    }

    private static final Map<ChestBlockEntity, SealMark> SEALS = new IdentityHashMap<>();

    private record Pinned(Pin effect, long until) {
    }

    private static final Map<LivingEntity, Pinned> PINS = new WeakHashMap<>();
    private static final Identifier PIN = Identifier.parse("cofire:sg_pin");
    private static final DustParticleOptions RED = new DustParticleOptions(0xbe291e, 1.45F);
    private static final DustParticleOptions GREEN = new DustParticleOptions(0x66e5b3, .62F);

    public FieldSigns() {
    }

    public static void onServerStopped(ServerStoppedEvent e) {
        Ward.active.clear();
        Veil.screens.clear();
        Veil.shots.clear();
        TRIPS.clear();
        SMOKE.clear();
        SHORE.clear();
        LAMPS.clear();
        SEALS.clear();
        PINS.clear();
    }

    private static ServerPlayer actor(TalismanUse use) {
        if (use.user() instanceof ServerPlayer player && player.isAlive() && !player.isSpectator()) return player;
        return null;
    }

    private static void message(ServerPlayer player, String key, Object... args) {
        player.sendSystemMessage(Component.translatable("talisman.cofire." + key, args), true);
    }

    // MXT posts its own action bar notification immediately after applying a talisman.
    private static void report(ServerPlayer player, String key, Object... args) {
        player.sendSystemMessage(Component.translatable("talisman.cofire." + key, args), false);
    }

    private static boolean loaded(ServerLevel level, BlockPos pos) {
        return level.isInWorldBounds(pos) && level.isLoaded(pos);
    }

    public static boolean loaded(ServerLevel level, AABB area) {
        BlockPos min = BlockPos.containing(area.minX, area.minY, area.minZ);
        BlockPos max = BlockPos.containing(area.maxX, area.maxY, area.maxZ);
        return loaded(level, min) && loaded(level, max)
                && loaded(level, new BlockPos(min.getX(), min.getY(), max.getZ()))
                && loaded(level, new BlockPos(max.getX(), min.getY(), min.getZ()));
    }

    private static String axis(double delta, String negative, String positive) {
        return delta < -.75 ? negative : delta > .75 ? positive : "";
    }

    private static Component direction(Vec3 from, Vec3 to) {
        Vec3 delta = to.subtract(from);
        MutableComponent text = Component.empty();
        for (String axis : List.of(axis(delta.z, "north", "south"), axis(delta.x, "west", "east"),
                axis(delta.y, "down", "up"))) {
            if (!axis.isEmpty()) text.append(Component.translatable("talisman.cofire.direction." + axis));
        }
        if (text.getSiblings().isEmpty()) text.append(Component.translatable("talisman.cofire.direction.here"));
        return text;
    }

    private static Vec3 landingPoint(ServerPlayer player, LivingEntity subject, Vec3 forward, double range) {
        return landingPoint(player, subject, forward, range, at -> true);
    }

    public static Vec3 landingPoint(ServerPlayer player, LivingEntity subject, Vec3 forward, double range,
                                    Predicate<BlockPos> permitted) {
        ServerLevel level = player.level();
        Vec3 start = subject.position();
        AABB box = subject.getBoundingBox();
        int steps = (int) Math.ceil(range * 8);
        Vec3 best = start;
        for (int i = 1; i <= steps; i++) {
            Vec3 move = forward.scale(Math.min(range, i / 8.0));
            AABB moved = box.move(move);
            if (!loaded(level, moved) || !level.getWorldBorder().isWithinBounds(moved)
                    || !level.mayInteract(player, BlockPos.containing(start.add(move)))
                    || !level.noCollision(subject, moved)) break;
            boolean blocked = false;
            for (BlockPos at : BlockPos.betweenClosed(BlockPos.containing(moved.minX, moved.minY, moved.minZ),
                    BlockPos.containing(moved.maxX, moved.maxY - .0001, moved.maxZ))) {
                if (!permitted.test(at) || level.getBlockState(at).is(BlockTags.DOORS)) {
                    blocked = true;
                    break;
                }
            }
            if (blocked) break;
            best = start.add(move);
        }
        return best;
    }

    public record Skip(double range) implements TalismanType {
        public static final MapCodec<Skip> CODEC = Codec.doubleRange(.5, 16).fieldOf("range").xmap(Skip::new, Skip::range);

        @Override
        public MapCodec<Skip> codec() {
            return CODEC;
        }

        Vec3 landing(ServerPlayer player) {
            Vec3 start = player.position();
            if (!player.onGround() || player.isPassenger() || player.isFallFlying()) return start;
            return landingPoint(player, player, Vec3.directionFromRotation(0, player.getYRot()), this.range);
        }

        @Override
        public Plan plan(TalismanUse use) {
            ServerPlayer player = actor(use);
            if (player == null) return Plan.impossible();
            if (this.landing(player).distanceToSqr(player.position()) < .0625) {
                report(player, "skip.blocked");
                return Plan.impossible();
            }
            return Plan.of(List.of(player));
        }

        @Override
        public void apply(TalismanUse use, Plan plan) {
            if (!plan.runnable() || !(use.user() instanceof ServerPlayer player)) return;
            Vec3 end = this.landing(player);
            if (end.distanceToSqr(player.position()) < .0625) return;
            ServerLevel level = player.level();
            level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + .2, player.getZ(), 12, .28, .15, .28, .01);
            player.teleportTo(end.x, end.y, end.z);
            level.sendParticles(ParticleTypes.CLOUD, end.x, end.y + .2, end.z, 12, .28, .15, .28, .01);
            level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, .4F, 1.4F);
        }
    }

    public record Pocket(int range) implements TalismanType {
        public static final MapCodec<Pocket> CODEC = Codec.intRange(1, 12).fieldOf("range").xmap(Pocket::new, Pocket::range);

        @Override
        public MapCodec<Pocket> codec() {
            return CODEC;
        }

        @Override
        public Plan plan(TalismanUse use) {
            ServerPlayer player = actor(use);
            if (player == null) return Plan.impossible();
            if (!player.isEyeInFluid(FluidTags.WATER)) {
                report(player, "pocket.water");
                return Plan.impossible();
            }
            return Plan.of(List.of(player));
        }

        Optional<BlockPos> find(ServerPlayer player) {
            ServerLevel level = player.level();
            Vec3 eye = player.getEyePosition();
            Vec3 aim = player.getLookAngle();
            BlockPos base = BlockPos.containing(eye);
            double best = this.range * this.range + .0001;
            BlockPos result = null;
            for (BlockPos candidate : BlockPos.betweenClosed(base.offset(-this.range, -this.range, -this.range), base.offset(this.range, this.range, this.range))) {
                Vec3 center = Vec3.atCenterOf(candidate);
                Vec3 offset = center.subtract(eye);
                double distance = offset.lengthSqr();
                if (distance >= best || aim.dot(offset) < .5 * Math.sqrt(distance)
                        || !loaded(level, candidate) || !loaded(level, candidate.below())
                        || !level.getBlockState(candidate).isAir()
                        || !level.getFluidState(candidate.below()).is(FluidTags.WATER)
                        || !loaded(level, new AABB(eye, center))) continue;
                BlockHitResult ray = level.clip(new ClipContext(eye, center, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
                if (ray.getType() != HitResult.Type.MISS) continue;
                best = distance;
                result = candidate.immutable();
            }
            return Optional.ofNullable(result);
        }

        @Override
        public void apply(TalismanUse use, Plan plan) {
            if (!plan.runnable() || !(use.user() instanceof ServerPlayer player)) return;
            Optional<BlockPos> result = this.find(player);
            if (result.isEmpty()) {
                report(player, "pocket.none", this.range);
                player.level().sendParticles(player, ParticleTypes.SMOKE, false, false,
                        player.getX(), player.getEyeY(), player.getZ(), 6, .1, .1, .1, .01);
                return;
            }
            Vec3 at = Vec3.atCenterOf(result.get());
            report(player, "pocket.found", direction(player.getEyePosition(), at));
            player.level().sendParticles(player, ParticleTypes.BUBBLE_POP, false, false, at.x, at.y, at.z, 10, .18, .08, .18, .025);
        }
    }

    public static BlockHitResult aimBlock(ServerPlayer player, double range) {
        Vec3 from = player.getEyePosition();
        Vec3 to = from.add(player.getLookAngle().scale(range));
        if (!loaded(player.level(), new AABB(from, to))) return null;
        BlockHitResult hit = player.level().clip(new ClipContext(from, to, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.BLOCK && player.level().mayInteract(player, hit.getBlockPos()) ? hit : null;
    }

    public record WallEcho(int depth, double range, boolean kiln) implements TalismanType {
        public static final MapCodec<WallEcho> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.intRange(1, 12).fieldOf("depth").forGetter(WallEcho::depth),
                Codec.doubleRange(1, 16).fieldOf("range").forGetter(WallEcho::range),
                Codec.BOOL.optionalFieldOf("kiln", false).forGetter(WallEcho::kiln)
        ).apply(i, WallEcho::new));

        @Override
        public MapCodec<WallEcho> codec() {
            return CODEC;
        }

        // A depth of zero means solid all the way. A negative value means the probe is invalid.
        int depthAt(ServerLevel level, BlockPos wall, Direction face) {
            if (!loaded(level, wall) || !level.getBlockState(wall).isFaceSturdy(level, wall, face)) return -1;
            if (this.kiln && (face != Direction.UP || !level.getBlockState(wall).is(Blocks.BRICKS))) return -1;
            for (int n = 1; n <= this.depth; n++) {
                BlockPos pos = wall.relative(face.getOpposite(), n);
                if (!loaded(level, pos)) return -1;
                if (this.kiln && !level.getFluidState(pos).isEmpty()) return 0;
                if (level.getBlockState(pos).isAir()) return n;
            }
            return 0;
        }

        @Override
        public Plan plan(TalismanUse use) {
            ServerPlayer player = actor(use);
            if (player == null) return Plan.impossible();
            BlockHitResult hit = aimBlock(player, this.range);
            if (hit == null || this.kiln && (!player.onGround() || !hit.getBlockPos().equals(player.blockPosition().below()))
                    || this.depthAt(player.level(), hit.getBlockPos(), hit.getDirection()) < 0) {
                report(player, this.kiln ? "kiln.invalid" : "echo.invalid");
                return Plan.impossible();
            }
            return Plan.of(List.of(player));
        }

        @Override
        public void apply(TalismanUse use, Plan plan) {
            if (!plan.runnable() || !(use.user() instanceof ServerPlayer player)) return;
            BlockHitResult hit = aimBlock(player, this.range);
            if (hit == null) return;
            int result = this.depthAt(player.level(), hit.getBlockPos(), hit.getDirection());
            if (result < 0) return;
            if (this.kiln) report(player, result > 0 ? "kiln.open" : "kiln.closed", result);
            else report(player, result > 0 ? "echo.open" : "echo.solid", this.depth);
            player.level().playSound(null, hit.getBlockPos(), SoundEvents.STONE_HIT, SoundSource.BLOCKS, .75F, result > 0 ? .65F : 1.25F);
        }
    }

    public enum Veil implements TalismanType {
        INSTANCE;
        public static final MapCodec<Veil> CODEC = MapCodec.unit(INSTANCE);

        @Override
        public MapCodec<Veil> codec() {
            return CODEC;
        }

        private record Screen(ServerLevel level, Vec3 center, Vec3 normal, long until) {
            boolean crossed(Vec3 from, Vec3 to) {
                double a = from.subtract(this.center).dot(this.normal), b = to.subtract(this.center).dot(this.normal);
                if (a == b || a * b > 0) return false;
                Vec3 offset = from.lerp(to, a / (a - b)).subtract(this.center);
                return Math.abs(offset.y) <= 1 && offset.horizontalDistanceSqr() <= 2.25;
            }
        }

        private static final Map<UUID, Screen> screens = new HashMap<>();
        private static final Map<AbstractArrow, Shot> shots = new WeakHashMap<>();

        private static final class Shot {
            final Vec3 launch;
            Vec3 previous;
            boolean passed;

            Shot(Vec3 launch) {
                this.launch = this.previous = launch;
            }
        }

        @Override
        public Plan plan(TalismanUse use) {
            ServerPlayer p = actor(use);
            if (p == null) return Plan.impossible();
            Screen old = screens.get(p.getUUID());
            if (old != null && old.until > old.level.getGameTime()) {
                report(p, "ward.busy");
                return Plan.impossible();
            }
            Vec3 end = p.getEyePosition().add(Vec3.directionFromRotation(0, p.getYRot()).scale(2));
            if (!loaded(p.level(), BlockPos.containing(end)) || p.level().clip(new ClipContext(p.getEyePosition(),
                    end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() != HitResult.Type.MISS)
                return Plan.impossible();
            return Plan.of(List.of(p));
        }

        @Override
        public void apply(TalismanUse use, Plan plan) {
            ServerPlayer p = actor(use);
            if (p == null) return;
            Vec3 normal = Vec3.directionFromRotation(0, p.getYRot());
            screens.put(p.getUUID(), new Screen(p.level(), p.position().add(normal.scale(2)).add(0, 1, 0),
                    normal, p.level().getGameTime() + 80));
        }

        private static boolean render(Screen screen) {
            Vec3 center = screen.center;
            ServerLevel level = screen.level;
            if (screen.until <= level.getGameTime() || !loaded(level, BlockPos.containing(center))) return true;
            if (level.getGameTime() % 4 == 0)
                for (int i = -3; i <= 3; i++) {
                    Vec3 point = center.add(screen.normal.z * i * .5, 0, -screen.normal.x * i * .5);
                    level.sendParticles(ParticleTypes.SMOKE, point.x, point.y, point.z, 3, .08, .5, .08, .006);
                }
            return false;
        }

        public static void launch(EntityJoinLevelEvent event) {
            if (event.getLevel() instanceof ServerLevel && !event.loadedFromDisk()
                    && (event.getEntity() instanceof Arrow || event.getEntity() instanceof SpectralArrow)) {
                AbstractArrow arrow = (AbstractArrow) event.getEntity();
                shots.put(arrow, new Shot(arrow.position()));
            }
        }

        // A fast arrow can cross the screen and hit before the post-tick callback.
        private static void trace(AbstractArrow arrow) {
            Shot shot = shots.get(arrow);
            if (shot == null || shot.passed) return;
            Vec3 end = arrow.position();
            for (Screen screen : screens.values())
                if (screen.level == arrow.level() && screen.until > screen.level.getGameTime()
                        && screen.crossed(shot.previous, end)) {
                    shot.passed = true;
                    break;
                }
            shot.previous = end;
        }

        public static void flight(EntityTickEvent.Post event) {
            if (event.getEntity() instanceof AbstractArrow arrow && arrow.level() instanceof ServerLevel) trace(arrow);
        }
    }

    public enum Ward implements TalismanType {
        STAKE(200), SAND(100), SHELL(120), SWALLOW(40), DISTANCE(160);

        private final int duration;

        Ward(int duration) {
            this.duration = duration;
        }

        public static final MapCodec<Ward> CODEC = Codec.STRING.comapFlatMap(name -> {
            for (Ward ward : values())
                if (ward.name().equalsIgnoreCase(name))
                    return DataResult.success(ward);
            return DataResult.error(() -> "Unknown ward " + name);
        }, ward -> ward.name().toLowerCase(Locale.ROOT)).fieldOf("ward");

        @Override
        public MapCodec<Ward> codec() {
            return CODEC;
        }

        private record Charge(Ward ward, ServerLevel level, long until) {
        }

        private static final Map<ServerPlayer, Charge> active = new WeakHashMap<>();

        private static Ward current(ServerPlayer p) {
            Charge c = active.get(p);
            if (c == null) return null;
            if (p.level() == c.level && p.isAlive() && p.level().getGameTime() < c.until) return c.ward;
            active.remove(p);
            return null;
        }

        @Override
        public Plan plan(TalismanUse use) {
            ServerPlayer p = actor(use);
            if (p == null) return Plan.impossible();
            if (current(p) != null) {
                report(p, "ward.busy");
                return Plan.impossible();
            }
            return Plan.of(List.of(p));
        }

        @Override
        public void apply(TalismanUse use, Plan plan) {
            ServerPlayer p = actor(use);
            if (p == null || current(p) != null) return;
            active.put(p, new Charge(this, p.level(), p.level().getGameTime() + this.duration));
            report(p, "ward." + this.name().toLowerCase(Locale.ROOT));
        }

        public static void knock(LivingKnockBackEvent event) {
            if (!(event.getEntity() instanceof ServerPlayer p) || event.getStrength() <= 0) return;
            Ward ward = current(p);
            if (ward == SAND) {
                if (!p.onGround() || !p.level().getBlockState(p.getOnPos()).is(BlockTags.SAND)) return;
                // Two blocks of horizontal travel on ordinary sand under vanilla ground drag.
                double remaining = event.getStrength() - 2 * (1 - .91 * .6);
                if (remaining > 0) event.setStrength((float) remaining);
                else event.setCanceled(true);
            } else if (ward == STAKE) event.setCanceled(true);
            else return;
            active.remove(p);
        }

        private static boolean front(ServerPlayer p, Vec3 direction) {
            return p.getLookAngle().multiply(1, 0, 1).dot(direction) > 0;
        }

        public static void damage(LivingDamageEvent.Pre event) {
            if (event.getNewDamage() <= 0) return;
            if (event.getSource().getDirectEntity() instanceof AbstractArrow arrow) {
                Veil.Shot shot = Veil.shots.get(arrow);
                if (shot == null) return;
                Veil.trace(arrow);
                if (shot.passed) event.setNewDamage(event.getNewDamage() * .7f);
                if (event.getEntity() instanceof ServerPlayer target && current(target) == DISTANCE
                        && shot.launch.distanceToSqr(arrow.position()) > 144) {
                    active.remove(target);
                    event.setNewDamage(event.getNewDamage() * .6f);
                }
                return;
            }
            if (!(event.getEntity() instanceof ServerPlayer p) || current(p) != SHELL
                    || !(event.getSource().getDirectEntity() instanceof LivingEntity attacker)
                    || attacker != event.getSource().getEntity() || attacker == p
                    || event.getSource().is(DamageTypeTags.IS_EXPLOSION)) return;
            active.remove(p);
            if (front(p, attacker.position().subtract(p.position()))) event.setNewDamage(event.getNewDamage() * .65f);
            else message(p, "ward.broken");
        }

        public static void deflect(ProjectileImpactEvent event) {
            if (!(event.getRayTraceResult() instanceof EntityHitResult hit)
                    || !(hit.getEntity() instanceof ServerPlayer p) || current(p) != SWALLOW
                    || !(event.getProjectile() instanceof Arrow arrow)
                    || !arrow.getPickupItemStackOrigin().is(Items.ARROW)
                    || !front(p, arrow.getDeltaMovement().scale(-1))) return;
            active.remove(p);
            event.setCanceled(true);
            arrow.discard();
            p.level().sendParticles(ParticleTypes.CRIT, hit.getLocation().x, hit.getLocation().y, hit.getLocation().z, 6, .2, .2, .2, .05);
        }
    }

    public record Smoke(int duration, double range) implements TalismanType {
        public static final MapCodec<Smoke> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.intRange(1, 1200).fieldOf("duration").forGetter(Smoke::duration),
                Codec.doubleRange(1, 128).fieldOf("range").forGetter(Smoke::range)
        ).apply(i, Smoke::new));

        @Override
        public MapCodec<Smoke> codec() {
            return CODEC;
        }

        @Override
        public Plan plan(TalismanUse use) {
            ServerPlayer player = actor(use);
            if (player == null) return Plan.impossible();
            if (SMOKE.size() >= 64 || SMOKE.containsKey(player.getUUID())) {
                report(player, "smoke.busy");
                return Plan.impossible();
            }
            return Plan.of(List.of(player));
        }

        @Override
        public void apply(TalismanUse use, Plan plan) {
            if (!plan.runnable() || !(use.user() instanceof ServerPlayer player)) return;
            BlockPos at = player.blockPosition().above().immutable();
            SMOKE.put(player.getUUID(), new Mark(player.level(), at, player.level().getGameTime() + this.duration, this.range));
        }
    }

    public record SandAlarm(int duration, double radius) implements TalismanType {
        public static final MapCodec<SandAlarm> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.intRange(1, 72000).fieldOf("duration").forGetter(SandAlarm::duration),
                Codec.doubleRange(.5, 8).fieldOf("radius").forGetter(SandAlarm::radius)
        ).apply(i, SandAlarm::new));

        @Override
        public MapCodec<SandAlarm> codec() {
            return CODEC;
        }

        private static boolean intact(ServerLevel level, BlockPos at) {
            return loaded(level, at) && level.getBlockState(at).isFaceSturdy(level, at, Direction.UP)
                    && level.isEmptyBlock(at.above());
        }

        private BlockPos locate(ServerPlayer player) {
            BlockHitResult hit = aimBlock(player, 6);
            if (hit == null || hit.getDirection() != Direction.UP) return null;
            BlockPos at = hit.getBlockPos();
            return intact(player.level(), at) && player.level().mayInteract(player, at) ? at : null;
        }

        @Override
        public Plan plan(TalismanUse use) {
            ServerPlayer player = actor(use);
            if (player == null) return Plan.impossible();
            if (TRIPS.containsKey(player.getUUID()) || this.locate(player) == null) {
                report(player, "trip.invalid");
                return Plan.impossible();
            }
            return Plan.of(List.of(player));
        }

        @Override
        public void apply(TalismanUse use, Plan plan) {
            ServerPlayer player = actor(use);
            if (player == null || !plan.runnable()) return;
            BlockPos at = this.locate(player);
            if (at != null && TRIPS.putIfAbsent(player.getUUID(), new Mark(player.level(), at.immutable(),
                    player.level().getGameTime() + this.duration, this.radius)) == null) report(player, "trip.set");
        }

        private static boolean check(UUID caster, Mark mark) {
            ServerLevel level = mark.level;
            if (level.getGameTime() >= mark.until || !intact(level, mark.at)) return true;
            Vec3 center = Vec3.atBottomCenterOf(mark.at.above());
            AABB area = new AABB(center, center).inflate(mark.range + .01, .51, mark.range + .01);
            if (level.getEntitiesOfClass(LivingEntity.class, area, e -> e.isAlive() && !e.isSpectator()
                    && e.onGround() && !e.getUUID().equals(caster) && Math.abs(e.getY() - center.y) <= .5
                    && e.position().subtract(center).horizontalDistanceSqr() <= mark.range * mark.range).isEmpty())
                return false;
            level.playSound(null, mark.at, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 1.5F, 1.35F);
            level.sendParticles(ParticleTypes.CRIT, center.x, center.y + .1, center.z, 12, .35, .12, .35, .1);
            ServerPlayer owner = level.getServer().getPlayerList().getPlayer(caster);
            if (owner != null && owner.level() == level) message(owner, "trip.ring", mark.at.toShortString());
            return true;
        }
    }

    public record Shore(int duration, double range) implements TalismanType {
        public static final MapCodec<Shore> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.intRange(1, 72000).fieldOf("duration").forGetter(Shore::duration),
                Codec.doubleRange(1, 12).fieldOf("range").forGetter(Shore::range)
        ).apply(i, Shore::new));

        @Override
        public MapCodec<Shore> codec() {
            return CODEC;
        }

        Optional<BlockPos> locate(ServerPlayer player) {
            BlockHitResult hit = aimBlock(player, this.range);
            if (hit == null || hit.getDirection() != Direction.UP) return Optional.empty();
            BlockPos at = hit.getBlockPos();
            return shoreIntact(player.level(), at) ? Optional.of(at) : Optional.empty();
        }

        @Override
        public Plan plan(TalismanUse use) {
            ServerPlayer player = actor(use);
            if (player == null) return Plan.impossible();
            if (this.locate(player).isEmpty()) {
                report(player, "shore.invalid");
                return Plan.impossible();
            }
            return Plan.of(List.of(player));
        }

        @Override
        public void apply(TalismanUse use, Plan plan) {
            if (!plan.runnable() || !(use.user() instanceof ServerPlayer player)) return;
            this.locate(player).ifPresent(at -> {
                SHORE.put(player.getUUID(), new Mark(player.level(), at.immutable(),
                        player.level().getGameTime() + this.duration, 0));
                report(player, "shore.set");
            });
        }
    }

    static BlockPos lastLight(ServerPlayer p) {
        Mark m = LAMPS.get(p.getUUID());
        return m != null && m.level == p.level() && m.until > p.level().getGameTime() ? m.at : null;
    }

    public record Lamp(int duration) implements TalismanType {
        public static final MapCodec<Lamp> CODEC = Codec.intRange(1, 1200).fieldOf("duration")
                .xmap(Lamp::new, Lamp::duration);

        @Override
        public MapCodec<Lamp> codec() {
            return CODEC;
        }

        @Override
        public Plan plan(TalismanUse use) {
            ServerPlayer player = actor(use);
            if (player == null) return Plan.impossible();
            if (LAMPS.containsKey(player.getUUID())) {
                report(player, "lamp.busy");
                return Plan.impossible();
            }
            return Plan.of(List.of(player));
        }

        @Override
        public void apply(TalismanUse use, Plan plan) {
            if (!plan.runnable() || !(use.user() instanceof ServerPlayer player)) return;
            BlockPos at = player.blockPosition();
            LAMPS.put(player.getUUID(), new Mark(player.level(), at, player.level().getGameTime() + this.duration, 0));
            report(player, "lamp.set");
            glow(player, at);
        }
    }

    public record Seal(double range) implements TalismanType {
        public static final MapCodec<Seal> CODEC = Codec.doubleRange(1, 12).fieldOf("range")
                .xmap(Seal::new, Seal::range);

        @Override
        public MapCodec<Seal> codec() {
            return CODEC;
        }

        private ChestBlockEntity chest(ServerPlayer player) {
            BlockHitResult hit = aimBlock(player, this.range);
            if (hit == null) return null;
            ServerLevel level = player.level();
            BlockPos at = hit.getBlockPos();
            BlockState state = level.getBlockState(at);
            if (!(state.is(Blocks.CHEST) || state.is(Blocks.TRAPPED_CHEST))
                    || state.getValue(ChestBlock.TYPE) != ChestType.SINGLE
                    || !(level.getBlockEntity(at) instanceof ChestBlockEntity chest)
                    || !chest.canOpen(player) || chest.getLootTable() != null
                    || ChestBlockEntity.getOpenCount(level, at) > 0) return null;
            return chest;
        }

        @Override
        public Plan plan(TalismanUse use) {
            ServerPlayer player = actor(use);
            if (player == null) return Plan.impossible();
            ChestBlockEntity chest = this.chest(player);
            if (chest == null || SEALS.size() >= 48 || SEALS.containsKey(chest)) {
                report(player, "seal.invalid");
                return Plan.impossible();
            }
            return Plan.of(List.of(player));
        }

        @Override
        public void apply(TalismanUse use, Plan plan) {
            if (!plan.runnable() || !(use.user() instanceof ServerPlayer player)) return;
            ChestBlockEntity chest = this.chest(player);
            if (chest == null || SEALS.size() >= 48 || SEALS.containsKey(chest)) return;
            SEALS.put(chest, new SealMark(player.getUUID(), player.level(), chest.getBlockPos().immutable()));
            report(player, "seal.set");
            glow(player, chest.getBlockPos().above());
        }
    }

    public static void breakSeal(PlayerContainerEvent.Open event) {
        if (!(event.getEntity() instanceof ServerPlayer opener) || opener.isSpectator()
                || !(event.getContainer() instanceof ChestMenu menu)
                || !(menu.getContainer() instanceof ChestBlockEntity chest)) return;
        SealMark mark = SEALS.remove(chest);
        if (mark == null) return;
        message(opener, "seal.opened");
        ServerPlayer caster = opener.level().getServer().getPlayerList().getPlayer(mark.caster());
        if (caster != null && caster != opener) message(caster, "seal.notice");
        opener.level().sendParticles(ParticleTypes.WAX_OFF, mark.at().getX() + .5, mark.at().getY() + .85,
                mark.at().getZ() + .5, 12, .25, .1, .25, .02);
    }

    private static void glow(ServerPlayer player, BlockPos at) {
        Vec3 point = Vec3.atBottomCenterOf(at);
        player.level().sendParticles(player, GREEN, false, false, point.x, point.y + .16, point.z,
                7, .27, .05, .27, .02);
    }

    private static boolean shoreIntact(ServerLevel level, BlockPos at) {
        if (!loaded(level, at) || !loaded(level, at.above()) || !level.getBlockState(at.above()).isAir()
                || !level.getFluidState(at).isEmpty() || !level.getBlockState(at).isFaceSturdy(level, at, Direction.UP))
            return false;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos near = at.relative(side);
            if (loaded(level, near) && level.getFluidState(near).is(FluidTags.WATER)) return true;
        }
        return false;
    }

    public static boolean hostile(ServerPlayer user, Entity target) {
        if (target.isSpectator() || !target.isAlive() || user.isAlliedTo(target)) return false;
        if (target instanceof ServerPlayer opponent)
            return !opponent.getAbilities().invulnerable && user.canHarmPlayer(opponent);
        return target instanceof Enemy;
    }

    public static LivingEntity aimedEnemy(ServerPlayer user, double range) {
        Vec3 start = user.getEyePosition();
        Vec3 end = start.add(user.getLookAngle().scale(range));
        if (!loaded(user.level(), new AABB(start, end))) return null;
        BlockHitResult solid = user.level().clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, user));
        if (solid.getType() == HitResult.Type.BLOCK) end = solid.getLocation();
        AABB box = user.getBoundingBox().expandTowards(end.subtract(start)).inflate(1);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(user, start, end, box,
                e -> e instanceof LivingEntity && e.isPickable() && !e.isSpectator() && e.isAlive(), start.distanceToSqr(end));
        if (hit == null || !hostile(user, hit.getEntity())) return null;
        return (LivingEntity) hit.getEntity();
    }

    public record Undertow(double range, double push) implements TalismanType {
        public static final MapCodec<Undertow> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.doubleRange(1, 12).fieldOf("range").forGetter(Undertow::range),
                Codec.doubleRange(.5, 4).fieldOf("push").forGetter(Undertow::push)
        ).apply(i, Undertow::new));

        @Override
        public MapCodec<Undertow> codec() {
            return CODEC;
        }

        private Vec3 destination(ServerPlayer caster, LivingEntity foe) {
            ServerLevel level = caster.level();
            if (foe == caster || foe.level() != level || !hostile(caster, foe) || foe.isPassenger()
                    || foe.isVehicle() || foe.distanceToSqr(caster) > this.range * this.range
                    || foe.isHolding(CofireItems.ROPE.get())
                    || !loaded(level, new AABB(caster.getEyePosition(), foe.getEyePosition()))
                    || !caster.hasLineOfSight(foe)) return null;
            FluidState water = level.getFluidState(foe.blockPosition());
            if (!water.is(FluidTags.WATER) || foe.getY() >= foe.getBlockY() + water.getHeight(level, foe.blockPosition()))
                return null;
            Vec3 away = foe.position().subtract(caster.position()).multiply(1, 0, 1).normalize();
            if (away.dot(Vec3.directionFromRotation(0, caster.getYRot())) < .7071067) return null;
            Vec3 end = landingPoint(caster, foe, away, this.push);
            return end.equals(foe.position()) ? null : end;
        }

        @Override
        public Plan plan(TalismanUse use) {
            ServerPlayer caster = actor(use);
            if (caster == null) return Plan.impossible();
            List<Entity> targets = new ArrayList<>();
            for (LivingEntity foe : caster.level().getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(this.range)))
                if (this.destination(caster, foe) != null) targets.add(foe);
            if (!targets.isEmpty()) return Plan.of(targets);
            report(caster, "undertow.miss");
            return Plan.impossible();
        }

        @Override
        public void apply(TalismanUse use, Plan plan) {
            ServerPlayer caster = actor(use);
            if (caster == null || !plan.runnable()) return;
            for (Entity target : plan.targets())
                if (target instanceof LivingEntity foe) {
                    Vec3 end = this.destination(caster, foe);
                    if (end == null) continue;
                    foe.teleportTo(end.x, end.y, end.z);
                    caster.level().sendParticles(ParticleTypes.SPLASH, end.x, end.y, end.z, 12, .35, .15, .35, .08);
                }
        }
    }

    public record Ember(double range, float dryDamage, float rainDamage) implements TalismanType {
        public static final MapCodec<Ember> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.doubleRange(1, 32).fieldOf("range").forGetter(Ember::range),
                Codec.floatRange(0, 64).fieldOf("dry_damage").forGetter(Ember::dryDamage),
                Codec.floatRange(0, 64).fieldOf("rain_damage").forGetter(Ember::rainDamage)
        ).apply(i, Ember::new));

        @Override
        public MapCodec<Ember> codec() {
            return CODEC;
        }

        @Override
        public Plan plan(TalismanUse use) {
            ServerPlayer player = actor(use);
            if (player == null) return Plan.impossible();
            LivingEntity target = aimedEnemy(player, this.range);
            if (target == null) {
                report(player, "ember.miss");
                return Plan.impossible();
            }
            return Plan.of(List.of(target));
        }

        @Override
        public void apply(TalismanUse use, Plan plan) {
            if (!plan.runnable() || plan.targets().size() != 1 || !(use.user() instanceof ServerPlayer player)
                    || !(plan.targets().getFirst() instanceof LivingEntity target)) return;
            ServerLevel level = player.level();
            float damage = level.isRainingAt(player.blockPosition()) ? this.rainDamage : this.dryDamage;
            target.hurtServer(level, level.damageSources().source(DamageTypes.IN_FIRE, player), damage);
            Vec3 from = player.getEyePosition();
            Vec3 to = target.getBoundingBox().getCenter();
            int steps = Math.max(1, (int) Math.ceil(from.distanceTo(to) * 2));
            for (int i = 1; i <= steps; i++) {
                Vec3 at = from.lerp(to, (double) i / steps);
                level.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 1, 0, 0, 0, 0);
            }
        }
    }

    public record Pin(double range, int duration, float reduction, boolean mud) implements TalismanType {
        public static final MapCodec<Pin> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.doubleRange(1, 24).fieldOf("range").forGetter(Pin::range),
                Codec.intRange(1, 400).fieldOf("duration").forGetter(Pin::duration),
                Codec.floatRange(0, 1).fieldOf("reduction").forGetter(Pin::reduction),
                Codec.BOOL.optionalFieldOf("mud", false).forGetter(Pin::mud)
        ).apply(i, Pin::new));

        @Override
        public MapCodec<Pin> codec() {
            return CODEC;
        }

        private boolean grounded(LivingEntity target) {
            return target.onGround() && !target.isPassenger() && !target.isInWater() && !target.isInLava()
                    && (this.mud ? target.level().getBlockState(target.getOnPos()).is(Blocks.MUD) && !MovementTools.mudProof(target)
                    : target.level().getBlockState(target.blockPosition().below())
                    .isFaceSturdy(target.level(), target.blockPosition().below(), Direction.UP));
        }

        @Override
        public Plan plan(TalismanUse use) {
            ServerPlayer player = actor(use);
            if (player == null) return Plan.impossible();
            LivingEntity target = aimedEnemy(player, this.range);
            if (target == null || !this.grounded(target) || !target.getAttributes().hasAttribute(Attributes.MOVEMENT_SPEED)
                    || PINS.containsKey(target)) {
                report(player, this.mud ? "mud.invalid" : "pin.invalid");
                return Plan.impossible();
            }
            return Plan.of(List.of(target));
        }

        @Override
        public void apply(TalismanUse use, Plan plan) {
            if (!plan.runnable() || plan.targets().size() != 1 || !(use.user() instanceof ServerPlayer player)
                    || !(plan.targets().getFirst() instanceof LivingEntity target)) return;
            AttributeInstance speed = target.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed == null || speed.getModifier(PIN) != null) return;
            speed.addTransientModifier(new AttributeModifier(PIN, -this.reduction, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            PINS.put(target, new Pinned(this, player.level().getGameTime() + this.duration));
            player.level().sendParticles(ParticleTypes.SMOKE, target.getX(), target.getY() + .12, target.getZ(), 14, .25, .04, .25, .02);
        }
    }

    public enum Chime implements TalismanType {
        INSTANCE;
        public static final MapCodec<Chime> CODEC = MapCodec.unit(INSTANCE);
        private static final String RESIST = "cofire:chime_until";

        @Override
        public MapCodec<Chime> codec() {
            return CODEC;
        }

        private LivingEntity charging(ServerPlayer player) {
            LivingEntity foe = aimedEnemy(player, 6);
            if (foe == null || !foe.isUsingItem() || foe.getPersistentData().getLongOr(RESIST, 0) > player.level().getGameTime())
                return null;
            return switch (foe.getUseItem().getUseAnimation()) {
                case BOW, CROSSBOW, TRIDENT -> foe;
                default -> null;
            };
        }

        @Override
        public Plan plan(TalismanUse use) {
            ServerPlayer player = actor(use);
            if (player == null) return Plan.impossible();
            LivingEntity target = this.charging(player);
            if (target != null) return Plan.of(List.of(target));
            report(player, "chime.miss");
            return Plan.impossible();
        }

        @Override
        public void apply(TalismanUse use, Plan plan) {
            ServerPlayer player = actor(use);
            if (player == null || !plan.runnable()) return;
            LivingEntity target = this.charging(player);
            if (target == null || !plan.targets().contains(target)) return;
            target.stopUsingItem();
            target.getPersistentData().putLong(RESIST, player.level().getGameTime() + 200);
            player.level().sendParticles(ParticleTypes.CRIT, target.getX(), target.getEyeY(), target.getZ(), 10, .3, .2, .3, .08);
        }
    }

    public enum Shed implements TalismanType {
        INSTANCE;
        public static final MapCodec<Shed> CODEC = MapCodec.unit(INSTANCE);
        private static final String DISARM = "cofire:shed_until";

        @Override
        public MapCodec<Shed> codec() {
            return CODEC;
        }

        @Override
        public Plan plan(TalismanUse use) {
            ServerPlayer player = actor(use);
            if (player == null) return Plan.impossible();
            if (bound(player))
                return Plan.of(List.of(player));
            report(player, "shed.miss");
            return Plan.impossible();
        }

        @Override
        public void apply(TalismanUse use, Plan plan) {
            ServerPlayer player = actor(use);
            if (player == null || !plan.runnable() || !plan.targets().contains(player)) return;
            if (!shedBinding(player)) return;
            player.getPersistentData().putLong(DISARM, player.level().getGameTime() + 60);
            report(player, "shed.rest");
        }

        private static boolean resting(Entity source) {
            return source instanceof ServerPlayer p && p.getPersistentData().getLongOr(DISARM, 0) > p.level().getGameTime();
        }

        public static void attack(AttackEntityEvent event) {
            if (resting(event.getEntity())) event.setCanceled(true);
        }

        public static void damage(LivingIncomingDamageEvent event) {
            if (resting(event.getSource().getEntity())) event.setCanceled(true);
        }
    }

    public static boolean bound(LivingEntity target) {
        Pinned pin = PINS.get(target);
        return PeakChime.bound(target) || pin != null && pin.until > target.level().getGameTime() && pin.effect.grounded(target);
    }

    public static boolean shedBinding(LivingEntity target) {
        return releasePin(target) || PeakChime.releaseBinding(target);
    }

    private static boolean releasePin(LivingEntity target) {
        if (PINS.remove(target) == null) return false;
        AttributeInstance speed = target.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.removeModifier(PIN);
        return true;
    }

    public static void unpin(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity target) || !(target.level() instanceof ServerLevel world))
            return;
        Pinned pin = PINS.get(target);
        if (pin != null && (world.getGameTime() >= pin.until || !target.isAlive() || !pin.effect.grounded(target))) {
            releasePin(target);
        }
    }

    public static void tick(ServerTickEvent.Post event) {
        Veil.screens.values().removeIf(Veil::render);
        TRIPS.entrySet().removeIf(e -> SandAlarm.check(e.getKey(), e.getValue()));
        SMOKE.values().removeIf(mark -> {
            ServerLevel level = mark.level;
            long now = level.getGameTime();
            if (now >= mark.until || !loaded(level, mark.at)) return true;
            if (now % 10 != 0) return false;
            Vec3 origin = Vec3.atBottomCenterOf(mark.at);
            for (ServerPlayer viewer : level.players()) {
                if (viewer.position().distanceToSqr(origin) > mark.range * mark.range) continue;
                level.sendParticles(viewer, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, false,
                        origin.x, origin.y, origin.z, 5, .22, .12, .22, .03);
                level.sendParticles(viewer, RED, true, false,
                        origin.x, origin.y + 1.7, origin.z, 14, .34, 1.1, .34, .02);
            }
            return false;
        });
        SEALS.entrySet().removeIf(entry -> {
            SealMark mark = entry.getValue();
            return !loaded(mark.level(), mark.at()) || mark.level().getBlockEntity(mark.at()) != entry.getKey()
                    || !mark.level().getBlockState(mark.at()).hasProperty(ChestBlock.TYPE)
                    || mark.level().getBlockState(mark.at()).getValue(ChestBlock.TYPE) != ChestType.SINGLE;
        });
        LAMPS.entrySet().removeIf(entry -> {
            Mark mark = entry.getValue();
            ServerLevel level = mark.level();
            ServerPlayer owner = event.getServer().getPlayerList().getPlayer(entry.getKey());
            long now = level.getGameTime();
            if (owner == null || owner.level() != level || !owner.isAlive() || now >= mark.until()
                    || !loaded(level, mark.at())) return true;
            if (now % 20 == 0) {
                Vec3 at = Vec3.atBottomCenterOf(mark.at());
                message(owner, "lamp.point", direction(owner.position(), at), Math.round(owner.position().distanceTo(at)));
                glow(owner, mark.at());
            }
            return false;
        });
        SHORE.entrySet().removeIf(entry -> {
            Mark mark = entry.getValue();
            ServerPlayer player = event.getServer().getPlayerList().getPlayer(entry.getKey());
            ServerLevel level = mark.level;
            long now = level.getGameTime();
            if (player == null || !player.isAlive() || level != player.level() || now >= mark.until || !shoreIntact(level, mark.at))
                return true;
            if (now % 20 == 0) {
                Vec3 at = Vec3.atBottomCenterOf(mark.at.above());
                message(player, "shore.point", direction(player.position(), at), Math.round(player.position().distanceTo(at)));
                level.sendParticles(player, GREEN, false, false, at.x, at.y + .16, at.z, 7, .27, .05, .27, .02);
            }
            return false;
        });
    }
}
