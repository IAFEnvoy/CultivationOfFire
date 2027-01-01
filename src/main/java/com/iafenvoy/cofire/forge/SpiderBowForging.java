package com.iafenvoy.cofire.forge;

import com.iafenvoy.cofire.crafting.Workshop;
import com.iafenvoy.cofire.cultivation.DailyAura;
import com.iafenvoy.cofire.registry.CofireItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * Only the silver ear goes into the fire. Wood and cord stay cold until stringing.
 */
final class SpiderBowForging {
    private UUID smith;
    private Forge ear;
    private long advanced, expires;
    private int seconds, left, right, corrections;
    private int repairs;
    private long repairUntil;
    private boolean strung, drawn;

    void reset() {
        this.smith = null;
    }

    void tick(Level level, BlockPos pos) {
        if (this.smith == null) return;
        long now = level.getGameTime();
        if (now >= this.expires || this.seconds < 5 && !FreeForge.hot(level.getBlockState(pos.below()))) {
            this.reset();
            return;
        }
        while (this.seconds < 16 && this.advanced + 20 <= now) {
            this.advanced += 20;
            if (this.seconds < 5) {
                this.ear = this.ear.second(Forge.Zone.ALL, Forge.Wind.HIGH, 4, 560);
                if (this.seconds == 4 && (this.ear.coldest() < 420 || this.ear.peak() > 560)) {
                    this.reset();
                    return;
                }
            } else this.ear = this.ear.cool(Forge.Medium.AIR);
            this.seconds++;
        }
    }

    private boolean tell(Player p, String key, Object... values) {
        p.sendSystemMessage(Component.translatable("cofire.stringing." + key, values));
        return true;
    }

    boolean strike(Player p, BlockHitResult hit, boolean hot) {
        ItemStack silver = p.getMainHandItem();
        ItemStack wood = p.getOffhandItem();
        if (!silver.is(CofireItems.ORE_SPRING.get()) || !wood.is(CofireItems.TIMBER.get())) return false;
        Level world = p.level();
        this.tick(world, hit.getBlockPos());
        if (this.smith != null && !this.smith.equals(p.getUUID())) return this.tell(p, "busy");
        Inventory inv = p.getInventory();
        int cord = inv.findSlotMatchingItem(CofireItems.BEAST_SPIDER_B.get().getDefaultInstance());
        if (cord < 0 || !inv.contains(CofireItems.SPLIT_TONGS.get().getDefaultInstance())) return this.tell(p, "tools");
        Vec3 local = hit.getLocation().subtract(Vec3.atLowerCornerOf(hit.getBlockPos()));
        int x = Math.clamp((int) (local.x * 3), 0, 2), z = Math.clamp((int) (local.z * 3), 0, 2);
        long now = world.getGameTime();
        if (this.smith == null) {
            int fuel = inv.findSlotMatchingItem(Items.CHARCOAL.getDefaultInstance());
            if (!hot || fuel < 0 || x != 1 || z != 1) return this.tell(p, "start");
            inv.getItem(fuel).consume(1, p);
            this.smith = p.getUUID();
            this.ear = new Forge(20, 6, 6, 0, 0, 1, 0, 0, false, false);
            this.advanced = now;
            this.expires = now + 1520;
            this.seconds = this.repairs = this.corrections = 0;
            this.repairUntil = 0;
            this.strung = this.drawn = false;
            return this.tell(p, "heat");
        }
        if (this.seconds < 16 || this.ear.peak() >= 60) return this.tell(p, "wait", this.ear.peak(), 16 - this.seconds);
        if (now < this.repairUntil) return this.tell(p, "repair", (this.repairUntil - now + 19) / 20);
        if (!this.strung) {
            if (x != 1 || z != 0) return this.tell(p, "mount");
            this.strung = true;

            this.left = 2;
            this.right = 4;
            this.expires = now + 1200;
            return this.tell(p, "adjust", this.left, this.right);
        } else if (x != 1 && z != 1) {
            int delta = z == 0 ? 1 : -1;
            if (delta < 0 && (x == 0 ? this.left : this.right) > 0) this.corrections++;
            if (x == 0) this.left = Math.max(0, this.left + delta);
            else this.right = Math.max(0, this.right + delta);
            this.drawn = false;
            if (Math.max(this.left, this.right) > 7) {
                inv.getItem(cord).consume(1, p);
                this.reset();
                world.playSound(null, hit.getBlockPos(), SoundEvents.ITEM_BREAK.value(), SoundSource.BLOCKS, .65F, 1.15F);
                return this.tell(p, "snap");
            }
            float pitch = x == 0 ? .55F + this.left * .075F : 1.2F + this.right * .075F;
            world.playSound(null, hit.getBlockPos(), SoundEvents.TRIPWIRE_CLICK_ON, SoundSource.BLOCKS, .55F, pitch);
        } else if (x == 1 && z == 1) {
            int offset = Math.abs(this.left - this.right);
            this.drawn = this.left == 5 && this.right == 5;
            if (offset > 1) {
                inv.getItem(cord).consume(1, p);
                if (this.repairs >= 2) {
                    this.reset();
                    return this.tell(p, "failed");
                }
                this.repairs++;
                this.strung = false;
                this.repairUntil = now + 180;
                this.expires = this.repairUntil + 1200;
                return this.tell(p, "repair", 9);
            }
            if (!this.drawn) return this.tell(p, "adjust", this.left, this.right);
            this.expires = now + 1200;
            return this.tell(p, "ready");
        } else if (x == 1 && z == 2 && this.drawn) {
            if (!DailyAura.pay(p, 12)) return this.tell(p, "cost");
            silver.consume(1, p);
            wood.consume(1, p);
            inv.getItem(cord).consume(1, p);
            ItemStack result = CofireItems.ARMS_SPIDER_BOW.get().getDefaultInstance();
            CustomData.update(DataComponents.CUSTOM_DATA, result, t -> t.putIntArray("cofire:stringing", new int[]{this.left, this.right, this.ear.peak()}));
            ForgeQuality.assessed(p, result, this.corrections + this.repairs, 0);
            Workshop.finish(new UseOnContext(p, InteractionHand.MAIN_HAND, hit), Workshop.Craft.FORGING, UUID.randomUUID(), result, true);
            this.reset();
            inv.placeItemBackInInventory(result, false);
            return this.tell(p, "done");
        }
        this.expires = now + 1200;
        String key = this.left == 5 && this.right == 5 ? (this.drawn ? "seal_hint" : "draw_hint") : "tension";
        MutableComponent message = Component.translatable("cofire.stringing." + key, this.left, this.right);
        if (p instanceof ServerPlayer smithPlayer) smithPlayer.sendSystemMessage(message, true);
        else p.sendSystemMessage(message);
        return true;
    }
}
