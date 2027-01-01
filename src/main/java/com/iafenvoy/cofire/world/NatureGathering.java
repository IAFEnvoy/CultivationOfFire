package com.iafenvoy.cofire.world;

import com.iafenvoy.cofire.alchemy.BrineGathering;
import com.iafenvoy.cofire.block.StormWindow;
import com.iafenvoy.cofire.block.VeinSite;
import com.iafenvoy.cofire.block.WaterSurvey;
import com.iafenvoy.cofire.cultivation.SoloTrial;
import com.iafenvoy.cofire.registry.CofireAttachments;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import com.iafenvoy.saturn.data.action.EntityAction;
import com.iafenvoy.saturn.data.context.action.EntityActionContext;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import org.jspecify.annotations.NonNull;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import static com.iafenvoy.cofire.registry.CofireItems.*;

public enum NatureGathering {
    SPRING(Blocks.STONE, Items.GLASS_BOTTLE, NATURE_SPRING),
    DEW(Blocks.LILY_PAD, Items.GLASS_BOTTLE, NATURE_DEW),
    MIST(Blocks.SUGAR_CANE, Items.GLASS_BOTTLE, NATURE_MIST),
    HEAT(Blocks.CAMPFIRE, Items.CHARCOAL, NATURE_HEAT),
    MILK(Blocks.POINTED_DRIPSTONE, Items.GLASS_BOTTLE, NATURE_MILK),
    WIND(Blocks.FERN, Items.LEATHER, NATURE_WIND),
    ICE(Blocks.PACKED_ICE, Items.BOWL, NATURE_ICE),
    FLAME(Blocks.MAGMA_BLOCK, Items.FLOWER_POT, NATURE_FLAME),
    HONEY(Blocks.FLOWERING_AZALEA, Items.WHITE_WOOL, NATURE_HONEY),
    LIGHT(Blocks.SNOW_BLOCK, Items.SPYGLASS, NATURE_LIGHT),
    SMOKE(Blocks.BLAST_FURNACE, Items.LANTERN, NATURE_SMOKE),
    CLOUD(Blocks.SNOW_BLOCK, Items.WHITE_WOOL, NATURE_CLOUD),
    DAWN(Blocks.PRISMARINE, Items.SPYGLASS, NATURE_DAWN),
    SONG(Blocks.NOTE_BLOCK, Items.GLASS_BOTTLE, NATURE_SONG, Items.BUCKET),
    FLOOD(Blocks.MUD, Items.BOWL, NATURE_FLOOD, Items.BUCKET),
    THUNDER(Blocks.NOTE_BLOCK, Items.STICK, NATURE_THUNDER, Items.LIGHTNING_ROD),
    SOLAR(Blocks.DAYLIGHT_DETECTOR, Items.SPYGLASS, NATURE_SOLAR, Items.TINTED_GLASS),
    TIDE(Blocks.LODESTONE, Items.LEATHER, NATURE_TIDE, Items.ENDER_PEARL),
    CALM(Blocks.WHITE_BANNER, Items.WHITE_WOOL, NATURE_CALM, Items.GHAST_TEAR);

    private final Block marker;
    private final Item tool, trigger;
    private final DeferredItem<Item> result;
    private final String key;

    NatureGathering(Block marker, Item tool, DeferredItem<Item> result) {
        this(marker, tool, result, null);
    }

    NatureGathering(Block marker, Item tool, DeferredItem<Item> result, Item trigger) {
        this.trigger = trigger;
        this.marker = marker;
        this.tool = tool;
        this.result = result;
        this.key = this.name().toLowerCase(Locale.ROOT);
    }

    // The MXT completion event only carries a detached snapshot. The success action has the actor.
    public record TrialEcho() implements EntityAction {
        public static final MapCodec<TrialEcho> CODEC = MapCodec.unit(new TrialEcho());

        @Override
        public @NonNull MapCodec<TrialEcho> codec() {
            return CODEC;
        }

        @Override
        public void execute(EntityActionContext context) {
            if (context.entity() instanceof ServerPlayer player && !(player instanceof FakePlayer)
                    && player.level().dimension() == Level.OVERWORLD && player.isAlive()) {
                THUNDER.record(player.level(), player.blockPosition(), THUNDER.key);
                player.sendSystemMessage(Component.translatable("cofire.nature.trial"), true);
            }
        }
    }

    public record NineComplete() implements EntityAction {
        public static final MapCodec<NineComplete> CODEC = MapCodec.unit(new NineComplete());

        @Override
        public @NonNull MapCodec<NineComplete> codec() {
            return CODEC;
        }

