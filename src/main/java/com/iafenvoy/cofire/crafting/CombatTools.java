package com.iafenvoy.cofire.crafting;

import com.iafenvoy.cofire.talisman.FieldSigns;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import org.jspecify.annotations.NonNull;

import java.util.WeakHashMap;

public abstract class CombatTools extends CraftTools.Tool {
    private record Brace(ServerLevel level, ItemStack held, Vec3 start, Vec3 facing, long until) {
    }

    private record Flight(ServerLevel level, Vec3 origin, Vec3 point, Vec3 velocity, int age, boolean bow,
                          boolean returning) {
    }

    private static final WeakHashMap<ServerPlayer, Brace> braces = new WeakHashMap<>();
    private static final WeakHashMap<ServerPlayer, Flight> flights = new WeakHashMap<>();

    private CombatTools(Properties properties) {
        super(properties, 64);
    }

    public static final class Pike extends CombatTools {
        public Pike(Properties properties) {
            super(properties);
        }
    }

    public static final class SignalBow extends CombatTools {
        public SignalBow(Properties properties) {
            super(properties);
        }
    }

    private record Mark(ServerLevel world, ItemStack blade, Vec3 origin, long expires) {
        boolean valid(ServerPlayer p) {
            return p.isAlive() && !p.isSpectator() && this.world == p.level() && this.world.getGameTime() < this.expires
                    && p.getMainHandItem() == this.blade && !this.blade.isEmpty() && !p.isPassenger() && !p.isSleeping();
        }

        boolean reachable(ServerPlayer p) {
            Vec3 delta = this.origin.subtract(p.position());
            double distance = delta.length();
            if (distance < .01 || distance > 4 || p.isFallFlying() || p.getAbilities().flying || FieldSigns.bound(p))
                return false;
            Vec3 end = FieldSigns.landingPoint(p, p, delta.normalize(), distance,
                    at -> CraftTools.allowed(p, at, FormationProtection.Action.ITEM_USE));
            BlockPos floor = BlockPos.containing(this.origin).below();
            return end.distanceToSqr(this.origin) < 1.0E-10 && CraftTools.allowed(p, floor, FormationProtection.Action.ITEM_USE)
                    && this.world.getBlockState(floor).isFaceSturdy(this.world, floor, Direction.UP)
                    && !this.world.containsAnyLiquid(p.getBoundingBox().move(delta));
        }
    }

    private static final WeakHashMap<ServerPlayer, Mark> marks = new WeakHashMap<>();

    public static final class Tidebreaker extends CombatTools {
        public Tidebreaker(Properties properties) {
            super(properties);
        }
    }

    public static final class Swallow extends CombatTools {
        public Swallow(Properties properties) {
            super(properties);
        }
    }

