package com.iafenvoy.cofire.mixin;

import com.iafenvoy.cofire.registry.CofireControlEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
abstract class SilencedStepsMixin {
    @Inject(method = "walkingStepSound", at = @At("HEAD"), cancellable = true)
    private void cofire$quietStep(CallbackInfo ci) {
        if ((Object) this instanceof LivingEntity living && CofireControlEffects.mufflesSteps(living)) ci.cancel();
    }
}
