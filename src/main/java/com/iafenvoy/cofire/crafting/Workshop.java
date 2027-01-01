package com.iafenvoy.cofire.crafting;

import com.iafenvoy.cofire.CultivationOfFire;
import com.iafenvoy.cofire.alchemy.DoseFeedback;
import com.iafenvoy.cofire.forge.Forge;
import com.iafenvoy.cofire.registry.CofireAttachments;
import com.iafenvoy.cofire.registry.CofireDataComponents;
import com.iafenvoy.mxt.runtime.talisman.TalismanService;
import com.iafenvoy.saturn.util.HolderHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Read-only snapshots and post-commit notices for pack integrations.
 */
public final class Workshop {
    public Workshop() {
    }

    private static final CopyOnWriteArrayList<Consumer<Completion>> LISTENERS = new CopyOnWriteArrayList<>();

    public enum Craft {FORGING, INSCRIPTION, ALCHEMY}

    public record Snapshot(Optional<UUID> batch, Optional<Forge> forge, String strokes, int brewing, int practice) {
    }

    public record Completion(UUID batch, Craft craft, UUID artisan, Identifier dimension, BlockPos station,
                             Identifier product, Identifier design, boolean successful, long gameTime) {
    }

    public static List<Integer> surface(ItemStack work) {
        return List.copyOf(work.getOrDefault(CofireDataComponents.SURFACE.get(), List.of()));
    }

    public static int bevel(ItemStack work) {
        return work.getOrDefault(CofireDataComponents.BEVEL.get(), 0);
    }

    public static Optional<Identifier> pressedEdge(ItemStack work) {
        return Optional.ofNullable(work.get(CofireDataComponents.EDGE.get()));
    }

    public static Optional<FlowTrial> trial(ItemStack work) {
        return Optional.ofNullable(work.get(CofireDataComponents.TRIAL.get()));
    }

    public static Optional<InkState> ink(ItemStack work) {
        return Optional.ofNullable(work.get(CofireDataComponents.INK_STATE.get()));
    }

    public static Snapshot inspect(ItemStack stack) {
        return new Snapshot(Optional.ofNullable(stack.get(CofireDataComponents.BATCH.get())), Optional.ofNullable(stack.get(CofireDataComponents.STATE.get())),
                stack.getOrDefault(CofireDataComponents.INK.get(), ""), stack.getOrDefault(CofireDataComponents.BREW.get(), 0),
                stack.getOrDefault(CofireDataComponents.EXPERIENCE.get(), 0));
    }

    public static AutoCloseable subscribe(Consumer<Completion> listener) {
        LISTENERS.add(Objects.requireNonNull(listener));
        return () -> LISTENERS.remove(listener);
    }

    /**
     * Server-thread check against the shared persistent completion history.
     */
    public static boolean settled(ServerLevel level, ItemStack work) {
        UUID id = work.get(CofireDataComponents.BATCH.get());
        return id != null && settled(level, id);
    }

    public static boolean settled(ServerLevel level, UUID id) {
        MinecraftServer server = level.getServer();
        if (!server.isSameThread()) throw new IllegalStateException("Batch query outside server thread");
        return server.overworld().getData(CofireAttachments.SETTLED.get()).contains(id);
    }

    // Retire a batch without awarding personal practice (broken racks and bottled wine).
    public static boolean retire(ServerLevel level, UUID id) {
        if (!level.getServer().isSameThread()) throw new IllegalStateException("Settlement outside server thread");
        LinkedHashSet<UUID> settled = level.getServer().overworld().getData(CofireAttachments.SETTLED.get());
        level.getServer().overworld().getData(CofireAttachments.DELEGATES.get()).remove(id.toString());
        return settled.add(id);
    }

    public static boolean rejectSettled(UseOnContext ctx) {
        if (!(ctx.getLevel() instanceof ServerLevel level)
                || !settled(level, ctx.getItemInHand())) return false;
        ctx.getPlayer().sendSystemMessage(Component.translatable("cofire.rack.duplicate"));
        return true;
    }

