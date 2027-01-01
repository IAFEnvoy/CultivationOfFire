package com.iafenvoy.cofire.crafting;

import com.iafenvoy.cofire.registry.CofireControlEffects;
import com.iafenvoy.cofire.talisman.FieldSigns;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.level.ExplosionKnockbackEvent;
import org.jspecify.annotations.NonNull;

import java.util.WeakHashMap;

public abstract class MovementTools extends CraftTools.Tool {
    private final EquipmentSlot slot;

    private record Active(ServerLevel level, ItemStack stack, Vec3 start, long since) {
        boolean valid(ServerPlayer p, int duration) {
            return p.level() == this.level && p.isAlive() && !p.isSpectator() && this.level.getGameTime() - this.since < duration;
        }
    }

    private static final WeakHashMap<ServerPlayer, Active> footwear = new WeakHashMap<>();
    private static final WeakHashMap<ServerPlayer, Active> bells = new WeakHashMap<>();
    private static final WeakHashMap<ServerPlayer, Active> trails = new WeakHashMap<>();
    private static final WeakHashMap<ServerPlayer, Boolean> sneaking = new WeakHashMap<>();

    private MovementTools(Properties properties, EquipmentSlot slot) {
        super(slot == EquipmentSlot.MAINHAND ? properties : properties.equippable(slot), 48);
        this.slot = slot;
    }

    @Override
    EquipmentSlot slot() {
        return this.slot;
    }

    public static final class Cloudrest extends MovementTools {
        public Cloudrest(Properties properties) {
            super(properties, EquipmentSlot.FEET);
        }
    }

    public static final class Pattens extends MovementTools {
        public Pattens(Properties properties) {
            super(properties, EquipmentSlot.FEET);
        }
    }

    public static final class Robe extends MovementTools {
        public Robe(Properties properties) {
            super(properties, EquipmentSlot.CHEST);
        }
    }

    public static final class Bell extends MovementTools {
        public Bell(Properties properties) {
            super(properties, EquipmentSlot.MAINHAND);
        }

        @Override
        public @NonNull InteractionResult use(@NonNull Level level, @NonNull Player player, @NonNull InteractionHand hand) {
            if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
            if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
            ItemStack bell = p.getMainHandItem();
            CraftTools.Rule rule = this.ready(p, bell, true);
            if (rule == null || !p.onGround() || p.isPassenger() || !allowed(p) || !this.pay(p, bell, rule))
                return InteractionResult.FAIL;
            bells.put(p, started(p, bell));
            return this.tell(p, "cofire.tool.root");
        }
    }

    private record Glide(Active flight, Vec3 heading) {
    }

    private record Pin(Active hold, BlockPos wall, Direction face) {
        boolean usable(ServerPlayer p) {
            return this.hold.valid(p, 120) && p.getMainHandItem() == this.hold.stack && !this.hold.stack.isEmpty()
                    && this.wall.getCenter().closerThan(p.position(), 2.5)
                    && this.wall.relative(this.face).getCenter().closerThan(p.position(), 1.75)
                    && CraftTools.allowed(p, this.wall, FormationProtection.Action.ITEM_USE)
                    && p.level().getBlockState(this.wall).isFaceSturdy(p.level(), this.wall, this.face)
                    && p.level().isEmptyBlock(this.wall.relative(this.face));
        }
    }

    private static final WeakHashMap<ServerPlayer, Glide> glides = new WeakHashMap<>();
    private static final WeakHashMap<ServerPlayer, Pin> pins = new WeakHashMap<>();

    public static final class Kite extends MovementTools {
        public Kite(Properties properties) {
            super(properties, EquipmentSlot.MAINHAND);
        }

