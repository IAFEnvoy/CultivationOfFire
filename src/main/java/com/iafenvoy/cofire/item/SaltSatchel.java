package com.iafenvoy.cofire.item;

import com.iafenvoy.cofire.cultivation.RealmAccess;
import com.iafenvoy.cofire.registry.CofireAttachments;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.cofire.registry.tag.CofireItemTags;
import com.iafenvoy.mxt.data.cultivation.RealmStage;
import com.iafenvoy.mxt.registry.MxtResourceKeys;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import org.jspecify.annotations.NonNull;

import java.util.ArrayList;

public final class SaltSatchel extends Item {
    private static final String SEAL = "cofire:satchel_trip";

    public SaltSatchel(Properties props) {
        this(props, false);
    }

    private static final String SPENT = "cofire:spent_lining";
    private final boolean scrolls;

    public SaltSatchel(Properties props, boolean scrolls) {
        super(props);
        this.scrolls = scrolls;
    }

    public static void onEntityMount(EntityMountEvent event) {
        if (event.getEntityMounting() instanceof ServerPlayer p && event.getEntityBeingMounted() instanceof AbstractBoat)
            p.removeData(CofireAttachments.SATCHEL_TRIP.get());
    }

    // Combining two damaged bags would discard at least one inventory.
    @Override
    public boolean isCombineRepairable(@NonNull ItemStack stack) {
        return false;
    }

    @Override
    public boolean canFitInsideContainerItems() {
        return false;
    }

    private void save(ItemStack bag, ArrayList<ItemStack> stored, boolean rain) {
        bag.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(stored));
        if (this.scrolls && rain) CustomData.update(DataComponents.CUSTOM_DATA, bag, t -> t.putBoolean(SPENT, true));
    }

    private static InteractionResult hint(ServerPlayer p, String key, Object... args) {
        p.sendSystemMessage(Component.translatable("cofire.satchel." + key, args), true);
        return InteractionResult.SUCCESS;
    }

    @Override
    public @NonNull InteractionResult use(@NonNull Level level, @NonNull Player user, @NonNull InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(user instanceof ServerPlayer p) || p.isSpectator() || !p.isAlive()) return InteractionResult.FAIL;
        ItemStack bag = p.getMainHandItem();
        ItemStack other = p.getOffhandItem();
        ArrayList<ItemStack> stored = new ArrayList<>(bag.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItemCopyStream().toList());
        boolean aboard = p.getVehicle() instanceof AbstractBoat;
        String seal = bag.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getStringOr(SEAL, "");
        boolean protectedTrip = !this.scrolls && aboard && p.getData(CofireAttachments.SATCHEL_TRIP.get()).toString().equals(seal);
        boolean spent = this.scrolls && bag.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getBooleanOr(SPENT, false);
        if (p.isShiftKeyDown() && other.is(CofireItems.ROUGH_12.get())) {
            if (bag.getDamageValue() == 0) return hint(p, "intact");
            bag.setDamageValue(Math.max(0, bag.getDamageValue() - 6));
            other.consume(1, p);
            return hint(p, "stitched");
        }
        if (p.isShiftKeyDown()) {
            MutableComponent list = Component.empty();
            for (ItemStack stack : stored) list.append(stack.getHoverName()).append(" ×" + stack.getCount() + " ");
            return hint(p, this.scrolls ? (spent ? "spent" : "lined") : protectedTrip ? "sealed" : "list", stored.size(), list);
        }
        if (other.is(CofireItems.ROUGH_10.get())) {
            if (this.scrolls) {
                if (!spent) return hint(p, "ready");
                CustomData.update(DataComponents.CUSTOM_DATA, bag, t -> t.remove(SPENT));
                other.consume(1, p);
                return hint(p, "renew");
            }
            if (!aboard || protectedTrip) return hint(p, "oil");
            CustomData.update(DataComponents.CUSTOM_DATA, bag, t -> t.putString(SEAL, p.getData(CofireAttachments.SATCHEL_TRIP.get()).toString()));
            other.consume(1, p);
            return hint(p, "coated");
        }
        boolean rain = level.isRainingAt(p.blockPosition()) && !TravelParty.underCape(p);
        if (this.scrolls) {
            if (p.isInWater() || rain && spent) return hint(p, "damp");
        } else if (!protectedTrip && (aboard || p.isInWater() || rain)) return hint(p, "wet");
        if (other.isEmpty()) {
            if (stored.isEmpty()) return hint(p, this.scrolls ? "tube_empty" : "empty");
            ItemStack last = stored.removeLast();
            this.save(bag, stored, rain);
            p.setItemInHand(InteractionHand.OFF_HAND, last);
            return hint(p, "out", last.getHoverName(), stored.size());
        }
        Holder.Reference<RealmStage> rank = p.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE).get(Identifier.parse("cofire:zhuji")).orElseThrow();
        if (!RealmAccess.atLeast(p, rank))
            return hint(p, this.scrolls ? "tube_realm" : "realm");
        if (!other.is(this.scrolls ? CofireItemTags.SCROLLS : CofireItemTags.DRY_GOODS) || other.has(DataComponents.CONTAINER) || other.has(DataComponents.BUNDLE_CONTENTS)
                || !other.getItem().canFitInsideContainerItems()) return hint(p, this.scrolls ? "paper" : "dry");
        if (stored.size() >= 9) return hint(p, "full");
        if (bag.getDamageValue() >= bag.getMaxDamage()) return hint(p, "worn");
        stored.add(other.copy());
        if (!p.isCreative()) bag.setDamageValue(bag.getDamageValue() + 1);
        this.save(bag, stored, rain);
        p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        return hint(p, "in", other.getHoverName(), stored.size());
    }
}
