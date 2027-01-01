package com.iafenvoy.cofiretest;

import com.iafenvoy.cofire.crafting.Workshop;
import com.iafenvoy.cofire.item.KeelStone;
import com.iafenvoy.cofire.item.PlumbLine;
import com.iafenvoy.cofire.item.RouteBuoy;
import com.iafenvoy.cofire.item.SoundingPole;
import com.iafenvoy.mxt.data.cultivation.RealmStage;
import com.iafenvoy.mxt.registry.MxtAttachments;
import com.iafenvoy.mxt.registry.MxtDataComponents;
import com.iafenvoy.mxt.registry.MxtResourceKeys;
import com.iafenvoy.saturn.attachment.ResourceHolderAttachment;
import com.iafenvoy.saturn.data.resource.Resource;
import com.iafenvoy.saturn.registry.SaturnAttachments;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.Codec;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.ServerScoreboard;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.vehicle.boat.Boat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.List;
import java.util.UUID;

final class PoleTests {

    static void check(boolean ok, String reason) {
        if (!ok) throw new IllegalStateException("pole " + reason);
    }

    static void later(GameTestHelper h, long tick, Runnable task) {
        h.runAfterDelay(tick, () -> {
            try {
                task.run();
            } catch (RuntimeException ex) {
                throw new IllegalStateException("pole tick " + tick + " " + ex, ex);
            }
        });
    }

