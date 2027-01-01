package com.iafenvoy.cofire.forge;

import com.iafenvoy.cofire.crafting.Workshop;
import com.iafenvoy.cofire.cultivation.DailyAura;
import com.iafenvoy.cofire.registry.CofireItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;

import java.util.UUID;

final class ChimeFitting {
    private static final String READY = "cofire:polished", RING = "cofire:ring", TRIAL = "cofire:chime_trial";
    private long ready, ring = -1;
    private int count, min = 6, max, corrections, deviations;
    private boolean adjust;

    private void save(ItemStack blank) {
        CustomData.update(DataComponents.CUSTOM_DATA, blank, t -> {
            t.putLong(READY, this.ready);
            t.putLong(RING, this.ring);
            t.putIntArray(TRIAL, new int[]{this.count, this.min, this.max, this.corrections, this.deviations, this.adjust ? 1 : 0});
        });
    }

    private boolean read(ItemStack blank) {
        CompoundTag tag = blank.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        int[] data = tag.getIntArray(TRIAL).orElse(null);
        if (data == null || data.length != 6 || !tag.contains(READY) || !tag.contains(RING)) return false;
        this.ready = tag.getLongOr(READY, -1);
        this.ring = tag.getLongOr(RING, -1);
        this.count = data[0];
        this.min = data[1];
        this.max = data[2];
        this.corrections = data[3];
        this.deviations = data[4];
        this.adjust = data[5] != 0;
        return this.ready >= 0 && this.count >= 0 && this.count <= 3 && this.corrections >= 0 && this.corrections <= 2 && this.deviations >= 0 && this.deviations <= this.count;
    }

    private static boolean hint(ServerPlayer p, String key, Object... args) {
        p.sendSystemMessage(Component.translatable("cofire.chime." + key, args), true);
        return true;
    }

    static boolean strike(Player user, BlockHitResult hit) {
        if (!(user instanceof ServerPlayer p)) return false;
        ItemStack hand = p.getMainHandItem();
        boolean blank = hand.is(CofireItems.CHIME_BLANK.get());
        if (!blank && !(hand.is(CofireItems.THUNDER_SAND.get()) && p.getOffhandItem().is(CofireItems.ORE_ROOT.get())))
            return false;
        double z = hit.getLocation().z - hit.getBlockPos().getZ();
        long now = p.level().getGameTime();
        ChimeFitting trial = new ChimeFitting();
        if (blank) {
            if (!trial.read(hand)) return hint(p, "empty");
            return trial.work(p, hit, hand, z, now);
        }
        if (z <= 2.0 / 3) return hint(p, "start");
        Inventory inv = p.getInventory();
        int slot = inv.findSlotMatchingItem(CofireItems.ORE_AXIS.get().getDefaultInstance());
        if (slot < 0) return hint(p, "marrow");
        if (!DailyAura.pay(p, 21)) return hint(p, "cost");
        hand.consume(1, p);
        p.getOffhandItem().consume(1, p);
        inv.getItem(slot).consume(1, p);
        ItemStack out = CofireItems.CHIME_BLANK.get().getDefaultInstance();
        trial.ready = now + 2560;
        trial.save(out);
        inv.placeItemBackInInventory(out, false);
        return hint(p, "polish", 128);
    }

    private boolean work(ServerPlayer p, BlockHitResult hit, ItemStack blank, double z, long now) {
        if (now < this.ready) return hint(p, this.corrections == 0 ? "polish" : "repair", (this.ready - now + 19) / 20);
        if (this.adjust) {
            if (z >= 1.0 / 3) return hint(p, "adjust");
            ChimeFitting repaired = new ChimeFitting();
            repaired.corrections = this.corrections + 1;
            repaired.ready = now + 280;
            repaired.save(blank);
            return hint(p, "repair", 14);
        }
        if (z < 1.0 / 3 || z > 2.0 / 3) return hint(p, "ready");
        if (this.ring < 0) {
            this.ring = now;
            this.save(blank);
            p.level().playSound(null, hit.getBlockPos(), SoundEvents.AMETHYST_BLOCK_CHIME,
                    SoundSource.BLOCKS, 1, .9F);
            return hint(p, "ring", this.count + 1);
        }
        long beats = (now - this.ring + 10) / 20;
        this.ring = -1;
        if (beats >= 3 && beats <= 5) {
            this.min = Math.min(this.min, (int) beats);
            this.max = Math.max(this.max, (int) beats);
            if (beats != 4) this.deviations++;
            this.count++;
            this.adjust = this.max - this.min > 1 || this.count == 3 && (this.min > 4 || this.max < 4);
        } else this.adjust = true;
        if (this.adjust && this.corrections < 2) {
            this.save(blank);
            return hint(p, "adjust");
        }
        if (!this.adjust && this.count < 3) {
            this.save(blank);
            return hint(p, "echo", beats, this.count);
        }
        ItemStack result = (this.adjust ? CofireItems.SCRAP : CofireItems.ARMS_PEAK_CHIME).get().getDefaultInstance();
        if (!this.adjust) ForgeQuality.assessed(p, result, this.corrections, this.deviations);
        p.setItemInHand(InteractionHand.MAIN_HAND, result);
        Workshop.finish(new UseOnContext(p, InteractionHand.MAIN_HAND, hit), Workshop.Craft.FORGING, UUID.randomUUID(), result, !this.adjust);
        return hint(p, this.adjust ? "ruined" : "done");
    }
}
