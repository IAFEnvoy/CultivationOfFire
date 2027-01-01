package com.iafenvoy.cofiretest;

import com.iafenvoy.cofire.item.FlameGuard;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.mxt.registry.MxtAttachments;
import com.iafenvoy.mxt.registry.MxtResourceKeys;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.players.PlayerList;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.boat.AbstractChestBoat;
import net.minecraft.world.entity.vehicle.boat.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.NonNull;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import static net.minecraft.world.InteractionHand.MAIN_HAND;
import static net.minecraft.world.InteractionHand.OFF_HAND;

final class SatchelRestart {
    private static final BlockPos STORE = new BlockPos(8, 100, 8);
    private static final BlockPos DOCK = new BlockPos(9, 110, 8);
    private static final UUID RAFT = new UUID(81, 11);
    private static int ticks, phase, launched;
    private static Arrow arrow;
    private static AbstractChestBoat raft;

    static void run(GameTestHelper helper) {
        helper.onEachTick(() -> {
            ServerLevel level = helper.getLevel();
            if (++ticks == 1) {
                level.setChunkForced(0, 0, true);
                BlockState marker = level.getBlockState(DOCK.below());
                phase = marker.is(Blocks.GOLD_BLOCK) ? 2 : marker.is(Blocks.IRON_BLOCK) ? 3 : 1;
            }
            if (ticks < 20) return;
            check(ticks < 240, "raft did not load or arrow missed");
            if (ticks == 20) {
                for (int i = 0; i < 2; i++) windRoute(level, i);
                System.out.println("WIND_ROUTE_" + phase + " two independent surveyors");
            }
            if (phase > 1 && (level.getEntity(new UUID(81, 12)) == null || level.getEntity(new UUID(81, 13)) == null))
                return;
            if (phase == 1 || arrow == null && level.getEntity(RAFT) != null) registry(level);
            if (phase == 1) {
                run(level);
                level.setBlockAndUpdate(DOCK.below(), Blocks.GOLD_BLOCK.defaultBlockState());
                System.out.println("RAFT_PADDED bamboo raft saved with cargo");
            } else if (arrow == null) {
                if (!(level.getEntity(RAFT) instanceof AbstractChestBoat loaded)) return;
                raft = loaded;
                check(raft.getType() == EntityType.BAMBOO_CHEST_RAFT && ItemStack.matches(raft.getItem(0), cargo(4)), "raft cargo");
                arrow = new Arrow(level, raft.getX() - 4, raft.getY() + .32,
                        raft.getZ(), Items.ARROW.getDefaultInstance(), null);
                arrow.setBaseDamage(6);
                arrow.setDeltaMovement(1.5, 0, 0);
                check(level.addFreshEntity(arrow), "launch");
                launched = ticks;
                return;
            } else {
                if (!arrow.isRemoved()) return;
                check(ticks > launched && ticks - launched < 10, "arrow lifetime");
                if (phase == 2) {
                    check(raft.isAlive() && raft.getDamage() == 0 && ItemStack.matches(raft.getItem(0), cargo(4)), "raft protection");
                    check(!raft.getPersistentData().contains("cofire:cargo_lining"), "lining not spent");
                    run(level);
                    level.setBlockAndUpdate(DOCK.below(), Blocks.IRON_BLOCK.defaultBlockState());
                    System.out.println("RAFT_CUSHIONED arrow absorbed and cargo retained");
                } else {
                    check(raft.isRemoved(), "spent lining returned");
                    int drops = level.getEntitiesOfClass(ItemEntity.class,
                                    new AABB(DOCK).inflate(4)).stream()
                            .map(ItemEntity::getItem)
                            .filter(stack -> ItemStack.isSameItemSameComponents(stack, cargo(4)))
                            .mapToInt(ItemStack::getCount).sum();
                    check(drops == 28, "cargo dropped " + drops);
                    System.out.println("RAFT_SPENT second arrow destroyed raft, exactly 28 named papers");
                }
            }
            helper.succeed();
        });
    }