    static void run(GameTestHelper helper) {
        ServerLevel world = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        BlockPos pool = pos.east();
        world.setBlockAndUpdate(pos, Blocks.FLETCHING_TABLE.defaultBlockState());
        world.setBlockAndUpdate(pool, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        ItemStack peg = Tests.make(world, "peg", Items.STICK, Items.IRON_NUGGET);
        Item cord = BuiltInRegistries.ITEM.getOptional(Identifier.parse("cofire:cord")).orElseThrow();
        CraftingInput input = CraftingInput.of(2, 1, List.of(Items.STRING.getDefaultInstance(), Items.KELP.getDefaultInstance()));
        ItemStack pair = world.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, world).orElseThrow().value().assemble(input);
        check(pair.is(cord) && pair.getCount() == 2, "cord pair");
        ItemStack blank = Tests.make(world, "pole_blank", peg.getItem(), cord, cord);
        InteractionHand hand = InteractionHand.MAIN_HAND;
        class Worker extends FakePlayer {
            boolean watching;

            @Override
            public boolean isSpectator() {
                return this.watching || super.isSpectator();
            }

            Worker(String name) {
                super(helper.getLevel(), new GameProfile(UUID.randomUUID(), name));
                this.setPos(pos.south(2).getCenter());
                this.setItemInHand(hand, blank.copy());
            }

            void tap(boolean water, double dx, double dz, boolean shift) {
                this.setShiftKeyDown(shift);
                BlockPos at = water ? pool : pos;
                BlockHitResult hit = new BlockHitResult(at.getCenter().add(dx, .5, dz), Direction.UP, at, false);
                ItemStack held = this.getMainHandItem();
                held.getItem().onItemUseFirst(held, new UseOnContext(this, hand, hit));
            }

            void bench(double x, double z) {
                this.tap(false, x, z, false);
            }

            void test(boolean load) {
                this.tap(true, 0, 0, load);
            }

            SoundingPole.Rig rig() {
                return SoundingPole.inspect(this.getMainHandItem());
            }
        }
        Worker buoy = new Worker("BuoyMaker");
        Worker friend = new Worker("Mate");
        Worker visitor = new Worker("Visitor");
        Item paper = BuiltInRegistries.ITEM.getOptional(Identifier.parse("cofire:reed_paper")).orElseThrow();
        Item pigment = BuiltInRegistries.ITEM.getOptional(Identifier.parse("cofire:cinnabar")).orElseThrow();
        buoy.setItemInHand(hand, Tests.make(world, "buoy_blank", paper, pigment, cord));
        Holder.Reference<RealmStage> rank = world.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE)
                .getOrThrow(ResourceKey.create(MxtResourceKeys.REALM_STAGE, Identifier.parse("cofire:lianqi")));
        buoy.getData(MxtAttachments.CULTIVATION).setRealmStage(rank);
        Holder<Resource> mana = rank.value().aura().value().resource();
        ResourceHolderAttachment budget = buoy.getData(SaturnAttachments.RESOURCE_HOLDER);
        budget.set(mana, 20);
        buoy.bench(0, 0);
        check(budget.get(mana) == 16 && buoy.rig().ready() == world.getGameTime() + 360, "buoy start");
        Worker mason = new Worker("KeelMaker");
        ItemStack hide = Tests.make(world, "lining_hide", Items.LEATHER, cord);
        Item iron = BuiltInRegistries.ITEM.getOptional(Identifier.parse("cofire:ringing_iron")).orElseThrow();
        mason.setItemInHand(hand, Tests.make(world, "keel_blank", iron, hide.getItem(), peg.getItem()));
        Holder.Reference<RealmStage> foundation = world.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE)
                .getOrThrow(ResourceKey.create(MxtResourceKeys.REALM_STAGE, Identifier.parse("cofire:zhuji")));
        mason.getData(MxtAttachments.CULTIVATION).setRealmStage(foundation);
        ResourceHolderAttachment purse = mason.getData(SaturnAttachments.RESOURCE_HOLDER);
        purse.set(mana, 24);
        mason.bench(0, 0);
        check(purse.get(mana) == 16 && mason.rig().ready() == world.getGameTime() + 510, "keel cost");
        later(helper, 511, () -> {
            for (int i = 0; i < 3; i++) {
                mason.bench(-.3, 0);
                mason.bench(.3, 0);
            }
            mason.bench(0, -.3);
        });
        later(helper, 1362, () -> mason.test(false));
        // A detached ServerPlayer can mount. FakePlayer refuses riding and a vanilla mock login lacks mod handshakes.
        TestSession session = TestSession.open(world, new GameProfile(UUID.randomUUID(), "Sailor"));
        ServerPlayer sailor = session.player();
        EmbeddedChannel channel = session.channel();
        ResourceHolderAttachment funds = sailor.getData(SaturnAttachments.RESOURCE_HOLDER);
        BlockPos lake = helper.absolutePos(new BlockPos(2, 1, 2));
        Boat boat = EntityType.OAK_BOAT.create(world, EntitySpawnReason.COMMAND);
        Runnable click = () -> CommonHooks.onInteractEntityAt(sailor, boat, Vec3.ZERO, hand);
        later(helper, 1704, () -> {
            mason.test(true);
            sailor.setItemInHand(hand, mason.getMainHandItem().copy());
            mason.setItemInHand(hand, ItemStack.EMPTY);
            sailor.getData(MxtAttachments.CULTIVATION).setRealmStage(foundation);
            funds.set(mana, 16);
            check(sailor.getMainHandItem().getItem() instanceof KeelStone, "keel product");
            sailor.setShiftKeyDown(false);
            for (int x = -2; x <= 2; x++)
                for (int z = -2; z <= 2; z++) {
                    BlockPos at = lake.offset(x, 0, z);
                    world.setBlockAndUpdate(at.below(), Blocks.STONE.defaultBlockState());
                    world.setBlockAndUpdate(at, Math.max(Math.abs(x), Math.abs(z)) == 2 ? Blocks.STONE.defaultBlockState() : Blocks.WATER.defaultBlockState());
                }
            world.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            world.setBlockAndUpdate(pool, Blocks.AIR.defaultBlockState());
            boat.setPos(lake.getCenter().add(0, .1, 0));
            world.addFreshEntity(boat);
        });
        double[] originX = new double[1];
        later(helper, 1720, () -> {
            sailor.setPos(boat.position().add(0, 0, 1.7));
            check(boat.isInWater(), "boat not afloat");
            click.run();
            check(funds.get(mana) == 16 && !KeelStone.isMoored(boat), "unregistered");
            BlockPos under = boat.blockPosition();
            if (world.getBlockState(under).isAir()) under = under.below();
            BlockState floor = world.getBlockState(under.below());
            BlockState bottom = world.getBlockState(under.below(2));
            world.setBlock(under.below(2), Blocks.STONE.defaultBlockState(), 2);
            world.setBlock(under.below(), Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 3), 2);
            check(sailor.startRiding(boat, true, false), "board");
            check(SoundingPole.depth(sailor) == 2, "boat center over current");
            world.setBlock(under.below(), floor, 2);
            world.setBlock(under.below(2), bottom, 2);
            sailor.getMainHandItem().getItem().use(world, sailor, hand);
            click.run();
            check(funds.get(mana) == 16, "occupied");
            sailor.stopRiding();
            sailor.setPos(boat.position().add(0, 0, 1.7));
            check(SoundingPole.depth(sailor) == 0, "shore after dismount");
            mason.setItemInHand(hand, sailor.getMainHandItem().copy());
            mason.setPos(sailor.position());
            CommonHooks.onInteractEntityAt(mason, boat, Vec3.ZERO, hand);
            check(purse.get(mana) == 16 && !KeelStone.isMoored(boat), "foreign pilot");
            mason.setItemInHand(hand, ItemStack.EMPTY);
            sailor.getData(MxtAttachments.CULTIVATION).setRealmStage(rank);
            click.run();
            check(funds.get(mana) == 16 && !KeelStone.isMoored(boat), "realm required");
            sailor.getData(MxtAttachments.CULTIVATION).setRealmStage(foundation);
            boat.setDeltaMovement(.2, 0, 0);
            click.run();
            check(funds.get(mana) == 16, "moving");
            boat.setDeltaMovement(.05, 0, 0);
            funds.set(mana, 7);
            click.run();
            check(funds.get(mana) == 7 && !KeelStone.isMoored(boat), "short of mana");
            funds.set(mana, 16);
            click.run();
            click.run();
            check(funds.get(mana) == 8 && KeelStone.isMoored(boat), "moor once");
            originX[0] = boat.getX();
            for (int x = 0; x <= 1; x++)
                for (int z = -1; z <= 1; z++)
                    world.setBlock(lake.offset(x, 0, z), Blocks.WATER.defaultBlockState()
                            .setValue(LiquidBlock.LEVEL, x + 1), 2);
            check(world.getFluidState(lake).getFlow(world, lake).x > .5, "eastward current");
            boat.setDeltaMovement(.07, 0, .04);
            boat.setPaddleState(true, true);
        });
        later(helper, 1722, () -> check(boat.getDeltaMovement().horizontalDistanceSqr() < .00001 && KeelStone.isMoored(boat), "stop drift " + boat.position() + " vel " + boat.getDeltaMovement() + " wet " + boat.isInWater() + " active " + KeelStone.isMoored(boat) + " lake " + lake));
        later(helper, 1770, () -> {
            check(world.getFluidState(lake).getFlow(world, lake).x > .5, "current sustained");
            check(Math.abs(boat.getX() - originX[0]) < .01, "drift " + (boat.getX() - originX[0]));
        });
        later(helper, 1839, () -> check(KeelStone.isMoored(boat), "last mooring tick"));
        later(helper, 1840, () -> {
            check(!KeelStone.isMoored(boat), "mooring timeout");
            click.run();
            check(funds.get(mana) == 8 && !KeelStone.isMoored(boat), "cooldown after expiry");
            sailor.getCooldowns().removeCooldown(sailor.getCooldowns().getCooldownGroup(sailor.getMainHandItem()));
            click.run();
            check(KeelStone.isMoored(boat), "second mooring");
            check(sailor.startRiding(boat, true, false) && !KeelStone.isMoored(boat), "release on boarding");
            sailor.stopRiding();
            boat.discard();
            world.setBlockAndUpdate(pos, Blocks.FLETCHING_TABLE.defaultBlockState());
            channel.finishAndReleaseAll();
        });
        Worker patched = new Worker("Patch");
        Worker broken = new Worker("Broken");
        for (Worker w : List.of(patched, broken)) {
            w.getData(MxtAttachments.CULTIVATION).setRealmStage(rank);
            w.getData(SaturnAttachments.RESOURCE_HOLDER).set(mana, 10);
            w.setItemInHand(hand, Tests.make(world, "buoy_blank", paper, pigment, cord));
            w.bench(0, 0);
        }
        later(helper, 361, () -> {
            for (int i = 0; i < 2; i++) {
                patched.bench(-.3, 0);
                patched.bench(.3, 0);
            }
            patched.bench(.3, 0);
            for (int i = 0; i < 3; i++) broken.bench(-.3, 0);
            for (int i = 0; i < 2; i++) {
                buoy.bench(-.3, 0);
                buoy.bench(.3, 0);
            }
        });
        later(helper, 963, () -> {
            buoy.test(false);
            check(buoy.rig().phase() == 3, "buoy empty load");
        });
        later(helper, 963, () -> {
            broken.test(false);
            check(broken.getMainHandItem().is(BuiltInRegistries.ITEM.getOptional(Identifier.parse("cofire:buoy_frame")).orElseThrow()), "broken frame");
            Tests.make(world, "buoy_blank", paper, cord, broken.getMainHandItem().getItem());
            patched.test(false);
            check(patched.rig().fixes() == 1, "buoy repair");
            patched.tap(false, .3, 0, true);
        });
        later(helper, 1085, () -> patched.test(false));
        later(helper, 1327, () -> {
            patched.test(true);
            ItemStack out = patched.getMainHandItem();
            check(out.getMaxDamage() == 12 && out.get(MxtDataComponents.QUALITY)
                    .is(Identifier.parse("cofire:high")), "repaired quality");
        });
        ServerScoreboard board = world.getScoreboard();
        PlayerTeam team = board.addPlayerTeam("buoy" + UUID.randomUUID().toString().substring(0, 6));
        later(helper, 1205, () -> {
            buoy.test(true);
            ItemStack result = buoy.getMainHandItem();
            check(result.getItem() instanceof RouteBuoy && result.getMaxDamage() == 13
                    && result.get(MxtDataComponents.QUALITY).is(Identifier.parse("cofire:perfect")), "buoy product");
            buoy.tap(false, 0, 0, true);
            check(budget.get(mana) == 16 && result.getDamageValue() == 0, "team required");
            board.addPlayerToTeam(buoy.getScoreboardName(), team);
            board.addPlayerToTeam(friend.getScoreboardName(), team);
            budget.set(mana, 3);
            buoy.tap(false, 0, 0, true);
            check(budget.get(mana) == 3 && result.getDamageValue() == 0, "insufficient aura");
            budget.set(mana, 16);
            buoy.tap(false, 0, 0, false);
            check(budget.get(mana) == 16, "plain click");
            buoy.tap(false, 0, 0, true);
            buoy.tap(false, 0, 0, true);
            check(budget.get(mana) == 12 && result.getDamageValue() == 1, "buoy once");
            check(RouteBuoy.visibleTo(buoy, friend) && !RouteBuoy.visibleTo(buoy, visitor), "team visibility");
            friend.watching = true;
            check(!RouteBuoy.visibleTo(buoy, friend), "spectator hidden");
            friend.watching = false;
            friend.setPos(pos.getCenter().add(32, .62, 0));
            check(RouteBuoy.visibleTo(buoy, friend), "32 boundary");
            friend.setPos(friend.position().add(.1, 0, 0));
            check(!RouteBuoy.visibleTo(buoy, friend), "range");
            friend.setPos(buoy.position());
            board.removePlayerFromTeam(friend.getScoreboardName());
            check(!RouteBuoy.visibleTo(buoy, friend), "departed");
            board.addPlayerToTeam(friend.getScoreboardName(), team);
        });
        later(helper, 2404, () -> check(RouteBuoy.visibleTo(buoy, friend), "last tick"));
        later(helper, 2405, () -> {
            check(!RouteBuoy.visibleTo(buoy, friend), "expiry");
            buoy.getCooldowns().removeCooldown(buoy.getCooldowns().getCooldownGroup(buoy.getMainHandItem()));
            buoy.tap(false, 0, 0, true);
            check(RouteBuoy.visibleTo(buoy, friend), "reuse");
            ItemStack original = buoy.getMainHandItem();
            buoy.setItemInHand(hand, ItemStack.EMPTY);
            NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(buoy));
            buoy.setItemInHand(hand, original);
            check(!RouteBuoy.visibleTo(buoy, friend), "no reappearance");
            Identifier group = buoy.getCooldowns().getCooldownGroup(original);
            buoy.getCooldowns().removeCooldown(group);
            original.setDamageValue(original.getMaxDamage() - 1);
            buoy.tap(false, 0, 0, true);
            check(RouteBuoy.visibleTo(buoy, friend), "last use");
            board.removePlayerFromTeam(buoy.getScoreboardName(), team);
            check(!RouteBuoy.visibleTo(buoy, friend), "owner left");
            NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(buoy));
            board.addPlayerToTeam(buoy.getScoreboardName(), team);
            buoy.getCooldowns().removeCooldown(group);
            buoy.tap(false, 0, 0, true);
            check(budget.get(mana) == 4 && !RouteBuoy.visibleTo(buoy, friend), "spent buoy");
            board.removePlayerTeam(team);
            helper.succeed();
        });
        Worker charged = new Worker("PaidRig");
        @SuppressWarnings("unchecked")
        DataComponentType<Identifier> design = (DataComponentType<Identifier>) BuiltInRegistries.DATA_COMPONENT_TYPE.getOptional(Identifier.parse("cofire:balance_plan")).orElseThrow();
        Holder<Resource> qi = world.registryAccess().lookupOrThrow(MxtResourceKeys.AURA)
                .getOrThrow(ResourceKey.create(MxtResourceKeys.AURA, Identifier.parse("cofire:hearth"))).value().resource();
        ResourceHolderAttachment wallet = charged.getData(SaturnAttachments.RESOURCE_HOLDER);
        charged.getMainHandItem().set(design, Identifier.parse("cofire_test:charged"));
        wallet.set(qi, 3);
        charged.bench(0, 0);
        check(charged.rig() == null && wallet.get(qi) == 3 && Workshop.inspect(charged.getMainHandItem()).batch().isEmpty(), "underfunded");
        wallet.set(qi, 10);
        charged.bench(0, 0);
        charged.bench(0, 0);
        check(charged.rig() != null && charged.rig().ready() == world.getGameTime() + 30 && wallet.get(qi) == 6, "pay once");
        charged.getMainHandItem().remove(design);
        later(helper, 32, () -> {
            for (int j = 0; j < 3; j++) {
                charged.bench(-.3, 0);
                charged.bench(.3, 0);
            }
            charged.bench(0, .3);
            charged.bench(0, .3);
            check(charged.rig().ready() == world.getGameTime() + 50, "snapshot duration");
        });
        later(helper, 84, () -> {
            charged.test(false);
            check(charged.rig().phase() == 3, "paid test");
        });
        later(helper, 106, () -> {
            charged.test(true);
            check(charged.getMainHandItem().getItem() instanceof PlumbLine && wallet.get(qi) == 6, "snapshot output");
        });
        Worker bank = new Worker("BankPole");
        Worker fruit = new Worker("FruitWeight");
        bank.setItemInHand(hand, Tests.make(world, "pole_blank", peg.getItem(), cord, Tests.item("herb_bank")));
        fruit.setItemInHand(hand, Tests.make(world, "plumb_blank", cord, Tests.item("herb_anchor")));
        bank.bench(0, 0);
        fruit.bench(0, 0);
        later(helper, 121, () -> {
            fruit.bench(-.3, 0);
            fruit.bench(.3, 0);
            fruit.bench(0, -.3);
        });
        later(helper, 151, () -> {
            bank.bench(-.3, 0);
            bank.bench(.3, 0);
            bank.bench(0, .3);
        });
        later(helper, 322, () -> {
            fruit.test(false);
            check(fruit.rig().fixes() == 1, "fruit weight must reject single knots");
            fruit.bench(-.3, 0);
            fruit.bench(.3, 0);
        });
        later(helper, 363, () -> fruit.test(false));
        later(helper, 402, () -> bank.test(false));
        later(helper, 444, () -> {
            fruit.test(true);
            check(fruit.getMainHandItem().getItem() instanceof PlumbLine, "fruit weight repair");
        });
        later(helper, 503, () -> {
            bank.test(true);
            check(bank.getMainHandItem().getItem() instanceof SoundingPole, "banyan pole");
        });
        Worker plumb = new Worker("Plummet");
        plumb.setItemInHand(hand, Tests.make(world, "plumb_blank", cord, peg.getItem()));
        plumb.bench(0, 0);
        check(plumb.rig().ready() == world.getGameTime() + 180, "plummet preparation");
        later(helper, 181, () -> {
            plumb.bench(-.3, 0);
            plumb.bench(.3, 0);
            plumb.bench(0, .3);
            check(plumb.rig().ready() == world.getGameTime() + 300 && plumb.rig().beam() == 1, "plummet assembly");
            Codec<ItemStack> codec = ItemStack.CODEC;
            RegistryOps<Tag> ops = world.registryAccess().createSerializationContext(NbtOps.INSTANCE);
            Tag saved = codec.encodeStart(ops, plumb.getMainHandItem()).getOrThrow();
            plumb.setItemInHand(hand, codec.parse(ops, saved).getOrThrow());
        });
        later(helper, 483, () -> {
            plumb.test(false);
            check(plumb.rig().phase() == 3 && plumb.rig().ready() == world.getGameTime() + 120, "plummet trial");
        });
        later(helper, 604, () -> {
            plumb.test(true);
            check(plumb.getMainHandItem().getItem() instanceof PlumbLine, "plummet delivery");
        });
        BlockPos mouth = pos.above(16);
        check(PlumbLine.measure(world, mouth).orElseThrow().blocks() == 13, "beyond rope");
        world.setBlockAndUpdate(mouth.below(12), Blocks.STONE.defaultBlockState());
        check(PlumbLine.measure(world, mouth).orElseThrow().equals(new PlumbLine.Drop(12, false)), "bottom");
        world.setBlockAndUpdate(mouth.below(5), Blocks.WATER.defaultBlockState());
        check(PlumbLine.measure(world, mouth).orElseThrow().equals(new PlumbLine.Drop(5, true)), "surface");
        world.setBlockAndUpdate(mouth.below(2), Blocks.LAVA.defaultBlockState());
        check(PlumbLine.measure(world, mouth).isEmpty(), "lava");
        world.setBlockAndUpdate(mouth, Blocks.STONE.defaultBlockState());
        check(PlumbLine.measure(world, mouth).isEmpty(), "blocked");
        for (int n : new int[]{0, 2, 5, 12}) world.setBlockAndUpdate(mouth.below(n), Blocks.AIR.defaultBlockState());
        Worker good = new Worker("PoleGood");
        Worker bad = new Worker("PoleBad");
        Worker fix = new Worker("PoleFix");
        for (Worker worker : List.of(good, bad, fix)) worker.bench(0, 0);
        check(good.rig() != null, "load " + good.getMainHandItem() + " " + world.getBlockState(pos) + " " + good.position() + " " + pos + " " + good.mayBuild() + " " + world.mayInteract(good, pos) + " " + good.isWithinBlockInteractionRange(pos, 0));
        UUID batch = Workshop.inspect(good.getMainHandItem()).batch().orElseThrow();
        BlockPos column = pos.above(10);
        check(SoundingPole.depth(world, column) == 0, "dry");
        for (int n = 1; n <= 8; n++) {
            world.setBlockAndUpdate(column.below(n), Blocks.WATER.defaultBlockState());
            check(SoundingPole.depth(world, column) == Math.min(7, n), "depth " + n);
        }
        world.setBlockAndUpdate(column.below(4), Blocks.STONE.defaultBlockState());
        check(SoundingPole.depth(world, column) == 3, "break");
        for (int i = 1; i <= 8; i++) world.setBlockAndUpdate(column.below(i), Blocks.AIR.defaultBlockState());
        later(helper, 208, () -> {
            good.bench(-.3, 0);
            check(good.rig().phase() == 1, "early prep");
        });
        later(helper, 211, () -> {
            good.bench(0, 0);
            check(good.rig().phase() == 1, "inspection started assembly");
            for (Worker worker : List.of(good, fix)) {
                for (int i = 0; i < 2; i++) {
                    worker.bench(-.3, 0);
                    worker.bench(.3, 0);
                }
                worker.bench(0, -.3);
            }
            for (int i = 0; i < 3; i++) bad.bench(-.3, 0);
            fix.bench(.3, 0);
        });
        later(helper, 559, () -> {
            good.test(false);
            check(good.rig().phase() == 2, "early assembly");
        });
        later(helper, 563, () -> {
            bad.test(false);
            check(bad.getMainHandItem().is(BuiltInRegistries.ITEM.getOptional(Identifier.parse("cofire:pole_frame")).orElseThrow()), "capsize");
            Tests.make(world, "pole_blank", cord, cord, bad.getMainHandItem().getItem());
            good.test(true);
            check(good.rig().phase() == 2, "skip");
            good.test(false);
            check(good.rig().phase() == 3, "empty");
            fix.test(false);
            check(fix.rig().fixes() == 1, "return");
            fix.tap(false, .3, 0, true);
            fix.test(false);
            check(fix.rig().phase() == 2, "repair timing");
        });
        later(helper, 635, () -> {
            fix.test(false);
            check(fix.rig().phase() == 3, "repair");
        });
        later(helper, 701, () -> {
            good.test(true);
            check(good.rig().phase() == 3, "early load");
        });
        later(helper, 705, () -> {
            check(Workshop.inspect(good.getMainHandItem()).batch().orElseThrow().equals(batch), "batch");
            good.test(true);
            check(good.getMainHandItem().getItem() instanceof SoundingPole, "product");
        });
        later(helper, 777, () -> {
            fix.test(true);
            check(fix.getMainHandItem().getItem() instanceof SoundingPole, "fixed");
        });
    }
}