        @Override
        public @NonNull InteractionResult use(@NonNull Level level, @NonNull Player player, @NonNull InteractionHand hand) {
            if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
            if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
            ItemStack sword = p.getMainHandItem();
            CraftTools.Rule rule = this.ready(p, sword, true);
            Vec3 heading = Vec3.directionFromRotation(0, p.getYRot());
            if (rule == null || !clear(p, heading.scale(.5).add(0, -.14, 0)) || !airborne(p) || p.getDeltaMovement().y >= 0 || !this.pay(p, sword, rule))
                return InteractionResult.FAIL;
            glides.put(p, new Glide(started(p, sword), heading));
            glide(p);
            return this.tell(p, "cofire.tool.glide");
        }
    }

    private static boolean clear(ServerPlayer p, Vec3 velocity) {
        return allowed(p) && CraftTools.allowed(p, BlockPos.containing(p.position().add(velocity)), FormationProtection.Action.ITEM_USE)
                && p.level().noCollision(p, p.getBoundingBox().move(velocity));
    }

    private static void glide(ServerPlayer p) {
        Glide glide = glides.get(p);
        if (glide == null) return;
        Active a = glide.flight;
        Vec3 delta = p.position().subtract(a.start);
        double step = Math.min(.5, 12 - delta.horizontalDistance());
        Vec3 velocity = glide.heading.scale(step).add(0, -.14, 0);
        if (!a.valid(p, 24) || step <= 0 || delta.y > 0 || !airborne(p) || p.getDeltaMovement().y > 0
                || p.getMainHandItem() != a.stack || a.stack.isEmpty() || !clear(p, velocity)) {
            glides.remove(p);
            return;
        }
        p.setDeltaMovement(velocity);
        p.hurtMarked = true;
    }

    public static final class Perch extends MovementTools {
        public Perch(Properties properties) {
            super(properties, EquipmentSlot.MAINHAND);
        }

