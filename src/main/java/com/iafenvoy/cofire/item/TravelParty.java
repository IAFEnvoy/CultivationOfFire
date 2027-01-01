package com.iafenvoy.cofire.item;

import com.iafenvoy.cofire.crafting.DryingRack;
import com.iafenvoy.cofire.cultivation.DailyAura;
import com.iafenvoy.cofire.registry.CofireItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.*;

public final class TravelParty {
    private record Trip(ServerLevel world, String type, UUID companion, UUID patient, UUID boat, Vec3 start,
                        long until, double remaining) {
    }

    private record Steps(Vec3 front, Vec3 back) {
    }

    private static final Map<ServerPlayer, Steps> LAST = new WeakHashMap<>();
    private static final Map<ServerPlayer, Trip> TRIPS = new WeakHashMap<>();
    private static final Map<ServerPlayer, Long> DUST_FREE = new WeakHashMap<>();

    private static final Map<ServerPlayer, Long> CAPES = new WeakHashMap<>();

    public static void cover(ServerPlayer player) {
        CAPES.put(player, player.level().getGameTime() + 160);
    }

    public static boolean underCape(Player player) {
        if (!(player instanceof ServerPlayer p) || !CAPES.containsKey(p)) return false;
        if (p.isAlive() && !p.isInWater() && CAPES.get(p) > p.level().getGameTime()) return true;
        CAPES.remove(p);
        return false;
    }

    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            TRIPS.remove(p);
            LAST.remove(p);
            CAPES.remove(p);
            DUST_FREE.remove(p);
        }
    }

    public static void onPlayerTickPost(PlayerTickEvent.Post e) {
        underCape(e.getEntity());
        if (e.getEntity() instanceof ServerPlayer p && TRIPS.containsKey(p) && !advance(p, TRIPS.get(p))) {
            TRIPS.remove(p);
            LAST.remove(p);
        }
    }

    public static boolean clear(ServerPlayer p) {
        return DUST_FREE.getOrDefault(p, 0L) > p.level().getGameTime();
    }

    public static boolean sheltered(Player p, BlockPos at) {
        if (!(p instanceof ServerPlayer) || !p.isAlive() || p.isSpectator()) return false;
        for (Map.Entry<ServerPlayer, Trip> entry : TRIPS.entrySet()) {
            Trip t = entry.getValue();
            if (t.type.equals("oath_cabin") && t.world == p.level() && t.until > p.level().getGameTime()
                    && (entry.getKey() == p || p.getUUID().equals(t.companion) && entry.getKey().isAlliedTo(p)) && p.position().distanceToSqr(t.start) <= 4
                    && at.getCenter().distanceToSqr(t.start) <= 9) return true;
        }
        return false;
    }

    private static InteractionResult note(ServerPlayer p, String key) {
        p.sendSystemMessage(Component.translatable("cofire.gear." + key), true);
        return InteractionResult.SUCCESS;
    }

    private static boolean injured(ServerPlayer p) {
        return p.getHealth() < p.getMaxHealth();
    }

    private static InteractionResult fold(ServerPlayer owner, Trip cabin, ItemStack stack) {
        ServerLevel level = owner.level();
        if (level != cabin.world || owner.position().distanceToSqr(cabin.start) > 25) return note(owner, "near");
        if (!owner.isShiftKeyDown()) return note(owner, "fold_hint");
        AABB area = AABB.ofSize(cabin.start, 4, 4, 4);
        for (ServerPlayer player : level.players())
            if (player.isAlive() && !player.isSpectator() && player.position().distanceToSqr(cabin.start) <= 4)
                return note(owner, "occupied");
        if (!level.getEntitiesOfClass(ItemEntity.class, area.inflate(.25),
                item -> item.isAlive() && item.position().distanceToSqr(cabin.start) <= 4).isEmpty())
            return note(owner, "goods");
        BlockPos center = BlockPos.containing(cabin.start);
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-3, -3, -3), center.offset(3, 3, 3))) {
            if (pos.getCenter().distanceToSqr(cabin.start) > 9) continue;
            if (!level.hasChunkAt(pos)) return note(owner, "near");
            if (level.getBlockEntity(pos) instanceof DryingRack.Rack rack
                    && (rack.hasOutput() || !rack.remaining().isEmpty())) return note(owner, "sheets");
        }
        TRIPS.remove(owner);
        owner.getCooldowns().addCooldown(stack, 20);
        return note(owner, "folded");
    }

    static InteractionResult use(ServerPlayer p, ItemStack stack, String kind, int cost, int effect) {
        Trip active = TRIPS.get(p);
        if (active != null) {
            if (kind.equals("oath_cabin") && active.type.equals(kind)) return fold(p, active, stack);
            return note(p, "busy");
        }
        ServerLevel l = p.level();
        List<ServerPlayer> friends = l.players().stream().filter(t -> t != p && !t.isSpectator() && t.isAlive() && p.isAlliedTo(t)
                        && t.isShiftKeyDown() && p.hasLineOfSight(t) && t.distanceToSqr(p) <= 9)
                .sorted(Comparator.comparingDouble(p::distanceToSqr)).toList();
        UUID mate = null, patient = null, boatId = null;
        int duration = 0;
        switch (kind) {
            case "sky_anchor", "glass_skiff" -> {
                if (!(p.getVehicle() instanceof AbstractBoat boat) || boat.getControllingPassenger() != p || !boat.isInWater()
                        || boat instanceof Container) return note(p, "boat");
                if (kind.equals("sky_anchor")) {
                    if (l.isThundering() || boat.getDeltaMovement().horizontalDistanceSqr() > .0025)
                        return note(p, "still");
                    duration = 600;
                } else {
                    for (Entity rider : boat.getPassengers())
                        if (rider instanceof ServerPlayer q && q != p && p.isAlliedTo(q) && injured(q))
                            patient = q.getUUID();
                    if (patient == null || !downstream(boat, flow(boat))) return note(p, "current");
                    duration = 400;
                }
                boatId = boat.getUUID();
            }
            case "jade_litter" -> {
                for (ServerPlayer q : friends)
                    if (injured(q) && patient == null) patient = q.getUUID();
                    else if (mate == null) mate = q.getUUID();
                if (mate == null || patient == null || p.isPassenger()) return note(p, "team");
                duration = 200;
            }
            case "oath_cabin" -> {
                if (!p.onGround() || p.isPassenger()) return note(p, "ground");
                if (p.isShiftKeyDown()) return note(p, "no_cabin");
                if (!friends.isEmpty()) mate = friends.getFirst().getUUID();
                duration = 1200;
            }
            case "moth_coat" -> {
                if (!p.getOffhandItem().is(CofireItems.TRAVEL_MUD_LAMP.get())) return note(p, "lamp");
                duration = effect * 20;
            }
            case "ash_fan" -> {
            }
            default -> {
                return InteractionResult.PASS;
            }
        }
        if (!DailyAura.pay(p, cost)) return effect == 0 ? note(p, "qi_cost")
                : TravelGear.tell(p, "draw_cost", cost, TravelGear.Draw.available(p));
        switch (kind) {
            case "ash_fan" -> {
                for (ServerPlayer t : l.players()) {
                    Vec3 delta = t.position().subtract(p.position());
                    if (delta.lengthSqr() > effect * effect || t != p && (delta.normalize().dot(p.getLookAngle()) < .6 || !p.hasLineOfSight(t)))
                        continue;
                    DUST_FREE.put(t, l.getGameTime() + 100);
                    FieldRemedy.rinse(t);
                }
                for (int i = 1; i <= effect; i++) {
                    Vec3 at = p.getEyePosition().add(p.getLookAngle().scale(i));
                    l.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 3, .25, .18, .25, .02);
                }
            }
            case "moth_coat" -> p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, duration));
        }
        if (duration > 0)
            TRIPS.put(p, new Trip(l, kind, mate, patient, boatId,
                    kind.equals("glass_skiff") ? p.getVehicle().position() : p.position(), l.getGameTime() + duration, effect));
        p.getCooldowns().addCooldown(stack, kind.equals("oath_cabin") ? 10 : Math.max(100, duration));
        stack.hurtAndBreak(1, p, EquipmentSlot.MAINHAND);
        return effect == 0 ? note(p, kind) : TravelGear.tell(p, kind, effect);
    }

    static boolean dark(ServerPlayer p) {
        Trip trip = TRIPS.get(p);
        return trip != null && trip.type.equals("moth_coat");
    }

    private static boolean downstream(AbstractBoat boat, Vec3 flow) {
        Vec3 motion = boat.getDeltaMovement();
        return flow.horizontalDistanceSqr() >= .001 && motion.x * flow.x + motion.z * flow.z >= -.02;
    }

    private static Vec3 flow(AbstractBoat boat) {
        BlockPos at = boat.blockPosition();
        return boat.level().getFluidState(at).getFlow(boat.level(), at);
    }

    private static boolean advance(ServerPlayer p, Trip t) {
        ServerLevel l = p.level();
        if (l != t.world || !p.isAlive() || p.isSpectator() || l.getGameTime() >= t.until) return false;
        Player patient = t.patient == null ? null : l.getPlayerByUUID(t.patient);
        if (t.patient != null && (patient == null || !patient.isAlive() || !p.isAlliedTo(patient) || patient.isSpectator()))
            return false;
        if (t.boat != null) {
            if (!(p.getVehicle() instanceof AbstractBoat b) || !t.boat.equals(b.getUUID()) || b.getControllingPassenger() != p || !b.isInWater())
                return false;
            if (t.type.equals("sky_anchor")) {
                if (l.isThundering()) return false;
                if (b.getDeltaMovement().horizontalDistanceSqr() < .01) return true;
                b.setDeltaMovement(0, b.getDeltaMovement().y, 0);
                b.hurtMarked = true;
                return false;
            }
            Vec3 v = flow(b);
            double remaining = t.remaining - b.position().subtract(t.start).horizontalDistance();
            if (patient.getVehicle() != b || remaining <= 1e-6 || !downstream(b, v)) return false;
            TRIPS.put(p, new Trip(l, t.type, t.companion, t.patient, t.boat, b.position(), t.until, remaining));
            double speed = Math.min(.22, remaining / v.horizontalDistance());
            b.setDeltaMovement(v.x * speed, b.getDeltaMovement().y, v.z * speed);
            b.hurtMarked = true;
        } else if (t.type.equals("jade_litter")) {
            Player mate = l.getPlayerByUUID(t.companion);
            if (mate == null || !mate.isAlive() || mate.isSpectator() || !p.isAlliedTo(mate) || mate.distanceToSqr(p) > 16
                    || patient.isPassenger() || !patient.isShiftKeyDown() || patient.distanceToSqr(p) > 16
                    || !p.hasLineOfSight(patient) || Math.abs(patient.getY() - t.start.y) > 2) return false;
            if (p.tickCount % 4 != 0) return true;
            Steps previous = LAST.put(p, new Steps(p.position(), mate.position()));
            if (previous == null || t.until - l.getGameTime() > 180) return true;
            Vec3 a = p.position().subtract(previous.front);
            Vec3 b = mate.position().subtract(previous.back);
            if (a.horizontalDistanceSqr() < .0001 || b.horizontalDistanceSqr() < .0001 || a.x * b.x + a.z * b.z <= 0)
                return false;
            Vec3 move = p.position().lerp(mate.position(), .5).subtract(patient.position());
            if (move.lengthSqr() > 1) move = move.normalize();
            patient.setDeltaMovement(move.scale(.28));
            patient.hurtMarked = true;
        } else if (t.type.equals("oath_cabin") && p.tickCount % 10 == 0) {
            l.sendParticles(ParticleTypes.CLOUD, t.start.x, t.start.y + 2.3, t.start.z, 6, 1, .03, 1, 0);
        }
        return true;
    }
}
