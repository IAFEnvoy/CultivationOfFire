package com.iafenvoy.cofiretest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.iafenvoy.cofire.crafting.*;
import com.iafenvoy.cofire.cultivation.Concealment;
import com.iafenvoy.cofire.cultivation.Introspection;
import com.iafenvoy.cofire.forge.*;
import com.iafenvoy.cofire.item.PaperItem;
import com.iafenvoy.cofire.registry.CofireDataComponents;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.cofire.registry.CofireResourceKeys;
import com.iafenvoy.cofire.talisman.BankTrace;
import com.iafenvoy.cofire.talisman.FieldRite;
import com.iafenvoy.cofire.talisman.RainLamp;
import com.iafenvoy.cofire.talisman.TideSurvey;
import com.iafenvoy.cofire.world.FireSources;
import com.iafenvoy.cofire.world.Flame;
import com.iafenvoy.cofire.world.FlameGift;
import com.iafenvoy.cofire.world.FlameStudy;
import com.iafenvoy.mxt.api.OngoingConsumption;
import com.iafenvoy.mxt.attachment.CultivationAttachment;
import com.iafenvoy.mxt.data.cultivation.RealmStage;
import com.iafenvoy.mxt.data.formation.Formation;
import com.iafenvoy.mxt.data.item.FormationPlateComponent;
import com.iafenvoy.mxt.data.item.PillComponent;
import com.iafenvoy.mxt.data.talisman.Talisman;
import com.iafenvoy.mxt.data.talisman.TalismanType;
import com.iafenvoy.mxt.data.talisman.TalismanUse;
import com.iafenvoy.mxt.event.TechniqueActivationEvent;
import com.iafenvoy.mxt.registry.MxtAttachments;
import com.iafenvoy.mxt.registry.MxtDataComponents;
import com.iafenvoy.mxt.registry.MxtItems;
import com.iafenvoy.mxt.registry.MxtResourceKeys;
import com.iafenvoy.mxt.runtime.alchemy.AlchemyHeatService;
import com.iafenvoy.mxt.runtime.alchemy.SpiritHerbGrowthService;
import com.iafenvoy.mxt.runtime.artifact.ArtifactService;
import com.iafenvoy.mxt.runtime.cultivation.CultivationService;
import com.iafenvoy.mxt.runtime.formation.FormationWorldAttachment;
import com.iafenvoy.mxt.runtime.item.PillService;
import com.iafenvoy.mxt.runtime.talisman.BrushPigmentService;
import com.iafenvoy.mxt.runtime.tribulation.TribulationService;
import com.iafenvoy.saturn.attachment.ResourceHolderAttachment;
import com.iafenvoy.saturn.data.resource.Resource;
import com.iafenvoy.saturn.registry.SaturnAttachments;
import com.iafenvoy.saturn.util.formula.FormulaContext;
import com.mojang.authlib.GameProfile;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.entity.vehicle.boat.Boat;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.RegisterEvent;
import org.jspecify.annotations.NonNull;

import java.util.*;
import java.util.function.*;

import static com.iafenvoy.cofire.registry.CofireDataComponents.PREP_TICKS;
import static com.iafenvoy.cofire.registry.CofireDataComponents.SHAPING_TICKS;
import static net.minecraft.world.InteractionHand.MAIN_HAND;
import static net.minecraft.world.InteractionHand.OFF_HAND;

@Mod("cofire_test")
public class Tests {
    private static final Identifier ROOM = Identifier.parse("cofire_test:crafts");

