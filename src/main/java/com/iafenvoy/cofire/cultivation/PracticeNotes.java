package com.iafenvoy.cofire.cultivation;

import com.iafenvoy.cofire.crafting.Workshop;
import com.iafenvoy.cofire.registry.CofireAttachments;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.cofire.registry.CofireResourceKeys;
import com.iafenvoy.cofire.talisman.RainLamp;
import com.iafenvoy.cofire.world.Flame;
import com.iafenvoy.cofire.world.FlameGift;
import com.iafenvoy.cofire.world.FlameStudy;
import com.iafenvoy.cofire.world.WorldAccess;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jspecify.annotations.NonNull;

import java.util.*;

public final class PracticeNotes extends Item {
    private record Month(Identifier realm, double base, double aid) {
        public static final Codec<Month> CODEC = RecordCodecBuilder.create(i -> i.group(
                Identifier.CODEC.fieldOf("realm").forGetter(Month::realm),
                Codec.DOUBLE.fieldOf("base").forGetter(Month::base),
                Codec.DOUBLE.fieldOf("aid").forGetter(Month::aid)
        ).apply(i, Month::new));
    }

    public record History(Optional<Month> previous, Optional<Month> latest) {
        public static final MapCodec<History> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Month.CODEC.optionalFieldOf("previous").forGetter(History::previous),
                Month.CODEC.optionalFieldOf("latest").forGetter(History::latest)
        ).apply(i, History::new));
    }

    public record Draft(GlobalPos desk, long ready) {
    }

    public PracticeNotes(Properties props) {
        super(props);
    }

    static void settle(ServerPlayer p, String realm, double base, double aid) {
        History before = p.getData(CofireAttachments.PRACTICE_HISTORY.get());
        p.setData(CofireAttachments.PRACTICE_HISTORY.get(), new History(before.latest, Optional.of(new Month(Identifier.parse(realm), base, aid))));
        p.removeData(CofireAttachments.PRACTICE_DRAFT.get());
        if (before.latest.isEmpty()) say(p, "first");
    }

    private static void say(ServerPlayer p, String key, Object... args) {
        p.sendSystemMessage(Component.translatable("cofire.practice." + key, args));
    }

    public static void write(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !e.getEntity().isShiftKeyDown()
                || !e.getItemStack().is(CofireItems.REED_PAPER.get())
                || !e.getEntity().getOffhandItem().is(CofireItems.CINNABAR_MATERIAL.get())
                || !e.getLevel().getBlockState(e.getPos()).is(Blocks.CRAFTING_TABLE)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isAlive() || p.isSpectator()
                || !p.isWithinBlockInteractionRange(e.getPos(), 0) || !WorldAccess.allows(p.level(), p, e.getPos(), FormationProtection.Action.INTERACT))
            return;
        History history = p.getData(CofireAttachments.PRACTICE_HISTORY.get());
        if (history.latest.isEmpty()) {
            say(p, "empty");
            return;
        }
        long now = p.level().getGameTime();
        GlobalPos desk = GlobalPos.of(p.level().dimension(), e.getPos().immutable());
        Draft draft = p.getData(CofireAttachments.PRACTICE_DRAFT.get()).orElse(null);
        if (draft == null || !draft.desk.equals(desk)) {
            p.setData(CofireAttachments.PRACTICE_DRAFT.get(), Optional.of(new Draft(desk, now + 400)));
            say(p, "wait", 20);
            return;
        }
        if (now < draft.ready) {
            say(p, "wait", Math.ceilDiv(draft.ready - now, 20));
            return;
        }
        ItemStack result = CofireItems.TEXT_PRACTICE.get().getDefaultInstance();
        NbtOps ops = NbtOps.INSTANCE;
        Tag snapshot = History.CODEC.codec().encodeStart(ops, history).getOrThrow();
        CustomData.update(DataComponents.CUSTOM_DATA, result, t -> t.put("cofire:practice", snapshot));
        p.removeData(CofireAttachments.PRACTICE_DRAFT.get());
        p.getMainHandItem().consume(1, p);
        p.getOffhandItem().consume(1, p);
        p.getInventory().placeItemBackInInventory(result, false);
        show(p, history);
    }

    private static String value(double n) {
        return String.format(Locale.ROOT, "%.3f", n);
    }

    private static void line(ServerPlayer p, String key, Month m) {
        say(p, key, Component.translatable(m.realm.toLanguageKey("mxt.realm_stage")), value(m.base), value(m.aid), value(m.base + m.aid));
    }

    private static void show(ServerPlayer p, History history) {
        if (history.latest.isEmpty()) {
            say(p, "empty");
            return;
        }
        Month current = history.latest.get();
        history.previous.ifPresent(old -> line(p, "previous", old));
        line(p, "latest", current);
        history.previous.ifPresent(old -> say(p, "delta", value(current.base - old.base), value(current.aid - old.aid)));
    }

    private record Prospect(Identifier id, Flame flame, int priority, int tier, int required) {
    }

    private static void guide(ServerPlayer p) {
        Registry<Flame> registry = p.registryAccess().lookupOrThrow(CofireResourceKeys.FLAME);
        HashSet<Identifier> known = new HashSet<>(FlameGift.known(p));
        known.removeIf(id -> Flame.lookup(p.registryAccess(), id).flatMap(Flame::gift).isEmpty());
        ArrayList<Prospect> candidates = new ArrayList<>();
        Map<Workshop.Craft, Integer> totals = FlameStudy.totals(p);
        for (Flame flame : registry) {
            Identifier id = registry.getKey(flame);
            if (id == null || known.contains(id) || flame.gift().isEmpty()) continue;
            FlameGift gift = flame.gift().get();
            boolean studied = gift.study().isEmpty() || gift.study().get().eligible(p, totals);
            int priority = gift.required() > known.size() ? 3 : !studied ? 2 : FlameGift.personallyDrawn(p, id) ? 0 : 1;
            candidates.add(new Prospect(id, flame, priority, gift.tier(), gift.required()));
        }
        if (candidates.isEmpty()) {
            say(p, "complete", known.size());
            return;
        }
        candidates.sort(Comparator.comparingInt(Prospect::priority)
                .thenComparingInt(Prospect::required).thenComparingInt(Prospect::tier).thenComparing(Prospect::id));
        CompoundTag data = p.getPersistentData();
        long now = p.level().getGameTime();
        int index = 0;
        if (now < data.getLongOr("cofire:guide_until", 0)) {
            String last = data.getStringOr("cofire:guide_flame", "");
            for (int i = 0; i < candidates.size(); i++)
                if (candidates.get(i).id.toString().equals(last)) {
                    index = (i + 1) % candidates.size();
                    break;
                }
        }
        Prospect pick = candidates.get(index);
        data.putString("cofire:guide_flame", pick.id.toString());
        data.putLong("cofire:guide_until", now + 400);
        say(p, "guide", known.size(), index + 1, candidates.size(), pick.flame.foundation().value().getName());
        p.sendSystemMessage(RainLamp.describe(p, pick.id, pick.flame));
        if (p.getOffhandItem().is(Items.PAPER)) RainLamp.showSources(p, pick.flame);
    }

    @Override
    public @NonNull InteractionResult use(@NonNull Level level, @NonNull Player player, @NonNull InteractionHand hand) {
        if (player instanceof ServerPlayer p) {
            if (p.isShiftKeyDown()) {
                guide(p);
                p.getCooldowns().addCooldown(p.getItemInHand(hand), 10);
                return InteractionResult.SUCCESS;
            }
            CompoundTag tag = p.getItemInHand(hand).getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
            Optional<History> history = tag.getCompound("cofire:practice").flatMap(t -> History.CODEC.codec().parse(NbtOps.INSTANCE, t).result());
            show(p, history.orElseGet(() -> p.getData(CofireAttachments.PRACTICE_HISTORY.get())));
        }
        return InteractionResult.SUCCESS;
    }
}
