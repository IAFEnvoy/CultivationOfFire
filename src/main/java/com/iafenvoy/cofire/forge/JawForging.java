package com.iafenvoy.cofire.forge;

import com.iafenvoy.cofire.registry.CofireItems;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;

import java.util.UUID;

/**
 * Heat above ambient. Both jaws lose one unit per second between strikes.
 */
final class JawForging {
    private UUID smith;
    private long last, touched;
    private int west, east;
    private boolean returned;

    void reset() {
        this.smith = null;
        this.west = this.east = 0;
        this.returned = false;
    }

    private boolean hint(Player player, String key, Object... args) {
        player.sendSystemMessage(Component.translatable(key, args));
        return true;
    }

    boolean strike(Player p, BlockHitResult hit, boolean hot) {
        ItemStack iron = p.getMainHandItem();
        ItemStack glaze = p.getOffhandItem();
        if (!iron.is(CofireItems.IRON.get()) || !glaze.is(CofireItems.SALT_GLAZE.get())) return false;
        long now = p.level().getGameTime();
        if (this.smith != null && (now < this.last || now - this.touched >= 600)) this.reset();
        if (this.smith != null && !this.smith.equals(p.getUUID())) return this.hint(p, "cofire.bench.busy");
        int coil = p.getInventory().findSlotMatchingItem(CofireItems.COIL.get().getDefaultInstance());
        if (coil < 0) return this.hint(p, "cofire.jaws.coil");
        if (!hot) {
            this.reset();
            return this.hint(p, "cofire.temper.fire");
        }
        if (this.smith == null) {
            this.smith = p.getUUID();
            this.last = now;
        }
        this.touched = now;
        int loss = (int) ((now - this.last) / 20);
        this.last += 20L * loss;
        this.west = Math.max(0, this.west - loss);
        this.east = Math.max(0, this.east - loss);
        double x = hit.getLocation().x - hit.getBlockPos().getX();
        if (x < 0 || x > 1) return true;
        if (x < 1.0 / 3) this.west += 40;
        else if (x > 2.0 / 3) this.east += 40;
        else {
            int high = this.returned ? this.east : this.west, low = this.returned ? this.west : this.east;
            if (high >= 65 && high <= 80 && low >= 25 && low <= 40) {
                p.level().playSound(null, hit.getBlockPos(), SoundEvents.ANVIL_USE, SoundSource.BLOCKS, .6F, this.returned ? 1.6F : 1F);
                if (!this.returned) {
                    this.returned = true;
                    this.west = this.east = 0;
                    this.last = now;
                    return this.hint(p, "cofire.jaws.reverse");
                }
                this.reset();
                iron.consume(1, p);
                glaze.consume(1, p);
                p.getInventory().getItem(coil).consume(1, p);
                ItemStack tool = CofireItems.SPLIT_TONGS.get().getDefaultInstance();
                p.getInventory().placeItemBackInInventory(tool, false);
                return this.hint(p, "cofire.jaws.done");
            }
        }
        if (this.west > 80 || this.east > 80) {
            this.west = this.east = 0;
            return this.hint(p, "cofire.jaws.over");
        }
        return this.hint(p, this.returned ? "cofire.jaws.east" : "cofire.jaws.west", this.west, this.east);
    }
}
