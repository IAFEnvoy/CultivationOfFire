package com.iafenvoy.cofire.cultivation;

import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

import java.util.List;

final class InnerArt {
    private static final List<Holder<MobEffect>> SENSES = List.of(MobEffects.BLINDNESS, MobEffects.NAUSEA);
    private static final List<Holder<MobEffect>> BODY = List.of(MobEffects.POISON, MobEffects.WEAKNESS, MobEffects.SLOWNESS);
    private static final List<Holder<MobEffect>> WARDS = List.of(MobEffects.RESISTANCE, MobEffects.FIRE_RESISTANCE);

    static boolean apply(ServerPlayer p, int move, boolean execute) {
        return switch (move) {
            case 18 -> clear(p, SENSES, execute);
            case 19 -> clear(p, BODY, execute);
            case 20 -> {
                if (p.getHealth() >= p.getMaxHealth() || !p.onGround() || !p.isShiftKeyDown()
                        || SENSES.stream().anyMatch(p::hasEffect) || BODY.stream().anyMatch(p::hasEffect)) yield false;
                if (execute) p.heal(6);
                yield true;
            }
            case 21 -> ward(p, MobEffects.FIRE_RESISTANCE, 400, execute);
            case 22 -> ward(p, MobEffects.RESISTANCE, 200, execute);
            case 23 -> transfer(p, execute);
            default -> false;
        };
    }

    private static boolean clear(ServerPlayer p, List<Holder<MobEffect>> ailments, boolean execute) {
        for (Holder<MobEffect> id : ailments) {
            MobEffectInstance effect = p.getEffect(id);
            if (effect != null && !effect.isInfiniteDuration()) return !execute || p.removeEffect(id);
        }
        return false;
    }

    private static boolean ward(ServerPlayer p, Holder<MobEffect> id, int ticks, boolean execute) {
        return !p.hasEffect(id) && (!execute || p.addEffect(new MobEffectInstance(id, ticks)));
    }

    private static boolean transfer(ServerPlayer p, boolean execute) {
        ServerPlayer ally = HealingArt.patient(p);
        if (ally == null) return false;
        for (Holder<MobEffect> id : WARDS) {
            MobEffectInstance effect = p.getEffect(id);
            if (effect == null || effect.isInfiniteDuration() || effect.getAmplifier() != 0
                    || effect.getDuration() <= 0 || ally.hasEffect(id)) continue;
            MobEffectInstance copy = new MobEffectInstance(id, effect.getDuration());
            if (!ally.canBeAffected(copy)) continue;
            if (!execute) return true;
            if (!p.removeEffect(id)) return false;
            if (ally.addEffect(copy, p)) return true;
            p.addEffect(effect);
            return false;
        }
        return false;
    }
}
