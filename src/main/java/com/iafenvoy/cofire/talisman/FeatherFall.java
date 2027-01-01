package com.iafenvoy.cofire.talisman;

import com.iafenvoy.cofire.registry.CofireControlEffects;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Separate effect identity keeps potions and other talismans intact on water entry.
 */
public final class FeatherFall extends MobEffect {

    public FeatherFall() {
        super(MobEffectCategory.BENEFICIAL, 0x81D8CC);
    }

    public static void descend(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof LivingEntity living) || !living.hasEffect(CofireControlEffects.FEATHER))
            return;
        if (living.isInWater()) {
            if (!living.level().isClientSide()) living.removeEffect(CofireControlEffects.FEATHER);
            return;
        }
        if (living.isPassenger() || living.isFallFlying() || living.isInLava()) return;
        Vec3 motion = living.getDeltaMovement();
        if (motion.y >= 0) return;
        living.resetFallDistance();
        if (motion.y < -.18) living.setDeltaMovement(motion.x, -.18, motion.z);
    }
}
