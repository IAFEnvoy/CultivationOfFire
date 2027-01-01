package com.iafenvoy.cofire.item;

import com.iafenvoy.cofire.crafting.CraftTools;
import com.iafenvoy.cofire.registry.CofireControlEffects;
import com.iafenvoy.cofire.registry.CofireItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.NonNull;

import java.util.UUID;
import java.util.WeakHashMap;

public final class FieldRemedy extends Item {
    private static final String DRY = "cofire:dry_until";
    private static final String WARM = "cofire:warm", REST = "cofire:rest", ROUTE = "cofire:rain_route",
            BOAT = "cofire:rain_boat", COAT = "cofire:paper_coat";

    private static final class Condition {
        long ankle, cut, cold, dust;
        boolean crossing;
    }

    private static final WeakHashMap<ServerPlayer, Condition> CURRENT = new WeakHashMap<>();

    private static Condition state(ServerPlayer p) {
        return CURRENT.computeIfAbsent(p, k -> new Condition());
    }

    private static void tell(ServerPlayer p, String key) {
        p.sendSystemMessage(Component.translatable("cofire.remedy." + key), true);
    }

    private final int kind;

    public FieldRemedy(Properties props, int kind) {
        super(props);
        this.kind = kind;
    }

    public static boolean bleeding(ServerPlayer p) {
        return state(p).cut > p.level().getGameTime();
    }

