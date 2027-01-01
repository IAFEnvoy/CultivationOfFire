package com.iafenvoy.cofire.forge;

import com.iafenvoy.cofire.cultivation.MonthlyStudy;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.cofire.registry.tag.CofireItemTags;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

import java.lang.ref.WeakReference;
import java.util.UUID;
import java.util.function.Predicate;

// A short sequence on one bench. No inputs leave the player's hands until the seam closes.
final class EchoForging {

    private record Pass(UUID smith, Item iron, Item flux, long start, boolean folded) {
    }

    private Pass pass;

    private WeakReference<Player> holder;
    private int remaining;

    void reset() {
        this.pass = null;
        this.holder = null;
        this.remaining = 0;
    }

    private static boolean refining(Player p) {
        return p.getMainHandItem().is(CofireItems.ALLOY.get()) && p.getOffhandItem().is(CofireItems.EMBER_CORE.get());
    }

    void tick(Level world, BlockPos pos, Predicate<Player> allowed) {
        if (this.holder == null) return;
        Player p = this.holder.get();
        BlockPos source = pos.below();
        if (!(p instanceof ServerPlayer smith) || !p.isAlive() || p.isRemoved()
                || !allowed.test(p) || !refining(p) || !world.mayInteract(p, source)
                || !FreeForge.hot(world.getBlockState(source))) {
            this.reset();
            if (p != null && !p.isRemoved()) this.hint(p, "cofire.echo.lost");
            return;
        }
        if (--this.remaining > 0) return;
        this.reset();
        p.getMainHandItem().consume(1, p);
        p.getOffhandItem().consume(1, p);
        ItemStack result = CofireItems.MARROW.get().getDefaultInstance();
        if (p.getMainHandItem().isEmpty()) p.setItemInHand(InteractionHand.MAIN_HAND, result);
        else p.getInventory().placeItemBackInInventory(result, false);
        world.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, .65F, 1.8F);
        this.hint(p, "cofire.echo.marrow");
        MonthlyStudy.witnessReforge(smith);
    }

    private boolean hint(Player player, String key, Object... args) {
        if (player instanceof ServerPlayer smith)
            smith.sendSystemMessage(Component.translatable(key, args), true);
        return true;
    }

    boolean strike(Player player, BlockHitResult hit, boolean hot) {
        if (this.holder != null)
            return this.hint(player, this.holder.get() == player ? "cofire.echo.hold" : "cofire.bench.busy");
        boolean reforge = refining(player);
        ItemStack iron = player.getMainHandItem();
        ItemStack flux = player.getOffhandItem();
        boolean reed = flux.is(CofireItemTags.ECHO_REED);
        if (!reforge && (!iron.is(CofireItemTags.ECHO_IRON) || !(reed || flux.is(CofireItems.ROUGH_1.get())))) {
            if (this.pass != null && this.pass.smith.equals(player.getUUID())) this.reset();
            return false;
        }
        if (!hot) {
            this.reset();
            return this.hint(player, "cofire.temper.fire");
        }
        ItemStack catalyst = (reed ? CofireItems.CHAR : CofireItems.ROUGH_2).get().getDefaultInstance();
        Inventory inventory = player.getInventory();
        int slot = inventory.findSlotMatchingItem(catalyst);
        if (!reforge && slot < 0) return this.hint(player, "cofire.echo.missing", catalyst.getHoverName());
        Level level = player.level();
        long now = level.getGameTime();
        int zone = Math.clamp((int) ((hit.getLocation().x - hit.getBlockPos().getX()) * 3), 0, 2);
        if (this.pass != null && (now < this.pass.start || now - this.pass.start >= 200)) this.reset();
        if (this.pass != null && !this.pass.smith.equals(player.getUUID()))
            return this.hint(player, "cofire.bench.busy");
        if (this.pass != null && (!iron.is(this.pass.iron) || !flux.is(this.pass.flux))) this.reset();
        if (zone == 1) {
            this.pass = new Pass(player.getUUID(), iron.getItem(), flux.getItem(), now, false);
            this.hint(player, "cofire.echo.west");
        } else if (this.pass == null) return this.hint(player, "cofire.echo.center");
        else if (zone == 0 && !this.pass.folded) {
            this.pass = new Pass(this.pass.smith, this.pass.iron, this.pass.flux, this.pass.start, true);
            this.hint(player, "cofire.echo.east");
        } else if (zone == 2 && this.pass.folded && reforge) {
            this.pass = null;
            this.holder = new WeakReference<>(player);
            this.remaining = 60;
            this.hint(player, "cofire.echo.hold");
        } else if (zone == 2 && this.pass.folded) {
            this.reset();
            inventory.getItem(slot).consume(1, player);
            flux.consume(1, player);
            iron.consume(1, player);
            ItemStack result = CofireItems.ALLOY.get().getDefaultInstance();
            if (iron.isEmpty()) player.setItemInHand(InteractionHand.MAIN_HAND, result);
            else inventory.placeItemBackInInventory(result, false);
            this.hint(player, "cofire.echo.done");
        } else return this.hint(player, this.pass.folded ? "cofire.echo.east" : "cofire.echo.west");
        level.playSound(null, hit.getBlockPos(), SoundEvents.ANVIL_USE, SoundSource.BLOCKS, .65F,
                zone == 1 ? .8F : zone == 0 ? 1.1F : 1.5F);
        return true;
    }
}