        @Override
        public void execute(EntityActionContext context) {
            if (context.entity() instanceof ServerPlayer p && SoloTrial.finish(p))
                new TrialEcho().execute(context);
        }
    }

    public static void gather(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !event.getEntity().isShiftKeyDown()
                || event.getEntity() instanceof FakePlayer || event.getItemStack().isEmpty()) return;
        BlockPos pos = event.getPos();
        BlockState state = event.getLevel().getBlockState(pos);
        for (NatureGathering source : values()) {
            boolean starting = source.trigger != null && event.getItemStack().is(source.trigger);
            if ((!starting && !event.getItemStack().is(source.tool)) || !(state.is(source.marker) || source == SPRING && state.is(Blocks.ANDESITE)))
                continue;
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            if (event.getEntity() instanceof ServerPlayer player) {
                player.sendSystemMessage(source.take(player, pos, starting), true);
            }
            return;
        }
    }

    private Component hint(String key) {
        return Component.translatable("cofire.nature." + key, this.result.get().getDefaultInstance().getHoverName());
    }

    private Component take(ServerPlayer player, BlockPos pos, boolean starting) {
        ServerLevel level = player.level();
        if (!player.isAlive() || level.dimension() != Level.OVERWORLD || !player.gameMode.getGameModeForPlayer().isSurvival()
                || player.getEyePosition().distanceToSqr(pos.getCenter()) > 25 || !WorldAccess.allows(level, player, pos, FormationProtection.Action.INTERACT))
            return this.hint("denied");
        LevelChunk chunk = level.getChunkAt(pos);
        Map<String, Long> ledger = chunk.getData(CofireAttachments.NATURE_TAKEN.get());
        long season = level.getGameTime() / 72000;
        if (starting) return this.start(player, pos, season);
        long claim = season;
        if (this.trigger != null) {
            StormWindow window = chunk.getData(CofireAttachments.NATURE_WINDOWS.get()).get(this.key);
            if (window == null || level.getGameTime() - window.tick() >= 24000 || pos.distSqr(window.origin()) > 100)
                return this.hint("missing_" + this.key);
            if (level.getGameTime() - window.tick() < 100) return this.hint("settling");
            claim = window.tick();
        }
        if (ledger.getOrDefault(this.key, -1L) >= claim) return this.hint(this.trigger == null ? "spent" : "claimed");
        if (!this.ready(level, pos, season)) return this.hint(this.key);
        HashMap<String, Long> next = new HashMap<>(ledger);
        next.put(this.key, claim);
        chunk.setData(CofireAttachments.NATURE_TAKEN.get(), Map.copyOf(next));
        if (this.tool == Items.GLASS_BOTTLE || this.tool == Items.CHARCOAL) player.getMainHandItem().shrink(1);
        ItemStack stack = this.result.get().getDefaultInstance();
        player.getInventory().placeItemBackInInventory(stack, false);
        return this.hint("success");
    }

    private void record(Level level, BlockPos pos, String id) {
        LevelChunk chunk = level.getChunkAt(pos);
        HashMap<String, StormWindow> next = new HashMap<>(chunk.getData(CofireAttachments.NATURE_WINDOWS.get()));
        next.put(id, new StormWindow(pos.immutable(), level.getGameTime()));
        chunk.setData(CofireAttachments.NATURE_WINDOWS.get(), Map.copyOf(next));
    }

    private static boolean open(Level level, BlockPos pos) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) <= pos.getY() + 1;
    }

    private Component start(ServerPlayer player, BlockPos pos, long season) {
        ServerLevel level = player.level();
        Map<String, StormWindow> windows = level.getChunkAt(pos).getData(CofireAttachments.NATURE_WINDOWS.get());
        StormWindow last = windows.get(this.key);
        String biome = level.getBiome(pos).unwrapKey().orElseThrow().identifier().getPath();
        boolean coast = biome.matches(".*(beach|shore|ocean).*");
        long now = level.getGameTime();
        if (this.trigger == Items.BUCKET) {
            boolean river = biome.matches(".*(river|swamp).*");
            boolean wet = BrineGathering.wet(level, pos);
            boolean dry = !wet && pos.getY() <= 76 && open(level, pos) && (river || biome.matches(".*(badlands|desert).*"));
            if (this == SONG ? !(coast && pos.getY() <= 72) : !(river && wet || dry))
                return this.hint("site_" + this.key);
            String line = this.key + "_line";
            StormWindow mark = windows.get(line);
            WaterSurvey.Reading reading = WaterSurvey.read(mark, last, pos, now, level.getFluidState(pos.above()).is(FluidTags.WATER));
            if (reading == WaterSurvey.Reading.MARK) this.record(level, pos, line);
            if (reading == WaterSurvey.Reading.CONFIRM) this.record(level, pos, this.key);
            return reading.message(mark, now, this.hint("water_confirm"));
        }
        long time = Math.floorMod(level.getOverworldClockTime(), 24000);
        boolean valid = switch (this) {
            case SOLAR -> open(level, pos) && time >= 4500 && time < 8000;
            case TIDE -> coast;
            case THUNDER, CALM -> open(level, pos) && pos.getY() >= 88 && time >= 13000 && time < 22500;
            default -> false;
        };
        if (!valid) return this.hint("missing_" + this.key);
        Map<String, Long> rites = player.getData(CofireAttachments.NATURE_RITES.get());
        if (rites.getOrDefault(this.key, -1L) >= season || last != null && (last.tick() / 72000 >= season || now - last.tick() < 24000))
            return this.hint("limit");
        HashMap<String, Long> next = new HashMap<>(rites);
        next.put(this.key, season);
        player.setData(CofireAttachments.NATURE_RITES.get(), Map.copyOf(next));
        this.record(level, pos, this.key);
        player.getMainHandItem().shrink(1);
        return this.hint("started");
    }

    private boolean ready(Level level, BlockPos pos, long season) {
        long time = Math.floorMod(level.getOverworldClockTime(), 24000);
        int y = pos.getY();
        String biome = level.getBiome(pos).unwrapKey().orElseThrow().identifier().getPath();
        // Lighting can still reflect the previous roof on the same tick as a block update.
        boolean sky = open(level, pos);
        boolean ridge = sky && (y >= 88 || biome.matches(".*(peak|slope|hill|grove|mountain|windswept|meadow).*"));
        boolean snow = y >= 112 || biome.matches(".*(snow|frozen|grove|ice_spikes).*");
        boolean cave = !sky && y <= 52;
        boolean predawn = time >= 21000 || time < 700;
        boolean dusk = time >= 10000 && time < 14000;
        return switch (this) {
            case SONG -> y <= 64 && !sky && biome.matches(".*(beach|shore|ocean).*");
            case FLOOD -> time < 12000 && biome.matches(".*(river|swamp).*") && BrineGathering.wet(level, pos);
            case THUNDER, CALM -> ridge && time >= 13000 && time < 22500;
            case SOLAR -> sky;
            case TIDE -> y <= 72 && biome.matches(".*(beach|shore|ocean).*") && BrineGathering.wet(level, pos);
            case SPRING -> ridge && time < 12000 && BrineGathering.wet(level, pos);
            case DEW -> sky && time < 3500 && BrineGathering.wet(level, pos);
            case MIST -> predawn && biome.matches(".*(river|swamp).*") && BrineGathering.wet(level, pos);
            case HEAT -> sky && dusk && biome.matches(".*(desert|savanna|badlands|jungle).*")
                    && level.getBlockState(pos).getValue(BlockStateProperties.LIT);
            case MILK -> cave;
            case WIND -> ridge && time < 3500;
            case ICE -> snow && season % 4 == 3 && time >= 4500 && time < 8000 && BrineGathering.wet(level, pos);
            case FLAME -> cave && dusk && this.neighbors(level, pos) >= 1;
            case HONEY -> sky && time < 12000 && season % 4 == 0 && biome.matches(".*(plains|meadow|savanna|cherry).*")
                    && this.neighbors(level, pos) >= 1;
            case LIGHT -> snow && sky && time < 12000 && !level.isRaining();
            case SMOKE -> cave && this.neighbors(level, pos) >= 2;
            case CLOUD -> y >= 160 && sky && predawn && level.isRaining();
            case DAWN -> time < 3500 && biome.matches(".*(river|swamp).*") && BrineGathering.wet(level, pos)
                    && VeinSite.pairedPrismarine(level, pos);
        };
    }

    private int neighbors(Level level, BlockPos pos) {
        int count = 0;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos side = pos.relative(direction);
            if (!level.hasChunkAt(side)) continue;
            BlockState state = level.getBlockState(side);
            boolean matches = switch (this) {
                case FLAME -> state.is(Blocks.MAGMA_BLOCK) || state.is(Blocks.LAVA);
                case HONEY -> state.is(Blocks.BEE_NEST) && state.getValue(BeehiveBlock.HONEY_LEVEL) == 5;
                case SMOKE -> state.is(Blocks.BLAST_FURNACE) && state.getValue(BlockStateProperties.LIT);
                default -> false;
            };
            if (matches) count++;
        }
        return count;
    }
}
