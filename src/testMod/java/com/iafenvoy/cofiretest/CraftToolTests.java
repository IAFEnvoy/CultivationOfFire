package com.iafenvoy.cofiretest;

import com.iafenvoy.cofire.block.LotusFurnace;
import com.iafenvoy.cofire.crafting.*;
import com.iafenvoy.cofire.cultivation.HealingArt;
import com.iafenvoy.cofire.cultivation.MartialArt;
import com.iafenvoy.cofire.cultivation.ScriptArt;
import com.iafenvoy.cofire.cultivation.TorchArt;
import com.iafenvoy.cofire.forge.Forge;
import com.iafenvoy.cofire.forge.ForgeBench;
import com.iafenvoy.cofire.item.*;
import com.iafenvoy.cofire.registry.*;
import com.iafenvoy.mxt.attachment.HerbChunkAttachment;
import com.iafenvoy.mxt.attachment.TechniqueAttachment;
import com.iafenvoy.mxt.data.cultivation.Technique;
import com.iafenvoy.mxt.data.item.PillComponent;
import com.iafenvoy.mxt.data.item.TalismanComponent;
import com.iafenvoy.mxt.data.progression.Progression;
import com.iafenvoy.mxt.data.talisman.Talisman;
import com.iafenvoy.mxt.registry.MxtAttachments;
import com.iafenvoy.mxt.registry.MxtDataComponents;
import com.iafenvoy.mxt.registry.MxtItems;
import com.iafenvoy.mxt.registry.MxtResourceKeys;
import com.iafenvoy.mxt.runtime.formation.FormationInstance;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import com.iafenvoy.mxt.runtime.formation.FormationWorldAttachment;
import com.iafenvoy.mxt.runtime.item.PillService;
import com.iafenvoy.mxt.runtime.progression.ProgressionDriver;
import com.iafenvoy.saturn.attachment.ResourceHolderAttachment;
import com.iafenvoy.saturn.data.ability.Ability;
import com.iafenvoy.saturn.data.resource.Resource;
import com.iafenvoy.saturn.registry.SaturnAttachments;
import com.iafenvoy.saturn.registry.SaturnResourceKeys;
import com.iafenvoy.saturn.runtime.ability.AbilityService;
import com.iafenvoy.saturn.util.formula.FormulaContext;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.ServerScoreboard;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageSources;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.vehicle.boat.Boat;
import net.minecraft.world.entity.vehicle.boat.ChestBoat;
import net.minecraft.world.entity.vehicle.boat.Raft;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.VanillaGameEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.ExplosionKnockbackEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.jspecify.annotations.NonNull;

import java.util.*;
import java.util.function.*;
import java.util.stream.IntStream;

import static com.iafenvoy.cofire.crafting.Workshop.Craft.FORGING;
import static com.iafenvoy.cofiretest.Tests.item;
import static net.minecraft.world.InteractionHand.MAIN_HAND;
import static net.minecraft.world.InteractionHand.OFF_HAND;

final class CraftToolTests {

    private static void check(boolean condition, String reason) {
        if (!condition) throw new IllegalStateException("craft tools · " + reason);
    }

    private static void useOn(ServerPlayer player, BlockPos at, Direction side, Vec3 point) {
        var stack = player.getMainHandItem();
        stack.getItem().onItemUseFirst(stack, new UseOnContext(player, MAIN_HAND, new BlockHitResult(point, side, at, false)));
    }

    static void run(GameTestHelper helper) {
        var world = helper.getLevel();
        var table = helper.absolutePos(new BlockPos(1, 2, 1));
        var trial = table.east();
        world.setBlockAndUpdate(table, Blocks.FLETCHING_TABLE.defaultBlockState());
        world.setBlockAndUpdate(trial, Blocks.SMITHING_TABLE.defaultBlockState());
        var ranks = world.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE);
        var novice = ranks.getOrThrow(ResourceKey.create(MxtResourceKeys.REALM_STAGE, Identifier.parse("cofire:lianqi")));
        var rank = ranks.getOrThrow(ResourceKey.create(MxtResourceKeys.REALM_STAGE, Identifier.parse("cofire:zhuji")));
        var mana = rank.value().aura().value().resource();
        var iron = item("ringing_iron");
        var cord = item("cord");
        var paper = item("reed_paper");
        var scaleBlank = Tests.make(world, "scale_blank", iron, cord, paper);
        var hookBlank = Tests.make(world, "hook_blank", iron, cord);
        var needleBlank = Tests.make(world, "needle_blank", iron, iron, Items.CHARCOAL, Items.CHARCOAL, cord);
        class Maker extends FakePlayer {
            // FakePlayer has no live connection to apply the teleport.
            @Override
            public void teleportTo(double x, double y, double z) {
                this.setPos(x, y, z);
            }

            boolean wetFeet;

            @Override
            public boolean isInWater() {
                return this.wetFeet || super.isInWater();
            }

            Maker(String name, ItemStack stack, int funds) {
                super(helper.getLevel(), new GameProfile(UUID.randomUUID(), name));
                this.setPos(table.south(2).getCenter());
                this.setItemInHand(MAIN_HAND, stack);
                this.getData(MxtAttachments.CULTIVATION).setRealmStage(rank);
                this.getData(SaturnAttachments.RESOURCE_HOLDER).set(mana, funds);
            }

            String feedback = "", feedbackKey = "";

            @Override
            public void sendSystemMessage(@NonNull Component message) {
                this.sendSystemMessage(message, false);
            }

            @Override
            public void sendSystemMessage(Component message, boolean overlay) {
                if (message.getContents() instanceof TranslatableContents hint && hint.getKey().equals("cofire.coldwork.plan"))
                    this.preview = message;
                this.feedback = message.getString();
                this.feedbackKey = message.getContents() instanceof TranslatableContents tr ? tr.getKey() : "";
                if (this.feedbackKey.equals("cofire.coldwork.plan") || this.feedbackKey.equals("cofire.journal.test") || this.feedbackKey.startsWith("cofire.notes."))
                    this.lessonPage = this.feedbackKey;
            }

            double funds() {
                return this.getData(SaturnAttachments.RESOURCE_HOLDER).get(mana);
            }

            void funds(int value) {
                this.getData(SaturnAttachments.RESOURCE_HOLDER).set(mana, value);
            }

            void fillPack() {
                this.getMainHandItem().setCount(2);
                for (int slot = 1; slot < 36; slot++) this.getInventory().setItem(slot, new ItemStack(Items.STONE, 64));
                check(this.getInventory().getFreeSlot() < 0, "pack setup");
            }

            void reloadTravel(String product, boolean finished, boolean gear) {
                var storage = world.getServer().getPlayerList().getPlayerIo();
                storage.save(this);
                var session = TestSession.open(world, this.getGameProfile());
                try {
                    var restored = session.player();
                    restored.load(TagValueInput.create(ProblemReporter.DISCARDING,
                            world.registryAccess(), storage.load(new NameAndId(this.getGameProfile())).orElseThrow()));
                    check(!restored.hasData(CofireAttachments.TRAVEL_PREP.get()) && !restored.hasData(CofireAttachments.TRAVEL_WORK.get())
                            && restored.getData(SaturnAttachments.RESOURCE_HOLDER).get(mana) == this.funds(), "travel reload balance " + product);
                    check(ItemStack.matches(this.getMainHandItem(), restored.getMainHandItem())
                            && ItemStack.matches(this.getOffhandItem(), restored.getOffhandItem())
                            && restored.getInventory().countItem(item(product)) == (finished ? 1 : 0), "travel inventory " + product);
                    if (gear) {
                        var entry = CraftJournal.of(restored).find(FORGING, Identifier.parse("cofire:" + product)).orElseThrow();
                        check(entry.successes() == (finished ? 3 : 2), "travel journal " + product);
                        if (finished) check(restored.getInventory().getNonEquipmentItems().stream().anyMatch(stack ->
                                        stack.is(item(product)) && stack.get(MxtDataComponents.QUALITY).is(Identifier.parse("cofire:perfect"))),
                                "lost quality " + product);
                    }
                    System.out.println("COFIRE_TRAVEL_SAVE product=" + product + " finished=" + finished + " qi=" + this.funds());
                } finally {
                    session.channel().finishAndReleaseAll();
                }
            }

            ItemStack delivery(String name, boolean full) {
                var expected = item(name);
                var drops = world.getEntitiesOfClass(ItemEntity.class,
                        this.getBoundingBox().inflate(3), e -> e.isAlive() && e.getItem().is(expected));
                check(this.getInventory().countItem(expected) == (full ? 0 : 1) && drops.size() == (full ? 1 : 0), "delivery " + name);
                if (!full)
                    return this.getInventory().getNonEquipmentItems().stream().filter(v -> v.is(expected)).findFirst().orElseThrow();
                var drop = drops.getFirst();
                check(drop.getItem().getCount() == 1 && this.getMainHandItem().getCount() == 1 && this.getInventory().countItem(Items.STONE) == 35 * 64,
                        "overflow count " + name);
                var result = drop.getItem().copy();
                drop.discard();
                return result;
            }

            void tap(BlockPos at, double offset, boolean sneaking) {
                this.setShiftKeyDown(sneaking);
                useOn(this, at, Direction.UP, at.getCenter().add(offset, .5, 0));
            }

            void hammer(BlockPos at, double offset, boolean north) {
                this.gameMode.useItemOn(this, world, this.getMainHandItem(), MAIN_HAND,
                        new BlockHitResult(at.getCenter().add(offset, .5, north ? -.35 : 0), Direction.UP, at, false));
            }

            void tune(int west, int east) {
                for (int i = 0; i < west; i++) this.tap(table, -.3, false);
                for (int i = 0; i < east; i++) this.tap(table, .3, false);
            }

            void primeLesson(String id) {
                var entry = new CraftJournal.Entry(FORGING, Identifier.parse("cofire:" + id), 2);
                this.setData(CofireAttachments.JOURNAL.get(), new CraftJournal(List.of(entry), List.of()));
                this.setItemInHand(OFF_HAND, new ItemStack(Items.PAPER));
                CraftJournal.study(this);
                check(this.feedbackKey.equals("cofire.journal.required"), "early lesson " + id);
                this.setItemInHand(OFF_HAND, ItemStack.EMPTY);
            }

            void teach(ItemStack product, int page) {
                var design = product.getItem().builtInRegistryHolder().key().identifier();
                check(CraftJournal.of(this).find(FORGING, design).orElseThrow().successes() == 3, "mastery " + design);
                Maker pupil = new Maker("Apprentice", item("manual").getDefaultInstance(), 0);
                this.setItemInHand(OFF_HAND, new ItemStack(Items.PAPER));
                CraftJournal.study(this);
                var copy = this.getOffhandItem();
                this.setItemInHand(OFF_HAND, ItemStack.EMPTY);
                pupil.setItemInHand(OFF_HAND, copy.copy());
                CraftJournal.study(pupil);
                check(pupil.getOffhandItem().isEmpty() && pupil.lessonPage.equals(page < 0 ? "cofire.coldwork.plan" : page == 0 ? "cofire.journal.test" : "cofire.notes." + page + ".title")
                        && CraftJournal.of(pupil).find(FORGING, design).orElseThrow().successes() == 0, "study " + design);
                pupil.setItemInHand(OFF_HAND, copy);
                CraftJournal.study(pupil);
                check(!copy.isEmpty() && pupil.feedbackKey.equals("cofire.journal.known"), "duplicate " + design);
            }

            Component preview;
            String lessonPage = "";

            void invoke(boolean sneak) {
                this.setShiftKeyDown(sneak);
                this.getMainHandItem().getItem().use(world, this, MAIN_HAND);
            }

            void product(String expected) {
                check(this.getMainHandItem().is(item(expected)), "delivered " + expected);
            }
        }
        BlockPos launch = table.above(20);
        for (int tier = 0; tier < 3; tier++) {
            int cost = 1 + tier * 2, range = new int[]{6, 12, 15}[tier];
            for (String tool : List.of("moth_coat", "glass_skiff", "ash_fan", "cliff_sail", "rain_step")) {
                Maker user = new Maker("Draw" + tier, item("travel_" + tool).getDefaultInstance(), 10);
                user.setPos(launch.getCenter());
                for (int step = 0; step < (tier + 2) % 3; step++) user.invoke(true);
                if (tool.equals("moth_coat") || tool.equals("glass_skiff")) {
                    user.invoke(false);
                    check(user.funds() == 10, "missing lamp or boat " + tool);
                    if (tool.equals("glass_skiff")) continue;
                    user.setItemInHand(OFF_HAND, item("travel_mud_lamp").getDefaultInstance());
                }
                user.setOnGround(false);
                user.setDeltaMovement(0, -.5, 0);
                user.invoke(false);
                check(user.funds() == 10 - cost && user.getMainHandItem().getDamageValue() == 1, "draw " + tool + tier);
                int limit = new int[]{3, 6, 8}[tier];
                if (tool.equals("moth_coat"))
                    check(user.getEffect(MobEffects.BLINDNESS).getDuration() == 20 * limit, "cloak duration " + tier);
                if (tool.equals("cliff_sail")) {
                    for (int n = 0; n < Math.ceil(limit / .29); n++) {
                        TravelGear.onPlayerTickPost(new PlayerTickEvent.Post(user));
                        user.setPos(user.position().add(user.getDeltaMovement()));
                    }
                    check(Math.abs(user.position().subtract(launch.getCenter()).horizontalDistance() - limit) < .00001, "cape range " + tier);
                }
                if (tool.equals("rain_step")) {
                    int ticks = 20 * (tier + 1);
                    for (int delay : new int[]{ticks - 1, ticks})
                        helper.runAfterDelay(delay, () -> {
                            user.setDeltaMovement(0, -.5, 0);
                            TravelGear.onPlayerTickPost(new PlayerTickEvent.Post(user));
                            check(user.getDeltaMovement().y == (delay < ticks ? -.09 : -.5), "rain step expiry " + delay);
                        });
                }
            }
            Maker scout = new Maker("Scout" + tier, item("travel_fire_kite").getDefaultInstance(), cost - 1);
            scout.setPos(launch.getCenter());
            for (int step = 0; step < (tier + 2) % 3; step++) scout.invoke(true);
            ItemStack kite = scout.getMainHandItem().copy();
            scout.setItemInHand(MAIN_HAND, kite);
            BlockPos vent = launch.east(range);
            world.getChunkAt(vent.east());
            world.setBlockAndUpdate(vent, Blocks.CAMPFIRE.defaultBlockState());
            try {
                scout.invoke(false);
                check(scout.feedbackKey.equals("cofire.gear.draw_cost") && scout.funds() == cost - 1 && kite.getDamageValue() == 0,
                        "kite insufficient " + tier + " " + scout.feedbackKey);
                scout.funds(10);
                scout.setPos(launch.west().getCenter());
                scout.invoke(false);
                check(scout.feedbackKey.equals("cofire.gear.smoke") && scout.funds() == 10, "kite beyond range " + tier);
                scout.setPos(launch.getCenter());
                scout.invoke(false);
                scout.invoke(false);
                check(scout.funds() == 10 - cost && kite.getDamageValue() == 1, "kite payment " + tier);
            } finally {
                world.removeBlock(vent, false);
            }
        }
        for (String kind : List.of("rain_step", "echo_bucket", "listening_ring", "frost_compass")) {
            Maker traveler = new Maker("Traveler", item("travel_" + kind).getDefaultInstance(), 10);
            traveler.setOnGround(true);
            traveler.invoke(false);
            check(traveler.funds() == 10 && traveler.getMainHandItem().getDamageValue() == 0, "invalid use " + kind);
            if (kind.equals("rain_step")) {
                traveler.setOnGround(false);
                traveler.setDeltaMovement(0, -.5, 0);
                traveler.invoke(false);
                check(traveler.funds() == 7, "rain step default");
            }
        }
        for (int tier = 0; tier < 3; tier++) {
            int radius = new int[]{4, 8, 11}[tier], reach = new int[]{3, 6, 8}[tier], cost = 1 + 2 * tier;
            Maker caller = new Maker("Caller" + tier, item("travel_listening_ring").getDefaultInstance(), 10);
            Maker listener = new Maker("Listener" + tier, ItemStack.EMPTY, 0);
            caller.setPos(launch.getCenter());
            caller.setYRot(0);
            ServerScoreboard board = world.getScoreboard();
            PlayerTeam team = board.addPlayerTeam("signal" + tier);
            board.addPlayerToTeam(caller.getScoreboardName(), team);
            board.addPlayerToTeam(listener.getScoreboardName(), team);
            listener.setPos(launch.south(radius + 1).getCenter());
            world.addNewPlayer(listener);
            BlockPos wall = launch.south(2).above(2);
            try {
                for (int i = 0; i < (tier + 2) % 3; i++) caller.invoke(true);
                listener.setShiftKeyDown(true);
                caller.invoke(false);
                check(caller.funds() == 10, "signal beyond range");
                listener.setPos(launch.south(radius).getCenter());
                listener.setShiftKeyDown(false);
                caller.invoke(false);
                check(caller.funds() == 10, "signal without consent");
                listener.setShiftKeyDown(true);
                world.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
                caller.invoke(false);
                check(caller.funds() == 10, "signal through wall");
                world.removeBlock(wall, false);
                caller.invoke(false);
                check(listener.feedbackKey.equals("cofire.gear.retreat") && caller.funds() == 10 - cost, "signal delivery " + tier);
                caller.setItemInHand(MAIN_HAND, item("travel_ash_fan").getDefaultInstance());
                for (int i = 0; i < (tier + 2) % 3; i++) caller.invoke(true);
                listener.setPos(launch.south(reach).getCenter());
                caller.invoke(false);
                check(TravelParty.clear(listener), "dust at boundary " + tier);
            } finally {
                world.removeBlock(wall, false);
                world.removePlayerImmediately(listener, Entity.RemovalReason.DISCARDED);
                board.removePlayerTeam(team);
            }
        }
        // Separate players share the table. Use the loaded pattern and the server clock for every strike.
        record Recipe(String blank, String part, String product) {
        }
        var recipes = List.of(
                new Recipe("find_moon_silt", "timber", "travel_mud_lamp"),
                new Recipe("find_bee_wax", "lining_hide", "travel_wax_case"),
                new Recipe("find_cliff_silk", "scale_cord", "travel_cliff_sail"),
                new Recipe("find_salt_heart", "ringing_iron", "travel_brine_jar"),
                new Recipe("find_ember_feather", "reed_paper", "travel_fire_kite"),
                new Recipe("find_well_echo", "coil", "travel_echo_bucket"),
                new Recipe("find_pale_moth", "lining_hide", "travel_moth_coat"),
                new Recipe("find_mirror_rain", "ringing_iron", "travel_rain_step"),
                new Recipe("find_river_glass", "scale_cord", "travel_glass_skiff"),
                new Recipe("find_bell_dew", "alloy", "travel_listening_ring"),
                new Recipe("find_step_jade", "scale_cord", "travel_jade_litter"),
                new Recipe("find_tide_marrow", "lining_hide", "travel_marrow_box"),
                new Recipe("find_rift_frost", "ore_void", "travel_frost_compass"),
                new Recipe("find_hollow_seed", "moon_silk", "travel_seed_cask"),
                new Recipe("find_vow_gold", "ore_join", "travel_oath_cabin"),
                new Recipe("find_dawn_silk", "trace_foil", "travel_dawn_scroll"),
                new Recipe("find_sky_iron", "scale_cord", "travel_sky_anchor"),
                new Recipe("find_clear_ash", "beast_stag_b", "travel_ash_fan"));
        var patterns = world.registryAccess().lookupOrThrow(CofireResourceKeys.TRAVEL_PATTERN);
        HashSet<String> mastered = new HashSet<>();
        for (Recipe recipe : recipes) {
            TravelPattern spec = patterns.getValue(Identifier.parse("cofire:" + recipe.product()));
            Maker smith = new Maker("Travel" + recipes.indexOf(recipe), item(recipe.blank()).getDefaultInstance(), 0);
            smith.getData(MxtAttachments.CULTIVATION).setRealmStage(ranks.get(Identifier.parse("cofire:dujie")).orElseThrow());
            smith.primeLesson(recipe.product());
            smith.setItemInHand(OFF_HAND, item(recipe.part()).getDefaultInstance());
            smith.setShiftKeyDown(true);
            IntConsumer hitCell = cell -> {
                int i = cell - 1;
                BlockHitResult hit = new BlockHitResult(Vec3.atLowerCornerOf(trial).add((i % 3 + .5) / 3, 1, (i / 3 + .5) / 3), Direction.UP, trial, false);
                PlayerInteractEvent.RightClickBlock click = new PlayerInteractEvent.RightClickBlock(smith, MAIN_HAND, trial, hit);
                NeoForge.EVENT_BUS.post(click);
                check(click.isCanceled(), "travel strike " + recipe.product());
            };
            hitCell.accept(5);
            long duration = 20L * spec.seconds();
            for (int n = 0; n < spec.cells().length(); n++) {
                int cell = spec.cells().charAt(n) - '0';
                helper.runAfterDelay(spec.unlock(duration, n + 1) + 1, () -> hitCell.accept(cell));
            }
            int last = spec.cells().charAt(spec.cells().length() - 1) - '0';
            long wait = 20L * spec.trialSeconds();
            helper.runAfterDelay(duration + 2, () -> {
                hitCell.accept(spec.trialCell());
                check(smith.feedbackKey.equals("cofire.find.test"), "early test " + recipe.product());
            });
            helper.runAfterDelay(duration + wait + 2, () -> {
                hitCell.accept(spec.trialCell() % 9 + 1);
                check(smith.feedbackKey.equals("cofire.find.retry"), "wrong cell " + recipe.product());
                hitCell.accept(last);
            });
            helper.runAfterDelay(duration + 2 * wait + 84, () -> {
                hitCell.accept(spec.trialCell());
                check(smith.feedbackKey.equals("cofire.find.retry"), "expired test " + recipe.product());
                hitCell.accept(last);
            });
            helper.runAfterDelay(duration + 3 * wait + 85, () -> {
                hitCell.accept(spec.trialCell());
                check(smith.feedbackKey.equals("cofire.find.qi") && smith.getMainHandItem().is(item(recipe.blank()))
                        && smith.getOffhandItem().is(item(recipe.part())), "trial retained " + recipe.product());
                smith.funds(spec.qi());
                boolean full = recipes.indexOf(recipe) % 2 == 0;
                if (recipe == recipes.getLast()) smith.reloadTravel(recipe.product(), false, true);
                if (full) smith.fillPack();
                hitCell.accept(spec.trialCell());
                check(smith.funds() == 0 && smith.getOffhandItem().isEmpty() && !smith.hasData(CofireAttachments.TRAVEL_WORK.get()),
                        "travel settlement " + recipe.product() + " " + smith.feedback);
                ItemStack product = smith.delivery(recipe.product(), full);
                if (recipe == recipes.getLast()) smith.reloadTravel(recipe.product(), true, true);
                check(product.get(MxtDataComponents.QUALITY).is(Identifier.parse("cofire:perfect")), "travel grade " + recipe.product());
                smith.teach(product, 0);
                mastered.add(recipe.product());
            });
        }
        helper.runAfterDelay(3500, () -> {
            check(mastered.size() == recipes.size() && mastered.size() == patterns.size(), "travel coverage " + mastered);
            System.out.println("COFIRE_TRAVEL mastered=" + mastered.size() + " grade=perfect copied=true duplicate=retained");
        });
        record Prep(String main, String off, String output, int seconds, int qi) {
        }
        BlockPos bench = table.west();
        BlockState previousBench = world.getBlockState(bench);
        world.setBlockAndUpdate(bench, Blocks.CRAFTING_TABLE.defaultBlockState());
        HashSet<String> prepared = new HashSet<>();
        for (Prep plan : List.of(
                new Prep("reed", "resin", "ebb_reed", 25, 3),
                new Prep("ore_ember", "clear_lens", "ember_bead", 35, 5),
                new Prep("nature_smoke", "rough_7", "split_lamp", 35, 0),
                new Prep("split_lamp", "moon_silk", "pulse_ribbon", 40, 6),
                new Prep("herb_echo", "signal_tab", "echo_shuttle", 45, 7),
                new Prep("ore_void", "trace_foil", "rift_foil", 55, 9),
                new Prep("nature_dawn", "resin", "oath_wax", 60, 10),
                new Prep("nature_calm", "moon_silk", "ward_silk", 50, 0))) {
            Maker maker = new Maker("Prep" + plan.qi(), item(plan.main()).getDefaultInstance(), plan.qi());
            maker.getData(MxtAttachments.CULTIVATION).setRealmStage(ranks.get(Identifier.parse("cofire:dujie")).orElseThrow());
            maker.setItemInHand(OFF_HAND, item(plan.off()).getDefaultInstance());
            maker.setShiftKeyDown(true);
            BlockPos at = plan.output().equals("split_lamp") ? trial : bench;
            Runnable prepare = () -> {
                PlayerInteractEvent.RightClickBlock click = new PlayerInteractEvent.RightClickBlock(maker, MAIN_HAND, at, new BlockHitResult(at.getCenter(), Direction.UP, at, false));
                NeoForge.EVENT_BUS.post(click);
                check(click.isCanceled(), "prep click " + plan.output());
            };
            prepare.run();
            check(maker.feedbackKey.equals("cofire.find.wait") && maker.funds() == plan.qi(), "prep start " + plan.output());
            if (plan.output().equals("ebb_reed")) maker.reloadTravel(plan.output(), false, false);
            helper.runAfterDelay(20L * plan.seconds() + 1, () -> {
                boolean full = plan.seconds() % 10 == 0;
                if (full) maker.fillPack();
                prepare.run();
                check(maker.funds() == 0 && maker.getOffhandItem().isEmpty()
                        && !maker.hasData(CofireAttachments.TRAVEL_PREP.get()), "prep settlement " + plan.output() + " " + maker.feedback);
                maker.delivery(plan.output(), full);
                if (plan.output().equals("ebb_reed")) maker.reloadTravel(plan.output(), true, false);
                prepared.add(plan.output());
            });
        }
        helper.runAfterDelay(1210, () -> {
            check(prepared.size() == 8, "travel supplies");
            world.setBlockAndUpdate(bench, previousBench);
            System.out.println("COFIRE_PREP finished=" + prepared.size());
        });
        for (String ore : List.of("ore_slag", "ore_shell", "ore_earth", "ore_join"))
            Tests.make(world, "rough_0", item(ore));
        Tests.make(world, "seal_clay", item("rough_0"), Items.STRING);
        class Student {
            final Maker actor;
            final String school;
            final Holder<Resource> mastery;

