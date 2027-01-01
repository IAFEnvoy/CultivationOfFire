package com.iafenvoy.cofire.talisman;

import com.iafenvoy.cofire.registry.CofireAttachments;
import com.iafenvoy.mxt.data.talisman.TalismanType;
import com.iafenvoy.mxt.data.talisman.TalismanUse;
import com.iafenvoy.mxt.registry.MxtAttachments;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.*;

/**
 * One pending ward per user, consumed only by a qualifying post-armour hit.
 */
public record Ward(boolean grounding, int duration, float reduction) implements TalismanType {
    public static final MapCodec<Ward> SHELL = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.intRange(1, 72000).fieldOf("duration").forGetter(Ward::duration),
            Codec.floatRange(0, 1024).fieldOf("points").forGetter(Ward::reduction)
    ).apply(i, (ticks, points) -> new Ward(false, ticks, points)));
    public static final MapCodec<Ward> GROUND = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.intRange(1, 72000).fieldOf("duration").forGetter(Ward::duration),
            Codec.floatRange(0, 1).fieldOf("fraction").forGetter(Ward::reduction)
    ).apply(i, (ticks, fraction) -> new Ward(true, ticks, fraction)));

    public record Pending(Ward ward, long until) {
    }

    private static final Map<ServerPlayer, Pending> FUSED = new WeakHashMap<>();
    private static final Set<ServerPlayer> REPAIRED = Collections.newSetFromMap(new WeakHashMap<>());

    public static boolean mend(ServerPlayer p) {
        Pending spent = FUSED.get(p);
        if (spent == null || spent.until() <= p.level().getGameTime() || current(p).isPresent() || !dryGround(p))
            return false;
        FUSED.remove(p);
        REPAIRED.add(p);
        p.setData(CofireAttachments.WARD.get(), Optional.of(spent));
        pulse(p, true, 9);
        return true;
    }

    public static void onPlayerTickPost(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !p.hasData(CofireAttachments.WARD.get())) return;
        Pending pending = current(p).orElse(null);
        if (pending == null || !p.isAlive()) {
            p.removeData(CofireAttachments.WARD.get());
            return;
        }
        if ((pending.until() - p.level().getGameTime()) % 20 == 0)
            pulse(p, pending.ward().grounding(), 3);
    }

    @Override
    public MapCodec<Ward> codec() {
        return this.grounding ? GROUND : SHELL;
    }

    @Override
    public int maxUse() {
        return 1;
    }

    public static Optional<Pending> current(ServerPlayer p) {
        return p.hasData(CofireAttachments.WARD.get()) ? p.getData(CofireAttachments.WARD.get()).filter(m -> p.level().getGameTime() < m.until()) : Optional.empty();
    }

    public static boolean dryGround(ServerPlayer p) {
        return p.onGround() && !p.isPassenger() && !p.isInWater() && !p.isEyeInFluid(FluidTags.WATER)
                && p.getData(MxtAttachments.TRIBULATION).tribulation().isEmpty();
    }

    private boolean ready(ServerPlayer p) {
        return p.isAlive() && !p.isSpectator() && current(p).isEmpty() && (!this.grounding || dryGround(p));
    }

    @Override
    public Plan plan(TalismanUse use) {
        if (use.user() instanceof ServerPlayer p) {
            if (this.ready(p)) return Plan.of(List.of(p));
            p.sendSystemMessage(Component.translatable(current(p).isPresent() ? "cofire.ward.active" : "cofire.ward.require"), false);
        }
        return Plan.impossible();
    }

    @Override
    public void apply(TalismanUse use, Plan plan) {
        if (!plan.runnable() || !(use.user() instanceof ServerPlayer p) || !this.ready(p)) return;
        FUSED.remove(p);
        REPAIRED.remove(p);
        p.setData(CofireAttachments.WARD.get(), Optional.of(new Pending(this, p.level().getGameTime() + this.duration)));
        pulse(p, this.grounding, 9);
        p.sendSystemMessage(Component.translatable(this.grounding ? "cofire.ward.ground.start" : "cofire.ward.shell.start", this.duration), false);
    }

    private static void pulse(ServerPlayer p, boolean ground, int count) {
        p.level().sendParticles(ground ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.WAX_ON,
                p.getX(), p.getY() + (ground ? .08 : 1), p.getZ(), count, .35, .12, .35, .03);
    }

    public static void intercept(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getNewDamage() <= 0) return;
        Pending pending = current(p).orElse(null);
        if (pending == null) return;
        Ward ward = pending.ward();
        DamageSource source = event.getSource();
        float damage = event.getNewDamage();
        if (ward.grounding()) {
            if (!source.is(DamageTypes.LIGHTNING_BOLT) || !dryGround(p)) return;
            event.setNewDamage(damage * (1 - ward.reduction()));
        } else {
            if (source.getDirectEntity() == null || source.is(DamageTypeTags.IS_FALL)) return;
            event.setNewDamage(Math.min(damage, Math.max(1, damage - ward.reduction())));
        }
        p.removeData(CofireAttachments.WARD.get());
        if (ward.grounding() && !REPAIRED.remove(p)) FUSED.put(p, pending);
        pulse(p, ward.grounding(), 16);
        p.sendSystemMessage(Component.translatable(ward.grounding() ? "cofire.ward.ground.end" : "cofire.ward.shell.end"), true);
    }
}
