package com.iafenvoy.cofire.item;

import com.iafenvoy.cofire.cultivation.RealmAccess;
import com.iafenvoy.cofire.registry.CofireResourceKeys;
import com.iafenvoy.cofire.registry.tag.CofireRealmStageTags;
import com.iafenvoy.cofire.voyage.VoyageRule;
import com.iafenvoy.saturn.data.cost.CostPayment;
import com.iafenvoy.saturn.data.cost.context.CostContext;
import com.iafenvoy.saturn.runtime.resulting.Result;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.NonNull;

import java.util.IdentityHashMap;
import java.util.Map;

public final class KeelStone extends Item {
    private static final String OWNER = "cofire:boat_owner";
    private static final Map<AbstractBoat, Mooring> ACTIVE = new IdentityHashMap<>();

    public KeelStone(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getItemStack().getItem() instanceof KeelStone)
                || !(e.getTarget() instanceof AbstractBoat boat)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (e.getEntity() instanceof ServerPlayer p) hint(p, moor(p, boat));
    }

    public static void onServerTickPre(ServerTickEvent.Pre e) {
        ACTIVE.entrySet().removeIf(it -> !it.getValue().valid(it.getKey()));
    }

    public static void onEntityTickPre(EntityTickEvent.Pre e) {
        if (e.getEntity() instanceof AbstractBoat boat && !boat.level().isClientSide() && isMoored(boat))
            steady(boat);
    }

    public static void onEntityTickPost(EntityTickEvent.Post e) {
        if (e.getEntity() instanceof AbstractBoat boat && !boat.level().isClientSide() && !ACTIVE.isEmpty())
            settle(boat);
    }

    public static void onServerStopped(ServerStoppedEvent e) {
        ACTIVE.clear();
    }

    private static boolean legal(ServerPlayer p, AbstractBoat boat) {
        return p.isAlive() && !p.isRemoved() && !p.isSpectator() && boat.isAlive() && p.level() == boat.level()
                && p.level().isLoaded(boat.blockPosition()) && p.level().mayInteract(p, boat.blockPosition());
    }

    private static boolean owns(ServerPlayer p, AbstractBoat boat) {
        return boat.getPersistentData().getStringOr(OWNER, "").equals(p.getStringUUID());
    }

    private static void hint(ServerPlayer p, Component text) {
        p.sendSystemMessage(Component.translatable("cofire.keel.title", text), true);
    }

    @Override
    public @NonNull InteractionResult use(@NonNull Level level, @NonNull Player user, @NonNull InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (user instanceof ServerPlayer p) {
            if (!(p.getVehicle() instanceof AbstractBoat boat) || !legal(p, boat)
                    || boat.getControllingPassenger() != p || boat.getPassengers().size() != 1)
                hint(p, Component.translatable("cofire.keel.register"));
            else if (boat.getPersistentData().contains(OWNER) && !owns(p, boat))
                hint(p, Component.translatable("cofire.keel.owner"));
            else {
                boat.getPersistentData().putString(OWNER, p.getStringUUID());
                hint(p, Component.translatable("cofire.keel.registered"));
            }
        }
        return InteractionResult.SUCCESS;
    }

    private static Component moor(ServerPlayer p, AbstractBoat boat) {
        ItemStack stack = p.getMainHandItem();
        if (!legal(p, boat) || !p.hasLineOfSight(boat) || !p.isWithinEntityInteractionRange(boat, 0))
            return Component.translatable("cofire.keel.range");
        if (!owns(p, boat)) return Component.translatable("cofire.keel.foreign");
        if (!boat.isInWater() || boat.isVehicle() || boat.getDeltaMovement().horizontalDistanceSqr() > .01)
            return Component.translatable("cofire.keel.empty");
        if (isMoored(boat) || p.getCooldowns().isOnCooldown(stack))
            return Component.translatable("cofire.keel.cooldown");
        if (!RealmAccess.matches(p, CofireRealmStageTags.MOORING)) return Component.translatable("cofire.keel.realm");
        VoyageRule rule = p.registryAccess().lookupOrThrow(CofireResourceKeys.MOORING).getValue(stack.getItem().builtInRegistryHolder().key().identifier());
        if (rule == null || p.distanceTo(boat) > rule.radius()) return Component.translatable("cofire.keel.far");
        if (!rule.costs().isEmpty() && CostPayment.pay(rule.costs(), CostContext.of(p, "cofire:mooring")) instanceof Result.FailureResult<?>)
            return Component.translatable("cofire.keel.qi");
        p.getCooldowns().addCooldown(stack, rule.cooldown());
        ACTIVE.put(boat, new Mooring(p, stack, boat.position(), p.level().getGameTime() + rule.lifetime(), rule.radius()));
        steady(boat);
        return Component.translatable("cofire.keel.active", rule.lifetime());
    }

    private record Mooring(ServerPlayer player, ItemStack held, Vec3 origin, long end, int radius) {
        boolean valid(AbstractBoat boat) {
            return legal(this.player, boat) && this.player.level().getGameTime() < this.end && !boat.isVehicle() && boat.isInWater()
                    && this.player.getMainHandItem() == this.held && !this.held.isEmpty() && this.player.distanceTo(boat) <= this.radius
                    && boat.position().distanceToSqr(this.origin) <= .64 && owns(this.player, boat);
        }
    }

    public static boolean isMoored(AbstractBoat boat) {
        if (boat.level().isClientSide()) return false;
        Mooring m = ACTIVE.get(boat);
        return m != null && m.valid(boat);
    }

    private static void steady(AbstractBoat boat) {
        boat.setDeltaMovement(0, boat.getDeltaMovement().y, 0);
        boat.setPaddleState(false, false);
    }

    private static void settle(AbstractBoat boat) {
        Mooring m = ACTIVE.get(boat);
        if (m == null) return;
        if (!m.valid(boat)) {
            ACTIVE.remove(boat);
            return;
        }
        // Fluid push is applied inside the boat tick. Undo small lateral drift only, preserving buoyancy.
        double dx = m.origin().x - boat.getX(), dz = m.origin().z - boat.getZ();
        if (dx * dx + dz * dz > .04 || !boat.level().noCollision(boat, boat.getBoundingBox().move(dx, 0, dz))) {
            ACTIVE.remove(boat);
            return;
        }
        if (dx != 0 || dz != 0) boat.setPos(m.origin().x, boat.getY(), m.origin().z);
        steady(boat);
        if ((m.end() - m.player().level().getGameTime()) % 10 == 0)
            m.player().level().sendParticles(ParticleTypes.SPLASH, boat.getX(), boat.getY() + .12, boat.getZ(), 5, .45, .02, .45, .01);
    }
}
