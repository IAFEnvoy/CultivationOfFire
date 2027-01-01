package com.iafenvoy.cofiretest;

import com.iafenvoy.cofire.crafting.InkState;
import com.iafenvoy.cofire.crafting.SplitFlow;
import com.iafenvoy.cofire.crafting.Workshop;
import com.iafenvoy.cofire.item.FieldRemedy;
import com.iafenvoy.cofire.item.PaperItem;
import com.iafenvoy.mxt.data.cultivation.RealmStage;
import com.iafenvoy.mxt.registry.MxtAttachments;
import com.iafenvoy.mxt.registry.MxtDataComponents;
import com.iafenvoy.mxt.registry.MxtResourceKeys;
import com.iafenvoy.saturn.data.resource.Resource;
import com.iafenvoy.saturn.registry.SaturnAttachments;
import com.mojang.authlib.GameProfile;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.ServerScoreboard;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.vehicle.boat.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.IntPredicate;

import static net.minecraft.world.InteractionHand.MAIN_HAND;
import static net.minecraft.world.InteractionHand.OFF_HAND;

final class CrossingTests {

    static void check(boolean ok, String message) {
        if (!ok) throw new IllegalStateException("crossing " + message);
    }

    static void stroke(ServerPlayer player, BlockPos table, int n) {
        Vec3 point = Vec3.atLowerCornerOf(table).add(n == 0 ? .96 : ((n - 1) % 3 + .5) / 3, 1, n == 0 ? .5 : ((n - 1) / 3 + .5) / 3);
        ItemStack held = player.getMainHandItem();
        held.getItem().onItemUseFirst(held, new UseOnContext(player, MAIN_HAND, new BlockHitResult(point, Direction.UP, table, false)));
    }

    private static void remedies(ServerLevel world, BlockPos at) {
        TestSession session = TestSession.scribe(world, at);
        ServerPlayer p = session.player();
        TestSession caller = TestSession.open(world, new GameProfile(UUID.randomUUID(), "Bell"));
        ServerPlayer ally = caller.player();
        ally.connection.markClientLoaded();
        ally.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        ServerScoreboard board = world.getScoreboard();
        PlayerTeam team = board.addPlayerTeam("rest" + UUID.randomUUID().toString().substring(0, 6));
        Boat boat = EntityType.OAK_BOAT.create(world, EntitySpawnReason.COMMAND);
        Identifier original = world.getNoiseBiome(at.getX() >> 2, at.getY() >> 2, at.getZ() >> 2).unwrapKey().orElseThrow().identifier();
        CommandSourceStack source = world.getServer().createCommandSourceStack().withLevel(world).withPosition(at.getCenter());
        Consumer<String> biome = id -> world.getServer().getCommands().performPrefixedCommand(source, "fillbiome ~ ~ ~ ~ ~ ~ " + id);
        BlockPos water = null;
        CompoundTag data = p.getPersistentData();
        Runnable tick = () -> FieldRemedy.onPlayerTickPost(new PlayerTickEvent.Post(p));
        IntPredicate dose = i -> {
            ItemStack stack = Tests.item("poultice_" + i).getDefaultInstance();
            p.setItemInHand(MAIN_HAND, stack);
            stack.getItem().use(world, p, MAIN_HAND);
            return stack.isEmpty();
        };
        try {
            world.addNewPlayer(p);
            board.addPlayerToTeam(p.getScoreboardName(), team);
            board.addPlayerToTeam(ally.getScoreboardName(), team);
            ally.setPos(at.east().getCenter());
            check(dose.test(3) && !dose.test(3), "rest dose");
            p.startSleeping(at);
            tick.run();
            FieldRemedy.noise(ally);
            check(p.isSleeping() && !data.contains("cofire:rest"), "first noise");
            FieldRemedy.noise(ally);
            check(!p.isSleeping() && dose.test(3), "second noise");
            p.startSleeping(at);
            tick.run();
            p.stopSleepInBed(true, true);
            tick.run();
            check(!data.contains("cofire:rest"), "natural wake");
            p.startSleeping(at);
            check(ally.hasLineOfSight(p), "blocked bed " + at + " " + world.getBlockState(at));
            ItemStack wake = Tests.item("poultice_7").getDefaultInstance();
            ally.setItemInHand(MAIN_HAND, wake);
            wake.getItem().interactLivingEntity(wake, ally, p, MAIN_HAND);
            check(!p.isSleeping() && wake.isEmpty(), "wake ally");

            FieldRemedy.dust(p);
            check(dose.test(5) && !dose.test(5), "rinse");
            p.hurtServer(world, world.damageSources().fall(), 5);
            check(dose.test(0) && !dose.test(0), "ankle");
            p.invulnerableTime = 0;
            Arrow arrow = EntityType.ARROW.create(world, EntitySpawnReason.COMMAND);
            p.hurtServer(world, world.damageSources().arrow(arrow, ally), 3);
            check(dose.test(6) && !dose.test(6), "cut");

            biome.accept("minecraft:frozen_river");
            water = BlockPos.findClosestMatch(at, 3, 2, pos -> world.isEmptyBlock(pos)
                    && world.getBiome(pos).value().coldEnoughToSnow(pos, world.getSeaLevel())).orElseThrow().immutable();
            world.setBlockAndUpdate(water, Blocks.WATER.defaultBlockState());
            boat.setPos(water.getCenter());
            world.addFreshEntity(boat);
            boat.tick();
            p.setPos(water.getCenter());
            p.tickCount = 20;
            check(boat.isInWater() && p.startRiding(boat, true, false), "cold boat");
            check(dose.test(2) && !dose.test(2), "warm dose");
            tick.run();
            check(!data.contains("cofire:warm"), "cold crossing");
            tick.run();
            check(dose.test(2) && data.contains("cofire:warm"), "same crossing");
            for (int i = 0; i < 2; i++) {
                p.stopRiding();
                tick.run();
                p.setPos(water.getCenter());
                check(p.startRiding(boat, true, false), "cold reboard");
                tick.run();
            }
            check(dose.test(2) && !data.contains("cofire:warm"), "treat cold");
        } finally {
            p.stopRiding();
            boat.discard();
            if (water != null) world.setBlockAndUpdate(water, Blocks.AIR.defaultBlockState());
            biome.accept(original.toString());
            board.removePlayerTeam(team);
            world.removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
            session.channel().finishAndReleaseAll();
            caller.channel().finishAndReleaseAll();
        }
    }

