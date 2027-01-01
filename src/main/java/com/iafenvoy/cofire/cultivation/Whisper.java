package com.iafenvoy.cofire.cultivation;

import com.iafenvoy.cofire.registry.tag.CofireRealmStageTags;
import com.iafenvoy.mxt.registry.MxtAttachments;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jspecify.annotations.NonNull;

import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import java.util.function.Predicate;

public final class Whisper {

    public record Request(String input) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(Identifier.parse("cofire:whisper"));

        @Override
        public @NonNull Type<Request> type() {
            return TYPE;
        }
    }

    private record Pair(UUID from, UUID to) {
        Pair(ServerPlayer from, ServerPlayer to) {
            this(from.getUUID(), to.getUUID());
        }

        Pair reverse() {
            return new Pair(this.to, this.from);
        }

        boolean includes(UUID p) {
            return this.from.equals(p) || this.to.equals(p);
        }
    }

    private static final Whisper LIVE = new Whisper();
    private static final List<Predicate<ServerPlayer>> RESTRICTIONS = new CopyOnWriteArrayList<>();

    /**
     * A true result bars the player from sending and receiving. No message content is exposed.
     */
    public static AutoCloseable restrict(Predicate<ServerPlayer> forbidden) {
        RESTRICTIONS.add(Objects.requireNonNull(forbidden));
        return () -> RESTRICTIONS.remove(forbidden);
    }

    private final Set<Pair> accepted = new HashSet<>(), refused = new HashSet<>(), echo = new HashSet<>();
    private final Map<Pair, Long> pending = new HashMap<>(), seen = new HashMap<>();
    private final Map<UUID, Long> cooldown = new HashMap<>(), invites = new HashMap<>(), warned = new HashMap<>();

    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent e) {
        LIVE.disconnect(e.getEntity().getUUID());
    }

    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        LIVE.disconnect(e.getEntity().getUUID());
    }

    public static void onServerTickPost(ServerTickEvent.Post e) {
        MinecraftServer server = e.getServer();
        LIVE.sample(server.getPlayerList()::getPlayer, server.getTickCount());
    }

    public static void onServerStopped(ServerStoppedEvent e) {
        LIVE.clear();
    }

    public void sample(Function<UUID, ServerPlayer> lookup, long now) {
        if (now % 200 == 0) {
            this.pending.values().removeIf(until -> until < now);
            this.warned.values().removeIf(until -> until < now);
            this.cooldown.values().removeIf(until -> until < now);
            this.invites.values().removeIf(until -> until < now);
        }
        for (Pair pair : this.echo) {
            if (!this.accepted.contains(pair) || !this.echo.contains(pair.reverse())) continue;
            ServerPlayer from = lookup.apply(pair.from);
            ServerPlayer to = lookup.apply(pair.to);
            if (!available(from) || !available(to) || from.level() != to.level() || from.distanceToSqr(to) > 144 || !RealmAccess.matches(from, CofireRealmStageTags.WHISPER_ECHO)) {
                this.seen.remove(pair);
            } else if (from.hasLineOfSight(to)) this.seen.put(pair, now);
        }
    }

    public static void resetSessions() {
        LIVE.clear();
    }

    private void clear() {
        this.accepted.clear();
        this.refused.clear();
        this.echo.clear();
        this.pending.clear();
        this.seen.clear();
        this.cooldown.clear();
        this.invites.clear();
        this.warned.clear();
    }

    public void disconnect(UUID id) {
        this.accepted.removeIf(k -> k.includes(id));
        this.echo.removeIf(k -> k.includes(id));
        this.pending.keySet().removeIf(k -> k.includes(id));
        this.seen.keySet().removeIf(k -> k.includes(id));
        this.warned.remove(id);
    }

    private static boolean available(ServerPlayer p) {
        return p != null && p.isAlive() && !p.isSpectator() && !p.hasDisconnected()
                && p.level().isLoaded(p.blockPosition()) && p.getChatVisibility() == ChatVisiblity.FULL
                && !p.isTextFilteringEnabled() && !p.getData(MxtAttachments.CULTIVATION).cultivating()
                && RESTRICTIONS.stream().noneMatch(rule -> rule.test(p));
    }

    private boolean path(ServerPlayer from, ServerPlayer to, long now, boolean first) {
        if (from == to || !available(from) || !available(to) || from.level() != to.level()) return false;
        double distance = from.distanceToSqr(to);
        if (distance > (RealmAccess.matches(from, CofireRealmStageTags.WHISPER_FAR) ? 576 : 144)) return false;
        Pair key = new Pair(from, to);
        if (from.hasLineOfSight(to)) {
            if (!first && distance <= 144 && this.echo.contains(key) && this.echo.contains(key.reverse()))
                this.seen.put(key, now);
            return true;
        }
        return !first && distance <= 144 && RealmAccess.matches(from, CofireRealmStageTags.WHISPER_ECHO) && this.echo.contains(key) && this.echo.contains(key.reverse())
                && now - this.seen.getOrDefault(key, -101L) <= 100;
    }

    private static void tell(ServerPlayer p, String key, Object... args) {
        p.sendSystemMessage(Component.translatable(key, args));
    }

    private static int failed(ServerPlayer p) {
        tell(p, "cofire.whisper.failed");
        return 0;
    }

    private static boolean valid(String text) {
        return !text.isBlank() && text.codePointCount(0, text.length()) <= 30
                && text.codePoints().noneMatch(c -> Character.isISOControl(c) || c == 167 || c == 0x2028 || c == 0x2029
                || Character.getType(c) == Character.FORMAT || Character.getType(c) == Character.SURROGATE);
    }

    public int handle(ServerPlayer p, String input, Function<String, ServerPlayer> lookup, long now) {
        String[] args = input.split(" ", 3);
        if (args.length < 2 || input.length() > 128) return failed(p);
        UUID id = p.getUUID();
        String action = args[0];
        if (action.equals("send") || action.equals("confirm")) {
            if (args.length != 3 || !valid(args[2]) || !RealmAccess.matches(p, CofireRealmStageTags.WHISPER) || !available(p)
                    || this.cooldown.getOrDefault(id, 0L) > now) return failed(p);
            String[] names = args[1].split(",", -1);
            if (names.length > (RealmAccess.matches(p, CofireRealmStageTags.WHISPER_GROUP) ? 3 : 1) || !DailyAura.pay(p, 6 * names.length, true))
                return failed(p);
            if (Concealment.active(p)) {
                if (!action.equals("confirm") || this.warned.getOrDefault(id, -1L) < now) {
                    this.warned.put(id, now + 200);
                    tell(p, "cofire.whisper.confirm");
                    return 0;
                }
            } else if (action.equals("confirm")) return failed(p);
            Set<ServerPlayer> receivers = new LinkedHashSet<>();
            for (String name : names) {
                ServerPlayer other = lookup.apply(name);
                if (other != null && this.accepted.contains(new Pair(p, other)) && this.path(p, other, now, false))
                    receivers.add(other);
            }
            if (receivers.isEmpty() || !DailyAura.pay(p, 6 * receivers.size(), false)) return failed(p);
            this.warned.remove(id);
            Concealment.breakFocus(p);
            this.cooldown.put(id, now + 60);
            for (ServerPlayer other : receivers)
                tell(other, "cofire.whisper.message", p.getGameProfile().name(), args[2]);
            tell(p, receivers.size() == names.length ? "cofire.whisper.sent" : "cofire.whisper.partial");
            return receivers.size();
        }
        if (args.length != 2) return failed(p);
        ServerPlayer other = lookup.apply(args[1]);
        if (other == null || other == p) return failed(p);
        Pair key = new Pair(p, other);
        Pair back = key.reverse();
        switch (action) {
            case "invite" -> {
                if (!RealmAccess.matches(p, CofireRealmStageTags.WHISPER) || this.invites.getOrDefault(id, 0L) > now || this.refused.contains(key)
                        || this.accepted.contains(key) || this.pending.getOrDefault(key, -1L) >= now || !this.path(p, other, now, true))
                    return failed(p);
                this.invites.put(id, now + 60);
                this.pending.put(key, now + 600);
                String name = p.getGameProfile().name();
                tell(other, "cofire.whisper.request", name, name, name);
            }
            case "accept" -> {
                if (this.pending.getOrDefault(back, -1L) < now || !this.path(other, p, now, true)) return failed(p);
                this.pending.remove(back);
                this.accepted.add(back);
                tell(other, "cofire.whisper.accept", p.getGameProfile().name());
            }
            case "deny" -> {
                if (!this.accepted.contains(back) && !this.pending.containsKey(back) && !this.refused.contains(back))
                    return failed(p);
                this.refused.add(back);
                this.pending.remove(back);
                this.accepted.remove(back);
                this.echo.remove(back);
                this.echo.remove(key);
                this.seen.remove(back);
            }
            case "allow" -> {
                if (!this.refused.remove(back)) return failed(p);
            }
            case "echo", "stop" -> {
                if (!this.accepted.contains(key) && !this.accepted.contains(back)) return failed(p);
                if (action.equals("echo")) this.echo.add(key);
                else {
                    this.echo.remove(key);
                    this.seen.remove(key);
                    this.seen.remove(back);
                }
            }
            default -> {
                return failed(p);
            }
        }
        tell(p, "cofire.whisper.handled");
        return 1;
    }

    public static void receive(Request packet, IPayloadContext ctx) {
        if (ctx.player() instanceof ServerPlayer p) {
            MinecraftServer server = p.level().getServer();
            LIVE.handle(p, packet.input(), server.getPlayerList()::getPlayerByName, server.getTickCount());
        }
    }
}