            Student(Maker actor, String school, int level) {
                this.actor = actor;
                this.school = school;
                Holder.Reference<Technique> manual = world.registryAccess().lookupOrThrow(MxtResourceKeys.TECHNIQUE).getOrThrow(ResourceKey.create(
                        MxtResourceKeys.TECHNIQUE, Identifier.parse(school.equals("torch") ? "cofire:torch" : "cofire:school_" + school)));
                TechniqueAttachment learning = actor.getData(MxtAttachments.TECHNIQUE);
                learning.addLearnedTechnique(manual);
                Holder<Progression> stage = manual.value().entryLevel().orElseThrow();
                for (int n = 0; n < level; n++) stage = stage.value().next().orElseThrow();
                learning.techniqueLevels().set(manual, stage);
                ResourceHolderAttachment wallet = actor.getData(SaturnAttachments.RESOURCE_HOLDER);
                this.mastery = manual.value().masteryResource().orElseThrow();
                wallet.set(this.mastery, 1);
            }

            void pulse() {
                PlayerTickEvent.Post event = new PlayerTickEvent.Post(this.actor);
                MartialArt.tick(event);
                HealingArt.tick(event);
            }

            void castChecked(String name, int cost, int gain) {
                double before = this.actor.funds();
                ResourceHolderAttachment wallet = this.actor.getData(SaturnAttachments.RESOURCE_HOLDER);
                double practice = wallet.get(this.mastery);
                this.cast(name);
                check(this.actor.funds() == before - cost && wallet.get(this.mastery) == practice + gain,
                        this.school + "_" + name + " cost " + (before - this.actor.funds()) + " practice " + (wallet.get(this.mastery) - practice));
            }

