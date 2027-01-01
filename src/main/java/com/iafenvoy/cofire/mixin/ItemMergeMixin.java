package com.iafenvoy.cofire.mixin;

import com.iafenvoy.cofire.crafting.CraftTools;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntity.class)
abstract class ItemMergeMixin {
    @Shadow
    private @Nullable EntityReference<Entity> thrower;

    // Vanilla checks pickup targets, but the surviving stack keeps only one thrower.
    @Inject(method = "merge(Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/world/item/ItemStack;)V", at = @At("HEAD"))
    private static void cofire$trackOrigin(ItemEntity kept, ItemStack stack, ItemEntity other, ItemStack incoming, CallbackInfo ci) {
        EntityReference<Entity> owner = ((ItemMergeMixin) (Object) kept).thrower;
        if (owner != null && (!owner.equals(((ItemMergeMixin) (Object) other).thrower)
                || other.getPersistentData().getBooleanOr(CraftTools.MoonNet.MIXED, false)))
            kept.getPersistentData().putBoolean(CraftTools.MoonNet.MIXED, true);
    }
}
