package com.iafenvoy.cofire.crafting;

import com.iafenvoy.cofire.registry.CofireAttachments;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.cofire.registry.tag.CofireItemTags;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.List;
import java.util.Optional;

public final class CoolingWork {

    public record Mark(ServerLevel level, BlockPos pos, Item main, Item off, long until) {
    }

    private record Grind(TagKey<Item> plants, DeferredItem<Item> result) {
    }

    private static final List<Grind> GRINDS = List.of(
            new Grind(CofireItemTags.GRIND_0, CofireItems.POULTICE_0),
            new Grind(CofireItemTags.COOLING_HERBS, CofireItems.POULTICE_1),
            new Grind(CofireItemTags.GRIND_2, CofireItems.POULTICE_2),
            new Grind(CofireItemTags.GRIND_3, CofireItems.POULTICE_3),
            new Grind(CofireItemTags.GRIND_4, CofireItems.POULTICE_4),
            new Grind(CofireItemTags.GRIND_5, CofireItems.POULTICE_5),
            new Grind(CofireItemTags.GRIND_6, CofireItems.POULTICE_6),
            new Grind(CofireItemTags.GRIND_7, CofireItems.POULTICE_7));

    private static void prepare(PlayerInteractEvent.RightClickBlock event, Grind recipe) {
        boolean grind = recipe != null;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        BlockPos pos = event.getPos();
        if (!(event.getEntity() instanceof ServerPlayer p) || !p.isAlive() || !p.mayBuild() || p.isSpectator()
                || !p.isWithinBlockInteractionRange(pos, 0) || !LensWork.allowed(p, pos)
                || FormationProtection.prevented(p.level(), FormationProtection.Action.ITEM_USE, pos, p.getUUID()))
            return;
        ServerLevel level = p.level();
        ItemStack main = p.getMainHandItem();
        ItemStack off = p.getOffhandItem();
        if (grind && (!LensWork.allowed(p, pos.below()) || !level.getBlockState(pos.below()).is(Blocks.POLISHED_ANDESITE))) {
            p.sendSystemMessage(Component.translatable("cofire.lens.base"));
            return;
        }
        if (!grind && !off.is(CofireItemTags.CLOTH_BINDERS)) {
            p.sendSystemMessage(Component.translatable("cofire.wrap.help"));
            return;
        }
        Mark job = p.getData(CofireAttachments.COOLING_JOB.get()).orElse(null);
        long now = level.getGameTime();
        if (job == null || job.level != level || !job.pos.equals(pos) || job.main != main.getItem() || job.off != off.getItem()) {
            job = new Mark(level, pos.immutable(), main.getItem(), off.getItem(), now + (grind ? 500 : 400));
            p.setData(CofireAttachments.COOLING_JOB.get(), Optional.of(job));
        }
        if (now < job.until) {
            p.sendSystemMessage(Component.translatable("cofire.wrap.wait", Math.ceilDiv(job.until - now, 20)));
        } else {
            p.removeData(CofireAttachments.COOLING_JOB.get());
            main.consume(1, p);
            if (!grind) off.consume(1, p);
            ItemStack product = (grind ? recipe.result : CofireItems.COOL_WRAP).get().getDefaultInstance();
            Component title = product.getHoverName();
            p.getInventory().placeItemBackInInventory(product, false);
            p.sendSystemMessage(grind && recipe.result != CofireItems.POULTICE_1 ? Component.translatable("cofire.remedy.ground", title) : Component.translatable(grind ? "cofire.wrap.dew" : "cofire.wrap.done"));
        }
        level.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, .5F, 1);
    }

    public static void use(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !event.getEntity().isShiftKeyDown()) return;
        ItemStack held = event.getItemStack();
        BlockPos pos = event.getPos();
        if (event.getEntity().getOffhandItem().isEmpty()
                && event.getLevel().getBlockState(pos).is(Blocks.CAULDRON)) {
            for (Grind recipe : GRINDS)
                if (held.is(recipe.plants)) {
                    prepare(event, recipe);
                    return;
                }
        }
        if (held.is(CofireItems.MOON_SILK.get()) && event.getLevel().getBlockState(pos).is(Blocks.CRAFTING_TABLE)) {
            prepare(event, null);
        }
    }
}
