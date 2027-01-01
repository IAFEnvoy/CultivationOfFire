package com.iafenvoy.cofire.forge;

import com.iafenvoy.cofire.crafting.Workshop;
import com.iafenvoy.cofire.cultivation.DailyAura;
import com.iafenvoy.cofire.registry.CofireItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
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

import java.util.UUID;

/**
 * A temporary jig. Only charcoal and failed test cords are spent before the two cord tests pass.
 */
final class BankHookForging {
    private enum Step {ROOT, BELLY, RELAX_BELLY, RELAX_ROOT, EDGE, CUT, HANG, REPAIR}

    private UUID smith;
    private Step step;
    private long ready, expires;
    private int repairs;
    private boolean sharpInside, corrected, outer;
    private Forge billet;
    private long advanced;
    private static final int IRON_HARDNESS = 7, WOOD_TOUGHNESS = 7, HIDE_TOUGHNESS = 8;

    private int grip() {
        return Math.min(WOOD_TOUGHNESS, HIDE_TOUGHNESS);
    }

    private int belly() {
        return 12 - this.billet.tip() - this.billet.heel();
    }

    private boolean sound() {
        return this.billet.tip() == 5 && this.belly() == 4 && this.billet.heel() == 3 && this.billet.stress() == 0
                && this.billet.peak() < 60 && this.billet.cracks() == 0 && !this.billet.burnt();
    }

    private boolean cuts(boolean sharpened) {
        return sharpened && this.sound();
    }

    private void advance(long now) {
        if (this.step == Step.REPAIR) return;
        while (this.advanced + 20 <= Math.min(this.ready, now)) {
            this.advanced += 20;
            if (this.step == Step.EDGE && this.advanced > this.ready - 320) {
                this.billet = this.billet.cool(Forge.Medium.AIR);
                continue;
            }
            Forge.Wind wind = this.step == Step.ROOT ? Forge.Wind.HIGH : Forge.Wind.HOLD;
            this.billet = this.billet.second(Forge.Zone.ALL, wind, 6, 780);
            if (this.step == Step.RELAX_ROOT && this.advanced == this.ready)
                this.billet = this.billet.relieve(Forge.Zone.CENTER, 620, 780);
            if (this.step == Step.EDGE && this.advanced == this.ready - 320)
                this.billet = this.billet.relieve(Forge.Zone.EAST, 620, 780);
        }
    }

    void reset() {
        this.smith = null;
    }

    void tick(Level world, BlockPos pos) {
        if (this.smith != null && (world.getGameTime() >= this.expires ||
                (this.step.ordinal() < Step.EDGE.ordinal() || this.step == Step.EDGE && world.getGameTime() < this.ready - 320) && !FreeForge.hot(world.getBlockState(pos.below()))))
            this.reset();
        if (this.smith != null) this.advance(world.getGameTime());
    }

    private boolean hint(Player p, String key, Object... args) {
        p.sendSystemMessage(Component.translatable(key, args));
        return true;
    }

    private boolean move(Player p, BlockHitResult hit, Step next, int delay, String key) {
        this.step = next;
        this.advanced = p.level().getGameTime();
        this.ready = this.advanced + delay;
        this.expires = this.ready + 1200;
        p.level().playSound(null, hit.getBlockPos(), SoundEvents.ANVIL_USE, SoundSource.BLOCKS, .45F, 1.25F);
        return this.report(p, key);
    }

    private boolean report(Player p, String key) {
        if (key.equals("cofire.hook.cut")) return this.hint(p, key, IRON_HARDNESS, this.grip());
        Forge.Strain strain = this.billet.strain();
        return this.hint(p, key, this.billet.tip() + "/" + this.belly() + "/" + this.billet.heel(),
                strain.west() + "/" + strain.center() + "/" + strain.east());
    }

