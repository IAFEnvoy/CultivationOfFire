package com.iafenvoy.cofire.cultivation;

import com.iafenvoy.cofire.alchemy.BrineGathering;
import com.iafenvoy.cofire.registry.CofireAttachments;
import com.iafenvoy.cofire.registry.CofireBlocks;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.cofire.world.WorldAccess;
import com.iafenvoy.mxt.data.alchemy.SpiritHerb;
import com.iafenvoy.mxt.registry.MxtDataComponents;
import com.iafenvoy.mxt.runtime.alchemy.SpiritHerbGrowthService;
import com.iafenvoy.mxt.runtime.alchemy.SpiritHerbService;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import com.iafenvoy.saturn.util.HolderHelper;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.*;

public final class LandSurvey {
    private static final long DAY = 24000;

    private enum Site {
        RUINS(.7, Items.RECOVERY_COMPASS, MobEffects.NIGHT_VISION, Blocks.COBBLED_DEEPSLATE, Blocks.MOSSY_STONE_BRICKS),
        FLATS(.8, Items.COMPASS, MobEffects.SPEED, Blocks.CALCITE, Blocks.SMOOTH_SANDSTONE),
        FIELD(1.1, Items.WOODEN_HOE, MobEffects.HASTE, Blocks.FARMLAND),
        HALL(1, Items.BOOK, MobEffects.NIGHT_VISION, Blocks.LECTERN),
        SHOAL(1.25, Items.GLASS_BOTTLE, MobEffects.WATER_BREATHING, Blocks.SAND, Blocks.MUD),
        GROVE(1.25, Items.BRUSH, MobEffects.NIGHT_VISION, Blocks.FLOWERING_AZALEA, Blocks.FLOWERING_AZALEA_LEAVES),
        CAVE(1.2, Items.CHARCOAL, MobEffects.FIRE_RESISTANCE, Blocks.BLAST_FURNACE),
        RIDGE(1.15, Items.FEATHER, MobEffects.SLOW_FALLING, Blocks.LIGHTNING_ROD);
        final double rate;
        final Item tool;
        final Holder<MobEffect> effect;
        final Set<Block> markers;

        Site(double rate, Item tool, Holder<MobEffect> effect, Block... markers) {
            this.rate = rate;
            this.tool = tool;
            this.effect = effect;
            this.markers = Set.of(markers);
        }

        String key() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    public record Reading(GlobalPos pos, String site, long until) {
        public static final Codec<Reading> CODEC = RecordCodecBuilder.create(i -> i.group(
                GlobalPos.CODEC.fieldOf("pos").forGetter(Reading::pos),
                Codec.STRING.fieldOf("site").forGetter(Reading::site),
                Codec.LONG.fieldOf("until").forGetter(Reading::until)).apply(i, Reading::new));
    }

    private static final Map<ServerPlayer, Double> SHOWN = new WeakHashMap<>();

    public static double rate(ServerPlayer p) {
        return rateAt(p, p.level().dimension(), p.blockPosition(), p.level().getServer().overworld().getGameTime());
    }

    public static double rateAt(ServerPlayer p, ResourceKey<Level> dim, BlockPos pos, long now) {
        Reading r = p.getData(CofireAttachments.LAND_READING.get()).orElse(null);
        if (r == null || now >= r.until || !dim.equals(r.pos.dimension()) || pos.distSqr(r.pos.pos()) > 64) return 1;
        for (Site site : Site.values()) if (site.key().equals(r.site)) return site.rate;
        return 1;
    }

    static double report(ServerPlayer p, boolean force) {
        double value = rate(p);
        Double old = SHOWN.put(p, value);
        if (force || old == null || old != value)
            p.sendSystemMessage(Component.translatable("cofire.land.rate", value));
        return value;
    }

    private static boolean structure(ServerLevel level, BlockPos pos, String id) {
        Optional<Holder.Reference<Structure>> holder = level.registryAccess().lookupOrThrow(Registries.STRUCTURE)
                .get(Identifier.parse(id));
        return holder.isPresent() && level.structureManager().getStructureAt(pos, holder.get().value()).isValid();
    }

    private static boolean ready(Site site, ServerLevel level, BlockPos pos, BlockState state, long now) {
        int y = pos.getY();
        // Skylight can lag a roof placed in this tick. Check the current column instead.
        boolean sky = level.getHeight(Heightmap.Types.MOTION_BLOCKING,
                pos.getX(), pos.getZ()) <= y + 1;
        String biome = HolderHelper.id(level.getBiome(pos)).getPath();
        return switch (site) {
            case RUINS ->
                    structure(level, pos, "minecraft:trail_ruins") || structure(level, pos, "minecraft:ancient_city");
            case FLATS ->
                    now / (3 * DAY) % 4 == 2 && sky && biome.matches(".*(beach|shore|ocean|desert|savanna|badlands|jungle).*")
                            && !BrineGathering.wet(level, pos);
            case HALL ->
                    level.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(Identifier.parse("sect:county")).isPresent()
                            ? structure(level, pos, "sect:county") : level.registryAccess().lookupOrThrow(Registries.STRUCTURE)
                            .get(StructureTags.VILLAGE).stream().flatMap(HolderSet::stream)
                            .anyMatch(h -> level.structureManager().getStructureAt(pos, h.value()).isValid());
            case FIELD -> mother(level, pos);
            case SHOAL ->
                    y <= 72 && now / DAY % 3 != 1 && biome.matches(".*(beach|shore|ocean).*") && BrineGathering.wet(level, pos);
            case GROVE ->
                    now / (3 * DAY) % 4 == 0 && now / DAY % 3 >= 1 && (biome.matches(".*(taiga|grove|old_growth|slope).*")
                            || y >= 88 && biome.matches(".*(forest|taiga|grove|jungle|wood).*"));
            case CAVE -> !sky && y <= 52 && state.getValue(BlockStateProperties.LIT);
            case RIDGE -> y >= 96 && sky;
        };
    }