    private static void windRoute(ServerLevel level, int i) {
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(new UUID(81, 20 + i), "Wind" + i), false);
        ServerPlayer p = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection link = new Connection(PacketFlow.SERVERBOUND);
        EmbeddedChannel channel = new EmbeddedChannel(link);
        AtomicInteger moves = new AtomicInteger();
        new ServerGamePacketListenerImpl(level.getServer(), link, p, cookie) {
            @Override
            public void send(@NonNull Packet<?> packet) {
                if (packet instanceof ClientboundPlayerPositionPacket) moves.incrementAndGet();
            }
        };
        BlockPos start = new BlockPos(3, 125, 5 + 4 * i);
        BlockPos end = start.east(6 + i);
        PlayerList players = level.getServer().getPlayerList();
        try {
            p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            if (phase == 1) {
                p.getData(MxtAttachments.CULTIVATION).setRealmStage(level.registryAccess()
                        .lookupOrThrow(MxtResourceKeys.REALM_STAGE).get(Identifier.parse("cofire:dongxu")).orElseThrow());
                for (int n = 0; n <= 7; n++)
                    level.setBlockAndUpdate(start.east(n).below(), Blocks.STONE.defaultBlockState());
                for (Direction dir : Direction.Plane.HORIZONTAL)
                    if (dir != Direction.EAST)
                        level.setBlockAndUpdate(start.relative(dir), Blocks.STONE.defaultBlockState());
                p.setPos(start.getBottomCenter());
                p.setItemInHand(MAIN_HAND, CofireItems.G_SAIL.get().getDefaultInstance());
                use(p);
                check(p.blockPosition().equals(start) && !p.getMainHandItem().isDamaged(), "unsurveyed sail");
                p.setPos(end.getBottomCenter());
                p.setItemInHand(MAIN_HAND, CofireItems.ROUGH_8.get().getDefaultInstance());
                p.getMainHandItem().getItem().useOn(new UseOnContext(p, MAIN_HAND,
                        new BlockHitResult(end.getBottomCenter(), Direction.UP, end.below(), false)));
                check(p.getMainHandItem().isEmpty(), "survey " + i);
                p.setItemInHand(MAIN_HAND, CofireItems.G_SAIL.get().getDefaultInstance());
                p.setPos(start.getBottomCenter());
            } else {
                CompoundTag saved = players.loadPlayerData(p.nameAndId()).orElseThrow();
                p.load(TagValueInput.create(
                        ProblemReporter.DISCARDING, level.registryAccess(), saved));
                check(p.getMainHandItem().is(CofireItems.G_SAIL.get()) && p.getMainHandItem().getDamageValue() == phase - 2, "saved sail " + i);
                check(p.blockPosition().equals(phase == 2 ? start : end), "saved location " + i);
                p.setPos(start.getBottomCenter());
                moves.set(0);
                use(p);
                check(p.blockPosition().equals(end), "personal return " + i + " at " + p.blockPosition());
                check(moves.get() == 1 && p.getMainHandItem().getDamageValue() == phase - 1, "sail sync " + i + " packets " + moves.get());
            }
            players.getPlayerIo().save(p);
        } finally {
            channel.finishAndReleaseAll();
        }
    }

    private static void carryInRain(ServerPlayer player) {
        ServerLevel level = player.level();
        BlockPos path = STORE.above().west(2);
        BlockPos source = path.west(2);
        BlockPos target = path.east(2);
        BooleanProperty lit = CampfireBlock.LIT;
        ItemStack bag = player.getMainHandItem();
        BlockState first = level.getBlockState(source);
        BlockState last = level.getBlockState(target);
        try {
            level.setBlockAndUpdate(source, Blocks.CAMPFIRE.defaultBlockState());
            level.setBlockAndUpdate(target, Blocks.CAMPFIRE.defaultBlockState().setValue(lit, false));
            Consumer<BlockPos> click = at -> player.gameMode.useItemOn(player, level, player.getMainHandItem(), MAIN_HAND,
                    new BlockHitResult(at.getCenter(), Direction.UP, at, false));
            player.setItemInHand(MAIN_HAND, CofireItems.COAL_CAP.get().getDefaultInstance());
            player.setPos(path.west().getBottomCenter());
            click.accept(source);
            ItemStack held = player.getMainHandItem();
            check(!level.getBlockState(source).getValue(lit), "rain pickup");
            for (int i = -1; i <= 1; i++) {
                player.setPos(path.east(i).getBottomCenter());
                check(level.isRainingAt(player.blockPosition()), "open rain");
                held.getItem().inventoryTick(held, level, player, EquipmentSlot.MAINHAND);
                check(FlameGuard.ready(player), "ember survived rain");
            }
            click.accept(target);
            check(player.getMainHandItem().isEmpty() && level.getBlockState(target).getValue(lit), "rain delivery");
            System.out.println("GUARD_RAIN carried over three exposed positions");
        } finally {
            player.setPos(STORE.above().getBottomCenter());
            player.setItemInHand(MAIN_HAND, bag);
            level.setBlockAndUpdate(source, first);
            level.setBlockAndUpdate(target, last);
        }
    }

    private static void prepareRaft(ServerLevel level, ServerPlayer p) {
        raft = EntityType.BAMBOO_CHEST_RAFT.create(level, EntitySpawnReason.COMMAND);
        raft.setUUID(RAFT);
        raft.setNoGravity(true);
        raft.setPos(DOCK.getBottomCenter());
        raft.setItem(0, cargo(4));
        check(level.addFreshEntity(raft), "spawn raft");
        p.setPos(raft.position());
        check(p.startRiding(raft, true, false), "board raft");
        p.setItemInHand(MAIN_HAND, CofireItems.ROUGH_11.get().getDefaultInstance());
        use(p);
        check(p.getMainHandItem().isEmpty() && raft.getPersistentData().getBooleanOr("cofire:cargo_lining", false), "pad raft");
        p.stopRiding();
        p.setPos(STORE.above().getBottomCenter());
    }

    private static void check(boolean ok, String reason) {
        if (!ok) throw new IllegalStateException("Satchel restart: " + reason);
    }

    private static ItemStack cargo(int slot) {
        ItemStack stack = new ItemStack(slot % 2 == 0 ? Items.PAPER : Items.STRING, slot * 7);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Crate " + slot));
        return stack;
    }

    private static void use(ServerPlayer p) {
        p.getMainHandItem().getItem().use(p.level(), p, MAIN_HAND);
    }

    private static void registry(ServerLevel level) {
        TestSession first = TestSession.open(level, new GameProfile(new UUID(81, 14), "Pilot"));
        TestSession rival = TestSession.open(level, new GameProfile(new UUID(81, 15), "Challenger"));
        try {
            ServerPlayer owner = first.player();
            ServerPlayer guest = rival.player();
            for (ServerPlayer p : List.of(owner, guest)) {
                p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
                p.setItemInHand(MAIN_HAND, CofireItems.G_KEEL.get().getDefaultInstance());
            }
            for (int i = 0; i < 2; i++) {
                EntityType<? extends AbstractBoat> type = i == 0 ? EntityType.OAK_CHEST_BOAT : EntityType.BAMBOO_RAFT;
                UUID id = new UUID(81, 12 + i);
                AbstractBoat boat = phase == 1 ? type.create(level, EntitySpawnReason.COMMAND) :
                        (AbstractBoat) level.getEntity(id);
                if (phase == 1) {
                    BlockPos dock = new BlockPos(3, 108, 3 + 8 * i);
                    level.setBlockAndUpdate(dock.below(), Blocks.STONE.defaultBlockState());
                    boat.setPos(dock.getBottomCenter());
                    boat.setUUID(id);
                    check(level.addFreshEntity(boat), "launch " + type);
                }
                check(boat.getType() == type, "boat type");
                String key = "cofire:boat_owner";
                if (phase == 1) {
                    owner.setPos(boat.position());
                    check(owner.startRiding(boat, true, false), "owner boarding");
                    if (i == 1) {
                        guest.setPos(boat.position());
                        check(guest.startRiding(boat, true, false), "passenger boarding");
                        use(owner);
                        check(!boat.getPersistentData().contains(key), "occupied registration");
                        guest.stopRiding();
                    }
                    use(owner);
                    owner.stopRiding();
                }
                check(boat.getPersistentData().getStringOr(key, "").equals(owner.getStringUUID()), "registered pilot " + phase);
                guest.setPos(boat.position());
                check(guest.startRiding(boat, true, false), "rival boarding");
                use(guest);
                guest.stopRiding();
                check(boat.getPersistentData().getStringOr(key, "").equals(owner.getStringUUID()), "registration stolen");
            }
            System.out.println("KEEL_OWNER_" + phase + " chest boat and bamboo raft");
        } finally {
            first.channel().finishAndReleaseAll();
            rival.channel().finishAndReleaseAll();
        }
    }

    private static void transfer(ServerPlayer owner, AbstractBoat boat) {
        ServerLevel level = owner.level();
        TestSession session = TestSession.open(level, new GameProfile(new UUID(81, 10), "Passenger"));
        ServerPlayer guest = session.player();
        EmbeddedChannel channel = session.channel();
        try {
            guest.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            guest.setPos(boat.position());
            check(guest.startRiding(boat, true, false), "second passenger");
            guest.setItemInHand(MAIN_HAND, owner.getMainHandItem());
            owner.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
            use(guest);
            check(guest.getOffhandItem().isEmpty(), "oil shared with passenger");
            owner.setItemInHand(MAIN_HAND, guest.getMainHandItem());
            guest.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
        } finally {
            guest.stopRiding();
            channel.finishAndReleaseAll();
        }
    }

    private static void backpack(ServerPlayer p, boolean restore) {
        PlayerList players = p.level().getServer().getPlayerList();
        Inventory inventory = p.getInventory();
        MutableComponent name = Component.literal("Hold B");
        if (restore) {
            CompoundTag saved = players.loadPlayerData(p.nameAndId()).orElseThrow();
            p.load(TagValueInput.create(
                    ProblemReporter.DISCARDING, p.level().registryAccess(), saved));
            check(inventory.countItem(CofireItems.G_SATCHEL.get()) == 1, "inventory bag count");
            ItemStack bag = inventory.removeItemNoUpdate(17);
            check(bag.is(CofireItems.G_SATCHEL.get()) && name.equals(bag.get(DataComponents.CUSTOM_NAME))
                    && bag.getDamageValue() == 3, "slot 17 bag identity");
            check(p.getMainHandItem().isEmpty() && p.getOffhandItem().isEmpty(), "inventory hands");
            p.setItemInHand(MAIN_HAND, bag);
        } else {
            ItemStack bag = CofireItems.G_SATCHEL.get().getDefaultInstance();
            bag.set(DataComponents.CUSTOM_NAME, name);
            p.setItemInHand(MAIN_HAND, bag);
            for (int i = 1; i <= 3; i++) {
                p.setItemInHand(OFF_HAND, cargo(i));
                use(p);
                check(p.getOffhandItem().isEmpty(), "backpack pack " + i);
            }
        }
        Boat skiff = EntityType.OAK_BOAT.create(p.level(), EntitySpawnReason.COMMAND);
        skiff.setPos(p.position());
        try {
            check(p.startRiding(skiff, true, false), "backpack board");
            if (restore) {
                use(p);
                check(p.getOffhandItem().isEmpty(), "backpack stale oil");
            } else {
                p.setItemInHand(OFF_HAND, CofireItems.ROUGH_10.get().getDefaultInstance());
                use(p);
                check(p.getOffhandItem().isEmpty(), "backpack oil");
            }
        } finally {
            p.stopRiding();
            skiff.discard();
            p.setPos(STORE.above().getBottomCenter());
        }
        if (restore) {
            for (int i = 3; i > 0; i--) {
                use(p);
                check(ItemStack.matches(cargo(i), p.getOffhandItem()), "backpack cargo " + i);
                inventory.setItem(17 + i, p.getOffhandItem());
                p.setItemInHand(OFF_HAND, ItemStack.EMPTY);
            }
            use(p);
            check(p.getOffhandItem().isEmpty(), "extra backpack cargo");
        }
        inventory.setItem(17, p.getMainHandItem());
        p.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
        players.getPlayerIo().save(p);
        System.out.println(restore ? "BACKPACK_UNPACKED slot 17, wear, name, three stacks, expired oil" : "BACKPACK_PACKED slot 17");
    }

    private static void run(ServerLevel level) {
        boolean restore = level.getBlockState(STORE).is(Blocks.BARREL);
        if (!restore) level.setBlockAndUpdate(STORE, Blocks.BARREL.defaultBlockState());
        BarrelBlockEntity barrel = (BarrelBlockEntity) level.getBlockEntity(STORE);
        TestSession session = TestSession.open(level, new GameProfile(new UUID(81, 9), "Sailor"));
        ServerPlayer p = session.player();
        EmbeddedChannel channel = session.channel();
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        p.setPos(STORE.above().getBottomCenter());
        Boat boat = EntityType.OAK_BOAT.create(level, EntitySpawnReason.COMMAND);
        boat.setPos(p.position());
        try {
            if (!restore) {
                p.getData(MxtAttachments.CULTIVATION).setRealmStage(level.registryAccess()
                        .lookupOrThrow(MxtResourceKeys.REALM_STAGE).get(Identifier.parse("cofire:zhuji")).orElseThrow());
                prepareRaft(level, p);
                backpack(p, false);
                p.setItemInHand(MAIN_HAND, CofireItems.G_SATCHEL.get().getDefaultInstance());
                for (int i = 1; i <= 9; i++) {
                    p.setItemInHand(OFF_HAND, cargo(i));
                    use(p);
                    check(p.getOffhandItem().isEmpty(), "pack " + i);
                }
            } else {
                backpack(p, true);
                p.setItemInHand(MAIN_HAND, barrel.removeItemNoUpdate(0));
                barrel.setChanged();
                check(p.getMainHandItem().is(CofireItems.G_SATCHEL.get()), "missing bag");
                check(p.getMainHandItem().getDamageValue() == 9, "wear");
            }
            check(p.startRiding(boat, true, false), "board");
            if (restore) {
                use(p);
                check(p.getOffhandItem().isEmpty(), "stale oil");
            }
            p.setItemInHand(OFF_HAND, CofireItems.ROUGH_10.get().getDefaultInstance());
            use(p);
            check(p.getOffhandItem().isEmpty(), "apply oil");
            if (!restore) {
                barrel.setItem(0, p.getMainHandItem());
                p.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
                barrel.setChanged();
                System.out.println("SATCHEL_PACKED nine named stacks, wear 9, sealed");
            } else {
                transfer(p, boat);
                use(p);
                check(ItemStack.matches(cargo(9), p.getOffhandItem()), "owner seal after handoff");
                p.setItemInHand(OFF_HAND, ItemStack.EMPTY);
                p.stopRiding();
                p.setPos(STORE.above().getBottomCenter());
                BlockPos roof = STORE.above(4);
                float rain = level.getRainLevel(1);
                try {
                    level.setRainLevel(1);
                    check(level.isRainingAt(p.blockPosition()), "rain setup");
                    carryInRain(p);
                    use(p);
                    check(p.getOffhandItem().isEmpty(), "rain blocked");
                    level.setBlockAndUpdate(roof, Blocks.STONE.defaultBlockState());
                    check(!level.isRainingAt(p.blockPosition()), "shelter setup");
                    use(p);
                    check(ItemStack.matches(cargo(8), p.getOffhandItem()), "shelter restored access");
                    p.setItemInHand(OFF_HAND, ItemStack.EMPTY);
                } finally {
                    level.removeBlock(roof, false);
                    level.setRainLevel(rain);
                }
                System.out.println("SATCHEL_WEATHER passenger denied, owner retained seal, rain blocked, shelter opened");
                for (int i = 7; i > 0; i--) {
                    use(p);
                    check(ItemStack.matches(cargo(i), p.getOffhandItem()), "cargo " + i);
                    p.setItemInHand(OFF_HAND, ItemStack.EMPTY);
                }
                use(p);
                check(p.getOffhandItem().isEmpty(), "duplicate cargo");
                System.out.println("SATCHEL_RESTORED nine names and counts, LIFO, wear, expired seal, no duplicates");
            }
        } finally {
            p.stopRiding();
            boat.discard();
            channel.finishAndReleaseAll();
        }
    }
}
