package com.iafenvoy.cofire.alchemy;

import com.iafenvoy.cofire.cultivation.Introspection;
import com.iafenvoy.cofire.registry.CofireControlEffects;
import com.iafenvoy.saturn.data.action.EntityAction;
import com.iafenvoy.saturn.data.condition.EntityCondition;
import com.iafenvoy.saturn.data.context.action.EntityActionContext;
import com.iafenvoy.saturn.data.context.condition.EntityConditionContext;
import com.iafenvoy.saturn.data.resource.Resource;
import com.iafenvoy.saturn.registry.SaturnAttachments;
import com.iafenvoy.saturn.runtime.resource.ResourceService;
import com.iafenvoy.saturn.util.formula.FormulaContext;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.NonNull;

import java.util.WeakHashMap;

public final class AlchemyMedicines {
    private static final double STATIONARY_SQUARED = .0025;
    private static final WeakHashMap<ServerPlayer, Course> COURSES = new WeakHashMap<>();

    private record Course(Treatment treatment, ResourceKey<Level> dimension, Vec3 origin, long due, int doses) {
    }

    public static void onPlayerTickPre(PlayerTickEvent.Pre event) {
        Player player = event.getEntity();
        if (player.hasEffect(CofireControlEffects.FROST_WARD) && player.getTicksFrozen() > 0) player.setTicksFrozen(0);
        if (player.hasEffect(CofireControlEffects.DIGESTING_RATION) && player.isSprinting()) player.setSprinting(false);
    }