    private static boolean mother(ServerLevel level, BlockPos pos) {
        BlockState crop = level.getBlockState(pos.above());
        if (!crop.hasProperty(CofireBlocks.CLIPPED) || !crop.getValue(CofireBlocks.CLIPPED) || !crop.getValue(BlockStateProperties.PERSISTENT))
            return false;
        Optional<SpiritHerb.Growth> growth = SpiritHerbService.findBlock(level.registryAccess(), crop).flatMap(h -> h.value().growth());
        return growth.isPresent() && SpiritHerbGrowthService.ageAt(level, pos.above(), crop).orElse(Double.MAX_VALUE) < growth.get().matureAge();
    }

    private static void clip(ServerPlayer p, BlockPos at, BlockState crop, ItemStack shears) {
        ServerLevel level = p.level();
        if (!level.getBlockState(at.below()).is(Blocks.FARMLAND) || !crop.getValue(BlockStateProperties.PERSISTENT)) {
            p.sendSystemMessage(Component.translatable("cofire.land.plant"));
            return;
        }
        Optional<SpiritHerb.Growth> growth = SpiritHerbService.findBlock(level.registryAccess(), crop).flatMap(h -> h.value().growth());
        double age = SpiritHerbGrowthService.ageAt(level, at, crop).orElse(0);
        if (growth.isEmpty() || age < growth.get().matureAge()) {
            p.sendSystemMessage(Component.translatable("cofire.land.young"));
            return;
        }
        List<ItemStack> drops = Block.getDrops(crop, level, at, null, p, shears).stream()
                .filter(stack -> !(stack.getItem() instanceof BlockItem)).toList();
        if (drops.isEmpty()) return;
        if (shears.is(CofireItems.G_COMB.get())
                && drops.stream().mapToInt(ItemStack::getCount).sum() > 1) drops.getFirst().shrink(1);
        BlockState cut = crop.setValue(CofireBlocks.POLLINATED, false).setValue(CofireBlocks.CLIPPED, true).setValue(BlockStateProperties.AGE_3, 0);
        if (!crop.equals(cut) && !level.setBlockAndUpdate(at, cut)) return;
        SpiritHerbGrowthService.placed(level, at, cut);
        for (ItemStack drop : drops) {
            if (drop.isEmpty()) continue;
            drop.set(MxtDataComponents.HERB_AGE, (int) age);
            p.getInventory().placeItemBackInInventory(drop, false);
        }
        shears.hurtAndBreak(1, p, EquipmentSlot.MAINHAND);
        p.sendSystemMessage(Component.translatable("cofire.land.cut"));
    }

    public static void use(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !event.getEntity().isShiftKeyDown()
                || event.getEntity() instanceof FakePlayer || event.getLevel().dimension() != Level.OVERWORLD) return;
        BlockPos at = event.getPos();
        BlockState state = event.getLevel().getBlockState(at);
        ItemStack tool = event.getItemStack();
        if ((tool.is(Items.SHEARS) || tool.is(CofireItems.G_COMB.get())) && state.hasProperty(CofireBlocks.CLIPPED)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            if (event.getEntity() instanceof ServerPlayer p && p.gameMode.getGameModeForPlayer().isSurvival()
                    && p.isAlive() && p.mayBuild() && WorldAccess.allows(p.level(), p, at,
                    FormationProtection.Action.INTERACT, FormationProtection.Action.ITEM_USE, FormationProtection.Action.BREAK)
                    && p.getEyePosition().distanceToSqr(at.getCenter()) <= 25) clip(p, at, state, tool);
            return;
        }
        for (Site site : Site.values()) {
            if (!tool.is(site.tool) || !site.markers.contains(state.getBlock())) continue;
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            if (!(event.getEntity() instanceof ServerPlayer p) || !p.gameMode.getGameModeForPlayer().isSurvival()
                    || !p.isAlive() || !p.level().mayInteract(p, at) || p.getEyePosition().distanceToSqr(at.getCenter()) > 25)
                return;
            ServerLevel level = p.level();
            long now = level.getGameTime();
            LevelChunk chunk = level.getChunkAt(at);
            Map<String, Long> slots = chunk.getData(CofireAttachments.LAND_SLOTS.get());
            String key = site.key() + "/" + at.asLong();
            if (slots.getOrDefault(key, 0L) > now) {
                p.sendSystemMessage(Component.translatable("cofire.land.used"));
                return;
            }
            if (!ready(site, level, at, state, now)) {
                p.sendSystemMessage(Component.translatable("cofire.land.need." + site.key()));
                return;
            }
            if (!p.addEffect(new MobEffectInstance(site.effect, 400, 0))) {
                p.sendSystemMessage(Component.translatable("cofire.land.effect"));
                return;
            }
            HashMap<String, Long> next = new HashMap<>(slots);
            next.values().removeIf(until -> until <= now);
            next.put(key, now + DAY);
            chunk.setData(CofireAttachments.LAND_SLOTS.get(), Map.copyOf(next));
            if (site == Site.CAVE) tool.consume(1, p);
            p.setData(CofireAttachments.LAND_READING.get(), Optional.of(new Reading(GlobalPos.of(level.dimension(), at.immutable()), site.key(), now + DAY)));
            p.sendSystemMessage(Component.translatable("cofire.land.success", Component.translatable("cofire.land." + site.key()), site.rate));
            if (site == Site.CAVE || site == Site.FIELD) MonthlyStudy.witness(p, site == Site.CAVE);
            return;
        }
    }
}
