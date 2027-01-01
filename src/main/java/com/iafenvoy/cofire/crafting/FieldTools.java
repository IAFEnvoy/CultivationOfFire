package com.iafenvoy.cofire.crafting;

import com.iafenvoy.cofire.cultivation.DailyAura;
import com.iafenvoy.cofire.item.FieldRemedy;
import com.iafenvoy.cofire.item.TravelParty;
import com.iafenvoy.cofire.registry.CofireAttachments;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.cofire.talisman.MudTrace;
import com.iafenvoy.cofire.world.TravelFinds;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.nio.charset.StandardCharsets;
import java.util.*;

import static com.iafenvoy.cofire.registry.CofireControlEffects.SILENCE;

public final class FieldTools {
    public record Job(ServerLevel level, BlockPos pos, Item product, long ready) {
    }

    public record Sample(ServerLevel level, BlockPos pos, Vec3 point, long time) {
    }

    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent e) {
        SHIFTS.remove(e.getEntity());
        OFFERS.remove(e.getEntity());
    }

    public static void onPlayerTickPost(PlayerTickEvent.Post e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            onDuty(p);
            if (p.isAlive() && !p.isSpectator()) checkSeals(p);
        }
    }

    public static void onEntityTickPost(EntityTickEvent.Post e) {
        if (!(e.getEntity() instanceof FallingBlockEntity sand)
                || !(sand.level() instanceof ServerLevel level) || !sand.getBlockState().is(BlockTags.SAND)
                || sand.getDeltaMovement().y > -.15) return;
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, sand.getBoundingBox().inflate(1.2))) {
            if (p.isSpectator() || p.isCreative() || p.isInWater() || !p.hasLineOfSight(sand)
                    || p.getCooldowns().isOnCooldown(CofireItems.G_WRAP.get().getDefaultInstance())) continue;
            FieldRemedy.dust(p);
        }
    }

    private static void note(ServerPlayer p, String key, Object... args) {
        p.sendSystemMessage(Component.translatable("cofire.fieldtool." + key, args), true);
    }

    public static void work(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND) return;
        ItemStack main = e.getItemStack();
        BlockPos at = e.getPos();
        ItemStack off = e.getEntity().getOffhandItem();
        boolean rule = main.is(CofireItems.G_RULE.get());
        boolean drum = e.getEntity().isShiftKeyDown() && off.is(CofireItems.CELL.get())
                && (main.is(CofireItems.HIDE.get()) || main.is(CofireItems.LINING_HIDE.get()))
                && e.getLevel().getBlockState(at).is(Blocks.SMITHING_TABLE);
        if (!rule && !drum && !(main.is(CofireItems.CORD.get())
                && off.is(CofireItems.REED_PAPER.get()) && e.getLevel().getBlockState(at).is(Blocks.SMITHING_TABLE)))
            return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isAlive() || !p.mayBuild() || p.isSpectator()
                || !p.isWithinBlockInteractionRange(at, 0) || !LensWork.allowed(p, at)
                || FormationProtection.prevented(p.level(), FormationProtection.Action.ITEM_USE, at, p.getUUID()))
            return;
        if (rule) {
            measure(p, at, main);
            return;
        }
        Vec3 hit = e.getHitVec().getLocation();
        boolean east = hit.x - at.getX() >= .5, south = hit.z - at.getZ() >= .5;
        Item output = drum ? CofireItems.G_DRUM.get() : p.isShiftKeyDown() && !east && !south ? CofireItems.G_WRAP.get() :
                p.isShiftKeyDown() && east && south ? CofireItems.G_TAG.get() : south ? (east ? CofireItems.G_RULE.get() : CofireItems.G_COMB.get())
                        : (east ? CofireItems.G_WATCH.get() : CofireItems.G_STAFF.get());
        Inventory inv = p.getInventory();
        int slot = -1;
        if (drum) {
            if (!TravelFinds.qualified(p, 4)) {
                note(p, "realm");
                return;
            }
            slot = inv.findSlotMatchingItem(CofireItems.TIMBER.get().getDefaultInstance());
            if (slot < 0 || main.getCount() < 2) {
                note(p, "drum_needs");
                return;
            }
        } else if (output == CofireItems.G_STAFF.get() || output == CofireItems.G_WRAP.get()) {
            if (main.getCount() < 2) {
                note(p, "cord");
                return;
            }
        } else {
            boolean ink = output == CofireItems.G_RULE.get() || output == CofireItems.G_TAG.get();
            Item extra = ink ? CofireItems.CINNABAR_MATERIAL.get() : CofireItems.PEG.get();
            slot = inv.findSlotMatchingItem(extra.getDefaultInstance());
            if (slot < 0) {
                note(p, "need", extra.getDefaultInstance().getHoverName());
                return;
            }
        }
        long now = p.level().getGameTime();
        Job job = p.getData(CofireAttachments.FIELD_TOOL_JOB.get()).orElse(null);
        if (job == null || job.level != p.level() || !job.pos.equals(at) || job.product != output) {
            job = new Job(p.level(), at.immutable(), output, now + (drum ? 2800 : 700));
            p.setData(CofireAttachments.FIELD_TOOL_JOB.get(), Optional.of(job));
        }
        ItemStack result = output.getDefaultInstance();
        if (now < job.ready) {
            note(p, "wait", result.getHoverName(), Math.ceilDiv(job.ready - now, 20));
            return;
        }
        if (drum && !DailyAura.pay(p, 19)) {
            note(p, "drum_qi");
            return;
        }
        p.removeData(CofireAttachments.FIELD_TOOL_JOB.get());
        main.consume(drum || slot < 0 ? 2 : 1, p);
        off.consume(1, p);
        if (slot >= 0) inv.getItem(slot).consume(1, p);
        Workshop.finish(new UseOnContext(p, InteractionHand.MAIN_HAND, e.getHitVec()),
                Workshop.Craft.FORGING, UUID.randomUUID(), result, true);
        note(p, "done", result.getHoverName());
        inv.placeItemBackInInventory(result, false);
    }

    private static void measure(ServerPlayer p, BlockPos at, ItemStack tool) {
        ServerLevel level = p.level();
        Vec3 point = MudTrace.freshPrint(level, at);
        Sample first = p.getData(CofireAttachments.STRIDE_SAMPLE.get()).orElse(null);
        if (point == null) {
            p.removeData(CofireAttachments.STRIDE_SAMPLE.get());
            note(p, "none");
            return;
        }
        long now = level.getGameTime();
        if (first == null || first.level != level || now - first.time >= 200 || first.pos.equals(at)
                || !level.hasChunkAt(first.pos) || !first.point.equals(MudTrace.freshPrint(level, first.pos))) {
            p.setData(CofireAttachments.STRIDE_SAMPLE.get(), Optional.of(new Sample(level, at.immutable(), point, now)));
            note(p, "first");
            return;
        }
        p.removeData(CofireAttachments.STRIDE_SAMPLE.get());
        note(p, "span", String.format(Locale.ROOT, "%.2f", first.point.distanceTo(point)));
        tool.hurtAndBreak(1, p, EquipmentSlot.MAINHAND);
    }

    public static void spar(AttackEntityEvent e) {
        ItemStack staff = e.getEntity().getMainHandItem();
        if (!staff.is(CofireItems.G_STAFF.get())) return;
        e.setCanceled(true);
        if (!(e.getEntity() instanceof ServerPlayer p) || p.isSpectator() || !(e.getTarget() instanceof LivingEntity target)
                || !target.isAlive() || target.isSpectator() || !p.hasLineOfSight(target) || p.distanceToSqr(target) > 9
                || p.getCooldowns().isOnCooldown(staff)) return;
        int score = staff.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getIntOr("cofire:taps", 0) + 1;
        CustomData.update(DataComponents.CUSTOM_DATA, staff, t -> t.putInt("cofire:taps", score));
        note(p, "score", score);
        p.getCooldowns().addCooldown(staff, 10);
        staff.hurtAndBreak(1, p, EquipmentSlot.MAINHAND);
    }

    private static final String SEAL = "cofire:bundle_seal", BROKEN = "cofire:bundle_broken";
    // Bundle contents are immutable. Avoid serializing the same cargo every player tick.
    private static final Map<BundleContents, String> MARKS =
            new WeakHashMap<>();

    private static String contents(ServerPlayer p, ItemStack stack, boolean legacy) {
        BundleContents bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
        if (bundle == null) return "";
        if (!legacy) {
            if (bundle.isEmpty()) return "";
            return MARKS.computeIfAbsent(bundle, b -> {
                RegistryOps<Tag> ops = p.registryAccess().createSerializationContext(NbtOps.INSTANCE);
                ArrayList<String> lots = new ArrayList<>();
                for (ItemStack item : b.itemCopyStream().toList()) {
                    Optional<Tag> record = ItemStack.CODEC.encodeStart(ops, item).result();
                    if (record.isEmpty()) return "";
                    lots.add(record.get().toString());
                }
                Collections.sort(lots);
                return "v2:" + UUID.nameUUIDFromBytes(String.join("\n", lots)
                        .getBytes(StandardCharsets.UTF_8));
            });
        }
        List<String> lines = bundle.itemCopyStream().map(i -> BuiltInRegistries.ITEM.getKey(i.getItem()) + "*" + i.getCount()).sorted().toList();
        return String.join(",", lines);
    }

    private static void checkSeals(ServerPlayer p) {
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (!stack.has(DataComponents.BUNDLE_CONTENTS) || !stack.has(DataComponents.CUSTOM_DATA)) continue;
            CompoundTag tag = stack.get(DataComponents.CUSTOM_DATA).copyTag();
            if (!tag.contains(SEAL) || tag.getBooleanOr(BROKEN, false) || contents(p, stack, !tag.getStringOr(SEAL, "").startsWith("v2:")).equals(tag.getStringOr(SEAL, "")))
                continue;
            CustomData.update(DataComponents.CUSTOM_DATA, stack, t -> t.putBoolean(BROKEN, true));
            note(p, "broken");
        }
    }

    private static void seal(ServerPlayer p, ItemStack tool) {
        ItemStack stack = p.getOffhandItem();
        if (!stack.has(DataComponents.BUNDLE_CONTENTS)) {
            note(p, "bundle");
            return;
        }
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        String list = contents(p, stack, tag.contains(SEAL) && !tag.getStringOr(SEAL, "").startsWith("v2:"));
        if (tag.contains(SEAL)) {
            boolean broken = tag.getBooleanOr(BROKEN, false) || !list.equals(tag.getStringOr(SEAL, ""));
            if (broken) CustomData.update(DataComponents.CUSTOM_DATA, stack, t -> t.putBoolean(BROKEN, true));
            note(p, broken ? "broken" : "intact");
            return;
        }
        if (list.isEmpty()) {
            note(p, "bundle");
            return;
        }
        CustomData.update(DataComponents.CUSTOM_DATA, stack, t -> t.putString(SEAL, list));
        note(p, "sealed");
        tool.hurtAndBreak(1, p, EquipmentSlot.MAINHAND);
    }

    private record Shift(String team, ResourceKey<Level> level,
                         long until) {
    }

    private static final Map<ServerPlayer, Shift> SHIFTS = new WeakHashMap<>();

    private static boolean onDuty(ServerPlayer p) {
        Shift shift = SHIFTS.get(p);
        if (shift == null) return false;
        if (!p.isAlive() || p.isSleeping() || p.isSpectator() || p.level().dimension() != shift.level()
                || p.level().getGameTime() >= shift.until() || p.getTeam() == null || !shift.team().equals(p.getTeam().getName())) {
            SHIFTS.remove(p);
            note(p, "off");
            return false;
        }
        return true;
    }

    private record Offer(UUID source, Shift shift, long until) {
    }

    private static final Map<ServerPlayer, Offer> OFFERS = new WeakHashMap<>();

    private static void drum(ServerPlayer p, ItemStack tool) {
        if (!TravelFinds.qualified(p, 4)) {
            note(p, "realm");
            return;
        }
        if (!onDuty(p)) {
            note(p, "duty");
            return;
        }
        if (p.hasEffect(SILENCE)) {
            note(p, "silent");
            return;
        }
        ServerLevel level = p.level();
        boolean rain = level.isRainingAt(p.blockPosition()) && !TravelParty.underCape(p) && !TravelParty.sheltered(p, p.blockPosition());
        if (rain && !p.getOffhandItem().is(CofireItems.FIND_BELL_DEW.get())) {
            note(p, "wet");
            return;
        }
        ServerPlayer next = level.players().stream().filter(q -> q != p && p.isAlliedTo(q) && !q.isSpectator() && q.isAlive()
                        && !q.isSleeping() && !q.hasEffect(SILENCE) && q.getMainHandItem().is(CofireItems.G_WATCH.get())
                        && p.distanceToSqr(q) <= 256 && !onDuty(q) && !q.getCooldowns().isOnCooldown(q.getMainHandItem()))
                .min(Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
        if (next == null) {
            note(p, "nobody");
            return;
        }
        OFFERS.put(next, new Offer(p.getUUID(), SHIFTS.get(p), level.getGameTime() + 40));
        if (rain) p.getOffhandItem().consume(1, p);
        note(next, "offer", p.getDisplayName());
        note(p, "invite", next.getDisplayName());
        level.playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.PLAYERS, 1, .8f);
        p.getCooldowns().addCooldown(tool, 60);
        tool.hurtAndBreak(1, p, EquipmentSlot.MAINHAND);
    }

    private static boolean accept(ServerPlayer p) {
        Offer offer = OFFERS.remove(p);
        if (offer == null) return false;
        if (offer.until <= p.level().getGameTime()) {
            if (offer.until + 40 < p.level().getGameTime()) return false;
            note(p, "miss");
            return true;
        }
        if (!(p.level().getPlayerByUUID(offer.source) instanceof ServerPlayer prior) || !p.isAlliedTo(prior)
                || p.distanceToSqr(prior) > 256 || !onDuty(prior) || SHIFTS.get(prior) != offer.shift
                || prior.hasEffect(SILENCE) || p.hasEffect(SILENCE)) {
            note(p, "miss");
            return true;
        }
        SHIFTS.remove(prior);
        SHIFTS.put(p, new Shift(offer.shift.team, offer.shift.level, offer.shift.until));
        note(prior, "off");
        note(p, "accepted", Math.ceilDiv(offer.shift.until - p.level().getGameTime(), 20));
        return true;
    }

    public static void watch(PlayerInteractEvent.RightClickItem e) {
        ItemStack tool = e.getItemStack();
        if (e.getHand() != InteractionHand.MAIN_HAND || !(tool.is(CofireItems.G_WATCH.get())
                || tool.is(CofireItems.G_DRUM.get()) || tool.is(CofireItems.G_WRAP.get()) || tool.is(CofireItems.G_TAG.get())))
            return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (!(e.getEntity() instanceof ServerPlayer p) || p.isSpectator() || p.getCooldowns().isOnCooldown(tool))
            return;
        if (tool.is(CofireItems.G_DRUM.get())) {
            drum(p, tool);
            return;
        }
        if (tool.is(CofireItems.G_TAG.get())) {
            seal(p, tool);
            return;
        }
        if (tool.is(CofireItems.G_WRAP.get())) {
            p.getCooldowns().addCooldown(tool, 200);
            tool.hurtAndBreak(1, p, EquipmentSlot.MAINHAND);
            note(p, "wrap");
            return;
        }
        if (p.isShiftKeyDown()) {
            if (accept(p)) return;
            if (SHIFTS.remove(p) != null) {
                note(p, "off");
                return;
            }
            if (p.getTeam() == null) {
                note(p, "team");
                return;
            }
            SHIFTS.put(p, new Shift(p.getTeam().getName(), p.level().dimension(), p.level().getGameTime() + 12000));
            note(p, "on");
            return;
        }
        if (p.hasEffect(SILENCE)) {
            note(p, "silent");
            return;
        }
        FieldRemedy.noise(p);
        int count = 0;
        for (ServerPlayer other : p.level().players()) {
            if (other == p || other.hasEffect(SILENCE) || other.isSpectator() || !other.isAlive() || !p.isAlliedTo(other) || !onDuty(other) || p.distanceToSqr(other) > 256)
                continue;
            note(other, "call", p.getDisplayName(), p.getBlockX(), p.getBlockY(), p.getBlockZ());
            count++;
        }
        p.level().playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_COW_BELL.value(), SoundSource.PLAYERS, 1, .8F);
        note(p, "heard", count);
        p.getCooldowns().addCooldown(tool, 100);
        tool.hurtAndBreak(1, p, EquipmentSlot.MAINHAND);
    }
}
