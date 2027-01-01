package com.iafenvoy.cofire.forge;

import com.iafenvoy.cofire.crafting.Workshop;
import com.iafenvoy.cofire.cultivation.DailyAura;
import com.iafenvoy.cofire.registry.CofireItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;

import java.util.UUID;

final class BootFitting {
    private static final String READY = "cofire:boot_ready", STATE = "cofire:boot_state";
    private static final int SEATED = 0, CLAMPED = 1, PRESSED = 2, FAILED = 3;

    private static boolean hint(ServerPlayer p, String key, Object... args) {
        p.sendSystemMessage(Component.translatable("cofire.step." + key, args), true);
        return true;
    }

    private static void save(ItemStack pair, long ready, int phase, int repairs) {
        CustomData.update(DataComponents.CUSTOM_DATA, pair, t -> {
            t.putLong(READY, ready);
            t.putIntArray(STATE, new int[]{phase, repairs});
        });
    }

    static int liningSlot(Player player) {
        Inventory inventory = player.getInventory();
        int slot = inventory.findSlotMatchingItem(CofireItems.LINING_HIDE.get().getDefaultInstance());
        return slot >= 0 ? slot : inventory.findSlotMatchingItem(CofireItems.HIDE.get().getDefaultInstance());
    }

    static boolean strike(Player user, BlockHitResult hit) {
        if (!(user instanceof ServerPlayer p)) return false;
        ItemStack hand = p.getMainHandItem();
        long now = p.level().getGameTime();
        double z = hit.getLocation().z - hit.getBlockPos().getZ();
        if (!hand.is(CofireItems.BOOT_BLANK.get())) {
            if (!hand.is(CofireItems.STRIDE_CORE.get()) || !p.getOffhandItem().is(CofireItems.ORE_RING.get()))
                return false;
            if (z <= 2.0 / 3) return hint(p, "start");
            Inventory inv = p.getInventory();
            int slot = liningSlot(p);
            if (slot < 0) return hint(p, "lining");
            if (!DailyAura.pay(p, 15)) return hint(p, "seal");
            hand.consume(1, p);
            p.getOffhandItem().consume(1, p);
            inv.getItem(slot).consume(1, p);
            ItemStack blank = CofireItems.BOOT_BLANK.get().getDefaultInstance();
            save(blank, now + 2060, SEATED, 0);
            inv.placeItemBackInInventory(blank, false);
            return hint(p, "seat");
        }
        CompoundTag tag = hand.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        long ready = tag.getLongOr(READY, -1);
        int[] state = tag.getIntArray(STATE).orElse(null);
        if (ready < 0 || state == null || state.length != 2 || state[0] < 0 || state[0] > FAILED
                || state[1] < 0 || state[1] > 2) return hint(p, "empty");
        int phase = state[0], repairs = state[1];
        if (now < ready) {
            if (phase == PRESSED) return hint(p, "early");
            return hint(p, "wait", (ready - now + 19) / 20);
        }
        if (phase == FAILED) {
            if (z <= 2.0 / 3) return hint(p, "false_fit");
            if (repairs == 2) return hint(p, "empty");
            int slot = liningSlot(p);
            if (slot < 0) return hint(p, "lining");
            p.getInventory().getItem(slot).consume(1, p);
            save(hand, now + 210, SEATED, repairs + 1);
            return hint(p, "repair", repairs + 1);
        }
        if (z > 2.0 / 3) return hint(p, phase == PRESSED ? "lift" : phase == CLAMPED ? "locked" : "center");
        if (z >= 1.0 / 3) {
            if (phase == PRESSED) return hint(p, "lift");
            save(hand, now + 40, PRESSED, repairs);
            // Preserve a trapped forefoot through the pressure test.
            CustomData.update(DataComponents.CUSTOM_DATA, hand, t -> t.putBoolean("cofire:toe_locked", phase == CLAMPED));
            return hint(p, "press");
        }
        if (phase != PRESSED) {
            save(hand, now, CLAMPED, repairs);
            return hint(p, "locked");
        }
        boolean passed = !tag.getBooleanOr("cofire:toe_locked", false);
        if (!passed && repairs < 2) {
            save(hand, now, FAILED, repairs);
            return hint(p, "false_fit");
        }
        ItemStack pair = (passed ? CofireItems.ARMS_ANCHOR_BOOTS : CofireItems.SCRAP).get().getDefaultInstance();
        if (passed) ForgeQuality.assessed(p, pair, repairs, 0);
        p.setItemInHand(InteractionHand.MAIN_HAND, pair);
        Workshop.finish(new UseOnContext(p, InteractionHand.MAIN_HAND, hit), Workshop.Craft.FORGING, UUID.randomUUID(), pair, passed);
        return hint(p, passed ? "done" : "ruined");
    }
}