    static void scenario(IEventBus bus, String name, int timeout, Consumer<GameTestHelper> body) {
        var id = Identifier.parse("cofire_test:" + name);
        bus.addListener(RegisterEvent.class, e -> e.register(Registries.TEST_FUNCTION, id, () -> body));
        bus.addListener(RegisterGameTestsEvent.class, e -> {
            var env = e.registerEnvironment(id, new TestEnvironmentDefinition.AllOf(List.of()));
            var data = new TestData<>(env, ROOM, timeout, 0, true, Rotation.NONE, false, 1, 1, true, 0);
            e.registerTest(id, new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, id), data));
        });
    }

    public Tests(IEventBus bus) {
        NeoForge.EVENT_BUS.addListener(FieldRite.Resolve.class, FieldSignsTests::resolve);
        String world = System.getProperty("cofire.test.world");
        if (world != null) {
            PersistentGameTest.install(bus, world);
            return;
        }
        scenario(bus, "free_flight", 650, FlightTests::run);
        scenario(bus, "natural_cultivation", 2400, NaturalCultivationTests::run);
        scenario(bus, "field_signs", 240, FieldSignsTests::run);
        scenario(bus, "craft_tools", 4050, CraftToolTests::run);
        scenario(bus, "apothecary", 350, AlchemyExpansionTests::run);
        scenario(bus, "furnace_cycle", 2500, AlchemyExpansionTests::burnCycle);
        scenario(bus, "pole", 2500, PoleTests::run);
        scenario(bus, "wards", 390, WardTests::run);
        scenario(bus, "cells", 1850, CellTests::run);
        scenario(bus, "study", 120, StudyTests::run);
        scenario(bus, "simmer", 250, SimmerTests::run);
        scenario(bus, "settlement_history", 250, SettlementHistoryTests::run);
        scenario(bus, "quench_inventory", 120, QuenchInventoryTests::run);

        scenario(bus, "crossing", 200, CrossingTests::run);
        scenario(bus, "crafts", 220, Tests::check);
        scenario(bus, "catalog", 120, CatalogChecks::verify);
    }

    // FakePlayer has no automatic use loop. Drive vanilla's protected tick, including NeoForge events.
    private static final class DosePlayer extends FakePlayer {
        DosePlayer(ServerLevel world) {
            super(world, new GameProfile(UUID.randomUUID(), "Aspirant"));
        }

        String feedback = "", doseName = "";
        int percent;

        @Override
        public void sendSystemMessage(@NonNull Component message, boolean overlay) {
            if (overlay && message.getContents() instanceof TranslatableContents tr
                    && tr.getKey().startsWith("cofire.dose.")) {
                this.feedback = tr.getKey();
                this.doseName = ((Component) tr.getArgs()[0]).getString();
                if (tr.getArgs().length > 1) this.percent = (int) tr.getArgs()[1];
            }
        }

        void beginDose() {
            this.feedback = "";
            this.percent = -1;
            this.getMainHandItem().getItem().use(this.level(), this, MAIN_HAND);
        }

        void advanceUse(int ticks) {
            for (int t = 0; t < ticks && this.isUsingItem(); t++) this.updateUsingItem(this.getUseItem());
        }
    }

    static Item item(String path) {
        return BuiltInRegistries.ITEM.getOptional(Identifier.parse("cofire:" + path)).orElseThrow();
    }

    static ItemStack make(ServerLevel world, String expected, Item... ingredients) {
        return makeBatch(world, expected, 1, ingredients);
    }

    static ItemStack makeBatch(ServerLevel world, String expected, int count, Item... ingredients) {
        if (ingredients.length < 1 || ingredients.length > 9) throw new IllegalArgumentException(expected);
        var grid = new ArrayList<>(Collections.nCopies(9, ItemStack.EMPTY));
        for (int i = 0; i < ingredients.length; i++) grid.set(i, ingredients[i].getDefaultInstance());
        var input = CraftingInput.of(3, 3, grid);
        var result = world.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, world)
                .orElseThrow(() -> new IllegalStateException("missing " + expected)).value().assemble(input);
        if (result.getCount() != count || !result.is(BuiltInRegistries.ITEM.getOptional(Identifier.parse("cofire:" + expected)).orElseThrow()))
            throw new IllegalStateException("unexpected " + expected + " recipe " + result);
        return result;
    }

    private static ItemStack mill(ServerLevel world, BlockPos spot, ServerPlayer user) {
        var mill = make(world, "inkstone", Items.TERRACOTTA, Items.TERRACOTTA, Items.SMOOTH_STONE_SLAB);
        var paper = make(world, "reed_paper", Items.SUGAR_CANE, Items.SUGAR_CANE, Items.WHEAT);
        var pigment = make(world, "cinnabar", Items.REDSTONE, Items.CLAY_BALL);
        world.setBlockAndUpdate(spot, Block.byItem(mill.getItem()).defaultBlockState());
        Runnable tap = () -> user.gameMode.useItemOn(user, world, user.getMainHandItem(), MAIN_HAND,
                new BlockHitResult(spot.getCenter().add(0, .5, 0), Direction.UP, spot, false));
        user.setItemInHand(MAIN_HAND, Items.WATER_BUCKET.getDefaultInstance());
        tap.run();
        if (!user.getMainHandItem().is(Items.BUCKET)) throw new IllegalStateException("lost bucket");
        for (int n = 0; n < 12; n++) {
            user.setItemInHand(MAIN_HAND, pigment.copyWithCount(2));
            tap.run();
            tap.run();
            if (user.getMainHandItem().getCount() != 1) throw new IllegalStateException("pigment debit " + n);
            user.setItemInHand(MAIN_HAND, paper.copyWithCount(2));
            tap.run();
            if (user.getMainHandItem().getCount() != 2) throw new IllegalStateException("stacked sheets");
            user.setItemInHand(MAIN_HAND, paper.copy());
            tap.run();
            if (!(user.getMainHandItem().getItem() instanceof PaperItem))
                throw new IllegalStateException("failed sheet " + n);
        }
        var result = user.getMainHandItem();
        user.setItemInHand(MAIN_HAND, pigment.copy());
        tap.run();
        if (user.getMainHandItem().getCount() != 1) throw new IllegalStateException("thirteenth measure");
        return result;
    }

    static void room(ServerLevel level, BlockPos table, Direction dir) {
        level.setBlockAndUpdate(table, Blocks.CARTOGRAPHY_TABLE.defaultBlockState());
        level.setBlockAndUpdate(table.relative(dir), BuiltInRegistries.BLOCK.getOptional(Identifier.parse("cofire:drying_rack")).orElseThrow().defaultBlockState());
        level.setBlockAndUpdate(table.relative(dir.getOpposite()), BuiltInRegistries.BLOCK.getOptional(Identifier.parse("cofire:inkstone")).orElseThrow().defaultBlockState());
    }

    static void seal(ServerPlayer user, BlockPos rack) {
        var held = user.getMainHandItem();
        var hit = new BlockHitResult(rack.getCenter().add(0, .5, 0), Direction.UP, rack, false);
        held.getItem().onItemUseFirst(held, new UseOnContext(user, MAIN_HAND, hit));
    }

    static void collect(ServerPlayer user, BlockPos rack) {
        user.gameMode.useItemOn(user, user.level(), user.getMainHandItem(), MAIN_HAND,
                new BlockHitResult(rack.getCenter().add(0, .5, 0), Direction.UP, rack, false));
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void dryNow(ServerPlayer user, BlockPos spot) {
        dryNow(user, spot, 125);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static void dryNow(ServerPlayer user, BlockPos spot, int ticks) {
        var world = user.level();
        var state = world.getBlockState(spot);
        var holder = world.getBlockEntity(spot);
        BlockEntityTicker ticker = state.getTicker(world, holder.getType());
        for (int i = 0; i < ticks; i++) ticker.tick(world, spot, state, holder);
        user.setShiftKeyDown(false);
        collect(user, spot);
        user.setShiftKeyDown(true);
    }

    private static void collectHundred(ServerPlayer novice,
                                       ServerPlayer other, BlockPos origin) {
        var level = novice.level();
        var manager = level.getServer().getAdvancements();
        var challenge = Objects.requireNonNull(manager.get(Identifier.parse("cofire:guide/seven_flames")));
        var progress = novice.getAdvancements();
        var lamp = BuiltInRegistries.BLOCK.getOptional(Identifier.parse("cofire:rain_lamp")).orElseThrow();
        var keys = List.of("rain", "cicada", "marrow", "tide", "ember_lotus", "star_sand", "frost_marrow");
        var hundred = Objects.requireNonNull(manager.get(Identifier.parse("cofire:guide/hundred_flames")));
        var all = new ArrayList<>(keys);
        hundred.value().criteria().keySet().stream().filter(k -> !keys.contains(k)).sorted().forEach(all::add);
        if (all.size() != 100) throw new IllegalStateException("expected 100 flame criteria");
        var hints = new ArrayList<Component>();
        var reader = new FakePlayer(level,
                new GameProfile(UUID.randomUUID(), "Reader")) {
            @Override
            public void sendSystemMessage(@NonNull Component message) {
                hints.add(message);
            }
        };
        reader.setItemInHand(MAIN_HAND, Items.BOOK.getDefaultInstance());
        reader.setItemInHand(OFF_HAND, Items.PAPER.getDefaultInstance());
        for (int i = 0; i < all.size(); i++) {
            var key = all.get(i);
            var flame = Flame.lookupOrThrow(level.registryAccess(), Identifier.parse("cofire:" + key));
            var site = origin.above(i);
            var previous = new LinkedHashMap<BlockPos, BlockState>();
            BiConsumer<BlockPos, BlockState> place = (at, state) -> {
                previous.putIfAbsent(at, level.getBlockState(at));
                level.setBlockAndUpdate(at, state);
            };
            BiConsumer<ServerPlayer, Character> tap = (actor, side) -> {
                var point = site.getCenter().add(side == 'E' ? .3 : -.3, .5, 0);
                actor.gameMode.useItemOn(actor, level, actor.getMainHandItem(), MAIN_HAND, new BlockHitResult(point, Direction.UP, site, false));
            };
            Consumer<String> reject = reason -> {
                reader.setItemInHand(MAIN_HAND, Items.CHARCOAL.getDefaultInstance());
                hints.clear();
                tap.accept(reader, 'E');
                if (hints.size() != 1 || !hasTranslation(hints.getFirst(), "cofire.flame.lamp." + reason)
                        || !reader.getMainHandItem().is(Items.CHARCOAL) || reader.getMainHandItem().getCount() != 1
                        || level.getBlockState(site) != lamp.defaultBlockState())
                    throw new IllegalStateException("expected " + reason + " for " + key + " got " + hints);
                reader.setItemInHand(MAIN_HAND, Items.BOOK.getDefaultInstance());
            };
            try {
                if (key.equals("rain")) {
                    place.accept(site.below(), Blocks.DIRT.defaultBlockState());
                    place.accept(site, lamp.defaultBlockState());
                    reject.accept("need_base");
                    place.accept(site.below(), flame.foundation().value().defaultBlockState());
                    reject.accept("need_neighbor");
                    place.accept(site.west(), Blocks.LAVA.defaultBlockState().setValue(LiquidBlock.LEVEL, 3));
                    reject.accept("flowing");
                }
                var foundation = flame.foundation().value();
                if (foundation == Blocks.COPPER_BLOCK && !key.equals("ridge_3")) foundation = Blocks.WAXED_COPPER_BLOCK;
                place.accept(site.below(), foundation.defaultBlockState());
                place.accept(site.west().below(), Blocks.STONE.defaultBlockState());
                var neighbor = flame.neighbor().value();
                if (neighbor == Blocks.LIGHTNING_ROD && !key.equals("ridge_7")) neighbor = Blocks.WAXED_LIGHTNING_ROD;
                if (neighbor == Blocks.TORCH || neighbor == Blocks.DRAGON_HEAD) {
                    place.accept(site.west().north(), Blocks.STONE.defaultBlockState());
                    var wall = neighbor == Blocks.TORCH ? Blocks.WALL_TORCH : Blocks.DRAGON_WALL_HEAD;
                    place.accept(site.west(), wall.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
                } else place.accept(site.west(), neighbor.defaultBlockState());
                place.accept(site, lamp.defaultBlockState());
                if (i == 0) {
                    hints.clear();
                    tap.accept(reader, 'E');
                    for (var source : List.of(flame.neighbor().unwrapKey().orElseThrow().identifier(),
                            flame.gift().orElseThrow().offering().unwrapKey().orElseThrow().identifier())) {
                        if (hints.stream().filter(m -> hasTranslation(m, source.toLanguageKey("cofire.source"))).count() != 1)
                            throw new IllegalStateException("missing or repeated source " + key + " " + source);
                    }
                    if (!reader.getMainHandItem().is(Items.BOOK) || !reader.getOffhandItem().is(Items.PAPER))
                        throw new IllegalStateException("source lookup consumed supplies");
                }
                if (flame.moisture()) {
                    place.accept(site.above(), Blocks.STONE.defaultBlockState());
                    if (i == 0) reject.accept("dry");
                    place.accept(site.east(), Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
                    place.accept(site.east().above(2), Blocks.STONE.defaultBlockState());
                    place.accept(site.east().above(), Blocks.POINTED_DRIPSTONE.defaultBlockState().setValue(PointedDripstoneBlock.TIP_DIRECTION, Direction.DOWN));
                }
                if (key.equals("brook_6")) {
                    place.accept(site.east(), Blocks.HAY_BLOCK.defaultBlockState());
                    reader.setItemInHand(MAIN_HAND, Items.CHARCOAL.getDefaultInstance());
                    for (double z : new double[]{0, .3}) {
                        hints.clear();
                        reader.gameMode.useItemOn(reader, level, reader.getMainHandItem(), MAIN_HAND,
                                new BlockHitResult(site.getCenter().add(0, .5, z), Direction.UP, site, false));
                        if (reader.getMainHandItem().getCount() != 1 || hints.size() != 1
                                || !hasTranslation(hints.getFirst(), "cofire.flame.lamp.choose_side"))
                            throw new IllegalStateException("ambiguous lamp " + hints);
                    }
                    reader.setItemInHand(MAIN_HAND, Items.BOOK.getDefaultInstance());
                }
                novice.setItemInHand(MAIN_HAND, Items.CHARCOAL.getDefaultInstance());
                tap.accept(novice, key.equals("brook_6") ? 'W' : 'E');
                if (!novice.getMainHandItem().isEmpty()) throw new IllegalStateException("fuel " + key);
                tap.accept(novice, flame.vents().charAt(0));
                if (i == 0) {
                    var state = level.getBlockState(site);
                    var tag = level.getBlockEntity(site).saveWithFullMetadata(level.registryAccess());
                    var restored = BlockEntity.loadStatic(site, state, tag, level.registryAccess());
                    level.removeBlockEntity(site);
                    level.setBlockEntity(Objects.requireNonNull(restored));
                    var held = other.getMainHandItem();
                    other.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
                    tap.accept(other, flame.vents().charAt(1));
                    other.setItemInHand(MAIN_HAND, held);
                    if (level.getBlockState(site) != state) throw new IllegalStateException("foreign vent " + key);
                }
                tap.accept(novice, flame.vents().charAt(1));
                if (progress.getOrStartProgress(hundred).getCriterion(key).isDone())
                    throw new IllegalStateException("early capture " + key);
                var rival = site.west(2);
                Consumer<Character> direct = side -> reader.gameMode.useItemOn(reader, level,
                        reader.getMainHandItem(), MAIN_HAND, new BlockHitResult(rival.getCenter().add(side == 'E' ? .3 : -.3, .5, 0),
                                Direction.UP, rival, false));
                if (neighbor == Blocks.TORCH) {
                    place.accept(rival.below(), flame.foundation().value().defaultBlockState());
                    place.accept(rival, lamp.defaultBlockState());
                    reader.setItemInHand(MAIN_HAND, Items.CHARCOAL.getDefaultInstance());
                    direct.accept('E');
                    if (!reader.getMainHandItem().isEmpty()) throw new IllegalStateException("wall torch " + key);
                    var source = level.getBlockState(site.west());
                    String reason = switch (key) {
                        case "brook_11" -> {
                            place.accept(rival.below(), Blocks.DIRT.defaultBlockState());
                            yield "restore_base";
                        }
                        case "brook_16" -> {
                            place.accept(site.west(), Blocks.SOUL_WALL_TORCH.defaultBlockState()
                                    .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
                            yield "restore_source";
                        }
                        default -> "wrong_vent";
                    };
                    hints.clear();
                    direct.accept(flame.vents().charAt(0) == 'E' ? 'W' : 'E');
                    if (hints.size() != 1 || !hasTranslation(hints.getFirst(), "cofire.flame.lamp." + reason)
                            || level.getBlockState(rival) != lamp.defaultBlockState())
                        throw new IllegalStateException("interrupted draw " + key + " " + hints);
                    place.accept(site.west(), source);
                    reader.setItemInHand(MAIN_HAND, Items.BOOK.getDefaultInstance());
                }
                if (key.equals("brook_3")) {
                    place.accept(rival.below(), Blocks.STONE.defaultBlockState());
                    place.accept(rival, lamp.defaultBlockState());
                    reader.setItemInHand(MAIN_HAND, Items.CHARCOAL.getDefaultInstance());
                    direct.accept('E');
                    direct.accept('E');
                    direct.accept('W');
                    if (!reader.getMainHandItem().isEmpty() || level.getBlockState(rival) != level.getBlockState(site))
                        throw new IllegalStateException("lamps did not reach third breath together");
                }
                tap.accept(novice, flame.vents().charAt(2));
                if (i == 3 || i == 6) {
                    progress.save();
                    progress.reload(manager);
                }
                var id = Identifier.parse("cofire:" + key);
                var full = progress.getOrStartProgress(hundred);
                if (!full.getCriterion(key).isDone() || full.isDone() != (i == 99))
                    throw new IllegalStateException("hundred " + key);
                level.setBlockAndUpdate(site, Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(site, lamp.defaultBlockState());
                if (key.equals("brook_6")) {
                    reader.setItemInHand(MAIN_HAND, Items.CHARCOAL.getDefaultInstance());
                    hints.clear();
                    tap.accept(reader, 'W');
                    if (reader.getMainHandItem().getCount() != 1 || hints.size() != 1
                            || !hasTranslation(hints.getFirst(), "cofire.flame.lamp.spent"))
                        throw new IllegalStateException("spent source must not switch " + hints);
                    place.accept(site.east(), Blocks.AIR.defaultBlockState());
                }
                reject.accept("spent");
                if (FireSources.remaining(level, site.west()).orElseThrow() != 72000)
                    throw new IllegalStateException("source recovery " + key);
                var report = flame.gift().orElseThrow().status(novice, id);
                if (key.equals("brook_3")) {
                    hints.clear();
                    reader.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
                    direct.accept('E');
                    if (level.getBlockState(rival) != lamp.defaultBlockState() || hints.size() != 1
                            || !hasTranslation(hints.getFirst(), "cofire.flame.lamp.contested")
                            || !hasTranslation(flame.gift().orElseThrow().status(reader, id), "cofire.flame.status.undrawn"))
                        throw new IllegalStateException("contested source " + hints);
                    verifyDeadline(level, site.west());
                    reader.setItemInHand(MAIN_HAND, Items.BOOK.getDefaultInstance());
                }
                if (!hasTranslation(report, "cofire.flame.status.drawn")
                        || !hasTranslation(report, "cofire.flame.status.offering")
                        || !hasTranslation(flame.gift().orElseThrow().status(other, id), "cofire.flame.status.undrawn"))
                    throw new IllegalStateException("personal flame report " + key);
                if (i >= 7) continue;
                var hand = OFF_HAND;
                var saved = novice.getOffhandItem();
                var token = flame.gift().orElseThrow().offering().value().getDefaultInstance();
                novice.setItemInHand(hand, token);
                if (i == 0) {
                    var study = flame.gift().orElseThrow().study().orElseThrow();
                    var spirit = novice.getData(MxtAttachments.CULTIVATION);
                    var arts = novice.getData(MxtAttachments.TECHNIQUE);
                    spirit.setRealmStage(study.realm());
                    FlameGift.invoke(novice, id);
                    if (token.isEmpty() || !FlameGift.known(novice).isEmpty())
                        throw new IllegalStateException("unlearned");
                    arts.addLearnedTechnique(study.affinity());
                    spirit.setRealmStages(Map.of());
                    FlameGift.invoke(novice, id);
                    if (token.isEmpty() || !FlameGift.known(novice).isEmpty())
                        throw new IllegalStateException("mortal");
                    spirit.setRealmStage(study.realm().value().nextRealm().orElseThrow());
                }
                FlameGift.invoke(novice, id);
                if (i == 1) {
                    var study = flame.gift().orElseThrow().study().orElseThrow();
                    if (study.check(novice).passed() || token.isEmpty()) throw new IllegalStateException("no practice");
                    CraftJournal.record(novice, new Workshop.Completion(UUID.randomUUID(), study.craft(),
                            novice.getUUID(), level.dimension().identifier(), site, id, id, true, level.getGameTime()), null);
                    if (!study.check(novice).passed()) throw new IllegalStateException("affinity");
                    var otherArt = Flame.lookupOrThrow(level.registryAccess(),
                            Identifier.parse("cofire:tide")).gift().orElseThrow().study().orElseThrow().affinity();
                    var arts = novice.getData(MxtAttachments.TECHNIQUE);
                    arts.setLearnedTechniques(List.of(otherArt));
                    if (study.check(novice).passed()) throw new IllegalStateException("wrong affinity");
                    arts.setLearnedTechniques(List.of(study.affinity()));
                    FlameGift.invoke(novice, id);
                    if (token.isEmpty()) throw new IllegalStateException("missing prior recognitions");
                }
                boolean accepted = i == 0 || i == 3;
                if (token.isEmpty() != accepted || FlameGift.known(novice).contains(id) != accepted
                        || FlameGift.known(other).contains(id)) throw new IllegalStateException("gift " + key);
                if (i == 3) {
                    FlameGift.invoke(novice, Identifier.parse("cofire:rain"));
                    if (FlameGift.known(novice).size() != 2) throw new IllegalStateException("switch");
                }
                novice.setItemInHand(hand, saved);
                var result = progress.getOrStartProgress(challenge);
                if (!result.getCriterion(key).isDone() || result.isDone() != (i == 6))
                    throw new IllegalStateException("capture " + key);
            } finally {
                previous.reversed().forEach(level::setBlockAndUpdate);
            }
        }
        var registry = level.registryAccess().lookupOrThrow(CofireResourceKeys.FLAME);
        var tokenHand = OFF_HAND;
        var savedHand = novice.getOffhandItem();
        for (int tier = 1; tier <= 5; tier++) {
            var design = Identifier.parse("cofire:training");
            var totals = FlameStudy.totals(novice);
            for (var craft : Workshop.Craft.values()) {
                int needed = switch (tier) {
                    case 1 -> 0;
                    case 2 -> 2;
                    case 3 -> 4;
                    case 4 -> 8;
                    default -> 12;
                };
                for (int n = totals.getOrDefault(craft, 0); n < needed; n++)
                    CraftJournal.record(novice, new Workshop.Completion(UUID.randomUUID(),
                            craft, novice.getUUID(), level.dimension().identifier(), origin, design, design, true, level.getGameTime()), null);
            }
            for (String key : all) {
                var id = Identifier.parse("cofire:" + key);
                var gift = registry.getValue(id).gift().orElseThrow();
                if (gift.tier() != tier || FlameGift.known(novice).contains(id)) continue;
                var study = gift.study().orElseThrow();
                novice.getData(MxtAttachments.CULTIVATION).setRealmStage(study.realm());
                boolean aligned = novice.getData(MxtAttachments.TECHNIQUE).learnedTechniques().contains(study.affinity());
                int minimum = aligned ? (study.practice() + 1) / 2 : study.practice();
                if (!study.eligible(novice, Map.of(study.craft(), minimum))
                        || minimum > 0 && study.eligible(novice, Map.of(study.craft(), minimum - 1)))
                    throw new IllegalStateException("flame practice threshold " + key);
                novice.setItemInHand(tokenHand, gift.offering().value().getDefaultInstance());
                var message = FlameGift.invoke(novice, id);
                if (!hasTranslation(gift.status(novice, id), "cofire.flame.status.called"))
                    throw new IllegalStateException("active " + key);
                if (!novice.getOffhandItem().isEmpty() || !FlameGift.known(novice).contains(id))
                    throw new IllegalStateException(key + " " + message.getString());
            }
            if (FlameGift.known(novice).size() != 20 * tier) throw new IllegalStateException("tier " + tier);
        }
        novice.setItemInHand(tokenHand, savedHand);
        FlameCombatTests.run(novice);
    }

    @SuppressWarnings("unchecked")
    private static void verifyDeadline(ServerLevel level, BlockPos source) {
        var type = (AttachmentType<Map<String, Long>>)
                NeoForgeRegistries.ATTACHMENT_TYPES
                        .getValue(Identifier.parse("cofire:fire_sources"));
        var chunk = level.getChunkAt(source);
        var data = new HashMap<>(chunk.getData(type));
        var key = Long.toString(source.asLong());
        long now = level.getGameTime();
        data.put(key, now + 1);
        chunk.setData(type, Map.copyOf(data));
        if (FireSources.trySpend(level, source)
                || FireSources.remaining(level, source).orElseThrow() != 1)
            throw new IllegalStateException("early or extended cooldown");
        data.put(key, now);
        chunk.setData(type, Map.copyOf(data));
        if (!FireSources.trySpend(level, source)
                || FireSources.remaining(level, source).orElseThrow() != 72000)
            throw new IllegalStateException("source did not renew at deadline");
    }

    static void check(GameTestHelper helper) {

        var registries = helper.getLevel().registryAccess();
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        var stack = item("billet").getDefaultInstance();
        var decoded = stack.copy();
        var component = BuiltInRegistries.DATA_COMPONENT_TYPE.getOptional(Identifier.parse("cofire:billet")).orElseThrow();
        var oldProfile = JsonParser.parseString("""
                {"heat":620,"tip":6,"heel":6,"stress":0,"cracks":0,"fuel":18,"left":0,"right":0,"welded":true,"sealed":false}
                """).getAsJsonObject();
        var legacyForge = (Forge) component.codec().parse(JsonOps.INSTANCE, oldProfile).getOrThrow();
        if (legacyForge.west() != 620 || legacyForge.east() != 620 || legacyForge.secondsLeft() != 90 || !legacyForge.welded())
            throw new IllegalStateException("uniform heat not migrated");
        oldProfile.addProperty("stress", -2);
        var oldBent = (Forge) component.codec().parse(JsonOps.INSTANCE, oldProfile).getOrThrow();
        if (!oldBent.strain().equals(new Forge.Strain(0, -2, 0, false)) || oldBent.stress() != 2)
            throw new IllegalStateException("lost signed stress");
        oldProfile.addProperty("east", 1);
        if (component.codec().parse(JsonOps.INSTANCE, oldProfile).error().isEmpty())
            throw new IllegalStateException("invalid wing heat");
        var player = FakePlayerFactory.getMinecraft(helper.getLevel());
        var pos = helper.absolutePos(new BlockPos(2, 1, 2));
        player.setItemInHand(MAIN_HAND, decoded);
        BiConsumer<Block, Integer> click = (block, n) -> {
            helper.getLevel().setBlockAndUpdate(pos, block.defaultBlockState());
            var point = Vec3.atLowerCornerOf(pos).add(((n - 1) % 3 + .5) / 3, 1, ((n - 1) / 3 + .5) / 3);
            var hit = new BlockHitResult(point, Direction.UP, pos, false);
            player.getMainHandItem().getItem().onItemUseFirst(player.getMainHandItem(), new UseOnContext(player, MAIN_HAND, hit));
            if (block == Blocks.CARTOGRAPHY_TABLE && player.isShiftKeyDown() && n == 5 &&
                    Workshop.trial(player.getMainHandItem()).flatMap(FlowTrial::design).isPresent()) {
                seal(player, pos.east());
                if (player.getMainHandItem().isEmpty()) dryNow(player, pos.east());
            }
        };
        {
            var clay = make(helper.getLevel(), "billet", Items.CLAY_BALL, Items.CLAY_BALL);
            var journalBefore = CraftJournal.of(player);
            var events = new ArrayList<Workshop.Completion>();
            var watcher = Workshop.subscribe(events::add);
            player.setPos(pos.getCenter().add(0, 1, 0));
            player.setItemInHand(MAIN_HAND, clay.copy());
            click.accept(Blocks.ANVIL, 4);
            click.accept(Blocks.ANVIL, 6);
            if (Workshop.inspect(player.getMainHandItem()).forge().orElseThrow().cracks() != 2)
                throw new IllegalStateException("practice crack");
            click.accept(Blocks.SMITHING_TABLE, 5);
            if (!ItemStack.matches(player.getMainHandItem(), clay))
                throw new IllegalStateException("practice failed reset");
            click.accept(Blocks.FURNACE, 5);
            for (int cell : new int[]{5, 4, 6}) click.accept(Blocks.ANVIL, cell);
            player.setShiftKeyDown(true);
            click.accept(Blocks.FURNACE, 5);
            click.accept(Blocks.FURNACE, 5);
            player.setShiftKeyDown(false);
            player.setItemInHand(OFF_HAND, ItemStack.EMPTY);
            click.accept(Blocks.CAULDRON, 5);
            coolHeld(player);
            if (Workshop.inspect(player.getMainHandItem()).forge().orElseThrow().inspect() != Forge.Result.SWORD)
                throw new IllegalStateException("clay did not form a sword");
            proof(player, pos.south(2), false);
            if (!ItemStack.matches(player.getMainHandItem(), clay) || !events.isEmpty()
                    || !journalBefore.equals(CraftJournal.of(player)))
                throw new IllegalStateException("clay produced value");
            try {
                watcher.close();
            } catch (Exception ex) {
                throw new IllegalStateException(ex);
            }
            player.setItemInHand(MAIN_HAND, decoded);
        }
        for (int i = 0; i < 6; i++) click.accept(Blocks.FURNACE, 5);
        var spare = decoded.copy();
        spare.getItem().inventoryTick(spare, helper.getLevel(), player, null);
        if (spare.has(PREP_TICKS.get())) throw new IllegalStateException("idle billet progress");
        for (int tick = 0; tick < 599; tick++)
            decoded.getItem().inventoryTick(decoded, helper.getLevel(), player, EquipmentSlot.MAINHAND);
        var early = decoded.copy();
        click.accept(Blocks.ANVIL, 4);
        if (!ItemStack.matches(decoded, early)) throw new IllegalStateException("early chamber");
        ForgeTime.tick(helper.getLevel(), decoded);
        click.accept(Blocks.ANVIL, 5);
        if (decoded.getOrDefault(PREP_TICKS.get(), 0) != 600 || decoded.has(SHAPING_TICKS.get()))
            throw new IllegalStateException("preparation overflow");
        click.accept(Blocks.ANVIL, 4);
        for (int tick = 0; tick < 500; tick++) ForgeTime.tick(helper.getLevel(), decoded);
        var half = ItemStack.CODEC.encodeStart(ops, decoded).getOrThrow();
        player.setItemInHand(MAIN_HAND, ItemStack.CODEC.parse(ops, half).getOrThrow());
        click.accept(Blocks.ANVIL, 6);
        player.setShiftKeyDown(true);
        click.accept(Blocks.FURNACE, 5);
        click.accept(Blocks.FURNACE, 5);
        player.setShiftKeyDown(false);
        player.setItemInHand(OFF_HAND, ItemStack.EMPTY);
        click.accept(Blocks.WATER_CAULDRON, 5);
        coolHeld(player);
        player.setShiftKeyDown(true);
        click.accept(Blocks.SMITHING_TABLE, 5);
        player.setShiftKeyDown(false);
        click.accept(Blocks.SMITHING_TABLE, 5);
        if (!player.getMainHandItem().is(stack.getItem())) throw new IllegalStateException("smithing bypass");
        player.setPos(pos.getCenter().add(0, 1, 0));
        var timedWork = player.getMainHandItem();
        int worked = timedWork.getOrDefault(SHAPING_TICKS.get(), 0);
        if (worked < 1) throw new IllegalStateException("lost shaping time");
        int shapingTarget = Workshop.inspect(timedWork).forge().orElseThrow().welded() ? 1100 : 1000;
        for (int i = worked; i < shapingTarget; i++) ForgeTime.tick(player.level(), timedWork);
        proof(player, pos.south(2), true);
        if (!player.getMainHandItem().is(item("double_pot"))) throw new IllegalStateException("pot");
        player.setItemInHand(OFF_HAND, Items.DANDELION.getDefaultInstance());
        click.accept(Blocks.CAMPFIRE, 5);
        click.accept(Blocks.CAMPFIRE, 5);
        player.setItemInHand(OFF_HAND, Items.SWEET_BERRIES.getDefaultInstance());
        click.accept(Blocks.CAMPFIRE, 5);
        click.accept(Blocks.CAMPFIRE, 5);
        click.accept(Blocks.WATER_CAULDRON, 5);
        if (!player.getOffhandItem().has(MxtDataComponents.PILL)) throw new IllegalStateException("pill");
        var brew = player.getMainHandItem();
        player.setItemInHand(OFF_HAND, Items.SNOWBALL.getDefaultInstance());
        click.accept(Blocks.CAMPFIRE, 5);
        click.accept(Blocks.CAMPFIRE, 5);
        click.accept(Blocks.WATER_CAULDRON, 5);
        if (!player.getOffhandItem().is(MxtItems.ALCHEMY_DREGS.get()))
            throw new IllegalStateException("cold extraction overheated");
        player.setItemInHand(OFF_HAND, Items.SNOWBALL.getDefaultInstance());
        click.accept(Blocks.CAMPFIRE, 5);
        click.accept(Blocks.WATER_CAULDRON, 5);
        player.setItemInHand(OFF_HAND, Items.COAL.getDefaultInstance());
        click.accept(Blocks.CAMPFIRE, 5);
        if (!player.getOffhandItem().is(Items.COAL)) throw new IllegalStateException("wrong herb consumed");
        player.setItemInHand(OFF_HAND, Items.KELP.getDefaultInstance());
        click.accept(Blocks.CAMPFIRE, 5);
        player.setItemInHand(OFF_HAND, Items.SUGAR.getDefaultInstance());
        click.accept(Blocks.CAMPFIRE, 5);
        click.accept(Blocks.CAMPFIRE, 5);
        player.setItemInHand(OFF_HAND, new ItemStack(Items.STONE, 64));
        click.accept(Blocks.WATER_CAULDRON, 5);
        if (player.getOffhandItem().getCount() != 64 || Workshop.inspect(brew).brewing() != 4)
            throw new IllegalStateException("occupied hand");
        player.setItemInHand(OFF_HAND, ItemStack.EMPTY);
        click.accept(Blocks.WATER_CAULDRON, 5);
        var clear = player.getOffhandItem().get(MxtDataComponents.PILL).pill().orElseThrow();
        if (!clear.unwrapKey().orElseThrow().identifier().equals(Identifier.parse("cofire:clear")))
            throw new IllegalStateException("wrong pill");
        player.setItemInHand(OFF_HAND, Items.CORNFLOWER.getDefaultInstance());
        click.accept(Blocks.CAMPFIRE, 5);
        click.accept(Blocks.CAMPFIRE, 5);
        player.setItemInHand(OFF_HAND, Items.MELON_SLICE.getDefaultInstance());
        click.accept(Blocks.CAMPFIRE, 5);
        player.setItemInHand(OFF_HAND, Items.SUGAR.getDefaultInstance());
        click.accept(Blocks.CAMPFIRE, 5);
        click.accept(Blocks.CAMPFIRE, 5);
        click.accept(Blocks.WATER_CAULDRON, 5);
        if (!player.getOffhandItem().get(MxtDataComponents.PILL).pill().orElseThrow().unwrapKey().orElseThrow().identifier().equals(Identifier.parse("cofire:dew")))
            throw new IllegalStateException("alternate brew");
        record Pairing(String pill, Item main, String aligned, String opposed,
                       Item remedy, Item catalyst) {
        }
        for (var pair : List.of(new Pairing("dew", Items.DANDELION, "bell", "snow_cup", Items.SWEET_BERRIES, null),

                new Pairing("clear", Items.SNOWBALL, "snow_cup", "bell", Items.DRIED_KELP, Items.SUGAR),
                new Pairing("vision", Items.CARROT, "herb_rift", "snow_cup", Items.CARROT, Items.GLOWSTONE_DUST),
                new Pairing("vision", Items.CARROT, "mirror_bean", "snow_cup", Items.CARROT, Items.GLOWSTONE_DUST))) {
            for (int mode = 0; mode < (pair.main() == Items.DANDELION ? 6 : 2); mode++) {
                var kettle = item("double_pot").getDefaultInstance();
                player.setItemInHand(MAIN_HAND, kettle);
                player.setItemInHand(OFF_HAND, pair.main().getDefaultInstance());
                click.accept(Blocks.CAMPFIRE, 5);
                click.accept(pair.main() == Items.SNOWBALL ? Blocks.WATER_CAULDRON : Blocks.CAMPFIRE, 5);
                var ingredient = BuiltInRegistries.ITEM.getOptional(Identifier.parse("cofire:" + (mode == 0 || mode == 4 ? pair.aligned() : pair.opposed()))).orElseThrow().getDefaultInstance();
                player.setItemInHand(OFF_HAND, ingredient);
                click.accept(Blocks.CAMPFIRE, 5);
                if (ingredient.isEmpty() || Workshop.inspect(kettle).brewing() != 2)
                    throw new IllegalStateException("immature auxiliary " + pair);
                boolean stacked = mode == 3 && pair.opposed().equals("mirror_bean");
                ingredient.set(MxtDataComponents.HERB_AGE, mode == 3 ? 1 : mode >= 4 ? 2 : 3);
                var beforePreview = kettle.copy();
                var beforeHerb = ingredient.copy();
                player.setShiftKeyDown(true);
                click.accept(Blocks.WATER_CAULDRON, 5);
                player.setShiftKeyDown(false);
                if (!ItemStack.matches(beforePreview, kettle) || !ItemStack.matches(beforeHerb, player.getOffhandItem()))
                    throw new IllegalStateException("preview changed inputs " + pair);
                click.accept(Blocks.CAMPFIRE, 5);
                if (!ingredient.isEmpty()) throw new IllegalStateException("auxiliary refused " + pair);
                if (mode == 1 || mode == 2 || mode == 5 || stacked) {
                    var previous = Workshop.inspect(kettle);
                    kettle = ItemStack.CODEC.parse(ops, ItemStack.CODEC.encodeStart(ops, kettle).getOrThrow()).getOrThrow();
                    player.setItemInHand(MAIN_HAND, kettle);
                    player.setItemInHand(OFF_HAND, Items.STICK.getDefaultInstance());
                    click.accept(Blocks.WATER_CAULDRON, 5);
                    click.accept(Blocks.CAMPFIRE, 5);
                    if (previous.brewing() != 7 || !previous.equals(Workshop.inspect(kettle))
                            || !player.getOffhandItem().is(Items.STICK))
                        throw new IllegalStateException("conflict lost " + pair);
                    if (mode == 2) {
                        player.setItemInHand(OFF_HAND, ItemStack.EMPTY);
                        click.accept(Blocks.WATER_CAULDRON, 5);
                        if (!player.getOffhandItem().is(MxtItems.ALCHEMY_DREGS.get()))
                            throw new IllegalStateException("discard " + pair);
                        continue;
                    }
                    player.setItemInHand(OFF_HAND, new ItemStack(pair.remedy(), 2));
                    click.accept(Blocks.WATER_CAULDRON, 5);
                    if (player.getOffhandItem().getCount() != 1) throw new IllegalStateException("remedy " + pair);
                }
                if (pair.catalyst() != null) {
                    player.setItemInHand(OFF_HAND, pair.catalyst().getDefaultInstance());
                    click.accept(Blocks.CAMPFIRE, 5);
                }
                player.setItemInHand(OFF_HAND, ItemStack.EMPTY);
                click.accept(Blocks.CAMPFIRE, 5);
                click.accept(Blocks.WATER_CAULDRON, 5);
                var outcome = player.getOffhandItem();
                String quality = mode == 1 || mode == 5 || stacked ? "low" : mode == 0 ?
                        (pair.main() == Items.CARROT ? "high" : "perfect") : (pair.main() == Items.CARROT ? "middle" : "high");
                if (!outcome.get(MxtDataComponents.PILL).pill().orElseThrow().is(Identifier.parse("cofire:" + pair.pill()))
                        || !outcome.get(MxtDataComponents.QUALITY).is(Identifier.parse("cofire:" + quality)))
                    throw new IllegalStateException("herb result " + pair + " " + outcome.getComponents());
            }
        }
        player.setItemInHand(MAIN_HAND, brew);
        var artifact = ArtifactService.definition(registries, brew).orElseThrow();
        var energy = artifact.value().spiritCapacity().keySet().iterator().next();
        if (ArtifactService.addEnergy(registries, brew, energy, 8, 0, FormulaContext.of(player)) != 8)
            throw new IllegalStateException("artifact capacity");
        var seed = item("bell");
        var herbBlock = BuiltInRegistries.BLOCK.getOptional(Identifier.parse("cofire:bell")).orElseThrow();
        player.setItemInHand(OFF_HAND, seed.getDefaultInstance());
        click.accept(Blocks.CAMPFIRE, 5);
        if (!player.getOffhandItem().is(seed) || Workshop.inspect(brew).brewing() != 0)
            throw new IllegalStateException("immature herb");
        helper.getLevel().setBlockAndUpdate(pos.below(), Blocks.GRASS_BLOCK.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(pos, herbBlock.defaultBlockState());
        var fruit = new ItemEntity(helper.getLevel(), 0, 0, 0, seed.getDefaultInstance());
        int wildYears = (int) SpiritHerbGrowthService.ageAt(helper.getLevel(), pos, herbBlock.defaultBlockState()).orElseThrow();
        SpiritHerbGrowthService.harvested(helper.getLevel(), pos, herbBlock.defaultBlockState(), List.of(fruit));
        if (wildYears < 1 || wildYears > 3 || fruit.getItem().getOrDefault(MxtDataComponents.HERB_AGE, -1) != wildYears
                || !fruit.getItem().get(MxtDataComponents.QUALITY).is(Identifier.parse("cofire:" + List.of("low", "middle", "high").get(wildYears - 1))))
            throw new IllegalStateException("wild age " + wildYears);
        fruit.getItem().set(MxtDataComponents.HERB_AGE, 1);
        SpiritHerbGrowthService.placed(helper.getLevel(), pos, herbBlock.defaultBlockState());
        if (SpiritHerbGrowthService.ageAt(helper.getLevel(), pos, herbBlock.defaultBlockState()).orElseThrow() != 0)
            throw new IllegalStateException("fresh seed");
        player.setItemInHand(OFF_HAND, fruit.getItem());
        click.accept(Blocks.CAMPFIRE, 5);
        if (!player.getOffhandItem().isEmpty() || Workshop.inspect(brew).brewing() != 1)
            throw new IllegalStateException("mature herb refused");
        room(helper.getLevel(), pos, Direction.EAST);
        player.setPos(pos.getCenter().add(0, 1, 0));
        player.setItemInHand(MAIN_HAND, item("ink_paper").getDefaultInstance());
        for (int n : new int[]{1, 4, 7, 8, 5, 2, 3, 6, 9}) click.accept(Blocks.CARTOGRAPHY_TABLE, n);
        player.setShiftKeyDown(true);
        click.accept(Blocks.CARTOGRAPHY_TABLE, 5);
        player.setShiftKeyDown(false);
        if (!player.getMainHandItem().is(item("ink_paper"))) throw new IllegalStateException("free inscription");
        var inkPool = player.getData(SaturnAttachments.RESOURCE_HOLDER);
        var inkQi = registries.lookupOrThrow(MxtResourceKeys.AURA).getOrThrow(ResourceKey.create(MxtResourceKeys.AURA, Identifier.parse("cofire:hearth"))).value().resource();
        inkPool.set(inkQi, 30);
        player.setShiftKeyDown(true);
        click.accept(Blocks.CARTOGRAPHY_TABLE, 5);
        player.setShiftKeyDown(false);
        if (inkPool.get(inkQi) != 26 || !player.getMainHandItem().has(MxtDataComponents.QUALITY))
            throw new IllegalStateException("ink quality or cost");
        if (player.getMainHandItem().get(MxtDataComponents.TALISMAN).talisman().isEmpty())
            throw new IllegalStateException("sigil");
        for (int repeat = 0; repeat < 2; repeat++) {
            player.setItemInHand(MAIN_HAND, item("ink_paper").getDefaultInstance());
            for (int n : new int[]{1, 4, 7, 8, 5, 2, 3, 6, 9}) click.accept(Blocks.CARTOGRAPHY_TABLE, n);
            player.setShiftKeyDown(true);
            click.accept(Blocks.CARTOGRAPHY_TABLE, 5);
            player.setShiftKeyDown(false);
            if (player.getMainHandItem().get(MxtDataComponents.TALISMAN).talisman().isEmpty())
                throw new IllegalStateException("sigil");
        }
        var practiceBrush = item("brush").getDefaultInstance();
        var dipped = practiceBrush.copy();
        var smokeInk = item("sig_ink").getDefaultInstance();
        if (BrushPigmentService.dipFromCarried(dipped, smokeInk) <= 0 || !smokeInk.isEmpty()
                || !BrushPigmentService.consume(dipped, 1) || BrushPigmentService.isReady(practiceBrush)
                || BrushPigmentService.isBrush(item("ink_paper").getDefaultInstance()))
            throw new IllegalStateException("brush pigment isolation");
        var journalBefore = CraftJournal.of(player);
        double qiBefore = inkPool.get(inkQi);
        player.setItemInHand(MAIN_HAND, practiceBrush);
        click.accept(Blocks.CARTOGRAPHY_TABLE, 1);
        if (!Workshop.inspect(practiceBrush).strokes().isEmpty()) throw new IllegalStateException("dry training brush");
        click.accept(Blocks.WATER_CAULDRON, 5);
        for (int n : new int[]{1, 4, 7, 8, 5, 2, 3, 6, 9}) click.accept(Blocks.CARTOGRAPHY_TABLE, n);
        if (!Workshop.inspect(practiceBrush).strokes().equals("147852369"))
            throw new IllegalStateException("water trace");
        player.setShiftKeyDown(true);
        click.accept(Blocks.CARTOGRAPHY_TABLE, 5);
        click.accept(Blocks.CARTOGRAPHY_TABLE, 5);
        player.setShiftKeyDown(false);
        if (player.getMainHandItem() != practiceBrush || practiceBrush.getDamageValue() != 0 ||
                !journalBefore.equals(CraftJournal.of(player)) || inkPool.get(inkQi) != qiBefore ||
                Workshop.inspect(practiceBrush).batch().isPresent() ||
                !Workshop.inspect(practiceBrush).strokes().isEmpty())
            throw new IllegalStateException("practice produced value");
        var repairPaper = item("ink_paper").getDefaultInstance();
        player.setItemInHand(MAIN_HAND, repairPaper);
        click.accept(Blocks.CARTOGRAPHY_TABLE, 1);
        click.accept(Blocks.CARTOGRAPHY_TABLE, 4);
        player.setShiftKeyDown(true);
        click.accept(Blocks.CARTOGRAPHY_TABLE, 4);
        var inkKey = BuiltInRegistries.DATA_COMPONENT_TYPE.getOptional(Identifier.parse("cofire:ink_state")).orElseThrow();
        if (!(repairPaper.get(inkKey) instanceof InkState wetInk) || wetInk.spent() != 2 || wetInk.blots() != 1)
            throw new IllegalStateException("wet ink refund");
        var brush = item("brush").getDefaultInstance();
        player.setItemInHand(OFF_HAND, brush);
        click.accept(Blocks.CARTOGRAPHY_TABLE, 4);
        if (brush.getDamageValue() != 0 || !Workshop.inspect(repairPaper).strokes().equals("1"))
            throw new IllegalStateException("double blot");
        player.setShiftKeyDown(false);
        var tutorBook = item("manual").getDefaultInstance();
        player.setItemInHand(MAIN_HAND, tutorBook);
        player.setItemInHand(OFF_HAND, Items.PAPER.getDefaultInstance());
        player.setShiftKeyDown(true);
        click.accept(Blocks.CRAFTING_TABLE, 5);
        player.setShiftKeyDown(false);
        var lesson = player.getOffhandItem().split(1);
        var labelText = lesson.get(DataComponents.ITEM_NAME);
        if (labelText == null || !hasTranslation(labelText, "cofire.journal.lesson")
                || !hasTranslation(labelText, "mxt.talisman.cofire.night"))
            throw new IllegalStateException("lesson must retain nested localized name");
        var secondCopy = lesson.copy();
        var student = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "Student"));
        student.setItemInHand(MAIN_HAND, tutorBook.copy());
        student.setItemInHand(OFF_HAND, lesson);
        student.setShiftKeyDown(true);
        var study = new UseOnContext(student, MAIN_HAND, new BlockHitResult(pos.getCenter(), Direction.UP, pos, false));
        tutorBook.getItem().onItemUseFirst(student.getMainHandItem(), study);
        var learned = CraftJournal.of(student).find(Workshop.Craft.INSCRIPTION, Identifier.parse("cofire:night")).orElseThrow();
        if (learned.successes() != 0 || !student.getOffhandItem().isEmpty())
            throw new IllegalStateException("lesson copied mastery");
        student.setItemInHand(OFF_HAND, secondCopy);
        tutorBook.getItem().onItemUseFirst(student.getMainHandItem(), study);
        if (student.getOffhandItem().getCount() != 1 || !CraftJournal.of(student).find(learned.craft(), learned.design()).orElseThrow().equals(learned))
            throw new IllegalStateException("known lesson consumed or changed mastery");
        student.setItemInHand(OFF_HAND, ItemStack.EMPTY);
        player.setItemInHand(MAIN_HAND, item("ink_paper").getDefaultInstance());
        var blankSheet = mill(helper.getLevel(), pos, player);
        player.setItemInHand(MAIN_HAND, blankSheet.copy());
        click.accept(Blocks.CARTOGRAPHY_TABLE, 1);
        click.accept(Blocks.CARTOGRAPHY_TABLE, 1);
        click.accept(Blocks.CARTOGRAPHY_TABLE, 3);
        var badHit = new BlockHitResult(Vec3.atLowerCornerOf(pos).add(.5, .8, .16), Direction.UP, pos, false);
        player.getMainHandItem().getItem().onItemUseFirst(player.getMainHandItem(), new UseOnContext(player, MAIN_HAND, badHit));
        if (!Workshop.inspect(player.getMainHandItem()).strokes().equals("1") ||
                Workshop.ink(player.getMainHandItem()).orElseThrow().spent() != 1)
            throw new IllegalStateException("duplicate, skipped cell or invalid plane");
        double beforeLoops = inkPool.get(inkQi);
        var northTip = new BlockHitResult(Vec3.atLowerCornerOf(pos).add(.5, 1, .04), Direction.UP, pos, false);
        Runnable flick = () -> player.getMainHandItem().getItem().onItemUseFirst(player.getMainHandItem(), new UseOnContext(player, MAIN_HAND, northTip));
        Runnable sealSplit = () -> {
            player.setShiftKeyDown(true);
            click.accept(Blocks.CARTOGRAPHY_TABLE, 5);
            player.setShiftKeyDown(false);
        };
        for (String arms : List.of("58741289632", "58963287412", "58741287412")) {
            player.setItemInHand(MAIN_HAND, blankSheet.copy());
            player.setItemInHand(OFF_HAND, ItemStack.EMPTY);
            inkPool.set(inkQi, 10);
            for (char cell : arms.toCharArray()) click.accept(Blocks.CARTOGRAPHY_TABLE, cell - '0');
            if (Workshop.ink(player.getMainHandItem()).orElseThrow().spent() != 10)
                throw new IllegalStateException("lift charged");
            if (arms.equals("58741289632")) {
                flick.run();
                sealSplit.run();
                if (inkPool.get(inkQi) != 10 || player.getMainHandItem().has(MxtDataComponents.TALISMAN))
                    throw new IllegalStateException("thin outlet accepted");
                player.setShiftKeyDown(true);
                click.accept(Blocks.CARTOGRAPHY_TABLE, 1);
                player.setShiftKeyDown(false);
            }
            player.setItemInHand(OFF_HAND, brush.copy());
            flick.run();
            var flow = SplitFlow.read(Workshop.inspect(player.getMainHandItem()).strokes());
            sealSplit.run();
            var feather = player.getMainHandItem().get(MxtDataComponents.TALISMAN);
            if (arms.equals("58741287412")) {
                if (flow.test() != SplitFlow.State.SHORT || feather != null || inkPool.get(inkQi) != 10)
                    throw new IllegalStateException("shorted split");
                continue;
            } else if (flow.test() != SplitFlow.State.PASS || feather == null ||
                    !feather.talisman().orElseThrow().is(Identifier.parse("cofire:feather")) || inkPool.get(inkQi) != 4)
                throw new IllegalStateException("split failed " + arms + " " + flow);
            System.out.println("SCRIPT_FINISH 3 feather");
            FieldSignsTests.fieldUse(helper.getLevel(), pos.above(26), 3, "feather", player.getMainHandItem().copy());
        }
        player.setItemInHand(OFF_HAND, ItemStack.EMPTY);
        var sedge = item("glass_sedge");
        var eastTip = new BlockHitResult(Vec3.atLowerCornerOf(pos).add(.96, 1, .5), Direction.UP, pos, false);
        for (String surveyPath : List.of("54123647896", "54789641236")) {
            player.setItemInHand(MAIN_HAND, blankSheet.copy());
            player.setItemInHand(OFF_HAND, brush.copy());
            inkPool.set(inkQi, 10);
            for (char cell : surveyPath.toCharArray()) click.accept(Blocks.CARTOGRAPHY_TABLE, cell - '0');
            var drawn = player.getMainHandItem();
            drawn.getItem().onItemUseFirst(drawn, new UseOnContext(player, MAIN_HAND, eastTip));
            sealSplit.run();
            if (inkPool.get(inkQi) != 10 || drawn != player.getMainHandItem() ||
                    Workshop.trial(drawn).flatMap(FlowTrial::design).isEmpty())
                throw new IllegalStateException("survey missing sedge " + Workshop.inspect(drawn));
            player.setItemInHand(OFF_HAND, new ItemStack(sedge, 2));
            inkPool.set(inkQi, 4);
            sealSplit.run();
            if (inkPool.get(inkQi) != 4 || player.getOffhandItem().getCount() != 2 || drawn != player.getMainHandItem())
                throw new IllegalStateException("survey missing qi");
            inkPool.set(inkQi, 10);
            sealSplit.run();
            if (inkPool.get(inkQi) != 5 || player.getOffhandItem().getCount() != 1 ||
                    !player.getMainHandItem().get(MxtDataComponents.TALISMAN).talisman().orElseThrow().is(Identifier.parse("cofire:survey")))
                throw new IllegalStateException("survey seal " + surveyPath);
            System.out.println("SCRIPT_FINISH 3 survey");
            var scout = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "Scout"));
            var bank = pos.above(18);
            scout.setPos(bank.getCenter());
            scout.setYRot(0);
            scout.setXRot(85);
            var surface = bank.south(5).below();
            var world = helper.getLevel();
            for (int depth : new int[]{0, 1, 3})
                world.setBlockAndUpdate(surface.below(depth), Blocks.WATER.defaultBlockState());
            if (TideSurvey.find(scout).isPresent()) throw new IllegalStateException("disconnected water");
            world.setBlockAndUpdate(surface.below(2), Blocks.WATER.defaultBlockState());
            world.setBlockAndUpdate(bank.south(2), Blocks.STONE.defaultBlockState());
            if (TideSurvey.find(scout).isPresent()) throw new IllegalStateException("survey through wall");
            world.removeBlock(bank.south(2), false);
            var reading = TideSurvey.find(scout).orElseThrow();
            if (reading.depth() != 4 || !reading.position().equals(surface))
                throw new IllegalStateException("shore depth " + reading);
            var floor = surface.below(4);
            var oldFloor = world.getBlockState(floor);
            var near = surface.north(2);
            for (var mud : List.of(Blocks.MUD, Blocks.MUDDY_MANGROVE_ROOTS)) {
                world.setBlockAndUpdate(floor, mud.defaultBlockState());
                if (TideSurvey.find(scout).isPresent())
                    throw new IllegalStateException("turbid sounding " + mud);
            }
            for (int d = 0; d < 3; d++) world.setBlockAndUpdate(near.below(d), Blocks.WATER.defaultBlockState());
            world.setBlockAndUpdate(near.below(), Blocks.KELP.defaultBlockState());
            var kelpReading = TideSurvey.find(scout).orElseThrow();
            if (!kelpReading.position().equals(near) || kelpReading.depth() != 3)
                throw new IllegalStateException("clear kelp " + kelpReading);
            world.setBlockAndUpdate(near.below(), Blocks.OAK_SLAB.defaultBlockState()
                    .setValue(BlockStateProperties.WATERLOGGED, true));
            if (TideSurvey.find(scout).isPresent())
                throw new IllegalStateException("sounding through slab");
            for (int d = 0; d < 3; d++) world.setBlockAndUpdate(near.below(d), Blocks.AIR.defaultBlockState());
            world.setBlockAndUpdate(floor, oldFloor);
            for (int depth = 0; depth < 4; depth++)
                world.setBlockAndUpdate(surface.below(depth), Blocks.AIR.defaultBlockState());
            scout.setItemInHand(MAIN_HAND, player.getMainHandItem().copy());
            scout.getMainHandItem().getItem().use(world, scout, MAIN_HAND);
            var effect = BuiltInRegistries.MOB_EFFECT.getOrThrow(ResourceKey.create(Registries.MOB_EFFECT, Identifier.parse("cofire:tide_survey")));
            if (!scout.getMainHandItem().isEmpty() || !scout.hasEffect(effect) || scout.getEffect(effect).getDuration() != 160)
                throw new IllegalStateException("survey effect");
            System.out.println("SCRIPT_ENV survey");
            player.setItemInHand(OFF_HAND, ItemStack.EMPTY);
        }
        var rainSheets = new ArrayList<ItemStack>();
        for (String drains : List.of("4747", "4769", "6947")) {
            player.setItemInHand(MAIN_HAND, blankSheet.copy());
            player.setItemInHand(OFF_HAND, brush.copy());
            inkPool.set(inkQi, 10);
            click.accept(Blocks.CARTOGRAPHY_TABLE, 2);
            for (int branch = 0; branch < 2; branch++) {
                click.accept(Blocks.CARTOGRAPHY_TABLE, 5);
                click.accept(Blocks.CARTOGRAPHY_TABLE, drains.charAt(branch * 2) - '0');
                int corner = drains.charAt(branch * 2 + 1) - '0';
                click.accept(Blocks.CARTOGRAPHY_TABLE, corner);
                var outlet = new BlockHitResult(Vec3.atLowerCornerOf(pos).add(corner == 7 ? .16 : .84, 1, .96), Direction.UP, pos, false);
                player.getMainHandItem().getItem().onItemUseFirst(player.getMainHandItem(), new UseOnContext(player, MAIN_HAND, outlet));
                sealSplit.run();
                if (branch == 0 && (inkPool.get(inkQi) != 10 || player.getMainHandItem().has(MxtDataComponents.TALISMAN)))
                    throw new IllegalStateException("single drain");
            }
            var mark = player.getMainHandItem().get(MxtDataComponents.TALISMAN);
            if (drains.equals("4747")) {
                if (mark != null || inkPool.get(inkQi) != 10) throw new IllegalStateException("shared drain");
            } else {
                if (mark == null || !mark.talisman().orElseThrow().is(Identifier.parse("cofire:drizzle")) || inkPool.get(inkQi) != 2)
                    throw new IllegalStateException("drizzle route " + Workshop.inspect(player.getMainHandItem()));
                System.out.println("SCRIPT_FINISH 3 drizzle");
                rainSheets.add(player.getMainHandItem());
            }
        }
        player.setItemInHand(OFF_HAND, ItemStack.EMPTY);
        for (String route : List.of("5632147896", "5698741236", "5874123698", "5896321478", "5412369874", "5478963214", "5236987412", "5214789632")) {
            inkPool.set(inkQi, 10);
            player.setItemInHand(MAIN_HAND, blankSheet.copy());
            for (char c : route.toCharArray()) click.accept(Blocks.CARTOGRAPHY_TABLE, c - '0');
            int port = route.charAt(1) - '1';
            var tip = Vec3.atLowerCornerOf(pos).add(.5 + .45 * (port % 3 - 1), 1, .5 + .45 * (port / 3 - 1));
            var outside = new BlockHitResult(tip, Direction.UP, pos, false);
            player.getMainHandItem().getItem().onItemUseFirst(player.getMainHandItem(), new UseOnContext(player, MAIN_HAND, outside));
            player.setShiftKeyDown(true);
            click.accept(Blocks.CARTOGRAPHY_TABLE, 5);
            player.setShiftKeyDown(false);
            var sealed = player.getMainHandItem().get(MxtDataComponents.TALISMAN);
            if (sealed == null || !sealed.talisman().orElseThrow().is(Identifier.parse("cofire:preserve")) || inkPool.get(inkQi) != 5)
                throw new IllegalStateException("bad vent " + route);
            System.out.println("SCRIPT_FINISH 3 preserve");
            FieldSignsTests.fieldUse(helper.getLevel(), pos.above(26), 3, "preserve", player.getMainHandItem().copy());
        }
        inkPool.set(inkQi, beforeLoops);
        player.setItemInHand(MAIN_HAND, blankSheet.copy());
        for (char c : "56321478965".toCharArray()) click.accept(Blocks.CARTOGRAPHY_TABLE, c - '0');
        player.setShiftKeyDown(true);
        click.accept(Blocks.CARTOGRAPHY_TABLE, 5);
        player.setShiftKeyDown(false);
        if (player.getMainHandItem().has(MxtDataComponents.TALISMAN) || inkPool.get(inkQi) != beforeLoops)
            throw new IllegalStateException("inward vent");
        player.setItemInHand(MAIN_HAND, blankSheet.copy());
        for (int n : new int[]{5, 2, 1, 4, 7, 8, 9, 6, 3, 2}) click.accept(Blocks.CARTOGRAPHY_TABLE, n);
        player.setShiftKeyDown(true);
        click.accept(Blocks.CARTOGRAPHY_TABLE, 5);
        if (player.getMainHandItem().has(MxtDataComponents.TALISMAN)) throw new IllegalStateException("closed circuit");
        player.setShiftKeyDown(false);
        var edge = new BlockHitResult(Vec3.atLowerCornerOf(pos).add(.5, 1, .05), Direction.UP, pos, false);
        player.getMainHandItem().getItem().onItemUseFirst(player.getMainHandItem(), new UseOnContext(player, MAIN_HAND, edge));
        player.setShiftKeyDown(true);
        click.accept(Blocks.CARTOGRAPHY_TABLE, 5);
        player.setShiftKeyDown(false);
        var keep = player.getMainHandItem().get(MxtDataComponents.TALISMAN).talisman().orElseThrow();
        var sprig = item("sprig").getDefaultInstance();
        player.setItemInHand(MAIN_HAND, sprig);
        click.accept(Blocks.WATER_CAULDRON, 5);
        helper.getLevel().setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
        var chest = (ChestBlockEntity) helper.getLevel().getBlockEntity(pos);
        player.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
        chest.setItem(0, sprig);
        player.setPos(pos.getX() + .5, pos.getY() - 1, pos.getZ() + 1.5);
        player.setYRot(180);
        player.setYHeadRot(180);
        player.setXRot(0);
        var context = FormulaContext.of(player);
        var use = new TalismanUse(player, context, player.position(), keep);
        var type = keep.value().type();
        var plan = type.plan(use);
        if (!plan.runnable())
            throw new IllegalStateException("fresh batch refused " + player.pick(player.blockInteractionRange(), 1, false).getLocation() + " expected " + pos + " maybuild " + player.mayBuild() + " interact " + player.level().mayInteract(player, pos) + " open " + chest.canOpen(player) + " sprig " + sprig.getComponents() + " eye " + player.getEyePosition());
        type.apply(use, plan);
        if (type.plan(use).runnable()) throw new IllegalStateException("stacked preservation");
        var aura = registries.lookupOrThrow(MxtResourceKeys.AURA).getOrThrow(ResourceKey.create(MxtResourceKeys.AURA, Identifier.parse("cofire:hearth")));
        var spirit = player.getData(MxtAttachments.CULTIVATION);
        WhisperTests.run(helper.getLevel(), pos.above(12));
        MealTests.run(helper.getLevel(), pos.above(12));
        class Observer extends FakePlayer {
            String result = "";

            Observer() {
                super(helper.getLevel(), new GameProfile(UUID.randomUUID(), "ObserverQi"));
            }

            @Override
            public void sendSystemMessage(Component msg) {
                this.result = msg.getString();
            }
        }
        var observer = new Observer();
        observer.setPos(player.position());
        observer.setOnGround(true);
        if (Introspection.begin(observer)) throw new IllegalStateException("mortal introspection");
        var observed = observer.getData(MxtAttachments.CULTIVATION);
        var walletQi = observer.getData(SaturnAttachments.RESOURCE_HOLDER);
        walletQi.set(aura.value().resource(), 11);
        observer.getData(MxtAttachments.PILL_TOXICITY).set(3);
        Runnable focusTick = () -> NeoForge.EVENT_BUS.post(
                new PlayerTickEvent.Post(observer));
        var rankQi = aura.value().firstRealm().orElseThrow();
        var session = TestSession.scribe(helper.getLevel(), pos);
        try {
            var meditant = session.player();
            meditant.getData(MxtAttachments.CULTIVATION).setRealmStage(rankQi);
            meditant.setShiftKeyDown(true);
            if (!Introspection.begin(meditant)) throw new IllegalStateException("focus before logout");
            Introspection.onPlayerLoggedOut(new PlayerEvent.PlayerLoggedOutEvent(meditant));
            if (Introspection.remaining(meditant) != 0 || !Introspection.begin(meditant))
                throw new IllegalStateException("focus after logout");
            if (!meditant.hurtServer(helper.getLevel(), helper.getLevel().damageSources().magic(), 1)
                    || Introspection.remaining(meditant) != 0 || Introspection.begin(meditant))
                throw new IllegalStateException("damage must interrupt focus and prevent immediate restart");
        } finally {
            session.channel().finishAndReleaseAll();
        }
        for (int n = 0; n < 4; n++) {
            observed.setRealmStage(rankQi);
            if (n == 0 && Introspection.begin(observer)) throw new IllegalStateException("standing novice");
            if (n == 3) {
                var dose = MxtItems.PILL.get().getDefaultInstance();
                var pills = observer.registryAccess().lookupOrThrow(MxtResourceKeys.PILL);
                dose.set(MxtDataComponents.PILL, PillComponent.ofPill(
                        pills.get(Identifier.parse("cofire:foundation")).orElseThrow()));
                observer.setItemInHand(OFF_HAND, dose);
            }
            observer.setShiftKeyDown(n == 0);
            if (!Introspection.begin(observer) || Introspection.begin(observer))
                throw new IllegalStateException("start focus " + n);
            if (Introspection.remaining(observer) != (n == 0 ? 60 : 20))
                throw new IllegalStateException("focus duration");
            observer.setPos(observer.position().add(.08, 0, 0));
            focusTick.run();
            if (n < 3) {
                if (Introspection.remaining(observer) != 0 || !Introspection.begin(observer))
                    throw new IllegalStateException("focus movement " + n);
            } else if (Introspection.remaining(observer) != 19) throw new IllegalStateException("slow walk");
            observer.result = "";
            for (int step = Introspection.remaining(observer); step > 1; step--) focusTick.run();
            if (!observer.result.isEmpty()) throw new IllegalStateException("early report");
            focusTick.run();
            if (!observer.result.contains("11.0 / " + new int[]{56, 84, 120, 164}[n] + ".0") || !observer.result.contains("Pill toxicity 3.0") || observer.result.contains("Unknown")
                    || walletQi.get(aura.value().resource()) != 11)
                throw new IllegalStateException("focus report " + n + " " + observer.result);
            if (n == 3 && !observer.result.contains("9.0 (limit 16.0)"))
                throw new IllegalStateException("held pill forecast " + observer.result);
            rankQi = rankQi.value().nextRealm().orElseThrow();
        }
        {
            observer.setItemInHand(OFF_HAND, ItemStack.EMPTY);
            var guard = EntityType.BEE.create(helper.getLevel(), EntitySpawnReason.COMMAND);
            guard.setPos(observer.position().add(5, 0, 0));
            var reserve = aura.value().resource();
            IntConsumer waitFocus = count -> {
                for (int step = 0; step < count; step++) focusTick.run();
            };
            if (!Concealment.canSense(guard, observer)) throw new IllegalStateException("normal scent");
            var originalStage = observed.realmStage(aura);
            for (boolean quiet : new boolean[]{false, true}) {
                observed.setRealmStage(quiet ? rankQi.value().nextRealm().orElseThrow() : rankQi);
                walletQi.set(reserve, 100);
                Concealment.toggle(observer);
                waitFocus.accept(60);
                if (!Concealment.active(observer)) throw new IllegalStateException("quiet hands setup");
                var drop = new ItemEntity(helper.getLevel(), observer.getX(), observer.getY(), observer.getZ(),
                        item("herb_stitch").getDefaultInstance());
                drop.setNoPickUpDelay();
                drop.playerTouch(observer);
                if (!drop.isRemoved() || Concealment.active(observer) != quiet)
                    throw new IllegalStateException("herb pickup " + quiet);
                if (!quiet) {
                    Concealment.toggle(observer);
                    waitFocus.accept(60);
                }
                observer.setItemInHand(MAIN_HAND, Items.WRITTEN_BOOK.getDefaultInstance());
                NeoForge.EVENT_BUS.post(
                        new PlayerInteractEvent.RightClickItem(observer, MAIN_HAND));
                focusTick.run();
                if (Concealment.active(observer) != quiet) throw new IllegalStateException("reading " + quiet);
                observer.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
                Concealment.breakFocus(observer);
            }
            observed.setRealmStage(originalStage);
            walletQi.set(reserve, 100);
            Concealment.toggle(observer);
            waitFocus.accept(30);
            observer.setPos(observer.position().add(.1, 0, 0));
            waitFocus.accept(30);
            if (Concealment.active(observer) || walletQi.get(reserve) != 100)
                throw new IllegalStateException("moved during start");
            Concealment.toggle(observer);
            waitFocus.accept(59);
            walletQi.set(reserve, 19);
            focusTick.run();
            if (Concealment.active(observer) || walletQi.get(reserve) != 19)
                throw new IllegalStateException("lost reserve");
            walletQi.set(reserve, 100);
            Concealment.toggle(observer);
            waitFocus.accept(59);
            if (Concealment.active(observer) || walletQi.get(reserve) != 100)
                throw new IllegalStateException("early payment");
            focusTick.run();
            if (!Concealment.active(observer) || walletQi.get(reserve) != 84 || Concealment.canSense(guard, observer))
                throw new IllegalStateException("concealment activation");
            var quote = OngoingConsumption.query(observer);
            if (quote.rates().stream().filter(r -> r.source().toString().equals("cofire:concealment"))
                    .mapToDouble(OngoingConsumption.Rate::perSecond).sum() != 4 || walletQi.get(reserve) != 84)
                throw new IllegalStateException("concealment quote");
            var art = observer.registryAccess().lookupOrThrow(MxtResourceKeys.TECHNIQUE)
                    .listElements().findFirst().orElseThrow();
            Supplier<TechniqueActivationEvent> attempt = () -> new TechniqueActivationEvent(observer, List.of(art), Optional.empty(),
                    FormulaContext.of(observer));
            if (!NeoForge.EVENT_BUS.post(attempt.get()).isCanceled())
                throw new IllegalStateException("concealment technique conflict");
            guard.setPos(observer.position().add(4, 0, 0));
            if (!Concealment.canSense(guard, observer)) throw new IllegalStateException("close scent");
            waitFocus.accept(399);
            if (!Concealment.active(observer) || walletQi.get(reserve) != 8)
                throw new IllegalStateException("maintenance");
            observer.setShiftKeyDown(true);
            if (!NeoForge.EVENT_BUS.post(attempt.get()).isCanceled())
                throw new IllegalStateException("expired concealment confirmation");
            observer.setShiftKeyDown(false);
            focusTick.run();
            if (Concealment.active(observer) || walletQi.get(reserve) != 4)
                throw new IllegalStateException("end payment");
            walletQi.set(reserve, 20);
            Concealment.toggle(observer);
            waitFocus.accept(80);
            if (Concealment.active(observer) || walletQi.get(reserve) != 0)
                throw new IllegalStateException("exhausted");
            walletQi.set(reserve, 100);
            Concealment.toggle(observer);
            waitFocus.accept(60);
            var bus = NeoForge.EVENT_BUS;
            if (!bus.post(attempt.get()).isCanceled() || !Concealment.active(observer))
                throw new IllegalStateException("unconfirmed switch");
            focusTick.run();
            observer.setShiftKeyDown(true);
            if (bus.post(attempt.get()).isCanceled() || Concealment.active(observer) || walletQi.get(reserve) != 84)
                throw new IllegalStateException("confirmed switch");
            observer.setShiftKeyDown(false);
            walletQi.set(reserve, 100);
            Concealment.toggle(observer);
            waitFocus.accept(60);
            observer.setItemInHand(OFF_HAND, Items.TORCH.getDefaultInstance());
            focusTick.run();
            if (Concealment.active(observer) || walletQi.get(reserve) != 84)
                throw new IllegalStateException("lit torch");
            observer.setItemInHand(OFF_HAND, ItemStack.EMPTY);
            Concealment.toggle(observer);
            waitFocus.accept(60);
            if (!Concealment.active(observer)) throw new IllegalStateException("focus failed before attack");
            NeoForge.EVENT_BUS.post(
                    new AttackEntityEvent(observer, guard));
            if (Concealment.active(observer) || walletQi.get(reserve) != 68)
                throw new IllegalStateException("attack did not break");
            Concealment.toggle(observer);
            waitFocus.accept(60);
            if (Concealment.active(observer) || walletQi.get(reserve) != 68)
                throw new IllegalStateException("combat restart");
            guard.discard();
        }

        CultivationService.addProgressForChain(player, aura, 10, context);
        var book = item("manual");
        player.setItemInHand(MAIN_HAND, book.getDefaultInstance());
        player.setShiftKeyDown(true);
        book.use(helper.getLevel(), player, MAIN_HAND);
        var meditation = Objects.requireNonNull(helper.getLevel().getServer().getAdvancements().get(Identifier.parse("cofire:guide/meditate")));
        var novice = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(),
                new GameProfile(UUID.randomUUID(), "Novice"), ClientInformation.createDefault());
        novice.connection = player.connection; // Test-only packet sink without a login or Curios handshake.
        novice.getAdvancements().reload(helper.getLevel().getServer().getAdvancements());
        novice.setItemInHand(MAIN_HAND, book.getDefaultInstance());
        var firstBreath = novice.getAdvancements().getOrStartProgress(meditation);
        novice.setShiftKeyDown(true);
        book.use(helper.getLevel(), novice, MAIN_HAND);
        if (firstBreath.isDone()) throw new IllegalStateException("failed breakthrough counted as meditation");
        novice.setShiftKeyDown(false);
        book.use(helper.getLevel(), novice, MAIN_HAND);
        if (!novice.getData(MxtAttachments.CULTIVATION).cultivating())
            throw new IllegalStateException("cultivation not started");
        if (!firstBreath.isDone()) throw new IllegalStateException("missing meditation advancement");
        book.use(helper.getLevel(), novice, MAIN_HAND);
        try {
            collectHundred(novice, player, pos.above(6));
        } finally {
            novice.getAdvancements().stopListening();
        }
        player.setShiftKeyDown(true);
        if (spirit.realmStage(aura) != null || spirit.cultivationProgress(aura) != 10)
            throw new IllegalStateException("missing shard");
        player.setItemInHand(OFF_HAND, new ItemStack(Items.AMETHYST_SHARD, 2));
        book.use(helper.getLevel(), player, MAIN_HAND);
        book.use(helper.getLevel(), player, MAIN_HAND);
        player.setShiftKeyDown(false);
        if (spirit.realmStage(aura) == null || spirit.cultivationProgress(aura) != 0 || player.getOffhandItem().getCount() != 1)
            throw new IllegalStateException("first realm");
        var body = MxtItems.PHYSIQUE.get();
        for (String key : new String[]{"breath", "pulse"}) {
            var stone = body.getDefaultInstance();
            stone.set(MxtDataComponents.PHYSIQUE, registries.lookupOrThrow(MxtResourceKeys.PHYSIQUE).getOrThrow(ResourceKey.create(MxtResourceKeys.PHYSIQUE, Identifier.parse("cofire:" + key))));
            player.setItemInHand(MAIN_HAND, stone);
            body.use(helper.getLevel(), player, MAIN_HAND);
            if (stone.isEmpty() != key.equals("breath")) throw new IllegalStateException("physique " + key);
        }
        var root = MxtItems.SPIRIT_ROOT.get();
        for (String key : new String[]{"tide", "twig"}) {
            var stone = root.getDefaultInstance();
            stone.set(MxtDataComponents.SPIRIT_ROOT, registries.lookupOrThrow(MxtResourceKeys.SPIRIT_ROOT).getOrThrow(ResourceKey.create(MxtResourceKeys.SPIRIT_ROOT, Identifier.parse("cofire:" + key))));
            player.setItemInHand(MAIN_HAND, stone);
            root.use(helper.getLevel(), player, MAIN_HAND);
            if (stone.isEmpty() != key.equals("tide")) throw new IllegalStateException("root " + key);
        }
        player.setItemInHand(MAIN_HAND, book.getDefaultInstance());
        var prices = new int[]{20, 35, 45, 55, 60, 65, 80, 90};
        var offerings = List.of(item("ringing_iron"),
                Items.GOLD_BLOCK, Items.ENDER_PEARL, Items.BLAZE_ROD, Items.GHAST_TEAR, Items.ECHO_SHARD, Items.DRAGON_BREATH, Items.NETHER_STAR);
        var pool = player.getData(SaturnAttachments.RESOURCE_HOLDER);
        player.setShiftKeyDown(true);
        for (int i = 0; i < prices.length; i++) {
            var target = spirit.realmStage(aura).value().nextRealm().orElseThrow();
            CultivationService.addProgressForChain(player, aura, 10000, context);
            player.setItemInHand(OFF_HAND, offerings.get(i).getDefaultInstance());
            pool.set(aura.value().resource(), prices[i] - 1);
            book.use(helper.getLevel(), player, MAIN_HAND);
            if (player.getOffhandItem().isEmpty() || spirit.realmStage(aura).equals(target))
                throw new IllegalStateException("underfunded " + i);
            var ward = i == 7 ? StudyTests.relief(player) : null;
            pool.set(aura.value().resource(), prices[i]);
            book.use(helper.getLevel(), player, MAIN_HAND);
            var stormData = player.getData(MxtAttachments.TRIBULATION);
            if (i == 2 || i == 7) {
                var lightning = stormData.tribulation().orElseThrow();
                if (i == 7 && (player.getOffhandItem().isEmpty() || spirit.realmStage(aura).equals(target)))
                    throw new IllegalStateException("charged before trial");
                for (int tick = 1; tick <= 800 && stormData.tribulation().isPresent(); tick++) {
                    player.setHealth(player.getMaxHealth());
                    TribulationService.tick(player, stormData, lightning,
                            helper.getLevel().getGameTime() + tick, context);
                }
                if (stormData.tribulation().isPresent()) throw new IllegalStateException("unfinished storm " + i);
                if (i == 7) {
                    StudyTests.removeRelief(helper.getLevel(), ward);
                    book.use(helper.getLevel(), player, MAIN_HAND);
                }
            }
            if (!player.getOffhandItem().isEmpty() || !spirit.realmStage(aura).equals(target) || pool.get(aura.value().resource()) != 0)
                throw new IllegalStateException("failed cost " + i);
        }
        player.setShiftKeyDown(false);
        room(helper.getLevel(), pos, Direction.EAST);
        {
            var world = helper.getLevel();
            var wheat = item("herb_rift");
            var bed = pos.above(9);
            var plant = ((BlockItem) wheat).getBlock().defaultBlockState();
            world.setBlockAndUpdate(bed.below(), Blocks.GRASS_BLOCK.defaultBlockState());
            world.setBlockAndUpdate(bed, plant);
            SpiritHerbGrowthService.placed(world, bed, plant);
            if (SpiritHerbGrowthService.ageAt(world, bed, plant).orElseThrow() != 0)
                throw new IllegalStateException("planted wheat not juvenile");
            ItemEntity young = new ItemEntity(world, 0, 0, 0, wheat.getDefaultInstance());
            SpiritHerbGrowthService.harvested(world, bed, plant, List.of(young));
            if (young.getItem().getOrDefault(MxtDataComponents.HERB_AGE, -1) != 0)
                throw new IllegalStateException("early wheat harvest");
            world.setBlockAndUpdate(bed, Blocks.AIR.defaultBlockState());
            world.setBlockAndUpdate(bed.below(), Blocks.AIR.defaultBlockState());
            var foil = item("ink_foil");
            inkPool.set(inkQi, 16);
            for (ItemStack sheet : List.of(blankSheet.copy(), foil.getDefaultInstance())) {
                player.setItemInHand(MAIN_HAND, sheet);
                player.setItemInHand(OFF_HAND, ItemStack.EMPTY);
                for (char n : "8541258".toCharArray()) click.accept(Blocks.CARTOGRAPHY_TABLE, n - '0');
                if (!Workshop.inspect(sheet).strokes().equals("854125")) throw new IllegalStateException("binder gate");
                player.setItemInHand(OFF_HAND, young.getItem().copy());
                click.accept(Blocks.CARTOGRAPHY_TABLE, 8);
                if (player.getOffhandItem().isEmpty() || !Workshop.inspect(sheet).strokes().equals("854125"))
                    throw new IllegalStateException("immature wheat committed");
                player.getOffhandItem().set(MxtDataComponents.HERB_AGE, 1);
                click.accept(Blocks.CARTOGRAPHY_TABLE, 8);
                if (sheet.is(foil) == !player.getOffhandItem().isEmpty()) throw new IllegalStateException("foil gate");
            }
            sealSplit.run();
            if (Workshop.trial(player.getMainHandItem()).isPresent()) throw new IllegalStateException("missing sample");
            player.setItemInHand(OFF_HAND, Items.OAK_PRESSURE_PLATE.getDefaultInstance());
            sealSplit.run();
            if (!player.getOffhandItem().is(Items.OAK_PRESSURE_PLATE) || inkPool.get(inkQi) != 6 ||
                    !player.getMainHandItem().has(MxtDataComponents.TALISMAN) || BankTrace.current(player).isPresent())
                throw new IllegalStateException("trial wrote bank or seal failed");
            // NeoForge FakePlayer refuses startRiding. Supply the vehicle observed by the tick listener.
            var walker = new FakePlayer(world, new GameProfile(UUID.randomUUID(), "Walker")) {
                Entity boat;

                @Override
                public Entity getVehicle() {
                    return this.boat;
                }
            };
            BlockPos bank = pos.above(12);
            world.setBlockAndUpdate(bank, Blocks.STONE.defaultBlockState());
            walker.setPos(bank.getCenter().add(0, .5, 0));
            walker.setOnGround(true);
            walker.setItemInHand(MAIN_HAND, player.getMainHandItem().copy());
            Runnable trace = () -> walker.getMainHandItem().getItem().use(world, walker, MAIN_HAND);
            trace.run();
            if (walker.getMainHandItem().isEmpty()) throw new IllegalStateException("inland use");
            for (int tick = 0; tick < 100; tick++) walker.getCooldowns().tick();
            world.setBlockAndUpdate(bank.east(), Blocks.WATER.defaultBlockState());
            trace.run();
            if (!walker.getMainHandItem().isEmpty() || !BankTrace.current(walker).orElseThrow().foot().equals(bank))
                throw new IllegalStateException("no bank");
            Runnable voyage = () -> NeoForge.EVENT_BUS.post(new EntityTickEvent.Post(walker));
            Boat vessel = EntityType.OAK_BOAT.create(world, EntitySpawnReason.COMMAND);
            vessel.setPos(bank.east().getCenter());
            walker.boat = vessel;
            voyage.run();
            if (!BankTrace.current(walker).orElseThrow().boarded()) throw new IllegalStateException("boarding missed");
            walker.boat = null;
            voyage.run();
            if (BankTrace.current(walker).isPresent()) throw new IllegalStateException("second voyage");
            walker.setPos(bank.getCenter().add(0, .5, 0));
            walker.setOnGround(true);
            for (int tick = 0; tick < 100; tick++) walker.getCooldowns().tick();
            walker.setItemInHand(MAIN_HAND, player.getMainHandItem().copy());
            trace.run();
            if (BankTrace.current(walker).isEmpty()) throw new IllegalStateException("second mark");
            world.setBlockAndUpdate(bank.east(), Blocks.AIR.defaultBlockState());
            NeoForge.EVENT_BUS.post(new EntityTickEvent.Post(walker));
            if (BankTrace.current(walker).isPresent()) throw new IllegalStateException("missing water retained");
            world.setBlockAndUpdate(bank, Blocks.AIR.defaultBlockState());
        }
        Item fulgurite = item("ore_bolt");
        for (String arms : List.of("4163", "6341")) {
            player.setItemInHand(MAIN_HAND, blankSheet.copy());
            player.setItemInHand(OFF_HAND, brush.copy());
            click.accept(Blocks.CARTOGRAPHY_TABLE, 8);
            click.accept(Blocks.CARTOGRAPHY_TABLE, 5);
            if (!Workshop.inspect(player.getMainHandItem()).strokes().equals("8"))
                throw new IllegalStateException("bare paper admitted ash stroke");
            player.setItemInHand(MAIN_HAND, blankSheet.copy());
            player.setItemInHand(OFF_HAND, new ItemStack(fulgurite, 2));
            click.accept(Blocks.GRINDSTONE, 4);
            if (Workshop.bevel(player.getOffhandItem()) != 0) throw new IllegalStateException("stacked bevel");
            player.setItemInHand(OFF_HAND, fulgurite.getDefaultInstance());
            click.accept(Blocks.GRINDSTONE, 4);
            click.accept(Blocks.GRINDSTONE, 4);
            if (Workshop.bevel(player.getOffhandItem()) != 1) throw new IllegalStateException("same-side grind");
            player.setShiftKeyDown(true);
            click.accept(Blocks.CARTOGRAPHY_TABLE, 4);
            if (player.getOffhandItem().isEmpty() || Workshop.pressedEdge(player.getMainHandItem()).isPresent())
                throw new IllegalStateException("sharp edge pressed");
            player.setItemInHand(OFF_HAND, ItemStack.CODEC.parse(ops, ItemStack.CODEC.encodeStart(ops, player.getOffhandItem()).getOrThrow()).getOrThrow());
            click.accept(Blocks.GRINDSTONE, 6);
            if (Workshop.bevel(player.getOffhandItem()) != 3) throw new IllegalStateException("missing bevel");
            click.accept(Blocks.CARTOGRAPHY_TABLE, arms.charAt(0) - '0');
            if (!player.getOffhandItem().isEmpty()) throw new IllegalStateException("glass not committed");
            ItemStack pressed = player.getMainHandItem();
            UUID edgeBatch = Workshop.inspect(pressed).batch().orElseThrow();
            player.setItemInHand(MAIN_HAND, ItemStack.CODEC.parse(ops, ItemStack.CODEC.encodeStart(ops, pressed).getOrThrow()).getOrThrow());
            player.setItemInHand(OFF_HAND, fulgurite.getDefaultInstance());
            click.accept(Blocks.CARTOGRAPHY_TABLE, 4);
            if (player.getOffhandItem().isEmpty() || !Workshop.pressedEdge(player.getMainHandItem()).orElseThrow().equals(Identifier.parse("cofire:ore_bolt"))
                    || !Workshop.inspect(player.getMainHandItem()).batch().orElseThrow().equals(edgeBatch))
                throw new IllegalStateException("replayed press");
            player.setShiftKeyDown(false);
            player.setItemInHand(OFF_HAND, brush.copy());
            inkPool.set(inkQi, 16);
            click.accept(Blocks.CARTOGRAPHY_TABLE, 8);
            for (int branch = 0; branch < 2; branch++) {
                click.accept(Blocks.CARTOGRAPHY_TABLE, 5);
                click.accept(Blocks.CARTOGRAPHY_TABLE, arms.charAt(branch * 2) - '0');
                int corner = arms.charAt(branch * 2 + 1) - '0';
                click.accept(Blocks.CARTOGRAPHY_TABLE, corner);
                BlockHitResult tip = new BlockHitResult(Vec3.atLowerCornerOf(pos).add(corner == 1 ? .16 : .84, 1, .04), Direction.UP, pos, false);
                ItemStack held = player.getMainHandItem();
                held.getItem().onItemUseFirst(held, new UseOnContext(player, MAIN_HAND, tip));
            }
            inkPool.set(inkQi, 12);
            sealSplit.run();
            if (inkPool.get(inkQi) != 12 || player.getMainHandItem().has(MxtDataComponents.TALISMAN))
                throw new IllegalStateException("ash insufficient qi");
            FakePlayer untrained = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "Untrained"));
            ResourceHolderAttachment untrainedPool = untrained.getData(SaturnAttachments.RESOURCE_HOLDER);
            untrainedPool.set(inkQi, 16);
            untrained.setItemInHand(MAIN_HAND, player.getMainHandItem().copy());
            untrained.setItemInHand(OFF_HAND, new ItemStack(fulgurite, 2));
            seal(untrained, pos.east());
            if (untrainedPool.get(inkQi) != 16 || untrained.getOffhandItem().getCount() != 2 || !ItemStack.matches(untrained.getMainHandItem(), player.getMainHandItem()))
                throw new IllegalStateException("ash gate failed");
            inkPool.set(inkQi, 16);
            player.setItemInHand(OFF_HAND, fulgurite.getDefaultInstance());
            sealSplit.run();
            if (inkPool.get(inkQi) != 3 || player.getOffhandItem().getCount() != 1 ||
                    !player.getMainHandItem().get(MxtDataComponents.TALISMAN).talisman().orElseThrow().is(Identifier.parse("cofire:ash_wall")))
                throw new IllegalStateException("ash seal " + Workshop.inspect(player.getMainHandItem()));
            System.out.println("SCRIPT_FINISH 3 ash_wall");
            ServerLevel world = helper.getLevel();
            FakePlayer guard = FakePlayerFactory.get(world, new GameProfile(UUID.randomUUID(), "Guardian"));
            guard.setPos(pos.above(16).getCenter());
            guard.setYRot(0);
            guard.setItemInHand(MAIN_HAND, player.getMainHandItem().copy());
            guard.getMainHandItem().getItem().use(world, guard, MAIN_HAND);
            Holder.Reference<MobEffect> wall = BuiltInRegistries.MOB_EFFECT.getOrThrow(ResourceKey.create(Registries.MOB_EFFECT, Identifier.parse("cofire:ash_wall")));
            if (!guard.getMainHandItem().isEmpty() || guard.getEffect(wall).getDuration() != 100)
                throw new IllegalStateException("wall duration");
            System.out.println("SCRIPT_ENV ash_wall");
            DoubleFunction<SmallFireball> shoot = offset -> {
                SmallFireball fire = new SmallFireball(EntityType.SMALL_FIREBALL, world);
                fire.setPos(guard.position().add(offset, 1, 2));
                fire.setDeltaMovement(0, 0, -1);
                world.addFreshEntity(fire);
                return fire;
            };
            Runnable defend = () -> NeoForge.EVENT_BUS.post(new EntityTickEvent.Pre(guard));
            SmallFireball side = shoot.apply(1.75);
            LargeFireball large = new LargeFireball(EntityType.FIREBALL, world);
            large.setPos(guard.position().add(0, 1, 2));
            large.setDeltaMovement(0, 0, -1);
            world.addFreshEntity(large);
            defend.run();
            if (!side.isAlive() || !large.isAlive() || !guard.hasEffect(wall))
                throw new IllegalStateException("wrong wall target");
            SmallFireball front = shoot.apply(1.25);
            defend.run();
            SmallFireball second = shoot.apply(0);
            defend.run();
            if (front.isAlive() || !second.isAlive() || guard.hasEffect(wall))
                throw new IllegalStateException("wall quota");
            side.discard();
            large.discard();
            second.discard();
        }
        player.setItemInHand(OFF_HAND, ItemStack.EMPTY);
        ServerLevel level = helper.getLevel();
        BlockPos sandBed = pos.above(25);
        level.setBlockAndUpdate(sandBed.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(sandBed, Blocks.SAND.defaultBlockState());
        level.setBlockAndUpdate(sandBed.above(), Blocks.LIGHTNING_ROD.defaultBlockState());
        LightningBolt lightning = new LightningBolt(EntityType.LIGHTNING_BOLT, level);
        lightning.setPos(sandBed.above(2).getBottomCenter());
        level.addFreshEntity(lightning);
        helper.runAfterDelay(4, () -> {
            if (level.getBlockState(sandBed).getBlock().asItem() != fulgurite)
                throw new IllegalStateException("sand fusion " + level.getBlockState(sandBed.above()) + " tick=" + lightning.tickCount);
            for (int y = -1; y <= 2; y++) level.setBlockAndUpdate(sandBed.above(y), Blocks.AIR.defaultBlockState());
        });
        Holder.Reference<Talisman> featherDef = registries.lookupOrThrow(MxtResourceKeys.TALISMAN).getOrThrow(
                ResourceKey.create(MxtResourceKeys.TALISMAN, Identifier.parse("cofire:feather")));
        Holder.Reference<MobEffect> featherEffect = BuiltInRegistries.MOB_EFFECT.getOrThrow(ResourceKey.create(Registries.MOB_EFFECT, Identifier.parse("cofire:feather")));
        Holder<MobEffect> slow = MobEffects.SLOW_FALLING;
        Pig dry = helper.spawn(EntityType.PIG, new BlockPos(1, 10, 1));
        Pig wet = helper.spawn(EntityType.PIG, new BlockPos(3, 10, 3));
        for (Pig subject : List.of(dry, wet)) {
            subject.setNoAi(subject == wet);
            subject.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            TalismanUse cast = new TalismanUse(subject,
                    FormulaContext.of(subject), subject.position(), featherDef);
            TalismanType spell = featherDef.value().type();
            spell.apply(cast, spell.plan(cast));
            if (!subject.hasEffect(featherEffect) || subject.getEffect(featherEffect).getDuration() != 120 || subject.hasEffect(slow))
                throw new IllegalStateException("feather action");
        }
        BlockPos featherPool = wet.blockPosition();
        level.setBlockAndUpdate(featherPool.below(), Blocks.STONE.defaultBlockState());
        for (Direction side : Direction.Plane.HORIZONTAL)
            level.setBlockAndUpdate(featherPool.relative(side), Blocks.GLASS.defaultBlockState());
        helper.runAfterDelay(2, () -> {
            if (!wet.hasEffect(featherEffect) || !wet.hasEffect(slow))
                throw new IllegalStateException("dry coexistence");
            level.setBlockAndUpdate(featherPool, Blocks.WATER.defaultBlockState());
        });
        wet.addEffect(new MobEffectInstance(slow, 240));
        level.setBlockAndUpdate(dry.blockPosition().below(6), Blocks.STONE.defaultBlockState());
        double startY = dry.getY();
        dry.setDeltaMovement(0, -2, 0);
        dry.fallDistance = 9;
        helper.runAfterDelay(6, () -> {
            if (!wet.isInWater() || wet.hasEffect(featherEffect) || !wet.hasEffect(slow))
                throw new IllegalStateException("wet feather " + wet.isInWater() + " " + wet.getActiveEffects());
            double drop = startY - dry.getY();
            if (drop <= 0 || drop > 1.5 || dry.fallDistance > 1 || !dry.hasEffect(featherEffect))
                throw new IllegalStateException("feather descent " + drop + " " + dry.fallDistance + " " + dry.position() + " " + dry.getDeltaMovement() + " " + dry.getActiveEffects());
            wet.discard();
            level.removeBlock(featherPool, false);
            level.removeBlock(featherPool.below(), false);
        });
        helper.runAfterDelay(36, () -> {
            if (!dry.onGround() || !dry.hasEffect(featherEffect) || dry.getHealth() != dry.getMaxHealth())
                throw new IllegalStateException("protected landing");
        });
        BlockPos desk = pos.above(6);
        room(level, desk, Direction.NORTH);
        BlockPos shelf = desk.north();
        FakePlayer writer = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Writer"));
        writer.setPos(desk.getCenter().add(0, 1, 0));
        ResourceHolderAttachment wallet = writer.getData(SaturnAttachments.RESOURCE_HOLDER);
        wallet.set(inkQi, 20);
        Runnable write = () -> {
            writer.setItemInHand(MAIN_HAND, blankSheet.copy());
            for (char ch : "147852369S".toCharArray()) {
                int cell = ch == 'S' ? 4 : ch - '1';
                writer.setShiftKeyDown(ch == 'S');
                Vec3 tip = Vec3.atLowerCornerOf(desk).add((cell % 3 + .5) / 3, 1, (cell / 3 + .5) / 3);
                writer.getMainHandItem().getItem().onItemUseFirst(writer.getMainHandItem(), new UseOnContext(writer, MAIN_HAND, new BlockHitResult(tip, Direction.UP, desk, false)));
            }
            writer.setShiftKeyDown(false);
            seal(writer, shelf);
        };
        IntConsumer trace = cell -> {
            writer.setShiftKeyDown(cell < 0);
            int k = Math.abs(cell) - 1;
            Vec3 tip = Vec3.atLowerCornerOf(desk).add((k % 3 + .5) / 3, 1, (k / 3 + .5) / 3);
            ItemStack held = writer.getMainHandItem();
            held.getItem().onItemUseFirst(held, new UseOnContext(writer, MAIN_HAND, new BlockHitResult(tip, Direction.UP, desk, false)));
            writer.setShiftKeyDown(false);
        };
        writer.setItemInHand(MAIN_HAND, blankSheet.copy());
        for (char ch : "147852369".toCharArray()) trace.accept(ch - '0');
        seal(writer, shelf);
        if (writer.getMainHandItem().isEmpty() || wallet.get(inkQi) != 20)
            throw new IllegalStateException("unchecked seal");
        trace.accept(-5);
        trace.accept(-5);
        FlowTrial proof = Workshop.trial(writer.getMainHandItem()).orElseThrow();
        if (proof.attempts() != 1 || proof.design().isEmpty() || wallet.get(inkQi) != 20)
            throw new IllegalStateException("repeat trial");
        Tag trialTag = ItemStack.CODEC.encodeStart(ops, writer.getMainHandItem()).getOrThrow();
        writer.setItemInHand(MAIN_HAND, ItemStack.CODEC.parse(ops, trialTag).getOrThrow());
        trace.accept(-1);
        trace.accept(9);
        seal(writer, shelf);
        if (!Workshop.trial(writer.getMainHandItem()).orElseThrow().edited() || wallet.get(inkQi) != 20)
            throw new IllegalStateException("retraced proof reused");
        trace.accept(-5);
        if (Workshop.trial(writer.getMainHandItem()).orElseThrow().attempts() != 2)
            throw new IllegalStateException("second trial");
        seal(writer, shelf);
        writer.setItemInHand(MAIN_HAND, blankSheet.copy());
        trace.accept(1);
        trace.accept(-5);
        trace.accept(4);
        trace.accept(-5);
        if (!writer.getMainHandItem().is(item("waste_paper"))
                || writer.getMainHandItem().getCount() != 1 || wallet.get(inkQi) != 16)
            throw new IllegalStateException("failed trials");
        for (int n = 0; n < 2; n++) write.run();
        DryingRack.Rack holder = (DryingRack.Rack) level.getBlockEntity(shelf);
        if (!holder.remaining().equals(List.of(80, 80, 80)) || !writer.getMainHandItem().isEmpty())
            throw new IllegalStateException("three clips " + holder.remaining());
        write.run();
        if (wallet.get(inkQi) != 8 || !ItemStack.matches(blankSheet, writer.getMainHandItem()))
            throw new IllegalStateException("fourth clip charged");
        writer.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
        collect(writer, shelf);
        if (!writer.getMainHandItem().isEmpty()) throw new IllegalStateException("early claim");
        writer.setShiftKeyDown(true);
        collect(writer, shelf);
        writer.setShiftKeyDown(false);
        if (!writer.getMainHandItem().is(item("waste_paper")))
            throw new IllegalStateException("forced removal");
        writer.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
        helper.runAfterDelay(30, () -> {
            DryingRack.Rack rack = (DryingRack.Rack) level.getBlockEntity(shelf);
            if (rack.remaining().size() != 2 || rack.remaining().getFirst() >= 80 || rack.hasOutput())
                throw new IllegalStateException("dry timing " + rack.remaining());
            BlockEntity copy = BlockEntity.loadStatic(shelf, level.getBlockState(shelf), rack.saveWithFullMetadata(registries), registries);
            level.removeBlockEntity(shelf);
            level.setBlockEntity(Objects.requireNonNull(copy));
        });
        helper.runAfterDelay(90, () -> {
            DryingRack.Rack rack = (DryingRack.Rack) level.getBlockEntity(shelf);
            if (!rack.hasOutput() || !rack.remaining().equals(List.of(0)))
                throw new IllegalStateException("dry box " + rack.remaining());
            BlockEntity staleRack = BlockEntity.loadStatic(shelf, level.getBlockState(shelf),
                    rack.saveWithFullMetadata(registries), registries);
            student.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
            collect(student, shelf);
            if (!student.getMainHandItem().isEmpty()) throw new IllegalStateException("foreign sheet");
            for (int n = 0; n < 3; n++) {
                collect(writer, shelf);
                if (writer.getMainHandItem().has(MxtDataComponents.TALISMAN) != (n < 2))
                    throw new IllegalStateException("duplicate sheet " + n);
                writer.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
            }
            level.removeBlockEntity(shelf);
            level.setBlockEntity(Objects.requireNonNull(staleRack));
            collect(writer, shelf);
            DryingRack.Rack resumed = (DryingRack.Rack) level.getBlockEntity(shelf);
            if (!writer.getMainHandItem().isEmpty() || resumed.hasOutput() || !resumed.remaining().isEmpty())
                throw new IllegalStateException("stale drying rack claim");
            writer.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
            write.run();
        });
        helper.runAfterDelay(205, () -> {
            write.run();
            DryingRack.Rack mixed = (DryingRack.Rack) level.getBlockEntity(shelf);
            if (!mixed.hasOutput() || !mixed.remaining().equals(List.of(80)))
                throw new IllegalStateException("mixed rack");
            AABB dropArea = new AABB(shelf).inflate(.4);
            List<ItemEntity> existingDrops = level.getEntitiesOfClass(ItemEntity.class, dropArea);
            level.removeBlock(shelf, false);
            level.removeBlock(shelf, false);
            List<ItemEntity> released = level.getEntitiesOfClass(ItemEntity.class, dropArea, e -> !existingDrops.contains(e));
            Item waste = item("waste_paper");
            if (released.size() != 2 || released.stream().filter(e -> e.getItem().is(waste)).count() != 1 ||
                    released.stream().filter(e -> e.getItem().has(MxtDataComponents.TALISMAN)).count() != 1)
                throw new IllegalStateException("rack released " + released);
            helper.succeed();
        });
        BlockPos altar = pos.above(3);
        ItemStack plate = MxtItems.FORMATION_PLATE.get().getDefaultInstance();
        Holder.Reference<Formation> garden = registries.lookupOrThrow(MxtResourceKeys.FORMATION).getOrThrow(ResourceKey.create(MxtResourceKeys.FORMATION, Identifier.parse("cofire:garden")));
        plate.set(MxtDataComponents.FORMATION_PLATE, new FormationPlateComponent(List.of(Either.left(Identifier.parse("cofire:garden"))), Optional.of(garden)));
        player.setItemInHand(MAIN_HAND, plate);
        pool.set(aura.value().resource(), 30);
        UseOnContext center = new UseOnContext(player, MAIN_HAND, new BlockHitResult(altar.getCenter(), Direction.UP, altar, false));
        level.setBlockAndUpdate(altar, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
        plate.getItem().useOn(center);
        if (pool.get(aura.value().resource()) != 30) throw new IllegalStateException("broken array charged");
        for (Direction side : Direction.Plane.HORIZONTAL)
            level.setBlockAndUpdate(altar.relative(side, 2), Blocks.MOSS_BLOCK.defaultBlockState());
        plate.getItem().useOn(center);
        FormationWorldAttachment formations = level.getData(MxtAttachments.FORMATION_WORLD);
        if (formations.get(altar).isEmpty() || pool.get(aura.value().resource()) != 12)
            throw new IllegalStateException("array activation " + pool.get(aura.value().resource()));
        plate.getItem().useOn(center);
        if (formations.get(altar).isPresent()) throw new IllegalStateException("array removal");
        {
            FakePlayer tester = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "FileTest"));
            BlockPos rackPos = pos.north(3).above(3);
            tester.setPos(rackPos.south(2).getCenter());
            DataComponentType<Forge> stateKey = (DataComponentType<Forge>) component;
            stack.set(PREP_TICKS.get(), 660);
            stack.set(SHAPING_TICKS.get(), 1100);
            Block standBlock = BuiltInRegistries.BLOCK.getOptional(Identifier.parse("cofire:proof_stand")).orElseThrow();
            level.setBlockAndUpdate(rackPos, standBlock.defaultBlockState());
            Consumer<Direction> standHit = face -> tester.gameMode.useItemOn(tester, level, tester.getMainHandItem(), MAIN_HAND,
                    new BlockHitResult(rackPos.getCenter().add(face.getStepX() * .5, face.getStepY() * .5, face.getStepZ() * .5), face, rackPos, false));
            tester.setItemInHand(MAIN_HAND, stack.copy());
            tester.getMainHandItem().set(stateKey, new Forge(620, 5, 7, 0, 0, 12, 0, 0, true, false));
            standHit.accept(Direction.UP);
            if (tester.getMainHandItem().isEmpty()) throw new IllegalStateException("accepted hot trial");
            tester.getMainHandItem().set(stateKey, new Forge(20, 5, 7, 0, 0, 12, 0, 0, true, false));
            tester.getMainHandItem().set(SHAPING_TICKS.get(), 1099);
            standHit.accept(Direction.UP);
            if (tester.getMainHandItem().isEmpty()) throw new IllegalStateException("early proof");
            ForgeTime.tick(level, tester.getMainHandItem());
            standHit.accept(Direction.UP);
            ProofStand.Trial trialJob = (ProofStand.Trial) level.getBlockEntity(rackPos);
            UUID pendingBatch = trialJob.inspect().batch().orElseThrow();
            standHit.accept(Direction.SOUTH);
            if (!Workshop.inspect(tester.getMainHandItem()).batch().orElseThrow().equals(pendingBatch)
                    || ProofStand.repairs(tester.getMainHandItem()) != 0)
                throw new IllegalStateException("cancelled proof");
            standHit.accept(Direction.UP);
            level.setBlockAndUpdate(rackPos, Blocks.AIR.defaultBlockState());
            List<ItemEntity> dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(rackPos).inflate(1),
                    item -> Workshop.inspect(item.getItem()).batch().filter(pendingBatch::equals).isPresent());
            if (dropped.size() != 1 || dropped.getFirst().getItem().getCount() != 1)
                throw new IllegalStateException("broken stand lost or duplicated work");
            dropped.getFirst().discard();
            ItemStack cold = stack.copy();
            tester.setItemInHand(MAIN_HAND, cold);
            for (int round = 0; round < 3; round++) {
                ItemStack current = tester.getMainHandItem();
                current.set(stateKey, new Forge(20, 6 - round, 6, 0, 0, 10, 0, 0, true, false));
                proof(tester, rackPos, false);
                if (round < 2) {
                    if (ProofStand.repairs(tester.getMainHandItem()) != round + 1)
                        throw new IllegalStateException("repair allowance");
                    ItemStack snapshot = tester.getMainHandItem().copy();
                    level.setBlockAndUpdate(rackPos, BuiltInRegistries.BLOCK.getOptional(Identifier.parse("cofire:proof_stand")).orElseThrow().defaultBlockState());
                    tester.gameMode.useItemOn(tester, level, tester.getMainHandItem(), MAIN_HAND,
                            new BlockHitResult(rackPos.getCenter().add(0, .5, 0), Direction.UP, rackPos, false));
                    if (!ItemStack.matches(snapshot, tester.getMainHandItem()))
                        throw new IllegalStateException("unchanged recheck");
                    level.setBlockAndUpdate(rackPos, Blocks.AIR.defaultBlockState());
                }
            }
            if (!tester.getMainHandItem().is(item("scrap")))
                throw new IllegalStateException("repair exhaustion");
            tester.setItemInHand(MAIN_HAND, stack.copy());
            tester.getMainHandItem().set(stateKey, new Forge(20, 6, 6, 0, 0, 12, 1, 2, false, false));
            proof(tester, rackPos, false);
            tester.getMainHandItem().set(stateKey, new Forge(20, 6, 6, 0, 0, 8, 2, 2, false, false));
            proof(tester, rackPos, true);
            if (!tester.getMainHandItem().is(item("single_pan"))
                    || !tester.getMainHandItem().get(MxtDataComponents.QUALITY).is(Identifier.parse("cofire:high")))
                throw new IllegalStateException("repaired crossflow grade");
            tester.setItemInHand(MAIN_HAND, stack.copy());
            tester.getMainHandItem().set(stateKey, new Forge(20, 6, 6, 0, 0, 10, 0, 0, true, false));
            proof(tester, rackPos, false);
            tester.getMainHandItem().set(stateKey, new Forge(20, 5, 7, 0, 0, 10, 0, 0, true, false));
            proof(tester, rackPos, true);
            ItemStack repaired = tester.getMainHandItem();
            if (!repaired.is(item("smoke_sword"))
                    || !repaired.get(MxtDataComponents.QUALITY).is(Identifier.parse("cofire:high"))
                    || repaired.getMaxDamage() != repaired.getItem().getDefaultInstance().getMaxDamage())
                throw new IllegalStateException("repaired sword quality or durability");
        }
        for (int bathIndex = 0; bathIndex < 3; bathIndex++) {
            int index = bathIndex;
            BlockPos site = pos.south(5).above(12 + index * 3);
            FakePlayer smith = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Bath" + index));
            smith.setPos(site.south(2).getCenter());
            Block base = BuiltInRegistries.BLOCK.getOptional(Identifier.parse("cofire:forge_bench")).orElseThrow();
            level.setBlockAndUpdate(site, base.defaultBlockState());
            level.setBlockAndUpdate(site.west(), Blocks.FURNACE.defaultBlockState());
            level.setBlockAndUpdate(site.east().below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(site.east(), (index == 0 ? Blocks.WATER_CAULDRON : index == 1 ? Blocks.CAULDRON : Blocks.SAND).defaultBlockState());
            ForgeBench.Job station = (ForgeBench.Job) level.getBlockEntity(site);
            Runnable tap = () -> smith.gameMode.useItemOn(smith, level, smith.getMainHandItem(), MAIN_HAND,
                    new BlockHitResult(Vec3.atLowerCornerOf(site).add(.16, 1, .16), Direction.UP, site, false));
            smith.setItemInHand(MAIN_HAND, stack.copy());
            tap.run();
            if (station.inspect().forge().isEmpty()) throw new IllegalStateException("failed to load bath " + index);
            for (int n = 0; n < 6; n++) tap.run();
            ItemStack oil = make(level, "quench_oil", Items.GLASS_BOTTLE, Items.SUNFLOWER, Items.WHEAT_SEEDS);
            if (index == 2) {
                smith.gameMode.useItemOn(smith, level, ItemStack.EMPTY, MAIN_HAND,
                        new BlockHitResult(Vec3.atLowerCornerOf(site).add(.84, 1, .16), Direction.UP, site, false));
            } else {
                smith.setItemInHand(MAIN_HAND, index == 0 ? Items.GLASS_BOTTLE.getDefaultInstance() : oil.copyWithCount(2));
                tap.run();
                tap.run();
                if (station.inspect().forge().orElseThrow(() -> new IllegalStateException("empty station " + index + " " + smith.getMainHandItem())).peak() != 620)
                    throw new IllegalStateException("early quench");
                helper.runAfterDelay(7, () -> {
                    tap.run();
                    tap.run();
                    Forge cooled = station.inspect().forge().orElseThrow(() -> new IllegalStateException("empty station " + index + " " + smith.getMainHandItem()));
                    if (index == 0 && (cooled.peak() != 320 || cooled.strain().west() != 1 || !level.getBlockState(site.east()).is(Blocks.CAULDRON)))
                        throw new IllegalStateException("water debit " + cooled);
                    if (index == 1 && (cooled.peak() != 440 || cooled.stress() != 0 || smith.getMainHandItem().getCount() != 1 ||
                            smith.getInventory().countItem(Items.GLASS_BOTTLE) != 1))
                        throw new IllegalStateException("oil debit " + cooled);
                });
            }
            helper.runAfterDelay(31, () -> {
                Forge cooled = station.inspect().forge().orElseThrow(() -> new IllegalStateException("empty station " + index + " " + smith.getMainHandItem()));
                if (cooled.peak() != (index == 0 ? 280 : index == 1 ? 400 : 540))
                    throw new IllegalStateException("real cooling " + index + " " + cooled);
                if (index == 2) {
                    if (!level.getBlockState(site.east()).is(Blocks.SAND)) throw new IllegalStateException("lost sand");
                    level.setBlockAndUpdate(site.east(), Blocks.AIR.defaultBlockState());
                }
            });
            helper.runAfterDelay(51, () -> {
                if (index == 2 && station.inspect().forge().orElseThrow(() -> new IllegalStateException("empty station " + index + " " + smith.getMainHandItem())).peak() != 500)
                    throw new IllegalStateException("missing bed");
            });
        }
        {
            FakePlayer user = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "HeldBath"));
            BlockPos spot = pos.north(5).above(8);
            user.setPos(spot.south(2).getCenter());
            user.setItemInHand(MAIN_HAND, stack.copy());
            BlockHitResult hit = new BlockHitResult(spot.getCenter().add(0, .5, 0), Direction.UP, spot, false);
            Runnable quenchTap = () -> user.gameMode.useItemOn(user, level, user.getMainHandItem(), MAIN_HAND, hit);
            BlockState filled = Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3);
            level.setBlockAndUpdate(spot, Blocks.FURNACE.defaultBlockState());
            for (int n = 0; n < 6; n++) quenchTap.run();
            user.setItemInHand(OFF_HAND, Items.GLASS_BOTTLE.getDefaultInstance());
            level.setBlockAndUpdate(spot, filled);
            quenchTap.run();
            helper.runAfterDelay(8, () -> {
                level.setBlockAndUpdate(spot, Blocks.CAULDRON.defaultBlockState());
                quenchTap.run();
                level.setBlockAndUpdate(spot, Blocks.FURNACE.defaultBlockState());
                quenchTap.run();
                level.setBlockAndUpdate(spot, filled);
                quenchTap.run();
                if (level.getBlockState(spot) != filled || Workshop.inspect(user.getMainHandItem()).forge().orElseThrow().peak() != 720)
                    throw new IllegalStateException("stale water confirmation");
            });
            helper.runAfterDelay(16, () -> {
                quenchTap.run();
                quenchTap.run();
                Forge cooled = Workshop.inspect(user.getMainHandItem()).forge().orElseThrow();
                if (cooled.peak() != 420 || cooled.strain().west() != 1 || level.getBlockState(spot).getValue(LayeredCauldronBlock.LEVEL) != 2)
                    throw new IllegalStateException("held water repeat " + cooled);
            });
        }
        Block bench = BuiltInRegistries.BLOCK.getOptional(Identifier.parse("cofire:forge_bench")).orElseThrow();
        level.setBlockAndUpdate(pos, bench.defaultBlockState());
        level.setBlockAndUpdate(pos.west(), Blocks.FURNACE.defaultBlockState());
        level.setBlockAndUpdate(pos.east(), Blocks.WATER_CAULDRON.defaultBlockState());
        FakePlayer other = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Artisan"));
        other.setPos(player.position());
        ArrayList<Workshop.Completion> notices = new ArrayList<>();
        AutoCloseable subscription = Workshop.subscribe(notices::add);
        BiConsumer<ServerPlayer, Integer> press = (p, n) -> {
            Vec3 point = Vec3.atLowerCornerOf(pos).add(((n - 1) % 3 + .5) / 3, 1, ((n - 1) / 3 + .5) / 3);
            p.gameMode.useItemOn(p, level, p.getMainHandItem(), MAIN_HAND, new BlockHitResult(point, Direction.UP, pos, false));
        };
        FakePlayer courier = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "BenchCourier"));
        courier.setPos(player.position());
        level.addNewPlayer(courier);
        try {
            ItemStack cold = stack.copy();
            cold.set(CofireDataComponents.STATE.get(), new Forge(20, 6, 6, 0, 0, 12, 0, 0, true, false));
            UUID originalBatch = Workshop.begin(cold);
            ItemStack replay = cold.copy();
            player.setItemInHand(MAIN_HAND, cold);
            press.accept(player, 5);
            Runnable pickup = () -> courier.gameMode.useItemOn(courier, level, courier.getMainHandItem(), MAIN_HAND,
                    new BlockHitResult(pos.getCenter().add(0, 0, .5), Direction.SOUTH, pos, false));
            ItemStack note = new ItemStack(Items.PAPER);
            note.set(DataComponents.CUSTOM_NAME, Component.literal("BenchCourier"));
            player.setItemInHand(MAIN_HAND, note);
            press.accept(player, 5);
            Runnable rollback = AlchemyExpansionTests.snapshotStation(level, pos);
            player.setItemInHand(MAIN_HAND, new ItemStack(Items.PAPER));
            press.accept(player, 5);
            rollback.run();
            pickup.run();
            if (!courier.getMainHandItem().isEmpty()) throw new IllegalStateException("revoked billet pickup");
            player.setItemInHand(MAIN_HAND, note);
            press.accept(player, 5);
            CompoundTag snapshot = level.getBlockEntity(pos).saveWithFullMetadata(registries);
            Runnable restoreBench = () -> {
                level.removeBlockEntity(pos);
                level.setBlockEntity(BlockEntity.loadStatic(pos, bench.defaultBlockState(), snapshot, registries));
            };
            restoreBench.run();
            FormationWorldAttachment benchGuard = level.getData(MxtAttachments.FORMATION_WORLD);
            if (!benchGuard.put(pos.east(5), WardTests.protection()))
                throw new IllegalStateException("handoff protection setup");
            try {
                pickup.run();
                if (!courier.getMainHandItem().isEmpty() || Workshop.settled(level, originalBatch))
                    throw new IllegalStateException("protected billet pickup");
            } finally {
                benchGuard.remove(pos.east(5));
            }
            press.accept(courier, 9);
            if (!courier.getMainHandItem().isEmpty()) throw new IllegalStateException("proxy used bench top");
            pickup.run();
            Workshop.Snapshot handed = Workshop.inspect(courier.getMainHandItem());
            if (!handed.forge().equals(Workshop.inspect(replay).forge()) || handed.batch().orElseThrow().equals(originalBatch)
                    || !Workshop.settled(level, originalBatch)) throw new IllegalStateException("billet transfer");
            press.accept(courier, 5);
            press.accept(courier, 9);
            if (!Workshop.inspect(courier.getMainHandItem()).batch().equals(handed.batch()))
                throw new IllegalStateException("resume billet");
            player.setItemInHand(MAIN_HAND, courier.getMainHandItem());
            courier.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
            press.accept(player, 5);
            player.setItemInHand(MAIN_HAND, note);
            press.accept(player, 5);
            CompoundTag assigned = level.getBlockEntity(pos).saveWithFullMetadata(registries);
            player.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
            press.accept(player, 9);
            ItemStack returned = player.getMainHandItem();
            if (returned.isEmpty() || !Workshop.settled(level, handed.batch().orElseThrow()) || Workshop.settled(level, returned))
                throw new IllegalStateException("owner withdrew assigned billet");
            level.removeBlockEntity(pos);
            level.setBlockEntity(BlockEntity.loadStatic(pos, bench.defaultBlockState(), assigned, registries));
            pickup.run();
            if (!courier.getMainHandItem().isEmpty() || Workshop.settled(level, returned))
                throw new IllegalStateException("withdrawn billet replay");
            restoreBench.run();
            pickup.run();
            ForgeBench.Job recovered = (ForgeBench.Job) level.getBlockEntity(pos);
            player.setItemInHand(MAIN_HAND, replay);
            press.accept(player, 5);
            if (!courier.getMainHandItem().isEmpty() || recovered.inspect().batch().isPresent()
                    || player.getMainHandItem() != replay || !notices.isEmpty())
                throw new IllegalStateException("replayed billet");
            restoreBench.run();
            tickForge(level, pos, (ForgeBench.Job) level.getBlockEntity(pos));
            if (((ForgeBench.Job) level.getBlockEntity(pos)).inspect().batch().isPresent())
                throw new IllegalStateException("stale bench tick");
            restoreBench.run();
            level.destroyBlock(pos, false);
            if (!level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(1),
                    e -> originalBatch.equals(e.getItem().get(CofireDataComponents.BATCH.get()))).isEmpty())
                throw new IllegalStateException("stale bench drop");
            level.setBlockAndUpdate(pos, bench.defaultBlockState());
        } finally {
            level.removePlayerImmediately(courier, Entity.RemovalReason.DISCARDED);
        }
        ItemStack fresh = stack.copy();
        fresh.remove(PREP_TICKS.get());
        fresh.remove(SHAPING_TICKS.get());
        player.setItemInHand(MAIN_HAND, fresh);
        press.accept(player, 5);
        if (!player.getMainHandItem().isEmpty()) throw new IllegalStateException("load failed");
        press.accept(other, 9);
        if (!other.getMainHandItem().isEmpty()) throw new IllegalStateException("foreign claim");
        ForgeBench.Job job = (ForgeBench.Job) level.getBlockEntity(pos);
        BlockPos chimney = pos.west().above();
        BlockState original = level.getBlockState(chimney);
        player.setItemInHand(MAIN_HAND, Items.CLOCK.getDefaultInstance());
        other.setItemInHand(MAIN_HAND, Items.CLOCK.getDefaultInstance());
        try {
            level.setBlockAndUpdate(chimney, Blocks.AIR.defaultBlockState());
            press.accept(player, 5);
            for (int n = 0; n < 20; n++) tickForge(level, pos, job);
            level.setBlockAndUpdate(chimney, Blocks.BRICK_WALL.defaultBlockState());
            press.accept(other, 5);
            for (int n = 0; n < 20; n++) tickForge(level, pos, job);
            Forge cold = job.inspect().forge().orElseThrow();
            if (cold.peak() != 20) throw new IllegalStateException("invalid preheat");
            if (job.studyBonus(player.getUUID(), level.getGameTime()) != 0)
                throw new IllegalStateException("idle forge credit");
            press.accept(player, 5);
            for (int n = 0; n < 19; n++) tickForge(level, pos, job);
            level.setBlockAndUpdate(chimney, Blocks.AIR.defaultBlockState());
            tickForge(level, pos, job);
            if (!job.inspect().forge().orElseThrow().equals(cold))
                throw new IllegalStateException("broken chimney spent fuel");
            level.setBlockAndUpdate(chimney, Blocks.BRICK_WALL.defaultBlockState());
            press.accept(player, 5);
            press.accept(player, 5);
            for (int n = 0; n < 20; n++) tickForge(level, pos, job);
            if (!job.inspect().forge().orElseThrow().equals(cold)) throw new IllegalStateException("cancel spent fuel");
            press.accept(player, 5);
            for (int n = 0; n < 140; n++) tickForge(level, pos, job);
            Forge hot = job.inspect().forge().orElseThrow();
            long firedAt = level.getGameTime();
            if (job.studyBonus(player.getUUID(), firedAt) != 3 || job.studyBonus(other.getUUID(), firedAt) != 0
                    || job.studyBonus(player.getUUID(), firedAt + 19) != 3 || job.studyBonus(player.getUUID(), firedAt + 20) != 0)
                throw new IllegalStateException("preheat credit window");
            if (hot.coldest() != 620 || hot.peak() != 620 || hot.fuel() != cold.fuel() - 6)
                throw new IllegalStateException("preheat target " + hot);
        } finally {
            level.setBlockAndUpdate(chimney, original);
            player.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
            other.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
        }
        press.accept(player, 5);
        if (job.inspect().forge().orElseThrow().welded()) throw new IllegalStateException("early bench weld");
        for (int i = 0; i < 660; i++) tickForge(level, pos, job);
        press.accept(player, 5);
        Workshop.Snapshot before = job.inspect();
        CompoundTag savedJob = job.saveWithFullMetadata(registries);
        ForgeBench.Job restored = (ForgeBench.Job) BlockEntity.loadStatic(pos, bench.defaultBlockState(), savedJob, registries);
        if (restored == null || !before.equals(restored.inspect()) || !before.forge().orElseThrow().welded())
            throw new IllegalStateException("job restore failed");
        level.removeBlockEntity(pos);
        level.setBlockEntity(restored);
        player.setItemInHand(OFF_HAND, ItemStack.EMPTY);
        press.accept(player, 4);
        press.accept(player, 6);
        press.accept(player, 9);
        for (int n = 0; n < 19; n++) tickForge(level, pos, restored);
        if (restored.pressTicks() != 1 || restored.inspect().forge().orElseThrow().tip() != 6)
            throw new IllegalStateException("early press or replay");
        tickForge(level, pos, restored);
        player.setItemInHand(MAIN_HAND, Items.SHEARS.getDefaultInstance());
        press.accept(player, 5);
        player.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
        press.accept(player, 6);
        for (int n = 0; n < 20; n++) tickForge(level, pos, restored);
        Forge bent = restored.inspect().forge().orElseThrow();
        if (bent.strain().west() != 1 || bent.strain().center() != -1 || bent.stress() != 2)
            throw new IllegalStateException("opposed faces " + bent);
        player.setItemInHand(MAIN_HAND, Items.STICK.getDefaultInstance());
        press.accept(player, 9);
        player.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
        for (int n = 1; n <= 120; n++) {
            tickForge(level, pos, restored);
            if (restored.inspect().forge().orElseThrow().stress() != 2 - n / 60)
                throw new IllegalStateException("anneal timing " + n);
        }
        press.accept(player, 3);
        player.setItemInHand(OFF_HAND, Items.SHEARS.getDefaultInstance());
        press.accept(player, 9);
        coolHeld(player);
        player.setItemInHand(OFF_HAND, ItemStack.EMPTY);
        for (int n : new int[]{5, 8, 8}) press.accept(player, n);
        press.accept(other, 9);
        if (!other.getMainHandItem().isEmpty()) throw new IllegalStateException("foreign result");
        press.accept(player, 9);
        if (!player.getMainHandItem().is(stack.getItem()) || !notices.isEmpty())
            throw new IllegalStateException("bench bypass");
        ItemStack benchWork = player.getMainHandItem();
        int benchTicks = benchWork.getOrDefault(SHAPING_TICKS.get(), 0);
        if (benchTicks < 1) throw new IllegalStateException("lost shaping time");
        int benchTarget = Workshop.inspect(benchWork).forge().orElseThrow().welded() ? 1100 : 1000;
        for (int i = benchTicks; i < benchTarget; i++) ForgeTime.tick(player.level(), benchWork);
        proof(player, pos.south(2), true);
        ItemStack blade = player.getMainHandItem();
        if (!blade.get(MxtDataComponents.QUALITY).is(Identifier.parse("cofire:perfect"))
                || blade.getMaxDamage() != blade.getItem().getDefaultInstance().getMaxDamage() * 11 / 10)
            throw new IllegalStateException("perfect blade durability " + blade.getMaxDamage());
        if (!player.getMainHandItem().has(MxtDataComponents.QUALITY) || notices.size() != 1 || !notices.getFirst().batch().equals(before.batch().orElseThrow()))
            throw new IllegalStateException("lost result or duplicate completion " + notices);
        try {
            subscription.close();
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
        {
            BlockEntityTicker<?> ticker = bench.defaultBlockState().getTicker(level, restored.getType());
            if (ticker == null) throw new IllegalStateException("no forge ticker");
            player.setItemInHand(MAIN_HAND, stack.copy());
            press.accept(player, 5);
            other.setItemInHand(MAIN_HAND, Items.STICK.getDefaultInstance());
            press.accept(other, 1);
            if (restored.wind() != Forge.Wind.CLOSED) throw new IllegalStateException("foreign wind");
            player.setItemInHand(MAIN_HAND, Items.STICK.getDefaultInstance());
            press.accept(player, 1);
            if (restored.wind() != Forge.Wind.HIGH) throw new IllegalStateException("wind control");
            for (int n = 0; n < 33; n++) tickForge(level, pos, restored);
            Forge one = restored.inspect().forge().orElseThrow();
            if (one.west() != 80 || one.heat() != 20 || one.secondsLeft() != 119)
                throw new IllegalStateException("first second " + one);
            CompoundTag data = restored.saveWithFullMetadata(registries);
            ForgeBench.Job resumed = (ForgeBench.Job) BlockEntity.loadStatic(pos, bench.defaultBlockState(), data, registries);
            level.removeBlockEntity(pos);
            level.setBlockEntity(resumed);
            for (int n = 0; n < 7; n++) tickForge(level, pos, resumed);
            Forge two = resumed.inspect().forge().orElseThrow();
            if (two.west() != 130 || two.heat() != 30 || two.east() != 20 || two.secondsLeft() != 118)
                throw new IllegalStateException("thermal restore " + two);
            level.setBlockAndUpdate(pos.west(), Blocks.AIR.defaultBlockState());
            for (int n = 0; n < 20; n++) tickForge(level, pos, resumed);
            Forge off = resumed.inspect().forge().orElseThrow();
            if (off.west() != 110 || off.secondsLeft() != 118 || resumed.wind() != Forge.Wind.CLOSED)
                throw new IllegalStateException("furnace removal " + off);
            ItemStack mold = CofireItems.SPARE_CAST.get().getDefaultInstance().copyWithCount(2);
            other.setItemInHand(MAIN_HAND, mold.copy());
            press.accept(other, 5);
            if (other.getMainHandItem().getCount() != 2) throw new IllegalStateException("foreign mold");
            player.setItemInHand(MAIN_HAND, mold);
            press.accept(player, 5);
            press.accept(player, 5);
            if (mold.getCount() != 1) throw new IllegalStateException("one mold per billet");
            for (int n = 0; n < 37; n++) tickForge(level, pos, resumed);
            CompoundTag castSave = resumed.saveWithFullMetadata(registries);
            resumed = (ForgeBench.Job) BlockEntity.loadStatic(pos, bench.defaultBlockState(), castSave, registries);
            level.removeBlockEntity(pos);
            level.setBlockEntity(resumed);
            for (int n = 37; n < 100; n++) tickForge(level, pos, resumed);
            if (!resumed.inspect().forge().orElseThrow().equals(off))
                throw new IllegalStateException("lost insulation");
            for (int n = 0; n < 20; n++) tickForge(level, pos, resumed);
            off = resumed.inspect().forge().orElseThrow();
            if (off.west() != 90 || off.secondsLeft() != 118) throw new IllegalStateException("mold expiry " + off);
            press.accept(player, 5);
            if (mold.getCount() != 1) throw new IllegalStateException("reused mold");
            player.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
            press.accept(player, 9);
            if (!player.getMainHandItem().isEmpty()) throw new IllegalStateException("hot pickup without tongs");
            ItemStack tongs = CofireItems.SPLIT_TONGS.get().getDefaultInstance();
            other.setItemInHand(MAIN_HAND, tongs.copy());
            other.setItemInHand(OFF_HAND, ItemStack.EMPTY);
            press.accept(other, 5);
            if (!other.getOffhandItem().isEmpty()) throw new IllegalStateException("tongs theft");
            player.setItemInHand(MAIN_HAND, tongs);
            player.setItemInHand(OFF_HAND, Items.STONE.getDefaultInstance());
            press.accept(player, 5);
            if (!player.getOffhandItem().is(Items.STONE)) throw new IllegalStateException("tongs overwrite");
            player.setItemInHand(OFF_HAND, ItemStack.EMPTY);
            press.accept(player, 5);
            if (!off.equals(player.getOffhandItem().get(CofireDataComponents.STATE.get())) || player.getMainHandItem() != tongs)
                throw new IllegalStateException("tongs lift");
            FakePlayer porter = FakePlayerFactory.get(level,
                    new GameProfile(UUID.randomUUID(), "TongsPorter"));
            porter.setItemInHand(MAIN_HAND, tongs.copy());
            porter.setItemInHand(OFF_HAND, player.getOffhandItem().copy());
            Forge beforeCarry = off;
            helper.runAfterDelay(20 - level.getGameTime() % 20, () -> {
                ItemStack billet = porter.getOffhandItem();
                billet.getItem().inventoryTick(billet, level, porter, EquipmentSlot.OFFHAND);
                Forge after = Workshop.inspect(billet).forge().orElseThrow();
                if (after.peak() >= beforeCarry.peak() || after.secondsLeft() != beforeCarry.secondsLeft())
                    throw new IllegalStateException("carried heat or fuel " + after);
            });
            press.accept(player, 5);
            if (!player.getOffhandItem().isEmpty() || !off.equals(resumed.inspect().forge().orElseThrow()))
                throw new IllegalStateException("tongs reload");
            player.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
            ItemStack towels = CofireItems.COOL_WRAP.get().getDefaultInstance().copyWithCount(2);
            player.setItemInHand(OFF_HAND, towels);
            player.setRemainingFireTicks(40);
            press.accept(player, 9);
            if (towels.getCount() != 1 || !player.getMainHandItem().isEmpty())
                throw new IllegalStateException("burned cloth");
            player.clearFire();
            press.accept(player, 9);
            if (!player.getOffhandItem().isEmpty()) throw new IllegalStateException("used cloth");
            if (!Workshop.inspect(player.getMainHandItem()).forge().orElseThrow().equals(off))
                throw new IllegalStateException("lost heat");
            other.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
            level.setBlockAndUpdate(pos.west(), Blocks.FURNACE.defaultBlockState());
            player.setItemInHand(MAIN_HAND, stack.copy());
            press.accept(player, 5);
            for (int n = 0; n < 6; n++) press.accept(player, 1);
            press.accept(player, 5);
            player.setItemInHand(OFF_HAND, Items.IRON_INGOT.getDefaultInstance());
            press.accept(player, 4);
            for (int n = 0; n < 23; n++) tickForge(level, pos, resumed);
            CompoundTag record = resumed.saveWithFullMetadata(registries);
            ForgeBench.Job reloaded = (ForgeBench.Job) BlockEntity.loadStatic(pos, bench.defaultBlockState(), record, registries);
            level.removeBlockEntity(pos);
            level.setBlockEntity(reloaded);
            press.accept(other, 4);
            press.accept(player, 6);
            if (reloaded.pressTicks() != 17 || reloaded.inspect().forge().orElseThrow().tip() != 6)
                throw new IllegalStateException("pending heavy press");
            for (int n = 0; n < 18; n++) tickForge(level, pos, reloaded);
            Forge heavy = reloaded.inspect().forge().orElseThrow();
            if (heavy.tip() != 4 || heavy.strain().west() != 2)
                throw new IllegalStateException("heavy restore " + heavy);
            player.setItemInHand(OFF_HAND, Items.SHEARS.getDefaultInstance());
            press.accept(player, 9);
            player.setItemInHand(OFF_HAND, ItemStack.EMPTY);
        }
        Block lamp = BuiltInRegistries.BLOCK.getOptional(Identifier.parse("cofire:rain_lamp")).orElseThrow();
        level.setBlockAndUpdate(pos, lamp.defaultBlockState());
        level.setBlockAndUpdate(pos.below(), Blocks.BLACKSTONE.defaultBlockState());
        level.setBlockAndUpdate(pos.west(), Blocks.LAVA.defaultBlockState());
        level.setBlockAndUpdate(pos.east(), Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        level.setBlockAndUpdate(pos.east().above(2), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(pos.east().above(), Blocks.POINTED_DRIPSTONE.defaultBlockState().setValue(PointedDripstoneBlock.TIP_DIRECTION, Direction.DOWN));
        player.setItemInHand(MAIN_HAND, Items.CHARCOAL.getDefaultInstance());
        press.accept(player, 5);
        if (!player.getMainHandItem().isEmpty()) throw new IllegalStateException("charge refused");
        for (int n : new int[]{6, 4, 6}) press.accept(player, n);
        if (AlchemyHeatService.maxTemperature(level, pos) != 0) throw new IllegalStateException("free heat");
        List<BlockPos> sites = List.of(pos.north().west(), pos.north().east(), pos.south().east(), pos.south().west());
        List<Block> bases = List.of(Blocks.BASALT, Blocks.AMETHYST_BLOCK, Blocks.MAGMA_BLOCK, Blocks.BASALT);
        level.setBlockAndUpdate(pos.north().below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(pos.north(), Blocks.BELL.defaultBlockState());
        level.setBlockAndUpdate(pos.south().below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(pos.south(), Blocks.WATER.defaultBlockState());
        BiConsumer<BlockPos, Integer> vent = (site, n) -> {
            Vec3 point = site.getCenter().add(n == 6 ? .3 : -.3, .5, 0);
            player.gameMode.useItemOn(player, level, player.getMainHandItem(), MAIN_HAND, new BlockHitResult(point, Direction.UP, site, false));
        };
        for (int i = 0; i < sites.size(); i++) {
            BlockPos site = sites.get(i);
            if (i == 0 || i == 3) {
                level.setBlockAndUpdate(site.below(), Blocks.BASALT.defaultBlockState());
                level.setBlockAndUpdate(site, lamp.defaultBlockState());
                player.setItemInHand(MAIN_HAND, Items.CHARCOAL.getDefaultInstance());
                vent.accept(site, 6);
                if (player.getMainHandItem().isEmpty()) throw new IllegalStateException("shared source bypass");
                level.setBlockAndUpdate(site.west(), Blocks.LAVA.defaultBlockState());
            }
            level.setBlockAndUpdate(site.below(), bases.get(i).defaultBlockState());
            level.setBlockAndUpdate(site, lamp.defaultBlockState());
            player.setItemInHand(MAIN_HAND, Items.CHARCOAL.getDefaultInstance());
            // Both basalt lamps share a spent source and have fresh lava to the west.
            vent.accept(site, 4);
            if (!player.getMainHandItem().isEmpty()) throw new IllegalStateException("fuel refused " + i);
            for (char c : List.of("EEW", "WEE", "WEW", "W").get(i).toCharArray()) vent.accept(site, c == 'E' ? 6 : 4);
        }
        ArrayList<IntConsumer> checks = new ArrayList<>();
        for (int t = 1; t <= 74; t++) {
            int elapsed = t;
            helper.runAfterDelay(125 + t, () -> checks.forEach(check -> check.accept(elapsed)));
        }
        helper.runAfterDelay(125, () -> {
            if (dry.hasEffect(featherEffect) || !dry.isAlive() || dry.getHealth() != dry.getMaxHealth() || !dry.onGround())
                throw new IllegalStateException("feather expiry or landing " + dry.isAlive() + " " + dry.onGround() + " " + dry.getActiveEffects() + " " + dry.getHealth() + " " + dry.position());
            dry.discard();
            for (int i = 0; i < sites.size(); i++) {
                BlockPos site = sites.get(i);
                if (i == 3) {
                    if (!level.getBlockState(site).equals(lamp.defaultBlockState()))
                        throw new IllegalStateException("wrong vent");
                    continue;
                }
                player.setItemInHand(MAIN_HAND, Items.CHARCOAL.getDefaultInstance());
                vent.accept(site, 6);
                CompoundTag seedTag = level.getBlockEntity(site).saveWithFullMetadata(registries);
                BlockEntity loaded = BlockEntity.loadStatic(site, level.getBlockState(site), seedTag, registries);
                level.removeBlockEntity(site);
                level.setBlockEntity(Objects.requireNonNull(loaded));
                double actual = AlchemyHeatService.maxTemperature(level, site);
                if (actual != new int[]{780, 500, 360}[i])
                    throw new IllegalStateException("seed " + i + " heat " + actual);
                player.setItemInHand(MAIN_HAND, stack.copy());
                vent.accept(site, 6);
                if (Workshop.inspect(player.getMainHandItem()).forge().orElseThrow().heat() != new int[]{140, 130, 120}[i])
                    throw new IllegalStateException("forge boost " + i);
            }
            player.setItemInHand(MAIN_HAND, Items.CHARCOAL.getDefaultInstance());
            press.accept(player, 5);
            BlockPos gold = sites.get(1);
            FakePlayer caster = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Rain"));
            caster.setPos(gold.getCenter().add(0, .6, 0));
            caster.setXRot(90);
            for (int n = 0; n < 2; n++) {
                ItemStack sheet = rainSheets.get(n);
                caster.setItemInHand(MAIN_HAND, sheet);
                sheet.getItem().use(level, caster, MAIN_HAND);
                double cooled = AlchemyHeatService.maxTemperature(level, gold);
                if (cooled != 400 || sheet.isEmpty() != (n == 0))
                    throw new IllegalStateException("drizzle use " + n + " " + cooled + " " + sheet + " " + caster.pick(5, 1, false).getLocation());
                CompoundTag tag = level.getBlockEntity(gold).saveWithFullMetadata(registries);
                BlockEntity restoredLamp = BlockEntity.loadStatic(gold, level.getBlockState(gold), tag, registries);
                level.removeBlockEntity(gold);
                level.setBlockEntity(Objects.requireNonNull(restoredLamp));
                if (n == 0) System.out.println("SCRIPT_ENV drizzle");
            }
            double heat = AlchemyHeatService.maxTemperature(level, pos);
            if (heat != 420 || !player.getMainHandItem().isEmpty())
                throw new IllegalStateException("rain fire ignition " + level.getBlockState(pos));
            player.setItemInHand(MAIN_HAND, stack.copy());
            for (int i = 0; i < 12; i++) press.accept(player, 5);
            if (Workshop.inspect(player.getMainHandItem()).forge().orElseThrow().heat() != 620)
                throw new IllegalStateException("rain fire hold");
            player.setItemInHand(MAIN_HAND, brew);
            player.setItemInHand(OFF_HAND, ItemStack.EMPTY);
            BlockPos water = pos.east();
            UseOnContext cool = new UseOnContext(player, MAIN_HAND, new BlockHitResult(water.getCenter(), Direction.UP, water, false));
            brew.getItem().onItemUseFirst(brew, cool);
            if (Workshop.inspect(brew).brewing() != 5) throw new IllegalStateException("cooling fault");
            player.setShiftKeyDown(true);
            press.accept(player, 5);
            press.accept(player, 5);
            player.setShiftKeyDown(false);
            if (Workshop.inspect(brew).brewing() != 2 || ArtifactService.stored(brew, energy) != 3)
                throw new IllegalStateException("rescue fee");
            ItemStack testPot = item("double_pot").getDefaultInstance();
            player.setItemInHand(MAIN_HAND, testPot);
            player.setItemInHand(OFF_HAND, Items.SUGAR_CANE.getDefaultInstance());
            inkPool.set(inkQi, 5);
            press.accept(player, 5);
            if (!player.getOffhandItem().is(Items.SUGAR_CANE) || inkPool.get(inkQi) != 5)
                throw new IllegalStateException("insufficient brew cost");
            inkPool.set(inkQi, 18);
            for (int attempt = 0; attempt < 3; attempt++) {
                player.setItemInHand(OFF_HAND, Items.SUGAR_CANE.getDefaultInstance());
                press.accept(player, 5);
                press.accept(player, 5);
                player.setItemInHand(OFF_HAND, Items.DRIED_KELP.getDefaultInstance());
                press.accept(player, 5);
                player.setItemInHand(OFF_HAND, Items.SLIME_BALL.getDefaultInstance());
                press.accept(player, 5);
                vent.accept(sites.get(2), 6);
                if (Workshop.inspect(testPot).brewing() != 3)
                    throw new IllegalStateException("cold condensation " + attempt + " " + Workshop.inspect(testPot) + " " + player.getMainHandItem().getComponents() + " " + player.getOffhandItem() + " " + inkPool.get(inkQi));
                if (attempt == 0) {
                    BlockPos hot = sites.getFirst();
                    {
                        FakePlayer cook = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Tempering"));
                        cook.setPos(hot.getCenter().add(0, 1, 0));
                        ItemStack vessel = testPot.getItem().getDefaultInstance();
                        cook.setItemInHand(MAIN_HAND, vessel);
                        cook.setItemInHand(OFF_HAND, Items.DANDELION.getDefaultInstance());
                        Consumer<BlockPos> tap = at -> vessel.getItem().onItemUseFirst(vessel,
                                new UseOnContext(cook, MAIN_HAND, new BlockHitResult(at.getCenter(), Direction.UP, at, false)));
                        cook.setShiftKeyDown(true);
                        tap.accept(hot);
                        cook.setShiftKeyDown(false);
                        checks.add(t -> {
                            vessel.getItem().inventoryTick(vessel, level, cook, EquipmentSlot.MAINHAND);
                            if (t == 14) tap.accept(hot);
                            if (t == 25) {
                                ItemStack cup = item("snow_cup").getDefaultInstance();
                                cup.set(MxtDataComponents.HERB_AGE, 2);
                                cook.getInventory().setItem((cook.getInventory().getSelectedSlot() + 1) % 9, cup);
                                cook.setShiftKeyDown(true);
                                tap.accept(hot);
                                cook.setShiftKeyDown(false);
                                if (!cup.isEmpty()) throw new IllegalStateException("hotbar conflict ingredient");
                            }
                            if (t >= 25 && t <= 61 && Workshop.inspect(vessel).brewing() != 7)
                                throw new IllegalStateException("conflict did not stop heat at " + t);
                            if (t == 61) {
                                cook.setItemInHand(OFF_HAND, Items.SWEET_BERRIES.getDefaultInstance());
                                tap.accept(water);
                                tap.accept(gold);
                                tap.accept(water);
                                ItemStack pill = cook.getOffhandItem();
                                if (!pill.get(MxtDataComponents.PILL).pill().orElseThrow().is(Identifier.parse("cofire:dew"))
                                        || !pill.get(MxtDataComponents.QUALITY).is(Identifier.parse("cofire:low")))
                                    throw new IllegalStateException("recovered conflict");
                            }
                        });
                    }
                    DosePlayer aspirant = new DosePlayer(level);
                    FormulaContext trialContext = FormulaContext.of(aspirant);
                    CultivationAttachment cultivation = aspirant.getData(MxtAttachments.CULTIVATION);
                    ResourceHolderAttachment qi = aspirant.getData(SaturnAttachments.RESOURCE_HOLDER);
                    CultivationService.addProgressForChain(aspirant, aura, 10, trialContext);
                    aspirant.setItemInHand(MAIN_HAND, book.getDefaultInstance());
                    aspirant.setItemInHand(OFF_HAND, Items.AMETHYST_SHARD.getDefaultInstance());
                    aspirant.setShiftKeyDown(true);
                    book.use(level, aspirant, MAIN_HAND);
                    aspirant.setShiftKeyDown(false);
                    List<String> aids = List.of("foundation", "golden_core", "nascent_soul");
                    record RecipeTrial(String key, String main, String aux, String catalyst, int cost, int finish) {
                    }
                    for (RecipeTrial recipe : List.of(
                            new RecipeTrial("stone_skin_ridge", "calcite", "cofire:stone_crust", "iron_nugget", 8, 59),
                            new RecipeTrial("clear_lung_oasis", "cactus", "honeycomb", "cofire:clear_dew", 8, 56),
                            new RecipeTrial("stomach", "cofire:ginger", "cofire:clear_dew", "charcoal", 10, 57),
                            new RecipeTrial("travel", "cofire:moss", "cofire:salt", "charcoal", 18, 57),
                            new RecipeTrial("pollen_wash", "cofire:mirror_kernel", "spruce_leaves", "cofire:clear_dew", 12, 57),
                            new RecipeTrial("swamp_bile", "cofire:dry_rush", "cofire:echo_reed", "cofire:cool_powder", 9, 57),
                            new RecipeTrial("spring", "cornflower", "apple", "sugar", 0, 58),
                            new RecipeTrial("dew", "oxeye_daisy", "sweet_berries", "", 0, 58),
                            new RecipeTrial("dew", "cofire:sprig", "sweet_berries", "", 0, 58),
                            new RecipeTrial("dew", "cofire:bell", "sweet_berries", "", 0, 58),
                            new RecipeTrial("clear", "cofire:snow_cup", "kelp", "sugar", 0, 53),
                            new RecipeTrial("vision", "cofire:mirror_bean", "brown_mushroom", "glowstone_dust", 0, 66),
                            new RecipeTrial("foundation", "amethyst_shard", "glow_berries", "redstone", 6, 60),
                            new RecipeTrial("golden_core", "golden_carrot", "honeycomb", "glowstone_dust", 10, 60),
                            new RecipeTrial("nascent_soul", "ender_eye", "blaze_powder", "ghast_tear", 15, 60),
                            new RecipeTrial("clear", "snowball", "kelp", "sugar", 0, 53),
                            new RecipeTrial("dew", "dandelion", "glow_berries", "", 0, 58),
                            new RecipeTrial("spring", "cornflower", "melon_slice", "sugar", 0, 58),
                            new RecipeTrial("vision", "carrot", "brown_mushroom", "glowstone_dust", 0, 66))) {
                        FakePlayer cook = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Trial"));
                        cook.setPos(hot.getCenter().add(0, 1, 0));
                        ResourceHolderAttachment resources = cook.getData(SaturnAttachments.RESOURCE_HOLDER);
                        resources.set(inkQi, 20);
                        ItemStack vessel = testPot.getItem().getDefaultInstance();
                        cook.setItemInHand(MAIN_HAND, vessel);
                        Consumer<String> equip = name -> {
                            ItemStack trialIngredient = BuiltInRegistries.ITEM.getOptional(Identifier.parse(name)).orElseThrow().getDefaultInstance();
                            switch (name) {
                                case "cofire:bell", "cofire:snow_cup", "cofire:mirror_bean" ->
                                        trialIngredient.set(MxtDataComponents.HERB_AGE, 3);
                                case "cofire:ginger", "cofire:moss" ->
                                        trialIngredient.set(MxtDataComponents.HERB_AGE, 1);
                                case "cofire:sprig" ->
                                        trialIngredient.set(CofireDataComponents.EXPIRY.get(), level.getGameTime() + 200);
                            }
                            cook.setItemInHand(OFF_HAND, trialIngredient);
                        };
                        Consumer<BlockPos> tap = at -> vessel.getItem().onItemUseFirst(vessel,
                                new UseOnContext(cook, MAIN_HAND, new BlockHitResult(at.getCenter(), Direction.UP, at, false)));
                        boolean cold = recipe.key().equals("clear");
                        boolean catalyst = !recipe.catalyst().isEmpty();
                        equip.accept(recipe.main());
                        cook.setShiftKeyDown(true);
                        tap.accept(hot);
                        if (cold) {
                            tap.accept(water);
                            tap.accept(hot);
                        }
                        cook.setShiftKeyDown(false);
                        if (!cook.getOffhandItem().isEmpty() || resources.get(inkQi) != 20 - recipe.cost())
                            throw new IllegalStateException("opening " + recipe);
                        boolean freshMain = vessel.getOrDefault(CofireDataComponents.GRADE.get(), 1) == 2;
                        boolean ridge = recipe.key().equals("stone_skin_ridge");
                        checks.add(t -> {
                            if (t > recipe.finish()) return;
                            vessel.getItem().inventoryTick(vessel, level, cook, EquipmentSlot.MAINHAND);
                            if (t == 14 && !cold && !freshMain) tap.accept(hot);
                            if (t == (ridge ? 28 : 25)) {
                                equip.accept(recipe.aux());
                                tap.accept(hot);
                            }
                            if (t == (ridge ? 42 : 39) && catalyst) {
                                equip.accept(recipe.catalyst());
                                tap.accept(hot);
                            }
                            if (t == recipe.finish()) tap.accept(hot);
                            if (t != recipe.finish()) return;
                            if (!cook.getOffhandItem().isEmpty())
                                throw new IllegalStateException("unused ingredient " + recipe);
                            tap.accept(water);
                            ItemStack out = cook.getOffhandItem();
                            String product = switch (recipe.key()) {
                                case "spring" -> "dew";
                                case "stone_skin_ridge" -> "stone_skin";
                                case "clear_lung_oasis" -> "clear_lung";
                                default -> recipe.key();
                            };
                            CraftJournal journal = CraftJournal.of(cook);
                            if (product.equals("foundation")) {
                                Codec<CraftJournal> codec = CraftJournal.CODEC.codec();
                                JsonOps journalOps = JsonOps.INSTANCE;
                                JsonObject journalJson = codec.encodeStart(journalOps, journal).getOrThrow().getAsJsonObject();
                                if (!codec.parse(journalOps, journalJson).getOrThrow().equals(journal))
                                    throw new IllegalStateException("journal round trip " + recipe);
                                journalJson.remove("research");
                                CraftJournal legacy = codec.parse(journalOps, journalJson).getOrThrow();
                                if (!legacy.research().isEmpty() || !legacy.entries().equals(journal.entries())
                                        || !legacy.recent().equals(journal.recent()))
                                    throw new IllegalStateException("legacy journal " + recipe);
                            }
                            if (!out.get(MxtDataComponents.PILL).pill().orElseThrow().is(Identifier.parse("cofire:" + product))
                                    || !out.get(MxtDataComponents.QUALITY).is(Identifier.parse(freshMain ? "cofire:perfect" : "cofire:high"))
                                    || resources.get(inkQi) != 20 - recipe.cost() || journal.research().size() != 1
                                    || journal.trials(Identifier.parse("cofire:" + recipe.key())).successes() != 1
                                    || Workshop.inspect(vessel).brewing() != 0)
                                throw new IllegalStateException("thermal result " + recipe + " " + out + " " + journal);
                            int rank = aids.indexOf(product);
                            if (rank < 0) return;
                            Holder<RealmStage> target = cultivation.realmStage(aura).value().nextRealm().orElseThrow();
                            aspirant.setItemInHand(MAIN_HAND, out.copy());
                            BooleanSupplier blocked = () -> PillService.check(aspirant, out).isPresent();
                            qi.set(inkQi, prices[rank]);
                            aspirant.setItemInHand(OFF_HAND, offerings.get(rank).getDefaultInstance());
                            if (!blocked.getAsBoolean()) throw new IllegalStateException("early dose " + product);
                            CultivationService.addProgressForChain(aspirant, aura, 10000, trialContext);
                            aspirant.setItemInHand(OFF_HAND, ItemStack.EMPTY);
                            if (!blocked.getAsBoolean()) throw new IllegalStateException("missing offering " + product);
                            aspirant.setItemInHand(OFF_HAND, offerings.get(rank).getDefaultInstance());
                            qi.set(inkQi, prices[rank] - 1);
                            if (!blocked.getAsBoolean()) throw new IllegalStateException("cheap dose " + product);
                            qi.set(inkQi, prices[rank]);
                            if (blocked.getAsBoolean()) throw new IllegalStateException("aid refused " + product);
                            double priorToxicity = PillService.toxicity(aspirant);
                            aspirant.beginDose();
                            if (!aspirant.isUsingItem())
                                throw new IllegalStateException("dose did not start " + product);
                            aspirant.advanceUse(8);
                            if (!aspirant.feedback.equals("cofire.dose.hold") || aspirant.percent <= 0 || aspirant.percent >= 100
                                    || !aspirant.doseName.equals(Component.translatable("mxt.pill.cofire." + product).getString()))
                                throw new IllegalStateException("missing hold " + product);
                            aspirant.releaseUsingItem();
                            if (!aspirant.feedback.startsWith("cofire.dose.stop"))
                                throw new IllegalStateException("missing stop " + product);
                            if (aspirant.isUsingItem() || !ItemStack.matches(out, aspirant.getMainHandItem())
                                    || aspirant.getOffhandItem().isEmpty() || qi.get(inkQi) != prices[rank]
                                    || PillService.toxicity(aspirant) != priorToxicity)
                                throw new IllegalStateException("cancelled dose charged " + product);
                            aspirant.beginDose();
                            aspirant.advanceUse(8);
                            aspirant.setItemInHand(OFF_HAND, ItemStack.EMPTY);
                            aspirant.advanceUse(40);
                            if (aspirant.isUsingItem() || !ItemStack.matches(out, aspirant.getMainHandItem())
                                    || qi.get(inkQi) != prices[rank] || target.equals(cultivation.realmStage(aura))
                                    || PillService.toxicity(aspirant) != priorToxicity)
                                throw new IllegalStateException("lost offering charged " + product);
                            aspirant.setItemInHand(OFF_HAND, offerings.get(rank).getDefaultInstance());
                            aspirant.beginDose();
                            aspirant.advanceUse(40);
                            if (!aspirant.feedback.equals("cofire.dose.success"))
                                throw new IllegalStateException("missing breakthrough result " + product + " " + aspirant.feedback);
                            if (!aspirant.getMainHandItem().isEmpty() || aspirant.isUsingItem())
                                throw new IllegalStateException("dose not consumed " + product);
                            if (!target.equals(cultivation.realmStage(aura)) || !aspirant.getOffhandItem().isEmpty()
                                    || qi.get(inkQi) != List.of(10, 18, 24).get(rank) || !blocked.getAsBoolean()
                                    || PillService.toxicity(aspirant) != List.of(6, 12, 10).get(rank))
                                throw new IllegalStateException("aid settlement " + product + " " + qi.get(inkQi) + " " + cultivation.realmStage(aura));
                        });
                    }
                    for (boolean missed : List.of(false, true)) {
                        FakePlayer cook = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Herbalist" + missed));
                        cook.setPos(hot.getCenter().add(0, 1, 0));
                        ResourceHolderAttachment heatPool = cook.getData(SaturnAttachments.RESOURCE_HOLDER);
                        heatPool.set(inkQi, 6);
                        ItemStack vessel = testPot.getItem().getDefaultInstance();
                        cook.getInventory().setSelectedSlot(8);
                        cook.getInventory().setItem(0, new ItemStack(Items.DRIED_KELP, 2));
                        cook.getInventory().setItem(1, new ItemStack(Items.SLIME_BALL, 2));
                        cook.setItemInHand(MAIN_HAND, vessel);
                        cook.setItemInHand(OFF_HAND, Items.SUGAR_CANE.getDefaultInstance());
                        UseOnContext hit = new UseOnContext(cook, MAIN_HAND, new BlockHitResult(hot.getCenter(), Direction.UP, hot, false));
                        Runnable tap = () -> vessel.getItem().onItemUseFirst(vessel, hit);
                        cook.setShiftKeyDown(true);
                        tap.run();
                        cook.setShiftKeyDown(false);
                        if (heatPool.get(inkQi) != 0 || !cook.getOffhandItem().isEmpty())
                            throw new IllegalStateException("controlled start");
                        checks.add(t -> {
                            if (t > 60) return;
                            vessel.getItem().inventoryTick(vessel, level, cook, EquipmentSlot.MAINHAND);
                            if (t == 12) tap.run();
                            if (t == 14 || t == 25 || t == 28 || t == 45) {
                                cook.setItemInHand(OFF_HAND, t == 25 ? Items.STICK.getDefaultInstance() : ItemStack.EMPTY);
                                cook.setShiftKeyDown(true);
                                if (!missed || t <= 25) tap.run();
                                cook.setShiftKeyDown(false);
                                if (t == 25 && !cook.getOffhandItem().is(Items.STICK)
                                        || cook.getInventory().getItem(0).getCount() != (!missed && t >= 28 ? 1 : 2)
                                        || cook.getInventory().getItem(1).getCount() != (!missed && t == 45 ? 1 : 2))
                                    throw new IllegalStateException("staged ingredient " + t);
                            }
                            if (t == 60 && !missed) tap.run();
                            int expected = t < 12 ? 1 : missed ? (t <= 40 ? 2 : 5) : t < 28 ? 2 : t < 45 ? 6 : t < 60 ? 3 : 4;
                            int actual = Workshop.inspect(vessel).brewing();
                            if (actual != expected)
                                throw new IllegalStateException("staged heat " + t + " expected " + expected + " got " + actual);
                            if (t == 60) {
                                cook.setItemInHand(OFF_HAND, ItemStack.EMPTY);
                                vessel.getItem().onItemUseFirst(vessel, new UseOnContext(cook, MAIN_HAND, new BlockHitResult(water.getCenter(), Direction.UP, water, false)));
                                ItemStack out = cook.getOffhandItem();
                                CraftJournal.Trials notes = CraftJournal.of(cook).trials(Identifier.parse("cofire:air_reed"));
                                List<HeatReading> thermalLog = notes.lastHeat();
                                List<Integer> steps = thermalLog.stream().map(HeatReading::stage).toList();
                                if (!steps.equals(missed ? List.of(1, 2) : List.of(1, 2, 6, 3))
                                        || thermalLog.getLast().burnt() != missed || thermalLog.getFirst().burnt()
                                        || vessel.has(CofireDataComponents.HEAT_TRACE.get()))
                                    throw new IllegalStateException("wrong heating history " + thermalLog);
                                if (notes.successes() != (missed ? 0 : 1) || notes.failures() != (missed ? 1 : 0))
                                    throw new IllegalStateException("research " + notes);
                                if (missed ? !out.is(MxtItems.ALCHEMY_DREGS.get()) :
                                        !out.get(MxtDataComponents.PILL).pill().orElseThrow().is(Identifier.parse("cofire:air_reed"))
                                                || !out.get(MxtDataComponents.QUALITY).is(Identifier.parse("cofire:high")))
                                    throw new IllegalStateException("staged output " + out);
                            }
                        });
                    }
                    for (int duration : new int[]{40, 60, 67, 73, 74}) {
                        FakePlayer cook = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Cook" + duration));
                        cook.setPos(hot.getCenter().add(0, 1, 0));
                        ItemStack trial = testPot.copy();
                        // Independent temperature trials must not re-use the original paid batch.
                        trial.remove(CofireDataComponents.BATCH.get());
                        Workshop.begin(trial);
                        if (duration >= 73) {
                            ForgePlan vesselPlan = level.registryAccess().lookupOrThrow(CofireResourceKeys.FORGE_PLAN).getValue(Identifier.parse("cofire:iron"));
                            ItemStack forged = vesselPlan.make(new Forge(20, 6, 6, 0, 0, 8, 2, 2, false, true));
                            if (!forged.is(trial.getItem()) || !forged.get(MxtDataComponents.QUALITY).is(Identifier.parse("cofire:perfect")))
                                throw new IllegalStateException("perfect pot missing");
                            trial.applyComponents(forged.getComponentsPatch());
                        }
                        cook.setItemInHand(MAIN_HAND, trial);
                        UseOnContext hit = new UseOnContext(cook, MAIN_HAND, new BlockHitResult(hot.getCenter(), Direction.UP, hot, false));
                        cook.setShiftKeyDown(true);
                        trial.getItem().onItemUseFirst(trial, hit);
                        cook.setShiftKeyDown(false);
                        checks.add(elapsed -> {
                            if (elapsed > duration) return;
                            if (duration == 40 && elapsed == 30) {
                                cook.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
                                trial.getItem().inventoryTick(trial, level, cook, null);
                                cook.setItemInHand(MAIN_HAND, trial);
                            }
                            trial.getItem().inventoryTick(trial, level, cook, EquipmentSlot.MAINHAND);
                            if (elapsed == 20 || elapsed == duration && duration != 67 && duration != 74)
                                trial.getItem().onItemUseFirst(trial, hit);
                            int expected = elapsed >= (duration >= 73 ? 74 : 66) || duration == 40 && elapsed == 40 ? 5 :
                                    elapsed == duration && (duration == 60 || duration == 73) ? 4 : 3;
                            int actual = Workshop.inspect(trial).brewing();
                            if (actual != expected)
                                throw new IllegalStateException("controlled heat at " + elapsed + " expected " + expected + " got " + actual);
                            if (expected == 4) {
                                trial.getItem().onItemUseFirst(trial, new UseOnContext(cook, MAIN_HAND, new BlockHitResult(water.getCenter(), Direction.UP, water, false)));
                                ItemStack pill = cook.getOffhandItem();
                                if (!pill.get(MxtDataComponents.QUALITY).is(Identifier.parse(duration == 73 ? "cofire:middle" : "cofire:high"))
                                        || !pill.get(MxtDataComponents.PILL).pill().orElseThrow().is(Identifier.parse("cofire:air_reed")))
                                    throw new IllegalStateException("controlled condensation output");
                            }
                        });
                    }
                }
                if (attempt == 0) vent.accept(sites.getFirst(), 6);
                else if (attempt == 1) vent.accept(gold, 6);
                else press.accept(player, 5);
                if (Workshop.inspect(testPot).brewing() != (attempt == 0 ? 5 : 4))
                    throw new IllegalStateException("temperature window");
                testPot.getItem().onItemUseFirst(testPot, new UseOnContext(player, MAIN_HAND, new BlockHitResult(water.getCenter(), Direction.UP, water, false)));
                if (Workshop.inspect(testPot).brewing() != 0) throw new IllegalStateException("pot not emptied");
                if (attempt == 1 && !player.getOffhandItem().get(MxtDataComponents.PILL).pill().orElseThrow().is(Identifier.parse("cofire:air_reed")))
                    throw new IllegalStateException("drizzle cooled furnace failed");
                if (attempt == 0 && !player.getOffhandItem().is(MxtItems.ALCHEMY_DREGS.get()))
                    throw new IllegalStateException("overheat dregs");
            }
            ItemStack dose = player.getOffhandItem();
            if (inkPool.get(inkQi) != 0 || !dose.get(MxtDataComponents.QUALITY).is(Identifier.parse("cofire:high"))
                    || !dose.get(MxtDataComponents.PILL).pill().orElseThrow().is(Identifier.parse("cofire:air_reed"))
                    || PillService.check(player, dose).isEmpty())
                throw new IllegalStateException("air reed dose");
            player.setItemInHand(OFF_HAND, ItemStack.EMPTY);
            player.setItemInHand(MAIN_HAND, Items.AMETHYST_SHARD.getDefaultInstance());
            press.accept(player, 5);
            inkPool.set(inkQi, 10);
            press.accept(player, 5);
            press.accept(player, 5);
            if (inkPool.get(inkQi) != 5) throw new IllegalStateException("bond cost or replay");
            other.setItemInHand(MAIN_HAND, Items.QUARTZ.getDefaultInstance());
            press.accept(other, 5);
            other.setItemInHand(MAIN_HAND, Items.GLASS_BOTTLE.getDefaultInstance());
            press.accept(other, 5);
            if (!other.getMainHandItem().is(Items.GLASS_BOTTLE)) throw new IllegalStateException("foreign extraction");
            player.setItemInHand(MAIN_HAND, Items.QUARTZ.getDefaultInstance());
            press.accept(player, 5);
            player.setItemInHand(MAIN_HAND, Items.AMETHYST_SHARD.getDefaultInstance());
            press.accept(player, 5);
            if (inkPool.get(inkQi) != 0) throw new IllegalStateException("release and rebind");
            player.setItemInHand(MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE, 2));
            press.accept(player, 5);
            if (player.getMainHandItem().getCount() != 2) throw new IllegalStateException("stacked bottle");
            player.setItemInHand(MAIN_HAND, Items.GLASS_BOTTLE.getDefaultInstance());
            press.accept(player, 5);
            if (RainLamp.active(level, pos) != null || RainLamp.activeId(level, pos).isPresent() || !player.getMainHandItem().is(item("fire_vial")))
                throw new IllegalStateException("fire not transferred");
            Component label = player.getMainHandItem().get(DataComponents.ITEM_NAME);
            Flame rainSeed = Flame.lookupOrThrow(level.registryAccess(), Identifier.parse("cofire:rain"));
            if (label == null || !hasTranslation(label, "cofire.flame.vial_name")
                    || !hasTranslation(label, "flame.cofire.rain") || label.getStyle().getColor() == null
                    || label.getStyle().getColor().getValue() != rainSeed.color())
                throw new IllegalStateException("bottle label");
            vent.accept(sites.get(3), 6);
            if (!player.getMainHandItem().is(Items.GLASS_BOTTLE)) throw new IllegalStateException("glass lost");
            player.setItemInHand(MAIN_HAND, Items.CHARCOAL.getDefaultInstance());
            vent.accept(sites.get(3), 6);
            if (RainLamp.active(level, sites.get(3)).temperature() != 420)
                throw new IllegalStateException("wrong transplanted flame");
            if (!RainLamp.activeId(level, sites.get(3)).orElseThrow().equals(Identifier.parse("cofire:rain")))
                throw new IllegalStateException("wrong active flame id");
            player.setItemInHand(MAIN_HAND, repairPaper);
            player.setItemInHand(OFF_HAND, brush);
            player.setShiftKeyDown(true);
            click.accept(Blocks.CARTOGRAPHY_TABLE, 4);
            if (!(repairPaper.get(inkKey) instanceof InkState dryInk) || dryInk.scrapes() != 1 || dryInk.spent() != 2 || brush.getDamageValue() != 1)
                throw new IllegalStateException("dry scrape");
            player.setShiftKeyDown(false);
            player.setItemInHand(MAIN_HAND, testPot);
            inkPool.set(inkQi, 6);
            player.setItemInHand(OFF_HAND, Items.SUGAR_CANE.getDefaultInstance());
            click.accept(Blocks.CAMPFIRE, 5);
            click.accept(Blocks.CAMPFIRE, 5);
            player.setItemInHand(OFF_HAND, Items.DRIED_KELP.getDefaultInstance());
            click.accept(Blocks.CAMPFIRE, 5);
            player.setItemInHand(OFF_HAND, Items.SLIME_BALL.getDefaultInstance());
            click.accept(Blocks.CAMPFIRE, 5);
            double registeredHeat = AlchemyHeatService.maxTemperature(level, pos);
            player.setItemInHand(OFF_HAND, Items.CHARCOAL.getDefaultInstance());
            click.accept(Blocks.CAMPFIRE, 5);
            if (Workshop.inspect(testPot).brewing() != 4 ||
                    player.getOffhandItem().isEmpty() != (registeredHeat > 0 && registeredHeat < 380))
                throw new IllegalStateException("charcoal compensation " + registeredHeat);
            Item glass = item("optic_blank");
            DataComponentType<?> facet = BuiltInRegistries.DATA_COMPONENT_TYPE.getOptional(Identifier.parse("cofire:surface")).orElseThrow();
            for (String lens : List.of("shadeglass", "sonar", "waste")) {
                ArrayList<ItemStack> material = new ArrayList<>();
                material.add(Items.GLASS_PANE.getDefaultInstance());
                if (lens.equals("sonar")) {
                    material.add(item("ringing_iron").getDefaultInstance());
                    material.add(Items.COPPER_INGOT.getDefaultInstance());
                } else material.add(Items.PAPER.getDefaultInstance());
                CraftingInput input = CraftingInput.of(material.size(), 1, material);
                ItemStack blank = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow().value().assemble(input);
                if (!blank.is(glass)) throw new IllegalStateException("lens recipe");
                player.setItemInHand(MAIN_HAND, blank);
                inkPool.set(inkQi, 0);
                click.accept(Blocks.SMITHING_TABLE, 5);
                if (!player.getMainHandItem().is(glass)) throw new IllegalStateException("untouched mirror passed");
                player.setShiftKeyDown(true);
                if (lens.equals("waste")) click.accept(Blocks.GRINDSTONE, 6);
                else {
                    click.accept(Blocks.GRINDSTONE, 4);
                    if (!blank.has(facet)) throw new IllegalStateException("missing facets");
                    if (lens.equals("sonar")) click.accept(Blocks.GRINDSTONE, 6);
                    player.setShiftKeyDown(lens.equals("sonar"));
                    click.accept(Blocks.GRINDSTONE, 5);
                    player.setShiftKeyDown(false);
                    click.accept(Blocks.SMITHING_TABLE, 5);
                    if (!player.getMainHandItem().is(glass)) throw new IllegalStateException("free mirror");
                    inkPool.set(inkQi, 10);
                    click.accept(Blocks.SMITHING_TABLE, 5);
                    if (inkPool.get(inkQi) != (lens.equals("sonar") ? 2 : 6))
                        throw new IllegalStateException("wrong lens cost");
                }
                player.setShiftKeyDown(false);
                String output = lens.equals("waste") ? "glass_chip" : lens;
                if (!player.getMainHandItem().is(BuiltInRegistries.ITEM.getOptional(Identifier.parse("cofire:" + output)).orElseThrow()))
                    throw new IllegalStateException("wrong lens " + lens);
            }
        });
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static void tickForge(Level world, BlockPos pos, ForgeBench.Job job) {
        BlockState state = world.getBlockState(pos);
        BlockEntityTicker ticker = state.getTicker(world, job.getType());
        ticker.tick(world, pos, state, job);
    }

    @SuppressWarnings("unchecked")
    private static void coolHeld(ServerPlayer player) {
        ItemStack held = player.getMainHandItem();
        DataComponentType<Long> key = (DataComponentType<Long>) BuiltInRegistries.DATA_COMPONENT_TYPE.getOptional(Identifier.parse("cofire:cooling")).orElseThrow();
        if (!held.has(key)) throw new IllegalStateException("cooling not started");
        for (int i = 0; i < 15; i++) {
            held.set(key, player.level().getGameTime());
            held.getItem().inventoryTick(held, player.level(), player, EquipmentSlot.MAINHAND);
        }
        if (held.has(key) || Workshop.inspect(held).forge().orElseThrow().peak() != 20)
            throw new IllegalStateException("failed air cooling");
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void proof(ServerPlayer user, BlockPos at, boolean success) {
        ServerLevel world = user.level();
        RegistryAccess registry = world.registryAccess();
        Holder<Resource> qi = registry.lookupOrThrow(MxtResourceKeys.AURA).getOrThrow(ResourceKey.create(MxtResourceKeys.AURA, Identifier.parse("cofire:hearth"))).value().resource();
        ResourceHolderAttachment resources = user.getData(SaturnAttachments.RESOURCE_HOLDER);
        Block block = Block.byItem(make(world, "proof_stand", Items.OAK_SLAB, Items.IRON_CHAIN, Items.GLASS_BOTTLE).getItem());
        world.setBlockAndUpdate(at, block.defaultBlockState());
        ProofStand.Trial trial = (ProofStand.Trial) world.getBlockEntity(at);
        FakePlayer visitor = FakePlayerFactory.get(world, new GameProfile(UUID.randomUUID(), "Observer"));
        visitor.setPos(user.position());
        BiConsumer<ServerPlayer, Double> tap = (p, x) -> p.gameMode.useItemOn(p, world, p.getMainHandItem(), MAIN_HAND,
                new BlockHitResult(Vec3.atLowerCornerOf(at).add(x, 1, .5), Direction.UP, at, false));
        Forge shape = Workshop.inspect(user.getMainHandItem()).forge().orElseThrow();
        boolean repaired = ProofStand.repairs(user.getMainHandItem()) > 0;
        boolean clay = Identifier.parse("cofire:clay").equals(user.getMainHandItem().get(CofireDataComponents.PLAN.get()));
        int expected = clay ? 60 :
                shape.welded() ? (repaired ? 660 : 440) : (repaired ? 600 : 400);
        Workshop.begin(user.getMainHandItem());
        ItemStack duplicate = user.getMainHandItem().copy();
        Optional<UUID> batch = Workshop.inspect(user.getMainHandItem()).batch();
        tap.accept(user, .5);
        if (!user.getMainHandItem().isEmpty() || batch.isPresent() && !trial.inspect().batch().equals(batch))
            throw new IllegalStateException("stand load");
        tap.accept(user, .16);
        tap.accept(user, .16);
        tap.accept(visitor, .84);
        if (trial.sides() != 1) throw new IllegalStateException("foreign weight");
        tap.accept(user, .84);
        BlockEntityTicker ticker = block.defaultBlockState().getTicker(world, trial.getType());
        for (int i = 0; i < expected - 29; i++) ticker.tick(world, at, block.defaultBlockState(), trial);
        if (trial.studyBonus(user.getUUID(), world.getGameTime()) != 1 || trial.studyBonus(visitor.getUUID(), world.getGameTime()) != 0)
            throw new IllegalStateException("trial credit");
        CompoundTag saved = trial.saveWithFullMetadata(registry);
        world.removeBlockEntity(at);
        trial = (ProofStand.Trial) BlockEntity.loadStatic(at, block.defaultBlockState(), saved, registry);
        world.setBlockEntity(trial);
        for (int i = 0; i < 28; i++) ticker.tick(world, at, block.defaultBlockState(), trial);
        tap.accept(user, .5);
        if (trial.duration() != expected || trial.elapsed() != expected - 1 || !user.getMainHandItem().isEmpty())
            throw new IllegalStateException("early claim");
        ticker.tick(world, at, block.defaultBlockState(), trial);
        tap.accept(visitor, .5);
        if (!visitor.getMainHandItem().isEmpty()) throw new IllegalStateException("foreign stand claim");
        if (success) {
            resources.set(qi, 17);
            tap.accept(user, .5);
            if (!user.getMainHandItem().isEmpty() || resources.get(qi) != 17 || trial.elapsed() != expected)
                throw new IllegalStateException("failed charge lost proof");
        }
        if (trial.studyBonus(user.getUUID(), world.getGameTime()) != 0)
            throw new IllegalStateException("finished trial credit");
        resources.set(qi, 20);
        boolean proxy = success && repaired && shape.welded() && user.getGameProfile().name().equals("FileTest");
        if (proxy) {
            world.addNewPlayer(visitor);
            ItemStack paper = new ItemStack(Items.PAPER);
            paper.set(DataComponents.CUSTOM_NAME, Component.literal("Observer"));
            user.setItemInHand(MAIN_HAND, paper);
            tap.accept(user, .5);
            tap.accept(visitor, .5);
            if (!visitor.getMainHandItem().isEmpty()) throw new IllegalStateException("offline smith");
            Runnable rollback = AlchemyExpansionTests.snapshotStation(world, at);
            user.setItemInHand(MAIN_HAND, new ItemStack(Items.PAPER));
            tap.accept(user, .5);
            user.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
            rollback.run();
            trial = (ProofStand.Trial) world.getBlockEntity(at);
            world.addNewPlayer(user);
            tap.accept(visitor, .5);
            if (!visitor.getMainHandItem().isEmpty()) throw new IllegalStateException("revoked trial");
            user.setItemInHand(MAIN_HAND, paper);
            tap.accept(user, .5);
            user.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
            CompoundTag assigned = trial.saveWithFullMetadata(registry);
            user.gameMode.useItemOn(user, world, user.getMainHandItem(), MAIN_HAND,
                    new BlockHitResult(at.getCenter().add(0, 0, .5), Direction.SOUTH, at, false));
            if (user.getMainHandItem().isEmpty() || !Workshop.settled(world, duplicate) || Workshop.settled(world, user.getMainHandItem()))
                throw new IllegalStateException("assigned trial withdrawal");
            world.removeBlockEntity(at);
            trial = (ProofStand.Trial) BlockEntity.loadStatic(at, block.defaultBlockState(), assigned, registry);
            world.setBlockEntity(trial);
            tap.accept(visitor, .5);
            if (!visitor.getMainHandItem().isEmpty() || resources.get(qi) != 20 || trial.inspect().batch().isPresent())
                throw new IllegalStateException("withdrawn trial replay");
            duplicate = user.getMainHandItem().copy();
            tap.accept(user, .5);
            tap.accept(user, .16);
            tap.accept(user, .84);
            for (int i = 0; i < expected; i++) ticker.tick(world, at, block.defaultBlockState(), trial);
            user.setItemInHand(MAIN_HAND, paper);
            tap.accept(user, .5);
            user.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
            saved = trial.saveWithFullMetadata(registry);
            world.removeBlockEntity(at);
            trial = (ProofStand.Trial) BlockEntity.loadStatic(at, block.defaultBlockState(), saved, registry);
            world.setBlockEntity(trial);
            resources.set(qi, 17);
            tap.accept(visitor, .5);
            if (!visitor.getMainHandItem().isEmpty() || resources.get(qi) != 17)
                throw new IllegalStateException("trial proxy shortfall");
            resources.set(qi, 20);
            FormationWorldAttachment guard = world.getData(MxtAttachments.FORMATION_WORLD);
            if (!guard.put(at.east(5), WardTests.protection()))
                throw new IllegalStateException("trial protection setup");
            try {
                tap.accept(visitor, .5);
                if (!visitor.getMainHandItem().isEmpty() || resources.get(qi) != 20 || trial.elapsed() != expected)
                    throw new IllegalStateException("protected trial charged");
            } finally {
                guard.remove(at.east(5));
            }
            tap.accept(visitor, .5);
            user.setItemInHand(MAIN_HAND, visitor.getMainHandItem());
            visitor.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
            world.removePlayerImmediately(visitor, Entity.RemovalReason.DISCARDED);
        } else tap.accept(user, .5);
        if (user.getMainHandItem().isEmpty() || resources.get(qi) != (success ? 2 : 20) || trial.inspect().batch().isPresent())
            throw new IllegalStateException("stand debit " + user.getMainHandItem() + " " + resources.get(qi));
        if (success) {
            ItemStack output = user.getMainHandItem();
            user.setItemInHand(MAIN_HAND, duplicate);
            tap.accept(user, .5);
            if (user.getMainHandItem() != duplicate || trial.inspect().batch().isPresent())
                throw new IllegalStateException("duplicate entered stand");
            user.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
            world.removeBlockEntity(at);
            ProofStand.Trial stale = (ProofStand.Trial) BlockEntity.loadStatic(at, block.defaultBlockState(), saved, registry);
            world.setBlockEntity(stale);
            resources.set(qi, 20);
            tap.accept(user, .5);
            if (!user.getMainHandItem().isEmpty() || stale.inspect().batch().isPresent() || resources.get(qi) != 20)
                throw new IllegalStateException("duplicate stand payout");
            resources.set(qi, 2);
            user.setItemInHand(MAIN_HAND, output);
            if (proxy) world.removePlayerImmediately(user, Entity.RemovalReason.DISCARDED);
        }
        world.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
    }

    static boolean hasTranslation(Component message, String key) {
        if (message.getContents() instanceof TranslatableContents translated) {
            if (translated.getKey().equals(key)) return true;
            for (Object argument : translated.getArgs())
                if (argument instanceof Component child && hasTranslation(child, key)) return true;
        }
        return message.getSiblings().stream().anyMatch(child -> hasTranslation(child, key));
    }
}

