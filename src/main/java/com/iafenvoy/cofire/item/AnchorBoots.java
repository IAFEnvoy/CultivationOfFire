package com.iafenvoy.cofire.item;

import com.iafenvoy.cofire.cultivation.DailyAura;
import com.iafenvoy.cofire.cultivation.RealmAccess;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.cofire.registry.tag.CofireRealmStageTags;
import com.iafenvoy.cofire.world.WorldAccess;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.ExplosionKnockbackEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Map;
import java.util.WeakHashMap;

public final class AnchorBoots {
    public AnchorBoots() {
    }

    private record Stance(Vec3 origin, long until, ItemStack pair, boolean balanced) {
    }

    private record Beat(BlockPos table, ResourceKey<Level> dimension, long start,
                        boolean airborne) {
    }

    private static final Map<ServerPlayer, Stance> STANCES = new WeakHashMap<>();
    private static final Map<ServerPlayer, Beat> BEATS = new WeakHashMap<>();
    private static final double LIMIT = .36;

    public static void onPlayerTickPost(PlayerTickEvent.Post e) {
        if (e.getEntity() instanceof ServerPlayer p) tick(p);
    }

    private static boolean active(ServerPlayer p) {
        Stance s = STANCES.get(p);
        if (s == null) return false;
        if (p.isAlive() && p.onGround() && p.level().getGameTime() < s.until && p.position().distanceToSqr(s.origin) <= (s.balanced ? .09 : .0144)
                && p.getItemBySlot(EquipmentSlot.FEET) == s.pair && !s.pair.isEmpty()) return true;
        STANCES.remove(p);
        return false;
    }

    public static void knock(LivingKnockBackEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !active(p)) return;
        double impulse = e.getStrength() * (1 - p.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
        Vec3 dir = new Vec3(e.getRatioX(), 0, e.getRatioZ()).normalize();
        if (impulse <= 0 || dir.lengthSqr() < .000001) return;
        double left = Math.max(0, impulse - LIMIT);
        Vec3 old = p.getDeltaMovement();
        e.setCanceled(true);
        p.setDeltaMovement(old.x / 2 - dir.x * left, Math.min(.4, old.y / 2 + impulse), old.z / 2 - dir.z * left);
        p.hurtMarked = true;
        STANCES.remove(p);
    }

    public static void blast(ExplosionKnockbackEvent e) {
        if (!(e.getAffectedEntity() instanceof ServerPlayer p) || !active(p)) return;
        Vec3 v = e.getKnockbackVelocity();
        if (v.y > .12) {
            STANCES.remove(p);
            return;
        }
        if (v.horizontalDistance() > 0) {
            double k = Math.max(0, 1 - LIMIT / v.horizontalDistance());
            e.setKnockbackVelocity(v.multiply(k, 1, k));
            STANCES.remove(p);
        }
    }

    private static void say(ServerPlayer p, String key) {
        p.sendSystemMessage(Component.translatable("cofire.step." + key), true);
    }

    public static void use(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer p)
                || p.isSpectator() || !p.isAlive()) return;
        BlockPos pos = event.getPos();
        ServerLevel level = p.level();
        ItemStack feet = p.getItemBySlot(EquipmentSlot.FEET);
        boolean brace = p.isShiftKeyDown() && p.getMainHandItem().isEmpty() && feet.is(CofireItems.ARMS_ANCHOR_BOOTS.get())
                && pos.equals(p.blockPosition().below());
        boolean wind = level.getBlockState(pos).is(Blocks.SMITHING_TABLE) && p.getMainHandItem().is(CofireItems.HERB_ECHO.get())
                && p.getOffhandItem().is(CofireItems.COIL.get());
        boolean socket = level.getBlockState(pos).is(Blocks.SMITHING_TABLE) && p.getOffhandItem().isEmpty()
                && (p.getMainHandItem().is(CofireItems.STRIDE_CORE.get()) || p.getMainHandItem().is(Items.CLOCK));
        if (!brace && !wind && !socket) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!WorldAccess.allows(level, p, pos, FormationProtection.Action.INTERACT))
            return;
        if (socket) {
            StepSpring.use(p, feet);
            return;
        }
        if (wind) {
            if (!materials(p)) {
                say(p, "tools");
                return;
            }
            BEATS.put(p, new Beat(pos, level.dimension(), level.getGameTime(), false));
            say(p, "jump");
            return;
        }
        if (!RealmAccess.matches(p, CofireRealmStageTags.ANCHOR_BOOTS)) {
            say(p, "realm");
            return;
        }
        if (!p.onGround() || p.getCooldowns().isOnCooldown(feet) || !DailyAura.pay(p, 2)) {
            say(p, "rest");
            return;
        }
        p.getCooldowns().addCooldown(feet, 280);
        feet.hurtAndBreak(1, p, EquipmentSlot.FEET);
        boolean balanced = p.getOffhandItem().is(CofireItems.FIND_STEP_JADE.get()) && !feet.isEmpty();
        if (balanced) p.getOffhandItem().consume(1, p);
        STANCES.put(p, new Stance(p.position(), level.getGameTime() + 40, feet, balanced));
        say(p, balanced ? "balanced" : "brace");
    }

    private static ItemStack shears(ServerPlayer p) {
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(Items.SHEARS)) return inv.getItem(i);
        return null;
    }

    private static boolean materials(ServerPlayer p) {
        return p.getInventory().contains(CofireItems.SIGNAL_TAB.get().getDefaultInstance())
                && shears(p) != null;
    }

    private static void tick(ServerPlayer p) {
        StepSpring.tick(p);
        active(p);
        Beat beat = BEATS.get(p);
        if (beat == null) return;
        ServerLevel level = p.level();
        BlockPos at = beat.table;
        long age = level.getGameTime() - beat.start;
        if (!p.isAlive() || p.isSpectator() || age < 0 || age > 200 || !level.dimension().equals(beat.dimension) || p.position().distanceToSqr(at.getCenter()) > 16
                || !level.getBlockState(at).is(Blocks.SMITHING_TABLE) || !p.getMainHandItem().is(CofireItems.HERB_ECHO.get())
                || !p.getOffhandItem().is(CofireItems.COIL.get()) || !materials(p)) {
            BEATS.remove(p);
            return;
        }
        if (age % 20 == 8) say(p, "cue");
        if (age % 20 == 0) level.playSound(null, at, SoundEvents.TRIPWIRE_CLICK_ON,
                SoundSource.BLOCKS, .7F, 1.25F);
        if (!p.onGround()) {
            if (!beat.airborne) BEATS.put(p, new Beat(at, beat.dimension, beat.start, true));
            return;
        }
        if (!beat.airborne) return;
        BEATS.put(p, new Beat(at, beat.dimension, beat.start, false));
        if (Math.abs((age + 10) % 20 - 10) > 3) {
            say(p, "miss");
            return;
        }
        BEATS.remove(p);
        if (!WorldAccess.allows(level, p, at, FormationProtection.Action.INTERACT))
            return;
        if (!DailyAura.pay(p, 8)) {
            say(p, "qi");
            return;
        }
        Inventory inv = p.getInventory();
        inv.getItem(inv.findSlotMatchingItem(CofireItems.SIGNAL_TAB.get().getDefaultInstance())).consume(1, p);
        shears(p).hurtAndBreak(1, level, p, item -> {
        });
        p.getMainHandItem().consume(1, p);
        p.getOffhandItem().consume(1, p);
        ItemStack result = CofireItems.STRIDE_CORE.get().getDefaultInstance();
        inv.placeItemBackInInventory(result, false);
        say(p, "spring");
    }
}