    static void run(GameTestHelper h) {
        SplitFlow.Trace.Light moving = SplitFlow.Trace.Light.MOVING;
        SplitFlow.Trace.Light blocked = SplitFlow.Trace.Light.BLOCKED;
        SplitFlow.Trace.Light none = SplitFlow.Trace.Light.NONE;
        SplitFlow.Trace pair = SplitFlow.read("541236|7896!").trace();
        check(pair.light(1, 1, 0) == moving && pair.light(2, 1, 4) == moving && pair.light(7, 1, 4) == moving, "fork beat");
        check(pair.light(5, 4, 19) == moving && pair.light(10, 4, 19) == moving && pair.light(11, 1, 20) == moving, "shared outlet");
        SplitFlow.Trace thin = SplitFlow.read("541236|7896^").trace();
        check(thin.light(10, 4, 20) == blocked && thin.light(11, 1, 20) == none, "thin mouth");
        SplitFlow.Trace uneven = SplitFlow.read("541236|786!").trace();
        check(uneven.light(9, 4, 16) == blocked && uneven.light(5, 1, 16) == moving && uneven.light(10, 1, 16) == none, "uneven merge");
        check(SplitFlow.read("541236|78J").trace().light(9, 4, 15) == blocked, "contact before outlet");
        SplitFlow.Trace wetTrace = SplitFlow.read("541236|78J6!").trace();
        check(wetTrace.light(9, 4, 15) == blocked && wetTrace.light(1, 4, 16) == blocked
                && wetTrace.light(1, 1, 19) == blocked && wetTrace.light(10, 1, 16) == none, "wet reverse");
        check(SplitFlow.read("541236|78B6!").trace().light(10, 1, 16) == moving, "dry bridge");
        VeinChecks.run(h);
        ServerLevel world = h.getLevel();
        BlockPos table = h.absolutePos(new BlockPos(2, 1, 2));
        Tests.room(world, table, Direction.EAST);
        world.setBlockAndUpdate(table.north().below(), Blocks.STONE.defaultBlockState());
        world.setBlockAndUpdate(table.north(), Blocks.WHITE_BANNER.defaultBlockState());
        check(PaperItem.screened(world, table), "banner");
        world.setBlockAndUpdate(table.north(), Blocks.AIR.defaultBlockState());
        check(!PaperItem.screened(world, table), "open");
        Holder.Reference<RealmStage> rank = world.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE)
                .getOrThrow(ResourceKey.create(MxtResourceKeys.REALM_STAGE, Identifier.parse("cofire:lianqi")));
        Holder<Resource> qi = rank.value().aura().value().resource();
        class Scribe extends FakePlayer {
            String preview, crossingHint;

