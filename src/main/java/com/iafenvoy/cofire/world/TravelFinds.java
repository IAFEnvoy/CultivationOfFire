package com.iafenvoy.cofire.world;

import com.iafenvoy.cofire.crafting.TravelPattern;
import com.iafenvoy.cofire.crafting.Workshop;
import com.iafenvoy.cofire.cultivation.DailyAura;
import com.iafenvoy.cofire.cultivation.RealmAccess;
import com.iafenvoy.cofire.forge.ForgeQuality;
import com.iafenvoy.cofire.registry.CofireAttachments;
import com.iafenvoy.cofire.registry.CofireResourceKeys;
import com.iafenvoy.mxt.data.talisman.Talisman;
import com.iafenvoy.mxt.registry.MxtItems;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import com.iafenvoy.mxt.runtime.talisman.TalismanService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BeehiveBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.*;

public enum TravelFinds {
    MOON_SILT(Blocks.MUD, "reed_paper", "find_moon_silt", "timber", "travel_mud_lamp", 25, 68, 6),
    BEE_WAX(Blocks.BEE_NEST, "resin", "find_bee_wax", "lining_hide", "travel_wax_case", 25, 68, 6),
    CLIFF_SILK(Blocks.OAK_FENCE, "coil", "find_cliff_silk", "scale_cord", "travel_cliff_sail", 30, 76, 7),
    SALT_HEART(Blocks.CALCITE, "salt", "find_salt_heart", "ringing_iron", "travel_brine_jar", 30, 76, 7),
    EMBER_FEATHER(Blocks.MAGMA_BLOCK, "tidal_sprout", "find_ember_feather", "reed_paper", "travel_fire_kite", 35, 84, 8),
    WELL_ECHO(Blocks.POINTED_DRIPSTONE, "clear_lens", "find_well_echo", "coil", "travel_echo_bucket", 35, 84, 8),
    PALE_MOTH(Blocks.COBWEB, "moon_silk", "find_pale_moth", "lining_hide", "travel_moth_coat", 40, 92, 9),
    MIRROR_RAIN(Blocks.STONE, "clear_dew", "find_mirror_rain", "ringing_iron", "travel_rain_step", 40, 92, 9),
    RIVER_GLASS(Blocks.CLAY, "seal_clay", "find_river_glass", "scale_cord", "travel_glass_skiff", 45, 100, 10),
    BELL_DEW(Blocks.BELL, "reed", "find_bell_dew", "alloy", "travel_listening_ring", 45, 100, 10),
    STEP_JADE(Blocks.STONE_BRICK_STAIRS, "stride_core", "find_step_jade", "scale_cord", "travel_jade_litter", 50, 108, 11),
    TIDE_MARROW(Blocks.SAND, "bank_trace", "find_tide_marrow", "lining_hide", "travel_marrow_box", 50, 108, 11),
    RIFT_FROST(Blocks.OBSIDIAN, "rift_foil", "find_rift_frost", "ore_void", "travel_frost_compass", 55, 116, 12),
    HOLLOW_SEED(Blocks.LILY_PAD, "reed_paper", "find_hollow_seed", "moon_silk", "travel_seed_cask", 55, 116, 12),
    VOW_GOLD(Blocks.CHISELED_STONE_BRICKS, "oath_wax", "find_vow_gold", "ore_join", "travel_oath_cabin", 60, 124, 13),
    DAWN_SILK(Blocks.WHITE_BANNER, "moon_silk", "find_dawn_silk", "trace_foil", "travel_dawn_scroll", 60, 124, 13),
    SKY_IRON(Blocks.LIGHTNING_ROD, "thunder_sand", "find_sky_iron", "scale_cord", "travel_sky_anchor", 65, 132, 14),
    CLEAR_ASH(Blocks.SOUL_CAMPFIRE, "ward_silk", "find_clear_ash", "beast_stag_b", "travel_ash_fan", 65, 132, 14);

    public record Trail(TravelFinds plan, long expires, long credit) {
    }

