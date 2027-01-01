package com.iafenvoy.cofire.item;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.neoforge.event.VanillaGameEvent;

/**
 * A replaceable spring stores its first audible footfall on the actual footwear.
 */
public final class StepSpring {
    private static final String START = "cofire:spring_start", OFFSET = "cofire:first_step";

    public StepSpring() {
    }

    private static void say(ServerPlayer player, String key, Object... args) {
        player.sendSystemMessage(Component.translatable("cofire.spring." + key, args), true);
    }

    private static boolean fitted(ItemStack feet) {
        return feet.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(START);
    }

    private static void read(ServerPlayer p, int value) {
        say(p, value == 0 ? "sync" : value < 0 ? "early" : "late", Math.abs(value));
    }

    static void use(ServerPlayer p, ItemStack feet) {
        Equippable equip = feet.get(DataComponents.EQUIPPABLE);
        if (equip == null || equip.slot() != EquipmentSlot.FEET) {
            say(p, "shoes");
            return;
        }
        if (p.isInWater()) {
            say(p, "dry");
            return;
        }
        ItemStack hand = p.getMainHandItem();
        if (fitted(feet)) {
            CompoundTag tag = feet.get(DataComponents.CUSTOM_DATA).copyTag();
            if (!hand.is(Items.CLOCK) || !p.isShiftKeyDown()) {
                if (tag.contains(OFFSET)) read(p, tag.getIntOr(OFFSET, 0));
                else say(p, "waiting");
                return;
            }
        } else {
            if (hand.is(Items.CLOCK)) {
                say(p, "empty");
                return;
            }
            hand.consume(1, p);
        }
        CustomData.update(DataComponents.CUSTOM_DATA, feet, t -> {
            t.putLong(START, p.level().getGameTime());
            t.remove(OFFSET);
        });
        say(p, "start");
    }

    public static void record(VanillaGameEvent event) {
        if (!event.getVanillaEvent().equals(GameEvent.STEP) || !(event.getCause() instanceof ServerPlayer p)
                || p.isInWater() || p.isSpectator()) return;
        ItemStack feet = p.getItemBySlot(EquipmentSlot.FEET);
        if (!fitted(feet)) return;
        CustomData data = feet.get(DataComponents.CUSTOM_DATA);
        if (data.contains(OFFSET)) return;
        long elapsed = p.level().getGameTime() - data.copyTag().getLongOr(START, 0L);
        int offset = Math.floorMod(elapsed + 10, 20) - 10;
        CustomData.update(DataComponents.CUSTOM_DATA, feet, t -> t.putInt(OFFSET, offset));
        read(p, offset);
    }

    static void tick(ServerPlayer p) {
        ItemStack feet = p.getItemBySlot(EquipmentSlot.FEET);
        if (!fitted(feet)) return;
        if (p.isInWater()) {
            CustomData.update(DataComponents.CUSTOM_DATA, feet, t -> {
                t.remove(START);
                t.remove(OFFSET);
            });
            say(p, "wet");
            return;
        }
        CustomData data = feet.get(DataComponents.CUSTOM_DATA);
        if (data.contains(OFFSET)) return;
        long elapsed = p.level().getGameTime() - data.copyTag().getLongOr(START, 0L);
        if (elapsed > 0 && elapsed <= 200 && elapsed % 20 == 0) {
            p.level().playSound(null, p.blockPosition(), SoundEvents.TRIPWIRE_CLICK_ON,
                    SoundSource.PLAYERS, .4F, 1.1F);
            say(p, "beat");
        }
    }
}