            @Override
            public void sendSystemMessage(Component message) {
                if (message.getContents() instanceof TranslatableContents hint
                        && (hint.getKey().startsWith("cofire.paper.bridge_") || hint.getKey().startsWith("cofire.paper.layer_")))
                    this.crossingHint = hint.getKey() + Arrays.toString(hint.getArgs());
                if (message.getContents() instanceof TranslatableContents text
                        && text.getKey().startsWith("cofire.paper.") && (text.getKey().endsWith(".edges") || text.getKey().endsWith(".uniform")))
                    this.preview = Arrays.stream(text.getArgs()).map(arg -> {
                        if (arg instanceof Component c &&
                                c.getContents() instanceof TranslatableContents t)
                            return t.getKey().equals("cofire.paper.seconds") ? t.getArgs()[0].toString() : t.getKey();
                        return arg.toString();
                    }).toList().toString();
            }

            Scribe(String name, String prefix) {
                this(name, prefix, 40);
            }

            Scribe(String name, String prefix, int firstTicks) {
                this(name, prefix, firstTicks, "ink_paper");
            }

            Scribe(String name, String prefix, int firstTicks, String stock) {
                super(h.getLevel(), new GameProfile(UUID.randomUUID(), name));
                this.setPos(table.south().getCenter());
                this.getData(MxtAttachments.CULTIVATION).setRealmStage(rank);
                this.getData(SaturnAttachments.RESOURCE_HOLDER).set(qi, 10);
                this.setItemInHand(MAIN_HAND, Tests.item(stock).getDefaultInstance());
                this.setItemInHand(OFF_HAND, Tests.item("brush").getDefaultInstance());
                this.setShiftKeyDown(true);
                this.tap(5);
                this.setShiftKeyDown(false);
                check(Workshop.ink(this.getMainHandItem()).isEmpty(), "preview spent ink");
                for (char c : prefix.toCharArray()) this.tap(c - '0');
                if (firstTicks == 0) {
                    check(Workshop.ink(this.getMainHandItem()).map(state -> state.spent() == 0).orElse(true), "blocked stroke");
                    return;
                }
                InkState ink = Workshop.ink(this.getMainHandItem()).orElseThrow();
                check(ink.firstDry() == world.getGameTime() + firstTicks, "first dry " + name);
            }

            void tap(int n) {
                stroke(this, table, n);
            }