    boolean strike(Player p, BlockHitResult hit, boolean hot) {
        ItemStack iron = p.getMainHandItem();
        ItemStack timber = p.getOffhandItem();
        if (!iron.is(CofireItems.IRON.get()) || !timber.is(CofireItems.TIMBER.get())) return false;
        this.tick(p.level(), hit.getBlockPos());
        if (this.smith != null && !this.smith.equals(p.getUUID())) return this.hint(p, "cofire.bench.busy");
        Inventory inv = p.getInventory();
        int lining = BootFitting.liningSlot(p);
        int thread = inv.findSlotMatchingItem(Items.STRING.getDefaultInstance());
        if (lining < 0 || thread < 0 || !inv.contains(CofireItems.SPLIT_TONGS.get().getDefaultInstance()))
            return this.hint(p, "cofire.hook.tools");
        double x = hit.getLocation().x - hit.getBlockPos().getX();
        if (x < 0 || x > 1) return true;
        boolean west = x < 1.0 / 3, east = x > 2.0 / 3, middle = !west && !east, flipped = hit.getLocation().z - hit.getBlockPos().getZ() < 1.0 / 3;
        if (this.smith == null) {
            if (!hot) return this.hint(p, "cofire.temper.fire");
            int fuel = inv.findSlotMatchingItem(Items.CHARCOAL.getDefaultInstance());
            if (!west || !flipped || fuel < 0) return this.hint(p, "cofire.hook.start");
            inv.getItem(fuel).consume(1, p);
            this.smith = p.getUUID();
            this.repairs = 0;
            this.sharpInside = this.corrected = this.outer = false;
            // One charge supplies four five-second units. This single bar has twelve shares.
            this.billet = new Forge(20, 4, 4, 0, 0, 4, 0, 0, true, false);
            return this.move(p, hit, Step.ROOT, 220, "cofire.hook.root");
        }
        long time = p.level().getGameTime();
        if (time < this.ready) {
            long left = this.ready - time;
            int heat = this.billet.peak();
            return this.hint(p, "cofire.hook.wait", heat, (left + 19) / 20);
        }
        switch (this.step) {
            case ROOT:
                if (!hot || !east || flipped) return this.report(p, "cofire.hook.root");
                this.billet = this.billet.apply(Forge.Move.RETURN_RIGHT);
                return this.move(p, hit, Step.BELLY, 20, "cofire.hook.belly");
            case BELLY:
                if (!hot || !middle || !flipped) return this.report(p, "cofire.hook.belly");
                this.billet = this.billet.flip().apply(Forge.Move.RETURN_LEFT);
                return this.move(p, hit, Step.RELAX_BELLY, 20, "cofire.hook.relax");
            case RELAX_BELLY:
                if (!hot || !middle || flipped) return this.report(p, "cofire.hook.relax");
                return this.move(p, hit, Step.RELAX_ROOT, 60, "cofire.hook.heel");
            case RELAX_ROOT:
                if (!hot || !east || flipped) return this.hint(p, "cofire.hook.heel");
                return this.move(p, hit, Step.EDGE, 380, "cofire.hook.cool");
            case EDGE:
                if (!this.sound()) {
                    this.reset();
                    return this.hint(p, "cofire.hook.reject");
                }
                if (east) {
                    if (this.corrected) return this.hint(p, "cofire.hook.once");
                    this.sharpInside = true;
                }
                if (this.sharpInside && !(west && !flipped)) {
                    if (!middle || !flipped) return this.hint(p, "cofire.hook.dull");
                    this.sharpInside = false;
                    this.corrected = true;
                    return this.hint(p, "cofire.hook.fixed");
                }
                if (!west || flipped) return this.hint(p, "cofire.hook.outer");
                this.outer = true;
                return this.move(p, hit, Step.CUT, 0, "cofire.hook.cut");
            case CUT:
                if (!west || !flipped || !this.cuts(this.outer)) return this.report(p, "cofire.hook.cut");
                return this.move(p, hit, Step.HANG, 0, "cofire.hook.hang");
            case HANG:
                if (!this.sound() || this.grip() < 6) return this.hint(p, "cofire.hook.reject");
                if (!east || flipped) return this.hint(p, "cofire.hook.hang");
                if (this.cuts(this.sharpInside)) {
                    inv.getItem(thread).consume(1, p);
                    if (this.repairs >= 2) {
                        this.reset();
                        return this.hint(p, "cofire.hook.failed");
                    }
                    this.repairs++;
                    this.sharpInside = this.outer = false;
                    return this.move(p, hit, Step.REPAIR, 150, "cofire.hook.repair");
                }
                break;
            case REPAIR:
                if (!middle || !flipped) return this.hint(p, "cofire.hook.redo");
                this.advanced = this.ready;
                this.step = Step.EDGE;
                this.expires = time + 1200;
                return this.hint(p, "cofire.hook.fixed");
        }
        if (!DailyAura.pay(p, 9)) return this.hint(p, "cofire.hook.qi");
        iron.consume(1, p);
        timber.consume(1, p);
        inv.getItem(lining).consume(1, p);
        inv.getItem(thread).consume(1, p);
        this.reset();
        ItemStack blade = CofireItems.ARMS_BANK_HOOK.get().getDefaultInstance();
        CustomData.update(DataComponents.CUSTOM_DATA, blade, t -> {
            t.putInt("cofire:edge_hardness", IRON_HARDNESS);
            t.putInt("cofire:grip_toughness", this.grip());
            t.putIntArray("cofire:profile", new int[]{this.billet.tip(), this.belly(), this.billet.heel(), this.billet.stress(), this.billet.peak()});
        });
        ForgeQuality.assessed(p, blade, this.repairs + (this.corrected ? 1 : 0), 0);
        Workshop.finish(new UseOnContext(p, InteractionHand.MAIN_HAND, hit), Workshop.Craft.FORGING, UUID.randomUUID(), blade, true);
        inv.placeItemBackInInventory(blade, false);
        return this.hint(p, "cofire.hook.done", this.repairs + (this.corrected ? 1 : 0));
    }
}