    @Override
    public @NonNull InteractionResult use(@NonNull Level level, @NonNull Player user, @NonNull InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!(user instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        ItemStack held = p.getMainHandItem();
        CraftTools.Rule rule = this.ready(p, held, true);
        if (rule == null || !CraftTools.allowed(p, p.blockPosition(), FormationProtection.Action.ITEM_USE))
            return InteractionResult.FAIL;
        boolean bow = this instanceof SignalBow;
        if (bow && !ItemStack.isSameItemSameComponents(p.getOffhandItem(), Items.ARROW.getDefaultInstance()))
            return this.tell(p, "cofire.tool.signal_arrow");
        if (flights.containsKey(p) || braces.containsKey(p)) return InteractionResult.FAIL;
        if (this instanceof Tidebreaker) {
            Mark mark = marks.remove(p);
            if (mark == null || !mark.valid(p)) {
                if (p.isShiftKeyDown() || !p.onGround() || p.isPassenger() || p.isSleeping()
                        || !level.getBlockState(p.blockPosition().below()).isFaceSturdy(level, p.blockPosition().below(), Direction.UP))
                    return this.tell(p, "cofire.tool.tide_fail");
                marks.put(p, new Mark(p.level(), held, p.position(), level.getGameTime() + 60));
                return this.tell(p, "cofire.tool.tide_mark");
            }
            if (p.isShiftKeyDown()) {
                if (!mark.reachable(p) || !this.pay(p, held, rule)) return this.tell(p, "cofire.tool.tide_fail");
                Vec3 end = mark.origin;
                p.teleportTo(end.x, end.y, end.z);
                return this.tell(p, p.position().distanceToSqr(end) < .01 ? "cofire.tool.tide_return" : "cofire.tool.tide_fail");
            }
        }
        if (!this.pay(p, held, rule)) return InteractionResult.FAIL;
        if (this instanceof Pike) {
            braces.put(p, new Brace(p.level(), held, p.position(), p.getLookAngle(), level.getGameTime() + 20));
            return this.tell(p, "cofire.tool.braced");
        }
        if (bow) p.getOffhandItem().consume(1, p);
        Vec3 eye = p.getEyePosition();
        flights.put(p, new Flight(p.level(), eye, eye, p.getLookAngle().scale(bow ? 1.7 : 1), 0, bow, false));
        level.playSound(null, p.blockPosition(), bow ? SoundEvents.ARROW_SHOOT : SoundEvents.PLAYER_ATTACK_SWEEP,
                SoundSource.PLAYERS, .7F, 1.2F);
        return InteractionResult.SUCCESS;
    }

    static void tick(ServerPlayer p) {
        Mark mark = marks.get(p);
        if (mark != null) {
            if (!mark.valid(p)) marks.remove(p);
            else if (p.tickCount % 5 == 0) p.level().sendParticles(ParticleTypes.END_ROD, mark.origin.x,
                    mark.origin.y + .08, mark.origin.z, 3, .18, .02, .18, 0);
        }
        Brace brace = braces.get(p);
        if (brace != null) {
            if (!p.isAlive() || p.isSpectator() || p.level() != brace.level || p.level().getGameTime() >= brace.until
                    || p.getMainHandItem() != brace.held || p.position().distanceToSqr(brace.start) > .25)
                braces.remove(p);
            else intercept(p, brace);
        }
        Flight shot = flights.remove(p);
        if (shot == null || !p.isAlive() || p.isSpectator() || shot.level != p.level()) return;
        advance(p, shot);
    }

    private static void intercept(ServerPlayer p, Brace b) {
        LivingEntity first = null;
        double range = 9;
        for (LivingEntity foe : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(3))) {
            if (foe == p || !FieldSigns.hostile(p, foe)) continue;
            Vec3 offset = foe.position().subtract(p.position());
            Vec3 direction = offset.normalize();
            if (offset.lengthSqr() > range || direction.dot(b.facing) < .7
                    || foe.getDeltaMovement().multiply(1, 0, 1).dot(direction) > -.25
                    || !p.hasLineOfSight(foe) || !CraftTools.allowed(p, foe.blockPosition(), FormationProtection.Action.ITEM_USE))
                continue;
            first = foe;
            range = offset.lengthSqr();
        }
        if (first == null) return;
        braces.remove(p);
        first.setDeltaMovement(0, first.getDeltaMovement().y, 0);
        first.hurtMarked = true;
        ((Pike) b.held.getItem()).tell(p, "cofire.tool.stopped");
    }

    private static void advance(ServerPlayer p, Flight s) {
        ServerLevel level = s.level;
        if (s.returning) {
            Vec3 back = s.origin.subtract(s.point);
            if (back.lengthSqr() <= 1) return;
            Vec3 next = s.point.add(back.normalize());
            level.sendParticles(ParticleTypes.END_ROD, next.x, next.y, next.z, 2, .04, .04, .04, 0);
            flights.put(p, new Flight(level, s.origin, next, s.velocity, s.age, false, true));
            return;
        }
        boolean bow = s.bow;
        Vec3 end = s.point.add(s.velocity);
        if (!FieldSigns.loaded(level, new AABB(s.point, end))
                || !level.getWorldBorder().isWithinBounds(BlockPos.containing(end))) return;
        BlockHitResult block = level.clip(new ClipContext(s.point, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        boolean stop = block.getType() == HitResult.Type.BLOCK;
        if (stop) end = block.getLocation();
        if (!bow) {
            EntityHitResult target = ProjectileUtil.getEntityHitResult(p, s.point, end, new AABB(s.point, end).inflate(1),
                    e -> e instanceof LivingEntity && e.isPickable() && FieldSigns.hostile(p, e), s.point.distanceToSqr(end));
            if (target != null) {
                end = target.getLocation();
                LivingEntity foe = (LivingEntity) target.getEntity();
                if (CraftTools.allowed(p, foe.blockPosition(), FormationProtection.Action.ITEM_USE))
                    foe.hurtServer(level, level.damageSources().playerAttack(p), 3);
                stop = true;
            }
        }
        level.sendParticles(bow ? ParticleTypes.CRIT : ParticleTypes.END_ROD, end.x, end.y, end.z, 3, .06, .06, .06, 0);
        if (bow && stop) {
            for (ServerPlayer listener : level.players())
                if (listener.distanceToSqr(end) <= 144)
                    listener.connection.send(new ClientboundSoundPacket(SoundEvents.NOTE_BLOCK_CHIME, SoundSource.PLAYERS,
                            end.x, end.y, end.z, 1, 1.4F, level.getRandom().nextLong()));
            level.sendParticles(ParticleTypes.NOTE, end.x, end.y, end.z, 6, .2, .2, .2, 0);
        } else if (s.age < 79) {
            Vec3 next = bow ? s.velocity.scale(.99).add(0, -.05, 0) : s.velocity;
            flights.put(p, new Flight(level, s.origin, end, next, s.age + 1, bow, !bow && (stop || s.age == 6)));
        }
    }
}
