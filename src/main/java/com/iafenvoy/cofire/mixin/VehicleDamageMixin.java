package com.iafenvoy.cofire.mixin;

import com.iafenvoy.cofire.item.CargoLining;
import com.iafenvoy.cofire.item.SealClay;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.boat.AbstractChestBoat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(VehicleEntity.class)
abstract class VehicleDamageMixin {
    // Invulnerability queries can run without a hit. Consume only once vanilla accepts damage.
    @Inject(method = "hurtServer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/vehicle/VehicleEntity;setHurtDir(I)V"), cancellable = true)
    private void cofire$cushion(ServerLevel level, DamageSource source, float amount, CallbackInfoReturnable<Boolean> result) {
        if (amount <= 0 || !((Object) this instanceof AbstractBoat boat))
            return;
        if ((boat instanceof AbstractChestBoat chest && CargoLining.cushion(level, chest, source))
                || SealClay.hold(boat, source, amount)) result.setReturnValue(true);
    }
}
