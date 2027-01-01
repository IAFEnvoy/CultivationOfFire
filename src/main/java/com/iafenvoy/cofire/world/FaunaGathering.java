package com.iafenvoy.cofire.world;

import com.iafenvoy.cofire.alchemy.BrineGathering;
import com.iafenvoy.cofire.block.VeinSite;
import com.iafenvoy.cofire.registry.CofireAttachments;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.cofire.registry.CofireResourceKeys;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.*;

public record FaunaGathering(Holder<EntityType<?>> animal, Optional<Holder<Item>> tool, Holder<Item> result,
                             Identifier group, Site site, boolean named, boolean adult, int season, int heal,
                             Optional<Holder<Item>> alternate) {
    public enum Site {COAST, RIDGE, CAVE_LIGHT, WET, WARM_DAY, RIVER, FOREST, SNOW, DEEP, HIGH, SEA, SEA_CAVE}

    public static final Codec<FaunaGathering> CODEC = RecordCodecBuilder.create(i -> i.group(
            BuiltInRegistries.ENTITY_TYPE.holderByNameCodec().fieldOf("animal").forGetter(FaunaGathering::animal),
            BuiltInRegistries.ITEM.holderByNameCodec().optionalFieldOf("tool").forGetter(FaunaGathering::tool),
            BuiltInRegistries.ITEM.holderByNameCodec().fieldOf("result").forGetter(FaunaGathering::result),
            Identifier.CODEC.fieldOf("group").forGetter(FaunaGathering::group),
            Codec.stringResolver(s -> s.name().toLowerCase(Locale.ROOT), s -> {
                for (Site value : Site.values()) if (value.name().toLowerCase(Locale.ROOT).equals(s)) return value;
                return null;
            }).fieldOf("site").forGetter(FaunaGathering::site),
            Codec.BOOL.optionalFieldOf("named", false).forGetter(FaunaGathering::named),
            Codec.BOOL.optionalFieldOf("adult", false).forGetter(FaunaGathering::adult),
            Codec.intRange(-1, 3).optionalFieldOf("season", -1).forGetter(FaunaGathering::season),
            Codec.intRange(0, 100).optionalFieldOf("heal", 0).forGetter(FaunaGathering::heal),
            BuiltInRegistries.ITEM.holderByNameCodec().optionalFieldOf("alternate").forGetter(FaunaGathering::alternate)
    ).apply(i, FaunaGathering::new));

    // Either previous player damage or a paid rescue permanently closes this animal's care route.

    public static void onLivingDamagePost(LivingDamageEvent.Post event) {
        LivingEntity animal = event.getEntity();
        if (event.getHealthDamage() <= 0 || !(event.getSource().getEntity() instanceof ServerPlayer)
                || animal instanceof ServerPlayer || animal.level().isClientSide()) return;
        if (animal.getType() == EntityType.DOLPHIN || animal.registryAccess().lookupOrThrow(CofireResourceKeys.FAUNA).stream().anyMatch(r -> r.heal > 0 && r.animal.value() == animal.getType()))
            animal.setData(CofireAttachments.FAUNA_CARE_CLOSED.get(), true);
    }

    private static final Identifier CARP = Identifier.parse("cofire:carp");

    public static void fish(ItemFishedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer
                || !player.gameMode.getGameModeForPlayer().isSurvival() || !player.getOffhandItem().is(Items.BOWL))
            return;
        ServerLevel level = player.level();
        FishingHook hook = event.getHookEntity();
        BlockPos pos = hook.blockPosition();
        if (level != hook.level() || level.dimension() != Level.OVERWORLD || !river(level, pos)
                || !WorldAccess.allows(level, player, pos, FormationProtection.Action.ENTITY_INTERACT)) return;
        LevelChunk chunk = level.getChunkAt(pos);
        long current = level.getGameTime() / 72000;
        Map<Identifier, Long> ledger = chunk.getData(CofireAttachments.FAUNA_TAKEN.get());
        if (ledger.getOrDefault(CARP, -1L) >= current) return;
        for (ItemStack caught : event.getDrops()) {
            if (caught.isEmpty() || !caught.is(Items.SALMON)) continue;
            // 26.1.2 copies the list but shares its stacks. FishingHook iterates the original list.
            caught.shrink(1);
            HashMap<Identifier, Long> next = new HashMap<>(ledger);
            next.put(CARP, current);
            chunk.setData(CofireAttachments.FAUNA_TAKEN.get(), Map.copyOf(next));
            ItemStack output = CofireItems.BEAST_CARP_B.get().getDefaultInstance();
            player.getInventory().placeItemBackInInventory(output, false);
            return;
        }
    }

    private static boolean river(Level level, BlockPos pos) {
        return level.getBiome(pos).unwrapKey().orElseThrow().identifier().getPath().matches(".*(river|swamp).*")
                && BrineGathering.wet(level, pos);
    }

    private static final Identifier BEE = Identifier.parse("cofire:bee");
    private static final Identifier WHALE = Identifier.parse("cofire:whale");
    private static final Identifier STAG_RITE = Identifier.parse("cofire:rite_stag");

    public static void gatherBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !event.getEntity().isShiftKeyDown()
                || !event.getEntity().isAlive() || event.getEntity() instanceof FakePlayer) return;
        BlockPos pos = event.getPos();
        BlockState state = event.getLevel().getBlockState(pos);
        ItemStack held = event.getItemStack();
        boolean nest = state.is(Blocks.BEE_NEST) && (held.isEmpty() || held.is(Items.SHEARS));
        if (!nest && !(state.is(Blocks.BONE_BLOCK) && held.is(CofireItems.BEAST_STAG_B.get()))) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        DeferredItem<Item> product = nest ? (held.isEmpty() ? CofireItems.BEAST_BEE_B : CofireItems.BEAST_BEE_A) : CofireItems.BEAST_STAG_A;
        String key = claimBlock(player, pos, nest);
        ItemStack output = product.get().getDefaultInstance();
        player.sendSystemMessage(Component.translatable("cofire.fauna." + key, output.getHoverName()), true);
        if (key.equals("success")) player.getInventory().placeItemBackInInventory(output, false);
    }

    private static String claimBlock(ServerPlayer player, BlockPos pos, boolean nest) {
        ServerLevel level = player.level();
        if (level.dimension() != Level.OVERWORLD || !player.gameMode.getGameModeForPlayer().isSurvival()
                || player.getEyePosition().distanceToSqr(pos.getCenter()) > 25 || !WorldAccess.allows(level, player, pos, FormationProtection.Action.INTERACT))
            return "denied";
        LevelChunk chunk = level.getChunkAt(pos);
        Map<Identifier, Long> ledger = chunk.getData(CofireAttachments.FAUNA_TAKEN.get());
        Identifier group = nest ? BEE : STAG_RITE;
        long current = level.getGameTime() / 72000;
        if (ledger.getOrDefault(group, -1L) >= current || !nest && player.getData(CofireAttachments.STAG_RITE_SEASON.get()) >= current)
            return "local_limit";
        ItemStack held = player.getMainHandItem();
        if (nest) {
            BlockState state = level.getBlockState(pos);
            if (state.getValue(BeehiveBlock.HONEY_LEVEL) != 5 || CampfireBlock.isSmokeyPos(level, pos)) return "honey";
            if (!level.setBlockAndUpdate(pos, state.setValue(BeehiveBlock.HONEY_LEVEL, 0))) return "denied";
            if (!held.isEmpty()) held.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        } else {
            if (current % 4 != 3 || Math.floorMod(level.getOverworldClockTime(), 24000) >= 3500
                    || pos.getY() < 112 || !level.canSeeSky(pos.above())) return "rite";
            player.setData(CofireAttachments.STAG_RITE_SEASON.get(), current);
            held.shrink(1);
        }
        HashMap<Identifier, Long> next = new HashMap<>(chunk.getData(CofireAttachments.FAUNA_TAKEN.get()));
        next.put(group, current);
        chunk.setData(CofireAttachments.FAUNA_TAKEN.get(), Map.copyOf(next));
        return "success";
    }

    private static void wreck(LivingDropsEvent event) {
        LivingEntity target = event.getEntity();
        Level level = target.level();
        BlockPos pos = target.blockPosition();
        if (level.isClientSide() || level.dimension() != Level.OVERWORLD || target.getData(CofireAttachments.FAUNA_CARE_CLOSED.get())
                || !event.getSource().is(DamageTypes.DROWN) || event.getSource().getEntity() != null
                || !coast(level, pos) || !BrineGathering.wet(level, pos)) return;
        LevelChunk chunk = level.getChunkAt(pos);
        Map<Identifier, Long> ledger = chunk.getData(CofireAttachments.FAUNA_TAKEN.get());
        long current = level.getGameTime() / 72000;
        if (ledger.getOrDefault(WHALE, -1L) >= current || target.getData(CofireAttachments.FAUNA_LAST.get()) >= current)
            return;
        HashMap<Identifier, Long> next = new HashMap<>(ledger);
        next.put(WHALE, current);
        chunk.setData(CofireAttachments.FAUNA_TAKEN.get(), Map.copyOf(next));
        event.getDrops().add(new ItemEntity(level, target.getX(), target.getY(), target.getZ(),
                CofireItems.BEAST_WHALE_A.get().getDefaultInstance()));
    }

    private static boolean coast(Level level, BlockPos pos) {
        return pos.getY() <= 72 && level.getBiome(pos).unwrapKey().orElseThrow().identifier().getPath().matches(".*(beach|shore|ocean).*");
    }

    public static void hunt(LivingDropsEvent event) {
        if (event.getEntity().getType() == EntityType.DOLPHIN && event.getSource().getEntity() == null) {
            wreck(event);
            return;
        }
        if (!(event.getSource().getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer
                || !player.gameMode.getGameModeForPlayer().isSurvival()) return;
        LivingEntity target = event.getEntity();
        ServerLevel level = player.level();
        BlockPos pos = target.blockPosition();
        if (level != target.level() || level.dimension() != Level.OVERWORLD || !WorldAccess.allows(level, player, pos, FormationProtection.Action.ENTITY_INTERACT))
            return;
        List<FaunaGathering> matches = level.registryAccess().lookupOrThrow(CofireResourceKeys.FAUNA).stream()
                .filter(r -> r.tool.isEmpty() && r.animal.value() == target.getType()).limit(2).toList();
        if (matches.size() != 1) return;
        FaunaGathering rule = matches.getFirst();
        long current = level.getGameTime() / 72000;
        if (!rule.eligible(target, current) || !rule.suitable(level, pos)) return;
        LevelChunk chunk = level.getChunkAt(pos);
        Map<Identifier, Long> ledger = chunk.getData(CofireAttachments.FAUNA_TAKEN.get());
        if (target.getData(CofireAttachments.FAUNA_LAST.get()) >= current || ledger.getOrDefault(rule.group, -1L) >= current)
            return;
        ItemStack held = player.getMainHandItem();
        Holder<Item> product = held.is(ItemTags.AXES) || held.is(Items.SHEARS) ? rule.alternate.orElse(rule.result) : rule.result;
        HashMap<Identifier, Long> next = new HashMap<>(ledger);
        next.put(rule.group, current);
        chunk.setData(CofireAttachments.FAUNA_TAKEN.get(), Map.copyOf(next));
        HashMap<Identifier, Long> hunted = new HashMap<>(chunk.getData(CofireAttachments.FAUNA_HUNTED.get()));
        hunted.put(rule.group, current);
        chunk.setData(CofireAttachments.FAUNA_HUNTED.get(), Map.copyOf(hunted));
        target.setData(CofireAttachments.FAUNA_LAST.get(), current);
        ItemStack output = product.value().getDefaultInstance();
        player.getInventory().placeItemBackInInventory(output, false);
    }

    private boolean eligible(LivingEntity target, long current) {
        return (!this.named || target.hasCustomName()) && (!this.adult || !target.isBaby()) && (this.season < 0 || current % 4 == this.season);
    }

    public static void interact(PlayerInteractEvent.EntityInteractSpecific event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !event.getEntity().isShiftKeyDown()
                || !(event.getTarget() instanceof LivingEntity target) || event.getItemStack().isEmpty()) return;
        List<FaunaGathering> matches = event.getLevel().registryAccess().lookupOrThrow(CofireResourceKeys.FAUNA).stream()
                .filter(r -> r.animal.value() == target.getType() && r.tool.isPresent() && event.getItemStack().is(r.tool.get())).limit(2).toList();
        if (matches.isEmpty()) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getEntity() instanceof ServerPlayer player && !(player instanceof FakePlayer)) {
            FaunaGathering rule = matches.getFirst();
            String key = matches.size() == 1 ? rule.take(player, target) : "ambiguous";
            player.sendSystemMessage(Component.translatable("cofire.fauna." + key, rule.result.value().getDefaultInstance().getHoverName()), true);
        }
    }

    private String take(ServerPlayer player, LivingEntity target) {
        ServerLevel level = player.level();
        BlockPos pos = target.blockPosition();
        if (!player.isAlive() || !target.isAlive() || level != target.level() || level.dimension() != Level.OVERWORLD
                || !player.gameMode.getGameModeForPlayer().isSurvival() || !player.isWithinEntityInteractionRange(target, 0)
                || !player.hasLineOfSight(target) || !WorldAccess.allows(level, player, pos, FormationProtection.Action.ENTITY_INTERACT))
            return "denied";
        long current = level.getGameTime() / 72000;
        if (this.named && !target.hasCustomName()) return "named";
        if (this.adult && target.isBaby()) return "adult";
        if (this.season >= 0 && current % 4 != this.season) return "season";
        if (!this.suitable(level, pos)) return this.site.name().toLowerCase(Locale.ROOT);
        LevelChunk chunk = level.getChunkAt(pos);
        Map<Identifier, Long> ledger = chunk.getData(CofireAttachments.FAUNA_TAKEN.get());
        if (target.getData(CofireAttachments.FAUNA_LAST.get()) >= current || ledger.getOrDefault(this.group, -1L) >= current)
            return "spent";
        if (chunk.getData(CofireAttachments.FAUNA_HUNTED.get()).getOrDefault(this.group, -2L) + 1 >= current)
            return "resting";
        if (this.heal > 0) {
            if (target.getData(CofireAttachments.FAUNA_CARE_CLOSED.get())) return "closed";
            float before = target.getHealth();
            if (before >= target.getMaxHealth()) return "healthy";
            target.heal(this.heal);
            if (target.getHealth() <= before) return "failed";
            target.setData(CofireAttachments.FAUNA_CARE_CLOSED.get(), true);
        }
        HashMap<Identifier, Long> next = new HashMap<>(ledger);
        next.put(this.group, current);
        chunk.setData(CofireAttachments.FAUNA_TAKEN.get(), Map.copyOf(next));
        target.setData(CofireAttachments.FAUNA_LAST.get(), current);
        ItemStack held = player.getMainHandItem();
        if (held.isDamageableItem()) held.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        else held.shrink(1);
        ItemStack output = this.result.value().getDefaultInstance();
        player.getInventory().placeItemBackInInventory(output, false);
        return "success";
    }

    private boolean suitable(Level level, BlockPos pos) {
        String biome = level.getBiome(pos).unwrapKey().orElseThrow().identifier().getPath();
        int y = pos.getY();
        boolean sky = level.canSeeSky(pos);
        boolean coast = coast(level, pos);
        return switch (this.site) {
            case COAST -> coast;
            case SEA_CAVE -> coast && !sky && y <= 64;
            case SEA -> coast && y <= 63 && BrineGathering.wet(level, pos);
            case RIDGE -> sky && (y >= 88 || biome.matches(".*(peak|slope|hill|grove|mountain|windswept|meadow).*"));
            case HIGH -> sky && y >= 112;
            case CAVE_LIGHT -> !sky && y <= 52 && VeinSite.night(level.getOverworldClockTime()) && lit(level, pos);
            case WET -> sky && BrineGathering.wet(level, pos);
            case WARM_DAY -> sky && (coast || biome.matches(".*(desert|savanna|badlands|jungle).*"))
                    && Math.floorMod(level.getOverworldClockTime(), 24000) < 12000;
            case RIVER -> river(level, pos);
            case FOREST -> y >= 56 && biome.matches(".*(forest|taiga|grove|jungle|wood).*");
            case SNOW -> y >= 112 || biome.matches(".*(snow|frozen|grove|ice_spikes).*");
            case DEEP -> !sky && y <= 0;
        };
    }

    private static boolean lit(Level level, BlockPos pos) {
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-2, -1, -2), pos.offset(2, 1, 2))) {
            if (!level.hasChunkAt(at)) continue;
            BlockState state = level.getBlockState(at);
            if (state.is(Blocks.LANTERN) || state.is(Blocks.TORCH) || state.is(Blocks.WALL_TORCH)) return true;
        }
        return false;
    }
}
