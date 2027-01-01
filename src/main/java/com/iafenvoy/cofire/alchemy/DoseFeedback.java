package com.iafenvoy.cofire.alchemy;

import com.iafenvoy.cofire.cultivation.RealmAccess;
import com.iafenvoy.mxt.data.cultivation.RealmStage;
import com.iafenvoy.mxt.data.item.PillComponent;
import com.iafenvoy.mxt.registry.MxtDataComponents;
import com.iafenvoy.saturn.util.HolderHelper;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;

import java.util.Map;
import java.util.Optional;

public final class DoseFeedback {
    private static final Map<String, String> PILLS = Map.of(
            "foundation", "zhuji", "golden_core", "jindan", "nascent_soul", "yuanying");

    public static Optional<Identifier> pillId(ItemStack stack) {
        return Optional.ofNullable(stack.get(MxtDataComponents.PILL))
                .flatMap(PillComponent::pill).flatMap(HolderHelper::idOptional);
    }

    static String target(ItemStack stack) {
        return pillId(stack)
                .filter(id -> id.getNamespace().equals("cofire")).map(id -> PILLS.get(id.getPath())).orElse(null);
    }

    public static void finish(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        String target = target(event.getItem());
        if (target == null || event.getResultStack().getCount() >= event.getItem().getCount()) return;
        Holder<RealmStage> realm = RealmAccess.current(player);
        if (realm != null && realm.is(Identifier.parse("cofire:" + target)))
            player.sendSystemMessage(Component.translatable("cofire.dose.success",
                    Component.translatable("mxt.realm_stage.cofire." + target)), true);
    }

    public static void onLivingEntityUseItemTick(LivingEntityUseItemEvent.Tick event) {
        show(event, false);
    }

    public static void onLivingEntityUseItemStop(LivingEntityUseItemEvent.Stop event) {
        show(event, true);
    }

    private static void show(LivingEntityUseItemEvent event, boolean stopped) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getDuration() <= 0) return;
        ItemStack stack = event.getItem();
        if (!stack.has(MxtDataComponents.PILL)) return;
        int total = stack.getUseDuration(player);
        int elapsed = total - event.getDuration();
        if (total <= 0 || elapsed < 0 || (!stopped && elapsed % 4 != 0 && event.getDuration() != 1)) return;
        pillId(stack).ifPresent(id -> {
            if (!id.getNamespace().equals("cofire") || !PILLS.containsKey(id.getPath())) return;
            MutableComponent name = Component.translatable("mxt.pill.cofire." + id.getPath());
            player.sendSystemMessage(stopped ? Component.translatable("cofire.dose.stop", name)
                    : Component.translatable("cofire.dose.hold", name, elapsed * 100 / total), true);
        });
    }
}
