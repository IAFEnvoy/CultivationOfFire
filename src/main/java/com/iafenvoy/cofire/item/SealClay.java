package com.iafenvoy.cofire.item;

import com.iafenvoy.cofire.world.WorldAccess;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.jspecify.annotations.NonNull;

import java.util.UUID;
import java.util.WeakHashMap;

public final class SealClay extends Item {
    // Only the current crossing is protected. Never serialize a patch with the hull.
    private static final WeakHashMap<AbstractBoat, UUID> PATCHES = new WeakHashMap<>();

    public SealClay(Properties properties) {
        super(properties);
    }

    public static void onEntityTickPost(EntityTickEvent.Post e) {
        if (e.getEntity() instanceof AbstractBoat boat && !boat.level().isClientSide()
                && PATCHES.containsKey(boat) && !afloat(boat)) {
            UUID pilot = PATCHES.remove(boat);
            if (boat.isAlive() && boat.getControllingPassenger() instanceof ServerPlayer p && p.getUUID().equals(pilot))
                p.sendSystemMessage(Component.translatable("cofire.patch.ended"), true);
        }
    }

    public static void onEntityMount(EntityMountEvent e) {
        if (e.isDismounting() && e.getEntityBeingMounted() instanceof AbstractBoat boat && !boat.level().isClientSide())
            PATCHES.remove(boat, e.getEntityMounting().getUUID());
    }

    private static boolean afloat(AbstractBoat boat) {
        // A vertical quay stops the hull while its centre is still over water.
        return boat.isAlive() && !boat.onGround() && boat.level().getFluidState(boat.blockPosition()).is(FluidTags.WATER)
                && !boat.level().getBlockCollisions(boat, boat.getBoundingBox().inflate(.01, 0, .01)).iterator().hasNext();
    }

    @Override
    public @NonNull InteractionResult use(@NonNull Level level, @NonNull Player player, @NonNull InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer p) || p.isSpectator() || !p.isAlive() || !p.mayBuild())
            return InteractionResult.FAIL;
        String key;
        if (!(p.getVehicle() instanceof AbstractBoat boat) || boat.getControllingPassenger() != p || !afloat(boat)
                || !WorldAccess.allows(p.level(), p, boat.blockPosition(), FormationProtection.Action.ITEM_USE))
            key = "board";
        else if (PATCHES.containsKey(boat)) key = "ready";
        else if (boat.getDamage() <= 0) key = "sound";
        else {
            PATCHES.put(boat, p.getUUID());
            p.getMainHandItem().consume(1, p);
            key = "fit";
        }
        p.sendSystemMessage(Component.translatable("cofire.patch." + key), true);
        return InteractionResult.SUCCESS;
    }

    public static boolean hold(AbstractBoat boat, DamageSource source, float amount) {
        // Vanilla destroys a vehicle above 40 damage, adding ten units per point.
        if (boat.getDamage() + amount * 10 <= 40 || !CargoLining.accident(source)
                || !(boat.getControllingPassenger() instanceof ServerPlayer p)
                || p.getAbilities().instabuild || !afloat(boat) || !PATCHES.remove(boat, p.getUUID())) return false;
        p.sendSystemMessage(Component.translatable("cofire.patch.spent"), true);
        return true;
    }
}
