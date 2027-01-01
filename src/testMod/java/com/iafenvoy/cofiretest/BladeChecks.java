package com.iafenvoy.cofiretest;

import com.iafenvoy.cofire.formation.BladeArray;
import com.iafenvoy.cofire.registry.CofireAttachments;
import com.iafenvoy.mxt.registry.MxtAttachments;
import com.iafenvoy.mxt.registry.MxtResourceKeys;
import com.iafenvoy.mxt.runtime.formation.FormationInstance;
import com.iafenvoy.mxt.runtime.formation.FormationWorldAttachment;
import com.iafenvoy.mxt.runtime.formation.FormationWorldService;
import com.iafenvoy.mxt.runtime.formation.FormationWorldTicker;
import com.iafenvoy.mxt.runtime.friend.FriendCache;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.ServerScoreboard;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.scores.PlayerTeam;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.IntSupplier;

import static com.iafenvoy.cofiretest.Tests.item;
import static com.iafenvoy.cofiretest.WardTests.check;

final class BladeChecks {
    private static void craft(ServerPlayer player, String result, int count, String... parts) {
        List<ItemStack> stacks = Arrays.stream(parts).map(id -> id.startsWith("minecraft:")
                ? BuiltInRegistries.ITEM.getOptional(Identifier.parse(id)).orElseThrow()
                : item(id)).map(ItemStack::new).toList();
        CraftingInput input = CraftingInput.of(parts.length == 4 ? 2 : parts.length, parts.length == 4 ? 2 : 1, stacks);
        ServerLevel level = player.level();
        ItemStack output = level.getServer().getRecipeManager()
                .getRecipeFor(RecipeType.CRAFTING, input, level)
                .orElseThrow(() -> new AssertionError("Missing recipe for " + result)).value().assemble(input);
        check(output.is(item(result)) && output.getCount() == count, "blade recipe " + result + " gave " + output);
    }

    private static final List<String> parts = List.of("arr_base", "arr_plate", "arr_flag", "arr_eye", "cell");