    public static void stopBleeding(ServerPlayer p) {
        state(p).cut = 0;
    }

    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent e) {
        CURRENT.remove(e.getEntity());
    }

    public static void onEntityMount(EntityMountEvent e) {
        if (!(e.getEntityMounting() instanceof ServerPlayer p) || !(e.getEntityBeingMounted() instanceof AbstractBoat))
            return;
        CompoundTag data = p.getPersistentData();
        data.remove(ROUTE);
        data.remove(BOAT);
        Condition prior = CURRENT.get(p);
        if (prior != null) prior.crossing = false;
    }

    public static void onLivingDamagePost(LivingDamageEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isAlive() || p.isCreative() || e.getHealthDamage() <= 0)
            return;
        long now = p.level().getGameTime();
        if (e.getSource().is(DamageTypeTags.IS_FALL) && e.getHealthDamage() >= 4) {
            state(p).ankle = now + 600;
            tell(p, "ankle");
        }
        if (e.getSource().is(DamageTypeTags.IS_PROJECTILE) && e.getHealthDamage() <= 5) {
            state(p).cut = now + 240;
            tell(p, "cut");
        }
    }

    public static void onPlayerTickPost(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isAlive()) return;
        CompoundTag data = p.getPersistentData();
        int rest = data.getIntOr(REST, 0);
        if (rest == 1 && p.isSleeping()) data.putInt(REST, 2);
        if (rest == 2 && !p.isSleeping()) data.remove(REST);
        if (data.contains(ROUTE) && !data.getStringOr(BOAT, "").equals(route(p))) {
            data.remove(ROUTE);
            data.remove(BOAT);
        }
        if (p.isCreative() || p.isSpectator()) return;
        if (!(p.getVehicle() instanceof AbstractBoat)) {
            Condition prior = CURRENT.get(p);
            if (prior != null) prior.crossing = false;
        }
        if (p.tickCount % 20 != 0) return;
        ServerLevel level = p.level();
        long now = level.getGameTime();
        Condition c = state(p);
        if (c.ankle > now && p.isSprinting()) p.setSprinting(false);
        if (c.cut > now && p.tickCount % 80 == 0 && p.getHealth() > 2)
            p.hurtServer(level, level.damageSources().generic(), 1);
        if (!(p.getVehicle() instanceof AbstractBoat boat) || !boat.isInWater()) {
            c.crossing = false;
            return;
        }
        if (c.crossing || !level.getBiome(p.blockPosition()).value().coldEnoughToSnow(p.blockPosition(), level.getSeaLevel()))
            return;
        c.crossing = true;
        if (data.getBooleanOr(WARM, false)) {
            data.remove(WARM);
            tell(p, "safe");
            return;
        }
        c.cold = now + 400;
        tell(p, "cold");
    }

    public static void onPlayerTickPre(PlayerTickEvent.Pre e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.isCreative() || p.isSpectator()) return;
        Condition c = CURRENT.get(p);
        if (c == null) return;
        long now = p.level().getGameTime();
        if (c.ankle > now && p.isSprinting()) p.setSprinting(false);
        if (c.cold > now && p.tickCount % 40 == 0) p.causeFoodExhaustion(.5f);
    }

    public static void noise(ServerPlayer caller) {

        for (ServerPlayer p : caller.level().players()) {
            if (!p.isSleeping() || p.hasEffect(CofireControlEffects.SILENCE) || p.distanceToSqr(caller) > 256 || !caller.isAlliedTo(p))
                continue;
            if (p.getPersistentData().contains(REST)) {
                p.getPersistentData().remove(REST);
                continue;
            }
            p.stopSleepInBed(true, true);
            tell(p, "noise");
        }
    }

    static boolean rinse(ServerPlayer p) {
        Condition c = state(p);
        long now = p.level().getGameTime();
        MobEffectInstance effect = p.getEffect(MobEffects.BLINDNESS);
        if (c.dust <= now || effect == null || effect.getAmplifier() != 0 || effect.getDuration() > c.dust - now + 1)
            return false;
        c.dust = 0;
        return p.removeEffect(MobEffects.BLINDNESS);
    }

    public static void dust(ServerPlayer p) {
        if (TravelParty.clear(p) || CraftTools.DustMask.filter(p)) return;
        if (p.hasEffect(MobEffects.BLINDNESS)) return;
        state(p).dust = p.level().getGameTime() + 40;
        p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40));
    }

    private static String route(ServerPlayer p) {
        if (p.getVehicle() instanceof AbstractBoat boat) return boat.getStringUUID();
        return p.level().isRaining() ? "rain" : "";
    }

    // Bind a prepared sheet only on its first exposed stroke. A stale mark cannot renew itself.
    static boolean protectedPaper(ItemStack paper, Player player, boolean writing) {
        if (!(player instanceof ServerPlayer p)) return false;
        CompoundTag tag = paper.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (tag.getLongOr(DRY, 0) > p.level().getGameTime()) return true;
        String coat = tag.getStringOr(COAT, "");
        if (coat.isEmpty()) return false;
        CompoundTag data = p.getPersistentData();
        String current = route(p);
        if (!coat.equals("ready")) return coat.equals(data.getStringOr(ROUTE, ""))
                && current.equals(data.getStringOr(BOAT, ""));
        if (!writing) return true;
        if (current.isEmpty()) return false;
        if (!current.equals(data.getStringOr(BOAT, "")) || !data.contains(ROUTE)) {
            data.putString(BOAT, current);
            data.putString(ROUTE, UUID.randomUUID().toString());
        }
        CustomData.update(DataComponents.CUSTOM_DATA, paper, t -> t.putString(COAT, data.getStringOr(ROUTE, "")));
        return true;
    }

    @Override
    public @NonNull InteractionResult interactLivingEntity(@NonNull ItemStack stack, @NonNull Player user, @NonNull LivingEntity target, @NonNull InteractionHand hand) {
        if (this.kind != 7 || hand != InteractionHand.MAIN_HAND || !target.isSleeping() || !user.isAlliedTo(target))
            return InteractionResult.PASS;
        if (user instanceof ServerPlayer p && !p.isSpectator() && p.hasLineOfSight(target)) {
            if (target instanceof ServerPlayer sleeper) sleeper.stopSleepInBed(true, true);
            else target.stopSleeping();
            stack.consume(1, p);
            tell(p, "awake");
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public @NonNull InteractionResult use(@NonNull Level level, @NonNull Player user, @NonNull InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(user instanceof ServerPlayer p) || !p.isAlive() || p.isSpectator()) return InteractionResult.FAIL;
        long now = level.getGameTime();
        Condition c = state(p);
        ItemStack paper = p.getOffhandItem();
        boolean applied = switch (this.kind) {
            case 0 -> {
                if (c.ankle <= now) yield false;
                c.ankle = 0;
                yield true;
            }
            case 2 -> {
                if (c.cold > now) c.cold = 0;
                else if (!p.getPersistentData().contains(WARM)) p.getPersistentData().putBoolean(WARM, true);
                else yield false;
                yield true;
            }
            case 3 -> {
                if (p.getPersistentData().contains(REST)) yield false;
                p.getPersistentData().putInt(REST, 1);
                yield true;
            }
            case 4 -> {
                if (!(paper.is(CofireItems.PAPER.get()) || paper.is(CofireItems.SILK_INK.get())
                        || paper.is(CofireItems.TRACING.get())) || protectedPaper(paper, p, false)) yield false;
                CustomData.update(DataComponents.CUSTOM_DATA, paper, t -> {
                    t.remove(DRY);
                    t.putString(COAT, "ready");
                });
                yield true;
            }
            case 5 -> rinse(p);
            case 6 -> {
                if (c.cut <= now) yield false;
                c.cut = 0;
                yield true;
            }
            default -> false;
        };
        tell(p, (applied ? "used." : "need.") + this.kind);
        if (!applied) return InteractionResult.FAIL;
        p.getMainHandItem().consume(1, p);
        return InteractionResult.SUCCESS;
    }
}
