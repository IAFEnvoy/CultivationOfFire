package com.iafenvoy.cofire.forge;

import com.iafenvoy.cofire.registry.CofireResourceKeys;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import static com.iafenvoy.cofire.registry.CofireDataComponents.*;

public final class ForgeTime {
    private ForgeTime() {
    }

    private static boolean shaped(Forge f) {
        return f.welded() || f.left() + f.right() > 0;
    }

    private static ForgePlan plan(Level level, ItemStack stack) {
        Identifier id = stack.get(PLAN.get());
        return id == null ? null : level.registryAccess().lookupOrThrow(CofireResourceKeys.FORGE_PLAN).getValue(id);
    }

    public static boolean tick(Level level, ItemStack stack) {
        Forge f = stack.get(STATE.get());
        if (f == null || level.isClientSide() || f.inspect() == Forge.Result.SCRAP) return false;
        ForgePlan p = plan(level, stack);
        if (p == null || p.practice()) return false;
        boolean formed = shaped(f);
        int seconds = f.welded() ? p.bladeSeconds() : p.vesselSeconds();
        int prep = stack.getOrDefault(PREP_TICKS.get(), 0);
        // Before the route is known either option can still be chosen.
        int goal = 6 * (formed ? seconds : Math.max(p.bladeSeconds(), p.vesselSeconds()));
        if (prep < goal) stack.set(PREP_TICKS.get(), prep + 1);
        else {
            int ticks = stack.getOrDefault(SHAPING_TICKS.get(), 0);
            if (!formed || ticks >= 10 * seconds) return false;
            stack.set(SHAPING_TICKS.get(), ticks + 1);
        }
        return true;
    }

    private static int preparation(ItemStack stack, int seconds) {
        return Math.max(0, 6 * seconds - stack.getOrDefault(PREP_TICKS.get(), 0));
    }

    private static int shaping(ItemStack stack, int seconds) {
        return Math.max(0, 10 * seconds - stack.getOrDefault(SHAPING_TICKS.get(), 0));
    }

    static void report(Player player, ItemStack stack, Forge state, ForgePlan plan) {
        if (!shaped(state)) {
            player.sendSystemMessage(Component.translatable("cofire.plan.prep",
                    Math.ceilDiv(preparation(stack, plan.bladeSeconds()), 20),
                    Math.ceilDiv(preparation(stack, plan.vesselSeconds()), 20)));
            return;
        }
        int seconds = state.welded() ? plan.bladeSeconds() : plan.vesselSeconds();
        player.sendSystemMessage(Component.translatable("cofire.plan.time",
                Math.ceilDiv(preparation(stack, seconds), 20), Math.ceilDiv(shaping(stack, seconds), 20)));
    }

    private static boolean ready(Player player, String key, int remaining) {
        if (remaining <= 0) return true;
        player.sendSystemMessage(Component.translatable(key, Math.ceilDiv(remaining, 20)));
        return false;
    }

    public static boolean canShape(Player player, ItemStack stack, Forge f, Forge.Move move) {
        if (shaped(f)) return true;
        switch (move) {
            case WELD, PRESS_LEFT, PRESS_RIGHT, RETURN_LEFT, RETURN_RIGHT -> {
                ForgePlan p = plan(player.level(), stack);
                if (p == null || p.practice()) return true;
                int seconds = move == Forge.Move.WELD ? p.bladeSeconds() : p.vesselSeconds();
                return ready(player, "cofire.forge.prepare", preparation(stack, seconds));
            }
            default -> {
                return true;
            }
        }
    }

    static boolean canTest(Player player, ItemStack stack, Forge f, ForgePlan p) {
        if (p.practice() || f.inspect() == Forge.Result.SCRAP) return true;
        if (!shaped(f)) {
            player.sendSystemMessage(Component.translatable("cofire.forge.unformed"));
            return false;
        }
        int seconds = f.welded() ? p.bladeSeconds() : p.vesselSeconds();
        return ready(player, "cofire.forge.prepare", preparation(stack, seconds))
                && ready(player, "cofire.forge.process", shaping(stack, seconds));
    }
}
