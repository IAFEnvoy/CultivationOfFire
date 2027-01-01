package com.iafenvoy.cofire.forge;

import com.iafenvoy.cofire.crafting.Workshop;
import com.iafenvoy.cofire.cultivation.DailyAura;
import com.iafenvoy.cofire.registry.CofireItems;
import net.minecraft.core.BlockPos;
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

final class PagodaFitting {
    private static final String CORE = "cofire:pagoda_core", READY = "cofire:pagoda_ready";

    private static boolean hint(ServerPlayer p, String key, Object... args) {
        p.sendSystemMessage(Component.translatable("cofire.pagoda." + key, args), true);
        return true;
    }

    private static void save(ItemStack stack, long ready, int column, int layer, int mistakes, int repairs) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, t -> {
            t.putLong(READY, ready);
            t.putIntArray(CORE, new int[]{column, layer, mistakes, repairs});
        });
    }

    static boolean strike(Player user, BlockHitResult hit) {
        if (!(user instanceof ServerPlayer p)) return false;
        ItemStack hand = p.getMainHandItem();
        boolean blank = hand.is(CofireItems.PAGODA_BLANK.get());
        if (!blank && !(hand.is(CofireItems.STRIDE_CORE.get()) && p.getOffhandItem().is(CofireItems.ORE_HOLLOW.get())))
            return false;
        long now = p.level().getGameTime();
        BlockPos at = hit.getBlockPos();
        int x = Math.clamp((int) ((hit.getLocation().x - at.getX()) * 3), 0, 2);
        int z = Math.clamp((int) ((hit.getLocation().z - at.getZ()) * 3), 0, 2);
        if (!blank) {
            if (z != 2) return hint(p, "start");
            Inventory inv = p.getInventory();
            int slot = inv.findSlotMatchingItem(CofireItems.ORE_ROOT.get().getDefaultInstance());
            if (slot < 0) return hint(p, "jade");
            if (!DailyAura.pay(p, 17)) return hint(p, "cost");
            hand.consume(1, p);
            p.getOffhandItem().consume(1, p);
            inv.getItem(slot).consume(1, p);
            ItemStack core = CofireItems.PAGODA_BLANK.get().getDefaultInstance();
            save(core, now + 800, x, 1, 0, 0);
            inv.placeItemBackInInventory(core, false);
            return hint(p, "seat", 1);
        }
        CompoundTag tag = hand.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        int[] data = tag.getIntArray(CORE).orElse(null);
        long ready = tag.getLongOr(READY, -1);
        if (data == null || data.length != 4 || ready < 0 || data[0] < 0 || data[0] > 2 || data[1] < 1 || data[1] > 3
                || data[2] < 0 || data[3] < 0 || data[3] > 2) return hint(p, "empty");
        int column = data[0], layer = data[1], mistakes = data[2], repairs = data[3];
        if (now < ready) return hint(p, repairs == 0 ? "wait" : "repair", (ready - now + 19) / 20);
        if (layer < 3) {
            if (x != column || z != 2 - layer) {
                if (z == 2 - layer) save(hand, ready, column, layer, Math.min(13, mistakes + 1), 0);
                return hint(p, "align", column + 1, layer + 1);
            }
            save(hand, now + 800, column, layer + 1, mistakes, 0);
            return hint(p, "seat", layer + 1);
        }
        if (z != 1) return hint(p, "seal", column + 1);
        if (x != column && repairs < 2) {
            save(hand, now + 240, column, layer, mistakes, repairs + 1);
            return hint(p, "offset", repairs + 1, column + 1);
        }
        boolean passed = x == column;
        ItemStack result = (passed ? CofireItems.ARMS_MIND_PAGODA : CofireItems.SCRAP).get().getDefaultInstance();
        if (passed) ForgeQuality.assessed(p, result, mistakes + repairs, 0);
        p.setItemInHand(InteractionHand.MAIN_HAND, result);
        Workshop.finish(new UseOnContext(p, InteractionHand.MAIN_HAND, hit), Workshop.Craft.FORGING, UUID.randomUUID(), result, passed);
        return hint(p, passed ? "done" : "ruined");
    }
}