    // A restored block entity cannot override a later revocation. Old worlds have only local grants.
    private static final UUID REVOKED = new UUID(0, 0);

    public static void assign(ServerLevel level, UUID batch, UUID delegate) {
        if (batch == null || settled(level, batch)) return;
        level.getServer().overworld().getData(CofireAttachments.DELEGATES.get())
                .put(batch.toString(), delegate == null ? REVOKED : delegate);
    }

    public static boolean delegated(ServerLevel level, UUID batch, UUID local, UUID user) {
        // Only a delegated station may pay out. A newer world decision supersedes its saved recipient.
        if (local == null || REVOKED.equals(user)) return false;
        UUID current = batch == null ? local : level.getServer().overworld().getData(CofireAttachments.DELEGATES.get())
                .getOrDefault(batch.toString(), local);
        return user.equals(current);
    }

    public static Optional<ServerPlayer> recipient(ServerLevel level, Player owner, Component name) {
        Optional<ServerPlayer> target = level.players().stream().filter(p -> !p.getUUID().equals(owner.getUUID())
                && p.isAlive() && !p.isSpectator() && p.getGameProfile().name().equalsIgnoreCase(name.getString())).findFirst();
        if (target.isEmpty()) owner.sendSystemMessage(Component.translatable("cofire.rack.unknown"));
        return target;
    }

    // An authorized station snapshot must not be able to settle a withdrawn billet.
    public static boolean withdrawDelegated(ServerLevel level, ItemStack work) {
        if (!retire(level, begin(work))) return false;
        work.set(CofireDataComponents.BATCH.get(), UUID.randomUUID());
        return true;
    }

    public static UUID begin(ItemStack work) {
        UUID id = work.get(CofireDataComponents.BATCH.get());
        if (id == null) {
            id = UUID.randomUUID();
            work.set(CofireDataComponents.BATCH.get(), id);
        }
        return id;
    }

    public static void finish(UseOnContext ctx, Craft craft, UUID id, ItemStack result, boolean success) {
        finish(ctx, craft, id, result, success, null);
    }

    public static void finish(UseOnContext ctx, Craft craft, UUID id, ItemStack result, boolean success, Identifier formula) {
        finish(ctx, craft, id, result, success, formula, List.of());
    }

    public static void finish(UseOnContext ctx, Craft craft, UUID id, ItemStack result, boolean success, Identifier formula, List<HeatReading> trace) {
        if (!(ctx.getLevel() instanceof ServerLevel level)) return;
        MinecraftServer server = level.getServer();
        if (!server.isSameThread()) throw new IllegalStateException("Craft completion outside server thread");
        if (!retire(level, id)) return;
        Identifier product = result.getItem().builtInRegistryHolder().key().identifier();
        Identifier design = switch (craft) {
            case FORGING -> product;
            case ALCHEMY -> DoseFeedback.pillId(result).orElse(product);
            case INSCRIPTION -> Optional.ofNullable(TalismanService.inscribed(result))
                    .flatMap(HolderHelper::idOptional).orElse(product);
        };
        Completion notice = new Completion(id, craft, ctx.getPlayer().getUUID(), level.dimension().identifier(),
                ctx.getClickedPos().immutable(), product, design, success, level.getGameTime());
        if (!CraftJournal.record(ctx.getPlayer(), notice, formula, trace)) return;
        for (Consumer<Completion> listener : LISTENERS) {
            try {
                listener.accept(notice);
            } catch (RuntimeException failure) {
                CultivationOfFire.LOGGER.error("Completion listener failed for {}", id, failure);
            }
        }
    }

    public static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        int mask = bevel(stack);
        if (mask != 0) event.getToolTip().add(Component.translatable(
                mask == 3 ? "cofire.edge.ready" : "cofire.edge.partial"));
        pressedEdge(stack).ifPresent(id -> {
            Component name = BuiltInRegistries.ITEM.getOptional(id)
                    .map(item -> item.getDefaultInstance().getHoverName())
                    .orElseGet(() -> Component.literal(id.toString()));
            event.getToolTip().add(Component.translatable("cofire.edge.paper", name));
        });
    }
}