    public static void onPlayerTickPost(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) tick(player);
    }

    public static void onLivingDamagePost(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getHealthDamage() <= 0) return;
        Course course = COURSES.get(player);
        if (course != null && (course.treatment().stationary() || event.getSource().is(DamageTypeTags.IS_FIRE)))
            interrupt(player);
    }

    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        COURSES.remove(event.getEntity());
    }

    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        COURSES.remove(event.getEntity());
    }

    private static boolean still(ServerPlayer player) {
        return player.onGround() && !player.getAbilities().flying && !player.isPassenger() && !player.isInWater() && !player.isSprinting()
                && Introspection.rested(player);
    }

    private static void interrupt(ServerPlayer player) {
        if (COURSES.remove(player) != null)
            player.sendSystemMessage(Component.translatable("cofire.course.interrupted"), true);
    }

    private static void tick(ServerPlayer player) {
        Course course = COURSES.get(player);
        if (course == null) return;
        Treatment treatment = course.treatment();
        if (!player.isAlive() || !player.level().dimension().equals(course.dimension())
                || (treatment.stationary() ? !still(player) || player.distanceToSqr(course.origin()) > STATIONARY_SQUARED : player.isOnFire())) {
            interrupt(player);
            return;
        }
        long now = player.level().getGameTime();
        if (now < course.due()) return;
        treatment.pulse().execute(player, FormulaContext.of(player));
        if (course.doses() == 1) {
            COURSES.remove(player);
            player.sendSystemMessage(Component.translatable("cofire.course.done"), true);
        } else
            COURSES.put(player, new Course(treatment, course.dimension(), course.origin(), now + treatment.interval(), course.doses() - 1));
    }

    public static int remainingPulses(ServerPlayer player) {
        Course course = COURSES.get(player);
        return course == null ? 0 : course.doses();
    }

    public static boolean treating(ServerPlayer player) {
        return COURSES.containsKey(player);
    }

    public record CourseGate(boolean stationary) implements EntityCondition {
        public static final MapCodec<CourseGate> CODEC = Codec.BOOL.fieldOf("stationary").xmap(CourseGate::new, CourseGate::stationary);

        @Override
        public @NonNull MapCodec<CourseGate> codec() {
            return CODEC;
        }

        @Override
        public boolean test(EntityConditionContext context) {
            if (context.entity().level().isClientSide()) return true;
            return context.entity() instanceof ServerPlayer player && !treating(player)
                    && (this.stationary ? still(player) : !player.isOnFire() && player.getHealth() < player.getMaxHealth());
        }
    }

    public record ResourceRoom(Holder<Resource> resource) implements EntityCondition {
        public static final MapCodec<ResourceRoom> CODEC = Resource.CODEC.fieldOf("resource").xmap(ResourceRoom::new, ResourceRoom::resource);

        @Override
        public @NonNull MapCodec<ResourceRoom> codec() {
            return CODEC;
        }

        @Override
        public boolean test(EntityConditionContext context) {
            if (context.entity().level().isClientSide()) return true;
            if (!(context.entity() instanceof ServerPlayer player)) return false;
            FormulaContext formula = ResourceService.formulaContext(player, this.resource, context.formula());
            return ResourceService.resolveBounds(this.resource.value(), formula)
                    .filter(bounds -> player.getData(SaturnAttachments.RESOURCE_HOLDER).get(this.resource) < bounds.max()).isPresent();
        }
    }

    public record Treatment(boolean stationary, int interval, int pulses, EntityAction pulse) implements EntityAction {
        public static final MapCodec<Treatment> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.BOOL.fieldOf("stationary").forGetter(Treatment::stationary),
                Codec.intRange(1, 1200).fieldOf("interval").forGetter(Treatment::interval),
                Codec.intRange(1, 16).fieldOf("pulses").forGetter(Treatment::pulses),
                EntityAction.CODEC.fieldOf("pulse").forGetter(Treatment::pulse)
        ).apply(i, Treatment::new));

        @Override
        public @NonNull MapCodec<Treatment> codec() {
            return CODEC;
        }

        @Override
        public void execute(EntityActionContext context) {
            if (!(context.entity() instanceof ServerPlayer player) || !new CourseGate(this.stationary).test(player, context))
                return;
            COURSES.put(player, new Course(this, player.level().dimension(), player.position(), player.level().getGameTime() + this.interval, this.pulses));
            player.sendSystemMessage(Component.translatable(this.stationary ? "cofire.course.still" : "cofire.course.heal", this.pulses), true);
        }
    }

    public static final class FrostWard extends MobEffect {
        public FrostWard() {
            super(MobEffectCategory.BENEFICIAL, 0x87BDA1);
        }
    }

    public record CanWarm(boolean preventive) implements EntityCondition {
        public static final MapCodec<CanWarm> CODEC = Codec.BOOL.fieldOf("preventive").xmap(CanWarm::new, CanWarm::preventive);

        @Override
        public @NonNull MapCodec<CanWarm> codec() {
            return CODEC;
        }

        @Override
        public boolean test(EntityConditionContext context) {
            return context.entity() instanceof Player player
                    && !player.isOnFire() && !player.hasEffect(CofireControlEffects.FROST_WARD)
                    && (this.preventive || player.getTicksFrozen() > 0);
        }
    }

    public record Warm(int duration) implements EntityAction {
        public static final MapCodec<Warm> CODEC = Codec.intRange(0, 72000).fieldOf("duration").xmap(Warm::new, Warm::duration);

        @Override
        public @NonNull MapCodec<Warm> codec() {
            return CODEC;
        }

        @Override
        public void execute(EntityActionContext context) {
            if (!(context.entity() instanceof ServerPlayer player)) return;
            player.setTicksFrozen(0);
            if (this.duration > 0)
                player.addEffect(new MobEffectInstance(CofireControlEffects.FROST_WARD, this.duration));
        }
    }

    public record Ration(int food, int ticks) implements EntityAction {
        public static final MapCodec<Ration> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.intRange(1, 20).fieldOf("food").forGetter(Ration::food),
                Codec.intRange(1, 72000).fieldOf("duration").forGetter(Ration::ticks)
        ).apply(i, Ration::new));

        @Override
        public @NonNull MapCodec<Ration> codec() {
            return CODEC;
        }

        @Override
        public void execute(EntityActionContext context) {
            if (!(context.entity() instanceof ServerPlayer player)) return;
            FoodData diet = player.getFoodData();
            diet.setFoodLevel(Math.min(20, diet.getFoodLevel() + this.food));
            player.addEffect(new MobEffectInstance(CofireControlEffects.DIGESTING_RATION, this.ticks));
            player.setSprinting(false);
        }
    }

    public static final class RationEffect extends MobEffect {
        public RationEffect() {
            super(MobEffectCategory.NEUTRAL, 0xad7b53);
        }
    }

    public AlchemyMedicines() {
    }
}