            void finish(boolean wet) {
                this.tap(5);
                this.tap(6);
                this.tap(0);
                ItemStack paper = this.getMainHandItem();
                String route = Workshop.inspect(paper).strokes();
                check(route.endsWith(wet ? "J6!" : "B6!"), "route " + route);
                check(SplitFlow.read(route).test() == (wet ? SplitFlow.State.SHORT : SplitFlow.State.PASS), "flow " + route);
                check(Workshop.ink(paper).orElseThrow().spent() == 11, "ink");
                this.setItemInHand(OFF_HAND, Tests.item("glass_sedge").getDefaultInstance());
                this.setShiftKeyDown(true);
                this.tap(5);
                this.setShiftKeyDown(false);
                check(Workshop.trial(paper).orElseThrow().design().isEmpty() == wet, "proof");
                Tests.seal(this, table.east());
                check(this.getData(SaturnAttachments.RESOURCE_HOLDER).get(qi) == (wet ? 10 : 5), "cost");
                check(this.getOffhandItem().isEmpty() != wet && this.getMainHandItem().isEmpty() != wet, "seal");
            }
        }
        Block lampBlock = BuiltInRegistries.BLOCK.getOptional(Identifier.parse("cofire:rain_lamp")).orElseThrow();
        IntegerProperty phase = (IntegerProperty) lampBlock.getStateDefinition().getProperty("phase");
        BlockState lit = lampBlock.defaultBlockState().setValue(phase, 5);
        BiConsumer<Direction, String> place = (side, seed) -> {
            BlockPos at = table.relative(side);
            world.setBlockAndUpdate(at, lit);
            CompoundTag tags = world.getBlockEntity(at).saveWithFullMetadata(world.registryAccess());
            tags.putString("seed", "cofire:" + seed);
            world.removeBlockEntity(at);
            world.setBlockEntity(Objects.requireNonNull(BlockEntity.loadStatic(at, lit, tags, world.registryAccess())));
        };
        Tests.room(world, table, Direction.SOUTH);
        place.accept(Direction.WEST, "tide");
        Scribe west = new Scribe("WestEdge", "5", 20, "ink_silk");
        check("[1, 4, 7, 0, cofire.paper.too_dry, 1, 1]".equals(west.preview), "west " + west.preview);
        float priorRain = world.getRainLevel(1);
        try {
            world.setRainLevel(1);
            check(world.isRainingAt(table.above()), "rain exposure");
            world.setBlockAndUpdate(table.west(), Blocks.AIR.defaultBlockState());
            place.accept(Direction.EAST, "tide");
            Scribe soaked = new Scribe("Soaked", "5", 0);
            for (boolean voyage : new boolean[]{false, true}) {
                TestSession session = TestSession.scribe(world, table);
                ServerPlayer writer = session.player();
                writer.getData(MxtAttachments.CULTIVATION).setRealmStage(rank);
                writer.getData(SaturnAttachments.RESOURCE_HOLDER).set(qi, 10);
                Boat boat = EntityType.OAK_BOAT.create(world, EntitySpawnReason.COMMAND);
                try {
                    boat.setPos(writer.position());
                    if (voyage) world.addFreshEntity(boat);
                    if (voyage) check(writer.startRiding(boat, true, false), "board");
                    ItemStack sheet = Tests.item("ink_paper").getDefaultInstance();
                    ItemStack brush = Tests.item("brush").getDefaultInstance();
                    writer.setItemInHand(OFF_HAND, sheet);
                    writer.setItemInHand(MAIN_HAND, Tests.item("poultice_4").getDefaultInstance());
                    writer.getMainHandItem().getItem().use(world, writer, MAIN_HAND);
                    check(writer.getMainHandItem().isEmpty(), "coat sheet");
                    writer.setItemInHand(MAIN_HAND, sheet);
                    writer.setItemInHand(OFF_HAND, brush);
                    writer.setShiftKeyDown(true);
                    stroke(writer, table, 5);
                    writer.setShiftKeyDown(false);
                    check(!writer.getPersistentData().contains("cofire:rain_route"), "preview started protection");
                    stroke(writer, table, 5);
                    String key = writer.getPersistentData().getStringOr("cofire:rain_route", "");
                    check(!key.isEmpty() && Workshop.ink(sheet).orElseThrow().spent() == 1, "protected stroke");
                    if (voyage) writer.stopRiding();
                    else world.setRainLevel(0);
                    FieldRemedy.onPlayerTickPost(new PlayerTickEvent.Post(writer));
                    check(!writer.getPersistentData().contains("cofire:rain_route"), "route not cleared");
                    world.setRainLevel(1);
                    if (voyage) check(writer.startRiding(boat, true, false), "reboard");
                    stroke(writer, table, 4);
                    check(Workshop.ink(sheet).orElseThrow().spent() == 1 && !writer.getPersistentData().contains("cofire:rain_route"),
                            "stale sheet renewed " + voyage);
                } finally {
                    writer.stopRiding();
                    boat.discard();
                    session.channel().finishAndReleaseAll();
                }
            }
            System.out.println("COFIRE_SHEET preview=free voyage=expired landRain=expired");
            check("[3, 6, 9, 3, 4, 4, cofire.paper.too_wet]".equals(soaked.preview), "soaked " + soaked.preview);
            Scribe east = new Scribe("EastEdge", "5", 80, "ink_silk");
            check("[3, 6, 9, 2, 3, 3, 4]".equals(east.preview), "east rain " + east.preview);
            for (int cell : new int[]{4, 1, 2, 3, 6}) {
                west.tap(cell);
                east.tap(cell);
            }
            InkState first = Workshop.ink(west.getMainHandItem()).orElseThrow();
            InkState second = Workshop.ink(east.getMainHandItem()).orElseThrow();
            check(first.moisture().equals(List.of(1, 3, 3, 3, 2, 2)) && second.moisture().equals(List.of(3, 3, 3, 3, 2, 2)),
                    "shared desk " + first + " / " + second);
            check(first.firstDry() == world.getGameTime() + 20 && second.firstDry() == world.getGameTime() + 80,
                    "shared desk first stroke");
            world.setBlockAndUpdate(table.west().below(), Blocks.STONE.defaultBlockState());
            world.setBlockAndUpdate(table.west(), Blocks.WHITE_BANNER.defaultBlockState());
            Scribe shielded = new Scribe("Screened", "54", 60, "ink_silk");
            check("[3, 6, 9, 2, 2, 3, 3]".equals(shielded.preview), "screened " + shielded.preview);
        } finally {
            world.setRainLevel(priorRain);
            world.setBlockAndUpdate(table.north(), Blocks.AIR.defaultBlockState());
            world.setBlockAndUpdate(table.south(), Blocks.AIR.defaultBlockState());
            Tests.room(world, table, Direction.EAST);
        }
        place.accept(Direction.NORTH, "tide");
        Scribe sample = new Scribe("NorthEdge", "541236");
        check("[1, 2, 3, 1, 1, 2, 2]".equals(sample.preview), "north preview " + sample.preview);
        InkState northInk = Workshop.ink(sample.getMainHandItem()).orElseThrow();
        check(northInk.moisture().equals(List.of(2, 2, 1, 1, 1, 2)), "north edge " + northInk);
        place.accept(Direction.SOUTH, "tide");
        Scribe lower = new Scribe("SouthEdge", "547896");
        check("[1, 2, 3, 7, 8, 9, 1, 1, 2, 2]".equals(lower.preview), "two sides " + lower.preview);
        check(Workshop.ink(lower.getMainHandItem()).orElseThrow().moisture().equals(List.of(2, 2, 1, 1, 1, 2)), "south edge");
        place.accept(Direction.SOUTH, "rain");
        Scribe overlap = new Scribe("TwoEdges", "541236", 20);
        check("[1, 1]".equals(overlap.preview), "full heat " + overlap.preview);
        check(Workshop.ink(overlap.getMainHandItem()).orElseThrow().moisture().equals(List.of(1, 1, 1, 1, 1, 1)), "overlap");
        world.setBlockAndUpdate(table.north(), Blocks.AIR.defaultBlockState());
        world.setBlockAndUpdate(table.south(), Blocks.AIR.defaultBlockState());
        sample.tap(4);
        check(Workshop.ink(sample.getMainHandItem()).orElseThrow().equals(northInk), "lift spent ink");
        sample.tap(7);
        check(Workshop.ink(sample.getMainHandItem()).orElseThrow().moisture().equals(List.of(2, 2, 1, 1, 1, 2, 2)), "stroke history");
        Scribe silk = new Scribe("LayerSilk", "541236478", 20, "ink_silk");
        check("cofire.paper.layer_ready[]".equals(silk.crossingHint), "upper layer available");
        silk.finish(false);
        check("cofire.paper.layer_cross[]".equals(silk.crossingHint), "immediate layer crossing");
        Scribe wet = new Scribe("WetJoin", "541236478");
        Scribe dry = new Scribe("DryCross", "541236478");
        Scribe mirror = new Scribe("Reverse", "547896412");
        check("cofire.paper.bridge_wait[2]".equals(wet.crossingHint), "wet crossing notice");
        Scribe late = new Scribe("LateBridge", "54123647");
        check(late.crossingHint == null, "premature bridge notice");
        h.runAfterDelay(40, () -> {
            late.tap(8);
            check("cofire.paper.bridge_ready[]".equals(late.crossingHint), "dry crossing notice");
        });
        h.runAfterDelay(39, () -> wet.finish(true));
        h.runAfterDelay(40, () -> dry.finish(false));
        h.runAfterDelay(41, () -> mirror.finish(false));
        h.runAfterDelay(164, () -> {
            wet.setShiftKeyDown(true);
            wet.tap(5);
            wet.setShiftKeyDown(false);
            check(Workshop.trial(wet.getMainHandItem()).orElseThrow().design().isEmpty(), "wet join persisted");
            for (Scribe s : List.of(mirror, dry, silk)) {
                Tests.collect(s, table.east());
                check(s.getMainHandItem().get(MxtDataComponents.TALISMAN).talisman().orElseThrow()
                        .is(Identifier.parse("cofire:survey")), "owner collection");
            }
            remedies(world, table.above(3));
            h.succeed();
        });
    }
}
