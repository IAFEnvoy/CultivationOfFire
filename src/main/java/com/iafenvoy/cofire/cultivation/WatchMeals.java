package com.iafenvoy.cofire.cultivation;

import com.iafenvoy.cofire.registry.CofireAttachments;
import com.iafenvoy.cofire.registry.CofireRationSources;
import com.iafenvoy.cofire.registry.tag.CofireItemTags;
import com.iafenvoy.cofire.registry.tag.CofireRealmStageTags;
import com.iafenvoy.mxt.attachment.CultivationAttachment;
import com.iafenvoy.mxt.data.aura.Aura;
import com.iafenvoy.mxt.data.cultivation.RealmStage;
import com.iafenvoy.mxt.registry.MxtAttachments;
import com.iafenvoy.saturn.data.resource.Resource;
import com.iafenvoy.saturn.registry.SaturnAttachments;
import com.iafenvoy.saturn.runtime.resource.ResourceService;
import com.iafenvoy.saturn.util.formula.FormulaContext;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Optional;
import java.util.UUID;

public final class WatchMeals {
    private static final int INTERVAL = 1200;

    /**
     * Only the server-side organiser can associate a roster with a ration store.
     */
    public record Assignment(Identifier source, UUID shift) {
        public static final Codec<Assignment> CODEC = RecordCodecBuilder.create(i -> i.group(
                Identifier.CODEC.fieldOf("source").forGetter(Assignment::source),
                UUIDUtil.CODEC.fieldOf("shift").forGetter(Assignment::shift)
        ).apply(i, Assignment::new));
    }

