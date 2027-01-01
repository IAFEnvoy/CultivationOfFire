package com.iafenvoy.cofire.crafting;

import com.iafenvoy.cofire.item.PaperItem;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;

/**
 * One vanilla use per cell transition. Releasing the key always lifts the brush.
 */
public final class InkDrag {
    private record Stroke(BlockPos table, Item item, int slot, char sample) {
    }

    private static Stroke last;
    private static boolean lifted;

    private static Stroke sample(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.gameMode == null || mc.screen != null || mc.isPaused()
                || mc.player.isShiftKeyDown() || mc.player.isSpectator() || mc.player.isUsingItem()
                || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK
                || hit.getDirection() != Direction.UP) return null;
        BlockPos pos = ScriptDesk.center(mc.level, hit.getBlockPos());
        if (pos == null) return null;
        int grid = 3;
        ItemStack held = mc.player.getMainHandItem();
        if (mc.level.getBlockEntity(pos) instanceof ScriptDesk.Desk desk) {
            if (!held.isEmpty()) return null;
            held = desk.sheet();
            grid = desk.grid();
        }
        if (!(held.getItem() instanceof PaperItem item)) return null;
        double u = hit.getLocation().x - pos.getX(), v = hit.getLocation().z - pos.getZ();
        if (ScriptDesk.limit(mc.level.getBlockState(pos)) > 3) {
            u = (u + 1) / 3;
            v = (v + 1) / 3;
        }
        char cell = ScriptGrid.node(u, v, grid);
        return new Stroke(pos, item, mc.player.getInventory().getSelectedSlot(), ScriptPattern.outward(cell, u, v) ? '^' : cell);
    }

    public static void press(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isUseItem() || event.getHand() != InteractionHand.MAIN_HAND) return;
        Minecraft mc = Minecraft.getInstance();
        if (!mc.options.keyUse.isDown()) return;
        if (last != null) {
            event.setCanceled(true);
            event.setSwingHand(false);
        } else last = sample(mc);
    }

    public static void drag(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!mc.options.keyUse.isDown() || mc.player == null || mc.level == null) {
            last = null;
            lifted = false;
            return;
        }
        if (last == null || lifted) return;
        Stroke next = sample(mc);
        if (next == null || !next.table.equals(last.table) || next.item != last.item || next.slot != last.slot) {
            lifted = true;
            return;
        }
        if (next.sample == last.sample) return;
        last = next;
        mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, (BlockHitResult) mc.hitResult);
    }
}