        @Override
        public @NonNull InteractionResult onItemUseFirst(@NonNull ItemStack stack, UseOnContext ctx) {
            Direction face = ctx.getClickedFace();
            if (ctx.getHand() != InteractionHand.MAIN_HAND || !face.getAxis().isHorizontal())
                return InteractionResult.PASS;
            if (!(ctx.getPlayer() instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
            Pin pin = new Pin(started(p, stack), ctx.getClickedPos().immutable(), face);
            CraftTools.Rule rule = this.ready(p, stack, true);
            if (rule == null || !allowed(p) || !pin.usable(p) || !this.pay(p, stack, rule))
                return InteractionResult.FAIL;
            pins.put(p, pin);
            return this.tell(p, "cofire.tool.pin");
        }

        @Override
        public @NonNull InteractionResult use(@NonNull Level level, @NonNull Player player, @NonNull InteractionHand hand) {
            if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
            if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
            Pin pin = pins.remove(p);
            if (pin == null || !pin.usable(p) || !allowed(p) || p.isPassenger() || p.getAbilities().flying
                    || p.isFallFlying() || !p.level().noCollision(p, p.getBoundingBox().move(0, .6, 0)))
                return InteractionResult.FAIL;
            p.setDeltaMovement(pin.face.getStepX() * .32, .6, pin.face.getStepZ() * .32);
            p.hurtMarked = true;
            return this.tell(p, "cofire.tool.spring");
        }
    }

    private static Active started(ServerPlayer p, ItemStack stack) {
        return new Active(p.level(), stack, p.position(), p.level().getGameTime());
    }

    private static boolean allowed(ServerPlayer p) {
        return CraftTools.allowed(p, p.blockPosition(), FormationProtection.Action.ITEM_USE);
    }

    private static boolean airborne(ServerPlayer p) {
        return !p.onGround() && !p.isPassenger() && !p.getAbilities().flying && !p.isFallFlying()
                && !p.isInWater() && !p.isInLava() && !p.onClimbable();
    }

    private static void activate(ServerPlayer p) {
        ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
        if (chest.getItem() instanceof Robe robe && FieldSigns.bound(p) && !p.getCooldowns().isOnCooldown(chest)) {
            CraftTools.Rule rule = robe.ready(p, chest, true);
            if (rule != null && robe.pay(p, chest, rule) && FieldSigns.shedBinding(p)) {
                trails.put(p, started(p, chest));
                robe.tell(p, "cofire.tool.molt");
                return;
            }
        }
        ItemStack boots = p.getItemBySlot(EquipmentSlot.FEET);
        if (!(boots.getItem() instanceof MovementTools tool)) return;
        boolean cloud = tool instanceof Cloudrest;
        if (cloud ? !airborne(p) || p.getDeltaMovement().y >= 0
                : !p.onGround() || !p.level().getBlockState(p.getOnPos()).is(Blocks.MUD)) return;
        CraftTools.Rule rule = tool.ready(p, boots, true);
        if (rule == null || !tool.pay(p, boots, rule)) return;
        footwear.put(p, started(p, boots));
        tool.tell(p, cloud ? "cofire.tool.hover" : "cofire.tool.mudwalk");
    }

    public static boolean mudProof(LivingEntity target) {
        if (!(target instanceof ServerPlayer p)) return false;
        Active a = footwear.get(p);
        return a != null && a.stack.getItem() instanceof Pattens && a.valid(p, 100) && p.getItemBySlot(EquipmentSlot.FEET) == a.stack;
    }

    static void tick(ServerPlayer p) {
        glide(p);
        Pin pin = pins.get(p);
        if (pin != null) {
            if (!pin.usable(p)) pins.remove(p);
            else if (p.tickCount % 5 == 0) {
                Vec3 point = pin.wall.getCenter().add(pin.face.getStepX() * .55, 0, pin.face.getStepZ() * .55);
                p.level().sendParticles(ParticleTypes.END_ROD, point.x, point.y, point.z, 1, 0, .04, 0, 0);
            }
        }
        if (!p.isShiftKeyDown()) sneaking.remove(p);
        else if (sneaking.put(p, true) == null && p.getMainHandItem().isEmpty() && p.isAlive() && !p.isSpectator() && allowed(p))
            activate(p);
        Active a = footwear.get(p);
        if (a != null) {
            if (mudProof(p)) p.setSprinting(false);
            else if (a.stack.getItem() instanceof Cloudrest && a.valid(p, 40) && airborne(p)
                    && p.getItemBySlot(EquipmentSlot.FEET) == a.stack) {
                p.setDeltaMovement(Vec3.ZERO);
                p.hurtMarked = true;
            } else footwear.remove(p);
        }
        Active trail = trails.get(p);
        if (trail != null) {
            if (!trail.valid(p, 60)) trails.remove(p);
            else if (p.tickCount % 4 == 0) {
                Vec3 point = trail.start.add(p.position().subtract(trail.start).normalize().scale(.6));
                p.level().sendParticles(ParticleTypes.END_ROD, trail.start.x, trail.start.y + 1, trail.start.z, 4, .15, .5, .15, 0);
                p.level().sendParticles(ParticleTypes.END_ROD, point.x, point.y + 1, point.z, 1, .02, .02, .02, 0);
            }
        }
        if (bells.containsKey(p)) standing(p);
    }

    private static boolean standing(ServerPlayer p) {
        Active a = bells.get(p);
        if (a == null) return false;
        if (!a.valid(p, 100) || p.getMainHandItem() != a.stack || !p.onGround() || p.isPassenger()
                || a.start.distanceToSqr(p.position()) > .0144) {
            bells.remove(p);
            return false;
        }
        return p.level().getGameTime() - a.since >= 40;
    }

    private static boolean resist(ServerPlayer p) {
        if (!standing(p)) return false;
        bells.remove(p);
        p.addEffect(new MobEffectInstance(CofireControlEffects.PIN, 60));
        ((Bell) p.getMainHandItem().getItem()).tell(p, "cofire.tool.held_ground");
        return true;
    }

    public static void knock(LivingKnockBackEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getStrength() > 0 && resist(p)) e.setCanceled(true);
    }

    public static void blast(ExplosionKnockbackEvent e) {
        if (e.getAffectedEntity() instanceof ServerPlayer p && e.getKnockbackVelocity().lengthSqr() > 0 && resist(p))
            e.setKnockbackVelocity(Vec3.ZERO);
    }
}
