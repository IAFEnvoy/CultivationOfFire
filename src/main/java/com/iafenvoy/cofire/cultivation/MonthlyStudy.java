package com.iafenvoy.cofire.cultivation;

import com.iafenvoy.cofire.registry.CofireAttachments;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.cofire.registry.tag.CofireItemTags;
import com.iafenvoy.mxt.data.aura.Aura;
import com.iafenvoy.mxt.data.cultivation.RealmStage;
import com.iafenvoy.mxt.data.cultivation.SpiritRoot;
import com.iafenvoy.mxt.registry.MxtAttachments;
import com.iafenvoy.mxt.runtime.cultivation.CultivationService;
import com.iafenvoy.saturn.util.formula.FormulaContext;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

public final class MonthlyStudy {
    private static final int DAY = 24000, MONTH = 30 * DAY, FAST_BEAT = MONTH / 150;

    public record Book(int ticks, long year, double spent, String realm, double base, long day, double fast,
                       int proofs) {
        public static final MapCodec<Book> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.intRange(0, MONTH).fieldOf("ticks").forGetter(Book::ticks),
                Codec.LONG.fieldOf("year").forGetter(Book::year),
                Codec.doubleRange(0, 30).fieldOf("spent").forGetter(Book::spent),
                Codec.STRING.fieldOf("realm").forGetter(Book::realm),
                Codec.DOUBLE.optionalFieldOf("base", -1d).forGetter(Book::base),
                Codec.LONG.optionalFieldOf("day", -1L).forGetter(Book::day),
                Codec.DOUBLE.optionalFieldOf("fast", 0d).forGetter(Book::fast),
                Codec.intRange(0, 15).optionalFieldOf("proofs", 0).forGetter(Book::proofs)).apply(i, Book::new));

        public Book dated(long today) {
            long y = today / 360;
            if (this.day == today && this.year == y && this.base >= 0) return this;
            return new Book(this.ticks, y, this.year == y ? this.spent : 0, this.realm, this.base, today, this.day == today ? this.fast : 0, this.proofs);
        }

        /**
         * Daily acceleration resets do not change a quote, but a new annual allowance does.
         */
        public boolean sameSettlement(Book other) {
            return other != null && this.year == other.year && this.realm.equals(other.realm) && this.base == other.base
                    && this.spent == other.spent && this.proofs == other.proofs && this.ticks == other.ticks;
        }

        Book clear() {
            return new Book(0, this.year, this.spent, "", 0, this.day, this.fast, 0);
        }
    }

    public record Quote(Item item, Book month, double extra, long expires) {
    }

    private record Seat(GlobalPos pos, boolean fast) {
    }

    private record Request(Seat seat, long expires) {
    }

    private static final Map<GlobalPos, ServerPlayer> OCCUPIED = new HashMap<>();
    private static final Map<ServerPlayer, Seat> SEATED = new HashMap<>();
    private static final Map<ServerPlayer, Request> REQUESTS = new WeakHashMap<>();

    private record StationHint(StudyStation.Bonus bonus, String applied) {
    }

    private static final Map<ServerPlayer, StationHint> STATIONS = new WeakHashMap<>();

    private static double monthlyRate(ServerPlayer p, FormulaContext ctx, boolean query) {
        List<Holder<SpiritRoot>> roots = p.getData(MxtAttachments.SPIRIT_IDENTITY).activeSpiritRoots();
        double multiplier = roots.isEmpty() ? 1 : roots.getFirst().value().cultivationMultiplier().evaluate(ctx);
        if (!Double.isFinite(multiplier) || multiplier <= 0) return 0;
        double base = 10 * multiplier * LandSurvey.report(p, query);
        StudyStation.Bonus bonus = StudyStation.highest(p);
        if (bonus.value() == 0) {
            if (STATIONS.remove(p) != null || query) tell(p, "station_idle", decimal(bonus.rate(base)));
        } else {
            StationHint hint = new StationHint(bonus, decimal(bonus.applied(base)));
            if (!hint.equals(STATIONS.put(p, hint)) || query)
                tell(p, "station", p.level().getBlockState(bonus.pos()).getBlock().getName(),
                        bonus.pos().toShortString(), bonus.value(), hint.applied(), decimal(bonus.rate(base)));
        }
        return bonus.rate(base);
    }

    private static final Map<ServerPlayer, Integer> BEATS = new WeakHashMap<>();

    static boolean seated(ServerPlayer player) {
        return SEATED.containsKey(player);
    }

    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent e) {
        release(e.getEntity());
    }

    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        release(e.getEntity());
    }

    public static void onLivingDeath(LivingDeathEvent e) {
        release(e.getEntity());
    }

    public static void onServerStopped(ServerStoppedEvent e) {
        OCCUPIED.clear();
        SEATED.clear();
        REQUESTS.clear();
        BEATS.clear();
        STATIONS.clear();
    }

    public static void onPlayerTickPost(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer p && p.hasData(CofireAttachments.MONTHLY_STUDY.get())) advance(p);
    }

    private static boolean fit(ServerPlayer p) {
        return p.isAlive() && !p.isSpectator() && p.getFoodData().getFoodLevel() > 0
                && p.getHealth() >= p.getMaxHealth() && !p.getData(MxtAttachments.CULTIVATION).cultivating()
                && p.getData(MxtAttachments.TRIBULATION).tribulation().isEmpty();
    }

    private static String realm(ServerPlayer p) {
        Holder<RealmStage> rank = RealmAccess.current(p);
        return rank == null ? "" : rank.unwrapKey().orElseThrow().identifier().toString();
    }

    private static void tell(ServerPlayer p, String key, Object... args) {
        p.sendSystemMessage(Component.translatable("cofire.study." + key, args));
    }

    private static void release(Object player) {
        REQUESTS.remove(player);
        BEATS.remove(player);
        Seat seat = SEATED.remove(player);
        if (seat != null) OCCUPIED.remove(seat.pos, player);
    }

    private static boolean standing(ServerPlayer p, GlobalPos pos) {
        return p.level().dimension().equals(pos.dimension()) && p.blockPosition().equals(pos.pos())
                && p.onGround() && p.level().getBlockState(pos.pos()).is(BlockTags.WOOL_CARPETS)
                && p.level().mayInteract(p, pos.pos()) && !WatchMeals.ledger(p).running();
    }

    private static long time(ServerPlayer p) {
        return p.level().getServer().overworld().getGameTime();
    }

    private static Book book(ServerPlayer p) {
        Book saved = p.getData(CofireAttachments.MONTHLY_STUDY.get());
        Book b = saved.dated(time(p) / DAY);
        if (b.base >= 0) {
            if (b != saved) p.setData(CofireAttachments.MONTHLY_STUDY.get(), b);
            return b;
        }
        // Legacy months stored remaining ticks out of one day and paid nothing until collection.
        int remaining = Math.min(DAY, b.ticks);
        double paid = 0;
        if (!b.realm.isEmpty() && b.realm.equals(realm(p))) {
            Holder.Reference<Aura> aura = DailyAura.require(p);
            paid = CultivationService.addProgressForChain(p, aura, 3.5 * (DAY - remaining) / DAY, FormulaContext.of(p));
        }
        Book migrated = new Book(remaining * 30, b.year, b.spent, b.realm, paid, b.day, 0, 0);
        p.setData(CofireAttachments.MONTHLY_STUDY.get(), migrated);
        return migrated;
    }

    private static void advance(ServerPlayer p) {
        Book raw = p.getData(CofireAttachments.MONTHLY_STUDY.get());
        if (raw.realm.isEmpty()) return;
        Book b = book(p);
        if (b.ticks == 0) return;
        Seat seat = SEATED.get(p);
        if (!fit(p) || !Introspection.rested(p) || (seat != null && !standing(p, seat.pos))) {
            if (seat != null) tell(p, "left");
            release(p);
            return;
        }
        if (BEATS.merge(p, 1, Integer::sum) < 20) return;
        BEATS.remove(p);
        if (!b.realm.equals(realm(p))) {
            release(p);
            p.setData(CofireAttachments.MONTHLY_STUDY.get(), b.clear());
            return;
        }
        boolean fast = seat != null && seat.fast;
        int duration = Math.min(b.ticks, fast ? FAST_BEAT : 20);
        if (fast) duration = Math.min(duration, (int) Math.floor(3 * MONTH - b.fast + 1e-6));
        if (duration <= 0) {
            release(p);
            tell(p, "limit");
            return;
        }
        Holder.Reference<Aura> aura = DailyAura.require(p);
        FormulaContext ctx = FormulaContext.of(p);
        double room = CultivationService.remainingProgressForChain(p.getData(MxtAttachments.CULTIVATION), aura, ctx);
        double rate = monthlyRate(p, ctx, false);
        if (rate <= 0) {
            release(p);
            return;
        }
        double expected = rate * (seat == null ? .35 : .90) * duration / MONTH;
        double gained = CultivationService.addProgressForChain(p, aura, Math.min(room, expected), ctx);
        boolean full = gained <= 0 || room - gained < 1e-7;
        double used = fast ? duration * Math.min(1, gained / expected) : 0;
        Book next = new Book(b.ticks - duration, b.year, b.spent, b.realm, b.base + gained, b.day, b.fast + used, b.proofs);
        p.setData(CofireAttachments.MONTHLY_STUDY.get(), full ? next.clear() : next);
        if (full || next.ticks == 0 || fast && next.fast >= 3 * MONTH - 1e-6) {
            release(p);
            tell(p, full ? "full" : next.ticks == 0 ? "ready" : "limit");
        }
    }

    private static void retreat(ServerPlayer p, GlobalPos pos, Book b) {
        if (SEATED.containsKey(p)) {
            release(p);
            tell(p, "left");
            return;
        }
        boolean fast = p.getOffhandItem().is(Items.CLOCK);
        if (!standing(p, pos) || !Introspection.rested(p)) {
            tell(p, "seat");
            return;
        }
        if (OCCUPIED.containsKey(pos)) {
            tell(p, "busy");
            return;
        }
        if (fast && b.fast >= 3 * MONTH - 1e-6) {
            tell(p, "limit");
            return;
        }
        Seat seat = new Seat(pos, fast);
        Request request = REQUESTS.get(p);
        if (request == null || !request.seat.equals(seat) || request.expires <= time(p)) {
            REQUESTS.put(p, new Request(seat, time(p) + 100));
            tell(p, fast ? "fast" : "normal", decimal((double) b.ticks / MONTH), decimal(3 - b.fast / MONTH));
            return;
        }
        REQUESTS.remove(p);
        BEATS.remove(p);
        SEATED.put(p, seat);
        OCCUPIED.put(pos, p);
        tell(p, "seated");
    }

    private static int cap(ItemStack s) {
        if (s.is(CofireItems.DROP.get())) return 3;
        if (s.is(CofireItems.RESIN.get())) return 4;
        if (s.is(CofireItems.EMBER_CORE.get())) return 5;
        if (s.is(CofireItems.MARROW.get()) || s.is(CofireItems.CLAY.get())) return 6;
        if (s.is(CofireItems.BEE_BREAD.get())) return 8;
        return s.is(CofireItems.SHARD.get()) ? 10 : 0;
    }

    private static final int HEARTH = 1, SOIL = 2, REFORGE = 4, HIVE = 8;

    static void witness(ServerPlayer p, boolean hearth) {
        ItemStack sample = p.getOffhandItem();
        int bit = hearth ? HEARTH : SOIL;
        if (!sample.is(hearth ? CofireItems.EMBER_CORE.get() : CofireItems.CLAY.get())) return;
        recordProof(p, bit, "cofire:zhuji", sample);
    }

    public static void witnessReforge(ServerPlayer p) {
        if (p.gameMode.getGameModeForPlayer().isSurvival())
            recordProof(p, REFORGE, "cofire:jindan", CofireItems.MARROW.get().getDefaultInstance());
    }

    static void witnessHive(ServerPlayer p) {
        recordProof(p, HIVE, "cofire:yuanying", CofireItems.BEE_BREAD.get().getDefaultInstance());
    }

    private static void recordProof(ServerPlayer p, int bit, String required, ItemStack sample) {
        Book b = book(p);
        if (b.ticks <= 0 || (b.proofs & bit) != 0 || !b.realm.equals(required) || !b.realm.equals(realm(p))) return;
        p.setData(CofireAttachments.MONTHLY_STUDY.get(), new Book(b.ticks, b.year, b.spent, b.realm, b.base, b.day, b.fast, b.proofs | bit));
        tell(p, bit == HIVE ? "hive" : bit == REFORGE ? "reforge" : "proof", sample.getHoverName());
    }

    private static boolean verified(Book b, ItemStack stack) {
        if (b.realm.equals("cofire:yuanying")) return (b.proofs & HIVE) != 0 && stack.is(CofireItems.BEE_BREAD.get());
        if (b.realm.equals("cofire:jindan")) return (b.proofs & REFORGE) != 0 && stack.is(CofireItems.MARROW.get());
        return b.realm.equals("cofire:zhuji") && (
                (b.proofs & HEARTH) != 0 && stack.is(CofireItems.EMBER_CORE.get()) ||
                        (b.proofs & SOIL) != 0 && stack.is(CofireItems.CLAY.get()));
    }

    /**
     * Pure preview for integrations. The room includes the base contribution.
     */
    public static double bonus(String rank, double base, int limit, double spent, double room) {
        return bonus(rank, base, limit, spent, room, false);
    }

    private static double bonus(String rank, double base, int limit, double spent, double room, boolean proof) {
        if (!Double.isFinite(base) || !Double.isFinite(spent) || !Double.isFinite(room)
                || base <= 0 || spent < 0 || limit <= 0) return 0;
        double rate = switch (rank) {
            case "cofire:lianqi" -> .25;
            case "cofire:zhuji" -> proof ? .25 : .05;
            case "cofire:jindan", "cofire:yuanying" -> proof ? .25 : 0;
            default -> 0;
        };
        return Math.max(0, Math.min(Math.min(base * rate, limit), Math.min(30 - spent, room - base)));
    }

    private static String decimal(double value) {
        return BigDecimal.valueOf(value).setScale(6, RoundingMode.HALF_UP)
                .stripTrailingZeros().toPlainString();
    }

    public static void use(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !event.getEntity().isShiftKeyDown()
                || !event.getLevel().getBlockState(event.getPos()).is(BlockTags.WOOL_CARPETS)) return;
        ItemStack stack = event.getItemStack();
        int limit = cap(stack);
        if (!stack.isEmpty() && !stack.is(CofireItemTags.WATCH_RATIONS) && limit == 0) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!(event.getEntity() instanceof ServerPlayer p) || !p.gameMode.getGameModeForPlayer().isSurvival()
                || !p.level().mayInteract(p, event.getPos()) || p.getEyePosition().distanceToSqr(event.getPos().getCenter()) > 25)
            return;
        Book b = book(p);
        String rank = realm(p);
        if (!fit(p) || rank.isEmpty()) {
            tell(p, "rest");
            return;
        }
        Holder.Reference<Aura> aura = DailyAura.require(p);
        FormulaContext ctx = FormulaContext.of(p);
        CultivationService.BreakthroughPreview status = CultivationService.preview(p, aura, ctx);
        double room = status.requiredProgress() == null ? 0 : status.requiredProgress() - status.progress();
        if (room <= 1e-7) {
            tell(p, "full");
            return;
        }
        monthlyRate(p, ctx, true);
        long now = time(p);
        if (!b.realm.equals(rank)) {
            if (!stack.is(CofireItemTags.WATCH_RATIONS)) {
                tell(p, "food");
                return;
            }
            if (!Introspection.rested(p) || !p.onGround()) {
                tell(p, "seat");
                return;
            }
            release(p);
            stack.consume(1, p);
            p.removeData(CofireAttachments.STUDY_QUOTE.get());
            p.setData(CofireAttachments.MONTHLY_STUDY.get(), new Book(MONTH, b.year, b.spent, rank, 0, b.day, b.fast, 0));
            tell(p, "start");
            return;
        }
        if (b.ticks > 0) {
            if (stack.isEmpty() && (SEATED.containsKey(p) || p.blockPosition().equals(event.getPos())))
                retreat(p, GlobalPos.of(p.level().dimension(), event.getPos().immutable()), b);
            else tell(p, "waiting", decimal(b.base), decimal((double) b.ticks / MONTH));
            return;
        }
        if (stack.is(CofireItemTags.WATCH_RATIONS)) {
            tell(p, "ready");
            return;
        }
        double extra = bonus(rank, b.base, limit, b.spent, room + b.base, verified(b, stack));
        if (limit > 0 && extra <= 1e-7) {
            tell(p, "refused");
            return;
        }
        Quote q = p.getData(CofireAttachments.STUDY_QUOTE.get());
        if (q.item != stack.getItem() || !b.sameSettlement(q.month) || q.extra != extra || now >= q.expires) {
            p.setData(CofireAttachments.STUDY_QUOTE.get(), new Quote(stack.getItem(), b, extra, now + 100));
            tell(p, "preview", decimal(b.base), decimal(extra));
            return;
        }
        double paid = extra > 0 ? CultivationService.addProgressForChain(p, aura, extra, ctx) : 0;
        if (extra > 0 && paid <= 0) {
            tell(p, "full");
            return;
        }
        if (paid > 0) stack.consume(1, p);
        p.removeData(CofireAttachments.STUDY_QUOTE.get());
        p.setData(CofireAttachments.MONTHLY_STUDY.get(), new Book(0, b.year, Math.min(30, b.spent + paid), "", 0, b.day, b.fast, 0));
        PracticeNotes.settle(p, rank, b.base, paid);
        tell(p, "done", decimal(paid), decimal(30 - b.spent - paid));
    }
}