    public record Work(ServerLevel level, BlockPos pos, TravelFinds plan, boolean assembly, long ready, int step,
                       TravelPattern spec, int points, long trialAt) {
        Work trial(long at) {
            return new Work(this.level, this.pos, this.plan, this.assembly, this.ready, this.step, this.spec, this.points, at);
        }
    }

    private static final class Weather {
        long rain = -24000, storm = -24000;
    }

    private static final Map<ServerLevel, Weather> WEATHER = new WeakHashMap<>();
    private final Block marker;
    private final String input, find, part, product;
    private final int gather, craft, qi;

    TravelFinds(Block marker, String input, String find, String part, String product, int gather, int craft, int qi) {
        this.marker = marker;
        this.input = input;
        this.find = find;
        this.part = part;
        this.product = product;
        this.gather = gather;
        this.craft = craft;
        this.qi = qi;
    }

    public static void onPlayerTickPost(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0 || !p.hasData(CofireAttachments.TRAVEL_WORK.get()))
            return;
        Work work = p.getData(CofireAttachments.TRAVEL_WORK.get()).orElse(null);
        if (work == null) return;
        ServerLevel level = p.level();
        boolean valid = p.isAlive() && !p.isSpectator() && work.level == level && level.hasChunkAt(work.pos)
                && level.getBlockState(work.pos).is(work.assembly ? Blocks.SMITHING_TABLE : work.plan.marker);
        if (valid && !work.assembly)
            valid = p.distanceToSqr(work.pos.getCenter()) <= 64 && work.plan.available(level, work.pos);
        if (!valid) {
            p.removeData(CofireAttachments.TRAVEL_WORK.get());
            say(p, "interrupted");
        }
    }

    public static void onLevelTickPost(LevelTickEvent.Post e) {
        if (e.getLevel() instanceof ServerLevel l && l.dimension() == Level.OVERWORLD) {
            Weather w = WEATHER.computeIfAbsent(l, k -> new Weather());
            if (l.isRaining()) w.rain = l.getGameTime();
            if (l.isThundering()) w.storm = l.getGameTime();
        }
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("cofire", path);
    }

    private static boolean matches(ItemStack held, String path) {
        if (path.equals("bank_trace")) {
            Holder<Talisman> seal = TalismanService.inscribed(held);
            return held.is(MxtItems.TALISMAN.get()) && seal != null && seal.is(id(path));
        }
        Identifier key = BuiltInRegistries.ITEM.getKey(held.getItem());
        if (!key.getNamespace().equals("cofire")) return false;
        if (key.getPath().equals(path)) return true;
        return key.getPath().equals(switch (path) {
            case "reed" -> "echo_reed";
            case "reed_paper" -> "paper";
            case "moon_silk" -> "cloth";
            case "lining_hide" -> "hide";
            case "ringing_iron" -> "iron";
            case "clear_dew" -> "pure_dew";
            case "tidal_sprout" -> "tidal";
            default -> "";
        });
    }

    private record Supply(String main, String off, String output, int seconds, int qi, int rank) {
    }

    private static final List<Supply> SUPPLIES = List.of(
            new Supply("reed", "resin", "ebb_reed", 25, 3, 1),
            new Supply("ore_ember", "clear_lens", "ember_bead", 35, 5, 3),
            new Supply("nature_smoke", "rough_7", "split_lamp", 35, 0, 4),
            new Supply("split_lamp", "moon_silk", "pulse_ribbon", 40, 6, 4),
            new Supply("herb_echo", "signal_tab", "echo_shuttle", 45, 7, 5),
            new Supply("ore_void", "trace_foil", "rift_foil", 55, 9, 7),
            new Supply("nature_dawn", "resin", "oath_wax", 60, 10, 8),
            new Supply("nature_calm", "moon_silk", "ward_silk", 50, 0, 8));

    public record Prep(BlockPos pos, Supply plan, long ready) {
    }

    public static boolean qualified(ServerPlayer p, int minimum) {
        return RealmAccess.atLeastRank(p, minimum);
    }

    private static void prepare(ServerPlayer p, BlockPos at, Supply plan) {
        if (!qualified(p, plan.rank)) {
            say(p, "rank", plan.rank);
            return;
        }
        Prep job = p.getData(CofireAttachments.TRAVEL_PREP.get()).orElse(null);
        long now = p.level().getGameTime();
        if (job == null || job.plan != plan || !job.pos.equals(at)) {
            job = new Prep(at.immutable(), plan, now + plan.seconds * 20L);
            p.setData(CofireAttachments.TRAVEL_PREP.get(), Optional.of(job));
        }
        ItemStack out = BuiltInRegistries.ITEM.getOptional(id(plan.output)).orElseThrow().getDefaultInstance();
        if (now < job.ready) {
            say(p, "wait", out.getHoverName(), Math.ceilDiv(job.ready - now, 20), plan.qi);
            return;
        }
        if (plan.qi > 0 && !DailyAura.pay(p, plan.qi)) {
            say(p, "qi", plan.qi);
            return;
        }
        p.removeData(CofireAttachments.TRAVEL_PREP.get());
        p.getMainHandItem().consume(1, p);
        p.getOffhandItem().consume(1, p);
        say(p, "done", out.getHoverName());
        p.getInventory().placeItemBackInInventory(out, false);
    }

    public static void click(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !e.getEntity().isShiftKeyDown()
                || e.getLevel().dimension() != Level.OVERWORLD) return;
        BlockPos at = e.getPos();
        BlockState state = e.getLevel().getBlockState(at);
        boolean assembly = state.is(Blocks.SMITHING_TABLE);
        if (state.is(Blocks.CRAFTING_TABLE) || assembly) {
            for (Supply supply : SUPPLIES) {
                if (assembly != supply.output.equals("split_lamp") || !matches(e.getItemStack(), supply.main)
                        || !matches(e.getEntity().getOffhandItem(), supply.off)) continue;
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
                if (e.getEntity() instanceof ServerPlayer p && !p.isSpectator() && p.isAlive() && p.mayBuild()
                        && p.isWithinBlockInteractionRange(at, 0) && WorldAccess.allows(p.level(), p, at, FormationProtection.Action.ITEM_USE))
                    prepare(p, at, supply);
                return;
            }
        }
        for (TravelFinds plan : values()) {
            if (!assembly && !state.is(plan.marker)) continue;
            if (!matches(e.getItemStack(), assembly ? plan.find : plan.input)) continue;
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            if (e.getEntity() instanceof ServerPlayer p && !p.isSpectator() && p.isAlive() && p.mayBuild()
                    && p.isWithinBlockInteractionRange(at, 0) && WorldAccess.allows(p.level(), p, at, FormationProtection.Action.ITEM_USE))
                plan.use(p, at, assembly, e.getHitVec());
            return;
        }
    }

    private static void say(ServerPlayer p, String key, Object... args) {
        p.sendSystemMessage(Component.translatable("cofire.find." + key, args), true);
    }

    // World north is the top row. Each step unlocks at its share of the original work time.
    private String pattern() {
        return switch (this) {
            case MOON_SILT -> "426";
            case BEE_WAX -> "123698";
            case CLIFF_SILK -> "465";
            case SALT_HEART -> "2846";
            case EMBER_FEATHER -> "825";
            case WELL_ECHO -> "412369";
            case PALE_MOTH -> "795";
            case MIRROR_RAIN -> "63214";
            case RIVER_GLASS -> "4628";
            case BELL_DEW -> "2424";
            case STEP_JADE -> "4655";
            case TIDE_MARROW -> "285";
            case RIFT_FROST -> "82";
            case HOLLOW_SEED -> "137";
            case VOW_GOLD -> "13975";
            case DAWN_SILK -> "282";
            case SKY_IRON -> "852";
            case CLEAR_ASH -> "195";
        };
    }

    private static int cell(BlockPos at, BlockHitResult hit) {
        if (hit.getDirection() != Direction.UP) return 0;
        Vec3 pos = hit.getLocation();
        return 1 + Math.clamp((int) ((pos.x - at.getX()) * 3), 0, 2) + 3 * Math.clamp((int) ((pos.z - at.getZ()) * 3), 0, 2);
    }

    private void use(ServerPlayer p, BlockPos at, boolean assembly, BlockHitResult hit) {
        ServerLevel level = p.level();
        if (!qualified(p, this.ordinal() / 2 + 1)) {
            say(p, "rank", this.ordinal() / 2 + 1);
            return;
        }
        TravelPattern spec = level.registryAccess().lookupOrThrow(CofireResourceKeys.TRAVEL_PATTERN).getValue(id(this.product));
        if (spec == null) spec = new TravelPattern(this.pattern(), this.craft, this.qi, this.gather);
        int craft = spec.seconds(), gather = spec.gatherSeconds(), qi = spec.qi();
        ItemStack off = p.getOffhandItem();
        if (assembly && !matches(off, this.part)) {
            say(p, "part", BuiltInRegistries.ITEM.getOptional(id(this.part)).orElseThrow().getDefaultInstance().getHoverName());
            return;
        }
        long now = level.getGameTime();
        Work work = p.getData(CofireAttachments.TRAVEL_WORK.get()).orElse(null);
        LevelChunk chunk = level.getChunkAt(at);
        Map<String, Long> ledger = chunk.getData(CofireAttachments.TRAVEL_CLAIM.get());
        if (!assembly && ledger.getOrDefault(this.find, 0L) > now) {
            if (work != null && !work.assembly && work.plan == this && work.level == level && work.pos.equals(at)) {
                p.removeData(CofireAttachments.TRAVEL_WORK.get());
                say(p, "lost", Component.translatable("cofire.find." + this.find));
            } else say(p, "taken", Math.ceilDiv(ledger.get(this.find) - now, 20));
            return;
        }
        if (!assembly && !this.available(level, at)) {
            if (work != null && work.plan == this && work.pos.equals(at))
                p.removeData(CofireAttachments.TRAVEL_WORK.get());
            say(p, this.find);
            return;
        }
        ItemStack out = BuiltInRegistries.ITEM.getOptional(id(assembly ? this.product : this.find)).orElseThrow().getDefaultInstance();
        if (work == null || work.level != level || work.assembly != assembly || work.plan != this || !work.spec.equals(spec) || !work.pos.equals(at)) {
            long credit = 0;
            if (!assembly) {
                Trail trail = p.getData(CofireAttachments.TRAVEL_TRAIL.get()).orElse(null);
                if (trail != null && trail.plan == this) {
                    if (trail.expires > now) credit = trail.credit;
                    p.removeData(CofireAttachments.TRAVEL_TRAIL.get());
                }
            }
            work = new Work(level, at.immutable(), this, assembly, now + 20L * (assembly ? craft : gather) - Math.min(credit, 10L * gather), 0, spec, 0, 0);
            p.setData(CofireAttachments.TRAVEL_WORK.get(), Optional.of(work));
        }
        if (assembly && work.step < spec.cells().length()) {
            int step = work.step;
            int count = spec.cells().length();
            long unlock = spec.unlock(work.ready, step + 1);
            if (now >= unlock && cell(at, hit) == spec.cells().charAt(step) - '0') {
                int index = spec.cells().charAt(step) - '1';
                double dx = hit.getLocation().x - at.getX() - (index % 3 + .5) / 3;
                double dz = hit.getLocation().z - at.getZ() - (index / 3 + .5) / 3;
                int points = work.points + TravelPattern.precision(dx, dz);
                step++;
                work = new Work(level, work.pos, this, true, work.ready, step, spec, points, step == count ? now + 20L * spec.trialSeconds() : 0);
                p.setData(CofireAttachments.TRAVEL_WORK.get(), Optional.of(work));
                if (step < count) unlock = spec.unlock(work.ready, step + 1);
            }
            if (step < count) {
                int index = spec.cells().charAt(step) - '1';
                level.sendParticles(p, ParticleTypes.END_ROD, false, false,
                        at.getX() + (index % 3 + .5) / 3, at.getY() + 1.035, at.getZ() + (index / 3 + .5) / 3, 4, .025, 0, .025, 0);
                say(p, "stroke", Component.translatable("cofire.find.form." + this.find), step + 1, count,
                        spec.cells().charAt(step) - '0', Math.max(0, Math.ceilDiv(unlock - now, 20)), qi, step == 0 ? "—" : Integer.toString(work.points / step));
                return;
            }
        }
        if (now < work.ready) {
            say(p, "wait", out.getHoverName(), Math.ceilDiv(work.ready - now, 20), assembly ? qi : 0);
            return;
        }
        if (assembly && work.trialAt != -1) {
            int last = spec.cells().charAt(work.step - 1) - '0';
            int tap = cell(at, hit);
            if (work.trialAt == 0 && tap == last) {
                work = work.trial(now + 20L * spec.trialSeconds());
                p.setData(CofireAttachments.TRAVEL_WORK.get(), Optional.of(work));
            }
            if (now < work.trialAt) {
                say(p, "test", this.trialName(), Math.ceilDiv(work.trialAt - now, 20), spec.trialCell());
                return;
            }
            if (work.trialAt == 0 || now > work.trialAt + 80 || tap != spec.trialCell()) {
                p.setData(CofireAttachments.TRAVEL_WORK.get(), Optional.of(work.trial(0)));
                say(p, "retry", last);
                return;
            }
            p.setData(CofireAttachments.TRAVEL_WORK.get(), Optional.of(work.trial(-1)));
        }
        if (assembly) ForgeQuality.grade(p, out, work.points / work.step);
        if (assembly && qi > 0 && !DailyAura.pay(p, qi)) {
            say(p, "qi", qi);
            return;
        }
        p.removeData(CofireAttachments.TRAVEL_WORK.get());
        if (assembly) off.consume(1, p);
        else {
            HashMap<String, Long> updated = new HashMap<>(ledger);
            updated.put(this.find, now + 72000);
            chunk.setData(CofireAttachments.TRAVEL_CLAIM.get(), Map.copyOf(updated));
            // Settle every competing job in this chunk immediately, even at a different marker.
            for (ServerPlayer rival : level.players()) {
                if (rival == p) continue;
                Work job = rival.getData(CofireAttachments.TRAVEL_WORK.get()).orElse(null);
                if (job == null || job.plan != this || job.assembly || job.level != level
                        || (job.pos.getX() >> 4) != (at.getX() >> 4) || (job.pos.getZ() >> 4) != (at.getZ() >> 4))
                    continue;
                rival.removeData(CofireAttachments.TRAVEL_WORK.get());
                long credit = Math.clamp(now + 20L * gather - job.ready, 0L, 10L * gather);
                if (credit > 0)
                    rival.setData(CofireAttachments.TRAVEL_TRAIL.get(), Optional.of(new Trail(this, now + 24000, credit)));
                say(rival, "lost", Component.translatable("cofire.find." + this.find));
            }
        }
        p.getMainHandItem().consume(1, p);
        if (assembly)
            Workshop.finish(new UseOnContext(p, InteractionHand.MAIN_HAND, hit),
                    Workshop.Craft.FORGING, UUID.randomUUID(), out, true);
        if (assembly) say(p, "assessed", out.getHoverName(), work.points / work.step);
        else say(p, "done", out.getHoverName());
        p.getInventory().placeItemBackInInventory(out, false);
    }

    private Component trialName() {
        return Component.translatable("cofire.find.test." + this.find);
    }

    public static boolean recall(Player player, Identifier design) {
        for (TravelFinds plan : values()) {
            if (!id(plan.product).equals(design)) continue;
            TravelPattern spec = player.registryAccess().lookupOrThrow(CofireResourceKeys.TRAVEL_PATTERN).getValue(design);
            if (spec == null) spec = new TravelPattern(plan.pattern(), plan.craft, plan.qi, plan.gather);
            player.sendSystemMessage(Component.translatable("cofire.journal.travel",
                    Component.translatable("item.cofire." + plan.find), Component.translatable("item.cofire." + plan.part),
                    Component.translatable("cofire.find.form." + plan.find), spec.cells(), spec.seconds(), spec.qi()));
            player.sendSystemMessage(Component.translatable("cofire.journal.test", plan.trialName(), spec.trialSeconds(), spec.trialCell()));
            player.sendSystemMessage(Component.translatable("cofire.journal.gather", Component.translatable("cofire.find." + plan.find),
                    Component.translatable(plan.input.equals("bank_trace") ? "mxt.talisman.cofire.bank_trace" : "item.cofire." + plan.input), spec.gatherSeconds()));
            return true;
        }
        return false;
    }

    public static long steleWear(ServerLevel level, BlockPos at) {
        if (level.dimension() != Level.OVERWORLD || !level.hasChunkAt(at) || !level.getBlockState(at).is(VOW_GOLD.marker)
                || !near(level, at, Blocks.LECTERN)) return -1;
        long ready = level.getChunkAt(at).getData(CofireAttachments.TRAVEL_CLAIM.get()).getOrDefault(VOW_GOLD.find, 0L);
        return Math.max(0, Math.ceilDiv(ready - level.getGameTime(), 20));
    }

    private static boolean near(ServerLevel l, BlockPos pos, Block block) {
        for (Direction dir : Direction.values()) {
            BlockPos next = pos.relative(dir);
            if (!l.hasChunkAt(next)) continue;
            BlockState s = l.getBlockState(next);
            if (block == Blocks.WATER ? s.getFluidState().is(FluidTags.WATER) : s.is(block)
                    && (!s.hasProperty(BlockStateProperties.LIT) || !s.getValue(BlockStateProperties.LIT))) return true;
        }
        return false;
    }

    private boolean available(ServerLevel l, BlockPos at) {
        long time = Math.floorMod(l.getOverworldClockTime(), 24000);
        boolean sky = l.canSeeSky(at.above()), cold = l.getBiome(at).value().coldEnoughToSnow(at, l.getSeaLevel());
        Weather weather = WEATHER.computeIfAbsent(l, k -> new Weather());
        BlockState s = l.getBlockState(at);
        return switch (this) {
            case MOON_SILT -> time >= 11000 && time < 14000 && near(l, at, Blocks.WATER);
            case BEE_WAX -> time >= 12000 && s.getValue(BeehiveBlock.HONEY_LEVEL) == 0
                    && l.getBlockEntity(at) instanceof BeehiveBlockEntity hive && hive.isEmpty();
            case CLIFF_SILK -> sky && at.getY() >= 96;
            case SALT_HEART -> !sky && !l.isRaining() && at.getY() < l.getSeaLevel();
            case EMBER_FEATHER -> sky && near(l, at, Blocks.CAMPFIRE);
            case WELL_ECHO -> !sky && near(l, at, Blocks.WATER);
            case PALE_MOTH -> time >= 13000 && l.getMaxLocalRawBrightness(at) < 8;
            case MIRROR_RAIN -> sky && at.getY() >= 96 && !l.isRaining() && l.getGameTime() - weather.rain < 6000;
            case RIVER_GLASS -> near(l, at, Blocks.WATER) && near(l, at, Blocks.MUD);
            case BELL_DEW, RIFT_FROST -> sky && cold;
            case STEP_JADE -> near(l, at, this.marker);
            case TIDE_MARROW -> near(l, at, Blocks.WATER) && near(l, at, Blocks.SANDSTONE);
            case HOLLOW_SEED -> time >= 13000;
            case VOW_GOLD -> near(l, at, Blocks.LECTERN);
            case DAWN_SILK -> sky && time < 3000 && near(l, at, Blocks.WATER);
            case SKY_IRON ->
                    !s.getValue(BlockStateProperties.POWERED) && !l.isThundering() && l.getGameTime() - weather.storm < 6000;
            case CLEAR_ASH -> !s.getValue(BlockStateProperties.LIT) && near(l, at, Blocks.AMETHYST_BLOCK);
        };
    }
}