            void cast(String name) {
                ResourceHolderAttachment wallet = this.actor.getData(SaturnAttachments.RESOURCE_HOLDER);
                ResourceKey<Registry<Ability>> key = SaturnResourceKeys.ABILITY;
                AbilityService.useCarried(
                        world.registryAccess().lookupOrThrow(key).getOrThrow(ResourceKey.create(key, Identifier.parse(this.school.equals("torch") && name.equals("spark") ? "cofire:spark" : "cofire:" + this.school + "_" + name))),
                        this.actor, this.actor.getData(SaturnAttachments.ABILITY_HOLDER), wallet, world.getGameTime(),
                        FormulaContext.of(this.actor), null);
            }
        }
        {
            BlockPos anvil = table.above(29);
            BlockState previous = world.getBlockState(anvil);
            world.setBlockAndUpdate(anvil, CofireBlocks.FORGE_BENCH.get().defaultBlockState());
            try {
                ItemStack billet = CofireItems.BILLET.get().getDefaultInstance();
                billet.set(CofireDataComponents.STATE.get(), new Forge(700, 6, 6, 0, 1, 10, 0, 0, false, false));
                billet.set(CofireDataComponents.PLAN.get(), Identifier.parse("cofire:iron"));
                Maker smith = new Maker("ArtSmith", billet, 30);
                smith.setPos(anvil.above().getBottomCenter());
                smith.setXRot(90);
                ForgeBench.Job job = (ForgeBench.Job) world.getBlockEntity(anvil);
                Student forge = new Student(smith, "forge", 1);
                forge.castChecked("read", 0, 0);
                job.loadBillet(smith);
                forge.castChecked("read", 4, 1);
                check(smith.feedbackKey.equals("cofire.art.read"), "forge reading");
                Student master = new Student(smith, "forge", 4);
                master.castChecked("correct", 0, 0);
                smith.getInventory().add(CofireItems.IRON.get().getDefaultInstance());
                master.castChecked("correct", 15, 0);
                check(smith.getInventory().countItem(CofireItems.IRON.get()) == 0
                        && smith.feedbackKey.equals("cofire.art.mend"), "mend material");
                new Student(smith, "forge", 1).castChecked("rest", 8, 1);
                check(!job.applyArt(smith, 0, false), "rest pauses the billet");
            } finally {
                world.setBlockAndUpdate(anvil, previous);
            }
        }
        {
            BlockPos stove = table.above(31);
            BlockState previous = world.getBlockState(stove);
            BlockState source = world.getBlockState(stove.below());
            world.setBlockAndUpdate(stove.below(), Blocks.CAMPFIRE.defaultBlockState());
            world.setBlockAndUpdate(stove, CofireBlocks.LOTUS_FURNACE.get().defaultBlockState());
            try {
                Maker brewer = new Maker("Brewer", item("ginger").getDefaultInstance(), 50);
                brewer.setPos(stove.above().getBottomCenter());
                brewer.setXRot(90);
                Student alchemy = new Student(brewer, "alchemy", 1);
                alchemy.castChecked("read", 0, 0);
                brewer.getMainHandItem().set(MxtDataComponents.HERB_AGE, 1);
                brewer.gameMode.useItemOn(brewer, world, brewer.getMainHandItem(), MAIN_HAND,
                        new BlockHitResult(stove.getCenter(), Direction.UP, stove, false));
                check(brewer.getMainHandItem().isEmpty(), "charge for alchemy " + brewer.feedback);
                alchemy.castChecked("read", 4, 1);
                check(brewer.feedbackKey.equals("cofire.art.heat"), "heat reading");
                alchemy.castChecked("hold", 10, 1);
                check(brewer.feedbackKey.equals("cofire.art.hold"), "hold heat");
                Student rescue = new Student(brewer, "alchemy", 4);
                rescue.castChecked("refeed", 0, 0);
                // Restore a batch that clashed on a mature snow cup.
                RegistryAccess registry = world.registryAccess();
                CompoundTag saved = world.getBlockEntity(stove).saveWithFullMetadata(registry);
                ItemStack vessel = CofireItems.POT.get().getDefaultInstance();
                vessel.set(CofireDataComponents.FORMULA.get(), Identifier.parse("cofire:dew"));
                vessel.set(CofireDataComponents.BREW.get(), 7);
                CustomData.update(DataComponents.CUSTOM_DATA, vessel, tag -> tag.putString(PotItem.AUX, "cofire:snow_cup"));
                saved.store("vessel", ItemStack.CODEC, registry.createSerializationContext(NbtOps.INSTANCE), vessel);
                world.removeBlockEntity(stove);
                LotusFurnace.Batch batch = (LotusFurnace.Batch) BlockEntity.loadStatic(stove, world.getBlockState(stove), saved, registry);
                world.setBlockEntity(batch);
                ItemStack herb = new ItemStack(item("snow_cup"), 2);
                herb.set(MxtDataComponents.HERB_AGE, 1);
                brewer.setItemInHand(OFF_HAND, herb);
                brewer.funds(40);
                rescue.castChecked("refeed", 18, 0);
                check(herb.getCount() == 1 && batch.stage() == 3, "restore clashed batch " + batch.stage());
            } finally {
                world.setBlockAndUpdate(stove, previous);
                world.setBlockAndUpdate(stove.below(), source);
            }
        }
        {
            BlockPos desk = table.above(10);
            BlockState old = world.getBlockState(desk);
            world.setBlockAndUpdate(desk, Blocks.CARTOGRAPHY_TABLE.defaultBlockState());
            try {
                ItemStack sheet = item("ink_paper").getDefaultInstance();
                DataComponentType<InkState> inkKey = CofireDataComponents.INK_STATE.get();
                long end = world.getGameTime() + 30;
                sheet.set(CofireDataComponents.INK.get(), "85");
                sheet.set(inkKey, new InkState(3, 1, 0, 2, end, List.of(1, 2, 2), end));
                Maker scribe = new Maker("Scribe", sheet, 11);
                scribe.setPos(desk.above().getBottomCenter());
                scribe.setXRot(90);
                Student script = new Student(scribe, "script", 1);
                script.castChecked("read", 3, 1);
                scribe.funds(11);
                Holder.Reference<Technique> manual = world.registryAccess().lookupOrThrow(MxtResourceKeys.TECHNIQUE).getOrThrow(ResourceKey.create(
                        MxtResourceKeys.TECHNIQUE, Identifier.parse("cofire:school_script")));
                TechniqueAttachment learning = scribe.getData(MxtAttachments.TECHNIQUE);
                Holder<Progression> second = manual.value().entryLevel().orElseThrow().value().next().orElseThrow();
                Holder<Resource> mastery = manual.value().masteryResource().orElseThrow();
                ResourceHolderAttachment wallet = scribe.getData(SaturnAttachments.RESOURCE_HOLDER);
                wallet.set(mastery, 4);
                Runnable cast = () -> script.cast("hold");
                cast.run();
                check(wallet.get(mastery) == 4 && scribe.funds() == 11 && sheet.get(inkKey).dries() == end, "no ink sac");
                scribe.setItemInHand(OFF_HAND, new ItemStack(Items.INK_SAC, 2));
                cast.run();
                InkState ink = sheet.get(inkKey);
                check(scribe.funds() == 5 && ink.dries() == end + 40 && ink.firstDry() == end + 40 && ink.blots() == 1
                        && ink.penalty() == 2 && scribe.getOffhandItem().getCount() == 1, "suspend brush " + scribe.funds() + " " + ink);
                scribe.funds(11);
                cast.run();
                check(scribe.funds() == 11 && scribe.getOffhandItem().getCount() == 1, "suspend duplicate");
                check(wallet.get(mastery) == 5, "paid mastery " + wallet.get(mastery));
                ProgressionDriver.tick(scribe);
                check(learning.techniqueLevels().current(manual).equals(second.value().next()), "promote after paid practice");
            } finally {
                world.setBlockAndUpdate(desk, old);
            }
        }
        Maker grinder = new Maker("Grinder", item("herb_shell").getDefaultInstance(), 0);
        BlockPos bowl = table.above(3);
        BlockPos loom = bowl.east();
        world.setBlockAndUpdate(bowl.below(), Blocks.POLISHED_ANDESITE.defaultBlockState());
        world.setBlockAndUpdate(bowl, Blocks.CAULDRON.defaultBlockState());
        world.setBlockAndUpdate(loom, Blocks.CRAFTING_TABLE.defaultBlockState());
        grinder.setPos(bowl.south(2).getBottomCenter());
        List<String> herbs = List.of("stitch", "shell", "pepper", "sleep", "straw", "eye", "cut", "mint");
        HashSet<String> medicines = new HashSet<>();
        for (int i = 0; i < herbs.size(); i++) {
            String herb = "herb_" + herbs.get(i);
            String output = "poultice_" + i;
            Maker medic = new Maker("Medic" + i, item(herb).getDefaultInstance(), 0);
            medic.setPos(grinder.position());
            medic.setShiftKeyDown(true);
            medic.fillPack();
            Runnable grind = () -> medic.gameMode.useItemOn(medic, world, medic.getMainHandItem(), MAIN_HAND,
                    new BlockHitResult(bowl.getCenter().add(0, .5, 0), Direction.UP, bowl, false));
            grind.run();
            helper.runAfterDelay(490, () -> {
                grind.run();
                check(medic.getMainHandItem().getCount() == 2 && medic.feedbackKey.equals("cofire.wrap.wait"), "early " + output);
            });
            helper.runAfterDelay(501, () -> {
                grind.run();
                medic.delivery(output, true);
                check(medic.getMainHandItem().is(item(herb)) && !medic.hasData(CofireAttachments.COOLING_JOB.get()), "grind " + output);
                medicines.add(output);
            });
        }
        helper.runAfterDelay(503, () -> {
            check(medicines.size() == 8, "missing remedy");
            System.out.println("COFIRE_REMEDY fullPack=" + medicines.size());
        });
        grinder.setShiftKeyDown(true);
        Consumer<BlockPos> workAt = pos -> grinder.gameMode.useItemOn(grinder, world, grinder.getMainHandItem(), MAIN_HAND,
                new BlockHitResult(pos.getCenter().add(0, .5, 0), Direction.UP, pos, false));
        workAt.accept(bowl);
        helper.runAfterDelay(490, () -> {
            workAt.accept(bowl);
            grinder.product("herb_shell");
        });
        helper.runAfterDelay(502, () -> {
            workAt.accept(bowl);
            grinder.product("poultice_1");
            ItemStack dew = grinder.getMainHandItem();
            grinder.setItemInHand(MAIN_HAND, item("moon_silk").getDefaultInstance());
            grinder.setItemInHand(OFF_HAND, dew);
            workAt.accept(loom);
        });
        helper.runAfterDelay(905, () -> {
            workAt.accept(loom);
            grinder.product("cool_wrap");
            check(grinder.getOffhandItem().isEmpty(), "dew consumed");
            grinder.setItemInHand(MAIN_HAND, item("poultice_1").getDefaultInstance());
            grinder.setRemainingFireTicks(120);
            grinder.invoke(false);
            check(grinder.isOnFire() && !grinder.getMainHandItem().isEmpty(), "severe burn");
            grinder.setRemainingFireTicks(50);
            grinder.invoke(false);
            check(!grinder.isOnFire() && grinder.getMainHandItem().isEmpty(), "mild burn");
            grinder.setShiftKeyDown(true);
            grinder.setItemInHand(MAIN_HAND, item("moon_silk").getDefaultInstance());
            grinder.setItemInHand(OFF_HAND, item("shell_lotus").getDefaultInstance());
            workAt.accept(loom);
        });
        helper.runAfterDelay(1310, () -> {
            workAt.accept(loom);
            grinder.product("cool_wrap");
            check(grinder.getOffhandItem().isEmpty(), "lotus consumed");
            for (BlockPos at : List.of(bowl, bowl.below(), loom))
                world.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
        });
        Maker keeper = new Maker("Keeper", Tests.make(world, "ember_core", item("resin"), Items.CHARCOAL), 0);
        keeper.setItemInHand(OFF_HAND, item("rough_3").getDefaultInstance());
        keeper.setShiftKeyDown(true);
        Consumer<BlockPos> fireAt = pos -> keeper.gameMode.useItemOn(keeper, world, keeper.getMainHandItem(), MAIN_HAND,
                new BlockHitResult(pos.getCenter().add(0, .5, 0), Direction.UP, pos, false));
        fireAt.accept(trial);
        DataComponentType<Long> ember = CofireDataComponents.EMBER_UNTIL.get();
        BlockPos pool = table.above(7).south(3);
        ItemEntity drop = EntityType.ITEM.create(world, EntitySpawnReason.COMMAND);
        helper.runAfterDelay(502, () -> {
            fireAt.accept(trial);
            keeper.product("coal_cap");
            check(keeper.getOffhandItem().isEmpty(), "guard plate");
            keeper.setShiftKeyDown(false);
            BlockPos from = table.south();
            BlockPos to = trial.south();
            BooleanProperty lit = CampfireBlock.LIT;
            world.setBlockAndUpdate(from, Blocks.CAMPFIRE.defaultBlockState());
            world.setBlockAndUpdate(to, Blocks.SOUL_CAMPFIRE.defaultBlockState().setValue(lit, false));
            fireAt.accept(to);
            check(!world.getBlockState(to).getValue(lit), "empty guard");
            keeper.getMainHandItem().grow(1);
            fireAt.accept(from);
            check(!world.getBlockState(from).getValue(lit) && keeper.getMainHandItem().getCount() == 1
                    && keeper.getMainHandItem().has(CofireDataComponents.EMBER_UNTIL.get())
                    && keeper.getInventory().countItem(item("coal_cap")) == 2, "split loaded guard");
            fireAt.accept(to);
            check(world.getBlockState(to).getValue(lit) && keeper.getMainHandItem().isEmpty(), "fire delivered");
            keeper.setItemInHand(MAIN_HAND, item("coal_cap").getDefaultInstance());
            fireAt.accept(to);
            ItemStack held = keeper.getMainHandItem();
            check(held.has(ember), "second pickup");
            world.setBlockAndUpdate(pool.below(), Blocks.STONE.defaultBlockState());
            for (Direction side : Direction.Plane.HORIZONTAL)
                world.setBlockAndUpdate(pool.relative(side), Blocks.STONE.defaultBlockState());
            world.setBlockAndUpdate(pool, Blocks.WATER.defaultBlockState());
            drop.setItem(held.copy());
            drop.setPos(pool.getBottomCenter().add(0, .1, 0));
            check(world.addFreshEntity(drop), "drop guard into pool");
            world.setBlockAndUpdate(from, Blocks.AIR.defaultBlockState());
            world.setBlockAndUpdate(to, Blocks.AIR.defaultBlockState());
        });
        helper.runAfterDelay(515, () -> {
            check(drop.isAlive() && !drop.getItem().has(ember) && drop.getItem().getMaxStackSize() == 64, "water extinguished");
            drop.discard();
            world.setBlockAndUpdate(pool, Blocks.AIR.defaultBlockState());
            world.setBlockAndUpdate(pool.below(), Blocks.AIR.defaultBlockState());
            for (Direction side : Direction.Plane.HORIZONTAL)
                world.setBlockAndUpdate(pool.relative(side), Blocks.AIR.defaultBlockState());
        });
        helper.runAfterDelay(1101, () -> check(FlameGuard.ready(keeper), "guard tick 599"));
        helper.runAfterDelay(1102, () -> check(!FlameGuard.ready(keeper)
                && !keeper.getMainHandItem().has(ember), "guard tick 600"));
        BlockPos bowlPos = table.west(2);
        BlockPos jawPos = bowlPos.north();
        IntegerProperty waterLevel = LayeredCauldronBlock.LEVEL;
        world.setBlockAndUpdate(bowlPos, Blocks.WATER_CAULDRON.defaultBlockState().setValue(waterLevel, 2));
        world.setBlockAndUpdate(jawPos, CofireBlocks.FORGE_BENCH.get().defaultBlockState());
        world.setBlockAndUpdate(jawPos.below(), Blocks.CAMPFIRE.defaultBlockState());
        Maker jawSmith = new Maker("JawSmith", item("nature_ice").getDefaultInstance(), 0);
        jawSmith.setItemInHand(OFF_HAND, item("salt").getDefaultInstance());
        jawSmith.setShiftKeyDown(true);
        Consumer<Direction> scrape = face -> jawSmith.gameMode.useItemOn(jawSmith, world,
                jawSmith.getMainHandItem(), MAIN_HAND, new BlockHitResult(bowlPos.getCenter().add(.45, .5, 0), face, bowlPos, false));
        scrape.accept(Direction.UP);
        check(jawSmith.getOffhandItem().is(item("salt")), "glaze missing bowl");
        jawSmith.getInventory().setItem(2, Items.BOWL.getDefaultInstance());
        scrape.accept(Direction.UP);
        helper.runAfterDelay(119, () -> {
            scrape.accept(Direction.UP);
            check(jawSmith.getMainHandItem().is(item("nature_ice")) && world.getBlockState(bowlPos).getValue(waterLevel) == 2, "early scrape");
        });
        helper.runAfterDelay(121, () -> {
            scrape.accept(Direction.WEST);
            check(jawSmith.getOffhandItem().is(item("salt")), "wrong scrape face");
            scrape.accept(Direction.UP);
            check(jawSmith.getInventory().countItem(item("salt_glaze")) == 1 && jawSmith.getInventory().countItem(Items.BOWL) == 1
                    && jawSmith.getOffhandItem().isEmpty() && world.getBlockState(bowlPos).getValue(waterLevel) == 1, "glaze settlement " + jawSmith.feedback);
            int index = jawSmith.getInventory().findSlotMatchingItem(item("salt_glaze").getDefaultInstance());
            jawSmith.setItemInHand(OFF_HAND, jawSmith.getInventory().removeItem(index, 1));
            jawSmith.setItemInHand(MAIN_HAND, iron.getDefaultInstance());
            jawSmith.setShiftKeyDown(false);
            Maker rival = new Maker("JawRival", iron.getDefaultInstance(), 0);
            rival.setItemInHand(OFF_HAND, item("salt_glaze").getDefaultInstance());
            rival.getInventory().setItem(3, item("coil").getDefaultInstance());
            BiConsumer<Maker, Integer> jaw = (user, x) -> user.gameMode.useItemOn(user, world, user.getMainHandItem(),
                    MAIN_HAND, new BlockHitResult(jawPos.getCenter().add(x * .35, .5, 0), Direction.UP, jawPos, false));
            jaw.accept(jawSmith, -1);
            jawSmith.getInventory().setItem(3, item("coil").getDefaultInstance());
            for (int x : new int[]{-1, -1, -1, 0, -1, -1, 1, 0}) jaw.accept(jawSmith, x);
            check(jawSmith.getMainHandItem().is(iron) && jawSmith.getOffhandItem().is(item("salt_glaze")), "early jaws");
            for (int x : new int[]{-1, 1, 1, 0}) jaw.accept(rival, x);
            check(rival.getInventory().countItem(item("split_tongs")) == 0, "rival jaws");
            for (int x : new int[]{-1, 1, 1, 0, 0}) jaw.accept(jawSmith, x);
            check(jawSmith.getInventory().countItem(item("split_tongs")) == 1 && jawSmith.getOffhandItem().isEmpty()
                    && jawSmith.getInventory().countItem(item("coil")) == 0 && jawSmith.getInventory().countItem(iron) == 0, "jaw settlement " + jawSmith.feedback);
        });
        BlockPos stepPos = table.above(19);
        BlockPos frame = stepPos.north(2);
        world.setBlockAndUpdate(stepPos, Blocks.SMITHING_TABLE.defaultBlockState());
        world.setBlockAndUpdate(frame, CofireBlocks.FORGE_BENCH.get().defaultBlockState());
        BlockPos towerDesk = stepPos.east(7);
        world.setBlockAndUpdate(towerDesk, CofireBlocks.FORGE_BENCH.get().defaultBlockState());
        Maker keeperSmith = new Maker("TowerSmith", item("stride_core").getDefaultInstance(), 16);
        keeperSmith.primeLesson("arms_mind_pagoda");
        keeperSmith.setPos(towerDesk.south(2).getBottomCenter());
        keeperSmith.setItemInHand(OFF_HAND, item("ore_hollow").getDefaultInstance());
        keeperSmith.getInventory().setItem(2, item("ore_root").getDefaultInstance());
        BiConsumer<Double, Double> align = (x, z) -> keeperSmith.gameMode.useItemOn(
                keeperSmith, world, keeperSmith.getMainHandItem(), MAIN_HAND,
                new BlockHitResult(towerDesk.getCenter().add(x, .5, z), Direction.UP, towerDesk, false));
        align.accept(.35, .35);
        check(keeperSmith.funds() == 16 && !keeperSmith.getOffhandItem().isEmpty(), "pagoda insufficient qi");
        keeperSmith.funds(17);
        align.accept(.35, .35);
        check(keeperSmith.funds() == 0 && keeperSmith.getMainHandItem().is(item("pagoda_blank"))
                && keeperSmith.getOffhandItem().isEmpty() && keeperSmith.getInventory().getItem(2).isEmpty(), "pagoda upfront");
        helper.runAfterDelay(799, () -> align.accept(.35, 0.0));
        helper.runAfterDelay(800, () -> {
            align.accept(-.35, 0.0);
            check(keeperSmith.feedbackKey.equals("cofire.pagoda.align"), "pagoda column " + keeperSmith.feedback);
            align.accept(.35, 0.0);
        });
        helper.runAfterDelay(1600, () -> align.accept(.35, -.35));
        helper.runAfterDelay(2400, () -> {
            align.accept(-.35, 0.0);
            check(keeperSmith.feedbackKey.equals("cofire.pagoda.offset"), "seal offset");
            RegistryOps<Tag> ops = world.registryAccess().createSerializationContext(NbtOps.INSTANCE);
            Tag saved = ItemStack.CODEC.encodeStart(ops, keeperSmith.getMainHandItem()).getOrThrow();
            keeperSmith.setItemInHand(MAIN_HAND, ItemStack.CODEC.parse(ops, saved).getOrThrow());
            world.setBlockAndUpdate(towerDesk, Blocks.AIR.defaultBlockState());
            world.setBlockAndUpdate(towerDesk, CofireBlocks.FORGE_BENCH.get().defaultBlockState());
        });
        helper.runAfterDelay(2639, () -> {
            align.accept(.35, 0.0);
            check(keeperSmith.feedbackKey.equals("cofire.pagoda.repair"), "seal still setting");
        });
        helper.runAfterDelay(2640, () -> {
            align.accept(.35, 0.0);
            ItemStack tower = keeperSmith.getMainHandItem();
            check(tower.is(item("arms_mind_pagoda")) && keeperSmith.funds() == 0 && keeperSmith.getOffhandItem().isEmpty()
                    && keeperSmith.getInventory().getItem(2).isEmpty(), "pagoda settlement " + keeperSmith.feedback);
            keeperSmith.teach(tower, 125);
            check(tower.get(MxtDataComponents.QUALITY).is(Identifier.parse("cofire:high"))
                    && tower.getMaxDamage() == 12 && tower.get(DataComponents.CUSTOM_DATA)
                    .copyTag().getIntOr("cofire:forge_score", -1) == 84, "corrected pagoda grade");
            tower.use(world, keeperSmith, MAIN_HAND);
            check(!tower.isDamaged(), "pagoda realm");
            keeperSmith.getData(MxtAttachments.CULTIVATION).setRealmStage(ranks.getOrThrow(ResourceKey.create(
                    MxtResourceKeys.REALM_STAGE, Identifier.parse("cofire:heti"))));
            PagodaChecks.guard(world, keeperSmith, tower);
        });
        for (int mistakes : new int[]{0, 2, 3, 6, 7}) {
            BlockPos desk = towerDesk.above(5 + mistakes * 3);
            world.setBlockAndUpdate(desk, CofireBlocks.FORGE_BENCH.get().defaultBlockState());
            Maker smith = new Maker("Grade" + mistakes, item("stride_core").getDefaultInstance(), 17);
            smith.setPos(desk.south(2).getBottomCenter());
            smith.setItemInHand(OFF_HAND, item("ore_hollow").getDefaultInstance());
            smith.getInventory().setItem(2, item("ore_root").getDefaultInstance());
            BiConsumer<Double, Double> cell = (x, z) -> smith.gameMode.useItemOn(
                    smith, world, smith.getMainHandItem(), MAIN_HAND,
                    new BlockHitResult(desk.getCenter().add(x, .5, z), Direction.UP, desk, false));
            if (mistakes == 7) {
                smith.setItemInHand(MAIN_HAND, item("pagoda_blank").getDefaultInstance());
                cell.accept(0.0, 0.0);
                check(smith.feedbackKey.equals("cofire.pagoda.empty"), "unworked pagoda");
                smith.setItemInHand(MAIN_HAND, item("stride_core").getDefaultInstance());
            }
            cell.accept(0.0, .35);
            helper.runAfterDelay(800, () -> {
                for (int n = 0; n < mistakes; n++) cell.accept(.35, 0.0);
                cell.accept(0.0, 0.0);
            });
            helper.runAfterDelay(1600, () -> cell.accept(0.0, -.35));
            if (mistakes == 7) {
                for (int n = 0; n < 3; n++) helper.runAfterDelay(2400 + 240 * n, () -> cell.accept(.35, 0.0));
                helper.runAfterDelay(2881, () -> check(smith.getMainHandItem().is(item("scrap"))
                        && smith.funds() == 0 && smith.getInventory().countItem(item("arms_mind_pagoda")) == 0, "pagoda scrap"));
                continue;
            }
            helper.runAfterDelay(2400, () -> {
                cell.accept(0.0, 0.0);
                ItemStack out = smith.getMainHandItem();
                String expected = switch (mistakes) {
                    case 0 -> "perfect";
                    case 2 -> "high";
                    case 3 -> "middle";
                    default -> "low";
                };
                check(out.is(item("arms_mind_pagoda")) && out.get(MxtDataComponents.QUALITY)
                        .is(Identifier.parse("cofire:" + expected)) && out.getMaxDamage() == (mistakes == 0 ? 13 : 12)
                        && out.get(DataComponents.CUSTOM_DATA).copyTag()
                        .getIntOr("cofire:forge_score", -1) == 100 - mistakes * 8, "pagoda grade " + expected + " " + smith.feedback);
            });
        }
        {
            BlockPos pad = table.above(28);
            BlockState nearState = world.getBlockState(pad);
            BlockState farState = world.getBlockState(pad.south(4));
            Zombie enemy = EntityType.ZOMBIE.create(world, EntitySpawnReason.COMMAND);
            enemy.setNoAi(true);
            enemy.setPos(pad.above().south(2).getBottomCenter());
            world.addFreshEntity(enemy);
            try {
                world.setBlockAndUpdate(pad, Blocks.STONE.defaultBlockState());
                world.setBlockAndUpdate(pad.south(4), Blocks.STONE.defaultBlockState());
                Maker learner = new Maker("SparkStudent", ItemStack.EMPTY, 12);
                learner.setPos(pad.above().getBottomCenter());
                learner.setYRot(0);
                learner.setXRot(0);
                Student spark = new Student(learner, "torch", 0);
                spark.castChecked("spark", 12, 1);
                check(enemy.isOnFire(), "first spark");
                enemy.clearFire();

                Maker fire = new Maker("Torch", ItemStack.EMPTY, 36);
                fire.setPos(pad.above().getBottomCenter());
                fire.setYRot(0);
                fire.setXRot(0);
                Student torch = new Student(fire, "torch", 4);
                torch.castChecked("wall", 0, 0);
                torch.castChecked("spark", 12, 0);
                check(enemy.isOnFire(), "spark ignition");
                torch.castChecked("wall", 24, 0);
                check(!enemy.isOnFire() && fire.getEffect(MobEffects.FIRE_RESISTANCE).getDuration() == 60, "torch recall");
                fire.tickCount = 4;
                TorchArt.tick(new PlayerTickEvent.Post(fire));
                check(enemy.isOnFire(), "wall reignition");
                enemy.clearFire();

                for (boolean ground : List.of(false, true)) {
                    Maker mage = new Maker("Thunder", ItemStack.EMPTY, 30);
                    mage.setPos(pad.above().getBottomCenter());
                    mage.setYRot(0);
                    mage.setXRot(22);
                    mage.setInvulnerable(false);
                    mage.connection.markClientLoaded();
                    mage.invulnerableTime = 0;
                    mage.setOnGround(true);
                    Student storm = new Student(mage, "thunder", ground ? 4 : 1);
                    storm.castChecked("arc", 0, 0);
                    storm.castChecked("poles", 8, ground ? 0 : 1);
                    if (ground) {
                        storm.castChecked("ground", 21, 0);
                        float hp = mage.getHealth();
                        mage.hurtServer(world, world.damageSources().lightningBolt(), 6);
                        check(mage.getHealth() == hp, "ground absorbs lightning");
                        mage.invulnerableTime = 0;
                        mage.hurtServer(world, world.damageSources().lightningBolt(), 6);
                        check(mage.getHealth() < hp, "ground consumed");
                    } else {
                        float hp = enemy.getHealth();
                        storm.castChecked("arc", 16, 1);
                        check(enemy.getHealth() < hp, "arc struck enemy");
                    }
                }
            } finally {
                enemy.discard();
                world.setBlockAndUpdate(pad, nearState);
                world.setBlockAndUpdate(pad.south(4), farState);
            }
        }
        {
            BlockPos wall = table.above(34).south(2);
            BlockState oldWall = world.getBlockState(wall);
            world.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
            ItemStack scroll = MxtItems.TALISMAN.get().getDefaultInstance();
            Holder.Reference<Talisman> emberDef = world.registryAccess().lookupOrThrow(MxtResourceKeys.TALISMAN)
                    .get(Identifier.parse("cofire:ember")).orElseThrow();
            scroll.set(MxtDataComponents.TALISMAN, new TalismanComponent(Optional.of(emberDef), TalismanComponent.TriggerMode.FIRE));
            Maker planter = new Maker("Planter", scroll, 30);
            planter.setPos(wall.north(2).below().getBottomCenter());
            planter.setYRot(0);
            planter.setXRot(0);
            Student seal = new Student(planter, "script", 4);
            seal.castChecked("plant", 0, 0);
            Zombie target = EntityType.HUSK.create(world, EntitySpawnReason.COMMAND);
            target.setNoAi(true);
            target.setNoGravity(true);
            target.setPos(planter.position().add(0, 0, 1));
            world.addFreshEntity(target);
            seal.castChecked("plant", 12, 0);
            check(planter.getMainHandItem().isEmpty(), "plant consumes scroll");
            long deadline = world.getGameTime() + 100;
            helper.runAfterDelay(99, () -> {
                check(target.getHealth() == target.getMaxHealth(), "early seal");
                if (world.getGameTime() < deadline) ScriptArt.tick(new PlayerTickEvent.Post(planter));
            });
            helper.runAfterDelay(100, () -> {
                try {
                    check(world.getGameTime() == deadline, "seal deadline");
                    ScriptArt.tick(new PlayerTickEvent.Post(planter));
                    check(target.getHealth() < target.getMaxHealth(), "seal hits marked target");
                } finally {
                    target.discard();
                    world.setBlockAndUpdate(wall, oldWall);
                }
            });
        }
        {
            Maker balanceStudent = new Maker("BalanceStudent", ItemStack.EMPTY, 16);
            Student balance = new Student(balanceStudent, "balance", 1);
            balance.castChecked("clear", 0, 0);
            balanceStudent.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 80));
            balanceStudent.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80));
            balance.castChecked("clear", 6, 1);
            balance.castChecked("purge", 10, 1);
            check(!balanceStudent.hasEffect(MobEffects.NAUSEA) && !balanceStudent.hasEffect(MobEffects.WEAKNESS), "balance training");

            Maker defender = new Maker("WardStudent", ItemStack.EMPTY, 30);
            Student ward = new Student(defender, "ward", 1);
            defender.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 80));
            ward.castChecked("fire", 0, 0);
            defender.removeEffect(MobEffects.FIRE_RESISTANCE);
            ward.castChecked("fire", 12, 1);
            ward.castChecked("stone", 18, 1);
        }
        {
            Maker self = new Maker("Balance", ItemStack.EMPTY, 50);
            Student art = new Student(self, "balance", 4);
            self.setHealth(8);
            self.setOnGround(true);
            self.setShiftKeyDown(true);
            self.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 100));
            self.addEffect(new MobEffectInstance(MobEffects.POISON, 100));
            art.castChecked("restore", 0, 0);
            check(self.funds() == 50 && self.getHealth() == 8, "unresolved signs");
            art.castChecked("clear", 6, 0);
            check(!self.hasEffect(MobEffects.BLINDNESS) && self.hasEffect(MobEffects.POISON), "before purge");
            art.castChecked("purge", 10, 0);
            check(!self.hasEffect(MobEffects.BLINDNESS) && !self.hasEffect(MobEffects.POISON)
                    && self.funds() == 34, "clear signs " + self.funds());
            art.castChecked("restore", 24, 0);
            check(self.funds() == 10 && self.getHealth() == 14, "renewal");
        }
        {
            Maker caster = new Maker("WardCaster", ItemStack.EMPTY, 50);
            Maker ally = new Maker("WardReceiver", ItemStack.EMPTY, 0);
            caster.setPos(table.above(20).getBottomCenter());
            caster.setYRot(0);
            ally.setPos(caster.position().add(0, 0, 2));
            ServerScoreboard board = world.getScoreboard();
            PlayerTeam team = board.addPlayerTeam("ward" + UUID.randomUUID().toString().substring(0, 6));
            board.addPlayerToTeam(caster.getScoreboardName(), team);
            board.addPlayerToTeam(ally.getScoreboardName(), team);
            world.addNewPlayer(ally);
            try {
                Student art = new Student(caster, "ward", 4);
                art.castChecked("fire", 12, 0);
                check(caster.getEffect(MobEffects.FIRE_RESISTANCE).getDuration() == 400, "before stone");
                art.castChecked("stone", 18, 0);
                check(caster.getEffect(MobEffects.RESISTANCE).getDuration() == 200, "before pass");
                art.castChecked("pass", 0, 0);
                check(caster.funds() == 20 && caster.hasEffect(MobEffects.RESISTANCE), "ward consent " + caster.funds());
                ally.setShiftKeyDown(true);
                ally.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 60));
                ally.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 60));
                art.castChecked("pass", 0, 0);
                check(caster.funds() == 20 && ally.getEffect(MobEffects.RESISTANCE).getDuration() == 60, "no ward overwrite");
                ally.removeEffect(MobEffects.RESISTANCE);
                caster.removeEffect(MobEffects.RESISTANCE);
                caster.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 73));
                art.castChecked("pass", 8, 0);
                check(caster.funds() == 12 && !caster.hasEffect(MobEffects.RESISTANCE)
                        && caster.hasEffect(MobEffects.FIRE_RESISTANCE)
                        && ally.getEffect(MobEffects.RESISTANCE).getDuration() == 73, "ward transfer");
            } finally {
                world.removePlayerImmediately(ally, Entity.RemovalReason.DISCARDED);
                board.removePlayerTeam(team);
            }
        }
        for (boolean line : new boolean[]{false, true}) {
            Maker blade = new Maker("Blade" + line, Items.IRON_SWORD.getDefaultInstance(), 32);
            blade.setPos(table.above(6).getBottomCenter());
            blade.setYRot(0);
            blade.setXRot(0);
            Zombie foe = EntityType.ZOMBIE.create(world, EntitySpawnReason.COMMAND);
            foe.setPos(blade.position().add(0, 0, 2));
            world.addFreshEntity(foe);
            try {
                Student art = new Student(blade, "sword", line ? 4 : 1);
                ResourceHolderAttachment wallet = blade.getData(SaturnAttachments.RESOURCE_HOLDER);
                Holder<Resource> mastery = art.mastery;
                Runnable pulse = art::pulse;
                pulse.run();
                Consumer<String> cast = art::cast;
                String follow = line ? "line" : "fold";
                cast.accept(follow);
                check(blade.funds() == 32 && wallet.get(mastery) == 1, "unmarked sword");
                cast.accept("lead");
                float after = foe.getHealth();
                check(after < foe.getMaxHealth() && blade.funds() == 24, "lead " + after + " qi " + blade.funds());
                if (!line) {
                    cast.accept(follow);
                    check(blade.funds() == 24 && wallet.get(mastery) == 2, "premature fold " + blade.funds() + " mastery " + wallet.get(mastery));
                }
                foe.invulnerableTime = 0;
                cast.accept(follow);
                if (line) {
                    foe.setPos(foe.position().add(0, 0, .5));
                    pulse.run();
                    foe.setPos(foe.position().add(0, 0, -1));
                    pulse.run();
                }
                check(foe.getHealth() < after && blade.funds() == (line ? 2 : 13), "sword " + follow + " qi " + blade.funds() + " hp " + foe.getHealth());
                check(wallet.get(mastery) == (line ? 1 : 3), "sword mastery " + follow + " " + wallet.get(mastery));
            } finally {
                foe.discard();
            }
        }
        for (int mode : List.of(0, 1, 2, 3, 4)) {
            Maker guard = new Maker("Guard" + mode, ItemStack.EMPTY, 32);
            Maker ward = new Maker("Ward" + mode, ItemStack.EMPTY, 0);
            ServerScoreboard board = world.getScoreboard();
            PlayerTeam team = board.addPlayerTeam("body" + UUID.randomUUID().toString().substring(0, 6));
            for (Maker member : List.of(guard, ward)) {
                board.addPlayerToTeam(member.getScoreboardName(), team);
                member.setInvulnerable(false);
                member.connection.markClientLoaded();
                member.setNoGravity(true);
            }
            guard.setPos(table.above(20).south(2).getBottomCenter());
            guard.setOnGround(true);
            guard.setYRot(0);
            guard.setXRot(0);
            ward.setPos(guard.position().add(0, 0, -2));
            ward.setShiftKeyDown(true);
            Student art = new Student(guard, "body", mode == 0 ? 1 : 4);
            art.pulse();
            art.cast("sink");
            check(guard.funds() == 32, "guard requires stance");
            helper.runAfterDelay(22, () -> {
                Zombie mob = EntityType.ZOMBIE.create(world, EntitySpawnReason.COMMAND);
                world.addNewPlayer(guard);
                world.addNewPlayer(ward);
                mob.setPos(guard.position().add(0, 0, 2));
                world.addFreshEntity(mob);
                try {
                    guard.setOnGround(true);
                    art.pulse();
                    double initialQi = guard.funds();
                    ResourceHolderAttachment practice = guard.getData(SaturnAttachments.RESOURCE_HOLDER);
                    double initialPractice = practice.get(art.mastery);
                    art.cast("sink");
                    check(guard.funds() == initialQi - 5, "sink " + guard.funds());
                    DamageSource attack = world.damageSources().mobAttack(mob);
                    float start = guard.getHealth();
                    guard.hurtServer(world, attack, 6);
                    check(guard.getHealth() == start - 2, "guard reduction " + mode + " " + guard.getHealth() + " " + guard.hasLineOfSight(mob) + " " + guard.position() + " " + mob.position());
                    guard.invulnerableTime = 0;
                    if (mode == 0) {
                        art.cast("move");
                        check(guard.funds() == initialQi - 15 && mob.getDeltaMovement().z > 1, "counter " + guard.funds());
                    } else {
                        art.cast("stand");
                        check(guard.funds() == initialQi - 23, "stand " + guard.funds());
                        if (mode == 2) {
                            ward.setShiftKeyDown(false);
                            art.pulse();
                            ward.setShiftKeyDown(true);
                        }
                        if (mode == 3) MartialArt.leave(new PlayerEvent.PlayerLoggedOutEvent(ward));
                        if (mode == 4) MartialArt.leave(new PlayerEvent.PlayerChangedDimensionEvent(
                                guard, world.dimension(), Level.NETHER));
                        float health = ward.getHealth();
                        ward.hurtServer(world, attack, 10);
                        check(ward.getHealth() == health - (mode == 1 ? 2 : 10) && guard.getHealth() == start - (mode == 1 ? 10 : 2),
                                "share " + mode + " " + guard.getHealth() + " " + ward.getHealth());
                    }
                    check(practice.get(art.mastery) == initialPractice + (mode == 0 ? 2 : 0), "body mastery");
                } finally {
                    mob.discard();
                    for (Maker member : List.of(guard, ward))
                        world.removePlayerImmediately(member, Entity.RemovalReason.DISCARDED);
                    board.removePlayerTeam(team);
                }
            });
        }
        for (int treatment : List.of(0, 1, 2, 3, 4)) {
            boolean interrupt = treatment != 0;
            ServerScoreboard board = world.getScoreboard();
            PlayerTeam team = board.addPlayerTeam("arts" + UUID.randomUUID().toString().substring(0, 6));
            Maker partner = new Maker("Patient" + treatment, ItemStack.EMPTY, 0);
            Maker actor = new Maker("Doctor" + treatment, ItemStack.EMPTY, 40);
            Student art = new Student(actor, "heal", 4);
            actor.setPos(table.above(24).east(treatment * 2).getBottomCenter());
            partner.setPos(actor.position().add(0, 0, 2));
            actor.setYRot(0);
            actor.setXRot(15);
            board.addPlayerToTeam(actor.getScoreboardName(), team);
            board.addPlayerToTeam(partner.getScoreboardName(), team);
            world.addNewPlayer(partner);
            partner.setInvulnerable(false);
            partner.connection.markClientLoaded();
            partner.setNoGravity(true);
            partner.setHealth(10);
            Arrow arrow = EntityType.ARROW.create(world, EntitySpawnReason.COMMAND);
            partner.invulnerableTime = 0;
            partner.hurtServer(world, world.damageSources().arrow(arrow, arrow), 3);
            check(FieldRemedy.bleeding(partner), "cut " + partner.getHealth());
            art.cast("read");
            check(actor.funds() == 40, "diagnosis needs consent");
            partner.setShiftKeyDown(true);
            check(actor.isAlliedTo(partner) && actor.hasLineOfSight(partner) && partner.isShiftKeyDown()
                            && partner.getBoundingBox().inflate(.2).intersects(actor.getEyePosition(), actor.getEyePosition().add(actor.getLookAngle().scale(3))),
                    "patient " + actor.isAlliedTo(partner) + " " + actor.hasLineOfSight(partner) + " " + partner.isShiftKeyDown() + " " + actor.position() + " " + partner.position());
            art.cast("read");
            check(actor.funds() == 36 && actor.feedbackKey.equals("cofire.diagnose"), "diagnosis " + actor.feedbackKey + " " + actor.funds());
            art.cast("thread");
            check(actor.funds() == 26, "thread " + actor.funds());
            helper.runAfterDelay(55, () -> {
                art.pulse();
                check(FieldRemedy.bleeding(partner), "premature thread");
            });
            helper.runAfterDelay(61, () -> {
                art.pulse();
                check(!FieldRemedy.bleeding(partner), "thread stop");
                ItemStack dose = MxtItems.PILL.get().getDefaultInstance();
                dose.set(MxtDataComponents.PILL, PillComponent.ofPill(
                        world.registryAccess().lookupOrThrow(MxtResourceKeys.PILL).get(Identifier.parse("cofire:dew")).orElseThrow()));
                actor.setItemInHand(MAIN_HAND, dose);
                art.cast("deliver");
                check(actor.funds() == 6, "deliver " + actor.funds());
                if (treatment == 2) HealingArt.leave(new PlayerEvent.PlayerLoggedOutEvent(partner));
                if (treatment == 3) HealingArt.leave(new PlayerEvent.PlayerChangedDimensionEvent(
                        actor, world.dimension(), Level.NETHER));
                if (treatment == 4) {
                    actor.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
                    art.pulse();
                    actor.setItemInHand(MAIN_HAND, dose);
                }
                if (treatment == 1) {
                    partner.setShiftKeyDown(false);
                    art.pulse();
                    partner.setShiftKeyDown(true);
                }
            });
            helper.runAfterDelay(143, () -> {
                try {
                    check(!actor.getMainHandItem().isEmpty(), "early dose");
                    float before = partner.getHealth();
                    art.pulse();
                    check(actor.getData(SaturnAttachments.RESOURCE_HOLDER).get(art.mastery) == 1, "max healing mastery");
                    check(PillService.toxicity(partner) == (interrupt ? 0 : 3), "dose toxicity");
                    check(actor.getMainHandItem().isEmpty() != interrupt && partner.getHealth() == before + (interrupt ? 0 : 5), "delivery " + interrupt);
                } finally {
                    world.removePlayerImmediately(partner, Entity.RemovalReason.DISCARDED);
                    board.removePlayerTeam(team);
                }
            });
        }

        {
            Maker inspector = new Maker("Inspector", item("g_tag").getDefaultInstance(), 0);
            ItemStack bag = Items.BUNDLE.getDefaultInstance();
            inspector.setItemInHand(OFF_HAND, bag);
            BiConsumer<String, String> inspect = (name, result) -> {
                ItemStack lot = new ItemStack(Items.PAPER, 3);
                lot.set(DataComponents.CUSTOM_NAME, Component.literal(name));
                bag.set(DataComponents.BUNDLE_CONTENTS,
                        new BundleContents(List.of(ItemStackTemplate.fromNonEmptyStack(lot))));
                inspector.feedbackKey = "";
                NeoForge.EVENT_BUS.post(
                        new PlayerInteractEvent.RightClickItem(inspector, MAIN_HAND));
                check(inspector.feedbackKey.equals("cofire.fieldtool." + result), "bundle " + result + " got " + inspector.feedbackKey);
            };
            inspect.accept("A", "sealed");
            inspect.accept("A", "intact");
            inspect.accept("B", "broken");
            inspect.accept("A", "broken");
        }
        {
            BlockPos spot = table.above(14);
            ItemStack cabin = item("travel_oath_cabin").getDefaultInstance();
            Maker host = new Maker("Host", cabin, 0);
            host.getData(MxtAttachments.CULTIVATION).setRealmStage(ranks.get(Identifier.parse("cofire:dujie")).orElseThrow());
            host.setPos(spot.getBottomCenter());
            host.setOnGround(true);
            host.invoke(false);
            check(host.feedbackKey.endsWith(".qi_cost") && cabin.getDamageValue() == 0, "unfunded cabin " + host.feedbackKey);
            host.funds(3);
            host.invoke(false);
            check(host.funds() == 0 && cabin.getDamageValue() == 1, "open cabin " + host.feedbackKey);
            for (int k = 0; k < 10; k++) host.getCooldowns().tick();
            host.setPos(spot.east(3).getBottomCenter());
            Maker guest = new Maker("Guest", ItemStack.EMPTY, 0);
            guest.setPos(spot.getBottomCenter());
            world.addNewPlayer(guest);
            try {
                host.invoke(true);
                check(host.feedbackKey.endsWith(".occupied"), "guest " + host.feedbackKey);
            } finally {
                world.removePlayerImmediately(guest, Entity.RemovalReason.DISCARDED);
            }
            ItemEntity loose = new ItemEntity(world, spot.getX() + .5, spot.getY(), spot.getZ() + .5, new ItemStack(Items.PAPER));
            world.addFreshEntity(loose);
            host.invoke(true);
            loose.discard();
            check(host.feedbackKey.endsWith(".goods"), "loose goods " + host.feedbackKey);
            BlockState old = world.getBlockState(spot);
            world.setBlockAndUpdate(spot, CofireBlocks.DRYING_RACK.get().defaultBlockState());
            try {
                ((DryingRack.Rack) world.getBlockEntity(spot))
                        .hang(host, spot, UUID.randomUUID(), new ItemStack(Items.PAPER), 100);
                host.invoke(true);
                check(host.feedbackKey.endsWith(".sheets"), "rack " + host.feedbackKey);
            } finally {
                world.setBlockAndUpdate(spot, old);
            }
            List<ItemEntity> sheets = world.getEntitiesOfClass(ItemEntity.class,
                    new AABB(spot).inflate(1), e -> e.isAlive() && e.getItem().is(item("waste_paper")));
            check(sheets.size() == 1, "sheet dropped by rack");
            sheets.getFirst().discard();
            host.invoke(true);
            check(host.feedbackKey.endsWith(".folded") && cabin.getDamageValue() == 1, "fold " + host.feedbackKey);
        }
        {
            ItemStack box = item("travel_marrow_box").getDefaultInstance();
            box.setDamageValue(box.getMaxDamage() - 1);
            Maker porter = new Maker("Porter", box, 3);
            porter.setPos(table.above(18).getBottomCenter());
            porter.setItemInHand(OFF_HAND, new ItemStack(Items.GLASS, 2));
            porter.invoke(false);
            porter.invoke(false);
            check(porter.getOffhandItem().isEmpty() && porter.funds() == 0, "load two glass");
            porter.invoke(false);
            check(porter.getOffhandItem().is(Items.GLASS) && !box.isEmpty(), "partial unloading");
            porter.setItemInHand(OFF_HAND, ItemStack.EMPTY);
            Runnable impact = () -> NeoForge.EVENT_BUS.post(
                    new LivingDamageEvent.Post(porter,
                            new DamageContainer(world.damageSources().fall(), 3)));
            impact.run();
            check(porter.feedbackKey.endsWith(".cushion"), "padding " + porter.feedbackKey);
            impact.run();
            List<ItemEntity> glass = world.getEntitiesOfClass(ItemEntity.class,
                    porter.getBoundingBox().inflate(2), e -> e.getItem().is(Items.GLASS));
            check(box.isEmpty() && glass.size() == 1 && glass.getFirst().getItem().getCount() == 1, "spill " + porter.feedbackKey);
            glass.getFirst().discard();
            ItemStack spare = item("travel_marrow_box").getDefaultInstance();
            spare.setDamageValue(spare.getMaxDamage() - 1);
            porter.setItemInHand(MAIN_HAND, spare);
            porter.funds(3);
            porter.setItemInHand(OFF_HAND, new ItemStack(Items.GLASS_BOTTLE));
            porter.invoke(false);
            porter.invoke(false);
            check(spare.isEmpty() && porter.getOffhandItem().is(Items.GLASS_BOTTLE), "last wear unload");
        }
        {
            ServerScoreboard board = world.getScoreboard();
            PlayerTeam team = board.addPlayerTeam("shift" + UUID.randomUUID().toString().substring(0, 6));
            Maker prior = new Maker("Prior", item("g_watch").getDefaultInstance(), 0);
            Maker next = new Maker("Relief", item("g_watch").getDefaultInstance(), 0);
            DeferredHolder<MobEffect, MobEffect> silence = CofireControlEffects.SILENCE;
            prior.getData(MxtAttachments.CULTIVATION).setRealmStage(ranks.getOrThrow(
                    ResourceKey.create(MxtResourceKeys.REALM_STAGE, Identifier.parse("cofire:yuanying"))));
            Consumer<Maker> ring = actor -> {
                actor.feedbackKey = "";
                NeoForge.EVENT_BUS.post(
                        new PlayerInteractEvent.RightClickItem(actor, MAIN_HAND));
            };
            prior.setShiftKeyDown(true);
            next.setShiftKeyDown(true);
            ring.accept(prior);
            check(prior.feedbackKey.endsWith(".team"), "duty needs team");
            board.addPlayerToTeam(prior.getScoreboardName(), team);
            board.addPlayerToTeam(next.getScoreboardName(), team);
            ring.accept(prior);
            check(prior.feedbackKey.endsWith(".on"), "duty start");
            prior.setShiftKeyDown(false);
            prior.setItemInHand(MAIN_HAND, item("g_drum").getDefaultInstance());
            prior.addEffect(new MobEffectInstance(silence, 100));
            ring.accept(prior);
            check(prior.feedbackKey.endsWith(".silent"), "muted shift " + prior.feedbackKey);
            prior.removeEffect(silence);
            world.addNewPlayer(next);
            ring.accept(prior);
            check(next.feedbackKey.endsWith(".offer"), "shift offer " + prior.feedbackKey);
            helper.runAfterDelay(40, () -> {
                try {
                    ring.accept(next);
                    check(next.feedbackKey.endsWith(".miss"), "expired shift " + next.feedbackKey);
                } finally {
                    world.removePlayerImmediately(next, Entity.RemovalReason.DISCARDED);
                    board.removePlayerTeam(team);
                }
            });
        }
        {
            BlockPos pos = table.above(8);
            BlockState old = world.getBlockState(pos);
            ItemStack dust = new ItemStack(CofireItems.FIND_PALE_MOTH.get(), 3);
            Maker depositor = new Maker("Deposit", dust, 0);
            depositor.setPos(pos.south().getBottomCenter());
            depositor.setItemInHand(OFF_HAND, new ItemStack(Items.PAPER, 3));
            Runnable deposit = () -> useOn(depositor, pos, Direction.UP, pos.getCenter());
            try {
                BlockState state = Blocks.BARREL.defaultBlockState();
                world.setBlockAndUpdate(pos, state);
                world.setBlockEntity(new BarrelBlockEntity(pos, state) {
                    @Override
                    public boolean canOpen(@NonNull Player actor) {
                        return false;
                    }
                });
                deposit.run();
                check(dust.getCount() == 3 && depositor.getOffhandItem().getCount() == 3 && WaymarkFind.depositPosition(depositor) == null, "closed barrel");
                BarrelBlockEntity barrel = new BarrelBlockEntity(pos, state);
                world.setBlockEntity(barrel);
                deposit.run();
                check(pos.equals(WaymarkFind.depositPosition(depositor)) && dust.getCount() == 2 && depositor.getOffhandItem().getCount() == 2, "deposit " + depositor.feedbackKey);
                barrel.removeItemNoUpdate(0);
                check(WaymarkFind.depositPosition(depositor) == null, "collected goods");
                deposit.run();
                check(pos.equals(WaymarkFind.depositPosition(depositor)), "renew deposit");
                BarrelBlockEntity replacement = new BarrelBlockEntity(pos, state);
                replacement.setItem(0, barrel.removeItemNoUpdate(0));
                world.setBlockEntity(replacement);
                check(WaymarkFind.depositPosition(depositor) == null, "replacement loses marker");
                replacement.clearContent();
            } finally {
                world.setBlockAndUpdate(pos, old);
            }
        }
        Maker sentinel = new Maker("WardTime", item("arms_mind_pagoda").getDefaultInstance(), 0);
        sentinel.setPos(towerDesk.south(7).getBottomCenter());
        sentinel.getData(MxtAttachments.CULTIVATION).setRealmStage(ranks.getOrThrow(ResourceKey.create(
                MxtResourceKeys.REALM_STAGE, Identifier.parse("cofire:heti"))));
        sentinel.setShiftKeyDown(true);
        DeferredHolder<MobEffect, MobEffect> muted = CofireControlEffects.SILENCE;
        Runnable pulseFlag = () -> NeoForge.EVENT_BUS.post(
                new PlayerTickEvent.Post(sentinel));
        helper.runAfterDelay(100, () -> sentinel.getMainHandItem().use(world, sentinel, MAIN_HAND));
        helper.runAfterDelay(160, () -> {
            sentinel.addEffect(new MobEffectInstance(muted, 15));
            check(sentinel.hasEffect(muted), "ward expires after 60 ticks");
            sentinel.removeEffect(muted);
            for (int n = 0; n < 340; n++) sentinel.getCooldowns().tick();
            sentinel.getMainHandItem().use(world, sentinel, MAIN_HAND);
            sentinel.setItemInHand(MAIN_HAND, item("g_silence").getDefaultInstance());
        });
        helper.runAfterDelay(219, () -> {
            sentinel.getMainHandItem().use(world, sentinel, MAIN_HAND);
            check(!sentinel.hasEffect(muted), "ward still protects at 59 ticks");
        });
        helper.runAfterDelay(258, () -> {
            pulseFlag.run();
            check(!sentinel.hasEffect(muted), "same banner suppressed for 39 ticks");
        });
        helper.runAfterDelay(259, () -> {
            pulseFlag.run();
            check(sentinel.hasEffect(muted), "banner resumes after 40 ticks");
        });
        BlockPos badDesk = towerDesk.north(5);
        world.setBlockAndUpdate(badDesk, CofireBlocks.FORGE_BENCH.get().defaultBlockState());
        Maker tuner = new Maker("Misheard", item("chime_blank").getDefaultInstance(), 21);
        tuner.setPos(badDesk.south(2).getBottomCenter());
        DoubleConsumer sound = z -> tuner.gameMode.useItemOn(tuner, world, tuner.getMainHandItem(), MAIN_HAND,
                new BlockHitResult(badDesk.getCenter().add(0, .5, z), Direction.UP, badDesk, false));
        sound.accept(0);
        check(tuner.feedbackKey.equals("cofire.chime.empty"), "unworked blank");
        tuner.setItemInHand(MAIN_HAND, item("thunder_sand").getDefaultInstance());
        tuner.setItemInHand(OFF_HAND, item("ore_root").getDefaultInstance());
        tuner.getInventory().setItem(2, item("ore_axis").getDefaultInstance());
        sound.accept(.35);
        for (int attempt = 0; attempt < 3; attempt++) {
            int start = 2560 + attempt * 300;
            helper.runAfterDelay(start, () -> sound.accept(0));
            helper.runAfterDelay(start + 20, () -> {
                sound.accept(0);
                if (start < 3160) {
                    check(tuner.feedbackKey.equals("cofire.chime.adjust"), "retune required");
                    sound.accept(-.35);
                } else check(tuner.getMainHandItem().is(item("scrap")) && tuner.funds() == 0
                        && tuner.getInventory().countItem(item("arms_peak_chime")) == 0, "third failure scraps blank " + tuner.feedback);
            });
        }
        BlockPos flagDesk = stepPos.south(6);
        world.setBlockAndUpdate(flagDesk, Blocks.SMITHING_TABLE.defaultBlockState());
        Maker weaver = new Maker("Weaver", new ItemStack(item("moon_silk"), 2), 0);
        weaver.setPos(flagDesk.above().getBottomCenter());
        weaver.setItemInHand(OFF_HAND, item("cell").getDefaultInstance());
        weaver.getInventory().setItem(3, item("timber").getDefaultInstance());
        weaver.setShiftKeyDown(true);
        Runnable stitch = () -> {
            BlockHitResult hit = new BlockHitResult(flagDesk.getCenter().add(0, .5, 0), Direction.UP, flagDesk, false);
            PlayerInteractEvent.RightClickBlock event = new PlayerInteractEvent.RightClickBlock(weaver, MAIN_HAND, flagDesk, hit);
            NeoForge.EVENT_BUS.post(event);
            check(event.isCanceled(), "banner stitch");
        };
        FormationWorldAttachment bannerWards = world.getData(MxtAttachments.FORMATION_WORLD);
        FormationInstance bannerWard = WardTests.protection();
        BlockPos protectedDesk = flagDesk.west(5);
        check(bannerWards.put(protectedDesk, bannerWard), "guard desk");
        try {
            stitch.run();
            check(!weaver.hasData(CofireAttachments.BANNER_STITCH.get()), "protected stitch");
        } finally {
            bannerWards.remove(protectedDesk);
        }
        stitch.run();
        helper.runAfterDelay(2799, () -> {
            stitch.run();
            check(weaver.getMainHandItem().getCount() == 2 && !weaver.getOffhandItem().isEmpty(), "banner not ready");
        });
        helper.runAfterDelay(2800, () -> {
            stitch.run();
            ItemStack flag = weaver.getMainHandItem();
            check(flag.is(item("g_silence")) && weaver.getInventory().getItem(3).isEmpty()
                    && weaver.getOffhandItem().isEmpty(), "banner settlement " + weaver.feedback);
            flag.use(world, weaver, MAIN_HAND);
            check(!flag.isDamaged(), "banner realm");
            weaver.getData(MxtAttachments.CULTIVATION).setRealmStage(ranks.getOrThrow(ResourceKey.create(
                    MxtResourceKeys.REALM_STAGE, Identifier.parse("cofire:yuanying"))));
            DeferredHolder<MobEffect, MobEffect> silence = CofireControlEffects.SILENCE;
            Cow cow = EntityType.COW.create(world, EntitySpawnReason.COMMAND);
            cow.setPos(weaver.position().add(3.01, 0, 0));
            BlockPos casterEdge = weaver.blockPosition().west(5);
            check(bannerWards.put(casterEdge, bannerWard), "guard caster");
            try {
                flag.use(world, weaver, MAIN_HAND);
                check(!flag.isDamaged() && !weaver.getCooldowns().isOnCooldown(flag)
                        && !weaver.hasData(CofireAttachments.BANNER_UNTIL.get()), "no cost inside ward");
            } finally {
                bannerWards.remove(casterEdge);
            }
            check(world.addFreshEntity(cow), "banner target");
            try {
                flag.use(world, weaver, MAIN_HAND);
                check(!cow.hasEffect(silence) && weaver.hasEffect(silence) && flag.getDamageValue() == 1
                        && weaver.getCooldowns().isOnCooldown(flag), "banner edge");
                cow.setPos(weaver.position().add(3, 0, 0));
                BlockPos targetEdge = cow.blockPosition().east(5);
                check(bannerWards.put(targetEdge, bannerWard), "guard target");
                try {
                    NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(weaver));
                    check(!cow.hasEffect(silence), "ward blocks incoming silence");
                } finally {
                    bannerWards.remove(targetEdge);
                }
                NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(weaver));
                check(cow.hasEffect(silence), "entered banner");
                VanillaGameEvent event = new VanillaGameEvent(world,
                        GameEvent.STEP, cow.position(),
                        GameEvent.Context.of(cow));
                NeoForge.EVENT_BUS.post(event);
                check(event.isCanceled(), "silent steps");
                Maker second = new Maker("SecondWeaver", item("g_silence").getDefaultInstance(), 0);
                second.setPos(weaver.position());
                second.setShiftKeyDown(true);
                second.getData(MxtAttachments.CULTIVATION).setRealmStage(ranks.getOrThrow(ResourceKey.create(
                        MxtResourceKeys.REALM_STAGE, Identifier.parse("cofire:yuanying"))));
                second.getMainHandItem().use(world, second, MAIN_HAND);
                check(second.hasEffect(silence), "second banner active");
                check(bannerWards.put(casterEdge, bannerWard), "ward after activation");
                try {
                    second.removeEffect(silence);
                    NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(second));
                    check(!second.hasEffect(silence) && !second.hasData(CofireAttachments.BANNER_UNTIL.get()),
                            "ward interrupts active banner");
                } finally {
                    bannerWards.remove(casterEdge);
                }
            } finally {
                cow.discard();
            }
        });
        helper.runAfterDelay(2920, () -> {
            weaver.removeEffect(CofireControlEffects.SILENCE);
            NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(weaver));
            check(!weaver.hasEffect(CofireControlEffects.SILENCE), "banner expired");
        });
        Maker walker = new Maker("StepSmith", item("herb_echo").getDefaultInstance(), 25);
        walker.primeLesson("arms_peak_chime");
        walker.setPos(stepPos.above().getBottomCenter());
        walker.setOnGround(true);
        walker.setItemInHand(OFF_HAND, item("coil").getDefaultInstance());
        Inventory pack = walker.getInventory();
        pack.setItem(1, item("signal_tab").getDefaultInstance());
        pack.setItem(2, Items.SHEARS.getDefaultInstance());
        pack.setItem(3, item("lining_hide").getDefaultInstance());
        Runnable stepClick = () -> {
            BlockHitResult hit = new BlockHitResult(stepPos.getCenter().add(0, .5, 0), Direction.UP, stepPos, false);
            PlayerInteractEvent.RightClickBlock event = new PlayerInteractEvent.RightClickBlock(walker, MAIN_HAND, stepPos, hit);
            NeoForge.EVENT_BUS.post(event);
            check(event.isCanceled(), "step click");
        };
        Runnable pulseStep = () -> NeoForge.EVENT_BUS.post(
                new PlayerTickEvent.Post(walker));
        DoubleConsumer fit = z -> walker.gameMode.useItemOn(walker, world, walker.getMainHandItem(), MAIN_HAND,
                new BlockHitResult(frame.getCenter().add(0, .5, z), Direction.UP, frame, false));
        stepClick.run();
        helper.runAfterDelay(5, () -> {
            walker.setOnGround(false);
            pulseStep.run();
        });
        helper.runAfterDelay(10, () -> {
            walker.setOnGround(true);
            pulseStep.run();
            check(walker.funds() == 25 && pack.countItem(item("signal_tab")) == 1, "missed beat");
            walker.setOnGround(false);
            pulseStep.run();
        });
        helper.runAfterDelay(20, () -> {
            walker.setOnGround(true);
            pulseStep.run();
            check(walker.funds() == 17 && pack.countItem(item("stride_core")) == 1 && pack.getItem(2).getDamageValue() == 1
                    && walker.getOffhandItem().isEmpty(), "step trimmed " + walker.feedback + " " + walker.funds() + " " + walker.getMainHandItem());
            walker.setItemInHand(OFF_HAND, item("ore_ring").getDefaultInstance());
            walker.funds(14);
            fit.accept(.35);
            check(walker.funds() == 14 && pack.countItem(item("stride_core")) == 1 && pack.countItem(item("lining_hide")) == 1, "boot funds");
            walker.funds(17);
            fit.accept(.35);
            check(walker.funds() == 2 && walker.getOffhandItem().isEmpty() && pack.countItem(item("lining_hide")) == 0
                    && walker.getMainHandItem().is(item("boot_blank")), "boot prepaid " + walker.feedback);
            for (int n = 0; n < 3; n++) {
                Maker tester = new Maker("Boot" + n, walker.getMainHandItem().copy(), 0);
                tester.setPos(frame.south(2).getBottomCenter());
                DoubleConsumer tap = z -> tester.gameMode.useItemOn(tester, world, tester.getMainHandItem(), MAIN_HAND,
                        new BlockHitResult(frame.getCenter().add(0, .5, z), Direction.UP, frame, false));
                helper.startSequence().thenExecuteAfter(2059, () -> {
                    tap.accept(0);
                    check(tester.feedbackKey.equals("cofire.step.wait"), "boot setting");
                });
                int failures = n == 2 ? 3 : n;
                for (int k = 0; k <= Math.min(failures, 2); k++) {
                    boolean fail = k < failures;
                    int start = 2060 + k * 250;
                    helper.startSequence().thenExecuteAfter(start, () -> {
                        if (fail) tap.accept(-.35);
                        tap.accept(0);
                        check(tester.feedbackKey.equals("cofire.step.press"), "boot pressure " + tester.feedback);
                    });
                    helper.startSequence().thenExecuteAfter(start + 39, () -> {
                        tap.accept(-.35);
                        check(tester.feedbackKey.equals("cofire.step.early"), "early lift");
                    });
                    helper.startSequence().thenExecuteAfter(start + 40, () -> {
                        tap.accept(-.35);
                        if (tester.feedbackKey.equals("cofire.step.false_fit")) {
                            tap.accept(.35);
                            check(tester.feedbackKey.equals("cofire.step.lining"), "missing lining");
                            tester.getInventory().setItem(1, item("lining_hide").getDefaultInstance());
                            tap.accept(.35);
                            check(tester.feedbackKey.equals("cofire.step.repair") && tester.getInventory().getItem(1).isEmpty(), "paid reseat");
                        }
                    });
                }
                helper.startSequence().thenExecuteAfter(2601, () -> {
                    ItemStack result = tester.getMainHandItem();
                    if (failures == 3) check(result.is(item("scrap")), "boot scrap " + tester.feedback);
                    else check(result.is(item("arms_anchor_boots")) && result.get(DataComponents.CUSTOM_DATA)
                            .copyTag().getIntOr("cofire:forge_score", -1) == 100 - failures * 8, "boot score " + tester.feedback);
                });
            }
            // Independent equipment checks run while the fitting cases cure.
            walker.setItemInHand(MAIN_HAND, item("arms_anchor_boots").getDefaultInstance());
        });
        helper.runAfterDelay(102, () -> {
            EquipmentSlot feet = EquipmentSlot.FEET;
            ItemStack boots = walker.getMainHandItem();
            walker.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
            walker.setItemSlot(feet, boots);
            walker.setShiftKeyDown(true);
            stepClick.run();
            check(walker.funds() == 2 && !boots.isDamaged(), "boot realm");
            walker.getData(MxtAttachments.CULTIVATION).setRealmStage(ranks.getOrThrow(ResourceKey.create(
                    MxtResourceKeys.REALM_STAGE, Identifier.parse("cofire:heti"))));
            walker.funds(6);
            walker.setOnGround(true);
            stepClick.run();
            check(walker.funds() == 4 && boots.getDamageValue() == 1 && walker.getCooldowns().isOnCooldown(boots), "brace " + walker.feedback);
            walker.setDeltaMovement(Vec3.ZERO);
            walker.knockback(.6, 1, 0);
            check(Math.abs(walker.getDeltaMovement().x + .24) < .001 && Math.abs(walker.getDeltaMovement().y - .4) < .001, "partial brace " + walker.getDeltaMovement());
            walker.setDeltaMovement(Vec3.ZERO);
            walker.knockback(.3, 1, 0);
            check(Math.abs(walker.getDeltaMovement().x + .3) < .001, "single brace");
            for (int i = 0; i < 280; i++) walker.getCooldowns().tick();
            walker.setOnGround(true);
            stepClick.run();
            walker.setOnGround(false);
            pulseStep.run();
            walker.setOnGround(true);
            walker.setDeltaMovement(Vec3.ZERO);
            walker.knockback(.3, 1, 0);
            check(walker.funds() == 2 && Math.abs(walker.getDeltaMovement().x + .3) < .001, "air breaks brace");
            ServerExplosion explosion = new ServerExplosion(world, null, null, null, walker.position(), 2, false,
                    Explosion.BlockInteraction.KEEP);
            UnaryOperator<Vec3> blast = v -> {
                ExplosionKnockbackEvent event = new ExplosionKnockbackEvent(world, explosion, walker, v, List.of());
                NeoForge.EVENT_BUS.post(event);
                return event.getKnockbackVelocity();
            };
            Runnable renew = () -> {
                for (int i = 0; i < 280; i++) walker.getCooldowns().tick();
                walker.setOnGround(true);
                walker.setDeltaMovement(Vec3.ZERO);
                stepClick.run();
            };
            walker.funds(10);
            renew.run();
            Vec3 low = new Vec3(.3, .12, .4);
            check(blast.apply(low).distanceTo(new Vec3(.084, .12, .112)) < .00001, "oblique blast at lift threshold");
            check(blast.apply(low).equals(low), "blast consumes brace once");
            renew.run();
            Vec3 high = new Vec3(.3, .121, .4);
            check(blast.apply(high).equals(high) && blast.apply(low).equals(low), "blast lift breaks brace");
            renew.run();
            walker.setPos(walker.position().add(.13, 0, 0));
            check(blast.apply(low).equals(low), "moving cancels brace");
            renew.run();
            check(blast.apply(new Vec3(.15, 0, 0)).equals(Vec3.ZERO), "weak blast fully resisted");
            renew.run();
            check(walker.funds() == 0 && boots.getDamageValue() == 7, "brace costs and cooldown");
            helper.startSequence().thenExecuteAfter(40, () -> check(blast.apply(low).equals(low), "brace expires at 40 ticks"));
        });
        helper.runAfterDelay(300, () -> {
            walker.setShiftKeyDown(false);
            walker.setItemInHand(MAIN_HAND, pack.removeItem(8, 1));
            walker.setItemInHand(OFF_HAND, item("ore_root").getDefaultInstance());
            pack.setItem(7, item("ore_axis").getDefaultInstance());
            walker.funds(20);
            fit.accept(.35);
            check(walker.funds() == 20 && !walker.getOffhandItem().isEmpty() && pack.countItem(item("ore_axis")) == 1, "chime insufficient qi");
            walker.funds(21);
            fit.accept(.35);
            check(walker.funds() == 0 && walker.getMainHandItem().is(item("chime_blank")) && walker.getOffhandItem().isEmpty()
                    && pack.getItem(7).isEmpty(), "chime paid once at start " + walker.feedback);
        });
        helper.runAfterDelay(2859, () -> fit.accept(0));
        helper.runAfterDelay(2860, () -> fit.accept(0));
        helper.runAfterDelay(2920, () -> {
            fit.accept(0);
            fit.accept(0);
        });
        helper.runAfterDelay(3020, () -> {
            fit.accept(0);
            check(walker.feedbackKey.equals("cofire.chime.adjust"), "uneven chime " + walker.feedback);
            fit.accept(-.35);
            world.setBlockAndUpdate(frame, Blocks.AIR.defaultBlockState());
            world.setBlockAndUpdate(frame, CofireBlocks.FORGE_BENCH.get().defaultBlockState());
            RegistryOps<Tag> ops = world.registryAccess().createSerializationContext(NbtOps.INSTANCE);
            Tag saved = ItemStack.CODEC.encodeStart(ops, walker.getMainHandItem()).getOrThrow();
            walker.setItemInHand(MAIN_HAND, ItemStack.CODEC.parse(ops, saved).getOrThrow());
        });
        helper.runAfterDelay(3299, () -> {
            fit.accept(0);
            check(walker.feedbackKey.equals("cofire.chime.repair"), "repair not ready");
        });
        helper.runAfterDelay(3300, () -> fit.accept(0));
        helper.runAfterDelay(3380, () -> {
            fit.accept(0);
            fit.accept(0);
        });
        helper.runAfterDelay(3460, () -> {
            fit.accept(0);
            fit.accept(0);
        });
        helper.runAfterDelay(3540, () -> {
            fit.accept(0);
            check(pack.countItem(item("arms_peak_chime")) == 1 && walker.getOffhandItem().isEmpty()
                    && pack.getItem(7).isEmpty() && walker.funds() == 0, "chime settlement " + walker.feedback);
            ItemStack bell = walker.getMainHandItem();
            walker.teach(bell, 121);
            check(bell.get(MxtDataComponents.QUALITY).is(Identifier.parse("cofire:high"))
                    && bell.get(DataComponents.CUSTOM_DATA).copyTag().getIntOr("cofire:forge_score", 0) == 92, "retuned chime grade");
            check(bell.is(item("arms_peak_chime")), "chime in hand");
            bell.use(world, walker, MAIN_HAND);
            check(!walker.isUsingItem(), "chime realm");
            walker.getData(MxtAttachments.CULTIVATION).setRealmStage(ranks.getOrThrow(ResourceKey.create(
                    MxtResourceKeys.REALM_STAGE, Identifier.parse("cofire:dujie"))));
            bell.use(world, walker, MAIN_HAND);
            check(walker.isUsingItem(), "chime started");
            DeferredHolder<MobEffect, MobEffect> silence = CofireControlEffects.SILENCE;
            walker.addEffect(new MobEffectInstance(silence, 30));
            bell.getItem().onUseTick(world, walker, bell, 19);
            check(!walker.isUsingItem() && !bell.isDamaged(), "chime interrupted");
            walker.removeEffect(silence);
            ChimeChecks.relief(world, walker, bell);
        });
        helper.runAfterDelay(200, () -> {
            walker.setShiftKeyDown(true);
            world.setBlockAndUpdate(stepPos.below(), Blocks.STONE.defaultBlockState());
            world.setBlockAndUpdate(stepPos, Blocks.GRINDSTONE.defaultBlockState());
            walker.setItemInHand(MAIN_HAND, item("bolt_glass").getDefaultInstance());
            walker.setItemInHand(OFF_HAND, new ItemStack(item("nature_calm"), 2));
            stepClick.run();
            world.setBlockAndUpdate(stepPos.west(), Blocks.WATER_CAULDRON.defaultBlockState());
            stepClick.run();
            helper.startSequence().thenExecuteAfter(39, () -> {
                stepClick.run();
                check(walker.getOffhandItem().getCount() == 2 && pack.countItem(item("thunder_sand")) == 0, "cold mill early");
            });
            helper.startSequence().thenExecuteAfter(40, () -> {
                stepClick.run();
                check(walker.getOffhandItem().getCount() == 1 && pack.countItem(item("thunder_sand")) == 1, "vein glass");
                ItemStack firstBatch = walker.getMainHandItem();
                if (!firstBatch.isEmpty()) {
                    check(firstBatch.is(item("thunder_sand")) && pack.getItem(8).isEmpty(), "store first batch");
                    pack.setItem(8, firstBatch);
                }
                walker.setItemInHand(MAIN_HAND, CofireBlocks.BOLT_GLASS.get().asItem().getDefaultInstance());
                stepClick.run();
            });
            helper.startSequence().thenExecuteAfter(80, () -> {
                stepClick.run();
                check(walker.getOffhandItem().isEmpty() && pack.countItem(item("thunder_sand")) == 2, "rod glass");
            });
        });
        helper.runAfterDelay(150, () -> {
            ItemStack shoes = walker.getItemBySlot(EquipmentSlot.FEET);
            DataComponentType<CustomData> custom = DataComponents.CUSTOM_DATA;
            IntSupplier offset = () -> shoes.get(custom).copyTag().getIntOr("cofire:first_step", 99);
            Runnable step = () -> walker.gameEvent(GameEvent.STEP);
            walker.setShiftKeyDown(false);
            walker.setItemInHand(MAIN_HAND, new ItemStack(item("stride_core"), 2));
            stepClick.run();
            stepClick.run();
            check(walker.getMainHandItem().getCount() == 1 && offset.getAsInt() == 99, "fit once");
            helper.startSequence().thenExecuteAfter(3, () -> {
                step.run();
                check(offset.getAsInt() == 3, "late footfall");
            });
            helper.startSequence().thenExecuteAfter(6, () -> {
                step.run();
                walker.setItemInHand(MAIN_HAND, Items.CLOCK.getDefaultInstance());
                stepClick.run();
                check(offset.getAsInt() == 3, "retain first step");
                walker.setShiftKeyDown(true);
                stepClick.run();
                check(offset.getAsInt() == 99, "reset spring");
            });
            helper.startSequence().thenExecuteAfter(24, () -> {
                step.run();
                check(offset.getAsInt() == -2, "early footfall");
                walker.wetFeet = true;
                pulseStep.run();
                CustomData data = shoes.getOrDefault(custom, CustomData.EMPTY);
                check(!data.contains("cofire:spring_start") && !data.contains("cofire:first_step")
                        && shoes.getDamageValue() == 7 && !shoes.isEmpty(), "water destroys only spring");
                walker.wetFeet = false;
            });
        });
        BlockPos bowPos = table.above(6);
        world.setBlockAndUpdate(bowPos, CofireBlocks.FORGE_BENCH.get().defaultBlockState());
        world.setBlockAndUpdate(bowPos.below(), Blocks.CAMPFIRE.defaultBlockState());
        Maker bowyer = new Maker("Bowyer", item("ore_spring").getDefaultInstance(), 11);
        bowyer.primeLesson("arms_spider_bow");
        bowyer.setPos(bowPos.south(2).getCenter());
        bowyer.setItemInHand(OFF_HAND, item("timber").getDefaultInstance());
        Inventory kit = bowyer.getInventory();
        kit.setItem(1, item("split_tongs").getDefaultInstance());
        kit.setItem(2, new ItemStack(item("beast_spider_b"), 2));
        kit.setItem(3, new ItemStack(Items.CHARCOAL, 2));
        IntConsumer knot = cell -> bowyer.gameMode.useItemOn(bowyer, world, bowyer.getMainHandItem(), MAIN_HAND,
                new BlockHitResult(bowPos.getCenter().add((cell % 3 - 1) * .35, .5, (cell / 3 - 1) * .35), Direction.UP, bowPos, false));
        knot.accept(4);
        helper.runAfterDelay(200, () -> {
            knot.accept(1);
            knot.accept(2);
            check(kit.countItem(Items.CHARCOAL) == 1 && kit.countItem(item("beast_spider_b")) == 2, "bow heat");
        });
        helper.runAfterDelay(325, () -> {
            knot.accept(1);
            for (int i = 0; i < 4; i++) knot.accept(2);
            check(kit.countItem(item("beast_spider_b")) == 1 && bowyer.funds() == 11
                    && bowyer.getMainHandItem().is(item("ore_spring")), "cord snap");
            knot.accept(4);
        });
        helper.runAfterDelay(655, () -> {
            knot.accept(1);
            knot.accept(4);
            knot.accept(7);
            check(kit.countItem(item("arms_spider_bow")) == 0 && kit.countItem(item("beast_spider_b")) == 0, "skew draw");
            kit.setItem(2, item("beast_spider_b").getDefaultInstance());
            knot.accept(1);
        });
        helper.runAfterDelay(836, () -> {
            knot.accept(1);
            for (int i = 0; i < 3; i++) knot.accept(0);
            knot.accept(2);
            knot.accept(4);
            knot.accept(7);
            check(kit.countItem(item("beast_spider_b")) == 1 && bowyer.funds() == 11, "bow underfunded");
            bowyer.funds(18);
            knot.accept(8);
            knot.accept(2);
            knot.accept(7);
            check(bowyer.funds() == 18, "retune requires new draw");
            knot.accept(4);
            knot.accept(7);
            check(bowyer.funds() == 6 && kit.countItem(item("arms_spider_bow")) == 1
                    && kit.countItem(item("beast_spider_b")) == 0 && kit.countItem(Items.CHARCOAL) == 0
                    && kit.countItem(item("split_tongs")) == 1 && bowyer.getOffhandItem().isEmpty(), "seal bow " + bowyer.feedback);
            ItemStack bow = IntStream.range(0, kit.getContainerSize()).mapToObj(kit::getItem)
                    .filter(it -> it.is(item("arms_spider_bow"))).findFirst().orElseThrow();
            check(bow.get(DataComponents.CUSTOM_DATA).copyTag().getIntOr("cofire:forge_score", -1) == 84, "bow repair grade");
            bowyer.teach(bow, 113);
            check(Arrays.equals(bow.get(DataComponents.CUSTOM_DATA)
                    .copyTag().getIntArray("cofire:stringing").orElseThrow(), new int[]{5, 5, 30}), "bow profile");
            bowyer.setItemInHand(MAIN_HAND, bow);
            bowyer.setPos(table.above(14).getCenter());
            bowyer.setYRot(0);
            bowyer.setXRot(0);
            Zombie mob = EntityType.ZOMBIE.create(world, EntitySpawnReason.COMMAND);
            mob.setNoAi(true);
            mob.setPos(bowyer.position().add(0, 0, 6));
            world.addFreshEntity(mob);
            BlockPos wall = mob.blockPosition().south().above();
            BlockState oldWall = world.getBlockState(wall);
            try {
                bowyer.invoke(false);
                check(bowyer.funds() == 6 && bow.getDamageValue() == 0, "bow realm");
                bowyer.getData(MxtAttachments.CULTIVATION).setRealmStage(ranks.getOrThrow(ResourceKey.create(
                        MxtResourceKeys.REALM_STAGE, Identifier.parse("cofire:yuanying"))));
                bowyer.funds(6);
                mob.setPos(bowyer.position().add(0, 0, 11));
                bowyer.invoke(false);
                check(bowyer.funds() == 6 && !bow.isDamaged(), "out of bow range");
                mob.setPos(bowyer.position().add(0, 0, 6));
                BlockPos screen = bowyer.blockPosition().south(3).above(2);
                BlockState oldScreen = world.getBlockState(screen);
                world.setBlockAndUpdate(screen, Blocks.STONE.defaultBlockState());
                try {
                    bowyer.invoke(false);
                    check(bowyer.funds() == 6 && !bow.isDamaged(), "bow through wall");
                } finally {
                    world.setBlockAndUpdate(screen, oldScreen);
                }
                bowyer.invoke(false);
                check(bowyer.funds() == 4 && bow.getDamageValue() == 1 && mob.getHealth() < mob.getMaxHealth()
                        && !mob.hasEffect(CofireControlEffects.PIN), "bow open shot " + bowyer.feedback);
                for (int t = 0; t < 160; t++) bowyer.getCooldowns().tick();
                mob.invulnerableTime = 0;
                world.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
                bowyer.invoke(false);
                check(bowyer.funds() == 2 && bow.getDamageValue() == 2 && mob.hasEffect(CofireControlEffects.PIN)
                        && mob.getEffect(CofireControlEffects.PIN).getDuration() == 20, "bow pin");
                for (int t = 0; t < 160; t++) bowyer.getCooldowns().tick();
                bowyer.setItemInHand(OFF_HAND, item("ringing_iron").getDefaultInstance());
                bowyer.invoke(true);
                check(!bow.isDamaged() && bowyer.getOffhandItem().isEmpty() && bowyer.funds() == 2, "bow repair");
            } finally {
                mob.discard();
                world.setBlockAndUpdate(wall, oldWall);
            }
        });
        Maker hookSmith = new Maker("HookSmith", item("ringing_iron").getDefaultInstance(), 8);
        hookSmith.setItemInHand(OFF_HAND, item("timber").getDefaultInstance());
        hookSmith.getInventory().setItem(1, item("split_tongs").getDefaultInstance());
        hookSmith.getInventory().setItem(2, item("lining_hide").getDefaultInstance());
        hookSmith.getInventory().setItem(3, Items.STRING.getDefaultInstance());
        hookSmith.getInventory().setItem(4, Items.CHARCOAL.getDefaultInstance());
        helper.runAfterDelay(150, () -> {
            hookSmith.hammer(jawPos, -.35, true);
            check(hookSmith.getInventory().countItem(Items.CHARCOAL) == 0, "hook fuel " + hookSmith.feedback);
            hookSmith.hammer(jawPos, .35, false);
        });
        helper.runAfterDelay(371, () -> hookSmith.hammer(jawPos, .35, false));
        helper.runAfterDelay(392, () -> hookSmith.hammer(jawPos, 0, true));
        helper.runAfterDelay(413, () -> hookSmith.hammer(jawPos, 0, false));
        helper.runAfterDelay(474, () -> hookSmith.hammer(jawPos, .35, false));
        helper.runAfterDelay(855, () -> {
            hookSmith.hammer(jawPos, .35, false);
            hookSmith.hammer(jawPos, 0, true);
            hookSmith.hammer(jawPos, -.35, false);
            hookSmith.hammer(jawPos, -.35, true);
            hookSmith.hammer(jawPos, .35, false);
            check(hookSmith.funds() == 8 && hookSmith.getInventory().countItem(Items.STRING) == 1, "hook underfunded");
            hookSmith.funds(10);
            hookSmith.hammer(jawPos, .35, false);
            Inventory bag = hookSmith.getInventory();
            ItemStack blade = IntStream.range(0, bag.getContainerSize()).mapToObj(bag::getItem)
                    .filter(it -> it.is(item("arms_bank_hook"))).findFirst().orElseThrow();
            CompoundTag record = blade.get(DataComponents.CUSTOM_DATA).copyTag();
            check(record.getIntOr("cofire:forge_score", -1) == 92, "hook correction grade");
            check(Arrays.equals(record.getIntArray("cofire:profile").orElseThrow(), new int[]{5, 4, 3, 0, 40})
                    && record.getIntOr("cofire:corrections", -1) == 1 && record.getIntOr("cofire:edge_hardness", 0) == 7
                    && record.getIntOr("cofire:grip_toughness", 0) == 7, "hook physical result");
            check(hookSmith.funds() == 1 && hookSmith.getInventory().countItem(item("arms_bank_hook")) == 1
                    && hookSmith.getInventory().countItem(item("split_tongs")) == 1
                    && hookSmith.getInventory().countItem(Items.STRING) == 0 && hookSmith.getOffhandItem().isEmpty()
                    && hookSmith.getInventory().countItem(item("lining_hide")) == 0, "hook finish " + hookSmith.feedback);
        });
        helper.runAfterDelay(860, () -> {
            Inventory inv = hookSmith.getInventory();
            ItemStack knife = IntStream.range(0, inv.getContainerSize()).mapToObj(inv::getItem)
                    .filter(it -> it.is(item("arms_bank_hook"))).findFirst().orElseThrow();
            hookSmith.setItemInHand(MAIN_HAND, knife);
            hookSmith.setPos(table.above(10).getCenter());
            hookSmith.setYRot(0);
            hookSmith.setXRot(0);
            Zombie foe = EntityType.ZOMBIE.create(world, EntitySpawnReason.COMMAND);
            foe.setNoAi(true);
            foe.setPos(hookSmith.position().add(0, 0, 2.1));
            world.addFreshEntity(foe);
            try {
                hookSmith.funds(6);
                knife.use(world, hookSmith, MAIN_HAND);
                check(hookSmith.funds() == 6 && knife.getDamageValue() == 0, "hook out of reach");
                foe.setPos(hookSmith.position().add(0, 0, 1.9));
                FormationWorldAttachment wards = world.getData(MxtAttachments.FORMATION_WORLD);
                BlockPos center = foe.blockPosition().south(5);
                FormationInstance ward = WardTests.protection();
                check(wards.put(center, ward), "install hook ward");
                try {
                    check(FormationProtection.prevented(world,
                            FormationProtection.Action.ATTACK_ENTITY,
                            foe.blockPosition(), hookSmith.getUUID()), "ward covers target");
                    knife.use(world, hookSmith, MAIN_HAND);
                    check(foe.getHealth() == foe.getMaxHealth() && hookSmith.funds() == 6
                            && knife.getDamageValue() == 0 && !hookSmith.getCooldowns().isOnCooldown(knife), "hook ward denial");
                } finally {
                    wards.remove(center);
                }
                foe.setInvulnerable(true);
                knife.use(world, hookSmith, MAIN_HAND);
                check(hookSmith.funds() == 6 && !hookSmith.getCooldowns().isOnCooldown(knife), "hook refund");
                foe.setInvulnerable(false);
                float hp = foe.getHealth();
                knife.use(world, hookSmith, MAIN_HAND);
                check(hookSmith.funds() == 4 && knife.getDamageValue() == 1 && foe.getHealth() < hp
                        && Math.abs(foe.distanceTo(hookSmith) - .9) < .01 && hookSmith.getCooldowns().isOnCooldown(knife), "hook strike " + hookSmith.feedback + " " + foe.distanceTo(hookSmith));
                knife.use(world, hookSmith, MAIN_HAND);
                check(hookSmith.funds() == 4 && knife.getDamageValue() == 1, "hook cooldown");
                for (int tick = 0; tick < 139; tick++) hookSmith.getCooldowns().tick();
                check(hookSmith.getCooldowns().isOnCooldown(knife), "hook cooldown tick 139");
                hookSmith.getCooldowns().tick();
                check(!hookSmith.getCooldowns().isOnCooldown(knife), "hook cooldown tick 140");
                hookSmith.setShiftKeyDown(true);
                knife.setDamageValue(5);
                hookSmith.setItemInHand(OFF_HAND, Items.IRON_INGOT.getDefaultInstance());
                knife.use(world, hookSmith, MAIN_HAND);
                check(knife.getDamageValue() == 5 && hookSmith.getOffhandItem().getCount() == 1, "hook wrong repair");
                hookSmith.setItemInHand(OFF_HAND, new ItemStack(item("ringing_iron"), 3));
                knife.use(world, hookSmith, MAIN_HAND);
                check(knife.getDamageValue() == 1 && hookSmith.getOffhandItem().getCount() == 2, "hook repair four");
                knife.use(world, hookSmith, MAIN_HAND);
                knife.use(world, hookSmith, MAIN_HAND);
                check(!knife.isDamaged() && hookSmith.getOffhandItem().getCount() == 1 && hookSmith.funds() == 4
                                && knife.get(DataComponents.CUSTOM_DATA).copyTag().getIntOr("cofire:corrections", -1) == 1,
                        "hook repair cap and provenance");
                // The radius-five circle touches only the middle cell, with both endpoints outside.
                hookSmith.setShiftKeyDown(false);
                foe.invulnerableTime = 0;
                foe.setPos(hookSmith.position().add(0, 0, 1.9));
                BlockPos edge = hookSmith.blockPosition().south().east(5);
                check(wards.put(edge, ward), "install tangent ward");
                try {
                    float before = foe.getHealth();
                    knife.use(world, hookSmith, MAIN_HAND);
                    check(foe.getHealth() < before && hookSmith.funds() == 2 && knife.getDamageValue() == 1
                            && foe.blockPosition().equals(hookSmith.blockPosition().south(2))
                            && Math.abs(foe.distanceTo(hookSmith) - 1.525) < .01, "pull stops before protected cell " + foe.distanceTo(hookSmith));
                } finally {
                    wards.remove(edge);
                }
            } finally {
                foe.discard();
            }
        });
        Maker secondSmith = new Maker("SecondSmith", item("ringing_iron").getDefaultInstance(), 12);
        secondSmith.setItemInHand(OFF_HAND, item("timber").getDefaultInstance());
        Inventory stock = secondSmith.getInventory();
        stock.setItem(1, item("split_tongs").getDefaultInstance());
        stock.setItem(2, item("lining_hide").getDefaultInstance());
        stock.setItem(3, Items.STRING.getDefaultInstance());
        stock.setItem(4, new ItemStack(Items.CHARCOAL, 2));
        helper.runAfterDelay(160, () -> {
            secondSmith.hammer(jawPos, -.35, true);
            check(stock.countItem(Items.CHARCOAL) == 2, "hook occupied");
        });
        helper.runAfterDelay(870, () -> {
            secondSmith.hammer(jawPos, -.35, true);
            check(stock.countItem(Items.CHARCOAL) == 1, "hook released");
            world.setBlockAndUpdate(jawPos.below(), Blocks.AIR.defaultBlockState());
        });
        helper.runAfterDelay(875, () -> {
            world.setBlockAndUpdate(jawPos.below(), Blocks.CAMPFIRE.defaultBlockState());
            secondSmith.hammer(jawPos, -.35, true);
            check(stock.countItem(Items.CHARCOAL) == 0 && secondSmith.funds() == 12
                    && stock.countItem(item("lining_hide")) == 1 && stock.countItem(Items.STRING) == 1
                    && secondSmith.getMainHandItem().is(item("ringing_iron"))
                    && secondSmith.getOffhandItem().is(item("timber")), "hook restart after fire loss");
        });
        helper.runAfterDelay(1096, () -> secondSmith.hammer(jawPos, .35, false));
        helper.runAfterDelay(1117, () -> secondSmith.hammer(jawPos, 0, true));
        helper.runAfterDelay(1138, () -> secondSmith.hammer(jawPos, 0, false));
        helper.runAfterDelay(1199, () -> secondSmith.hammer(jawPos, .35, false));
        Maker skew = new Maker("Skew", item("ore_spring").getDefaultInstance(), 18);
        skew.setPos(bowPos.south(2).getCenter());
        skew.setItemInHand(OFF_HAND, item("timber").getDefaultInstance());
        Inventory supplies = skew.getInventory();
        supplies.setItem(1, item("split_tongs").getDefaultInstance());
        supplies.setItem(2, item("beast_spider_b").getDefaultInstance());
        supplies.setItem(3, Items.CHARCOAL.getDefaultInstance());
        helper.runAfterDelay(1000, () -> skew.hammer(bowPos, 0, false));
        for (int attempt = 0; attempt < 3; attempt++) {
            int n = attempt;
            helper.runAfterDelay(1330 + 180 * n, () -> {
                if (n > 0) {
                    skew.hammer(bowPos, 0, true);
                    supplies.setItem(2, item("beast_spider_b").getDefaultInstance());
                }
                skew.hammer(bowPos, 0, true);
                skew.hammer(bowPos, 0, false);
                check(skew.feedbackKey.equals(n == 2 ? "cofire.stringing.failed" : "cofire.stringing.repair"), "bow verdict " + skew.feedback);
                check(supplies.countItem(item("beast_spider_b")) == 0 && skew.funds() == 18
                        && skew.getMainHandItem().is(item("ore_spring")), "bow skew loss " + n);
                supplies.setItem(2, item("beast_spider_b").getDefaultInstance());
                skew.hammer(bowPos, 0, true);
                skew.hammer(bowPos, 0, false);
                check(supplies.countItem(item("beast_spider_b")) == 1 && supplies.countItem(item("arms_spider_bow")) == 0, "bow double tap");
                supplies.setItem(2, ItemStack.EMPTY);
            });
            helper.runAfterDelay(1580 + 150 * n, () -> {
                if (n > 0) {
                    secondSmith.hammer(jawPos, 0, true);
                    stock.setItem(3, Items.STRING.getDefaultInstance());
                    secondSmith.hammer(jawPos, 0, true);
                }
                secondSmith.hammer(jawPos, .35, false);
                secondSmith.hammer(jawPos, -.35, false);
                secondSmith.hammer(jawPos, -.35, true);
                secondSmith.hammer(jawPos, .35, false);
                check(secondSmith.feedbackKey.equals(n == 2 ? "cofire.hook.failed" : "cofire.hook.repair"), "hook verdict " + secondSmith.feedback);
                check(stock.countItem(Items.STRING) == 0 && secondSmith.funds() == 12
                        && stock.countItem(item("arms_bank_hook")) == 0, "hook failed hang " + n + " " + secondSmith.feedback);
                stock.setItem(3, Items.STRING.getDefaultInstance());
                secondSmith.hammer(jawPos, 0, true);
                secondSmith.hammer(jawPos, .35, false);
                check(stock.countItem(Items.STRING) == 1, "hook double tap");
                stock.setItem(3, ItemStack.EMPTY);
            });
        }
        Maker caster = new Maker("Caster", item("ore_ember").getDefaultInstance(), 0);
        caster.setItemInHand(OFF_HAND, item("rough_0").getDefaultInstance());
        caster.setShiftKeyDown(true);
        Runnable form = () -> caster.gameMode.useItemOn(caster, world, caster.getMainHandItem(), MAIN_HAND,
                new BlockHitResult(trial.getCenter().add(0, .5, 0), Direction.UP, trial, false));
        form.run();
        helper.runAfterDelay(590, () -> {
            form.run();
            check(caster.getInventory().countItem(item("spare_cast")) == 0 && caster.getOffhandItem().is(item("rough_0")), "early mold");
        });
        helper.runAfterDelay(602, () -> {
            form.run();
            check(caster.getInventory().countItem(item("spare_cast")) == 1 && caster.getOffhandItem().isEmpty()
                    && caster.getInventory().countItem(item("ore_ember")) == 0, "finish mold " + caster.feedback);
        });
        Maker mason = new Maker("Mason", new ItemStack(item("rough_0"), 2), 0);
        BlockPos gap = table.above(8);
        BlockState stone = Blocks.STONE.defaultBlockState();
        for (int i = -1; i <= 5; i++) {
            BlockPos at = gap.east(i);
            world.setBlockAndUpdate(at.below(), stone);
            world.setBlockAndUpdate(at.north(), stone);
            world.setBlockAndUpdate(at.south(), stone);
            world.setBlockAndUpdate(at, i == -1 || i == 5 ? stone : Blocks.AIR.defaultBlockState());
        }
        mason.setPos(gap.south(2).getBottomCenter());
        Consumer<BlockPos> seal = pos -> mason.gameMode.useItemOn(mason, world, mason.getMainHandItem(), MAIN_HAND,
                new BlockHitResult(pos.getBottomCenter(), Direction.UP, pos.below(), false));
        world.setBlockAndUpdate(gap, Blocks.WATER.defaultBlockState());
        seal.accept(gap);
        check(mason.getMainHandItem().getCount() == 2 && world.getFluidState(gap).isSource(), "preserve spring");
        helper.runAfterDelay(35, () -> {
            check(!world.getFluidState(gap.east(3)).isEmpty(), "flow reached downstream");
            world.setBlockAndUpdate(gap.east().north(), Blocks.AIR.defaultBlockState());
            seal.accept(gap.east());
            check(mason.getMainHandItem().getCount() == 2, "missing bank");
            world.setBlockAndUpdate(gap.east().north(), stone);
            Pig pig = EntityType.PIG.create(world, EntitySpawnReason.COMMAND);
            pig.setPos(gap.east().getBottomCenter());
            check(world.addFreshEntity(pig), "spawn in breach");
            try {
                seal.accept(gap.east());
                check(mason.getMainHandItem().getCount() == 2 && world.getBlockState(gap.east()).is(Blocks.WATER), "occupied breach");
            } finally {
                pig.discard();
            }
            seal.accept(gap.east());
            check(world.getBlockState(gap.east()).is(Blocks.PACKED_MUD) && mason.getMainHandItem().getCount() == 1, "plug leak " + mason.feedback);
            seal.accept(gap.east());
            check(mason.getMainHandItem().getCount() == 1, "already sealed");
        });
        helper.runAfterDelay(120, () -> {
            check(world.getFluidState(gap).isSource() && world.getFluidState(gap.east(3)).isEmpty(), "downstream drained");
            for (int i = -1; i <= 5; i++) {
                BlockPos at = gap.east(i);
                for (BlockPos pos : List.of(at, at.north(), at.south(), at.below()))
                    world.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            }
        });
        Item lining = Tests.make(world, "lining_hide", Items.LEATHER, cord).getItem();
        Maker fanUser = new Maker("ShadeUser", Tests.make(world, "shade_blank", item("timber"), cord, item("moon_silk")), 4);
        Maker brushUser = new Maker("BrushUser", Tests.make(world, "pollen_blank", item("timber"), item("rough_12"), item("rough_11")), 4);
        fanUser.tap(table, 0, false);
        brushUser.tap(table, 0, false);
        helper.runAfterDelay(511, () -> {
            fanUser.tune(1, 3);
            brushUser.tune(3, 1);
        });
        helper.runAfterDelay(1362, () -> {
            fanUser.tap(trial, 0, true);
            brushUser.tap(trial, 0, true);
        });
        helper.runAfterDelay(1703, () -> {
            fanUser.tap(trial, 0, false);
            brushUser.tap(trial, 0, false);
            fanUser.product("g_shade");
            brushUser.product("g_pollen");
            BlockPos bedPos = table.above(68);
            BlockPos shrub = bedPos.east();
            Holder.Reference<WorldClock> clockKey = world.registryAccess().get(WorldClocks.OVERWORLD).orElseThrow();
            long previousTime = world.getOverworldClockTime();
            float previousRain = world.getRainLevel(1);
            HerbChunkAttachment ages = world.getChunkAt(bedPos).getData(MxtAttachments.HERB_CHUNK);
            try {
                world.setRainLevel(0);
                world.getServer().clockManager().setTotalTicks(clockKey, 6000);
                world.setBlockAndUpdate(bedPos.below(), Blocks.FARMLAND.defaultBlockState());
                world.setBlockAndUpdate(shrub.below(), Blocks.DIRT.defaultBlockState());
                BlockState seedling = CofireBlocks.CROP_BELL.get().defaultBlockState().setValue(
                        BlockStateProperties.PERSISTENT, true);
                RegistryOps<Tag> stateOps = world.registryAccess().createSerializationContext(NbtOps.INSTANCE);
                CompoundTag legacy = BlockState.CODEC.encodeStart(stateOps, seedling).getOrThrow().asCompound().orElseThrow();
                legacy.getCompound("Properties").orElseThrow().remove("pollinated");
                check(BlockState.CODEC.parse(stateOps, legacy).getOrThrow() == seedling, "old crop defaults unpollinated");
                world.setBlockAndUpdate(bedPos, seedling);
                ages.set(bedPos, 0, world.getGameTime());
                fanUser.setPos(bedPos.south().getBottomCenter());
                brushUser.setPos(fanUser.position());
                useOn(fanUser, bedPos, Direction.UP, bedPos.getCenter());
                check(world.getBlockState(bedPos.below()).getValue(BlockStateProperties.MOISTURE) == 1
                        && world.getBlockState(bedPos) == seedling, "single shade " + fanUser.feedback);
                useOn(brushUser, bedPos, Direction.UP, bedPos.getCenter());
                check(brushUser.getMainHandItem().getDamageValue() == 0, "no flower");
                world.setBlockAndUpdate(shrub, Blocks.FLOWERING_AZALEA.defaultBlockState());
                useOn(brushUser, bedPos, Direction.UP, bedPos.getCenter());
                BlockState pollinated = world.getBlockState(bedPos);
                Tag recorded = BlockState.CODEC.encodeStart(stateOps, pollinated).getOrThrow();
                check(BlockState.CODEC.parse(stateOps, recorded).getOrThrow() == pollinated, "saved pollen");
                BlockPos secondBed = shrub.east();
                try {
                    world.setBlockAndUpdate(secondBed.below(), Blocks.FARMLAND.defaultBlockState());
                    world.setBlockAndUpdate(secondBed, seedling);
                    Maker rival = new Maker("RivalGrower", item("g_pollen").getDefaultInstance(), 4);
                    rival.setPos(secondBed.south().getBottomCenter());
                    useOn(rival, secondBed, Direction.UP, secondBed.getCenter());
                    check(world.getBlockState(secondBed) == seedling && rival.getMainHandItem().getDamageValue() == 0, "shared flower spent once");
                } finally {
                    world.removeBlock(secondBed, false);
                    world.removeBlock(secondBed.below(), false);
                }
                check(pollinated.getValue(CofireBlocks.POLLINATED) && world.getBlockState(shrub).is(Blocks.AZALEA), "flower spent " + brushUser.feedback);
                for (int i = 0; i < 40; i++) brushUser.getCooldowns().tick();
                world.setBlockAndUpdate(shrub, Blocks.FLOWERING_AZALEA.defaultBlockState());
                useOn(brushUser, bedPos, Direction.UP, bedPos.getCenter());
                check(world.getBlockState(shrub).is(Blocks.FLOWERING_AZALEA) && brushUser.getMainHandItem().getDamageValue() == 1, "no double pollination");
                IntSupplier seeds = () -> Block.getDrops(pollinated, world, bedPos, null)
                        .stream().filter(s -> s.is(item("sow_bell"))).mapToInt(ItemStack::getCount).sum();
                check(seeds.getAsInt() == 1, "no early bonus");
                ages.set(bedPos, 1, world.getGameTime());
                check(seeds.getAsInt() == 2, "mature seed bonus");
                BlockState clipped = seedling.setValue(CofireBlocks.CLIPPED, true);
                world.setBlockAndUpdate(bedPos, clipped);
                ages.set(bedPos, 0, world.getGameTime());
                useOn(brushUser, bedPos, Direction.UP, bedPos.getCenter());
                check(world.getBlockState(bedPos).getValue(CofireBlocks.POLLINATED)
                        && world.getBlockState(bedPos).getValue(CofireBlocks.CLIPPED)
                        && world.getBlockState(shrub).is(Blocks.AZALEA), "pollinate regrowth");
            } finally {
                ages.remove(bedPos);
                for (BlockPos at : List.of(bedPos, shrub, bedPos.below(), shrub.below())) world.removeBlock(at, false);
                world.getServer().clockManager().setTotalTicks(clockKey, previousTime);
                world.setRainLevel(previousRain);
            }
        });
        Maker cloak = new Maker("Cloak", Tests.make(world, "cape_blank", item("moon_silk"), item("rough_10"), item("rough_11")), 4);
        Maker scribeTube = new Maker("PaperTube", Tests.make(world, "scrollcase_blank", item("timber"), item("rough_10"), item("rough_12")), 4);
        cloak.tap(table, 0, false);
        scribeTube.tap(table, 0, false);
        helper.runAfterDelay(511, () -> {
            cloak.tune(1, 2);
            scribeTube.tune(2, 1);
        });
        helper.runAfterDelay(1362, () -> {
            cloak.tap(trial, 0, true);
            scribeTube.tap(trial, 0, true);
        });
        helper.runAfterDelay(1703, () -> {
            cloak.tap(trial, 0, false);
            scribeTube.tap(trial, 0, false);
            cloak.product("g_cape");
            scribeTube.product("g_scrollcase");
            check(cloak.funds() == 0 && scribeTube.funds() == 0, "rain gear fees");
            Maker tubeUser = scribeTube;
            tubeUser.setPos(table.above(64).getBottomCenter());
            float oldRain = world.getRainLevel(1);
            try {
                world.setRainLevel(0);
                for (int i = 1; i <= 9; i++) {
                    ItemStack sheet = new ItemStack(Items.PAPER, i);
                    sheet.set(DataComponents.CUSTOM_NAME, Component.literal("Scroll " + i));
                    tubeUser.setItemInHand(OFF_HAND, sheet);
                    tubeUser.invoke(false);
                    check(tubeUser.getOffhandItem().isEmpty(), "paper stack " + i);
                }
                world.setRainLevel(1);
                tubeUser.reloadTravel("g_scrollcase", true, false);
                check(world.isRainingAt(tubeUser.blockPosition()), "tube exposed");
                tubeUser.setItemInHand(OFF_HAND, new ItemStack(Items.MAP));
                tubeUser.invoke(false);
                check(tubeUser.getOffhandItem().is(Items.MAP), "full tube");
                tubeUser.setItemInHand(OFF_HAND, ItemStack.EMPTY);
                tubeUser.invoke(true);
                tubeUser.invoke(false);
                check(tubeUser.getOffhandItem().getCount() == 9 && tubeUser.getOffhandItem().getHoverName().getString().equals("Scroll 9"), "one rain transfer");
                tubeUser.reloadTravel("g_scrollcase", true, false);
                tubeUser.invoke(false);
                check(tubeUser.getOffhandItem().getCount() == 9, "spent lining");
                tubeUser.setItemInHand(OFF_HAND, new ItemStack(item("rough_10"), 2));
                tubeUser.invoke(false);
                tubeUser.invoke(false);
                check(tubeUser.getOffhandItem().getCount() == 1, "reseal once");
                tubeUser.setItemInHand(OFF_HAND, new ItemStack(Items.STRING));
                tubeUser.invoke(false);
                check(tubeUser.getOffhandItem().is(Items.STRING), "reject cord");
                ItemStack packed = tubeUser.getMainHandItem();
                tubeUser.setItemInHand(MAIN_HAND, cloak.getMainHandItem());
                cloak.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
                tubeUser.invoke(false);
                check(TravelParty.underCape(tubeUser) && !TravelParty.underCape(cloak), "personal rain cover");
                tubeUser.setItemInHand(MAIN_HAND, packed);
                tubeUser.setItemInHand(OFF_HAND, new ItemStack(Items.MAP));
                tubeUser.invoke(false);
                check(tubeUser.getOffhandItem().isEmpty(), "pack under cape");
                tubeUser.wetFeet = true;
                tubeUser.invoke(false);
                check(!TravelParty.underCape(tubeUser) && tubeUser.getOffhandItem().isEmpty(), "immersion cancels cover");
                tubeUser.wetFeet = false;
                tubeUser.invoke(false);
                check(tubeUser.getOffhandItem().is(Items.MAP), "seal preserved under cape");
            } finally {
                world.setRainLevel(oldRain);
            }
        });
        Maker rainTimer = new Maker("RainTimer", item("g_cape").getDefaultInstance(), 4);
        helper.runAfterDelay(1703, () -> rainTimer.invoke(false));
        helper.runAfterDelay(1862, () -> check(TravelParty.underCape(rainTimer), "cape tick 159"));
        helper.runAfterDelay(1863, () -> check(!TravelParty.underCape(rainTimer), "cape tick 160"));
        Maker carrier = new Maker("Carrier", Tests.make(world, "satchel_blank", lining, lining, cord), 8);
        carrier.tap(table, 0, false);
        helper.runAfterDelay(511, () -> carrier.tune(2, 2));
        helper.runAfterDelay(1362, () -> carrier.tap(trial, 0, true));
        helper.runAfterDelay(1703, () -> {
            carrier.tap(trial, 0, false);
            carrier.product("g_satchel");
            check(carrier.funds() == 4, "satchel payment");
            carrier.setItemInHand(OFF_HAND, new ItemStack(Items.WATER_BUCKET));
            carrier.invoke(false);
            check(carrier.getOffhandItem().is(Items.WATER_BUCKET), "satchel rejected water");
            for (int i = 1; i <= 9; i++) {
                carrier.setItemInHand(OFF_HAND, new ItemStack(Items.PAPER, i));
                carrier.invoke(false);
                check(carrier.getOffhandItem().isEmpty(), "satchel slot " + i + " " + carrier.feedback);
            }
            carrier.reloadTravel("g_satchel", true, false);
            carrier.setItemInHand(OFF_HAND, new ItemStack(Items.STRING));
            carrier.invoke(false);
            check(carrier.getOffhandItem().is(Items.STRING), "satchel full");
            carrier.setItemInHand(OFF_HAND, ItemStack.EMPTY);
            carrier.invoke(true);
            check(carrier.getOffhandItem().isEmpty(), "satchel peek");
            carrier.invoke(false);
            check(carrier.getOffhandItem().getCount() == 9 && carrier.getMainHandItem().getDamageValue() == 9, "satchel unpack");
            CraftingInput pair = CraftingInput.of(2, 1,
                    List.of(carrier.getMainHandItem().copy(), carrier.getMainHandItem().copy()));
            check(world.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, pair, world)
                    .isEmpty(), "combine repair must not erase cargo");
            carrier.getMainHandItem().setDamageValue(12);
            carrier.invoke(false);
            check(carrier.getOffhandItem().getCount() == 9, "worn satchel");
            carrier.setItemInHand(OFF_HAND, new ItemStack(item("rough_12")));
            carrier.invoke(true);
            check(carrier.getOffhandItem().isEmpty() && carrier.getMainHandItem().getDamageValue() == 6, "satchel mend");
        });
        Maker tray = new Maker("Tray", Tests.make(world, "dew_probe_blank", item("coil"), item("clear_lens"), item("rough_3")), 4);
        Maker tube = new Maker("Tube", Tests.make(world, "reed_probe_blank", item("echo_reed"), item("coil"), item("rough_12")), 8);
        tray.tap(table, 0, false);
        tube.tap(table, 0, false);
        helper.runAfterDelay(511, () -> {
            tray.tune(1, 3);
            tube.tune(3, 1);
        });
        helper.runAfterDelay(1362, () -> {
            tray.tap(trial, 0, true);
            tube.tap(trial, 0, true);
        });
        helper.runAfterDelay(1703, () -> {
            tray.tap(trial, 0, false);
            tube.tap(trial, 0, false);
            tray.product("g_dew");
            tube.product("g_reed");
            check(tray.funds() == 0 && tube.funds() == 0, "probe costs");
            BlockPos spot = table.above(60);
            BlockState oldBlock = world.getBlockState(spot);
            Holder.Reference<WorldClock> dayClock = world.registryAccess().get(WorldClocks.OVERWORLD).orElseThrow();
            long savedTime = world.getOverworldClockTime();
            try {
                Vec3 top = spot.getCenter().add(0, .5, 0);
                tray.setPos(spot.south().getBottomCenter());
                tube.setPos(tray.position());
                world.setBlockAndUpdate(spot, Blocks.STONE.defaultBlockState());
                world.getServer().clockManager().setTotalTicks(dayClock, 2000);
                useOn(tray, spot, Direction.UP, top);
                check(tray.getMainHandItem().getDamageValue() == 0 && tray.feedback.endsWith(Component.translatable("cofire.probe.dawn").getString()), "late dew " + tray.feedback);
                world.getServer().clockManager().setTotalTicks(dayClock, 1999);
                useOn(tray, spot, Direction.UP, top);
                check(tray.getMainHandItem().getDamageValue() == 1 && (tray.feedback.endsWith(Component.translatable("cofire.probe.fresh").getString())
                        || tray.feedback.endsWith(Component.translatable("cofire.probe.salt").getString())), "dew reading " + tray.feedback);
                useOn(tube, spot, Direction.UP, top);
                check(tube.getMainHandItem().getDamageValue() == 0, "invalid pot");
                for (boolean flooded : List.of(false, true)) {
                    world.setBlockAndUpdate(spot, Blocks.DECORATED_POT.defaultBlockState().setValue(
                            BlockStateProperties.WATERLOGGED, flooded));
                    useOn(tube, spot, Direction.UP, top);
                    check(tube.getMainHandItem().getDamageValue() == (flooded ? 2 : 1)
                            && tube.feedback.endsWith(Component.translatable(flooded ? "cofire.probe.wet" : "cofire.probe.dry").getString()), "pot reading " + tube.feedback);
                    for (int i = 0; i < 40; i++) tube.getCooldowns().tick();
                }
            } finally {
                world.getServer().clockManager().setTotalTicks(dayClock, savedTime);
                world.setBlockAndUpdate(spot, oldBlock);
            }
        });
        Maker picker = new Maker("Picker", Tests.make(world, "glove_blank", item("lining_hide"), item("rough_13"), item("rough_12"), item("peg")), 8);
        picker.tap(table, 0, false);
        helper.runAfterDelay(511, () -> picker.tune(3, 2));
        helper.runAfterDelay(1362, () -> picker.tap(trial, 0, true));
        helper.runAfterDelay(1703, () -> {
            picker.tap(trial, 0, false);
            picker.product("g_glove");
            check(picker.funds() == 0, "glove assembly fee");
            picker.setItemInHand(OFF_HAND, picker.getMainHandItem());
            picker.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
            picker.setInvulnerable(false);
            picker.connection.markClientLoaded();
            picker.invulnerableTime = 0;
            ItemStack glove = picker.getOffhandItem();
            DamageSources sources = world.damageSources();
            float hp = picker.getHealth();
            picker.hurtServer(world, sources.sweetBerryBush(), 1);
            check(picker.getHealth() == hp && picker.getCooldowns().isOnCooldown(glove), "berry guard");
            picker.setItemInHand(OFF_HAND, item("g_glove").getDefaultInstance());
            check(picker.getCooldowns().isOnCooldown(picker.getOffhandItem()), "shared glove cooldown");
            picker.hurtServer(world, sources.cactus(), 1);
            check(picker.getHealth() < hp, "glove cannot block twice");
            for (int i = 0; i < 200; i++) picker.getCooldowns().tick();
            picker.invulnerableTime = 0;
            hp = picker.getHealth();
            picker.hurtServer(world, sources.cactus(), 1);
            check(picker.getHealth() == hp && picker.getCooldowns().isOnCooldown(glove), "cactus guard");
            for (int i = 0; i < 200; i++) picker.getCooldowns().tick();
            picker.hurtServer(world, sources.magic(), 1);
            check(picker.getHealth() < hp && !picker.getCooldowns().isOnCooldown(glove), "magic bypasses glove");
        });
        Maker quiverSmith = new Maker("Quiver", Tests.make(world, "quiver_blank", item("lining_hide"), item("scale_cord"), item("coil")), 12);
        quiverSmith.tap(table, 0, false);
        helper.runAfterDelay(661, () -> quiverSmith.tune(2, 3));
        helper.runAfterDelay(1762, () -> quiverSmith.tap(trial, 0, true));
        helper.runAfterDelay(2203, () -> {
            quiverSmith.tap(trial, 0, false);
            quiverSmith.product("g_quiver");
            quiverSmith.getData(MxtAttachments.CULTIVATION).setRealmStage(ranks.get(Identifier.parse("cofire:jindan")).orElseThrow());
            quiverSmith.setItemInHand(OFF_HAND, new ItemStack(Items.TIPPED_ARROW, 2));
            quiverSmith.invoke(true);
            check(quiverSmith.getOffhandItem().getCount() == 2, "reject tipped arrows");
            for (int slot = 0; slot < 10; slot++) {
                quiverSmith.setItemInHand(OFF_HAND, new ItemStack(Items.ARROW, 64));
                quiverSmith.invoke(true);
                check(quiverSmith.getOffhandItem().getCount() == (slot < 9 ? 0 : 64), "quiver capacity " + slot);
                for (int i = 0; i < 11; i++) quiverSmith.getCooldowns().tick();
            }
            quiverSmith.setItemInHand(OFF_HAND, new ItemStack(Items.ARROW, 12));
            quiverSmith.invoke(false);
            check(quiverSmith.getOffhandItem().getCount() == 16, "refill");
            quiverSmith.getData(MxtAttachments.CULTIVATION).setRealmStage(rank);
            int returned = 0;
            for (int i = 0; i < 10; i++) {
                quiverSmith.setItemInHand(OFF_HAND, ItemStack.EMPTY);
                quiverSmith.invoke(true);
                returned += quiverSmith.getOffhandItem().getCount();
            }
            check(returned == 572, "quiver conservation after regression " + returned);
        });
        Maker guardSmith = new Maker("Threshold", Tests.make(world, "threshold_blank", iron, item("coil"), item("timber")), 8);
        guardSmith.tap(table, 0, false);
        helper.runAfterDelay(511, () -> guardSmith.tune(3, 1));
        helper.runAfterDelay(1362, () -> guardSmith.tap(trial, 0, true));
        helper.runAfterDelay(1703, () -> {
            guardSmith.tap(trial, 0, false);
            guardSmith.product("g_chime");
            guardSmith.setPos(launch.above(10).north(2).getCenter());
            guardSmith.setYRot(0);
            BlockState floorOld = world.getBlockState(launch.above(10));
            Cow visitor = EntityType.COW.create(world, EntitySpawnReason.COMMAND);
            Runnable scan = () -> CraftTools.onPlayerTickPost(new PlayerTickEvent.Post(guardSmith));
            try {
                world.setBlock(launch.above(10), Blocks.STONE.defaultBlockState(), 2);
                visitor.setPos(launch.above(10).above().north().east().getBottomCenter());
                world.addFreshEntity(visitor);
                guardSmith.tap(launch.above(10), 0, false);
                check(guardSmith.getMainHandItem().getDamageValue() == 1, "set chime " + guardSmith.feedback);
                visitor.setPos(launch.above(10).above().south().east().getBottomCenter());
                scan.run();
                check(!guardSmith.feedbackKey.equals("cofire.tool.crossing"), "beside threshold");
                visitor.setPos(launch.above(10).above().south().getBottomCenter());
                scan.run();
                visitor.setPos(launch.above(10).above().north().getBottomCenter());
                scan.run();
                check(guardSmith.feedbackKey.equals("cofire.tool.crossing"), "cross threshold " + guardSmith.feedback);
                guardSmith.feedbackKey = "";
                visitor.setPos(launch.above(10).above().south().getBottomCenter());
                scan.run();
                check(guardSmith.feedbackKey.isEmpty(), "one-shot threshold");
                for (int i = 0; i < 41; i++) guardSmith.getCooldowns().tick();
                guardSmith.tap(launch.above(10), 0, false);
                check(guardSmith.getMainHandItem().getDamageValue() == 2, "rearm");
                visitor.setNoAi(true);
                visitor.setNoGravity(true);
                helper.startSequence().thenExecuteAfter(601, () -> {
                    try {
                        guardSmith.feedbackKey = "";
                        visitor.setPos(launch.above(10).above().north().getBottomCenter());
                        scan.run();
                        check(guardSmith.feedbackKey.isEmpty(), "expired threshold");
                    } finally {
                        visitor.discard();
                        world.setBlock(launch.above(10), floorOld, 2);
                    }
                });
            } catch (Throwable e) {
                visitor.discard();
                world.setBlock(launch.above(10), floorOld, 2);
                throw e;
            }
        });
        Maker lancer = new Maker("Lancer", Tests.make(world, "pike_blank", iron, cord, item("peg")), 4);
        Maker callerBow = new Maker("Goosecall", Tests.make(world, "bow_blank", item("timber"), item("scale_cord"), cord), 8);
        Maker swallowSmith = new Maker("Swallow", Tests.make(world, "swallow_blank", iron, item("coil"), item("timber"), item("peg")), 8);
        for (Maker maker : List.of(lancer, callerBow, swallowSmith)) maker.tap(table, 0, false);
        helper.runAfterDelay(361, () -> lancer.tune(1, 2));
        helper.runAfterDelay(962, () -> lancer.tap(trial, 0, true));
        helper.runAfterDelay(1203, () -> {
            lancer.tap(trial, 0, false);
            lancer.product("g_pike");
        });
        helper.runAfterDelay(511, () -> {
            callerBow.tune(2, 4);
            swallowSmith.tune(4, 2);
        });
        helper.runAfterDelay(1362, () -> {
            callerBow.tap(trial, 0, true);
            swallowSmith.tap(trial, 0, true);
        });
        helper.runAfterDelay(1703, () -> {
            callerBow.tap(trial, 0, false);
            callerBow.product("g_bow");
            swallowSmith.tap(trial, 0, false);
            swallowSmith.product("g_swallow");
            BlockPos lane = launch.above(15);
            for (Maker wielder : List.of(lancer, callerBow, swallowSmith)) {
                wielder.setPos(lane.getBottomCenter());
                wielder.setYRot(0);
                wielder.setXRot(0);
            }
            Consumer<Maker> advanceWeapon = wielder ->
                    CraftTools.onPlayerTickPost(new PlayerTickEvent.Post(wielder));
            Zombie nearFoe = EntityType.HUSK.create(world, EntitySpawnReason.COMMAND);
            Zombie farFoe = EntityType.HUSK.create(world, EntitySpawnReason.COMMAND);
            BlockPos barrier = lane.above().south();
            BlockState oldBarrier = world.getBlockState(barrier);
            try {
                nearFoe.setPos(lane.south(2).getBottomCenter());
                farFoe.setPos(lane.south(4).getBottomCenter());
                world.addFreshEntity(nearFoe);
                world.addFreshEntity(farFoe);
                nearFoe.setDeltaMovement(0, .1, .4);
                lancer.invoke(false);
                advanceWeapon.accept(lancer);
                check(nearFoe.getDeltaMovement().z > .3, "outbound runner");
                nearFoe.setDeltaMovement(0, .1, -.4);
                advanceWeapon.accept(lancer);
                check(nearFoe.getDeltaMovement().z == 0 && nearFoe.getDeltaMovement().y == .1, "brace first charge");
                nearFoe.setDeltaMovement(0, 0, -.4);
                advanceWeapon.accept(lancer);
                check(nearFoe.getDeltaMovement().z < 0, "pike spent");
                float beforeNear = nearFoe.getHealth(), beforeFar = farFoe.getHealth();
                callerBow.setItemInHand(OFF_HAND, new ItemStack(Items.TIPPED_ARROW));
                callerBow.invoke(false);
                check(callerBow.getMainHandItem().getDamageValue() == 0, "reject signal ammo");
                callerBow.setItemInHand(OFF_HAND, new ItemStack(Items.ARROW, 2));
                callerBow.invoke(false);
                for (int i = 0; i < 80; i++) advanceWeapon.accept(callerBow);
                check(callerBow.getOffhandItem().getCount() == 1 && nearFoe.getHealth() == beforeNear && farFoe.getHealth() == beforeFar, "harmless signal");
                world.setBlock(barrier, Blocks.STONE.defaultBlockState(), 2);
                swallowSmith.invoke(false);
                for (int i = 0; i < 15; i++) advanceWeapon.accept(swallowSmith);
                check(nearFoe.getHealth() == beforeNear && swallowSmith.getMainHandItem().getDamageValue() == 1, "wall stops swallow");
                world.setBlock(barrier, Blocks.AIR.defaultBlockState(), 2);
                for (int i = 0; i < 41; i++) swallowSmith.getCooldowns().tick();
                swallowSmith.invoke(false);
                for (int i = 0; i < 15; i++) advanceWeapon.accept(swallowSmith);
                check(nearFoe.getHealth() < beforeNear && farFoe.getHealth() == beforeFar, "first hostile only " + swallowSmith.feedback);
            } finally {
                nearFoe.discard();
                farFoe.discard();
                world.setBlock(barrier, oldBarrier, 2);
            }
        });
        Maker catcher = new Maker("Bladecatcher", Tests.make(world, "fork_blank", item("alloy"), item("lining_hide"), item("scale_cord")), 12);
        Maker breaker = new Maker("ArmorTester", Tests.make(world, "hammer_blank", item("alloy"), iron, item("timber")), 12);
        Maker coverer = new Maker("Raincatcher", Tests.make(world, "shield_blank", item("alloy"), item("lining_hide"), item("moon_silk")), 12);
        List<Maker> defensiveSmiths = List.of(catcher, breaker, coverer);
        for (Maker smith : defensiveSmiths) smith.tap(table, 0, false);
        helper.runAfterDelay(661, () -> {
            catcher.tune(3, 1);
            breaker.tune(4, 1);
            coverer.tune(1, 4);
        });
        helper.runAfterDelay(1762, () -> {
            for (Maker smith : defensiveSmiths) smith.tap(trial, 0, true);
        });
        helper.runAfterDelay(2203, () -> {
            for (Maker smith : defensiveSmiths) {
                smith.tap(trial, 0, false);
                smith.getData(MxtAttachments.CULTIVATION).setRealmStage(ranks.get(Identifier.parse("cofire:jindan")).orElseThrow());
                smith.setPos(launch.above(18).getBottomCenter());
                smith.setYRot(0);
                smith.setXRot(0);
                smith.setInvulnerable(false);
                smith.connection.markClientLoaded();
                smith.setNoGravity(true);
            }
            catcher.product("g_fork");
            breaker.product("g_hammer");
            coverer.product("g_shield");
            Zombie assailant = EntityType.HUSK.create(world, EntitySpawnReason.COMMAND);
            assailant.setPos(catcher.position().add(0, 0, 2));
            world.addFreshEntity(assailant);
            ServerScoreboard guardBoard = world.getScoreboard();
            PlayerTeam defenseTeam = guardBoard.addPlayerTeam("cover" + UUID.randomUUID().toString().substring(0, 6));
            try {
                DamageSource strike = world.damageSources().mobAttack(assailant);
                float hp = catcher.getHealth();
                catcher.invoke(false);
                catcher.hurtServer(world, strike, 4);
                check(catcher.getHealth() == hp && catcher.isUsingItem(), "parry " + catcher.feedback);
                float mobHp = assailant.getHealth();
                assailant.hurtServer(world, world.damageSources().playerAttack(catcher), 4);
                check(assailant.getHealth() == mobHp, "fork holds both");
                catcher.stopUsingItem();
                catcher.invulnerableTime = 0;
                catcher.hurtServer(world, strike, 4);
                check(catcher.getHealth() < hp, "release fork");
                assailant.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 147, 1));
                ItemStack mallet = breaker.getMainHandItem();
                breaker.invoke(false);
                check(breaker.getUseItemRemainingTicks() == 20, "hammer charge");
                mallet.getItem().finishUsingItem(mallet, world, breaker);
                breaker.stopUsingItem();
                MobEffectInstance remaining = assailant.getEffect(MobEffects.RESISTANCE);
                check(remaining != null && remaining.getDuration() == 147 && remaining.getAmplifier() == 0, "one layer " + breaker.feedback);
                for (int i = 0; i < 61; i++) breaker.getCooldowns().tick();
                breaker.setYRot(180);
                breaker.invoke(false);
                mallet.getItem().finishUsingItem(mallet, world, breaker);
                breaker.stopUsingItem();
                check(breaker.hasEffect(CofireControlEffects.PIN), "miss roots wielder");
                for (Maker ally : List.of(coverer, breaker))
                    guardBoard.addPlayerToTeam(ally.getScoreboardName(), defenseTeam);
                breaker.setPos(coverer.position().add(0, 0, -.9));
                Arrow incoming = EntityType.ARROW.create(world, EntitySpawnReason.COMMAND);
                DamageSource hit = world.damageSources().arrow(incoming, assailant);
                float covered = breaker.getHealth(), shieldHp = coverer.getHealth();
                coverer.invoke(false);
                breaker.invulnerableTime = coverer.invulnerableTime = 0;
                breaker.hurtServer(world, hit, 3);
                check(breaker.getHealth() == covered && coverer.getHealth() < shieldHp, "first arrow redirected " + coverer.feedback);
                breaker.invulnerableTime = 0;
                breaker.hurtServer(world, hit, 3);
                check(breaker.getHealth() < covered, "shield spent");
            } finally {
                assailant.discard();
                guardBoard.removePlayerTeam(defenseTeam);
            }
        });
        class Wayfarer extends Maker {
            Wayfarer(String design, int seconds, int fee, int west, int east, Item... parts) {
                super("Road" + design, Tests.make(world, design + "_blank", parts), fee);
                this.getData(MxtAttachments.CULTIVATION).setRealmStage(ranks.get(Identifier.parse("cofire:dongxu")).orElseThrow());
                this.tap(table, 0, false);
                helper.runAfterDelay(seconds * 6 + 1, () -> this.tune(west, east));
                helper.runAfterDelay(seconds * 16 + 2, () -> this.tap(trial, 0, true));
                helper.runAfterDelay(seconds * 20 + 3, () -> {
                    this.tap(trial, 0, false);
                    this.product("g_" + design);
                });
            }

            ItemStack wear(EquipmentSlot slot) {
                ItemStack piece = this.getMainHandItem();
                this.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
                this.setItemSlot(slot, piece);
                this.setShiftKeyDown(false);
                return piece;
            }

            void crouch(boolean down) {
                this.setShiftKeyDown(down);
                CraftTools.onPlayerTickPost(new PlayerTickEvent.Post(this));
            }
        }
        Wayfarer tide = new Wayfarer("heart", 140, 16, 4, 3, item("alloy"), item("alloy"), item("cell"), item("scale_cord"));
        helper.runAfterDelay(2806, () -> {
            BlockPos floor = table.above(43);
            Vec3 home = floor.above().getBottomCenter();
            BlockPos wall = floor.above().east(2);
            BlockState oldFloor = world.getBlockState(floor);
            BlockState oldWall = world.getBlockState(wall);
            world.setBlock(floor, Blocks.STONE.defaultBlockState(), 2);
            ItemStack sword = tide.getMainHandItem();
            Runnable mark = () -> {
                tide.setPos(home);
                tide.setOnGround(true);
                tide.invoke(false);
            };
            try {
                mark.run();
                tide.setPos(home.add(4.1, 0, 0));
                tide.invoke(true);
                check(tide.position().distanceTo(home) > 4 && !sword.isDamaged(), "tide range");
                mark.run();
                tide.setPos(home.add(4, 0, 0));
                world.setBlock(wall, Blocks.STONE.defaultBlockState(), 2);
                tide.invoke(true);
                check(tide.position().distanceTo(home) > 3 && !sword.isDamaged(), "tide wall recheck");
                world.setBlock(wall, oldWall, 2);
                mark.run();
                tide.setPos(home.add(4, 0, 0));
                tide.invoke(true);
                check(tide.position().distanceTo(home) < .01 && sword.getDamageValue() == 1, "tide recall " + tide.feedback);
                for (int i = 0; i < 201; i++) tide.getCooldowns().tick();
                mark.run();
                tide.setPos(home.add(2, 0, 0));
                tide.invoke(false);
                check(tide.position().distanceTo(home) > 1 && sword.getDamageValue() == 2, "strike spends mark");
                for (int i = 0; i < 16; i++) tide.crouch(false);
                for (int i = 0; i < 201; i++) tide.getCooldowns().tick();
                mark.run();
                tide.setPos(home.add(2, 0, 0));
            } finally {
                world.setBlock(wall, oldWall, 2);
                world.setBlock(floor, oldFloor, 2);
            }
        });
        helper.runAfterDelay(2866, () -> {
            BlockPos floor = table.above(43);
            BlockState old = world.getBlockState(floor);
            world.setBlock(floor, Blocks.STONE.defaultBlockState(), 2);
            try {
                tide.invoke(true);
                check(tide.position().distanceTo(floor.above().getBottomCenter()) > 1
                        && tide.getMainHandItem().getDamageValue() == 2, "expired tide mark");
            } finally {
                world.setBlock(floor, old, 2);
            }
        });
        Tests.make(world, "buoy_blank", paper, item("cinnabar"), cord);
        Maker chalk = new Maker("ReturnBrush", new ItemStack(paper), 4);
        BlockPos brushLoom = table.south();
        BlockState oldLoom = world.getBlockState(brushLoom);
        world.setBlock(brushLoom, Blocks.LOOM.defaultBlockState(), 2);
        try {
            chalk.setShiftKeyDown(true);
            chalk.setItemInHand(OFF_HAND, new ItemStack(item("cinnabar")));
            Runnable bindBrush = () -> NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(chalk, MAIN_HAND, brushLoom,
                    new BlockHitResult(brushLoom.getCenter(), Direction.UP, brushLoom, false)));
            bindBrush.run();
            check(chalk.getMainHandItem().is(paper) && !chalk.getOffhandItem().isEmpty(), "missing brush cord");
            chalk.getInventory().add(new ItemStack(cord));
            bindBrush.run();
            chalk.product("chalk_blank");
            check(chalk.getOffhandItem().isEmpty() && !chalk.getInventory().contains(new ItemStack(cord)), "brush materials");
        } finally {
            world.setBlock(brushLoom, oldLoom, 2);
        }
        chalk.tap(table, 0, false);
        helper.runAfterDelay(361, () -> chalk.tune(1, 3));
        helper.runAfterDelay(962, () -> chalk.tap(trial, 0, true));
        BlockPos brushPath = table.above(54), brushRoof = brushPath.above(3);
        List<BlockState> savedRoof = IntStream.range(0, 4).mapToObj(i -> world.getBlockState(brushRoof.east(i))).toList();
        List<BlockState> savedFloor = IntStream.range(0, 4).mapToObj(i -> world.getBlockState(brushPath.below().east(i))).toList();
        for (int i = 0; i < 4; i++) world.setBlock(brushRoof.east(i), Blocks.STONE.defaultBlockState(), 2);
        helper.runAfterDelay(1204, () -> {
            BlockPos path = brushPath;
            BlockPos roof = brushRoof;
            try {
                chalk.tap(trial, 0, false);
                chalk.product("g_chalk");
                ItemStack brush = chalk.getMainHandItem();
                for (int i = 0; i < 4; i++) {
                    BlockPos here = path.east(i);
                    world.setBlock(here.below(), Blocks.STONE.defaultBlockState(), 2);
                    chalk.setPos(here.getBottomCenter());
                    chalk.setOnGround(true);
                    for (int j = 0; j < 11; j++) chalk.getCooldowns().tick();
                    chalk.invoke(false);
                    if (i == 0) {
                        check(brush.getDamageValue() == 1, "first marker " + chalk.feedback + " sky=" + world.canSeeSky(here.above()) + " ground=" + chalk.onGround());
                        for (int j = 0; j < 11; j++) chalk.getCooldowns().tick();
                        chalk.invoke(false);
                        check(brush.getDamageValue() == 1, "duplicate fork");
                    }
                    check(brush.getDamageValue() == Math.min(i + 1, 3), "brush limit " + i + " " + chalk.feedback);
                }
                chalk.invoke(true);
                check(chalk.feedbackKey.equals("cofire.tool.brush_point") && brush.getDamageValue() == 3, "review route");
                chalk.setPos(roof.above().getBottomCenter());
                chalk.invoke(false);
                chalk.setPos(path.getBottomCenter());
                chalk.invoke(true);
                check(!chalk.feedbackKey.equals("cofire.tool.brush_point"), "daylight clears route");
            } finally {
                for (int i = 0; i < 4; i++) {
                    world.setBlock(roof.east(i), savedRoof.get(i), 2);
                    world.setBlock(path.below().east(i), savedFloor.get(i), 2);
                }
            }
        });
        Wayfarer windLamp = new Wayfarer("candle", 60, 4, 1, 2, item("reed_paper"), Items.AIR, Items.AIR, Items.AIR, item("char"), Items.AIR, Items.AIR, Items.AIR, cord);
        Wayfarer watchLamp = new Wayfarer("wick", 60, 4, 2, 1, item("char"), Items.AIR, Items.AIR, Items.AIR, item("reed_paper"), Items.AIR, Items.AIR, Items.AIR, cord);
        BlockPos lampSite = table.above(47);
        BlockState oldLamp = world.getBlockState(lampSite);
        BlockState oldBase = world.getBlockState(lampSite.below());
        helper.runAfterDelay(1205, () -> {
            windLamp.setPos(lampSite.getCenter());
            windLamp.invoke(false);
            check(windLamp.feedbackKey.equals("cofire.tool.draft") && windLamp.getMainHandItem().getDamageValue() == 1, "wind reading");
            world.setBlock(lampSite.below(), Blocks.STONE.defaultBlockState(), 2);
            world.setBlock(lampSite, Blocks.LANTERN.defaultBlockState(), 2);
            watchLamp.setPos(lampSite.east().getBottomCenter());
            watchLamp.tap(lampSite, 0, true);
            ItemStack registered = watchLamp.getMainHandItem().copy();
            check(registered.getDamageValue() == 1, "watch registration " + watchLamp.feedback);
            watchLamp.setItemInHand(MAIN_HAND, registered);
            watchLamp.invoke(false);
            check(watchLamp.feedbackKey.equals("cofire.tool.watch_left"), "watch stored deadline");
            watchLamp.setPos(lampSite.east(8).getBottomCenter());
            watchLamp.invoke(false);
            check(watchLamp.feedbackKey.equals("cofire.tool.watch_away"), "watch range");
            watchLamp.setPos(lampSite.east().getBottomCenter());
        });
        helper.runAfterDelay(1305, () -> {
            windLamp.feedbackKey = "";
            windLamp.crouch(false);
            check(windLamp.feedbackKey.isEmpty(), "draft should expire");
        });
        for (int i = 2206; i <= 2216; i++) helper.runAfterDelay(i, () -> watchLamp.crouch(false));
        helper.runAfterDelay(2405, () -> {
            try {
                check(watchLamp.feedbackKey.equals("cofire.tool.watch_left"), "watch last ten seconds");
                watchLamp.invoke(false);
                check(watchLamp.feedbackKey.equals("cofire.tool.watch_now") && watchLamp.getMainHandItem().getDamageValue() == 1,
                        "watch reminder without second charge");
                world.setBlock(lampSite, Blocks.AIR.defaultBlockState(), 2);
                watchLamp.invoke(false);
                check(watchLamp.feedbackKey.equals("cofire.tool.watch_away"), "removed lantern");
            } finally {
                world.setBlock(lampSite, oldLamp, 2);
                world.setBlock(lampSite.below(), oldBase, 2);
            }
        });
        Wayfarer soaring = new Wayfarer("kite", 110, 12, 2, 4, item("alloy"), item("scale_cord"), item("moon_silk"));
        Wayfarer springer = new Wayfarer("perch", 110, 12, 3, 3, item("alloy"), item("coil"), item("peg"));
        helper.runAfterDelay(2204, () -> {
            BlockPos high = table.above(39);
            soaring.setPos(high.getCenter());
            soaring.setOnGround(false);
            soaring.setYRot(0);
            soaring.setDeltaMovement(0, .2, 0);
            soaring.invoke(false);
            check(soaring.getMainHandItem().getDamageValue() == 0, "no climbing with kite");
            soaring.setDeltaMovement(0, -.5, 0);
            soaring.invoke(false);
            check(soaring.getDeltaMovement().z > .49 && soaring.getDeltaMovement().y < 0, "kite downhill");
            soaring.setPos(high.getCenter().add(0, -3, 12));
            soaring.setDeltaMovement(Vec3.ZERO);
            soaring.crouch(false);
            check(soaring.getDeltaMovement().equals(Vec3.ZERO), "kite range");
            for (int i = 0; i < 161; i++) soaring.getCooldowns().tick();
            soaring.setPos(high.getCenter());
            soaring.setDeltaMovement(0, -.4, 0);
            soaring.invoke(false);
            check(soaring.getMainHandItem().getDamageValue() == 2, "second glide");
            soaring.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
            soaring.setDeltaMovement(Vec3.ZERO);
            soaring.crouch(false);
            check(soaring.getDeltaMovement().equals(Vec3.ZERO), "release kite");
            BlockState previous = world.getBlockState(high);
            world.setBlock(high, Blocks.STONE.defaultBlockState(), 2);
            try {
                springer.setPos(high.east().getBottomCenter());
                useOn(springer, high, Direction.EAST, high.getCenter().add(.5, 0, 0));
                springer.invoke(false);
                check(springer.getDeltaMovement().y > .5 && springer.getDeltaMovement().x > 0, "wall spring");
                springer.setDeltaMovement(Vec3.ZERO);
                springer.invoke(false);
                check(springer.getDeltaMovement().equals(Vec3.ZERO), "spent pin");
            } finally {
                world.setBlock(high, previous, 2);
            }
        });
        Wayfarer mudWalker = new Wayfarer("shoes", 60, 4, 2, 1, cord, cord, item("lining_hide"));
        Wayfarer hovering = new Wayfarer("step", 140, 16, 2, 4, item("lining_hide"), item("lining_hide"), item("cell"), item("coil"));
        Wayfarer molting = new Wayfarer("shell", 165, 20, 3, 4, item("moon_silk"), item("moon_silk"), item("cell"), item("lining_hide"));
        new Wayfarer("anchor", 195, 24, 4, 4, item("alloy"), item("alloy"), item("cell"), item("cell"), item("coil"));
        helper.runAfterDelay(1204, () -> {
            BlockPos surface = launch.above(5);
            BlockState original = world.getBlockState(surface);
            try {
                world.setBlock(surface, Blocks.MUD.defaultBlockState(), 2);
                mudWalker.setPos(surface.getBottomCenter().add(0, .875, 0));
                mudWalker.setOnGround(true);
                ItemStack pair = mudWalker.wear(EquipmentSlot.FEET);
                mudWalker.setSprinting(true);
                mudWalker.crouch(true);
                check(MovementTools.mudProof(mudWalker) && !mudWalker.isSprinting()
                        && pair.getDamageValue() == 1, "mud pattens " + mudWalker.getOnPos());
                mudWalker.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
                check(!MovementTools.mudProof(mudWalker), "pattens removed");
            } finally {
                world.setBlock(surface, original, 2);
            }
        });
        helper.runAfterDelay(2804, () -> {
            hovering.setPos(launch.getCenter());
            ItemStack pair = hovering.wear(EquipmentSlot.FEET);
            hovering.setOnGround(false);
            hovering.fallDistance = 11;
            hovering.setDeltaMovement(0, -.6, 0);
            hovering.getAbilities().flying = true;
            hovering.crouch(true);
            check(pair.getDamageValue() == 0 && hovering.getDeltaMovement().y < 0, "flight excludes hover");
            hovering.crouch(false);
            hovering.getAbilities().flying = false;
            hovering.crouch(true);
            check(pair.getDamageValue() == 1 && hovering.getDeltaMovement().equals(Vec3.ZERO) && hovering.fallDistance == 11, "retain fall distance");
            helper.startSequence().thenExecuteAfter(40, () -> {
                hovering.setDeltaMovement(0, -.6, 0);
                hovering.crouch(true);
                check(hovering.getDeltaMovement().y < 0 && pair.getDamageValue() == 1, "hover expires");
            });
        });
        helper.runAfterDelay(3304, () -> {
            ItemStack coat = molting.wear(EquipmentSlot.CHEST);
            molting.crouch(true);
            check(coat.getDamageValue() == 0, "no binding");
            molting.crouch(false);
            molting.addEffect(new MobEffectInstance(CofireControlEffects.PIN, 80, 1));
            molting.crouch(true);
            check(coat.getDamageValue() == 1 && molting.getEffect(CofireControlEffects.PIN).getAmplifier() == 0, "shed one layer");
        });
        for (boolean blastTest : List.of(true, false)) {
            Maker still = new Maker("Serenity" + blastTest, item("g_anchor").getDefaultInstance(), 0);
            still.getData(MxtAttachments.CULTIVATION).setRealmStage(ranks.get(Identifier.parse("cofire:dongxu")).orElseThrow());
            still.setOnGround(true);
            still.invoke(false);
            check(still.getMainHandItem().getDamageValue() == 1, "bell primed " + still.feedback);
            helper.runAfterDelay(41, () -> {
                still.setDeltaMovement(Vec3.ZERO);
                if (blastTest) {
                    ExplosionKnockbackEvent shockWave = new ExplosionKnockbackEvent(world, new ServerExplosion(world, null, null, null, still.position(), 2, false,
                            Explosion.BlockInteraction.KEEP), still, new Vec3(.3, .5, 0), List.of());
                    NeoForge.EVENT_BUS.post(shockWave);
                    check(shockWave.getKnockbackVelocity().equals(Vec3.ZERO), "bell absorbs blast");
                } else still.knockback(.6, 1, 0);
                check(still.getDeltaMovement().equals(Vec3.ZERO) && still.hasEffect(CofireControlEffects.PIN), "bell roots");
                still.knockback(.6, 1, 0);
                check(still.getDeltaMovement().x < 0, "bell spent");
            });
        }
        Maker filterSmith = new Maker("DustMask", Tests.make(world, "mask_blank", item("lining_hide"), item("char"), item("salt")), 8);
        Maker matSmith = new Maker("Meditation", Tests.make(world, "mat_blank", item("moon_silk"), cord, item("lining_hide")), 8);
        Maker strata = new Maker("Strata", Tests.make(world, "fault_blank", item("clear_lens"), item("clear_lens"), item("cell"), iron), 16);
        for (Maker maker : List.of(filterSmith, matSmith, strata)) maker.tap(table, 0, false);
        helper.runAfterDelay(511, () -> {
            filterSmith.tune(2, 2);
            matSmith.tune(1, 3);
        });
        helper.runAfterDelay(1362, () -> {
            filterSmith.tap(trial, 0, true);
            matSmith.tap(trial, 0, true);
        });
        helper.runAfterDelay(1703, () -> {
            filterSmith.tap(trial, 0, false);
            filterSmith.product("g_mask");
            ItemStack maskStack = filterSmith.getMainHandItem();
            filterSmith.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
            filterSmith.setItemSlot(EquipmentSlot.HEAD, maskStack);
            FieldRemedy.dust(filterSmith);
            FieldRemedy.dust(filterSmith);
            check(!filterSmith.hasEffect(MobEffects.BLINDNESS) && maskStack.getDamageValue() == 1, "mask protection");
            filterSmith.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            FieldRemedy.dust(filterSmith);
            check(filterSmith.hasEffect(MobEffects.BLINDNESS), "removed mask");
            matSmith.tap(trial, 0, false);
            matSmith.product("g_mat");
            matSmith.setPos(launch.getCenter());
            BlockPos stovePos = launch.east(3).above(2);
            BlockPos screenPos = stovePos.west();
            BlockState stoveOld = world.getBlockState(stovePos);
            BlockState screenOld = world.getBlockState(screenPos);
            try {
                world.setBlock(stovePos, Blocks.FURNACE.defaultBlockState().setValue(BlockStateProperties.LIT, true), 2);
                world.setBlock(screenPos, Blocks.STONE.defaultBlockState(), 2);
                matSmith.invoke(false);
                check(matSmith.feedback.contains("cofire.tool.quiet") || !matSmith.feedbackKey.equals("cofire.tool.noise"), "hidden stove");
                for (int i = 0; i < 41; i++) matSmith.getCooldowns().tick();
                world.setBlock(screenPos, Blocks.AIR.defaultBlockState(), 2);
                matSmith.invoke(false);
                check(matSmith.feedbackKey.equals("cofire.tool.noise") && world.getBlockState(stovePos).is(Blocks.FURNACE), "visible stove " + matSmith.feedback);
            } finally {
                world.setBlock(stovePos, stoveOld, 2);
                world.setBlock(screenPos, screenOld, 2);
            }
        });
        helper.runAfterDelay(841, () -> strata.tune(3, 3));
        helper.runAfterDelay(2242, () -> strata.tap(trial, 0, true));
        helper.runAfterDelay(2803, () -> {
            strata.tap(trial, 0, false);
            strata.product("g_fault");
            strata.setPos(launch.getCenter());
            strata.getData(MxtAttachments.CULTIVATION).setRealmStage(ranks.get(Identifier.parse("cofire:yuanying")).orElseThrow());
            BlockPos oreA = launch.west(2).above();
            BlockPos oreB = launch.east(2).above();
            BlockState priorA = world.getBlockState(oreA);
            BlockState priorB = world.getBlockState(oreB);
            try {
                world.setBlock(oreA, Blocks.IRON_ORE.defaultBlockState(), 2);
                world.setBlock(oreB, Blocks.GOLD_ORE.defaultBlockState(), 2);
                strata.tap(oreA, 0, false);
                strata.tap(oreA, 0, false);
                check(strata.getMainHandItem().getDamageValue() == 0, "repeat face");
                strata.tap(oreB, 0, false);
                check(strata.getMainHandItem().getDamageValue() == 1, "second exposed ore " + strata.feedback);
            } finally {
                world.setBlock(oreA, priorA, 2);
                world.setBlock(oreB, priorB, 2);
            }
        });
        Maker cutter = new Maker("Raincutter", Tests.make(world, "shear_blank", item("alloy"), item("clear_lens"), cord), 12);
        cutter.invoke(true);
        check(cutter.feedbackKey.equals("cofire.coldwork.plan") && cutter.funds() == 12
                && Coldwork.inspect(cutter.getMainHandItem()) == null, "preview must not start work");
        cutter.primeLesson("g_shear");
        cutter.tap(table, 0, false);
        ItemStack paidBlank = cutter.getMainHandItem();
        Coldwork.Plan paidPlan = paidBlank.get(CofireDataComponents.COLDWORK_PLAN.get());
        Coldwork.Work paidWork = Coldwork.inspect(paidBlank);
        Coldwork.Plan savedPlan = new Coldwork.Plan(paidPlan.family(), 90, 1, 4, paidPlan.product(), paidPlan.scrap(), paidPlan.costs(), paidPlan.grades());
        paidBlank.set(CofireDataComponents.COLDWORK_PLAN.get(), savedPlan);
        cutter.invoke(true);
        check(cutter.feedbackKey.equals("cofire.coldwork.status") && savedPlan.hint().equals(cutter.preview) && cutter.funds() == 0
                        && Coldwork.inspect(paidBlank).equals(paidWork) && paidBlank.get(CofireDataComponents.COLDWORK_PLAN.get()) == savedPlan,
                "inspection changed paid work");
        paidBlank.set(CofireDataComponents.COLDWORK_PLAN.get(), paidPlan);
        helper.runAfterDelay(661, () -> cutter.tune(3, 2));
        helper.runAfterDelay(1762, () -> cutter.tap(trial, 0, true));
        helper.runAfterDelay(2203, () -> {
            cutter.tap(trial, 0, false);
            cutter.product("g_shear");
            cutter.teach(cutter.getMainHandItem(), -1);
            cutter.setPos(launch.getCenter());
            cutter.setYRot(0);
            cutter.setXRot(0);
            ArrayList<Arrow> shots = new ArrayList<>();
            try {
                for (double dz : new double[]{1, 2, 2.5, -1, 4, .5, .75}) {
                    Arrow shot = new Arrow(world, cutter.getX(), cutter.getEyeY(), cutter.getZ() + dz,
                            (dz == .5 ? Items.TIPPED_ARROW : Items.ARROW).getDefaultInstance(), null);
                    shot.setDeltaMovement(0, 0, dz < 0 || dz == .75 ? 1 : -1);
                    shots.add(shot);
                    world.addFreshEntity(shot);
                }
                cutter.invoke(false);
                check(shots.stream().allMatch(Entity::isAlive), "realm gate");
                cutter.getData(MxtAttachments.CULTIVATION).setRealmStage(ranks.get(Identifier.parse("cofire:jindan")).orElseThrow());
                cutter.invoke(false);
                cutter.invoke(false);
                check(shots.subList(0, 2).stream().noneMatch(Entity::isAlive) && shots.subList(2, 7).stream().allMatch(Entity::isAlive)
                        && cutter.getMainHandItem().getDamageValue() == 1, "raincutter selection and cooldown " + cutter.feedback);
            } finally {
                shots.forEach(Entity::discard);
            }
        });
        Maker ringSmith = new Maker("RingSmith", Tests.make(world, "brace_blank", iron, item("lining_hide"), item("peg"), cord), 8);
        ringSmith.tap(table, 0, false);
        helper.runAfterDelay(511, () -> ringSmith.tune(2, 3));
        helper.runAfterDelay(1362, () -> ringSmith.tap(trial, 0, true));
        helper.runAfterDelay(1703, () -> {
            ringSmith.tap(trial, 0, false);
            ringSmith.product("g_brace");
            ItemStack ring = ringSmith.getMainHandItem();
            BlockPos post = table.above(35);
            Vec3 beside = post.getBottomCenter().add(.8, 0, 0);
            Runnable clasp = () -> {
                for (int i = 0; i < 41; i++) ringSmith.getCooldowns().tick();
                useOn(ringSmith, post, Direction.EAST, post.getCenter().add(.5, 0, 0));
            };
            world.setBlockAndUpdate(post, Blocks.OAK_LOG.defaultBlockState());
            try {
                ringSmith.setPos(beside);
                clasp.run();
                check(ring.getDamageValue() == 0, "single log");
                world.setBlockAndUpdate(post.above(), Blocks.OAK_LOG.defaultBlockState());
                clasp.run();
                clasp.run();
                check(ringSmith.funds() == 0 && ring.getDamageValue() == 1, "grip payment " + ringSmith.feedback);
                ringSmith.setDeltaMovement(Vec3.ZERO);
                ringSmith.knockback(.6, 1, 0);
                check(ringSmith.getDeltaMovement().equals(Vec3.ZERO), "grip blocked");
                ringSmith.knockback(.6, 1, 0);
                check(ringSmith.getDeltaMovement().x < -.5, "grip spent");
                clasp.run();
                ringSmith.setPos(beside.add(1, 0, 0));
                CraftTools.onPlayerTickPost(new PlayerTickEvent.Post(ringSmith));
                ringSmith.setPos(beside);
                check(!ringSmith.hasData(CofireAttachments.PILLAR_GRIP.get()), "left pillar");
                clasp.run();
                ExplosionKnockbackEvent shock = new ExplosionKnockbackEvent(world, new ServerExplosion(world, null, null, null, beside, 2, false,
                        Explosion.BlockInteraction.KEEP), ringSmith, new Vec3(.2, .4, 0), List.of());
                NeoForge.EVENT_BUS.post(shock);
                check(shock.getKnockbackVelocity().equals(Vec3.ZERO), "pillar explosion");
                clasp.run();
                world.setBlockAndUpdate(post.above(), Blocks.AIR.defaultBlockState());
                ringSmith.setDeltaMovement(Vec3.ZERO);
                ringSmith.knockback(.6, 1, 0);
                check(ringSmith.getDeltaMovement().x < -.5 && ring.getDamageValue() == 4, "broken pillar");
            } finally {
                world.setBlockAndUpdate(post, Blocks.AIR.defaultBlockState());
                world.setBlockAndUpdate(post.above(), Blocks.AIR.defaultBlockState());
            }
        });
        Maker fisher = new Maker("Fisher", Tests.make(world, "net_blank", item("scale_cord"), item("timber")), 8);
        fisher.tap(table, 0, false);
        helper.runAfterDelay(481, () -> fisher.tune(3, 1));
        helper.runAfterDelay(1282, () -> fisher.tap(trial, 0, true));
        helper.runAfterDelay(1603, () -> {
            fisher.tap(trial, 0, false);
            fisher.product("g_net");
            check(fisher.funds() == 0, "net bill");
            BlockPos netPool = table.above(32);
            world.setBlockAndUpdate(netPool, Blocks.WATER.defaultBlockState());
            fisher.setPos(netPool.above().south(3).getBottomCenter());
            ItemEntity mine = new ItemEntity(world, netPool.getX() + .5, netPool.getY() + .9, netPool.getZ() + .5, new ItemStack(Items.APPLE, 3));
            mine.setThrower(fisher);
            world.addFreshEntity(mine);
            try {
                ItemStack net = fisher.getMainHandItem();
                mine.setPickUpDelay(10);
                fisher.invoke(false);
                mine.setNoPickUpDelay();
                mine.setTarget(UUID.randomUUID());
                fisher.invoke(false);
                mine.setTarget(null);
                mine.setThrower(new Maker("Other", ItemStack.EMPTY, 0));
                fisher.invoke(false);
                mine.setThrower(fisher);
                fisher.setPos(netPool.above().south(5).getBottomCenter());
                fisher.invoke(false);
                fisher.setPos(netPool.above().south(3).getBottomCenter());
                world.setBlockAndUpdate(netPool, Blocks.AIR.defaultBlockState());
                fisher.invoke(false);
                world.setBlockAndUpdate(netPool, Blocks.WATER.defaultBlockState());
                for (int slot = 1; slot < 36; slot++)
                    fisher.getInventory().setItem(slot, new ItemStack(Items.STONE, 64));
                fisher.invoke(false);
                check(mine.isAlive() && net.getDamageValue() == 0, "invalid net pickup");
                fisher.getInventory().setItem(1, ItemStack.EMPTY);
                BiFunction<Maker, Integer, ItemEntity> toss = (owner, count) -> {
                    ItemEntity loose = new ItemEntity(world, mine.getX(), mine.getY(), mine.getZ(), new ItemStack(Items.APPLE, count));
                    loose.setThrower(owner);
                    loose.setDeltaMovement(Vec3.ZERO);
                    world.addFreshEntity(loose);
                    return loose;
                };
                ItemEntity other = toss.apply(new Maker("Neighbour", ItemStack.EMPTY, 0), 1);
                mine.setDeltaMovement(Vec3.ZERO);
                mine.tickCount = 40;
                mine.tick();
                check(!other.isAlive() && mine.getItem().getCount() == 4, "mixed vanilla merge");
                ItemEntity larger = toss.apply(fisher, 6);
                larger.tickCount = 40;
                larger.tick();
                check(!mine.isAlive() && larger.getItem().getCount() == 10, "mixed second merge");
                fisher.invoke(false);
                check(larger.isAlive() && net.getDamageValue() == 0, "mixed origin net pickup");
                larger.discard();
                ItemEntity clean = toss.apply(fisher, 2);
                ItemEntity extra = toss.apply(fisher, 1);
                clean.tickCount = 40;
                clean.tick();
                check(!extra.isAlive() && clean.getItem().getCount() == 3, "same owner merge");
                fisher.invoke(false);
                check(!clean.isAlive() && fisher.getInventory().countItem(Items.APPLE) == 3 && net.getDamageValue() == 1,
                        "net pickup " + fisher.feedback + " owner=" + clean.getOwner());
            } finally {
                mine.discard();
                world.setBlockAndUpdate(netPool, Blocks.AIR.defaultBlockState());
            }
        });
        Maker hook = new Maker("Hook", hookBlank, 12);
        Maker scale = new Maker("Scale", scaleBlank, 3);
        Maker needle = new Maker("Needle", needleBlank, 30);
        Maker broken = new Maker("Broken", hookBlank.copy(), 4);
        scale.tap(table, 0, false);
        check(scale.funds() == 3 && Coldwork.inspect(scale.getMainHandItem()) == null, "insufficient work funds");
        scale.funds(12);
        for (Maker maker : List.of(hook, scale, needle, broken)) maker.tap(table, 0, false);
        hook.tap(table, 0, false);
        check(hook.funds() == 8 && scale.funds() == 8 && needle.funds() == 12 && broken.funds() == 0, "exact work payments");
        Coldwork.Work launched = Coldwork.inspect(hook.getMainHandItem());
        hook.tap(table, -.3, false);
        check(Coldwork.inspect(hook.getMainHandItem()).equals(launched), "early setup");

        helper.runAfterDelay(331, () -> {
            hook.tune(2, 2);
            broken.tune(5, 0);
            broken.product("hook_frame");
            Tests.make(world, "hook_blank", item("hook_frame"), cord);
        });
        helper.runAfterDelay(361, () -> scale.tune(2, 2));
        helper.runAfterDelay(781, () -> needle.tune(3, 2));
        helper.runAfterDelay(882, () -> hook.tap(trial, 0, true));
        helper.runAfterDelay(962, () -> scale.tap(trial, 0, true));
        helper.runAfterDelay(1103, () -> {
            hook.tap(trial, 0, false);
            hook.product("g_hook");
        });
        helper.runAfterDelay(1203, () -> {
            scale.tap(trial, 0, false);
            check(Coldwork.inspect(scale.getMainHandItem()).repairs() == 1 && scale.funds() == 8, "retry without fresh bill");
            scale.tap(table, .3, true);
        });
        helper.runAfterDelay(1324, () -> scale.tap(trial, 0, true));
        helper.runAfterDelay(1565, () -> {
            scale.tap(trial, 0, false);
            scale.product("g_scale");
            check(scale.getMainHandItem().get(MxtDataComponents.QUALITY)
                    .is(Identifier.parse("cofire:high")), "repair quality");
            scale.setItemInHand(OFF_HAND, new ItemStack(Items.STICK, 2));
            scale.invoke(false);
            check(scale.funds() == 8 && scale.getMainHandItem().getDamageValue() == 0, "no sample");
            scale.invoke(true);
            scale.setItemInHand(OFF_HAND, new ItemStack(Items.SAND, 8));
            scale.invoke(false);
            check(scale.funds() == 8, "wrong cargo");
            scale.setItemInHand(OFF_HAND, new ItemStack(Items.STICK, 5));
            scale.invoke(false);
            scale.invoke(false);
            check(scale.funds() == 4 && scale.getMainHandItem().getDamageValue() == 1
                    && scale.getOffhandItem().getCount() == 5, "only successful comparison pays");
        });
        helper.runAfterDelay(2082, () -> needle.tap(trial, 0, true));
        helper.runAfterDelay(2603, () -> {
            needle.tap(trial, 0, false);
            needle.product("needle");
            BlockPos bank = table.south();
            world.setBlockAndUpdate(bank, Blocks.STONE.defaultBlockState());
            BlockPos first = bank.above();
            for (int i = 0; i < 3; i++)
                world.setBlock(first.east(i), Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, i + 1), 2);
            useOn(needle, bank, Direction.UP, first.getCenter());
            check(needle.getMainHandItem().getDamageValue() == 1 && needle.funds() == 12, "water reading only wears tool");
            needle.getCooldowns().removeCooldown(needle.getCooldowns().getCooldownGroup(needle.getMainHandItem()));
            needle.getData(MxtAttachments.CULTIVATION).setRealmStage(novice);
            useOn(needle, bank, Direction.UP, first.getCenter());
            check(needle.getMainHandItem().getDamageValue() == 1, "realm refusal");
        });
        BlockPos river = table.above(8).east(3);
        Boat boat = EntityType.OAK_BOAT.create(world, EntitySpawnReason.COMMAND);
        helper.runAfterDelay(2608, () -> {
            for (int x = -4; x <= 1; x++)
                for (int z = -1; z <= 1; z++) {
                    BlockPos cell = river.offset(x, 0, z);
                    world.setBlockAndUpdate(cell.below(), Blocks.STONE.defaultBlockState());
                    world.setBlockAndUpdate(cell, Blocks.WATER.defaultBlockState());
                    world.setBlockAndUpdate(cell.above(), Blocks.AIR.defaultBlockState());
                }
            boat.setPos(river.getCenter().add(0, .48, 0));
            world.addFreshEntity(boat);
        });
        helper.runAfterDelay(2622, () -> {
            TestSession helm = TestSession.open(world, new GameProfile(UUID.randomUUID(), "Pilot"));
            TestSession seat = TestSession.open(world, new GameProfile(UUID.randomUUID(), "Passenger"));
            ServerPlayer pilot = helm.player();
            ServerPlayer passenger = seat.player();
            for (ServerPlayer rider : List.of(pilot, passenger)) {
                rider.connection.markClientLoaded();
                rider.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
                rider.setPos(boat.position());
            }
            pilot.setItemInHand(MAIN_HAND, item("travel_glass_skiff").getDefaultInstance());
            pilot.getData(MxtAttachments.CULTIVATION).setRealmStage(rank);
            ResourceHolderAttachment wallet = pilot.getData(SaturnAttachments.RESOURCE_HOLDER);
            wallet.set(mana, 10);
            Runnable escort = () -> pilot.getMainHandItem().getItem().use(world, pilot, MAIN_HAND);
            ServerScoreboard board = world.getScoreboard();
            PlayerTeam team = board.addPlayerTeam("skiff");
            board.addPlayerToTeam(pilot.getScoreboardName(), team);
            board.addPlayerToTeam(passenger.getScoreboardName(), team);
            passenger.setPos(boat.position());
            world.addNewPlayer(passenger);
            BlockPos riverCell = boat.blockPosition();
            Vec3 original = boat.getDeltaMovement();
            BlockState water = world.getBlockState(riverCell);
            BlockState nextWater = world.getBlockState(riverCell.east());
            try {
                check(pilot.startRiding(boat, true, false), "pilot boarding");
                check(passenger.startRiding(boat, true, false), "passenger boarding");
                check(boat.isInWater() && boat.getControllingPassenger() == pilot, "boat afloat");
                passenger.setHealth(5);
                world.setBlock(riverCell, Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 1), 2);
                world.setBlock(riverCell.east(), Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 4), 2);
                Vec3 current = world.getFluidState(riverCell).getFlow(world, riverCell);
                check(current.horizontalDistance() > .5, "skiff current");
                boat.setDeltaMovement(current.scale(-.2));
                escort.run();
                check(wallet.get(mana) == 10, "upstream refusal " + wallet.get(mana));
                boat.setDeltaMovement(Vec3.ZERO);
                escort.run();
                TravelParty.onPlayerTickPost(new PlayerTickEvent.Post(pilot));
                check(wallet.get(mana) == 7 && boat.getDeltaMovement().dot(current) > 0, "downstream escort " + wallet.get(mana));
                passenger.stopRiding();
                boat.setDeltaMovement(Vec3.ZERO);
                TravelParty.onPlayerTickPost(new PlayerTickEvent.Post(pilot));
                check(boat.getDeltaMovement().equals(Vec3.ZERO), "passenger departure");
            } finally {
                passenger.stopRiding();
                pilot.stopRiding();
                world.removePlayerImmediately(passenger, Entity.RemovalReason.DISCARDED);
                board.removePlayerTeam(team);
                helm.channel().finishAndReleaseAll();
                seat.channel().finishAndReleaseAll();
                world.setBlock(riverCell, water, 2);
                world.setBlock(riverCell.east(), nextWater, 2);
                boat.setDeltaMovement(original);
            }
            ItemStack tool = hook.getMainHandItem();
            hook.setItemInHand(MAIN_HAND, new ItemStack(item("g_keel")));
            hook.funds(16);
            hook.setPos(river.west(2).getCenter().add(0, .8, 0));
            double before = boat.getX();
            Runnable pull = () -> NeoForge.EVENT_BUS.post(new PlayerInteractEvent.EntityInteractSpecific(hook, MAIN_HAND, boat, Vec3.ZERO));
            pull.run();
            check(hook.funds() == 16 && boat.getX() == before, "unregistered boat");
            boat.getPersistentData().putString("cofire:boat_owner", hook.getStringUUID());
            check(!KeelStone.isMoored(boat), "unmoored setup");
            pull.run();
            check(hook.funds() == 8 && boat.getX() == before && KeelStone.isMoored(boat), "registered boat moored");
            pull.run();
            check(hook.funds() == 8 && KeelStone.isMoored(boat), "keel cooldown");
            hook.setItemInHand(MAIN_HAND, tool);
            check(!KeelStone.isMoored(boat), "switch releases mooring");
            hook.setPos(river.west(4).getCenter().add(0, .8, 0));
            pull.run();
            check(hook.funds() == 4 && boat.getX() < before - 1 && tool.getDamageValue() == 1, "registered boat pulled: " + hook.feedback);
            pull.run();
            check(hook.funds() == 4 && tool.getDamageValue() == 1, "hook cooldown");
            TestSession session = TestSession.open(world, new GameProfile(UUID.randomUUID(), "BagSailor"));
            ServerPlayer sailor = session.player();
            EmbeddedChannel channel = session.channel();
            sailor.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            sailor.setItemInHand(MAIN_HAND, carrier.getMainHandItem().copy());
            carrier.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
            Runnable open = () -> sailor.getMainHandItem().getItem().use(world, sailor, MAIN_HAND);
            sailor.setPos(boat.position());
            sailor.setItemInHand(OFF_HAND, ItemStack.EMPTY);
            check(sailor.startRiding(boat, true, false), "board");
            open.run();
            check(sailor.getOffhandItem().isEmpty(), "wet satchel");
            sailor.setItemInHand(OFF_HAND, new ItemStack(item("rough_10"), 2));
            open.run();
            check(sailor.getOffhandItem().getCount() == 1, "first coat " + sailor.getOffhandItem() + " " + sailor.getMainHandItem());
            open.run();
            check(sailor.getOffhandItem().getCount() == 1, "repeat coat " + sailor.getMainHandItem().getComponents());
            sailor.setItemInHand(OFF_HAND, ItemStack.EMPTY);
            open.run();
            check(sailor.getOffhandItem().getCount() == 8, "sealed voyage");
            sailor.stopRiding();
            check(sailor.startRiding(boat, true, false), "reboard");
            sailor.setItemInHand(OFF_HAND, ItemStack.EMPTY);
            open.run();
            check(sailor.getOffhandItem().isEmpty(), "coat expired");
            sailor.stopRiding();
            ItemStack pad = Tests.make(world, "rough_11", item("beast_bee_b")).copyWithCount(2);
            sailor.setItemInHand(MAIN_HAND, pad);
            open.run();
            check(pad.getCount() == 2, "lining on shore");
            ChestBoat chest = EntityType.OAK_CHEST_BOAT.create(world, EntitySpawnReason.COMMAND);
            chest.setPos(boat.position());
            chest.setItem(0, new ItemStack(Items.DIAMOND, 3));
            world.addFreshEntity(chest);
            check(sailor.startRiding(chest, true, false), "board chest boat");
            open.run();
            open.run();
            check(pad.getCount() == 1, "lining charge");
            sailor.stopRiding();
            DamageSource blast = world.damageSources().explosion(null);
            chest.hurtServer(world, world.damageSources().playerAttack(sailor), 1);
            check(chest.getDamage() == 10, "manual dismantling");
            chest.setInvulnerable(true);
            check(!chest.hurtServer(world, blast, 8), "invulnerable chest boat");
            chest.setInvulnerable(false);
            chest.hurtServer(world, blast, 8);
            check(chest.isAlive() && chest.getDamage() == 10 && chest.getItem(0).getCount() == 3, "lining absorbed blast");
            chest.hurtServer(world, blast, 1);
            check(chest.getDamage() == 20, "lining only once");
            AABB area = chest.getBoundingBox().inflate(3);
            IntSupplier diamonds = () -> world.getEntitiesOfClass(
                            ItemEntity.class, area).stream()
                    .map(ItemEntity::getItem)
                    .filter(stack -> stack.is(Items.DIAMOND)).mapToInt(ItemStack::getCount).sum();
            int beforeDrop = diamonds.getAsInt();
            check(sailor.startRiding(chest, true, false), "board for second lining");
            open.run();
            check(sailor.getMainHandItem().isEmpty(), "refit after impact");
            sailor.stopRiding();
            Arrow arrow = EntityType.ARROW.create(world, EntitySpawnReason.COMMAND);
            DamageSource shot = world.damageSources().arrow(arrow, sailor);
            chest.hurtServer(world, shot, 8);
            check(chest.isAlive() && chest.getDamage() == 20 && diamonds.getAsInt() == beforeDrop, "cushioned arrow");
            chest.hurtServer(world, shot, 8);
            check(chest.isRemoved() && diamonds.getAsInt() == beforeDrop + 3, "single cargo drop");
            for (String binder : List.of("herb_root", "herb_seal"))
                Tests.make(world, "seal_clay", item("rough_0"), item(binder));
            ItemStack patch = Tests.make(world, "seal_clay", item("rough_0"), Items.STRING).copyWithCount(4);
            sailor.setItemInHand(MAIN_HAND, patch);
            boat.setPos(river.getCenter());
            world.setBlockAndUpdate(river, Blocks.WATER.defaultBlockState());
            sailor.setPos(boat.position());
            check(sailor.startRiding(boat, true, false), "helm for patch");
            open.run();
            check(patch.getCount() == 4, "sound hull");
            boat.hurtServer(world, blast, 1);
            open.run();
            open.run();
            check(patch.getCount() == 3 && boat.getDamage() == 10, "plug once without repair " + boat.getDamage());
            boat.hurtServer(world, blast, 1);
            check(boat.getDamage() == 20, "ordinary damage through patch");
            boat.hurtServer(world, blast, 3);
            check(boat.isAlive() && boat.getDamage() == 20, "patch prevented wreck");
            open.run();
            check(patch.getCount() == 2, "fresh patch");
            sailor.stopRiding();
            check(sailor.startRiding(boat, true, false), "reboard after patch");
            boat.hurtServer(world, blast, 3);
            check(boat.isRemoved(), "patch expired on dismount");
            Raft landing = EntityType.BAMBOO_RAFT.create(world, EntitySpawnReason.COMMAND);
            landing.setPos(river.getCenter());
            check(world.addFreshEntity(landing), "spawn shore raft");
            sailor.setPos(landing.position());
            check(sailor.startRiding(landing, true, false), "steer raft");
            landing.hurtServer(world, blast, 1);
            open.run();
            check(patch.getCount() == 1, "patch raft");
            BlockPos shore = river.above(4);
            world.setBlockAndUpdate(shore, Blocks.STONE.defaultBlockState());
            landing.setPos(shore.above().getBottomCenter());
            helper.startSequence().thenExecuteAfter(4, () -> {
                try {
                    check(sailor.getVehicle() == landing && landing.isAlive(), "still aboard on shore");
                    landing.setPos(river.getCenter());
                    landing.setOnGround(false);
                    landing.hurtServer(world, blast, 8);
                    check(landing.isRemoved(), "patch expired after dry landing");
                } finally {
                    world.setBlockAndUpdate(shore, Blocks.AIR.defaultBlockState());
                    channel.finishAndReleaseAll();
                }
            });
        });
        ItemStack vines = Tests.makeBatch(world, "cord", 2, Items.STRING, Items.KELP);
        ItemStack resin = Tests.make(world, "resin", Items.RESIN_CLUMP);
        ItemStack rope = Tests.make(world, "scale_cord", vines.getItem(), vines.getItem(), resin.getItem());
        ItemStack rush = Tests.makeBatch(world, "dry_rush", 2, Items.DRIED_KELP, Items.DEAD_BUSH);
        Item silk = Tests.make(world, "moon_silk", Items.STRING, Items.STRING, rush.getItem()).getItem();
        Item silkLining = Tests.make(world, "rough_11", item("beast_bee_b")).getItem();
        Item secondSilk = Tests.make(world, "moon_silk", silkLining, Items.STRING, rush.getItem()).getItem();
        Item thread = Tests.make(world, "rough_12", item("beast_otter_b")).getItem();
        Tests.make(world, "scale_cord", thread, vines.getItem(), resin.getItem());
        Tests.make(world, "coil", Items.COPPER_INGOT, Tests.make(world, "rough_2", item("ore_fire")).getItem());
        Tests.make(world, "timber", Items.OAK_LOG, Tests.make(world, "rough_10", item("beast_bee_a")).getItem());
        Tests.make(world, "seal_clay", item("rough_0"), resin.getItem());
        Tests.make(world, "plumb_blank", item("cord"), Tests.make(world, "rough_4", item("ore_pole")).getItem());
        Tests.make(world, "clear_dew", Items.GLASS_BOTTLE, Tests.make(world, "rough_5", item("nature_spring")).getItem());
        Tests.make(world, "binding_gum", Tests.make(world, "rough_6", item("nature_brine")).getItem(), Items.WHEAT);
        Tests.make(world, "ember_core", item("resin"), Tests.make(world, "rough_7", item("nature_heat")).getItem());
        Tests.make(world, "reed_probe_blank", item("echo_reed"), Tests.make(world, "rough_8", item("nature_wind")).getItem(), item("rough_12"));
        Tests.make(world, "trace_foil", Items.PAPER, Tests.make(world, "rough_9", item("nature_light")).getItem());
        Tests.make(world, "brace_blank", item("ringing_iron"), item("lining_hide"), Tests.make(world, "rough_13", item("beast_goat_a")).getItem(), item("cord"));
        Tests.make(world, "text_blueprint", Items.PAPER, Tests.make(world, "rough_14", item("beast_moth_a")).getItem(), Items.IRON_NUGGET);
        Maker flyer = new Maker("Flyer", Tests.make(world, "sail_blank", silk, secondSilk, rope.getItem(), item("cell"), item("alloy")), 8);
        flyer.tap(table, 0, false);
        helper.runAfterDelay(1171, () -> flyer.tune(3, 2));
        helper.runAfterDelay(3122, () -> flyer.tap(trial, 0, true));
        helper.runAfterDelay(3903, () -> {
            flyer.tap(trial, 0, false);
            flyer.product("g_sail");
            ItemStack sail = flyer.getMainHandItem();
            BlockPos start = table.above(5);
            BlockPos end = start.east(4);
            for (int i = 0; i <= 4; i++) {
                world.setBlockAndUpdate(start.east(i), Blocks.AIR.defaultBlockState());
                world.setBlockAndUpdate(start.east(i).above(), Blocks.AIR.defaultBlockState());
            }
            for (Direction dir : Direction.Plane.HORIZONTAL)
                if (dir != Direction.EAST)
                    world.setBlockAndUpdate(start.relative(dir), Blocks.STONE.defaultBlockState());
            world.setBlockAndUpdate(end.below(), Blocks.STONE.defaultBlockState());
            flyer.setPos(Vec3.atBottomCenterOf(end));
            flyer.setItemInHand(MAIN_HAND, item("rough_8").getDefaultInstance());
            flyer.getMainHandItem().getItem().useOn(new UseOnContext(flyer, MAIN_HAND,
                    new BlockHitResult(Vec3.atBottomCenterOf(end), Direction.UP, end.below(), false)));
            check(flyer.getMainHandItem().isEmpty(), "survey inlet");
            flyer.setItemInHand(MAIN_HAND, sail);
            flyer.setPos(Vec3.atBottomCenterOf(start));
            flyer.invoke(false);
            check(flyer.blockPosition().equals(start) && !sail.isDamaged(), "sail realm");
            flyer.getData(MxtAttachments.CULTIVATION).setRealmStage(ranks.getOrThrow(
                    ResourceKey.create(MxtResourceKeys.REALM_STAGE, Identifier.parse("cofire:dongxu"))));
            world.setBlockAndUpdate(start.east(2).above(), Blocks.STONE.defaultBlockState());
            flyer.invoke(false);
            check(flyer.blockPosition().equals(start) && !sail.isDamaged(), "blocked sail");
            ItemStack frost = new ItemStack(CofireItems.FIND_RIFT_FROST.get(), 2);
            flyer.setItemInHand(MAIN_HAND, frost);
            flyer.invoke(false);
            check(frost.getCount() == 1 && flyer.feedbackKey.endsWith(".room"), "landing clear despite obstruction " + flyer.feedbackKey);
            world.setBlockAndUpdate(end.above(), Blocks.STONE.defaultBlockState());
            flyer.invoke(false);
            check(frost.isEmpty() && flyer.feedbackKey.endsWith(".blocked"), "blocked landing");
            world.setBlockAndUpdate(end.above(), Blocks.AIR.defaultBlockState());
            flyer.setItemInHand(MAIN_HAND, sail);
            world.setBlockAndUpdate(start.east(2).above(), Blocks.AIR.defaultBlockState());
            flyer.invoke(false);
            check(flyer.blockPosition().equals(end) && sail.getDamageValue() == 1, "sail return " + flyer.feedback);
            flyer.setItemInHand(OFF_HAND, Tests.make(world, "rough_12", item("beast_otter_b")));
            flyer.invoke(true);
            check(!sail.isDamaged() && flyer.getOffhandItem().isEmpty(), "sail mend");
            flyer.setItemInHand(OFF_HAND, new ItemStack(item("rough_12"), 2));
            flyer.invoke(true);
            check(flyer.getOffhandItem().getCount() == 2, "intact sail must not consume thread");
            sail.setDamageValue(7);
            flyer.invoke(true);
            check(sail.getDamageValue() == 1 && flyer.getOffhandItem().getCount() == 1, "six durability per thread");
            flyer.invoke(true);
            BlockPos limit = end.west(32);
            HashMap<BlockPos, BlockState> saved = new HashMap<>();
            try {
                for (int i = -1; i <= 32; i++)
                    for (int y = 0; y < 2; y++) {
                        BlockPos pos = limit.east(i).above(y);
                        saved.put(pos, world.getBlockState(pos));
                        world.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                    }
                for (BlockPos pos : List.of(limit.west(2), limit.north(), limit.south(), limit.west().north(), limit.west().south())) {
                    saved.putIfAbsent(pos, world.getBlockState(pos));
                    world.setBlock(pos, Blocks.STONE.defaultBlockState(), 2);
                }
                check(WindBag.inlet(world, limit.west()) == Direction.EAST, "33 clear upwind");
                flyer.setPos(Vec3.atBottomCenterOf(limit.west(1)));
                flyer.invoke(false);
                check(!sail.isDamaged() && flyer.blockPosition().equals(limit.west(1)), "sail 33");
                flyer.setPos(Vec3.atBottomCenterOf(limit));
                flyer.invoke(false);
                check(sail.getDamageValue() == 1 && flyer.blockPosition().equals(end), "sail 32 " + flyer.feedback);
            } finally {
                saved.forEach((pos, state) -> world.setBlock(pos, state, 2));
            }
            helper.succeed();
        });
    }
}
