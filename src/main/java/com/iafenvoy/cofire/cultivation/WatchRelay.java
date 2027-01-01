package com.iafenvoy.cofire.cultivation;

import com.iafenvoy.cofire.registry.CofireAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Map;
import java.util.Optional;

/**
 * A live agreement between two online players. Only their personal meal ledgers persist.
 */
public final class WatchRelay {
    public record Offer(ServerPlayer owner, long expires, ServerPlayer candidate) {
    }

    public record Link(ServerPlayer owner, ServerPlayer keeper, GlobalPos fire) {
    }

    public static void onLevelTickPost(LevelTickEvent.Post e) {
        if (e.getLevel() instanceof ServerLevel level && level.hasData(CofireAttachments.WATCH_OFFERS.get()))
            level.getData(CofireAttachments.WATCH_OFFERS.get()).entrySet().removeIf(entry -> {
                Offer offer = entry.getValue();
                ServerPlayer candidate = offer.candidate();
                if (candidate != null && (candidate.level() != level || candidate.isRemoved() || !present(candidate, entry.getKey())))
                    entry.setValue(new Offer(offer.owner(), offer.expires(), null));
                return offer.owner().level() != level || offer.expires() <= level.getGameTime()
                        || !present(offer.owner(), entry.getKey());
            });
    }

    public static void onPlayerTickPre(PlayerTickEvent.Pre e) {
        if (e.getEntity() instanceof ServerPlayer p && linked(p) && !valid(link(p))) release(p);
    }

    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) ended(p);
    }

    public static void onLivingDeath(LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) ended(p);
    }

    private static boolean present(ServerPlayer p, BlockPos at) {
        if (!p.isAlive() || p.isSpectator() || !at.closerToCenterThan(p.position(), 5) || !p.level().hasChunkAt(at))
            return false;
        BlockState block = p.level().getBlockState(at);
        return block.getBlock() instanceof CampfireBlock && block.getValue(CampfireBlock.LIT);
    }

    private static Link link(ServerPlayer p) {
        return p.hasData(CofireAttachments.WATCH_LINK.get()) ? p.getData(CofireAttachments.WATCH_LINK.get()).orElse(null) : null;
    }

    static boolean linked(ServerPlayer p) {
        return link(p) != null;
    }

    private static boolean valid(Link l) {
        return l.owner().level() == l.keeper().level() && l.fire().dimension() == l.owner().level().dimension()
                && l.owner().isAlive() && !l.owner().isSpectator() && !WatchMeals.ledger(l.owner()).running()
                && WatchMeals.ledger(l.keeper()).running() && present(l.keeper(), l.fire().pos());
    }

    static boolean covers(ServerPlayer p, GlobalPos site) {
        Link l = link(p);
        if (l == null || l.owner() != p || !valid(l)) return false;
        double distance = l.fire().pos().distSqr(site.pos());
        return distance >= 256 && distance <= 2304 && !site.pos().closerToCenterThan(l.keeper().position(), 16);
    }

    static void releaseOwner(ServerPlayer p) {
        Link l = link(p);
        if (l != null && l.owner() == p) release(p);
    }

    static void release(ServerPlayer p) {
        Link l = link(p);
        if (l == null) return;
        l.owner().removeData(CofireAttachments.WATCH_LINK.get());
        l.keeper().removeData(CofireAttachments.WATCH_LINK.get());
        l.keeper().sendSystemMessage(Component.translatable("cofire.relay.end"));
        l.owner().sendSystemMessage(Component.translatable("cofire.relay.released"));
    }

    static void ended(ServerPlayer p) {
        release(p);
        p.level().getExistingData(CofireAttachments.WATCH_OFFERS.get()).ifPresent(offers -> {
            offers.values().removeIf(o -> o.owner() == p);
            offers.replaceAll((at, o) -> o.candidate() == p ? new Offer(o.owner(), o.expires(), null) : o);
        });
    }

    public static void tap(ServerPlayer p, BlockPos at) {
        if (!present(p, at)) return;
        ServerLevel level = p.level();
        Map<BlockPos, Offer> offers = level.getData(CofireAttachments.WATCH_OFFERS.get());
        Offer offer = offers.get(at);
        if (offer != null && (offer.expires() <= level.getGameTime() || offer.owner().level() != level
                || !present(offer.owner(), at) || !WatchMeals.ledger(offer.owner()).running()
                || !SoloTrial.eligible(offer.owner()))) {
            offers.remove(at);
            offer = null;
        }
        if (offer != null && offer.owner() == p) {
            offers.remove(at);
            p.sendSystemMessage(Component.translatable("cofire.relay.cancel"));
            return;
        }
        if (linked(p) || WatchMeals.ledger(p).assignment().isPresent()) {
            p.sendSystemMessage(Component.translatable("cofire.relay.busy"));
            return;
        }
        if (offer == null && WatchMeals.ledger(p).running() && SoloTrial.eligible(p)) {
            ended(p);
            offers.put(at.immutable(), new Offer(p, level.getGameTime() + 600, null));
            p.sendSystemMessage(Component.translatable("cofire.relay.offer"));
            return;
        }
        if (offer == null || WatchMeals.ledger(p).running() || p.getUUID().equals(offer.owner().getUUID())) {
            p.sendSystemMessage(Component.translatable("cofire.relay.hint"));
            return;
        }
        ServerPlayer owner = offer.owner();
        if (p != offer.candidate()) {
            offers.put(at.immutable(), new Offer(owner, offer.expires(), p));
            p.sendSystemMessage(Component.translatable("cofire.relay.confirm", owner.getDisplayName()));
            return;
        }
        WatchMeals.start(p);
        if (!WatchMeals.ledger(p).running()) return;
        WatchMeals.cancel(owner);
        SoloTrial.clearWard(owner);
        Optional<Link> pair = Optional.of(new Link(owner, p, GlobalPos.of(level.dimension(), at.immutable())));
        owner.setData(CofireAttachments.WATCH_LINK.get(), pair);
        p.setData(CofireAttachments.WATCH_LINK.get(), pair);
        owner.sendSystemMessage(Component.translatable("cofire.relay.owner", p.getDisplayName()));
        p.sendSystemMessage(Component.translatable("cofire.relay.keeper", owner.getDisplayName()));
    }
}