    static List<BlockPos> setup(ServerPlayer p, BlockPos at) {
        ServerLevel level = p.level();
        Inventory inv = p.getInventory();
        inv.clearContent();
        p.setPos(at.south().above().getBottomCenter());
        p.setShiftKeyDown(true);
        p.getData(MxtAttachments.CULTIVATION).setRealmStage(level.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE)
                .get(Identifier.parse("cofire:jindan")).orElseThrow());
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-2, 0, -2), at.offset(2, 2, 2)))
            level.setBlockAndUpdate(pos, pos.getY() == at.getY() ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(at, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
        List<BlockPos> flags = List.of(at.west(2).above(), at.east(2).above(), at.south(2).above(), at.north(2).above());
        for (BlockPos flag : flags) level.setBlockAndUpdate(flag, Blocks.WHITE_BANNER.defaultBlockState());
        for (int i = 0; i < parts.size(); i++) inv.setItem(i, new ItemStack(item(parts.get(i)), i == 2 ? 4 : 1));
        return flags;
    }

    static BiConsumer<Integer, BlockPos> hits(ServerPlayer p) {
        Inventory inv = p.getInventory();
        ServerLevel level = p.level();
        return (index, pos) -> {
            inv.setSelectedSlot(index);
            p.gameMode.useItemOn(p, level, p.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(pos.getCenter(), Direction.UP, pos, false));
        };
    }

    static void unload(GameTestHelper helper, BlockPos at) {
        ServerLevel level = helper.getLevel();
        TestSession session = TestSession.scribe(level, at);
        UUID owner = session.player().getUUID();
        FormationWorldAttachment arrays = level.getData(MxtAttachments.FORMATION_WORLD);
        try {
            ServerPlayer p = session.player();
            List<BlockPos> flags = setup(p, at);
            BiConsumer<Integer, BlockPos> hit = hits(p);
            hit.accept(0, at);
            hit.accept(1, at);
            for (int index : new int[]{1, 0, 3, 2}) hit.accept(2, flags.get(index));
            hit.accept(3, at);
            hit.accept(4, at);
            check(arrays.get(at).isPresent() && BladeArray.entry(level, at) == Direction.EAST, "unload east gate");
        } finally {
            session.channel().finishAndReleaseAll();
        }
        helper.runAfterDelay(400, () -> check(!level.hasChunkAt(at) && arrays.get(at).isPresent() && BladeArray.entry(level, at) == Direction.EAST,
                "formation must remain dormant until reload"));
        helper.runAfterDelay(440, () -> {
            check(arrays.get(at).isEmpty() && !level.getData(CofireAttachments.BLADE_ENTRIES.get()).containsKey(Long.toString(at.asLong()))
                    && !level.getData(CofireAttachments.BLADE_RETURNS.get()).containsKey(owner), "expired formation after reload");
            check(level.getEntitiesOfClass(ItemEntity.class,
                    new AABB(at).inflate(3), e -> e.getItem().is(item("arr_plate"))).isEmpty(), "expired plate drop");
            System.out.println("COFIRE_BLADE_RELOAD expired without deferred refund");
        });
    }

    static void run(ServerPlayer p, BlockPos at) {
        craft(p, "resin", 1, "minecraft:resin_clump");
        craft(p, "timber", 1, "minecraft:oak_log", "resin");
        craft(p, "moon_silk", 1, "minecraft:string", "dry_rush", "minecraft:string");
        craft(p, "coil", 1, "char", "minecraft:copper_ingot");
        craft(p, "clay", 1, "herb_clay", "minecraft:clay_ball");
        craft(p, "arr_base", 1, "peg", "peg", "timber");
        craft(p, "arr_plate", 1, "coil", "ringing_iron", "clear_lens");
        craft(p, "arr_flag", 2, "peg", "moon_silk", "cord", "peg");
        ServerLevel level = p.level();
        Inventory inv = p.getInventory();
        List<BlockPos> flags = setup(p, at);
        BiConsumer<Integer, BlockPos> hit = hits(p);
        craft(p, "rough_4", 1, "ore_pole");
        inv.setItem(6, new ItemStack(item("rough_4"), 3));
        hit.accept(6, at);
        check(inv.getItem(6).getCount() == 3, "full array wasted marker");
        for (BlockPos foot : flags.subList(0, 2)) level.removeBlock(foot, false);
        hit.accept(6, at);
        hit.accept(6, at);
        check(inv.getItem(6).getCount() == 2 && level.isEmptyBlock(flags.getFirst()), "duplicate footing");
        level.setBlockAndUpdate(flags.getFirst(), Blocks.WHITE_BANNER.defaultBlockState());
        hit.accept(6, at);
        check(inv.getItem(6).getCount() == 1 && level.isEmptyBlock(flags.get(1)), "second footing");
        level.setBlockAndUpdate(flags.get(1), Blocks.WHITE_BANNER.defaultBlockState());
        inv.setItem(6, ItemStack.EMPTY);
        FormationWorldAttachment arrays = level.getData(MxtAttachments.FORMATION_WORLD);
        Runnable prepare = () -> {
            hit.accept(0, at);
            hit.accept(1, at);
            for (BlockPos flag : flags) hit.accept(2, flag);
            hit.accept(3, at);
        };
        hit.accept(0, at);
        hit.accept(1, at);
        hit.accept(2, flags.get(1));
        hit.accept(3, at);
        hit.accept(4, at);
        check(arrays.get(at).isEmpty(), "blade skipped flags");
        prepare.run();
        hit.accept(5, at);
        hit.accept(4, at);
        check(arrays.get(at).isEmpty() && inv.getItem(2).getCount() == 4, "blade cancel");
        prepare.run();
        NeoForge.EVENT_BUS.post(
                new PlayerEvent.PlayerChangedDimensionEvent(
                        p, Level.NETHER, level.dimension()));
        hit.accept(4, at);
        check(arrays.get(at).isEmpty() && inv.getItem(4).getCount() == 1, "blade dimension change");
        BlockPos leftSensor = at.south(3).west();
        BlockPos right = at.south(3).east();
        BlockState oldLeft = level.getBlockState(leftSensor);
        BlockState oldRight = level.getBlockState(right);
        level.setBlockAndUpdate(leftSensor, Blocks.CAULDRON.defaultBlockState());
        level.setBlockAndUpdate(right, Blocks.WATER_CAULDRON.defaultBlockState());
        hit.accept(0, at);
        hit.accept(1, at);
        for (BlockPos flag : flags) hit.accept(2, flag);
        hit.accept(3, leftSensor);
        class Observer extends FakePlayer {
            String reading;

            Observer() {
                super(p.level(), new GameProfile(UUID.randomUUID(), "OtherEye"));
                this.setPos(p.position());
                this.setShiftKeyDown(true);
                this.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item("arr_eye")));
            }

            @Override
            public void sendSystemMessage(Component message, boolean overlay) {
                if (message.getContents() instanceof TranslatableContents t
                        && t.getKey().startsWith("cofire.lens.")) this.reading = t.getKey();
            }

            void measure(BlockPos target) {
                this.gameMode.useItemOn(this, this.level(), this.getMainHandItem(), InteractionHand.MAIN_HAND,
                        new BlockHitResult(target.getCenter(), Direction.UP, target, false));
            }
        }
        Observer observer = new Observer();
        observer.measure(right);
        check("cofire.lens.mark".equals(observer.reading), "blade observer first " + observer.reading);
        hit.accept(3, at);
        hit.accept(4, at);
        check(arrays.get(at).isEmpty() && inv.getItem(4).getCount() == 1, "blade partial reading");
        hit.accept(3, right);
        observer.measure(leftSensor);
        check("cofire.lens.different".equals(observer.reading), "blade observer second " + observer.reading);
        hit.accept(3, at);
        hit.accept(3, right);
        hit.accept(4, at);
        check(arrays.get(at).isEmpty() && inv.getItem(3).getCount() == 1, "blade preview invalidated");
        hit.accept(3, leftSensor);
        hit.accept(3, at);
        level.setBlockAndUpdate(right, Blocks.CAULDRON.defaultBlockState());
        hit.accept(4, at);
        check(arrays.get(at).isEmpty() && inv.getItem(3).getCount() == 1 && inv.getItem(4).getCount() == 1, "blade changed reading");
        level.setBlockAndUpdate(right, Blocks.WATER_CAULDRON.defaultBlockState());
        hit.accept(4, at);
        check(arrays.get(at).isEmpty(), "blade stale preview");
        level.setBlockAndUpdate(leftSensor, Blocks.STONE.defaultBlockState());
        hit.accept(3, at);
        level.setBlockAndUpdate(leftSensor, Blocks.CAULDRON.defaultBlockState());
        hit.accept(4, at);
        check(arrays.get(at).isEmpty(), "blade missing sensor");
        hit.accept(3, at);
        inv.getItem(2).shrink(1);
        hit.accept(4, at);
        check(arrays.get(at).isEmpty() && inv.getItem(3).getCount() == 1, "blade missing flag");
        inv.setItem(5, new ItemStack(item("arr_flag")));
        hit.accept(4, at);
        check(arrays.get(at).filter(a -> a.formation().equals(Identifier.parse("cofire:blade"))).isPresent(), "blade raising");
        ServerScoreboard board = level.getScoreboard();
        PlayerTeam team = board.addPlayerTeam("blade" + UUID.randomUUID().toString().substring(0, 6));
        Zombie foe = EntityType.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
        try {
            foe.setPos(at.above().getCenter());
            check(level.addFreshEntity(foe), "spawn hostile");
            // This synthetic player has no login event. Unknown relations stay protected.
            check(!BladeArray.activeTargets(level, at).contains(foe), "unknown owner");
            FriendCache.refresh(p);
            board.addPlayerToTeam(p.getScoreboardName(), team);
            check(BladeArray.activeTargets(level, at).contains(foe), "enemy before joining");
            board.addPlayerToTeam(foe.getScoreboardName(), team);
            check(!BladeArray.activeTargets(level, at).contains(foe), "ally immune");
            board.removePlayerFromTeam(foe.getScoreboardName());
            check(BladeArray.activeTargets(level, at).contains(foe), "enemy after leaving");
            long start = arrays.get(at).orElseThrow().activatedAt();
            float health = foe.getHealth();
            for (int age = 1; age < 40; age++)
                FormationWorldTicker.dispatchScheduled(level, start + age);
            check(foe.getHealth() == health, "early blade strike");
            FormationWorldTicker.dispatchScheduled(level, start + 40);
            check(foe.getHealth() < health, "missing blade strike at 40");
        } finally {
            foe.discard();
            board.removePlayerTeam(team);
        }
        for (String part : parts) check(inv.countItem(item(part)) == 0, "blade payment " + part);
        hit.accept(6, at);
        check(arrays.get(at).isEmpty(), "blade teardown");
        // The synthetic owner is absent from the online player list. The plate falls at the center.
        IntSupplier plates = () -> level.getEntitiesOfClass(ItemEntity.class,
                        new AABB(at.above()).inflate(1), e -> e.getItem().is(item("arr_plate")))
                .stream().mapToInt(e -> e.getItem().getCount()).sum();
        check(plates.getAsInt() == 1, "offline disc return");
        hit.accept(6, at);
        level.setBlockAndUpdate(leftSensor, oldLeft);
        level.setBlockAndUpdate(right, oldRight);
        check(plates.getAsInt() == 1 && inv.countItem(item("arr_plate")) == 0 && inv.countItem(item("arr_eye")) == 0, "blade duplicate");
        for (Direction gate : List.of(Direction.NORTH, Direction.SOUTH, Direction.EAST)) {
            for (int i = 0; i < parts.size(); i++) inv.setItem(i, new ItemStack(item(parts.get(i)), i == 2 ? 4 : 1));
            hit.accept(0, at);
            hit.accept(1, at);
            Direction left = switch (gate) {
                case NORTH -> Direction.WEST;
                case SOUTH -> Direction.EAST;
                default -> Direction.NORTH;
            };
            for (Direction dir : List.of(gate, gate, gate.getOpposite(), left, left.getOpposite()))
                hit.accept(2, at.relative(dir, 2).above());
            hit.accept(3, at);
            hit.accept(4, at);
            check(arrays.get(at).isPresent() && BladeArray.entry(level, at) == gate, "rotated gate " + gate);
            long raised = arrays.get(at).orElseThrow().activatedAt();
            if (gate == Direction.NORTH) {
                BlockPos obstruction = at.above(2);
                level.setBlockAndUpdate(obstruction, Blocks.STONE.defaultBlockState());
                try {
                    FormationWorldTicker.dispatchScheduled(level, raised + 1);
                    check(arrays.get(at).isEmpty(), "blade obstruction on first tick");
                } finally {
                    level.removeBlock(obstruction, false);
                }
            } else if (gate == Direction.EAST) {
                FormationWorldTicker.dispatchScheduled(level, raised + 119);
                check(arrays.get(at).isPresent(), "early blade expiry");
                FormationWorldTicker.dispatchScheduled(level, raised + 120);
            } else hit.accept(6, at);
            check(arrays.get(at).isEmpty() && BladeArray.entry(level, at) == Direction.WEST, "gate cleared");
        }
        // Relocate two paid instances into absent chunks without requesting tickets.
        for (int n = 1; n <= 2; n++) {
            for (int i = 0; i < parts.size(); i++) inv.setItem(i, new ItemStack(item(parts.get(i)), i == 2 ? 4 : 1));
            prepare.run();
            hit.accept(4, at);
            FormationInstance active = arrays.remove(at).orElseThrow();
            BlockPos far = at.offset(4096 * n, 0, 0);
            check(!level.hasChunkAt(far) && arrays.put(far, active), "deferred fixture");
            check(FormationWorldService.deactivate(level, far), "unloaded teardown");
            check(!FormationWorldService.deactivate(level, far)
                    && !level.hasChunkAt(far), "no duplicate or forced load");
        }
        int ticks = p.tickCount;
        p.tickCount = 20;
        Runnable deliver = () -> NeoForge.EVENT_BUS.post(
                new PlayerTickEvent.Post(p));
        ArrayList<ItemStack> saved = new ArrayList<>();
        for (int i = 0; i < 36; i++) {
            saved.add(inv.getItem(i));
            inv.setItem(i, new ItemStack(Items.STONE, 64));
        }
        try {
            ReturnChecks.roundTrip(p, () -> {
                deliver.run();
                check(inv.countItem(item("arr_plate")) == 0, "full pack");
                inv.setItem(0, ItemStack.EMPTY);
                deliver.run();
                check(inv.countItem(item("arr_plate")) == 1, "first deferred plate");
                inv.setItem(1, ItemStack.EMPTY);
                deliver.run();
                deliver.run();
                check(inv.countItem(item("arr_plate")) == 2, "exact deferred count");
            });
        } finally {
            p.tickCount = ticks;
            for (int i = 0; i < 36; i++) inv.setItem(i, saved.get(i));
        }
        p.setShiftKeyDown(false);
    }
}
