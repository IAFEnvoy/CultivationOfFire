package com.iafenvoy.cofire.forge;

import com.iafenvoy.cofire.registry.CofireDataComponents;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.cofire.registry.tag.CofireItemTags;
import com.iafenvoy.cofire.talisman.RainLamp;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.stream.Stream;

final class FreeForge {

    static boolean hot(BlockState state) {
        return RainLamp.lit(state) || state.getBlock() instanceof CampfireBlock && state.getValue(CampfireBlock.LIT);
    }

    private static boolean hint(Player player, String key, Object... args) {
        player.sendSystemMessage(Component.translatable(key, args));
        return true;
    }

    static boolean strike(Player player, BlockHitResult hit, BlockState fire, boolean permitted) {
        ItemStack stock = player.getMainHandItem();
        ItemStack target = player.getOffhandItem();
        boolean solder = stock.is(CofireItemTags.ROUGH_1) && target.is(Items.COPPER_INGOT);
        boolean inlay = stock.is(CofireItems.ROUGH_13.get());
        boolean repair = stock.is(CofireItems.ROUGH_1.get());
        boolean shape = target.is(Items.STICK) && (stock.is(Items.IRON_INGOT) || stock.is(Items.GOLD_INGOT) || stock.is(Items.DIAMOND));
        boolean alloy = stock.is(CofireItems.ALLOY.get());
        boolean edge = stock.is(CofireItems.IRON.get()) || alloy;
        boolean speed = stock.is(Items.REDSTONE);
        boolean mining = stock.is(Items.AMETHYST_SHARD);
        boolean tough = stock.is(Items.DIAMOND);
        if (!solder && !inlay && !repair && !shape && (!(edge || speed || mining || tough) || !target.isDamageableItem() || target.getCount() != 1))
            return false;
        if (!permitted || !hot(fire)) return hint(player, "cofire.temper.fire");
        if (solder) {
            Inventory inventory = player.getInventory();
            int fuel = inventory.findSlotMatchingItem(CofireItems.CHAR.get().getDefaultInstance());
            if (fuel < 0) return hint(player, "cofire.solder.fuel");
            inventory.getItem(fuel).consume(1, player);
            target.consume(1, player);
            stock.consume(1, player);
            ItemStack output = CofireItems.ROUGH_1.get().getDefaultInstance();
            if (stock.isEmpty()) player.setItemInHand(InteractionHand.MAIN_HAND, output);
            else inventory.placeItemBackInInventory(output, false);
            hint(player, "cofire.solder.made");
        } else if (inlay) {
            boolean armor = target.is(ItemTags.HEAD_ARMOR) || target.is(ItemTags.CHEST_ARMOR)
                    || target.is(ItemTags.LEG_ARMOR) || target.is(ItemTags.FOOT_ARMOR);
            if (!armor || target.getCount() != 1 || !target.isDamaged())
                return hint(player, "cofire.inlay.invalid");
            int amount = Math.min(target.getDamageValue(), Math.clamp(target.getMaxDamage() / 8, 1, 48));
            target.setDamageValue(target.getDamageValue() - amount);
            stock.consume(1, player);
            hint(player, "cofire.inlay.done", target.getHoverName(), amount);
        } else if (repair) {
            if (target.getCount() != 1 || !target.isDamaged()
                    || Stream.of(Items.COPPER_INGOT, Items.IRON_INGOT, Items.GOLD_INGOT, Items.NETHERITE_INGOT)
                    .noneMatch(item -> target.isValidRepairItem(item.getDefaultInstance())))
                return hint(player, "cofire.solder.invalid");
            int amount = Math.min(target.getDamageValue(), Math.max(1, target.getMaxDamage() / 4));
            target.setDamageValue(target.getDamageValue() - amount);
            stock.consume(1, player);
            hint(player, "cofire.solder.repair", amount);
        } else if (shape) {
            int zone = Math.clamp((int) ((hit.getLocation().x - hit.getBlockPos().getX()) * 3), 0, 2);
            Item output = switch (zone) {
                case 0 ->
                        tough ? Items.DIAMOND_SWORD : stock.is(Items.GOLD_INGOT) ? Items.GOLDEN_SWORD : Items.IRON_SWORD;
                case 1 -> tough ? Items.DIAMOND_AXE : stock.is(Items.GOLD_INGOT) ? Items.GOLDEN_AXE : Items.IRON_AXE;
                default ->
                        tough ? Items.DIAMOND_PICKAXE : stock.is(Items.GOLD_INGOT) ? Items.GOLDEN_PICKAXE : Items.IRON_PICKAXE;
            };
            int cost = zone == 0 ? 2 : 3;
            if (stock.getCount() < cost || target.getCount() < cost - 1)
                return hint(player, "cofire.temper.cost", output.getDefaultInstance().getHoverName(), cost, cost - 1);
            stock.consume(cost, player);
            target.consume(cost - 1, player);
            ItemStack result = output.getDefaultInstance();
            if (target.isEmpty()) player.setItemInHand(InteractionHand.OFF_HAND, result);
            else player.getInventory().placeItemBackInInventory(result, false);
            hint(player, "cofire.temper.made", output.getDefaultInstance().getHoverName());
        } else {
            int used = target.getOrDefault(CofireDataComponents.TEMPER.get(), 0);
            if (used >= 3) return hint(player, "cofire.temper.full");
            ItemAttributeModifiers mods = target.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
            if (!tough && (mining ? !target.has(DataComponents.TOOL) : mods.modifiers().stream()
                    .noneMatch(m -> m.attribute().equals(Attributes.ATTACK_DAMAGE))))
                return hint(player, "cofire.temper.invalid");
            if (tough) {
                int max = target.getMaxDamage();
                if (max > Integer.MAX_VALUE / 2) return hint(player, "cofire.temper.invalid");
                target.set(DataComponents.MAX_DAMAGE, max + Math.max(1, max / 5));
            } else {
                ItemAttributeModifiers.Builder builder = ItemAttributeModifiers.builder();
                mods.modifiers().forEach(m -> builder.add(m.attribute(), m.modifier(), m.slot(), m.display()));
                builder.add(edge ? Attributes.ATTACK_DAMAGE : speed ? Attributes.ATTACK_SPEED : Attributes.BLOCK_BREAK_SPEED,
                        new AttributeModifier(Identifier.parse("cofire:temper_" + used), edge ? 1 : 0.15,
                                mining ? AttributeModifier.Operation.ADD_MULTIPLIED_BASE : AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND);
                if (alloy) builder.add(Attributes.ATTACK_SPEED,
                        new AttributeModifier(Identifier.parse("cofire:echo_" + used), 0.1, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND);
                target.set(DataComponents.ATTRIBUTE_MODIFIERS, builder.build());
            }
            target.set(CofireDataComponents.TEMPER.get(), used + 1);
            stock.consume(1, player);
            hint(player, "cofire.temper.done", target.getHoverName(), Component.translatable(alloy ? "cofire.temper.echo" : edge ? "cofire.temper.edge" : speed ? "cofire.temper.speed" :
                    mining ? "cofire.temper.mining" : "cofire.temper.tough"), used + 1);
        }
        player.level().playSound(null, hit.getBlockPos(), SoundEvents.ANVIL_USE, SoundSource.BLOCKS, .6F, 1.2F);
        return true;
    }
}
