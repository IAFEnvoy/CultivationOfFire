package com.iafenvoy.cofire.forge;

import com.iafenvoy.mxt.data.quality.ItemQuality;
import com.iafenvoy.mxt.registry.MxtResourceKeys;
import com.iafenvoy.mxt.runtime.item.QualityService;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.List;
import java.util.stream.Stream;

public final class ForgeQuality {
    /**
     * Only call after the item's mandatory trials have passed.
     */
    static void assessed(Player player, ItemStack result, int corrections, int deviations) {
        int score = Math.max(0, 100 - 8 * corrections - 10 * deviations);
        grade(player, result, score);
        CustomData.update(DataComponents.CUSTOM_DATA, result, t -> {
            t.putInt("cofire:corrections", corrections);
            t.putInt("cofire:deviations", deviations);
        });
    }

    public static void grade(Player player, ItemStack result, int score) {
        if (score < 0 || score > 100) throw new IllegalArgumentException("Invalid forge score");
        ResourceKey<Registry<ItemQuality>> key = MxtResourceKeys.ITEM_QUALITY;
        Registry<ItemQuality> registry = player.registryAccess().lookupOrThrow(key);
        List<Holder<ItemQuality>> grades = Stream.of("low", "middle", "high", "perfect")
                .<Holder<ItemQuality>>map(id -> registry.getOrThrow(ResourceKey.create(key,
                        Identifier.parse("cofire:" + id)))).toList();
        apply(result, grades, score, 10);
        CustomData.update(DataComponents.CUSTOM_DATA, result, t -> t.putInt("cofire:forge_score", score));
    }

    public static boolean apply(ItemStack result, List<Holder<ItemQuality>> grades, int score, int durabilityBonus) {
        if (grades.isEmpty()) return false;
        int index = score >= 95 ? grades.size() - 1 : score >= 80 ? 2 : score >= 60 ? 1 : 0;
        QualityService.set(result, grades.get(index));
        if (index != 3) return false;
        if (result.isDamageableItem() && durabilityBonus > 0) {
            long max = result.getMaxDamage();
            result.set(DataComponents.MAX_DAMAGE, (int) Math.min(Integer.MAX_VALUE, max + max * durabilityBonus / 100));
        }
        return true;
    }
}