    public record Ledger(int ticks, int locked, int pending, int skipped, int streak, int missed,
                         Optional<Assignment> assignment) {
        public Ledger(int ticks, int locked, int pending, int skipped, int streak, int missed) {
            this(ticks, locked, pending, skipped, streak, missed, Optional.empty());
        }

        public static final MapCodec<Ledger> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.intRange(0, 3600).fieldOf("ticks").forGetter(Ledger::ticks),
                Codec.intRange(0, 1000000).fieldOf("locked").forGetter(Ledger::locked),
                Codec.intRange(0, 1000000).fieldOf("pending").forGetter(Ledger::pending),
                Codec.intRange(0, 2).fieldOf("skipped").forGetter(Ledger::skipped),
                Codec.intRange(0, 2).fieldOf("streak").forGetter(Ledger::streak),
                Codec.intRange(0, Integer.MAX_VALUE).fieldOf("missed").forGetter(Ledger::missed),
                Assignment.CODEC.optionalFieldOf("assignment").forGetter(Ledger::assignment)
        ).apply(i, Ledger::new));

        public boolean running() {
            return this.ticks > 0;
        }
    }

    public static Ledger ledger(ServerPlayer p) {
        return p.getData(CofireAttachments.WATCH_MEALS.get());
    }

    private static void tell(ServerPlayer p, String key, Object... args) {
        p.sendSystemMessage(Component.translatable("cofire.watch." + key, args));
    }

    public static void onPlayerInteractRightClickBlock(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !e.getItemStack().is(Items.CLOCK)) return;
        BlockState block = e.getLevel().getBlockState(e.getPos());
        if (!(block.getBlock() instanceof CampfireBlock) || !block.getValue(CampfireBlock.LIT)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (!(e.getEntity() instanceof ServerPlayer p) || p.isSpectator()) return;
        Ledger l = ledger(p);
        if (!l.running()) {
            if (!p.isShiftKeyDown() || e.getFace() != Direction.UP) tell(p, "start_hint");
            else start(p);
        } else if (p.isShiftKeyDown()) {
            if (e.getFace() != null && e.getFace().getAxis().isHorizontal()) cancel(p);
            else tell(p, "status", (l.ticks() + 19) / 20, l.locked(), l.skipped());
        } else if (e.getFace() != null && e.getFace().getAxis().isHorizontal()) {
            if (!withdraw(p)) tell(p, "not_reserved");
        } else if (l.pending() != 0) tell(p, "pending", l.locked());
        else reserve(p);
    }

    public static void onPlayerTickPost(PlayerTickEvent.Post e) {
        if (e.getEntity() instanceof ServerPlayer p && p.hasData(CofireAttachments.WATCH_MEALS.get()) && ledger(p).running() && p.isAlive())
            tick(p);
    }

    private static void write(ServerPlayer p, Ledger next) {
        if (!next.running() && ledger(p).running()) WatchRelay.ended(p);
        boolean rebind = ledger(p).locked() != next.locked();
        p.setData(CofireAttachments.WATCH_MEALS.get(), next);
        if (rebind) DailyAura.find(p).ifPresent(a ->
                ResourceService.rebind(p.getData(SaturnAttachments.RESOURCE_HOLDER), a.value().resource(), FormulaContext.of(p)));
    }

    public static void start(ServerPlayer p) {
        Ledger l = ledger(p);
        if (l.running() || !p.isAlive() || p.isSpectator()) return;
        write(p, new Ledger(3 * INTERVAL, 0, 0, 0, l.streak(), l.missed()));
        tell(p, "started");
    }

    public static boolean startShared(ServerPlayer p, Assignment assignment) {
        Ledger l = ledger(p);
        if (l.running() || !p.isAlive() || p.isSpectator() || CofireRationSources.get(assignment.source()) == null)
            return false;
        write(p, new Ledger(3 * INTERVAL, 0, 0, 0, l.streak(), l.missed(), Optional.of(assignment)));
        tell(p, "shared_started");
        return true;
    }

    public static boolean reserve(ServerPlayer p) {
        Ledger l = ledger(p);
        if (!l.running() || l.ticks() <= INTERVAL || l.pending() != 0) {
            tell(p, "no_meal");
            return false;
        }
        Holder.Reference<Aura> aura = DailyAura.require(p);
        CultivationAttachment cultivation = p.getData(MxtAttachments.CULTIVATION);
        Holder<RealmStage> stage = cultivation.realmStage(aura);
        if (stage == null || !stage.is(CofireRealmStageTags.FASTING) || !p.isAlive() || p.isSpectator() || cultivation.cultivating()
                || p.getFoodData().getFoodLevel() <= 6 || p.getHealth() <= p.getMaxHealth() * .3
                || p.getData(MxtAttachments.TRIBULATION).tribulation().isPresent()) {
            tell(p, "eligibility");
            return false;
        }
        if (l.streak() > 0 && (l.skipped() != 1 || l.streak() != 1 || !stage.is(CofireRealmStageTags.SECOND_MEAL))) {
            tell(p, "must_eat");
            return false;
        }
        Holder<Resource> resource = aura.value().resource();
        ResourceService.Bounds bounds = ResourceService.resolveBounds(resource.value(), FormulaContext.of(p).withResource(resource)).orElseThrow();
        int cost = (int) Math.ceil(bounds.max() / 4);
        if (cost <= 0 || cost > 1000000 - l.locked() || bounds.min() != l.locked() || !DailyAura.pay(p, cost, true)) {
            tell(p, "insufficient_qi", cost);
            return false;
        }
        Ledger next = new Ledger(l.ticks(), l.locked() + cost, cost, l.skipped(), l.streak(), l.missed(), l.assignment());
        write(p, next);
        if (ResourceService.resolveBounds(resource.value(), FormulaContext.of(p).withResource(resource)).orElseThrow().min() != next.locked()) {
            write(p, l);
            tell(p, "reserve_failed");
            return false;
        }
        tell(p, "reserved", next.locked());
        return true;
    }

    public static boolean withdraw(ServerPlayer p) {
        Ledger l = ledger(p);
        if (!l.running() || l.pending() == 0) return false;
        write(p, new Ledger(l.ticks(), l.locked() - l.pending(), 0, l.skipped(), l.streak(), l.missed(), l.assignment()));
        tell(p, "withdrawn", ledger(p).locked());
        return true;
    }

    private static boolean eat(ServerPlayer p, Optional<Assignment> assignment, int meal) {
        Container inv = p.getInventory();
        if (assignment.isPresent()) {
            Assignment entry = assignment.get();
            CofireRationSources.Rations provider = CofireRationSources.get(entry.source());
            inv = provider == null ? null : provider.authorisedStore(p, entry.shift(), meal).orElse(null);
        }
        int size = inv == null ? 0 : inv == p.getInventory() ? 36 : inv.getContainerSize();
        for (int slot = 0; slot < size; slot++) {
            ItemStack item = inv.getItem(slot);
            if (!item.is(CofireItemTags.WATCH_RATIONS) || item.get(DataComponents.FOOD) == null || !item.getComponentsPatch().isEmpty())
                continue;
            ItemStack ration = inv.removeItem(slot, 1);
            if (ration.isEmpty()) continue;
            inv.setChanged();
            p.getFoodData().eat(ration.get(DataComponents.FOOD));
            tell(p, "ate", ration.getHoverName());
            return true;
        }
        p.causeFoodExhaustion(4);
        tell(p, "missed");
        return false;
    }

    private static void tick(ServerPlayer p) {
        Ledger l = ledger(p);
        int ticks = l.ticks() - 1;
        int streak = l.streak(), missed = l.missed(), skipped = l.skipped(), pending = l.pending();
        if (ticks == 0) {
            write(p, new Ledger(0, 0, 0, 0, streak, missed));
            tell(p, "finished", missed);
            return;
        }
        if (ticks == INTERVAL * 2 || ticks == INTERVAL) {
            if (pending > 0) {
                skipped++;
                streak++;
                pending = 0;
                tell(p, "skipped", l.locked());
            } else if (eat(p, l.assignment(), ticks == INTERVAL ? 2 : 1)) streak = 0;
            else if (missed < Integer.MAX_VALUE) missed++;
        }
        write(p, new Ledger(ticks, l.locked(), pending, skipped, streak, missed, l.assignment()));
    }

    public static void cancel(ServerPlayer p) {
        Ledger l = ledger(p);
        if (!l.running()) return;
        int missed = l.missed(), streak = l.streak();
        for (int i = 0; i < l.skipped(); i++) {
            if (eat(p, Optional.empty(), 0)) streak = 0;
            else if (missed < Integer.MAX_VALUE) missed++;
        }
        write(p, new Ledger(0, 0, 0, 0, streak, missed));
        tell(p, "early_close", missed);
    }
}
