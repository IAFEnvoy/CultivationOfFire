package com.iafenvoy.cofiretest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.iafenvoy.cofire.alchemy.AlchemyMedicines;
import com.iafenvoy.cofire.alchemy.BrineGathering;
import com.iafenvoy.cofire.block.BerryStill;
import com.iafenvoy.cofire.block.LotusFurnace;
import com.iafenvoy.cofire.crafting.*;
import com.iafenvoy.cofire.cultivation.DailyAura;
import com.iafenvoy.cofire.forge.Forge;
import com.iafenvoy.cofire.forge.ForgeBench;
import com.iafenvoy.cofire.forge.ForgeTime;
import com.iafenvoy.cofire.forge.ProofStand;
import com.iafenvoy.cofire.registry.CofireBlockEntities;
import com.iafenvoy.cofire.registry.CofireBlocks;
import com.iafenvoy.cofire.registry.CofireDataComponents;
import com.iafenvoy.cofire.registry.CofireResourceKeys;
import com.iafenvoy.cofire.registry.tag.CofireItemTags;
import com.iafenvoy.cofire.talisman.RainLamp;
import com.iafenvoy.cofire.world.Flame;
import com.iafenvoy.cofire.world.FlameGift;
import com.iafenvoy.cofire.world.FlameStudy;
import com.iafenvoy.mxt.data.cultivation.RealmStage;
import com.iafenvoy.mxt.data.cultivation.Technique;
import com.iafenvoy.mxt.registry.MxtAttachments;
import com.iafenvoy.mxt.registry.MxtDataComponents;
import com.iafenvoy.mxt.registry.MxtItems;
import com.iafenvoy.mxt.registry.MxtResourceKeys;
import com.iafenvoy.mxt.runtime.alchemy.SpiritHerbGrowthService;
import com.iafenvoy.mxt.runtime.cultivation.TechniqueService;
import com.iafenvoy.mxt.runtime.formation.FormationWorldAttachment;
import com.iafenvoy.mxt.runtime.item.PillService;
import com.iafenvoy.saturn.attachment.ResourceHolderAttachment;
import com.iafenvoy.saturn.data.resource.Resource;
import com.iafenvoy.saturn.registry.SaturnAttachments;
import com.iafenvoy.saturn.util.formula.FormulaContext;
import com.mojang.authlib.GameProfile;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.StructureTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.clock.ServerClockManager;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.skeleton.WitherSkeleton;
import net.minecraft.world.entity.monster.zombie.Drowned;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.structures.StrongholdPieces;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.NonNull;

import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.IntConsumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static net.minecraft.world.InteractionHand.MAIN_HAND;
import static net.minecraft.world.InteractionHand.OFF_HAND;

final class AlchemyExpansionTests {

    private static void check(boolean ok, String label) {
        if (!ok) throw new IllegalStateException("apothecary " + label);
    }

    private static class Patient extends FakePlayer {
        final ArrayList<Component> messages = new ArrayList<>();

        @Override
        public void sendSystemMessage(@NonNull Component message) {
            this.messages.add(message);
        }

        boolean saw(String key) {
            return this.messages.stream().anyMatch(m -> Tests.hasTranslation(m, key));
        }

        Patient(ServerLevel level, String name) {
            this(level, new GameProfile(UUID.randomUUID(), name));
        }

        Patient(ServerLevel level, GameProfile profile) {
            super(level, profile);
            this.setOnGround(true);
        }

        void consume(ItemStack stack) {
            this.setItemInHand(MAIN_HAND, stack.copy());
            this.getMainHandItem().getItem().use(this.level(), this, MAIN_HAND);
            check(this.isUsingItem(), "dose did not start " + stack);
            for (int i = 0; i < 40 && this.isUsingItem(); i++) this.updateUsingItem(this.getUseItem());
            check(!this.isUsingItem() && this.getMainHandItem().isEmpty(), "dose did not finish " + stack);
        }

        void pulse() {
            NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(this));
        }
    }

    record Recipe(String key, String main, String auxiliary, String catalyst, int mana, String variant) {
        Recipe(String key, String main, String auxiliary, String catalyst, int mana) {
            this(key, main, auxiliary, catalyst, mana, "");
        }

        String route() {
            return this.variant.isEmpty() ? this.key : this.key + "_" + this.variant;
        }
    }

    static final List<Recipe> ALTERNATIVES = List.of(
            new Recipe("warm_breath", "red_joint", "salt", "minecraft:sugar", 8, "root"),
            new Recipe("clear_mind", "cool_powder", "mirror_kernel", "clear_dew", 8, "snow"),
            new Recipe("stone_skin", "minecraft:calcite", "stone_crust", "minecraft:iron_nugget", 8, "ridge"),
            new Recipe("clear_lung", "minecraft:cactus", "minecraft:honeycomb", "clear_dew", 8, "oasis"),
            new Recipe("brook_qi", "minecraft:dried_kelp", "echo_reed", "clear_dew", 12, "shore"),
            new Recipe("formula_2_rest", "minecraft:lily_pad", "tidal_sprout", "binding_gum", 14, "pond"),
            new Recipe("swamp_bile", "minecraft:brown_mushroom", "echo_reed", "cool_powder", 11, "grove"),
            new Recipe("sweat_pill", "minecraft:melon_slice", "tidal_sprout", "cool_powder", 12, "melon"),
            new Recipe("fire_shed", "minecraft:snow_block", "red_joint", "clear_dew", 11, "frost"),
            new Recipe("march_food", "minecraft:wheat", "dry_rush", "binding_gum", 11, "grain"),
            new Recipe("pollen_wash", "minecraft:poppy", "tidal_sprout", "clear_dew", 14, "meadow"),
            new Recipe("stomach", "minecraft:baked_potato", "red_joint", "minecraft:charcoal", 12, "hearth"));

    static ItemStack ingredient(String key) {
        ItemStack stack = BuiltInRegistries.ITEM.getOptional(Identifier.parse(key.contains(":") ? key : "cofire:" + key)).orElseThrow().getDefaultInstance();
        if (List.of("bell", "snow_cup", "ginger", "moss").contains(key)) stack.set(MxtDataComponents.HERB_AGE, 1);
        return stack;
    }

    private static void tap(Patient player, BlockPos pos) {
        ItemStack held = player.getMainHandItem();
        held.getItem().onItemUseFirst(held, new UseOnContext(player, MAIN_HAND,
                new BlockHitResult(pos.getCenter().add(0, .5, 0), Direction.UP, pos, false)));
    }

    private static List<ItemStack> samples(ServerLevel level, String choices) {
        List<ItemStack> result = new ArrayList<>();
        for (String key : choices.split(" ")) {
            int ages = switch (key) {
                case "bell", "mirror_bean", "snow_cup", "herb_rift", "ginger", "moss" -> 3;
                default -> 0;
            };
            for (int age = 1; age <= Math.max(1, ages); age++) {
                ItemStack sample = ingredient(key);
                if (ages > 0) sample.set(MxtDataComponents.HERB_AGE, age);
                if (key.equals("sprig")) sample.set(CofireDataComponents.EXPIRY.get(), level.getGameTime() + 200);
                result.add(sample);
            }
        }
        return result;
    }

    private static void herbPairs(ServerLevel level, BlockPos camp, BlockPos water, Holder.Reference<RealmStage> rank) {
        Patient cook = new Patient(level, "HerbPairs");
        cook.setPos(camp.south().getCenter());
        cook.getData(MxtAttachments.CULTIVATION).setRealmStage(rank);
        Holder<Resource> qi = rank.value().aura().value().resource();
        ResourceHolderAttachment resources = cook.getData(SaturnAttachments.RESOURCE_HOLDER);
        record Pair(String pill, String mains, String auxiliaries, String catalyst, String remedy) {
        }
        for (Pair recipe : List.of(
                new Pair("dew", "minecraft:dandelion minecraft:oxeye_daisy sprig bell", "minecraft:sweet_berries minecraft:glow_berries bell mirror_bean snow_cup", null, "minecraft:sweet_berries"),
                new Pair("clear", "minecraft:snowball snow_cup", "minecraft:kelp snow_cup bell", "minecraft:sugar", "minecraft:dried_kelp"),
                new Pair("vision", "minecraft:carrot mirror_bean", "minecraft:brown_mushroom mirror_bean herb_rift snow_cup", "minecraft:glowstone_dust", "minecraft:carrot"),
                new Pair("stomach", "ginger", "salt clear_dew", "minecraft:charcoal", null),
                new Pair("travel", "moss", "salt clear_dew", "minecraft:charcoal", null),
                new Pair("swamp_bile", "dry_rush", "echo_reed snow_cup", "cool_powder", null),
                new Pair("pollen_wash", "mirror_kernel", "tidal_sprout minecraft:spruce_leaves", "clear_dew", null),
                new Pair("fire_shed", "echo_reed", "red_joint stone_crust", "clear_dew", null),
                new Pair("spring", "minecraft:cornflower", "minecraft:apple minecraft:melon_slice", "minecraft:sugar", null))) {
            List<ItemStack> auxiliaries = samples(level, recipe.auxiliaries());
            for (ItemStack main : samples(level, recipe.mains()))
                for (ItemStack aux : auxiliaries) {
                    int age = aux.getOrDefault(MxtDataComponents.HERB_AGE, 0);
                    int mainAge = main.getOrDefault(MxtDataComponents.HERB_AGE, 0);
                    String key = recipe.pill() + " " + main + "@" + mainAge + " " + aux + "@" + age;
                    boolean cold = recipe.pill().equals("clear");
                    boolean clash = switch (recipe.pill()) {
                        case "dew" -> aux.is(Tests.item("mirror_bean")) || age >= 2 && aux.is(Tests.item("snow_cup"));
                        case "clear" -> age >= 2 && aux.is(Tests.item("bell"));
                        case "vision" -> age >= 2 && aux.is(Tests.item("snow_cup"));
                        default -> false;
                    };
                    resources.set(qi, 20);
                    ItemStack pot = ingredient("double_pot");
                    cook.setItemInHand(MAIN_HAND, pot);
                    cook.setItemInHand(OFF_HAND, main.copy());
                    tap(cook, camp);
                    check(cook.getOffhandItem().isEmpty(), "main " + key);
                    if (Workshop.inspect(pot).brewing() == 1) tap(cook, cold ? water : camp);
                    cook.setItemInHand(OFF_HAND, aux.copy());
                    tap(cook, camp);
                    check(cook.getOffhandItem().isEmpty() && (Workshop.inspect(pot).brewing() == 7) == clash, "balance " + key);
                    if (clash) {
                        cook.setItemInHand(OFF_HAND, ingredient(recipe.remedy()));
                        tap(cook, water);
                        check(cook.getOffhandItem().isEmpty(), "remedy " + key);
                    }
                    if (recipe.catalyst() != null) {
                        cook.setItemInHand(OFF_HAND, ingredient(recipe.catalyst()));
                        tap(cook, camp);
                        check(cook.getOffhandItem().isEmpty(), "catalyst " + key);
                    }
                    tap(cook, camp);
                    tap(cook, water);
                    ItemStack out = cook.getOffhandItem();
                    String pill = recipe.pill().equals("spring") ? "dew" : recipe.pill();
                    check(out.has(MxtDataComponents.PILL) && out.get(MxtDataComponents.PILL).pill().orElseThrow().is(Identifier.parse("cofire:" + pill)), "result " + key);
                    if (recipe.remedy() != null) {
                        boolean strong = mainAge == 3 || main.is(Tests.item("sprig"));
                        int grade = strong ? 2 : 1;
                        if (clash) grade--;
                        else if (age == 3) grade = 2;
                        if (grade > 0 && !pill.equals("vision")) grade++;
                        String quality = List.of("low", "middle", "high", "perfect").get(grade);
                        check(out.get(MxtDataComponents.QUALITY).is(Identifier.parse("cofire:" + quality)), "expected " + quality + " " + key);
                    }
                }
        }
    }

    private static void breakFurnaces(ServerLevel level, BlockPos origin) {
        Patient actor = new Patient(level, "Demolition");
        Holder.Reference<RealmStage> rank = level.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE)
                .getOrThrow(ResourceKey.create(MxtResourceKeys.REALM_STAGE, Identifier.parse("cofire:zhuji")));
        actor.getData(MxtAttachments.CULTIVATION).setRealmStage(rank);
        int height = 195;
        for (boolean blast : new boolean[]{false, true}) {
            for (String name : List.of("lotus_furnace", "great_furnace", "berry_still", "great_still")) {
                boolean still = name.endsWith("still");
                actor.getData(SaturnAttachments.RESOURCE_HOLDER).set(rank.value().aura().value().resource(), 20);
                BlockPos fire = origin.atY(height);
                height += 12;
                BlockPos base = fire.above();
                BlockPos bath = fire.east();
                actor.setPos(fire.east(3).above().getBottomCenter());
                level.setBlockAndUpdate(fire, Blocks.CAMPFIRE.defaultBlockState());
                if (still) level.setBlockAndUpdate(bath, Blocks.WATER_CAULDRON.defaultBlockState());
                ItemStack furnace = ingredient(name);
                Item type = furnace.getItem();
                actor.setItemInHand(MAIN_HAND, furnace);
                click(actor, fire);
                check(actor.getMainHandItem().isEmpty(), "install " + name);
                ItemStack input = still ? Items.WHEAT.getDefaultInstance() : ingredient("ginger");
                actor.setItemInHand(MAIN_HAND, input.copyWithCount(name.startsWith("great") ? 2 : 1));
                click(actor, base);
                check(actor.getMainHandItem().isEmpty(), "charge " + name + " " + actor.messages);
                BlockPos target = still ? base.east() : name.equals("lotus_furnace") ? base : base.east().above();
                if (blast) {
                    LootParams.Builder params = new LootParams.Builder(level)
                            .withParameter(LootContextParams.ORIGIN, target.getCenter())
                            .withParameter(LootContextParams.TOOL, ItemStack.EMPTY)
                            .withParameter(LootContextParams.EXPLOSION_RADIUS, Float.MAX_VALUE);
                    check(level.getBlockState(target).getDrops(params).isEmpty(), "explosion decay ignored " + name);
                }
                if (blast)
                    level.explode(null, null, null, target.getCenter(), 4f, false, Level.ExplosionInteraction.TNT);
                else check(level.destroyBlock(target, true), "mine " + name);
                for (BlockPos part : BlockPos.betweenClosed(base.offset(-1, 0, -1), base.offset(1, 2, 1))) {
                    check(level.isEmptyBlock(part) && level.getBlockEntity(part) == null, "remnant " + name + " " + part);
                }
                List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class,
                        new AABB(base).inflate(5));
                int amount = 0;
                for (ItemEntity drop : drops) {
                    ItemStack stack = drop.getItem();
                    check(!stack.is(input.getItem()), "returned charge " + name);
                    if (stack.is(type)) amount += stack.getCount();
                    drop.discard();
                }
                check(amount == 1, "drops " + name + " blast=" + blast + " count=" + amount);
                level.removeBlock(fire, false);
                if (still) level.removeBlock(bath, false);
            }
        }
    }

    private static void unloadCommissions(GameTestHelper helper, BlockPos origin) {
        ServerLevel level = helper.getLevel();
        BlockPos at = new BlockPos((origin.getX() & ~15) + 16 * 40 + 8, 160, (origin.getZ() & ~15) + 8);
        BlockPos rack = at.above(35);
        BlockPos bench = at.above(20);
        BlockPos fire = at.below(10);
        check(!level.hasChunkAt(at), "commission site already loaded");
        restartRacks(level, rack, false);
        forgeTransfer(level, bench, false);
        commissionedFurnaces(level, fire, false);
        BlockEntity previous = level.getBlockEntity(rack);
        check(previous != null, "missing rack before unload");
        BladeChecks.unload(helper, at);
        helper.runAfterDelay(410, () -> {
            check(!level.hasChunkAt(at) && previous.isRemoved(), "commission chunk did not unload");
            level.getChunk(at);
            check(level.getBlockEntity(rack) != previous, "rack was not reloaded");
            restartRacks(level, rack, true);
            forgeTransfer(level, bench, true);
            commissionedFurnaces(level, fire, true);
            System.out.println("COFIRE_COMMISSION_RELOAD racks=6 forge=4 furnaces=4");
        });
    }

    private static void partialUnload(GameTestHelper helper, BlockPos origin) {
        ServerLevel level = helper.getLevel();
        BlockPos fire = new BlockPos(origin.getX() + 16 * 12, 160, (origin.getZ() & ~15) + 8);
        installPair(level, fire);
        BlockPos small = fire.above(30), large = fire.above(60);
        storedWork(level, fire.above(90).west(4), false);
        activeFurnaces(level, small, 1, false);
        activeFurnaces(level, large, 2, false);
        for (BlockPos at : List.of(small, large))
            level.setBlockAndUpdate(at.south(6), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        helper.runAfterDelay(400, () -> {
            tearDownPair(level, fire);
            resumeHotWork(level, fire.above(90).west(4));
            // Only the western chunk is back. Neither hot port may pull in its condenser.
            Patient guest = new Patient(level, "EdgeGuest");
            for (BlockPos at : List.of(small, large)) {
                BlockPos hot = at.above().south(6);
                guest.setPos(hot.north(2).getCenter());
                guest.setItemInHand(MAIN_HAND, ingredient("rough_7"));
                check(!level.hasChunkAt(hot.east()), "cold chunk before click");
                guest.messages.clear();
                click(guest, hot);
                check(!level.hasChunkAt(hot.east()), "cold chunk loaded by click");
                check(guest.saw("cofire.still.incomplete"), "partial still feedback " + guest.messages);
                check(guest.getMainHandItem().getCount() == 1, "partial still consumed wick");
            }
            inspectPair(level, fire);
        });
        BlockPos observer = fire.above(2).north(2);
        BlockPos lamp = observer.north(3);
        int x = fire.getX() >> 4, z = fire.getZ() >> 4;
        helper.runAfterDelay(402, () -> {
            verifyPair(level, fire);
            Patient tender = new Patient(level, "Tender");
            for (BlockPos at : List.of(small, large)) {
                BlockPos hot = at.above().south(6);
                tender.setPos(hot.north(2).getCenter());
                tender.setItemInHand(MAIN_HAND, ingredient("rough_7"));
                click(tender, hot);
                check(tender.getMainHandItem().isEmpty() && level.getBlockState(hot.below()).getValue(CampfireBlock.LIT),
                        "relight after both chunks return");
            }
            // Tick the circuit only after verifying teardown did not load the other side.
            // A block-ticking chunk needs its full 3x3 neighborhood. Finish terrain generation
            // after the unload assertions so a fast GameTest clock cannot outrun the worker.
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) level.getChunk(x + dx, z + dz);
            level.setChunkForced(x, z, true);
        });
        boolean[] signal = new boolean[2];
        helper.onEachTick(() -> {
            if (helper.getTick() < 401 || helper.getTick() >= 1400 || signal[1]) return;
            if (level.getBlockState(observer).getValue(ObserverBlock.POWERED))
                signal[0] = true;
            if (level.getBlockState(lamp).getValue(RedstoneLampBlock.LIT))
                signal[1] = true;
        });
        helper.runAfterDelay(1400, () -> {
            storedWork(level, fire.above(90).west(4), true);
            activeFurnaces(level, small, 1, true);
            activeFurnaces(level, large, 2, true);
            level.setChunkForced(x, z, false);
            check(signal[0] && signal[1], "edge pulse and relay " + Arrays.toString(signal) + " ticking=" + level.shouldTickBlocksAt(observer) + " pending=" + level.getBlockTicks().hasScheduledTick(observer, Blocks.OBSERVER) + " state=" + level.getBlockState(observer));
            check(!level.getBlockState(lamp).getValue(RedstoneLampBlock.LIT), "stuck edge lamp");
            for (int n = 0; n <= 3; n++) {
                level.removeBlock(observer.north(n), false);
                if (n == 1 || n == 2) level.removeBlock(observer.north(n).below(), false);
            }
        });
    }

    private static void startHotWork(Patient smith, BlockPos press) {
        ServerLevel level = smith.level();
        for (BlockPos at : List.of(press, press.above(3))) {
            level.setBlockAndUpdate(at, CofireBlocks.FORGE_BENCH.get().defaultBlockState());
            smith.setPos(at.south().getCenter());
            ItemStack billet = ingredient("billet");
            billet.set(CofireDataComponents.STATE.get(), new Forge(620, 6, 6, 0, 0, 12, 0, 0, true, false));
            smith.setItemInHand(MAIN_HAND, billet);
            click(smith, at);
            ForgeBench.Job job = (ForgeBench.Job) level.getBlockEntity(at);
            if (at.equals(press)) {
                smith.setItemInHand(MAIN_HAND, Items.STICK.getDefaultInstance());
                smith.gameMode.useItemOn(smith, level, smith.getMainHandItem(), MAIN_HAND,
                        new BlockHitResult(at.getCenter().add(0, 0, .5), Direction.SOUTH, at, false));
                smith.setItemInHand(MAIN_HAND, ingredient("spare_cast"));
                click(smith, at);
                check(smith.getMainHandItem().isEmpty(), "apply insulation");
                smith.setItemInHand(OFF_HAND, Items.IRON_INGOT.getDefaultInstance());
                job.work(smith, new BlockHitResult(at.getCenter().add(-.33, .5, 0), Direction.UP, at, false));
                for (int i = 0; i < 13; i++) Tests.tickForge(level, at, job);
                check(job.pressTicks() == 27, "interrupt heavy press");
                smith.setItemInHand(OFF_HAND, ItemStack.EMPTY);
            } else {
                level.setBlockAndUpdate(at.east().below(), Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(at.east(), Blocks.SAND.defaultBlockState());
                job.work(smith, new BlockHitResult(at.getCenter().add(.33, .5, -.33), Direction.UP, at, false));
                check(job.saveWithFullMetadata(level.registryAccess()).getBooleanOr("sand_bed", false), "start sand cooling");
            }
        }
    }

    private static ItemStack breakBench(ServerLevel level, BlockPos pos) {
        UUID batch = ((ForgeBench.Job) level.getBlockEntity(pos)).inspect().batch().orElseThrow();
        check(level.destroyBlock(pos, true), "destroy busy bench");
        List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(.5),
                e -> e.getItem().is(Tests.item("billet")));
        check(drops.size() == 1 && drops.getFirst().getItem().getCount() == 1, "single billet drop");
        ItemStack work = drops.getFirst().getItem().copy();
        drops.getFirst().discard();
        check(Workshop.inspect(work).batch().orElseThrow().equals(batch), "batch changed on break");
        return work;
    }

    private static void blueprint(ServerLevel level, BlockPos at) {
        Patient smith = new Patient(level, "PlanReader");
        smith.setPos(at.south().getCenter());
        level.setBlockAndUpdate(at, CofireBlocks.FORGE_BENCH.get().defaultBlockState());
        ItemStack plan = Tests.make(level, "text_blueprint", Items.PAPER, Items.CHARCOAL, Items.IRON_NUGGET);
        Item iron = Tests.item("ringing_iron");
        ItemStack maul = Tests.make(level, "arms_join_maul", iron, iron, Items.IRON_INGOT, Items.STICK, Items.STRING);
        smith.setItemInHand(MAIN_HAND, plan);
        click(smith, at);
        check(smith.saw("cofire.plan.prep") && smith.saw("cofire.plan.blades") && smith.saw("cofire.plan.pots"), "iron plan");
        smith.setItemInHand(OFF_HAND, Tests.make(level, "billet", Items.CLAY_BALL, Items.CLAY_BALL));
        click(smith, at);
        check(smith.saw("cofire.plan.practice"), "practice plan");
        smith.setItemInHand(OFF_HAND, ingredient("split_tongs"));
        ItemStack billet = ingredient("billet");
        billet.set(CofireDataComponents.STATE.get(), new Forge(620, 6, 6, 0, 0, 12, 0, 0, true, false));
        smith.setItemInHand(MAIN_HAND, billet);
        click(smith, at);
        ForgeBench.Job job = (ForgeBench.Job) level.getBlockEntity(at);
        Workshop.Snapshot before = job.inspect();
        smith.setItemInHand(MAIN_HAND, plan);
        smith.messages.clear();
        click(smith, at);
        check(smith.saw("cofire.plan.current") && smith.saw("cofire.plan.time") && !smith.saw("cofire.plan.pots")
                && before.equals(job.inspect()) && plan.getCount() == 1, "read welded billet");
        Patient other = new Patient(level, "GuestReader");
        other.setPos(smith.position());
        other.setItemInHand(MAIN_HAND, plan.copy());
        click(other, at);
        check(other.saw("cofire.bench.other") && !other.saw("cofire.plan.current"), "private plan");
        smith.setItemInHand(MAIN_HAND, maul);
        click(smith, at);
        check(job.pressTicks() == 0 && smith.saw("cofire.plan.maul"), "maul center");
        smith.gameMode.useItemOn(smith, level, maul, MAIN_HAND,
                new BlockHitResult(at.getCenter().add(-.33, .5, 0), Direction.UP, at, false));
        check(job.pressTicks() == 40, "maul weight");
        for (int t = 0; t < 40; t++) Tests.tickForge(level, at, job);
        smith.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
        smith.gameMode.useItemOn(smith, level, ItemStack.EMPTY, MAIN_HAND,
                new BlockHitResult(at.getCenter().add(0, 0, .5), Direction.SOUTH, at, false));
        check(Workshop.inspect(smith.getMainHandItem()).forge().orElseThrow().tip() == 4
                && smith.getOffhandItem().is(Tests.item("split_tongs")) && maul.getCount() == 1, "tongs after maul");
    }

    private static void gripLimits(ServerLevel level, BlockPos at) {
        Patient smith = new Patient(level, "GripTest");
        smith.setPos(at.south().getCenter());
        level.setBlockAndUpdate(at.west(), Blocks.FURNACE.defaultBlockState());
        level.setBlockAndUpdate(at, CofireBlocks.FORGE_BENCH.get().defaultBlockState());
        ForgeBench.Job job = (ForgeBench.Job) level.getBlockEntity(at);
        BlockHitResult side = new BlockHitResult(at.getCenter().add(0, 0, .5), Direction.SOUTH, at, false);
        for (int peak : List.of(620, 621, 780, 781, 800)) {
            ItemStack work = ingredient("billet");
            work.set(CofireDataComponents.STATE.get(), new Forge(620, 6, 6, new Forge.Strain(0, 0, 0, false), 0, 12, 0, 0, true, false,
                    620, peak, 0, 0, 0, 0));
            smith.setItemInHand(MAIN_HAND, work);
            smith.setItemInHand(OFF_HAND, ItemStack.EMPTY);
            click(smith, at);
            boolean wrap = peak <= 621;
            ItemStack tool = wrap ? ingredient("cool_wrap") : Items.SHEARS.getDefaultInstance();
            if (!wrap) {
                smith.setItemInHand(MAIN_HAND, tool);
                click(smith, at);
                check(job.inspect().forge().orElseThrow().strain().flipped() == (peak == 780), "shear turn " + peak);
                smith.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
            }
            smith.messages.clear();
            smith.setItemInHand(OFF_HAND, tool);
            job.work(smith, side);
            if (peak == (wrap ? 620 : 780)) {
                check(smith.getMainHandItem().is(Tests.item("billet")) && tool.isEmpty() == wrap, "grip threshold " + peak);
                continue;
            }
            check(smith.saw("cofire.tongs.limit") && smith.getMainHandItem().isEmpty() && tool.getCount() == 1, "hot grip " + peak);
            smith.setItemInHand(MAIN_HAND, ingredient("split_tongs"));
            smith.setItemInHand(OFF_HAND, Items.STICK.getDefaultInstance());
            click(smith, at);
            check(job.inspect().forge().orElseThrow().strain().flipped(), "tongs flip " + peak);
            smith.setItemInHand(OFF_HAND, ItemStack.EMPTY);
            click(smith, at);
            check(Workshop.inspect(smith.getOffhandItem()).forge().orElseThrow().peak() == peak, "tongs lift " + peak);
        }
    }

    private static void interruptedBench(GameTestHelper helper, BlockPos press) {
        ServerLevel level = helper.getLevel();
        Patient smith = new Patient(level, "MovingSmith");
        startHotWork(smith, press);
        BlockPos sand = press.above(3);
        CompoundTag saved = level.getBlockEntity(sand).saveWithFullMetadata(level.registryAccess());
        ItemStack work = breakBench(level, press);
        level.setBlockAndUpdate(press, CofireBlocks.FORGE_BENCH.get().defaultBlockState());
        smith.setPos(press.south().getCenter());
        smith.setItemInHand(MAIN_HAND, work);
        click(smith, press);
        helper.runAfterDelay(22, () -> {
            ForgeBench.Job job = (ForgeBench.Job) level.getBlockEntity(sand);
            check(job.inspect().forge().orElseThrow().peak() == 540, "first sand cooling step");
            level.removeBlock(sand.east(), false);
        });
        helper.runAfterDelay(45, () -> {
            ForgeBench.Job reloaded = (ForgeBench.Job) level.getBlockEntity(press);
            Forge state = reloaded.inspect().forge().orElseThrow();
            check(reloaded.pressTicks() == 0 && state.tip() == 6 && state.stress() == 0 && state.peak() == 620,
                    "removed press delivered a delayed strike");
            ItemStack moved = breakBench(level, sand);
            check(moved.get(CofireDataComponents.STATE.get()).peak() == 500, "sand removal must switch to air");
            // Restore the original pre-tick snapshot and break before its first scheduled cooling update.
            level.setBlockAndUpdate(sand.east(), Blocks.SAND.defaultBlockState());
            level.setBlockAndUpdate(sand, CofireBlocks.FORGE_BENCH.get().defaultBlockState());
            level.removeBlockEntity(sand);
            level.setBlockEntity(Objects.requireNonNull(BlockEntity.loadStatic(sand, level.getBlockState(sand), saved, level.registryAccess())));
            ItemStack caughtUp = breakBench(level, sand);
            check(caughtUp.get(CofireDataComponents.STATE.get()).peak() == 460, "lost elapsed sand cooling on break");
            level.setBlockAndUpdate(sand, CofireBlocks.FORGE_BENCH.get().defaultBlockState());
            smith.setPos(sand.south().getCenter());
            smith.setItemInHand(MAIN_HAND, caughtUp);
            click(smith, sand);
        });
        helper.runAfterDelay(65, () -> {
            ForgeBench.Job job = (ForgeBench.Job) level.getBlockEntity(sand);
            check(job.inspect().forge().orElseThrow().peak() == 420, "remount must retain deadline without sand bonus");
        });
    }

    static void resumeHotWork(ServerLevel level, BlockPos desk) {
        BlockPos press = desk.above(4);
        level.getChunk(press);
        ForgeBench.Job job = (ForgeBench.Job) level.getBlockEntity(press);
        check(job.pressTicks() == 27, "saved press time " + job.pressTicks());
        for (int i = 1; i <= 107; i++) {
            Tests.tickForge(level, press, job);
            Forge state = job.inspect().forge().orElseThrow();
            check(state.tip() == (i < 27 ? 6 : 4) && state.strain().west() == (i < 27 ? 0 : 2)
                    && state.cracks() == 0 && state.peak() == (i < 107 ? 620 : 600), "restored press tick " + i + " " + state);
        }
    }

    private static void assignStation(Patient owner, BlockPos pos, String type, String name) {
        ItemStack paper = new ItemStack(Items.PAPER);
        if (name != null) paper.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        owner.messages.clear();
        owner.setItemInHand(MAIN_HAND, paper);
        click(owner, pos);
        check(owner.saw("cofire." + type + (name == null ? ".revoked" : ".granted")) && paper.getCount() == 1, "assignment " + type);
        owner.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
    }

    private static Patient newRunner(ServerLevel level) {
        return new Patient(level, new GameProfile(new UUID(219, 1), "NewRunner"));
    }

    private static void fillSpareSlots(Patient recipient) {
        for (int i = 1; i < 36; i++) recipient.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
    }

    private static void saveStaleGrant(ServerLevel level, Patient owner, BlockPos pos, String type, boolean redirect) {
        Runnable restore = snapshotStation(level, pos);
        Patient other = newRunner(level);
        level.addNewPlayer(other);
        try {
            assignStation(owner, pos, type, redirect ? "NewRunner" : null);
            restore.run();
        } finally {
            level.removePlayerImmediately(other, Entity.RemovalReason.DISCARDED);
        }
    }

    static void restartRacks(ServerLevel level, BlockPos origin, boolean resume) {
        Patient writer = new Patient(level, new GameProfile(new UUID(218, 1), "RackWriter"));
        Patient runner = new Patient(level, new GameProfile(new UUID(218, 2), "RackRunner"));
        level.addNewPlayer(writer);
        level.addNewPlayer(runner);
        try {
            for (int i = 0; i < 6; i++) {
                BlockPos at = origin.above(3 * i);
                writer.setPos(at.north().getCenter());
                runner.setPos(at.south().getCenter());
                UUID id = new UUID(218, 10 + i);
                if (!resume) {
                    Item shelf = Tests.item(i < 3 ? "drying_rack" : "wide_drying_rack");
                    level.setBlockAndUpdate(at, Block.byItem(shelf).defaultBlockState());
                    DryingRack.Rack rack = (DryingRack.Rack) level.getBlockEntity(at);
                    rack.hang(writer, at.east(), UUID.randomUUID(), new ItemStack(Items.PAPER), 0);
                    rack.hang(writer, at.east(), id, new ItemStack(Items.MAP), 0);
                    click(writer, at);
                    assignStation(writer, at, "rack", "RackRunner");
                    if (i % 3 != 0) saveStaleGrant(level, writer, at, "rack", i % 3 == 2);
                    continue;
                }
                if (i % 3 != 0) {
                    click(runner, at);
                    check(runner.getMainHandItem().isEmpty() && !Workshop.settled(level, id), "rack stale " + i);
                    if (i % 3 == 1) assignStation(writer, at, "rack", "RackRunner");
                }
                Patient recipient = i % 3 == 2 ? newRunner(level) : runner;
                recipient.setPos(at.south().getCenter());
                fillSpareSlots(recipient);
                click(recipient, at);
                check(recipient.getMainHandItem().is(Items.MAP) && Workshop.settled(level, id)
                        && CraftJournal.of(writer).recent().contains(id) && CraftJournal.of(recipient).recent().isEmpty(), "rack credit " + i);
                recipient.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
                click(recipient, at);
                check(recipient.getMainHandItem().isEmpty(), "duplicate rack " + i);
            }
            System.out.println("RACK_COMMISSIONS " + (resume ? "RESTORED" : "PENDING") + " sizes=2 normal=2 revoked=2 redirected=2");
        } finally {
            level.removePlayerImmediately(writer, Entity.RemovalReason.DISCARDED);
            level.removePlayerImmediately(runner, Entity.RemovalReason.DISCARDED);
        }
    }

    static void restartWine(ServerLevel level, BlockPos fire, int size, boolean resume) {
        BlockPos still = fire.above().south(6);
        Patient brewer = new Patient(level, new GameProfile(UUID.fromString("81ade697-e4e2-402d-89ba-61330e391931"), "StillKeeper"));
        brewer.setPos(still.north(2).getCenter());
        if (!resume) {
            saveStaleGrant(level, brewer, still, "still", size == 2);
            return;
        }
        Patient courier = wineCourier(level, still);
        courier.setItemInHand(MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE, size));
        click(courier, still.east());
        check(courier.saw("cofire.bench.other") && courier.getMainHandItem().getCount() == size, "stale wine " + size);
        if (size == 1) commissionWine(level, brewer, still);
    }

    static void forgeTransfer(ServerLevel level, BlockPos bench, boolean resume) {
        forgeTransfer(level, bench, resume, false);
        forgeTransfer(level, bench.above(5), resume, true);
    }

    private static void forgeTransfer(ServerLevel level, BlockPos bench, boolean resume, boolean redirect) {
        BlockPos stand = bench.east();
        Patient smith = new Patient(level, new GameProfile(UUID.fromString("ff79b60b-4833-4f0a-bce4-481dc8aa6ba9"), "ForgeOwner"));
        Patient courier = new Patient(level, new GameProfile(UUID.fromString("b60e255b-3936-46de-a4fc-fae91a0fd23f"), "ForgeRunner"));
        smith.setPos(bench.south().getCenter());
        courier.setPos(smith.position());
        level.addNewPlayer(courier);
        try {
            if (!resume) {
                level.setBlockAndUpdate(bench, CofireBlocks.FORGE_BENCH.get().defaultBlockState());
                level.setBlockAndUpdate(stand, CofireBlocks.PROOF_STAND.get().defaultBlockState());
                for (BlockPos at : List.of(bench, stand)) {
                    ItemStack billet = ingredient("billet");
                    billet.set(CofireDataComponents.STATE.get(), new Forge(20, 5, 7, 0, 0, 10, 0, 0, true, false));
                    billet.set(CofireDataComponents.PREP_TICKS.get(), 660);
                    billet.set(CofireDataComponents.SHAPING_TICKS.get(), 1100);
                    Workshop.begin(billet);
                    smith.setItemInHand(MAIN_HAND, billet);
                    click(smith, at);
                    check(smith.getMainHandItem().isEmpty(), "mount transfer " + at);
                    if (at.equals(stand)) {
                        strike(smith, stand, -.35);
                        strike(smith, stand, .35);
                        BlockState state = level.getBlockState(stand);
                        ProofStand.Trial trial = (ProofStand.Trial) level.getBlockEntity(stand);
                        check(trial.sides() == 3, "transfer trial weights");
                        BlockEntityTicker<ProofStand.Trial> ticker = state.getTicker(level, CofireBlockEntities.TRIAL.get());
                        for (int i = 0; i < trial.duration(); i++) ticker.tick(level, stand, state, trial);
                    }
                    ItemStack paper = new ItemStack(Items.PAPER);
                    paper.set(DataComponents.CUSTOM_NAME, Component.literal("ForgeRunner"));
                    smith.setItemInHand(MAIN_HAND, paper);
                    click(smith, at);
                    saveStaleGrant(level, smith, at, at.equals(stand) ? "proof" : "bench", redirect);
                }
                System.out.println("FORGE_PENDING cold billet and finished trial");
                return;
            }
            ProofStand.Trial trial = (ProofStand.Trial) level.getBlockEntity(stand);
            UUID order = trial.inspect().batch().orElseThrow();
            ForgeBench.Job job = (ForgeBench.Job) level.getBlockEntity(bench);
            UUID old = job.inspect().batch().orElseThrow();
            BlockHitResult side = new BlockHitResult(bench.getCenter().add(0, 0, .5), Direction.SOUTH, bench, false);
            Patient stranger = new Patient(level, "ForgeGuest");
            stranger.setPos(smith.position());
            stranger.gameMode.useItemOn(stranger, level, ItemStack.EMPTY, MAIN_HAND, side);
            click(stranger, stand);
            click(courier, stand);
            check(stranger.getMainHandItem().isEmpty() && courier.getMainHandItem().isEmpty()
                    && !Workshop.settled(level, order), "guest or absent smith");
            courier.gameMode.useItemOn(courier, level, ItemStack.EMPTY, MAIN_HAND, side);
            check(courier.getMainHandItem().isEmpty() && !Workshop.settled(level, old), "stale billet");
            if (!redirect) assignStation(smith, bench, "bench", "ForgeRunner");
            Patient recipient = redirect ? newRunner(level) : courier;
            recipient.setPos(smith.position());
            fillSpareSlots(recipient);
            recipient.gameMode.useItemOn(recipient, level, ItemStack.EMPTY, MAIN_HAND, side);
            ItemStack work = recipient.getMainHandItem();
            check(work.is(Tests.item("billet")) && Workshop.settled(level, old) && !Workshop.settled(level, work)
                    && Workshop.inspect(work).forge().orElseThrow().tip() == 5
                    && work.getOrDefault(CofireDataComponents.SHAPING_TICKS.get(), 0) == 1100, "restored billet transfer");
            recipient.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
            Holder<Resource> qi = level.registryAccess().lookupOrThrow(MxtResourceKeys.AURA)
                    .getOrThrow(ResourceKey.create(MxtResourceKeys.AURA, Identifier.parse("cofire:hearth"))).value().resource();
            ResourceHolderAttachment payer = smith.getData(SaturnAttachments.RESOURCE_HOLDER);
            ResourceHolderAttachment runner = recipient.getData(SaturnAttachments.RESOURCE_HOLDER);
            payer.set(qi, 20);
            runner.set(qi, 7);
            level.addNewPlayer(smith);
            try {
                click(courier, stand);
                check(courier.getMainHandItem().isEmpty() && payer.get(qi) == 20 && !Workshop.settled(level, order), "stale proof");
                if (!redirect) assignStation(smith, stand, "proof", "ForgeRunner");
                click(recipient, stand);
                check(recipient.getMainHandItem().is(Tests.item("smoke_sword")) && Workshop.settled(level, order)
                                && CraftJournal.of(smith).recent().contains(order) && !CraftJournal.of(recipient).recent().contains(order),
                        "restored trial credit");
                recipient.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
                click(recipient, stand);
                recipient.gameMode.useItemOn(recipient, level, ItemStack.EMPTY, MAIN_HAND, side);
                check(recipient.getMainHandItem().isEmpty() && payer.get(qi) == 2 && runner.get(qi) == 7, "repeated pickup or wrong payer");
                System.out.println("FORGE_RESTORED billet progress, trial owner credit, debit 18, courier unchanged");
            } finally {
                level.removePlayerImmediately(smith, Entity.RemovalReason.DISCARDED);
            }
        } finally {
            level.removePlayerImmediately(courier, Entity.RemovalReason.DISCARDED);
        }
    }

    static void storedWork(ServerLevel level, BlockPos desk, boolean resume) {
        BlockPos rackPos = desk.east(), anvil = desk.west(3);
        Patient writer = new Patient(level, new GameProfile(UUID.fromString("ded04f8f-f55f-4e3c-b57d-c871a67ed250"), "Scribe"));
        writer.setPos(desk.south().getCenter());
        if (!resume) {
            Tests.room(level, desk, Direction.EAST);
            level.setBlockAndUpdate(desk, CofireBlocks.SCRIPT_DESK.get().defaultBlockState());
            level.setBlockAndUpdate(rackPos.above(), Blocks.GLASS.defaultBlockState());
            for (String key : List.of("ink_paper", "brush")) {
                writer.setItemInHand(MAIN_HAND, ingredient(key));
                click(writer, desk);
                check(writer.getMainHandItem().isEmpty(), "desk load " + key);
            }
            DryingRack.Rack rack = (DryingRack.Rack) level.getBlockEntity(rackPos);
            // Keep a pre-demolition copy, then put it back with one new, valid sheet.
            rack.hang(writer, desk, UUID.randomUUID(), Items.PAPER.getDefaultInstance(), 40);
            CompoundTag saved = rack.saveWithFullMetadata(level.registryAccess());
            BlockState state = level.getBlockState(rackPos);
            level.removeBlock(rackPos, false);
            level.setBlockAndUpdate(rackPos, state);
            level.removeBlockEntity(rackPos);
            rack = (DryingRack.Rack) BlockEntity.loadStatic(rackPos, state, saved, level.registryAccess());
            level.setBlockEntity(Objects.requireNonNull(rack));
            rack.hang(writer, desk, UUID.randomUUID(), Items.PAPER.getDefaultInstance(), 40);
            level.setBlockAndUpdate(anvil, CofireBlocks.FORGE_BENCH.get().defaultBlockState());
            ItemStack billet = ingredient("billet");
            billet.set(CofireDataComponents.STATE.get(), new Forge(20, 5, 7, 0, 0, 12, 0, 0, true, false));
            writer.setItemInHand(MAIN_HAND, billet);
            ((ForgeBench.Job) level.getBlockEntity(anvil)).loadBillet(writer);
            check(writer.getMainHandItem().isEmpty(), "bench loading");
            startHotWork(writer, desk.above(4));
            return;
        }
        ForgeBench.Job cooled = (ForgeBench.Job) level.getBlockEntity(desk.above(7));
        check(cooled.inspect().forge().orElseThrow().peak() == 20, "sand cooling interrupted");
        DryingRack.Rack restored = (DryingRack.Rack) level.getBlockEntity(rackPos);
        check(restored.hasOutput() && restored.remaining().isEmpty(), "stale sheet occupied a clip");
        Patient guest = new Patient(level, "Guest");
        for (int i = 1; i < 36; i++) writer.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
        for (BlockPos at : List.of(desk, anvil, rackPos)) {
            BlockHitResult side = new BlockHitResult(at.getCenter().add(0, 0, .5), Direction.SOUTH, at, false);
            guest.setPos(at.south().getCenter());
            writer.setPos(guest.position());
            guest.gameMode.useItemOn(guest, level, ItemStack.EMPTY, MAIN_HAND, side);
            check(guest.getMainHandItem().isEmpty(), "visitor took stored work " + at);
            writer.gameMode.useItemOn(writer, level, ItemStack.EMPTY, MAIN_HAND, side);
            ItemStack held = writer.getMainHandItem();
            if (at.equals(desk)) {
                check(held.is(Tests.item("ink_paper")), "recover paper");
                writer.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
                writer.gameMode.useItemOn(writer, level, ItemStack.EMPTY, MAIN_HAND, side);
                check(writer.getMainHandItem().is(Tests.item("brush")), "recover brush");
            } else if (at.equals(anvil)) {
                check(held.is(Tests.item("billet")) && Workshop.inspect(held).forge().orElseThrow().tip() == 5, "recover billet");
            } else check(held.is(Items.PAPER), "recover dry sheet");
            writer.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
            writer.gameMode.useItemOn(writer, level, ItemStack.EMPTY, MAIN_HAND, side);
            check(writer.getMainHandItem().isEmpty(), "second take " + at);
        }
    }

    private static void prepareStomach(ServerLevel level, BlockPos fire, int size, Patient owner) {
        BlockPos base = fire.above(), lid = base.above(size - 1);
        level.setBlockAndUpdate(fire, Blocks.CAMPFIRE.defaultBlockState());
        owner.setItemInHand(MAIN_HAND, ingredient(size == 1 ? "lotus_furnace" : "great_furnace"));
        click(owner, fire);
        Holder.Reference<RealmStage> rank = level.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE)
                .getOrThrow(ResourceKey.create(MxtResourceKeys.REALM_STAGE, Identifier.parse("cofire:zhuji")));
        owner.getData(MxtAttachments.CULTIVATION).setRealmStage(rank);
        owner.getData(SaturnAttachments.RESOURCE_HOLDER).set(rank.value().aura().value().resource(), 20);
        owner.setItemInHand(MAIN_HAND, ingredient("ginger").copyWithCount(size));
        click(owner, base);
        click(owner, lid);
        clickBody(owner, base);
        click(owner, lid);
        owner.setItemInHand(MAIN_HAND, ingredient("salt").copyWithCount(size));
        click(owner, base);
        check(((LotusFurnace.Batch) level.getBlockEntity(base)).stage() == 6, "save after adjunct");
    }

    private static void condense(Patient owner, BlockPos base, BlockPos lid, int size) {
        owner.setItemInHand(MAIN_HAND, new ItemStack(Items.CHARCOAL, size));
        click(owner, base);
        click(owner, lid);
        clickBody(owner, base);
        click(owner, lid);
    }

    static void commissionedFurnaces(ServerLevel level, BlockPos origin, boolean resume) {
        Patient owner = new Patient(level, new GameProfile(new UUID(195, 1), "PillMaker"));
        Patient courier = new Patient(level, new GameProfile(new UUID(195, 2), "PillCourier"));
        Patient alternate = new Patient(level, new GameProfile(new UUID(195, 3), "PillAlternate"));
        level.addNewPlayer(alternate);
        level.addNewPlayer(owner);
        level.addNewPlayer(courier);
        try {
            for (int i = 0; i < 4; i++) {
                int size = 1 + i % 2;
                boolean burnt = i >= 2;
                BlockPos fire = origin.below(6 * i), base = fire.above(), lid = base.above(size - 1);
                owner.setPos(base.north(2).getCenter());
                courier.setPos(base.south(2).getCenter());
                if (!resume) {
                    prepareStomach(level, fire, size, owner);
                    if (burnt) JournalRestart.hotLamp(level, fire);
                    condense(owner, base, lid, size);
                    ItemStack letter = new ItemStack(Items.PAPER);
                    letter.set(DataComponents.CUSTOM_NAME, Component.literal(courier.getGameProfile().name()));
                    owner.setItemInHand(MAIN_HAND, letter);
                    click(owner, base);
                    check(owner.saw("cofire.ding.granted") && letter.getCount() == 1, "commission " + i);
                    // Save an older physical station alongside a newer world-level decision.
                    if (i == 1 || i == 2) {
                        Runnable rollback = snapshotStation(level, base);
                        ItemStack change = new ItemStack(Items.PAPER);
                        if (i == 2) change.set(DataComponents.CUSTOM_NAME, Component.literal("PillAlternate"));
                        owner.setItemInHand(MAIN_HAND, change);
                        click(owner, base);
                        check(i == 1 ? owner.saw("cofire.ding.revoked") : alternate.saw("cofire.ding.invited"), "decision " + i);
                        rollback.run();
                    }
                    owner.messages.clear();
                }
                LotusFurnace.Batch batch = (LotusFurnace.Batch) level.getBlockEntity(base);
                check(batch.stage() == (burnt ? 5 : 4), "furnace stage " + i + " " + batch.stage());
                if (!resume) continue;
                alternate.setPos(base.east(2).getCenter());
                Patient recipient = courier;
                if (i != 0) {
                    if (i != 3) {
                        clickBody(courier, base);
                        check(courier.getMainHandItem().isEmpty() && batch.stage() == (burnt ? 5 : 4), "stale grant " + i);
                    }
                    if (i != 2) assignStation(owner, base, "ding", "PillAlternate");
                    clickBody(courier, base);
                    check(courier.getMainHandItem().isEmpty() && batch.stage() == (burnt ? 5 : 4), "reassigned " + i);
                    recipient = alternate;
                }
                clickBody(recipient, base);
                ItemStack out = recipient.getMainHandItem();
                check(batch.stage() == 0 && (burnt ? out.is(MxtItems.ALCHEMY_DREGS.get()) && out.getCount() == 1
                        : out.getCount() == size && out.get(MxtDataComponents.PILL).pill().orElseThrow()
                        .is(Identifier.parse("cofire:stomach"))), "commission after restart " + i);
                recipient.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
                clickBody(recipient, base);
                check(recipient.getMainHandItem().isEmpty() && CraftJournal.of(alternate).recent().isEmpty(), "repeat " + i);
                CraftJournal.Trials trials = CraftJournal.of(owner).trials(Identifier.parse("cofire:stomach"));
                check(courier.getMainHandItem().isEmpty() && CraftJournal.of(courier).recent().isEmpty()
                        && trials.successes() == Math.min(2, i + 1) && trials.failures() == Math.max(0, i - 1)
                        && CraftJournal.of(owner).recent().size() == i + 1, "single settlement " + i);
            }
            System.out.println("COMMISSION_FURNACES " + (resume ? "RESTORED" : "PENDING") + " success=2 burnt=2 stale=2");
        } finally {
            level.removePlayerImmediately(alternate, Entity.RemovalReason.DISCARDED);
            level.removePlayerImmediately(owner, Entity.RemovalReason.DISCARDED);
            level.removePlayerImmediately(courier, Entity.RemovalReason.DISCARDED);
        }
    }

    private static Patient wineCourier(ServerLevel level, BlockPos still) {
        Patient courier = new Patient(level, new GameProfile(new UUID(196, 1), "WineCourier"));
        courier.setPos(still.north(2).getCenter());
        return courier;
    }

    private static void commissionWine(ServerLevel level, Patient brewer, BlockPos still) {
        Patient courier = wineCourier(level, still);
        level.addNewPlayer(courier);
        try {
            ItemStack paper = new ItemStack(Items.PAPER);
            paper.set(DataComponents.CUSTOM_NAME, Component.literal(courier.getGameProfile().name()));
            brewer.setItemInHand(MAIN_HAND, paper);
            click(brewer, still);
            check(courier.saw("cofire.still.invited") && paper.getCount() == 1, "authorize bottling");
            brewer.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
        } finally {
            level.removePlayerImmediately(courier, Entity.RemovalReason.DISCARDED);
        }
    }

    static void upgradeStill(ServerLevel level, BlockPos fire, int size, boolean legacy) {
        BlockPos still = fire.above().south(6), cold = still.east(), water = cold.below();
        Patient brewer = new Patient(level, "ReturningCook");
        brewer.setPos(still.north(2).getCenter());
        Patient courier = wineCourier(level, still);
        Item wine = ingredient("berry_wine").getItem();
        if (!legacy) {
            brewer.setItemInHand(MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE, size));
            click(brewer, cold);
            check(brewer.saw("cofire.bench.other") && brewer.getMainHandItem().getCount() == size,
                    "new batch no longer public");
        }
        courier.setItemInHand(MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE, size));
        click(courier, cold);
        check(courier.getInventory().countItem(wine) == size && courier.getInventory().countItem(Items.GLASS_BOTTLE) == 0
                && level.getBlockState(water).getValue(LayeredCauldronBlock.LEVEL) == 3 - size, "upgrade payout " + size + " " + courier.messages);
        if (!legacy) return;
        level.setBlockAndUpdate(water, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        for (Item item : List.of(Items.WHEAT, Items.SWEET_BERRIES)) {
            brewer.setItemInHand(MAIN_HAND, new ItemStack(item, size));
            click(brewer, still);
            check(brewer.getMainHandItem().isEmpty(), "first new brew " + item);
        }
        commissionWine(level, brewer, still);
    }

    static void activeFurnaces(ServerLevel level, BlockPos fire, int size, boolean resume) {
        activeFurnaces(level, fire, size, resume, false);
    }

    static void activeFurnaces(ServerLevel level, BlockPos fire, int size, boolean resume, boolean redirected) {
        Patient owner = new Patient(level, new GameProfile(UUID.fromString("81ade697-e4e2-402d-89ba-61330e391931"), "StillKeeper"));
        BlockPos base = fire.above(), lid = base.above(size - 1), still = base.south(6), water = still.east().below();
        owner.setPos(base.north(2).getCenter());
        if (!resume) {
            prepareStomach(level, fire, size, owner);
            owner.setPos(still.north(2).getCenter());
            level.setBlockAndUpdate(still.below(), Blocks.CAMPFIRE.defaultBlockState());
            level.setBlockAndUpdate(water, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
            owner.setItemInHand(MAIN_HAND, ingredient(size == 1 ? "berry_still" : "great_still"));
            click(owner, still.below());
            for (Item item : List.of(Items.WHEAT, Items.SWEET_BERRIES)) {
                owner.setItemInHand(MAIN_HAND, new ItemStack(item, size));
                click(owner, still);
                check(owner.getMainHandItem().isEmpty(), "load still " + item);
            }
            commissionWine(level, owner, still);
            check(level.getBlockTicks().hasScheduledTick(still, level.getBlockState(still).getBlock()), "saved boil timer");
            return;
        }
        LotusFurnace.Batch batch = (LotusFurnace.Batch) level.getBlockEntity(base);
        Patient visitor = new Patient(level, "OtherCook");
        visitor.setPos(owner.position());
        visitor.setItemInHand(MAIN_HAND, new ItemStack(Items.CHARCOAL, size));
        click(visitor, base);
        check(visitor.saw("cofire.bench.other") && batch.stage() == 6 && visitor.getMainHandItem().getCount() == size, "owner persisted");
        condense(owner, base, lid, size);
        for (int slot = 1; slot < 36; slot++) owner.getInventory().setItem(slot, new ItemStack(Items.STONE, 64));
        clickBody(owner, base);
        check(batch.stage() == 0 && owner.getMainHandItem().getCount() == size && owner.getMainHandItem().get(MxtDataComponents.PILL)
                .pill().orElseThrow().is(Identifier.parse("cofire:stomach")), "full inventory pills");
        owner = redirected ? newRunner(level) : wineCourier(level, still);
        owner.setPos(still.north(2).getCenter());
        for (int slot = 1; slot < 36; slot++) owner.getInventory().setItem(slot, new ItemStack(Items.STONE, 64));
        owner.setItemInHand(MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE, size + 1));
        Item wine = ingredient("berry_wine").getItem();
        owner.getInventory().setItem(1, new ItemStack(wine, 17 - size));
        click(owner, water.above());
        check(owner.saw("cofire.still.full") && owner.getMainHandItem().getCount() == size + 1
                && level.getBlockState(water).getValue(LayeredCauldronBlock.LEVEL) == 3, "full retains water and bottles");
        owner.getInventory().setItem(2, new ItemStack(wine, 15));
        click(owner, water.above());
        click(owner, water.above());
        check(owner.getInventory().countItem(wine) == 32 && owner.getMainHandItem().getCount() == 1
                && level.getBlockState(water).getValue(LayeredCauldronBlock.LEVEL) == 3 - size, "collect once across full stacks");
    }

    static void installPair(ServerLevel level, BlockPos fire) {
        BlockPos base = fire.above();
        BlockPos edge = base.east();
        Patient actor = new Patient(level, "EdgeSmith");
        actor.setPos(base.east(3).getBottomCenter());
        level.getChunk(base);
        level.getChunk(edge);
        level.setBlockAndUpdate(fire, Blocks.CAMPFIRE.defaultBlockState());
        actor.setItemInHand(MAIN_HAND, ingredient("great_furnace"));
        click(actor, fire);
        check(actor.getMainHandItem().isEmpty(), "edge install");
        BlockPos still = base.above(10);
        BlockPos condenser = still.east();
        actor.setPos(still.east(3).getBottomCenter());
        level.setBlockAndUpdate(still.below(), Blocks.CAMPFIRE.defaultBlockState());
        level.setBlockAndUpdate(condenser.below(), Blocks.WATER_CAULDRON.defaultBlockState());
        actor.setItemInHand(MAIN_HAND, ingredient("great_still"));
        click(actor, still.below());
        check(actor.getMainHandItem().isEmpty() && level.getBlockState(condenser).getBlock() instanceof BerryStill,
                "edge still install");
        BlockPos observer = base.north(2).above();
        for (int n = 1; n <= 2; n++) {
            BlockPos relay = observer.north(n);
            level.setBlock(relay.below(), Blocks.STONE.defaultBlockState(), 18);
            level.setBlock(relay, Blocks.REPEATER.defaultBlockState().setValue(
                    RepeaterBlock.FACING, Direction.SOUTH), 18);
        }
        level.setBlock(observer.north(3), Blocks.REDSTONE_LAMP.defaultBlockState(), 18);
    }

    static void tearDownPair(ServerLevel level, BlockPos fire) {
        BlockPos base = fire.above();
        BlockPos edge = base.east();
        BlockPos still = base.above(10);
        check(!level.hasChunkAt(base) && !level.hasChunkAt(edge), "edge chunks still loaded");
        level.getChunk(base);
        check(!level.hasChunkAt(edge), "edge reload spread");
        BlockPos observer = base.north(2).above();
        BlockPos torch = base.above(2);
        // Seed a support-dependent state even on a sculpted lid without a full top face.
        level.setBlock(torch, Blocks.TORCH.defaultBlockState(), 18);
        level.setBlock(observer, Blocks.OBSERVER.defaultBlockState().setValue(
                ObserverBlock.FACING, Direction.SOUTH), 18);
        check(!level.getBlockTicks().hasScheduledTick(observer, Blocks.OBSERVER), "observer already triggered");
        check(level.destroyBlock(base.west(), true), "edge teardown");
        check(level.getBlockTicks().hasScheduledTick(observer, Blocks.OBSERVER), "missing edge observer pulse");
        check(level.isEmptyBlock(torch), "floating edge torch");
        check(level.destroyBlock(still.west(), true), "edge still teardown");
        check(!level.isLoaded(edge), "edge teardown loaded neighbor");
    }

    static void inspectPair(ServerLevel level, BlockPos fire) {
        BlockPos base = fire.above();
        BlockPos edge = base.east();
        BlockPos still = base.above(10);
        BlockPos condenser = still.east();
        level.getChunk(edge);
        BlockState remnant = level.getBlockState(edge);
        check(remnant.getBlock() instanceof LotusFurnace, "missing persisted edge");
        check(Block.getDrops(remnant, level, edge, null).isEmpty(), "edge duplicate loot");
        BlockState tank = level.getBlockState(condenser);
        check(tank.getBlock() instanceof BerryStill &&
                Block.getDrops(tank, level, condenser, null).isEmpty(), "tank duplicate loot");
        level.setBlock(condenser.above(), Blocks.GLASS.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    static void verifyPair(ServerLevel level, BlockPos fire) {
        BlockPos base = fire.above();
        BlockPos edge = base.east();
        BlockPos still = base.above(10);
        BlockPos condenser = still.east();
        level.getChunk(edge);
        for (BlockPos part : BlockPos.betweenClosed(edge.north(), edge.south().above(2)))
            check(level.isEmptyBlock(part), "edge remnant " + part);
        check(level.isEmptyBlock(condenser) && level.getBlockState(condenser.above()).is(Blocks.GLASS)
                && level.getBlockState(condenser.below()).is(Blocks.WATER_CAULDRON), "tank cleanup and replacement");
        level.removeBlock(condenser.above(), false);
        level.removeBlock(condenser.below(), false);
        level.removeBlock(still.below(), false);
        level.removeBlock(fire, false);
    }

    static void fieldCore(GameTestHelper helper, BlockPos site, BlockPos sand) {
        ServerLevel level = helper.getLevel();
        TestSession session = TestSession.scribe(level, site);
        ServerPlayer player = session.player();
        Holder.Reference<WorldClock> clock = level.registryAccess().get(WorldClocks.OVERWORLD).orElseThrow();
        long day = level.getOverworldClockTime();
        ItemStack core;
        try {
            level.setBlockAndUpdate(site, Blocks.CAMPFIRE.defaultBlockState());
            player.setShiftKeyDown(true);
            player.setItemInHand(MAIN_HAND, new ItemStack(Items.CHARCOAL, 2));
            level.getServer().clockManager().setTotalTicks(clock, 11000);
            NatureChecks.tap(player, site);
            NatureChecks.tap(player, site);
            Item flame = ingredient("nature_heat").getItem();
            check(player.getInventory().countItem(flame) == 1 && player.getMainHandItem().getCount() == 1, "kiln gathering limit");
            int slot = player.getInventory().findSlotMatchingItem(new ItemStack(flame));
            CraftingInput input = CraftingInput.of(1, 1, List.of(player.getInventory().removeItem(slot, 1)));
            core = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
                    .orElseThrow().value().assemble(input);
            check(core.is(ingredient("rough_7").getItem()) && core.getCount() == 1, "kiln core");
            System.out.println("FIELD_CORE " + level.getBiome(site).unwrapKey().orElseThrow().identifier() + " " + site);
        } finally {
            level.getServer().clockManager().setTotalTicks(clock, day);
            session.channel().finishAndReleaseAll();
        }
        fieldFlicker(helper, site, sand);
        fieldMeteor(helper, site);
        BlockPos pos = new BlockPos(511, 180, 512);
        for (int x = 31; x <= 32; x++) level.setChunkForced(x, 32, true);
        helper.runAfterDelay(20, () -> mountedCycle(helper, pos, new Patient(level, "CoreCycle"), core));
        helper.runAfterDelay(1230, () -> {
            level.setChunkForced(31, 32, false);
            System.out.println("FIELD_CORE_EXHAUSTED " + pos);
        });
    }

    private static ItemStack fieldDrop(Patient miner, BlockPos pos, Item tool, Item expected) {
        miner.setPos(pos.above().getBottomCenter());
        ItemStack held = tool.getDefaultInstance();
        if (expected == Items.BLUE_ICE || expected == Items.SCULK || expected == Items.SEA_LANTERN || expected == Items.ENDER_CHEST || expected == Items.BOOKSHELF || expected == Items.PACKED_ICE)
            held.enchant(miner.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                    .getOrThrow(Enchantments.SILK_TOUCH), 1);
        miner.setItemInHand(MAIN_HAND, held);
        check(miner.gameMode.destroyBlock(pos), "field break " + pos);
        ItemEntity drop = miner.level().getEntitiesOfClass(ItemEntity.class, new AABB(pos)).stream()
                .filter(e -> e.getItem().is(expected)).findFirst().orElseThrow(() -> new IllegalStateException("missing " + expected + " at " + pos));
        System.out.println("FIELD_DROP " + expected + " " + pos);
        ItemStack result = drop.getItem().copy();
        drop.discard();
        return result;
    }

    private static ItemStack mineVein(Patient miner, BlockPos near, Block target, Item tool, Item product, int count) {
        LevelChunk chunk = miner.level().getChunkAt(near);
        BlockPos start = chunk.getPos().getWorldPosition();
        ItemStack result = ItemStack.EMPTY;
        for (BlockPos pos : BlockPos.betweenClosed(start.atY(target == Blocks.END_STONE ? 48 : target == Blocks.OBSIDIAN ? -64 : -48), start.offset(15, miner.level().dimension() == Level.END ? 220 : target == Blocks.JUNGLE_LOG ? 159 : 80, 15))) {
            if (!chunk.getBlockState(pos).is(target)) continue;
            ItemStack drop = fieldDrop(miner, pos.immutable(), tool, product);
            if (result.isEmpty()) result = drop;
            else result.grow(drop.getCount());
            if (result.getCount() >= count) return result.split(count);
        }
        throw new IllegalStateException("Insufficient " + product + " near " + near);
    }

    private static void fieldFlicker(GameTestHelper helper, BlockPos site, BlockPos sand) {
        ServerLevel level = helper.getLevel();
        Patient miner = new Patient(level, "Flicker");
        ItemStack glassInput = mineVein(miner, sand, Blocks.SAND, Items.IRON_SHOVEL, Items.SAND, 2);
        ItemStack stoneInput = ItemStack.EMPTY;
        ItemStack logs = ItemStack.EMPTY;
        LevelChunk chunk = level.getChunkAt(site);
        for (BlockPos pos : BlockPos.betweenClosed(site.atY(20), site.offset(15, 32, 15))) {
            BlockState state = chunk.getBlockState(pos);
            if (stoneInput.isEmpty() && state.is(Blocks.STONE))
                stoneInput = fieldDrop(miner, pos.immutable(), Items.IRON_PICKAXE, Items.COBBLESTONE);
            if (state.is(BlockTags.LOGS_THAT_BURN) && (logs.isEmpty() || logs.is(state.getBlock().asItem()))) {
                ItemStack log = fieldDrop(miner, pos.immutable(), Items.IRON_AXE, state.getBlock().asItem());
                if (logs.isEmpty()) logs = log;
                else logs.grow(1);
            }
            if (!stoneInput.isEmpty() && logs.getCount() == 9) break;
        }
        check(!stoneInput.isEmpty() && logs.getCount() == 9, "missing stone or logs " + site);
        BlockPos base = new BlockPos(516, 180, 518);
        // Seed 374119 has a geode and clay-bearing cave northwest of the bamboo grove.
        BlockPos cave = new BlockPos(-12288, 0, -12180);
        BlockPos geode = new BlockPos(-12302, -22, -12164);
        List<ChunkPos> sources = List.of(level.getChunkAt(geode).getPos(), level.getChunkAt(cave).getPos());
        for (ChunkPos source : sources) level.setChunkForced(source.x(), source.z(), true);
        List<ItemStack> raw = List.of(stoneInput, glassInput, logs);
        ServerLevel nether = level.getServer().getLevel(Level.NETHER);
        LinkedHashSet<ChunkPos> mines = new LinkedHashSet<>();
        for (int x = 1; x <= 3; x++) {
            int column = x;
            helper.runAfterDelay(x * 8, () -> {
                for (int z = -21; z <= -15; z++) {
                    mines.add(nether.getChunk(column, z).getPos());
                    nether.setChunkForced(column, z, true);
                }
            });
        }
        ItemStack beach = mineVein(miner, sand, Blocks.SAND, Items.IRON_SHOVEL, Items.SAND, 7);
        helper.runAfterDelay(40, () -> {
            try {
                fireKilns(helper, miner, base, geode, cave, raw);
                fieldLamps(helper, geode, cave, sand, beach, mines);
            } finally {
                for (ChunkPos source : sources) level.setChunkForced(source.x(), source.z(), false);
            }
        });
    }

    private static void fireKilns(GameTestHelper helper, Patient miner, BlockPos base, BlockPos geode, BlockPos cave, List<ItemStack> raw) {
        ServerLevel level = helper.getLevel();
        ItemStack shard = mineVein(miner, geode, Blocks.AMETHYST_CLUSTER, Items.IRON_PICKAXE, Items.AMETHYST_SHARD, 4);
        // Advance vanilla growth at the mined cluster's natural attachment, not a placed bud.
        RandomSource random = RandomSource.create(374119);
        BlockPos mother = Arrays.stream(Direction.values()).map(geode::relative)
                .filter(at -> level.getBlockState(at).is(Blocks.BUDDING_AMETHYST)).findFirst().orElseThrow();
        int ticks = 0;
        while (!level.getBlockState(geode).is(Blocks.AMETHYST_CLUSTER) && ticks < 1024) {
            level.getBlockState(mother).randomTick(level, mother, random);
            ticks++;
        }
        check(level.getBlockState(geode).is(Blocks.AMETHYST_CLUSTER), "cluster regrowth " + mother);
        ItemStack regrown = fieldDrop(miner, geode, Items.IRON_PICKAXE, Items.AMETHYST_SHARD);
        shard.grow(regrown.split(2).getCount());
        System.out.println("FIELD_REGROW " + mother + " ticks=" + ticks);
        ItemStack calcite = mineVein(miner, geode, Blocks.CALCITE, Items.IRON_PICKAXE, Items.CALCITE, 2);
        ItemStack copper = mineVein(miner, cave, Blocks.COPPER_ORE, Items.IRON_PICKAXE, Items.RAW_COPPER, 3);
        ItemStack clay = mineVein(miner, cave, Blocks.CLAY, Items.IRON_SHOVEL, Items.CLAY_BALL, 9);
        ArrayList<ItemStack> inputs = new ArrayList<>(raw);
        inputs.add(copper);
        inputs.add(clay.split(3));
        inputs.add(clay.split(3));
        inputs.add(clay);
        inputs.add(inputs.get(2).split(4));
        ItemStack timber = inputs.get(2).split(1);
        ItemStack fuel = mineVein(miner, cave, Blocks.COAL_ORE, Items.IRON_PICKAXE, Items.COAL, inputs.size() + 1);
        for (int i = 0; i < inputs.size(); i++) {
            BlockPos kiln = base.east(i);
            level.setBlockAndUpdate(kiln, Blocks.FURNACE.defaultBlockState());
            FurnaceBlockEntity furnace = level.getBlockEntity(kiln, BlockEntityType.FURNACE).orElseThrow();
            furnace.setItem(0, inputs.get(i));
            furnace.setItem(1, fuel.split(1));
        }
        helper.runAfterDelay(840, () -> {
            ArrayList<ItemStack> outputs = new ArrayList<>();
            for (int i = 0; i < inputs.size(); i++)
                outputs.add(level.getBlockEntity(base.east(i), BlockEntityType.FURNACE).orElseThrow().removeItemNoUpdate(2));
            check(outputs.get(0).is(Items.STONE) && outputs.get(1).is(Items.GLASS)
                    && outputs.get(2).is(Items.CHARCOAL) && outputs.get(2).getCount() == 4, "field furnace " + outputs);
            level.setBlockAndUpdate(base.east().above(), Blocks.STONE.defaultBlockState());
            BlockPos lamp = base.above(2);
            miner.setPos(lamp.south(2).getBottomCenter());
            miner.setShiftKeyDown(true);
            for (int i = 0; i < 2; i++) {
                miner.setItemInHand(MAIN_HAND, outputs.get(i).split(1));
                click(miner, i == 0 ? base : base.east().above());
                check(miner.getMainHandItem().isEmpty(), "field placement " + i);
            }
            ItemStack bricks = outputs.get(4);
            check(bricks.is(Items.BRICK) && bricks.getCount() == 3 && outputs.get(3).is(Items.COPPER_INGOT), "lamp materials " + outputs);
            ItemStack crafted = fieldLamp(level, bricks, outputs.get(3), shard);
            ItemStack boards = fieldCraft(level, 1, timber);
            ItemStack sticks = fieldCraft(level, 1, boards.split(1), boards.split(1));
            ItemStack torches = fieldCraft(level, 1, fuel, sticks.split(1));
            check(torches.is(Items.TORCH), "wall torches " + torches);
            for (int i = 0; i < 2; i++) {
                BlockPos at = i == 0 ? lamp.east().south() : lamp.east().north();
                ItemStack vessel = fieldLamp(level, outputs.get(5 + i), outputs.get(3), shard);
                fieldChoice(helper, at, vessel, calcite.split(1), torches.split(1), outputs.get(7).split(2), i == 0);
            }
            miner.setItemInHand(MAIN_HAND, crafted);
            click(miner, lamp.below());
            miner.setShiftKeyDown(false);
            miner.setItemInHand(MAIN_HAND, outputs.get(2));
            click(miner, lamp);
            check(miner.getMainHandItem().getCount() == 4 && miner.saw("cofire.flame.lamp.spent"), "shared glass cooldown");
            level.setBlockAndUpdate(lamp.south().below(), Blocks.STONE.defaultBlockState());
            miner.setItemInHand(MAIN_HAND, outputs.get(1));
            click(miner, lamp.south().below());
            check(miner.getMainHandItem().isEmpty() && level.getBlockState(lamp.south()).is(Blocks.GLASS), "fresh glass");
            miner.setItemInHand(MAIN_HAND, outputs.get(2));
            miner.gameMode.useItemOn(miner, level, miner.getMainHandItem(), MAIN_HAND,
                    new BlockHitResult(lamp.getCenter().add(0, .5, .3), Direction.UP, lamp, false));
            check(miner.getMainHandItem().getCount() == 3, "field charge " + miner.messages);
            ItemStack coal = miner.getMainHandItem();
            miner.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
            for (double dx : new double[]{.3, -.3, .3})
                miner.gameMode.useItemOn(miner, level, ItemStack.EMPTY, MAIN_HAND,
                        new BlockHitResult(lamp.getCenter().add(dx, .5, 0), Direction.UP, lamp, false));
            check(RainLamp.dormant(level.getBlockState(lamp)), "field vents " + miner.messages);
            miner.setItemInHand(OFF_HAND, coal.split(1));
            miner.setItemInHand(MAIN_HAND, Items.EMERALD.getDefaultInstance());
            click(miner, lamp);
            ItemStack offering = miner.getOffhandItem();
            check(miner.saw("cofire.flame.lamp.claim_first") && offering.getCount() == 1, "unclaimed " + miner.messages);
            miner.setItemInHand(MAIN_HAND, shard);
            click(miner, lamp);
            check(miner.saw("cofire.flame.lamp.claim_cost_missing"), "bond shortfall " + miner.messages);
            NaturalCultivationTests.firstRealm(miner, shard.split(1), coal.split(1));
            helper.runAfterDelay(125, () -> {
                miner.setItemInHand(MAIN_HAND, coal);
                click(miner, lamp);
                check(miner.getMainHandItem().isEmpty() && RainLamp.activeId(level, lamp).orElseThrow().equals(Identifier.parse("cofire:brook_3")),
                        "field flicker " + miner.messages);
                fieldBond(helper, miner, lamp, shard, offering);
                System.out.println("FIELD_FLICKER cofire:brook_3 " + lamp);
            });
        });
    }

    private static ItemStack fieldCraft(ServerLevel level, int width, ItemStack... items) {
        CraftingInput grid = CraftingInput.of(width, items.length / width, List.of(items));
        return level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level)
                .orElseThrow(() -> new IllegalStateException("field recipe " + List.of(items))).value().assemble(grid);
    }

    private static ItemStack fieldLamp(ServerLevel level, ItemStack bricks, ItemStack copper, ItemStack shard) {
        ItemStack lamp = fieldCraft(level, 3, bricks.split(1), bricks.split(1), bricks.split(1), copper.split(1), shard.split(1), ItemStack.EMPTY);
        check(lamp.is(ingredient("rain_lamp").getItem()) && lamp.getCount() == 1, "field lamp " + lamp);
        return lamp;
    }

    private static void fieldChoice(GameTestHelper helper, BlockPos at, ItemStack vessel, ItemStack calcite,
                                    ItemStack torch, ItemStack fuel, boolean east) {
        ServerLevel level = helper.getLevel();
        Patient actor = new Patient(level, east ? "TorchChoice" : "GlassChoice");
        actor.setPos((east ? at.south(2) : at.north(2)).getBottomCenter());
        level.setBlockAndUpdate(at.below(2), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(at.east(2), Blocks.STONE.defaultBlockState());
        actor.setItemInHand(MAIN_HAND, calcite);
        click(actor, at.below(2));
        actor.setItemInHand(MAIN_HAND, vessel);
        click(actor, at.below());
        actor.setItemInHand(MAIN_HAND, torch);
        actor.gameMode.useItemOn(actor, level, torch, MAIN_HAND,
                new BlockHitResult(at.east(2).getCenter().add(-.5, 0, 0), Direction.WEST, at.east(2), false));
        check(level.getBlockState(at.east()).is(Blocks.WALL_TORCH) && level.getBlockState(at.below()).is(Blocks.CALCITE)
                && vessel.isEmpty() && torch.isEmpty(), "wall placement " + at);
        actor.setItemInHand(MAIN_HAND, fuel);
        click(actor, at);
        check(fuel.getCount() == 2 && actor.saw("cofire.flame.lamp.choose_side"), "ambiguous " + at);
        actor.gameMode.useItemOn(actor, level, fuel, MAIN_HAND,
                new BlockHitResult(at.getCenter().add(east ? .3 : 0, .5, east ? 0 : .3), Direction.UP, at, false));
        check(fuel.getCount() == 1, "choice cost " + at);
        actor.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
        for (char vent : (east ? "EWE" : "WEE").toCharArray()) strike(actor, at, vent == 'E' ? .3 : -.3);
        check(RainLamp.dormant(level.getBlockState(at)), "choice vents " + actor.messages);
        helper.runAfterDelay(125, () -> {
            actor.setItemInHand(MAIN_HAND, fuel);
            click(actor, at);
            Identifier expected = Identifier.parse(east ? "cofire:brook_11" : "cofire:brook_13");
            check(fuel.isEmpty() && RainLamp.activeId(level, at).orElseThrow().equals(expected), "choice relight " + at);
            System.out.println("FIELD_CHOICE " + expected + " " + at + " charcoal=2");
        });
    }

    private static ItemStack fieldWheat(Patient farmer, BlockPos near, BlockPos bed) {
        ServerLevel level = farmer.level();
        BlockPos corner = level.getChunkAt(near).getPos().getWorldPosition();
        ItemStack seed = ItemStack.EMPTY;
        for (BlockPos pos : BlockPos.betweenClosed(corner.atY(45), corner.offset(31, 120, 31))) {
            if (!level.getBlockState(pos).is(Blocks.SHORT_GRASS)) continue;
            farmer.setPos(pos.above().getBottomCenter());
            if (!farmer.gameMode.destroyBlock(pos.immutable())) continue;
            Optional<ItemEntity> drop = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos)).stream()
                    .filter(e -> e.getItem().is(Items.WHEAT_SEEDS)).findFirst();
            if (drop.isPresent()) {
                seed = drop.get().getItem().copy();
                drop.get().discard();
                break;
            }
        }
        check(!seed.isEmpty(), "meadow seed");
        level.setBlockAndUpdate(bed, Blocks.DIRT.defaultBlockState());
        level.setBlockAndUpdate(bed.east(), Blocks.SEA_LANTERN.defaultBlockState());
        farmer.setPos(bed.south().above().getBottomCenter());
        farmer.setItemInHand(MAIN_HAND, Items.IRON_HOE.getDefaultInstance());
        click(farmer, bed);
        RandomSource random = RandomSource.create(123);
        BlockPos crop = bed.above();
        ItemStack wheat = ItemStack.EMPTY;
        int ticks = 0;
        for (int n = 0; n < 36; n++) {
            farmer.setPos(bed.south().above().getBottomCenter());
            farmer.setItemInHand(MAIN_HAND, seed);
            click(farmer, bed);
            check(level.getBlockState(crop).is(Blocks.WHEAT), "plant " + n);
            while (level.getBlockState(crop).getValue(BlockStateProperties.AGE_7) < 7 && ticks < 10000) {
                level.getBlockState(crop).randomTick(level, crop, random);
                ticks++;
            }
            check(ticks < 10000, "crop light " + level.getRawBrightness(crop, 0));
            ItemStack grain = fieldDrop(farmer, crop, Items.STICK, Items.WHEAT);
            if (wheat.isEmpty()) wheat = grain;
            else wheat.grow(grain.getCount());
            for (ItemEntity drop : level.getEntitiesOfClass(ItemEntity.class, new AABB(crop))) {
                if (drop.getItem().is(Items.WHEAT_SEEDS)) seed = drop.getItem().copy();
                drop.discard();
            }
        }
        System.out.println("FIELD_WHEAT " + wheat + " ticks=" + ticks);
        return wheat;
    }

    private static ItemStack surround(ServerLevel level, ItemStack material, ItemStack middle) {
        ItemStack[] slots = new ItemStack[9];
        for (int i = 0; i < 9; i++) slots[i] = i == 4 ? middle : material.split(1);
        return fieldCraft(level, 3, slots);
    }

    private static Set<ChunkPos> netherSites(ServerLevel level) {
        // Seed 374119: basalt deltas, a glowstone overhang the soul sand valley and crimson forest.
        Set<ChunkPos> sites = Set.of(level.getChunk(-8, 8).getPos(), level.getChunk(-8, 9).getPos(),
                level.getChunk(0, 12).getPos(), level.getChunk(-1, -19).getPos());
        for (ChunkPos site : sites) level.setChunkForced(site.x(), site.z(), true);
        return sites;
    }

    private static ItemStack netherDrops(Patient miner, Set<ChunkPos> sites, Block block, Item item, int count) {
        ItemStack stack = ItemStack.EMPTY;
        for (ChunkPos site : sites) {
            BlockPos corner = site.getWorldPosition();
            LevelChunk chunk = miner.level().getChunkAt(corner);
            for (BlockPos pos : BlockPos.betweenClosed(corner.atY(8), corner.offset(15, 119, 15))) {
                if (!chunk.getBlockState(pos).is(block)) continue;
                ItemStack out = fieldDrop(miner, pos.immutable(), block == Blocks.ANCIENT_DEBRIS ? Items.DIAMOND_PICKAXE : Items.IRON_PICKAXE, item);
                if (stack.isEmpty()) stack = out;
                else stack.grow(out.getCount());
                if (stack.getCount() >= count) return stack.split(count);
            }
        }
        throw new IllegalStateException("nether stock " + item + " " + stack);
    }


    private static ItemStack portion(ArrayList<ItemStack> stock, int count) {
        ItemStack out = stock.getFirst().split(count);
        if (stock.getFirst().isEmpty()) stock.removeFirst();
        while (out.getCount() < count) {
            ItemStack next = stock.getFirst();
            out.grow(next.split(count - out.getCount()).getCount());
            if (next.isEmpty()) stock.removeFirst();
        }
        return out;
    }


    private static ItemStack uplandDrop(Patient miner, List<ChunkPos> sites, Block target, Item item, int count) {
        ItemStack result = ItemStack.EMPTY;
        for (ChunkPos site : sites) {
            BlockPos start = site.getWorldPosition();
            LevelChunk chunk = miner.level().getChunkAt(start);
            for (BlockPos pos : BlockPos.betweenClosed(start.atY(40), start.offset(15, 255, 15))) {
                if (!chunk.getBlockState(pos).is(target)) continue;
                ItemStack found = fieldDrop(miner, pos.immutable(), Items.IRON_PICKAXE, item);
                if (result.isEmpty()) result = found;
                else result.grow(found.getCount());
                if (result.getCount() >= count) return result.split(count);
            }
        }
        throw new IllegalStateException("upland " + target + " " + result + " at " + sites);
    }


    private static void fieldKilns(ServerLevel level, BlockPos yard, List<FurnaceBlockEntity> ovens,
                                   ArrayList<ItemStack> fuels, int batch, ItemStack... inputs) {
        for (ItemStack input : inputs)
            while (!input.isEmpty()) {
                int i = ovens.size();
                BlockPos at = yard.offset(i % 14, -5 * (i / 196), i / 14 % 14);
                level.setBlockAndUpdate(at, Blocks.FURNACE.defaultBlockState());
                FurnaceBlockEntity oven = level.getBlockEntity(at, BlockEntityType.FURNACE).orElseThrow();
                oven.setItem(0, input.split(batch));
                oven.setItem(1, portion(fuels, 1));
                ovens.add(oven);
            }
    }


    private static ItemStack fieldConduit(ServerLevel level, Patient miner, BlockPos water) {
        // Seed 374119, vanilla buried treasure. Roll real equipment without waiting for mob spawning.
        BlockPos treasure = new BlockPos(-2023, 61, 905);
        level.getChunkAt(treasure);
        ChestBlockEntity chest = level.getBlockEntity(treasure, BlockEntityType.CHEST).orElseThrow();
        miner.setPos(treasure.above().getBottomCenter());
        chest.unpackLootTable(miner);
        ItemStack heart = ItemStack.EMPTY;
        for (int i = 0; i < chest.getContainerSize(); i++)
            if (chest.getItem(i).is(Items.HEART_OF_THE_SEA)) heart = chest.removeItem(i, 1);
        check(heart.is(Items.HEART_OF_THE_SEA), "buried treasure " + treasure);
        ItemStack shells = ItemStack.EMPTY;
        EntitySpawnReason reason = EntitySpawnReason.SPAWNER;
        check(level.getFluidState(water).isSource(), "ocean " + water);
        miner.setPos(water.above().getBottomCenter());
        miner.setItemInHand(MAIN_HAND, Items.DIAMOND_SWORD.getDefaultInstance());
        int attempts = 0;
        while (shells.getCount() < 8 && attempts < 2048) {
            attempts++;
            Drowned drowned = EntityType.DROWNED.create(level, reason);
            drowned.setPos(water.getBottomCenter());
            drowned.finalizeSpawn(level, level.getCurrentDifficultyAt(water), reason, null);
            if (!drowned.getOffhandItem().is(Items.NAUTILUS_SHELL)) continue;
            check(level.addFreshEntity(drowned), "spawn shell carrier");
            drowned.hurtServer(level, level.damageSources().playerAttack(miner), 100);
            ItemEntity drop = level.getEntitiesOfClass(ItemEntity.class, new AABB(water).inflate(2)).stream()
                    .filter(e -> e.getItem().is(Items.NAUTILUS_SHELL)).findFirst().orElseThrow();
            if (shells.isEmpty()) shells = drop.getItem().copy();
            else shells.grow(drop.getItem().getCount());
            drop.discard();
            drowned.discard();
        }
        check(shells.getCount() == 8, "drowned shells " + shells);
        ItemStack result = surround(level, shells, heart);
        check(result.is(Items.CONDUIT), "field conduit");
        System.out.println("FIELD_CONDUIT treasure=" + treasure + " shells=8 rolls=" + attempts);
        return result;
    }


    // Accelerate nectar delivery, but leave honey levels, harvest drops and crafting to vanilla.
    private static ItemStack fieldComb(ServerLevel level, BlockPos tree) {
        Holder.Reference<WorldClock> clock = level.registryAccess().get(WorldClocks.OVERWORLD).orElseThrow();
        long time = level.getOverworldClockTime();
        try {
            level.getServer().clockManager().setTotalTicks(clock, 6000);
            level.setBlockAndUpdate(tree.below(), Blocks.DIRT.defaultBlockState());
            Holder.Reference<ConfiguredFeature<?, ?>> oak = level.registryAccess().get(TreeFeatures.FANCY_OAK_BEES).orElseThrow();
            check(oak.value().place(level, level.getChunkSource().getGenerator(), RandomSource.create(374119), tree), "bee oak");
            BlockPos pos = BlockPos.betweenClosedStream(tree.offset(-2, 0, -2), tree.offset(2, 16, 2))
                    .filter(p -> level.getBlockState(p).is(Blocks.BEE_NEST)).findFirst().orElseThrow().immutable();
            BeehiveBlockEntity hive = (BeehiveBlockEntity) level.getBlockEntity(pos);
            hive.emptyAllLivingFromHive(null, level.getBlockState(pos), BeehiveBlockEntity.BeeReleaseStatus.EMERGENCY);
            Patient keeper = new Patient(level, "Keeper");
            keeper.setPos(pos.south(2).getBottomCenter());
            keeper.setItemInHand(MAIN_HAND, Items.SHEARS.getDefaultInstance());
            CompoundTag nectar = new CompoundTag();
            nectar.putBoolean("HasNectar", true);
            ItemStack comb = ItemStack.EMPTY;
            for (int harvest = 0; harvest < 2; harvest++) {
                for (int i = 0; i < 5 && BeehiveBlockEntity.getHoneyLevel(level.getBlockState(pos)) < 5; i++) {
                    hive.storeBee(new BeehiveBlockEntity.Occupant(TypedEntityData.of(EntityType.BEE, nectar.copy()), 2401, 2400));
                    BeehiveBlockEntity.serverTick(level, pos, level.getBlockState(pos), hive);
                    check(hive.isEmpty(), "nectar delivery " + pos + " time=" + level.getOverworldClockTime());
                }
                check(BeehiveBlockEntity.getHoneyLevel(level.getBlockState(pos)) == 5, "hive fill");
                click(keeper, pos);
                for (ItemEntity drop : level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(1))) {
                    if (!drop.getItem().is(Items.HONEYCOMB)) continue;
                    if (comb.isEmpty()) comb = drop.getItem().copy();
                    else comb.grow(drop.getItem().getCount());
                    drop.discard();
                }
            }
            check(comb.getCount() == 6, "sheared " + comb);
            System.out.println("FIELD_HONEY " + pos + " harvested=" + comb.getCount());
            return square(level, comb);
        } finally {
            level.getServer().clockManager().setTotalTicks(clock, time);
        }
    }

    private static void fieldWither(GameTestHelper helper, BlockPos altar, Map<Item, ItemStack> supplies) {
        ServerLevel level = helper.getLevel();
        Patient hunter = new Patient(level, "SkullHunter");
        hunter.setPos(altar.south(3).getBottomCenter());
        hunter.setItemInHand(MAIN_HAND, Items.DIAMOND_SWORD.getDefaultInstance());
        ItemStack heads = ItemStack.EMPTY;
        int kills = 0;
        while (heads.getCount() < 3 && kills < 1024) {
            WitherSkeleton skeleton = EntityType.WITHER_SKELETON.create(level, EntitySpawnReason.SPAWNER);
            skeleton.setPos(altar.getBottomCenter());
            check(level.addFreshEntity(skeleton), "skeleton spawn");
            skeleton.hurtServer(level, level.damageSources().playerAttack(hunter), 100);
            skeleton.discard();
            kills++;
            for (ItemEntity drop : level.getEntitiesOfClass(ItemEntity.class, new AABB(altar).inflate(2))) {
                if (drop.getItem().is(Items.WITHER_SKELETON_SKULL)) {
                    if (heads.isEmpty()) heads = drop.getItem().copy();
                    else heads.grow(drop.getItem().getCount());
                }
                drop.discard();
            }
        }
        check(heads.getCount() == 3, "skulls " + heads + " kills=" + kills);
        hunter.setItemInHand(MAIN_HAND, supplies.get(Items.SOUL_SOIL).split(4));
        for (BlockPos foot : List.of(altar, altar.west(), altar.east()))
            level.setBlockAndUpdate(foot.below(), Blocks.STONE.defaultBlockState());
        click(hunter, altar.below());
        click(hunter, altar);
        for (BlockPos side : List.of(altar.west(), altar.east())) {
            hunter.gameMode.useItemOn(hunter, level, hunter.getMainHandItem(), MAIN_HAND,
                    new BlockHitResult(altar.above().getCenter(), side.equals(altar.west()) ? Direction.WEST : Direction.EAST, altar.above(), false));
        }
        hunter.setItemInHand(MAIN_HAND, heads);
        for (BlockPos foot : List.of(altar.west(), altar.east(), altar)) click(hunter, foot.above());
        WitherBoss boss = level.getEntitiesOfClass(WitherBoss.class, new AABB(altar).inflate(4)).getFirst();
        check(boss.getInvulnerableTicks() > 0, "wither charge");
        System.out.println("FIELD_WITHER kills=" + kills + " skulls=3");
        helper.runAfterDelay(230, () -> {
            check(boss.isAlive() && boss.getInvulnerableTicks() == 0, "wither activation");
            hunter.setPos(boss.position().add(0, 0, 2));
            hunter.setItemInHand(MAIN_HAND, Items.DIAMOND_SWORD.getDefaultInstance());
            boss.hurtServer(level, level.damageSources().playerAttack(hunter), 1000);
            ItemEntity star = level.getEntitiesOfClass(ItemEntity.class, boss.getBoundingBox().inflate(2)).stream()
                    .filter(e -> e.getItem().is(Items.NETHER_STAR)).findFirst().orElseThrow();
            supplies.put(Items.NETHER_STAR, star.getItem().copy());
            star.discard();
            boss.discard();
            System.out.println("FIELD_STAR 1");
        });
    }

    private static void fieldLamps(GameTestHelper helper, BlockPos geode, BlockPos cave, BlockPos coast, ItemStack sand, Set<ChunkPos> mines) {
        ServerLevel level = helper.getLevel();
        Patient miner = new Patient(level, "BrookMiner");
        BlockPos yard = new BlockPos(513, 196, 513);
        ItemStack moss = mineVein(miner, geode, Blocks.MOSS_BLOCK, Items.IRON_HOE, Items.MOSS_BLOCK, 5);
        ItemStack calcite = mineVein(miner, geode, Blocks.CALCITE, Items.IRON_PICKAXE, Items.CALCITE, 3);
        ArrayList<ItemStack> crystals = new ArrayList<>();
        BlockPos mother = geode.above();
        RandomSource random = RandomSource.create(374119);
        for (int n = 0; n < 26; n++) {
            for (int step = 0; step < 1024 && !level.getBlockState(geode).is(Blocks.AMETHYST_CLUSTER); step++)
                level.getBlockState(mother).randomTick(level, mother, random);
            ItemStack cluster = fieldDrop(miner, geode, Items.IRON_PICKAXE, Items.AMETHYST_SHARD);
            crystals.add(cluster);
        }
        ItemStack gems = portion(crystals, 21);
        ItemStack clay = mineVein(miner, cave, Blocks.CLAY, Items.IRON_SHOVEL, Items.CLAY_BALL, 63);
        ItemStack extra = mineVein(miner, cave, Blocks.CLAY, Items.IRON_SHOVEL, Items.CLAY_BALL, 55);
        ItemStack logs = mineVein(miner, geode, Blocks.JUNGLE_LOG, Items.IRON_AXE, Items.JUNGLE_LOG, 61);
        ItemStack wood = logs.split(1);
        BlockPos bank = new BlockPos(-12304, 0, -12160);
        ItemStack gold = mineVein(miner, cave, Blocks.DEEPSLATE_GOLD_ORE, Items.IRON_PICKAXE, Items.RAW_GOLD, 9);
        gold.grow(mineVein(miner, bank, Blocks.DEEPSLATE_GOLD_ORE, Items.IRON_PICKAXE, Items.RAW_GOLD, 9).getCount());
        ItemStack lapis = mineVein(miner, bank, Blocks.DEEPSLATE_LAPIS_ORE, Items.IRON_PICKAXE, Items.LAPIS_LAZULI, 45);
        ItemStack diamonds = mineVein(miner, geode, Blocks.DEEPSLATE_DIAMOND_ORE, Items.IRON_PICKAXE, Items.DIAMOND, 29);
        ItemStack timber = mineVein(miner, bank, Blocks.JUNGLE_LOG, Items.IRON_AXE, Items.JUNGLE_LOG, 58);
        ItemStack clayBatch = mineVein(miner, cave, Blocks.CLAY, Items.IRON_SHOVEL, Items.CLAY_BALL, 63);
        ItemStack copper = mineVein(miner, cave, Blocks.COPPER_ORE, Items.IRON_PICKAXE, Items.RAW_COPPER, 60);
        ItemStack moreClay = mineVein(miner, cave, Blocks.CLAY, Items.IRON_SHOVEL, Items.CLAY_BALL, 64);
        ItemStack moreCopper = mineVein(miner, cave, Blocks.COPPER_ORE, Items.IRON_PICKAXE, Items.RAW_COPPER, 56);
        ItemStack iron = mineVein(miner, geode, Blocks.IRON_ORE, Items.IRON_PICKAXE, Items.RAW_IRON, 61);
        ItemStack stone = mineVein(miner, cave, Blocks.STONE, Items.IRON_PICKAXE, Items.COBBLESTONE, 14);
        ItemStack tuff = mineVein(miner, cave, Blocks.TUFF, Items.IRON_PICKAXE, Items.TUFF, 4);
        ItemStack andesite = mineVein(miner, cave, Blocks.ANDESITE, Items.IRON_PICKAXE, Items.ANDESITE, 4);
        ItemStack polished = square(level, andesite);
        ItemStack dust = mineVein(miner, cave, Blocks.DEEPSLATE_REDSTONE_ORE, Items.IRON_PICKAXE, Items.REDSTONE, 27);
        ItemStack blocks = square(level, extra);
        blocks.grow(square(level, extra).getCount());
        blocks.grow(square(level, moreClay).getCount());
        blocks.grow(square(level, moreClay).getCount());
        ItemStack slate = mineVein(miner, cave, Blocks.DEEPSLATE, Items.IRON_PICKAXE, Items.COBBLED_DEEPSLATE, 4);
        ItemStack coal = mineVein(miner, cave, Blocks.COAL_ORE, Items.IRON_PICKAXE, Items.COAL, 2);
        BlockPos dripSite = new BlockPos(-12320, 0, -12112);
        ChunkPos dripChunk = level.getChunkAt(dripSite).getPos();
        level.setChunkForced(dripChunk.x(), dripChunk.z(), true);
        ServerLevel nether = level.getServer().getLevel(Level.NETHER);
        Set<ChunkPos> sites = netherSites(nether);
        BlockPos monument = level.findNearestMapStructure(StructureTags.ON_OCEAN_EXPLORER_MAPS, coast, 100, false);
        check(monument != null, "ocean monument");
        System.out.println("FIELD_MONUMENT " + monument);
        ChunkPos reef = level.getChunkAt(monument).getPos();
        level.setChunkForced(reef.x(), reef.z(), true);
        Holder.Reference<Structure> cityType = level.registryAccess().lookupOrThrow(Registries.STRUCTURE)
                .getOrThrow(BuiltinStructures.ANCIENT_CITY);
        Pair<BlockPos, Holder<Structure>> city = level.getChunkSource().getGenerator().findNearestMapStructure(level,
                HolderSet.direct(cityType), coast, 100, false);
        check(city != null, "ancient city");
        ChunkPos ruins = level.getChunkAt(city.getFirst()).getPos();
        level.setChunkForced(ruins.x(), ruins.z(), true);
        ServerLevel end = level.getServer().getLevel(Level.END);
        Holder.Reference<Structure> towerType = end.registryAccess().lookupOrThrow(Registries.STRUCTURE)
                .getOrThrow(BuiltinStructures.END_CITY);
        Pair<BlockPos, Holder<Structure>> tower = end.getChunkSource().getGenerator().findNearestMapStructure(end,
                HolderSet.direct(towerType), new BlockPos(1600, 80, 0), 100, false);
        check(tower != null, "end city");
        ChunkPos spire = end.getChunkAt(tower.getFirst()).getPos();
        // Seed 374119: ship bow and treasure room relative to the city start.
        BlockPos bow = tower.getFirst().offset(3, 127, -65);
        BlockPos room = tower.getFirst().south(32);
        List<ChunkPos> cityChunks = List.of(spire, end.getChunkAt(bow).getPos(), end.getChunkAt(room).getPos());
        for (ChunkPos chunk : cityChunks) end.setChunkForced(chunk.x(), chunk.z(), true);
        System.out.println("FIELD_TOWER " + tower.getFirst());
        end.getChunk(0, 0);
        end.setChunkForced(0, 0, true);
        System.out.println("FIELD_CITY " + city.getFirst());
        BlockPos fort = level.findNearestMapStructure(StructureTags.EYE_OF_ENDER_LOCATED, coast, 100, false);
        check(fort != null, "stronghold");
        BlockPos library = level.structureManager().startsForStructure(level.getChunkAt(fort).getPos(), s -> true)
                .stream().flatMap(start -> start.getPieces().stream())
                .filter(StrongholdPieces.Library.class::isInstance)
                .findFirst().orElseThrow().getBoundingBox().getCenter();
        System.out.println("FIELD_LIBRARY " + library);
        ChunkPos shelves = level.getChunkAt(library).getPos();
        level.setChunkForced(shelves.x(), shelves.z(), true);
        // Only the four chunks that yielded ice, emerald ore and a bell in seed 374119.
        List<ChunkPos> mountain = List.of(level.getChunk(-207, 82).getPos(), level.getChunk(-207, 83).getPos(), level.getChunk(-207, 84).getPos());
        List<ChunkPos> plaza = List.of(level.getChunk(-190, 120).getPos());
        // Natural ruined portals located in the seed's structure starts.
        List<BlockPos> glassSites = List.of(new BlockPos(-3167, 107, 1444), new BlockPos(-3169, 107, 1445),
                new BlockPos(-3169, 108, 1447), new BlockPos(-444, 39, 876), new BlockPos(2898, 63, 737),
                new BlockPos(2898, 63, 739), new BlockPos(2898, 65, 740));
        List<ChunkPos> oreChunks = List.of(level.getChunkAt(coast).getPos(), level.getChunkAt(bank).getPos(), level.getChunkAt(cave.south(16)).getPos(), level.getChunkAt(bank.east(16)).getPos());
        List<ChunkPos> glassChunks = glassSites.stream().map(p -> level.getChunkAt(p).getPos()).distinct().toList();
        for (ChunkPos chunk : glassChunks) level.setChunkForced(chunk.x(), chunk.z(), true);
        for (List<ChunkPos> sitesHere : List.of(mountain, plaza, oreChunks))
            for (ChunkPos site : sitesHere) level.setChunkForced(site.x(), site.z(), true);
        ItemStack extraFuel = mineVein(miner, bank, Blocks.COAL_ORE, Items.IRON_PICKAXE, Items.COAL, 62);
        ItemStack firewood = mineVein(miner, bank, Blocks.JUNGLE_LOG, Items.IRON_AXE, Items.JUNGLE_LOG, 36);
        ItemStack finalClay = mineVein(miner, cave, Blocks.CLAY, Items.IRON_SHOVEL, Items.CLAY_BALL, 58);
        ItemStack finalIron = mineVein(miner, bank, Blocks.IRON_ORE, Items.IRON_PICKAXE, Items.RAW_IRON, 50);
        gold.grow(mineVein(miner, cave.south(16), Blocks.DEEPSLATE_GOLD_ORE, Items.IRON_PICKAXE, Items.RAW_GOLD, 18).getCount());
        ArrayList<FurnaceBlockEntity> ovens = new ArrayList<>();
        ItemStack fuel = mineVein(miner, cave, Blocks.COAL_ORE, Items.IRON_PICKAXE, Items.COAL, 63);
        ItemStack reserve = mineVein(miner, geode, Blocks.COAL_ORE, Items.IRON_PICKAXE, Items.COAL, 63);
        ArrayList<ItemStack> fuels = new ArrayList<>(List.of(fuel.split(61), reserve, extraFuel,
                mineVein(miner, cave.south(16), Blocks.COAL_ORE, Items.IRON_PICKAXE, Items.COAL, 60), mineVein(miner, cave, Blocks.COAL_ORE, Items.IRON_PICKAXE, Items.COAL, 32)));
        fieldKilns(level, yard, ovens, fuels, 4, clay, extra, logs, copper, iron, stone, sand, blocks, slate, timber,
                clayBatch, gold, moreClay, moreCopper, firewood, finalClay, finalIron,
                mineVein(miner, cave, Blocks.CLAY, Items.IRON_SHOVEL, Items.CLAY_BALL, 24),
                mineVein(miner, cave, Blocks.COPPER_ORE, Items.IRON_PICKAXE, Items.RAW_COPPER, 8),
                mineVein(miner, cave.south(16), Blocks.IRON_ORE, Items.IRON_PICKAXE, Items.RAW_IRON, 14));
        ItemStack wheat = fieldWheat(miner, geode, yard.above(2));
        helper.runAfterDelay(160, () -> {
            HashMap<Item, ItemStack> supplies = new HashMap<>();
            try {
                supplies.put(Items.PACKED_ICE, uplandDrop(miner, mountain, Blocks.PACKED_ICE, Items.PACKED_ICE, 28));
                supplies.put(Items.EMERALD, uplandDrop(miner, mountain, Blocks.EMERALD_ORE, Items.EMERALD, 9));
                supplies.put(Items.BELL, uplandDrop(miner, plaza, Blocks.BELL, Items.BELL, 1));
                for (BlockPos pos : glassSites)
                    supplies.merge(Items.CRYING_OBSIDIAN, fieldDrop(miner, pos, Items.DIAMOND_PICKAXE, Items.CRYING_OBSIDIAN),
                            (x, y) -> {
                                x.grow(y.getCount());
                                return x;
                            });
                supplies.put(Items.OBSIDIAN, mineVein(miner, cave.south(16), Blocks.OBSIDIAN, Items.DIAMOND_PICKAXE, Items.OBSIDIAN, 10));
                supplies.put(Items.BOOKSHELF, mineVein(miner, library, Blocks.BOOKSHELF, Items.IRON_AXE, Items.BOOKSHELF, 4));
                supplies.put(Items.BOOK, mineVein(miner, library, Blocks.BOOKSHELF, Items.IRON_AXE, Items.BOOK, 1));
                supplies.put(Items.POINTED_DRIPSTONE, mineVein(miner, dripSite, Blocks.POINTED_DRIPSTONE, Items.IRON_PICKAXE, Items.POINTED_DRIPSTONE, 20));
                for (Block block : List.of(Blocks.PRISMARINE, Blocks.DARK_PRISMARINE))
                    supplies.put(block.asItem(), mineVein(miner, monument, block, Items.IRON_PICKAXE, block.asItem(), 5));
                supplies.put(Items.SEA_LANTERN, mineVein(miner, monument, Blocks.SEA_LANTERN, Items.IRON_PICKAXE, Items.SEA_LANTERN, 4));
                supplies.put(Items.SCULK, mineVein(miner, city.getFirst(), Blocks.SCULK, Items.IRON_HOE, Items.SCULK, 4));
                supplies.put(Items.END_STONE, mineVein(new Patient(end, "EndMiner"), BlockPos.ZERO,
                        Blocks.END_STONE, Items.IRON_PICKAXE, Items.END_STONE, 9));
                Patient scout = new Patient(end, "EndScout");
                check(end.getBlockState(bow).is(Blocks.DRAGON_WALL_HEAD), "ship bow " + bow);
                supplies.put(Items.DRAGON_HEAD, fieldDrop(scout, bow, Items.IRON_AXE, Items.DRAGON_HEAD));
                supplies.put(Items.ENDER_CHEST, mineVein(scout, room, Blocks.ENDER_CHEST, Items.DIAMOND_PICKAXE, Items.ENDER_CHEST, 1));
                supplies.put(Items.PURPUR_BLOCK, mineVein(scout, tower.getFirst(), Blocks.PURPUR_BLOCK, Items.IRON_PICKAXE, Items.PURPUR_BLOCK, 3));
                supplies.put(Items.END_ROD, mineVein(scout, tower.getFirst(),
                        Blocks.END_ROD, Items.IRON_PICKAXE, Items.END_ROD, 3));
                Patient traveler = new Patient(nether, "DeepMiner");
                supplies.put(Items.CONDUIT, fieldConduit(level, miner, new BlockPos(-2036, 58, 896)));
                ItemStack bullion = mineVein(miner, bank.east(16), Blocks.DEEPSLATE_GOLD_ORE, Items.IRON_PICKAXE, Items.RAW_GOLD, 30);
                bullion.grow(mineVein(miner, dripSite, Blocks.DEEPSLATE_GOLD_ORE, Items.IRON_PICKAXE, Items.RAW_GOLD, 15).getCount());
                fieldKilns(level, yard, ovens, fuels, 3, bullion,
                        netherDrops(traveler, mines, Blocks.ANCIENT_DEBRIS, Items.ANCIENT_DEBRIS, 36),
                        mineVein(miner, bank, Blocks.JUNGLE_LOG, Items.IRON_AXE, Items.JUNGLE_LOG, 40),
                        mineVein(miner, cave.south(16), Blocks.IRON_ORE, Items.IRON_PICKAXE, Items.RAW_IRON, 28));
                supplies.put(Items.SHROOMLIGHT, netherDrops(traveler, sites, Blocks.SHROOMLIGHT, Items.SHROOMLIGHT, 1));
                for (Map.Entry<Block, Integer> need : Map.of(Blocks.MAGMA_BLOCK, 5, Blocks.SOUL_SOIL, 7, Blocks.GLOWSTONE, 24,
                        Blocks.NETHER_QUARTZ_ORE, 20, Blocks.BASALT, 1, Blocks.BLACKSTONE, 1).entrySet()) {
                    Block block = need.getKey();
                    Item item = block == Blocks.GLOWSTONE ? Items.GLOWSTONE_DUST : block == Blocks.NETHER_QUARTZ_ORE ? Items.QUARTZ : block.asItem();
                    supplies.put(item, netherDrops(traveler, sites, block, item, need.getValue()));
                }
            } finally {
                for (List<ChunkPos> sitesHere : List.of(mountain, plaza, oreChunks))
                    for (ChunkPos site : sitesHere) level.setChunkForced(site.x(), site.z(), false);
                level.setChunkForced(shelves.x(), shelves.z(), false);
                level.setChunkForced(reef.x(), reef.z(), false);
                level.setChunkForced(ruins.x(), ruins.z(), false);
                end.setChunkForced(0, 0, false);
                for (ChunkPos chunk : cityChunks) end.setChunkForced(chunk.x(), chunk.z(), false);
                for (ChunkPos chunk : glassChunks) level.setChunkForced(chunk.x(), chunk.z(), false);
                for (ChunkPos mine : mines) nether.setChunkForced(mine.x(), mine.z(), false);
                for (ChunkPos site : sites) nether.setChunkForced(site.x(), site.z(), false);
                level.setChunkForced(dripChunk.x(), dripChunk.z(), false);
            }
            fieldWither(helper, yard.offset(6, 100, 6), supplies);
            helper.runAfterDelay(680, () -> {
                ArrayList<ItemStack> goldBars = new ArrayList<>();
                ArrayList<ItemStack> ironBars = new ArrayList<>();
                ArrayList<ItemStack> smelted = new ArrayList<>();
                HashMap<Item, ItemStack> stock = new HashMap<>();
                ArrayList<ItemStack> bricks = new ArrayList<>();
                ArrayList<ItemStack> charcoal = new ArrayList<>();
                ArrayList<ItemStack> foundations = new ArrayList<>();
                for (FurnaceBlockEntity oven : ovens) {
                    ItemStack out = oven.removeItemNoUpdate(2);
                    check(!out.isEmpty(), "cold oven " + oven.getBlockPos());
                    if (out.is(Items.GOLD_INGOT)) {
                        goldBars.add(out);
                        continue;
                    }
                    if (out.is(Items.IRON_INGOT)) {
                        ironBars.add(out);
                        continue;
                    }
                    if (out.is(Items.COPPER_INGOT)) {
                        smelted.add(out);
                        continue;
                    }
                    if (out.is(Items.CHARCOAL)) {
                        charcoal.add(out);
                        continue;
                    }
                    if (out.is(Items.BRICK)) {
                        if (foundations.size() < 5) foundations.add(square(level, out));
                        else bricks.add(out);
                        continue;
                    }
                    stock.merge(out.getItem(), out, (a, b) -> {
                        a.grow(b.getCount());
                        return a;
                    });
                }
                ItemStack planks = fieldCraft(level, 1, wood);
                ItemStack sticks = fieldCraft(level, 1, planks.split(1), planks.split(1));
                ItemStack torches = fieldCraft(level, 1, fuel.split(1), sticks.split(1));
                torches.grow(fieldCraft(level, 1, fuel.split(1), sticks.split(1)).getCount());
                ItemStack ingots = portion(ironBars, 61);
                ItemStack bucket = fieldCraft(level, 3, ingots.split(1), ItemStack.EMPTY, ingots.split(1), ItemStack.EMPTY, ingots.split(1), ItemStack.EMPTY);
                check(bucket.is(Items.BUCKET), "brook bucket");
                ItemStack metal = portion(smelted, 30);
                ItemStack brick = portion(bricks, 63);
                ItemStack fuelStack = portion(charcoal, 42);
                ArrayList<Runnable> relights = new ArrayList<>();
                int index = 0;
                for (int id : new int[]{4, 5, 6, 7, 8, 9, 10, 12, 14, 15, 16, 17, 18, 19, 20}) {
                    ItemStack base = id <= 5 ? stock.get(Items.STONE).split(1) : id <= 10 ?
                            foundations.get(id - 6) :
                            id <= 15 ? calcite.split(1) : moss.split(1);
                    ItemStack source = switch (id % 5) {
                        case 1 -> torches.split(1);
                        case 2 -> surround(level, fieldCraft(level, 1, ingots.split(1)), torches.split(1));
                        case 3 -> stock.get(Items.GLASS).split(1);
                        case 4 -> bucket;
                        default -> surround(level, wheat, wheat.split(1));
                    };
                    BlockPos at = yard.offset(index % 3 * 5, 6, index / 3 * 3);
                    ItemStack lamp = fieldLamp(level, brick, metal, gems);
                    relights.add(fieldDraw(level, at, "brook_" + id, base, source, lamp, fuelStack.split(2), coast));
                    index++;
                }

                int row = 0;
                for (int id : new int[]{6, 7, 11, 12, 16, 17}) {
                    ItemStack base = (id < 10 ? tuff : id < 15 ? polished : stock.get(Items.TERRACOTTA)).split(1);
                    ItemStack source = id % 5 == 1 ? surround(level, dust, dust.split(1)) :
                            fieldCraft(level, 1, metal.split(1), metal.split(1), metal.split(1));
                    BlockPos at = yard.offset(row % 3 * 5, 10, row / 3 * 3);
                    relights.add(fieldDraw(level, at, "ridge_" + id, base, source, fieldLamp(level, brick, metal, gems),
                            fuelStack.split(2), coast));
                    row++;
                }
                check(brick.isEmpty() && fuelStack.isEmpty(), "first lamp batch");
                ItemStack soil = supplies.get(Items.SOUL_SOIL);
                ItemStack magma = supplies.get(Items.MAGMA_BLOCK);
                ItemStack quartz = supplies.get(Items.QUARTZ);
                ItemStack nuggets = fieldCraft(level, 1, ingots.split(1));
                for (int n = 0; n < 5; n++) nuggets.grow(fieldCraft(level, 1, ingots.split(1)).getCount());
                ItemStack soul = fieldCraft(level, 1, coal.split(1), sticks.split(1), soil.split(1));
                soul.grow(fieldCraft(level, 1, coal.split(1), sticks.split(1), soil.split(1)).getCount());
                check(metal.isEmpty(), "first copper batch");
                metal = portion(smelted, 64);
                ItemStack ice = supplies.get(Items.PACKED_ICE);
                ItemStack emeralds = supplies.get(Items.EMERALD);
                supplies.put(Items.EMERALD_BLOCK, surround(level, emeralds, emeralds.split(1)));
                ItemStack laterGems = portion(crystals, 64);
                ItemStack blackGlass = supplies.get(Items.OBSIDIAN);
                ItemStack table = fieldCraft(level, 3, ItemStack.EMPTY, supplies.get(Items.BOOK), ItemStack.EMPTY,
                        diamonds.split(1), blackGlass.split(1), diamonds.split(1),
                        blackGlass.split(1), blackGlass.split(1), blackGlass.split(1));
                check(table.is(Items.ENCHANTING_TABLE), "enchanting table");
                supplies.put(Items.ENCHANTING_TABLE, table);
                ItemStack masonry = ItemStack.EMPTY;
                for (int i = 0; i < 3; i++) {
                    ItemStack batch = square(level, stock.get(Items.STONE));
                    if (i == 0) masonry = batch;
                    else masonry.grow(batch.getCount());
                }
                ItemStack carved = ItemStack.EMPTY;
                for (int i = 0; i < 3; i++) {
                    ItemStack slabs = fieldCraft(level, 3, masonry.split(1), masonry.split(1), masonry.split(1));
                    while (!slabs.isEmpty()) {
                        ItemStack cut = fieldCraft(level, 1, slabs.split(1), slabs.split(1));
                        if (carved.isEmpty()) carved = cut;
                        else carved.grow(cut.getCount());
                    }
                }
                ItemStack compassStone = surround(level, carved, portion(ironBars, 1));
                check(compassStone.is(Items.LODESTONE), "lodestone");
                supplies.put(Items.LODESTONE, compassStone);
                ItemStack scraps = stock.get(Items.NETHERITE_SCRAP);
                ArrayList<ItemStack> alloy = new ArrayList<>();
                for (int i = 0; i < 9; i++)
                    alloy.add(fieldCraft(level, 3, scraps.split(1), scraps.split(1), scraps.split(1),
                            scraps.split(1), portion(goldBars, 1), portion(goldBars, 1), portion(goldBars, 1), portion(goldBars, 1), ItemStack.EMPTY));
                ItemStack bars = portion(alloy, 9);
                supplies.put(Items.NETHERITE_BLOCK, surround(level, bars, bars.split(1)));
                ItemStack yellow = portion(goldBars, 45);
                ItemStack glass = supplies.get(Items.CRYING_OBSIDIAN);
                ItemStack glow = supplies.get(Items.GLOWSTONE_DUST);
                supplies.put(Items.RESPAWN_ANCHOR, fieldCraft(level, 3, glass.split(1), glass.split(1), glass.split(1),
                        square(level, glow), square(level, glow), square(level, glow), glass.split(1), glass.split(1), glass.split(1)));
                check(supplies.get(Items.RESPAWN_ANCHOR).is(Items.RESPAWN_ANCHOR)
                        && supplies.get(Items.NETHERITE_BLOCK).is(Items.NETHERITE_BLOCK), "anchor and netherite");
                BlockPos boundary = new BlockPos(513, 212, 545);
                ChunkPos edge = level.getChunkAt(boundary).getPos();
                ItemStack endBricks = square(level, supplies.get(Items.END_STONE));
                ItemStack beaconGlass = stock.get(Items.GLASS);
                ItemStack beacon = fieldCraft(level, 3, beaconGlass.split(1), beaconGlass.split(1), beaconGlass.split(1),
                        beaconGlass.split(1), supplies.get(Items.NETHER_STAR), beaconGlass.split(1),
                        blackGlass.split(1), blackGlass.split(1), blackGlass.split(1));
                check(beacon.is(Items.BEACON), "field beacon");
                supplies.put(Items.BEACON, beacon);
                supplies.put(Items.HONEYCOMB_BLOCK, fieldComb(level, yard.offset(6, 65, 6)));
                HashMap<String, ItemStack> recovered = new HashMap<>();
                List<String> ids = List.of("tide", "marrow", "rain", "ember_lotus", "abyss_2", "abyss_4", "abyss_6", "abyss_7", "abyss_9",
                        "abyss_11", "abyss_12", "abyss_14", "abyss_16", "abyss_17", "abyss_19",
                        "abyss_3", "abyss_8", "abyss_13", "abyss_18", "star_sand", "astral_6", "astral_7", "astral_11", "astral_12",
                        "origin_1", "origin_5", "origin_6", "origin_10", "origin_16", "origin_20",
                        "ridge_3", "ridge_8", "ridge_13", "ridge_18", "abyss_5", "abyss_10", "abyss_15", "abyss_20",
                        "frost_marrow", "origin_11", "origin_15", "cicada", "ridge_5", "ridge_10", "ridge_15", "ridge_20",
                        "astral_4", "astral_5", "astral_9", "astral_10", "astral_14", "astral_15",
                        "astral_16", "astral_17", "astral_19", "astral_20",
                        "astral_3", "astral_8", "astral_13", "astral_18", "origin_4", "origin_9", "origin_14", "origin_19",
                        "origin_3", "origin_8", "origin_13", "origin_18",
                        "origin_2", "origin_7", "origin_12", "origin_17", "ridge_4", "ridge_9", "ridge_14", "ridge_19");
                for (int n = 0; n < ids.size(); n++) {
                    String key = ids.get(n);
                    ItemStack base = switch (key) {
                        case "origin_3", "origin_8", "origin_13", "origin_18", "origin_2", "origin_7", "origin_12",
                             "origin_17",
                             "ridge_4", "ridge_9", "ridge_14", "ridge_19" -> recovered.remove(key);
                        case "tide" -> magma.split(1);
                        case "marrow" -> supplies.get(Items.BASALT);
                        case "rain" -> supplies.get(Items.BLACKSTONE);
                        case "ember_lotus" -> soil.split(1);
                        case "cicada" -> square(level, portion(crystals, 4));
                        case "frost_marrow" -> ice.split(1);
                        case "origin_14", "origin_11", "origin_15" -> surround(level, ice, ice.split(1));
                        case "ridge_3", "ridge_5" -> surround(level, metal, metal.split(1));
                        case "ridge_8", "ridge_10" -> tuff.split(1);
                        case "ridge_13", "ridge_15" -> polished.split(1);
                        case "ridge_18", "ridge_20" -> stock.get(Items.TERRACOTTA).split(1);
                        case "origin_4", "origin_1", "origin_5" -> supplies.get(Items.PURPUR_BLOCK).split(1);
                        case "origin_9", "origin_6", "origin_10" -> endBricks.split(1);
                        case "origin_19", "origin_16", "origin_20" -> surround(level, diamonds, diamonds.split(1));
                        case "astral_3", "astral_4", "astral_5" -> blackGlass.split(1);
                        case "astral_18", "astral_16", "astral_17", "astral_19", "astral_20" ->
                                supplies.get(Items.CRYING_OBSIDIAN);
                        case "astral_8", "astral_6", "astral_7", "astral_9", "astral_10" ->
                                surround(level, yellow, yellow.split(1));
                        case "astral_13", "astral_11", "astral_12", "astral_14", "astral_15" ->
                                surround(level, lapis, lapis.split(1));
                        case "star_sand" -> supplies.get(Items.END_STONE);
                        case "abyss_2", "abyss_3", "abyss_4", "abyss_5" -> stock.get(Items.DEEPSLATE).split(1);
                        case "abyss_11", "abyss_12", "abyss_13", "abyss_14", "abyss_15" ->
                                supplies.get(Items.PRISMARINE).split(1);
                        case "abyss_16", "abyss_17", "abyss_18", "abyss_19", "abyss_20" ->
                                supplies.get(Items.DARK_PRISMARINE).split(1);
                        default -> square(level, quartz);
                    };
                    ItemStack source = switch (key) {
                        case "astral_3", "astral_8", "astral_13", "astral_18" -> supplies.get(Items.RESPAWN_ANCHOR);
                        case "origin_4", "origin_9", "origin_14", "origin_19" -> supplies.get(Items.NETHERITE_BLOCK);
                        case "cicada" -> supplies.get(Items.BELL);
                        case "ridge_5", "ridge_10", "ridge_15", "ridge_20" -> supplies.get(Items.EMERALD_BLOCK);
                        case "ridge_3", "ridge_8", "ridge_13", "ridge_18" -> supplies.get(Items.BOOKSHELF).split(1);
                        case "abyss_5", "abyss_10", "abyss_15", "abyss_20" -> supplies.get(Items.ENCHANTING_TABLE);
                        case "origin_1", "origin_6", "origin_11", "origin_16" -> supplies.get(Items.DRAGON_HEAD);
                        case "origin_5", "origin_10", "origin_15", "origin_20" -> supplies.get(Items.ENDER_CHEST);
                        case "astral_4", "astral_9", "astral_14", "astral_19" -> supplies.get(Items.LODESTONE);
                        case "astral_5", "astral_10", "astral_15", "astral_20" -> supplies.get(Items.SHROOMLIGHT);
                        case "star_sand", "astral_6", "astral_11", "astral_16" ->
                                supplies.get(Items.SEA_LANTERN).split(1);
                        case "astral_7", "astral_12", "astral_17" -> supplies.get(Items.END_ROD).split(1);
                        case "abyss_3", "abyss_8", "abyss_13", "abyss_18" -> supplies.get(Items.SCULK).split(1);
                        case "origin_3", "origin_8", "origin_13", "origin_18" -> supplies.get(Items.CONDUIT);
                        case "origin_2", "origin_7", "origin_12", "origin_17" -> supplies.get(Items.BEACON);
                        case "ridge_4", "ridge_9", "ridge_14", "ridge_19" -> supplies.get(Items.HONEYCOMB_BLOCK);
                        case "tide" -> bucket;
                        case "marrow", "rain" -> fillBucket(miner, cave, bucket, Blocks.LAVA);
                        case "abyss_4", "abyss_9", "abyss_14", "abyss_19" -> magma.split(1);
                        case "abyss_6", "abyss_11", "abyss_16" -> square(level, supplies.get(Items.GLOWSTONE_DUST));
                        default -> surround(level, nuggets, soul.split(1));
                    };
                    if (laterGems.isEmpty()) laterGems = portion(crystals, 12);
                    if (metal.isEmpty()) metal = portion(smelted, 30);
                    BlockPos at = key.equals("origin_1") ? boundary : yard.offset(n % 3 * 5, n >= 72 ? 56 : n >= 48 ? 50 : 16 + n / 24 * 6, n / 3 % 8 * 4);
                    Patient player = new Patient(level, "Draw" + key);
                    ItemStack charge = portion(charcoal, 2);
                    placeLamp(player, at, base, fieldLamp(level, portion(bricks, 3), metal, laterGems), source, coast);
                    if (Flame.lookupOrThrow(level.registryAccess(), Identifier.parse("cofire:" + key)).moisture()) {
                        if (ingots.isEmpty()) ingots = portion(ironBars, 7);
                        ItemStack pot = fieldCraft(level, 3, ingots.split(1), ItemStack.EMPTY, ingots.split(1),
                                ingots.split(1), ItemStack.EMPTY, ingots.split(1), ingots.split(1), ingots.split(1), ingots.split(1));
                        check(pot.is(Items.CAULDRON), "rain cauldron");
                        player.setItemInHand(MAIN_HAND, charge);
                        click(player, at);
                        check(charge.getCount() == 2 && player.saw("cofire.flame.lamp.dry"), "dry " + key + " " + at + " " + level.getBlockState(at) + " " + player.messages);
                        BlockPos rim = at.north();
                        level.setBlockAndUpdate(rim.below(), Blocks.STONE.defaultBlockState());
                        player.setItemInHand(MAIN_HAND, pot);
                        click(player, rim.below());
                        ItemStack water = fillBucket(miner, coast, bucket, Blocks.WATER);
                        player.setItemInHand(MAIN_HAND, water);
                        click(player, rim);
                        level.setBlockAndUpdate(rim.above(2), Blocks.STONE.defaultBlockState());
                        player.setItemInHand(MAIN_HAND, supplies.get(Items.POINTED_DRIPSTONE).split(1));
                        player.gameMode.useItemOn(player, level, player.getMainHandItem(), MAIN_HAND,
                                new BlockHitResult(rim.above(2).getBottomCenter(), Direction.DOWN, rim.above(2), false));
                        check(level.getBlockState(rim.above()).is(Blocks.POINTED_DRIPSTONE), "dripstone " + key);
                        System.out.println("FIELD_MOIST " + level.getBlockState(rim) + " " + level.getBlockState(rim.above()));
                    }
                    relights.add(draw(player, at, key, charge));
                    if (List.of("origin_4", "origin_9", "origin_14", "origin_19", "origin_3", "origin_8", "origin_13", "origin_18",
                            "ridge_5", "ridge_10", "ridge_15", "ridge_20").contains(key)) {
                        Item item = level.getBlockState(at.below()).getBlock().asItem();
                        int suffix = key.indexOf('_') + 1;
                        recovered.put(key.substring(0, suffix) + (Integer.parseInt(key.substring(suffix)) - 1), fieldDrop(miner, at.below(), Items.DIAMOND_PICKAXE, item));
                    }
                    if (level.getBlockState(at.below()).is(Blocks.CRYING_OBSIDIAN))
                        supplies.put(Items.CRYING_OBSIDIAN, fieldDrop(miner, at.below(), Items.DIAMOND_PICKAXE, Items.CRYING_OBSIDIAN));
                    if (key.startsWith("origin_") || level.getBlockState(at.east()).is(Blocks.HONEYCOMB_BLOCK) || level.getBlockState(at.east()).is(Blocks.RESPAWN_ANCHOR) || level.getBlockState(at.east()).is(Blocks.LODESTONE)
                            || level.getBlockState(at.east()).is(Blocks.SHROOMLIGHT) || level.getBlockState(at.east()).is(Blocks.EMERALD_BLOCK) || level.getBlockState(at.east()).is(Blocks.ENCHANTING_TABLE)) {
                        Item item = level.getBlockState(at.east()).getBlock().asItem();
                        supplies.put(item, fieldDrop(miner, at.east(), Items.DIAMOND_PICKAXE, item));
                    }
                }
                check(smelted.isEmpty() && bricks.isEmpty() && metal.isEmpty() && dust.isEmpty() && charcoal.isEmpty(),
                        "unspent field supplies");
                check(recovered.isEmpty() && relights.size() == 97, "field batch");
                helper.runAfterDelay(125, () -> {
                    Block lamp = level.getBlockState(boundary).getBlock();
                    System.out.println("FIELD_EDGE ticking=" + level.shouldTickBlocksAt(edge.pack())
                            + " pending=" + level.getBlockTicks().hasScheduledTick(boundary, lamp));
                    level.setChunkForced(edge.x(), edge.z(), true);
                });
                helper.runAfterDelay(265, () -> {
                    try {
                        relights.forEach(Runnable::run);
                    } finally {
                        level.setChunkForced(edge.x(), edge.z(), false);
                    }
                });
            });
        });
    }

    private static ItemStack square(ServerLevel level, ItemStack stack) {
        return fieldCraft(level, 2, stack.split(1), stack.split(1), stack.split(1), stack.split(1));
    }

    private static Runnable fieldDraw(ServerLevel level, BlockPos at, String key, ItemStack base, ItemStack source,
                                      ItemStack lamp, ItemStack fuel, BlockPos coast) {
        Patient p = new Patient(level, "Draw" + key);
        placeLamp(p, at, base, lamp, source, coast);
        return draw(p, at, key, fuel);
    }

    private static ItemStack fillBucket(Patient p, BlockPos near, ItemStack bucket, Block fluid) {
        ServerLevel level = p.level();
        BlockPos corner = level.getChunkAt(near).getPos().getWorldPosition();
        p.setItemInHand(MAIN_HAND, bucket);
        int y = fluid == Blocks.WATER ? 62 : -62;
        for (BlockPos water : BlockPos.betweenClosed(corner.atY(y), corner.offset(15, 64, 15))) {
            BlockState state = level.getBlockState(water);
            if (!state.is(fluid) || !state.getFluidState().isSource()) continue;
            p.setPos(water.above().getBottomCenter());
            ItemStack full = ((LiquidBlock) fluid).pickupBlock(p, level, water.immutable(), state);
            check(full.is(fluid == Blocks.WATER ? Items.WATER_BUCKET : Items.LAVA_BUCKET), "field bucket");
            System.out.println("FIELD_BUCKET " + full + " " + water);
            return full;
        }
        throw new IllegalStateException("missing source " + fluid);
    }

    private static void placeLamp(Patient p, BlockPos at, ItemStack base, ItemStack lamp, ItemStack source, BlockPos coast) {
        ServerLevel level = p.level();
        p.setPos(at.south(2).getBottomCenter());
        level.setBlockAndUpdate(at.below(2), Blocks.STONE.defaultBlockState());
        p.setItemInHand(MAIN_HAND, base);
        click(p, at.below(2));
        p.setItemInHand(MAIN_HAND, lamp);
        click(p, at.below());
        BlockPos basin = at.east();
        level.setBlockAndUpdate(basin.below(), Blocks.STONE.defaultBlockState());
        if (source.is(Items.BUCKET) || source.is(Items.LAVA_BUCKET)) {
            for (Direction dir : Direction.Plane.HORIZONTAL)
                if (dir != Direction.WEST)
                    level.setBlockAndUpdate(basin.relative(dir), Blocks.STONE.defaultBlockState());
            ItemStack full = source.is(Items.BUCKET) ? fillBucket(p, coast, source, Blocks.WATER) : source;
            p.setPos(at.south(2).getBottomCenter());
            p.setItemInHand(MAIN_HAND, full);
            check(((BucketItem) full.getItem()).emptyContents(p, level, basin, null, full), "fluid placement");
            check(level.getFluidState(basin).isSource(), "source");
        } else {
            p.setItemInHand(MAIN_HAND, source);
            click(p, basin.below());
        }
    }

    private static Runnable draw(Patient p, BlockPos at, String key, ItemStack fuel) {
        ServerLevel level = p.level();
        p.setItemInHand(MAIN_HAND, fuel);
        click(p, at);
        check(fuel.getCount() == 1, "charge " + key + " " + p.messages);
        p.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
        Identifier expected = Identifier.parse("cofire:" + key);
        String vents = Flame.lookupOrThrow(level.registryAccess(), expected).vents();
        for (char vent : vents.toCharArray()) strike(p, at, vent == 'E' ? .3 : -.3);
        check(RainLamp.dormant(level.getBlockState(at)), "draw " + key + " " + p.messages);
        return () -> {
            p.setItemInHand(MAIN_HAND, fuel);
            click(p, at);
            check(fuel.isEmpty() && RainLamp.activeId(level, at).orElseThrow().equals(expected), "relight " + key);
            System.out.println("FIELD_DRAW " + expected + " " + at);
        };
    }

    private static void fieldBond(GameTestHelper helper, Patient miner, BlockPos lamp, ItemStack shard, ItemStack offering) {
        Identifier id = Identifier.parse("cofire:brook_3");
        FlameStudy study = Flame.lookupOrThrow(miner.registryAccess(), id).gift().orElseThrow().study().orElseThrow();
        Holder<Resource> qi = miner.registryAccess().lookupOrThrow(MxtResourceKeys.AURA).getOrThrow(
                ResourceKey.create(MxtResourceKeys.AURA, Identifier.parse("cofire:hearth"))).value().resource();
        ResourceHolderAttachment wallet = miner.getData(SaturnAttachments.RESOURCE_HOLDER);
        CraftingInput grid = CraftingInput.of(3, 1, List.of(Items.BOOK.getDefaultInstance(), shard.split(1), Items.MUD.getDefaultInstance()));
        ItemStack book = miner.level().getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, miner.level()).orElseThrow().value().assemble(grid);
        Holder<Technique> art = book.get(MxtDataComponents.TECHNIQUE);
        check(study.affinity().equals(art), "field manual " + book);
        miner.setItemInHand(MAIN_HAND, shard);
        miner.setItemInHand(OFF_HAND, offering);
        double before = wallet.get(qi);
        click(miner, lamp);
        click(miner, lamp);
        check(miner.saw("cofire.flame.lamp.claimed") && Math.abs(before - wallet.get(qi) - 3) < 1e-6 && shard.getCount() == 1, "claim twice " + miner.messages);
        miner.setItemInHand(MAIN_HAND, Items.EMERALD.getDefaultInstance());
        click(miner, lamp);
        check(miner.saw("cofire.flame.study.technique_needed") && offering.getCount() == 1
                && FlameGift.known(miner).isEmpty(), "unlearned " + miner.messages);
        TechniqueService.learn(miner, miner.getData(MxtAttachments.TECHNIQUE), art, FormulaContext.of(miner));
        miner.setItemInHand(OFF_HAND, ItemStack.EMPTY);
        click(miner, lamp);
        check(miner.saw("cofire.flame.invoke.offering_needed") && FlameGift.known(miner).isEmpty(), "missing offering " + miner.messages);
        miner.setItemInHand(OFF_HAND, offering);
        click(miner, lamp);
        check(miner.getOffhandItem().isEmpty() && FlameGift.known(miner).equals(List.of(id))
                && FlameGift.atLamp(miner, lamp, FlameGift.Kind.TEMPER) == 2, "first recognition " + miner.messages);
        ItemStack emerald = miner.getMainHandItem();
        ServerLevel level = miner.level();
        BlockPos anvil = lamp.west();
        level.setBlockAndUpdate(anvil.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(anvil, Blocks.ANVIL.defaultBlockState());
        ItemStack swordBlank = ItemStack.EMPTY;
        for (int trial = 0; trial < 3; trial++) {
            ItemStack billet = Tests.make(level, "billet", Tests.item("ringing_iron"), Tests.item("ringing_iron"), Items.CHARCOAL, Items.CHARCOAL, Items.STRING);
            miner.setItemInHand(MAIN_HAND, billet);
            for (int tick = 0; tick < 660; tick++) ForgeTime.tick(level, billet);
            for (int i = 0; i < 6; i++) click(miner, lamp);
            miner.setShiftKeyDown(true);
            click(miner, lamp);
            DataComponentType<Forge> state = CofireDataComponents.STATE.get();
            check(billet.get(state).peak() == 682, "gentle heat " + billet.get(state));
            if (trial == 2) click(miner, lamp);
            miner.setShiftKeyDown(false);
            if (trial == 1) {
                miner.setItemInHand(MAIN_HAND, emerald);
                click(miner, lamp);
                check(FlameGift.atLamp(miner, lamp, FlameGift.Kind.TEMPER) == 0, "dismiss");
                miner.setItemInHand(MAIN_HAND, billet);
            }
            click(miner, lamp);
            click(miner, anvil);
            Forge forged = billet.get(state);
            int peak = switch (trial) {
                case 0 -> 780;
                case 1 -> 782;
                default -> 800;
            };
            check(forged.peak() == peak && forged.welded() == (trial == 0) && forged.fuel() == (trial == 2 ? 15 : 16), "field weld " + trial + " " + forged);
            if (trial == 0) swordBlank = billet;
            System.out.println("FIELD_WELD trial=" + trial + " peak=" + peak + " welded=" + forged.welded());
            miner.setItemInHand(MAIN_HAND, emerald);
            if (trial == 1) click(miner, lamp);
            check(FlameGift.atLamp(miner, lamp, FlameGift.Kind.TEMPER) == 2 && emerald.is(Items.EMERALD), "recall");
        }
        fieldSword(helper, miner, anvil, swordBlank);
        System.out.println("FIELD_BOND cofire:brook_3 cost=3 offering=1 temper=2");
    }

    private static void strike(Patient smith, BlockPos pos, double dx) {
        smith.gameMode.useItemOn(smith, smith.level(), smith.getMainHandItem(), MAIN_HAND,
                new BlockHitResult(pos.getCenter().add(dx, .5, 0), Direction.UP, pos, false));
    }

    private static void fieldSword(GameTestHelper helper, Patient smith, BlockPos anvil, ItemStack billet) {
        ServerLevel level = smith.level();
        DataComponentType<Forge> state = CofireDataComponents.STATE.get();
        smith.setItemInHand(MAIN_HAND, billet);
        strike(smith, anvil, -.3);
        strike(smith, anvil, .3);
        Forge shaped = billet.get(state);
        check(shaped.tip() == 5 && shaped.heel() == 7 && shaped.stress() == 2, "field profile " + shaped);
        BlockPos hearth = anvil.south();
        level.setBlockAndUpdate(hearth, Blocks.FURNACE.defaultBlockState());
        smith.setShiftKeyDown(true);
        click(smith, hearth);
        click(smith, hearth);
        smith.setShiftKeyDown(false);
        check(billet.get(state).stress() == 0, "field anneal");
        BlockPos bath = hearth.south();
        level.setBlockAndUpdate(bath, Blocks.CAULDRON.defaultBlockState());
        ItemStack oil = Tests.make(level, "quench_oil", Items.GLASS_BOTTLE, Items.SUNFLOWER, Items.WHEAT_SEEDS);
        smith.setItemInHand(OFF_HAND, oil);
        click(smith, bath);
        check(oil.getCount() == 1 && billet.get(state).peak() == 780 && smith.saw("cofire.quench.preview"), "oil preview");
        helper.runAfterDelay(6, () -> {
            click(smith, bath);
            check(oil.isEmpty() && billet.get(state).peak() == 600 && smith.getInventory().countItem(Items.GLASS_BOTTLE) == 1,
                    "field quench " + billet.get(state));
            System.out.println("FIELD_OIL 780->600");
        });
        Runnable inventoryTick = () -> billet.getItem().inventoryTick(billet, level, smith, EquipmentSlot.MAINHAND);
        helper.runAfterDelay(26, () -> {
            inventoryTick.run();
            check(billet.get(state).peak() == 560 && billet.has(CofireDataComponents.COOLING.get()), "field first air step");
        });
        helper.runAfterDelay(306, () -> {
            inventoryTick.run();
            check(billet.get(state).inspect() == Forge.Result.SWORD && !billet.has(CofireDataComponents.COOLING.get()), "field cooled " + billet.get(state));
            for (int tick = 2; tick < 1100; tick++) ForgeTime.tick(level, billet);
            Block stand = Block.byItem(Tests.make(level, "proof_stand", Items.OAK_SLAB, Items.IRON_CHAIN, Items.GLASS_BOTTLE).getItem());
            level.setBlockAndUpdate(bath, stand.defaultBlockState());
            click(smith, bath);
            check(smith.getMainHandItem().isEmpty(), "field proof load " + smith.messages.getLast());
            strike(smith, bath, -.3);
            strike(smith, bath, .3);
            helper.runAfterDelay(442, () -> {
                ResourceHolderAttachment wallet = smith.getData(SaturnAttachments.RESOURCE_HOLDER);
                Holder<Resource> qi = DailyAura.find(smith).orElseThrow().value().resource();
                double before = wallet.get(qi);
                click(smith, bath);
                ItemStack sword = smith.getMainHandItem();
                check(sword.is(Tests.item("smoke_sword")) && sword.getCount() == 1, "field sword " + smith.messages.getLast());
                smith.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
                click(smith, bath);
                check(smith.getMainHandItem().isEmpty() && Math.abs(before - wallet.get(qi) - 18) < 1e-6, "field repeat proof");
                smith.setItemInHand(MAIN_HAND, sword);
                System.out.println("FIELD_SWORD " + sword + " qi=" + before + "->" + wallet.get(qi));
                level.setChunkForced(32, 32, false);
                helper.succeed();
            });
        });
    }

    private static void fieldMeteor(GameTestHelper helper, BlockPos site) {
        ServerLevel level = helper.getLevel();
        int x = site.getX() >> 4, z = site.getZ() >> 4;
        level.setChunkForced(x, z, true);
        Holder.Reference<WorldClock> clock = level.registryAccess().get(WorldClocks.OVERWORLD).orElseThrow();
        ServerClockManager clocks = level.getServer().clockManager();
        long previous = level.getOverworldClockTime();
        level.setBlockAndUpdate(site, Blocks.CRYING_OBSIDIAN.defaultBlockState());
        Patient watcher = new Patient(level, "Starwatch");
        watcher.setPos(site.above().getBottomCenter());
        watcher.setShiftKeyDown(true);
        watcher.setItemInHand(MAIN_HAND, Items.FIRE_CHARGE.getDefaultInstance());
        clocks.setTotalTicks(clock, 22499);
        long start = level.getGameTime();
        click(watcher, site);
        check(watcher.saw("cofire.meteor.success") && watcher.getMainHandItem().isEmpty(), "last survey tick " + watcher.messages);
        watcher.setItemInHand(MAIN_HAND, Items.LANTERN.getDefaultInstance());
        Item cold = ingredient("nature_sky").getItem();
        helper.runAfterDelay(99, () -> {
            click(watcher, site);
            check(watcher.saw("cofire.meteor.settling") && watcher.getInventory().countItem(cold) == 0, "premature catch " + watcher.messages);
        });
        helper.runAfterDelay(100, () -> {
            long elapsed = level.getGameTime() - start;
            long time = level.getOverworldClockTime();
            click(watcher, site);
            click(watcher, site);
            check(elapsed == 100 && time == 22599 && watcher.saw("cofire.meteor.caught") && watcher.saw("cofire.meteor.empty")
                            && watcher.getInventory().countItem(cold) == 1 && watcher.getMainHandItem().is(Items.LANTERN),
                    "starfire elapsed=" + elapsed + " time=" + time + " " + watcher.messages);
            System.out.println("FIELD_METEOR " + site + " elapsed=" + elapsed + " time=" + time + " count=1");
            clocks.setTotalTicks(clock, previous + elapsed);
            level.setChunkForced(x, z, false);
        });
    }

    private static void mountedCycle(GameTestHelper helper, BlockPos pos, Patient actor, ItemStack cores) {
        ServerLevel level = helper.getLevel();
        actor.setPos(pos.east(3).above().getBottomCenter());
        Block lamp = BuiltInRegistries.BLOCK.getOptional(Identifier.parse("cofire:rain_lamp")).orElseThrow();
        IntegerProperty phase = (IntegerProperty) lamp.getStateDefinition().getProperty("phase");
        BlockState sleep = lamp.defaultBlockState().setValue(phase, 4);
        BlockPos side = pos.above().east();
        check(level.isEmptyBlock(pos) && level.isEmptyBlock(side), "cycle clearance");
        level.setBlockAndUpdate(pos, sleep);
        CompoundTag tags = level.getBlockEntity(pos).saveWithFullMetadata(level.registryAccess());
        tags.putString("seed", "cofire:tide");
        level.removeBlockEntity(pos);
        level.setBlockEntity(Objects.requireNonNull(BlockEntity.loadStatic(pos, sleep, tags, level.registryAccess())));
        actor.setItemInHand(MAIN_HAND, ingredient("great_furnace"));
        click(actor, pos);
        check(actor.getMainHandItem().isEmpty() && level.getBlockState(side).getBlock() instanceof LotusFurnace.Large,
                "place great furnace on dormant lamp");
        int before = cores.getCount();
        actor.setItemInHand(MAIN_HAND, cores);
        click(actor, side);
        check(level.getBlockState(pos).getValue(phase) == 10 && actor.getMainHandItem().getCount() == before - 1, "cross chunk core");
        for (int i = 1; i <= 6; i++) {
            int expected = 10 - i;
            helper.runAfterDelay(i * 200 - 3, () -> check(level.getBlockState(pos).getValue(phase) == expected + 1, "early decay " + expected));
            helper.runAfterDelay(i * 200 + 3, () -> {
                BlockState state = level.getBlockState(pos);
                check(state.getValue(phase) == expected, "lamp phase " + expected + " got " + state);
                check(RainLamp.activeId(level, pos).isPresent() == (expected > 4), "active " + expected);
                check(level.getBlockTicks().hasScheduledTick(pos, lamp) == (expected > 4), "rescheduled " + expected);
            });
        }
    }

    static void burnCycle(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(2, 1, 2));
        BlockPos pos = new BlockPos(((origin.getX() + 8) & ~15) - 1, 180, origin.getZ());
        blueprint(level, origin.above(8));
        gripLimits(level, origin.above(18));
        interruptedBench(helper, origin.above(12));
        partialUnload(helper, pos);
        unloadCommissions(helper, pos);
        breakFurnaces(level, pos);
        Patient actor = new Patient(level, "CoreCycle");
        BlockPos side = pos.above().east();
        Block lamp = BuiltInRegistries.BLOCK.getOptional(Identifier.parse("cofire:rain_lamp")).orElseThrow();
        IntegerProperty phase = (IntegerProperty) lamp.getStateDefinition().getProperty("phase");
        BlockState sleep = lamp.defaultBlockState().setValue(phase, 4);
        mountedCycle(helper, pos, actor, ingredient("rough_7").copyWithCount(2));
        helper.runAfterDelay(1210, () -> {
            click(actor, side);
            check(actor.getMainHandItem().isEmpty() && level.getBlockState(pos).getValue(phase) == 10
                    && level.getBlockTicks().hasScheduledTick(pos, lamp), "second cycle");
            level.removeBlock(side, false);
            check(level.isEmptyBlock(pos.above()), "cycle furnace teardown");
            BlockPos bath = pos.east();
            check(level.isEmptyBlock(bath), "bath clearance");
            level.setBlockAndUpdate(bath, Blocks.WATER_CAULDRON.defaultBlockState());
            actor.setItemInHand(MAIN_HAND, ingredient("great_still"));
            click(actor, pos);
            check(actor.getMainHandItem().isEmpty() && level.getBlockState(side).getBlock() instanceof BerryStill,
                    "place still on burning lamp");
        });
        helper.runAfterDelay(2420, () -> {
            check(level.getBlockState(pos) == sleep && level.getBlockState(side).getBlock() instanceof BerryStill, "second burnout");
            level.removeBlock(side, false);
            check(level.isEmptyBlock(pos.above()) && level.getBlockState(pos) == sleep, "still teardown");
            actor.setItemInHand(MAIN_HAND, ingredient("berry_still"));
            click(actor, pos);
            check(actor.getMainHandItem().isEmpty() && level.getBlockState(side).getBlock() instanceof BerryStill,
                    "place still on dormant lamp");
            actor.setItemInHand(MAIN_HAND, ingredient("rough_7"));
            click(actor, side);
            check(actor.getMainHandItem().getCount() == 1 && level.getBlockState(pos) == sleep, "cold port");
            click(actor, pos.above());
            check(actor.getMainHandItem().isEmpty() && level.getBlockState(pos).getValue(phase) == 10, "still restart");
            level.removeBlock(side, false);
            level.removeBlock(pos.east(), false);
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    private static void rekindleLamp(Patient actor, BlockPos pos) {
        ServerLevel level = actor.level();
        CraftingInput input = CraftingInput.of(1, 1, List.of(ingredient("nature_flame")));
        ItemStack core = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
                .orElseThrow().value().assemble(input);
        check(core.is(ingredient("rough_7").getItem()) && core.getCount() == 1, "flame core recipe");
        Block lamp = BuiltInRegistries.BLOCK.getOptional(Identifier.parse("cofire:rain_lamp")).orElseThrow();
        IntegerProperty phase = (IntegerProperty) lamp.getStateDefinition().getProperty("phase");
        BlockState before = level.getBlockState(pos);
        level.setBlockAndUpdate(pos, lamp.defaultBlockState());
        actor.setItemInHand(MAIN_HAND, core.copyWithCount(2));
        click(actor, pos);
        check(actor.getMainHandItem().getCount() == 2 && level.getBlockState(pos).getValue(phase) == 0, "empty lamp");
        BlockState sleep = lamp.defaultBlockState().setValue(phase, 4);
        level.setBlockAndUpdate(pos, sleep);
        CompoundTag tag = level.getBlockEntity(pos).saveWithFullMetadata(level.registryAccess());
        tag.putString("seed", "cofire:tide");
        tag.putInt("reduction", 50);
        tag.store("owner", UUIDUtil.CODEC, actor.getUUID());
        level.removeBlockEntity(pos);
        level.setBlockEntity(Objects.requireNonNull(BlockEntity.loadStatic(pos, sleep, tag, level.registryAccess())));
        Patient other = new Patient(level, "Guest");
        other.setPos(actor.position());
        other.setItemInHand(MAIN_HAND, core.copy());
        click(other, pos);
        check(other.getMainHandItem().getCount() == 1 && level.getBlockState(pos) == sleep, "guest core");
        click(actor, pos);
        click(actor, pos);
        check(actor.getMainHandItem().getCount() == 1 && level.getBlockState(pos).getValue(phase) == 10
                && level.getBlockTicks().hasScheduledTick(pos, lamp)
                && !level.getBlockEntity(pos).saveWithFullMetadata(level.registryAccess()).contains("reduction")
                && RainLamp.activeId(level, pos).filter(Identifier.parse("cofire:tide")::equals).isPresent(), "lamp core");
        level.setBlockAndUpdate(pos, before);
        actor.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
    }

    private static void relight(Patient actor, BlockPos camp) {
        ServerLevel level = actor.level();
        BooleanProperty lit = CampfireBlock.LIT;
        BlockState state = level.getBlockState(camp);
        actor.setItemInHand(MAIN_HAND, ingredient("rough_7").copyWithCount(2));
        click(actor, camp.above());
        check(actor.getMainHandItem().getCount() == 2, "burning core");
        level.setBlockAndUpdate(camp, state.setValue(lit, false));
        click(actor, camp.above());
        check(level.getBlockState(camp).getValue(lit) && actor.getMainHandItem().getCount() == 1, "cold core");
        click(actor, camp.above());
        check(actor.getMainHandItem().getCount() == 1, "duplicate core");
        actor.setItemInHand(MAIN_HAND, ingredient("coal_cap"));
        click(actor, camp);
        check(!level.getBlockState(camp).getValue(lit), "lift campfire");
        click(actor, camp.above());
        check(level.getBlockState(camp).getValue(lit) && actor.getMainHandItem().isEmpty(), "deliver through furnace");
        actor.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
    }

    private static void furnacePickup(ServerLevel level, Patient actor, Patient visitor, BlockPos base, BlockPos lid,
                                      LotusFurnace.Batch batch, int size, Item pill) {
        Patient owner = new Patient(level, actor.getGameProfile());
        owner.setPos(actor.position());
        level.addNewPlayer(visitor);
        try {
            ItemStack letter = new ItemStack(Items.PAPER);
            letter.set(DataComponents.CUSTOM_NAME, Component.literal(visitor.getGameProfile().name()));
            actor.setItemInHand(MAIN_HAND, letter);
            click(actor, base);
            check(visitor.saw("cofire.ding.invited"), "furnace commission");
            clickBody(visitor, base);
            check(visitor.saw("cofire.ding.absent") && batch.stage() == 4, "offline owner");
            level.addNewPlayer(owner);
            try {
                Runnable rollback = snapshotStation(level, base);
                owner.setItemInHand(MAIN_HAND, new ItemStack(Items.PAPER));
                click(owner, base);
                rollback.run();
                batch = (LotusFurnace.Batch) level.getBlockEntity(base);
                clickBody(visitor, base);
                check(owner.saw("cofire.ding.revoked") && batch.stage() == 4, "revoked commission");
                owner.setItemInHand(MAIN_HAND, letter);
                click(owner, base);
                click(visitor, lid);
                check(level.getBlockState(base).getValue(BlockStateProperties.OPEN), "delegate cannot close lid");
                CompoundTag saved = batch.saveWithFullMetadata(level.registryAccess());
                BlockState state = level.getBlockState(base);
                Inventory inv = visitor.getInventory();
                while (inv.getFreeSlot() >= 0) inv.setItem(inv.getFreeSlot(), new ItemStack(Items.STONE, 64));
                visitor.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
                for (int pass = 0; pass < 2; pass++) {
                    level.removeBlockEntity(base);
                    LotusFurnace.Batch restored = (LotusFurnace.Batch) BlockEntity.loadStatic(base, state, saved, level.registryAccess());
                    level.setBlockEntity(Objects.requireNonNull(restored));
                    clickBody(visitor, base);
                    if (pass == 0 && visitor.saw("cofire.ding.space")) {
                        check(size == 2 && restored.stage() == 4 && inv.countItem(pill) == 0
                                && CraftJournal.of(owner).recent().isEmpty(), "full bag holds batch");
                        inv.setItem(8, ItemStack.EMPTY);
                        clickBody(visitor, base);
                    }
                    check(restored.stage() == 0 && inv.countItem(pill) == size && CraftJournal.of(owner).recent().size() == 1
                            && CraftJournal.of(visitor).recent().isEmpty(), "commission count and replay " + size + " " + pass);
                    if (pass == 0) {
                        inv.setItem(7, visitor.getMainHandItem());
                        visitor.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
                    }
                }
            } finally {
                level.removePlayerImmediately(owner, Entity.RemovalReason.DISCARDED);
            }
        } finally {
            level.removePlayerImmediately(visitor, Entity.RemovalReason.DISCARDED);
        }
    }

    static Runnable snapshotStation(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        CompoundTag saved = level.getBlockEntity(pos).saveWithFullMetadata(level.registryAccess());
        return () -> {
            level.removeBlockEntity(pos);
            level.setBlockEntity(Objects.requireNonNull(BlockEntity.loadStatic(pos, state, saved, level.registryAccess())));
        };
    }

    private static void rackClaims(ServerLevel level, BlockPos base, DryingRack.Rack rack) {
        Patient first = new Patient(level, "RackOwner");
        Patient second = new Patient(level, "RackOther");
        first.setPos(base.south().getCenter());
        second.setPos(base.north().getCenter());
        UUID grant = UUID.randomUUID();
        rack.hang(first, base.east(), UUID.randomUUID(), new ItemStack(Items.PAPER), 0);
        rack.hang(first, base.east(), grant, new ItemStack(Items.MAP), 0);
        click(first, base);
        ItemStack letter = new ItemStack(Items.PAPER);
        letter.set(DataComponents.CUSTOM_NAME, Component.literal(second.getGameProfile().name()));
        level.addNewPlayer(second);
        try {
            first.setItemInHand(MAIN_HAND, letter);
            click(first, base);
            check(first.saw("cofire.rack.granted") && second.saw("cofire.rack.invited"), "rack invitation");
            click(second, base);
            check(second.saw("cofire.rack.absent") && !Workshop.settled(level, grant), "wait for artisan");
            UUID own = UUID.randomUUID();
            rack.hang(second, base.east(), own, new ItemStack(Items.FEATHER), 0);
            click(second, base);
            check(second.getMainHandItem().is(Items.FEATHER) && CraftJournal.of(second).recent().contains(own)
                    && !Workshop.settled(level, grant), "offline commission must not block own sheet");
            second.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
            level.addNewPlayer(first);
            try {
                Runnable rollback = snapshotStation(level, base);
                Patient third = new Patient(level, "RackThird");
                level.addNewPlayer(third);
                try {
                    ItemStack change = new ItemStack(Items.PAPER);
                    change.set(DataComponents.CUSTOM_NAME, Component.literal("RackThird"));
                    first.setItemInHand(MAIN_HAND, change);
                    click(first, base);
                    check(third.saw("cofire.rack.invited"), "reassigned rack");
                    rollback.run();
                    click(second, base);
                    check(second.getMainHandItem().isEmpty() && !Workshop.settled(level, grant), "reassigned rack replay");
                } finally {
                    level.removePlayerImmediately(third, Entity.RemovalReason.DISCARDED);
                }
                first.setItemInHand(MAIN_HAND, new ItemStack(Items.PAPER));
                click(first, base);
                rollback.run();
                rack = (DryingRack.Rack) level.getBlockEntity(base);
                click(second, base);
                check(first.saw("cofire.rack.revoked") && second.getMainHandItem().isEmpty(), "revoke");
                first.setItemInHand(MAIN_HAND, letter);
                click(first, base);
                click(second, base);
                check(second.getMainHandItem().is(Items.MAP) && letter.getCount() == 1 && Workshop.settled(level, grant)
                                && CraftJournal.of(first).recent().contains(grant) && !CraftJournal.of(second).recent().contains(grant),
                        "delegate collects, artisan studies");
                first.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
                second.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
                rackReplay(level, base, rack, first, second);
            } finally {
                level.removePlayerImmediately(first, Entity.RemovalReason.DISCARDED);
            }
        } finally {
            level.removePlayerImmediately(second, Entity.RemovalReason.DISCARDED);
        }
    }

    private static void rackReplay(ServerLevel level, BlockPos base, DryingRack.Rack rack, Patient first, Patient second) {
        UUID batch = UUID.randomUUID();
        rack.hang(first, base.east(), batch, new ItemStack(Items.PAPER), 0);
        click(second, base);
        check(second.getMainHandItem().isEmpty() && rack.remaining().size() == 1, "rack owner only");
        FormationWorldAttachment wards = level.getData(MxtAttachments.FORMATION_WORLD);
        BlockPos edge = base.east(5);
        check(wards.put(edge, WardTests.protection()), "protect rack");
        try {
            click(first, base);
            check(first.getMainHandItem().isEmpty() && !Workshop.settled(level, batch), "rack ward");
        } finally {
            wards.remove(edge);
        }
        click(first, base);
        check(first.getMainHandItem().is(Items.PAPER) && CraftJournal.of(first).recent().contains(batch), "owner claim");
        rack.hang(second, base.east(), batch, new ItemStack(Items.PAPER), 0);
        click(second, base);
        check(second.getMainHandItem().isEmpty() && rack.remaining().isEmpty()
                && !CraftJournal.of(second).recent().contains(batch), "cross-player batch replay");
    }

    private static void click(Patient actor, BlockPos pos) {
        actor.gameMode.useItemOn(actor, actor.level(), actor.getMainHandItem(), MAIN_HAND,
                new BlockHitResult(pos.getCenter().add(0, .5, 0), Direction.UP, pos, false));
    }

    private static void clickBody(Patient actor, BlockPos base) {
        Vec3 bottom = base.getBottomCenter();
        VoxelShape outline = actor.level().getBlockState(base).getShape(actor.level(), base);
        BlockHitResult hit = outline.clip(bottom.add(0, 1.62, -2), bottom, base);
        check(hit != null, "front body ray missed furnace");
        actor.gameMode.useItemOn(actor, actor.level(), actor.getMainHandItem(), MAIN_HAND, hit);
    }

    private static void deskTest(ServerLevel level, BlockPos desk) {
        Tests.room(level, desk, Direction.EAST);
        level.setBlockAndUpdate(desk, CofireBlocks.SCRIPT_DESK.get().defaultBlockState());
        Patient writer = new Patient(level, "Calligrapher");
        writer.setPos(desk.south().getCenter());
        writer.setItemInHand(MAIN_HAND, ingredient("rough_8"));
        click(writer, desk);
        check(writer.getMainHandItem().isEmpty(), "wind bag on desk");
        writer.setItemInHand(MAIN_HAND, Items.WATER_BUCKET.getDefaultInstance());
        click(writer, desk.west());
        for (String pigment : List.of("sig_ink", "cinnabar")) {
            writer.setItemInHand(MAIN_HAND, ingredient(pigment));
            click(writer, desk.west());
            writer.setItemInHand(MAIN_HAND, ingredient("reed_paper"));
            click(writer, desk.west());
            ItemStack dipped = writer.getMainHandItem();
            boolean smoke = pigment.equals("sig_ink");
            check(dipped.is(ingredient("ink_paper").getItem()), "dip " + pigment);
            ScriptPattern ember = level.registryAccess().lookupOrThrow(CofireResourceKeys.SCRIPT_PATTERN).getValue(Identifier.parse("cofire:ember"));
            check(ember.acceptsInk(dipped) != smoke, "ember pigment " + pigment);
            PaperStock silk = new PaperStock(Ingredient.of(Items.PAPER), 16, 2);
            check(silk.limit(dipped) == (smoke ? 16 : 12), "pigment limit");
        }
        Holder<Resource> spirit = level.registryAccess().lookupOrThrow(MxtResourceKeys.AURA).getOrThrow(
                ResourceKey.create(MxtResourceKeys.AURA, Identifier.parse("cofire:hearth"))).value().resource();
        ResourceHolderAttachment wallet = writer.getData(SaturnAttachments.RESOURCE_HOLDER);
        wallet.set(spirit, 20);
        for (String key : List.of("ink_paper", "brush")) {
            writer.setItemInHand(MAIN_HAND, ingredient(key));
            click(writer, desk);
            check(writer.getMainHandItem().isEmpty(), "desk accepts " + key);
        }
        BlockHitResult edge = new BlockHitResult(desk.getCenter().add(0, 0, .5), Direction.SOUTH, desk, false);
        for (char node : "147852369S".toCharArray()) {
            int cell = node == 'S' ? 4 : node - '1';
            writer.setShiftKeyDown(node == 'S');
            Vec3 tip = Vec3.atLowerCornerOf(desk).add((cell % 3 + .5) / 3, 15.2 / 16, (cell / 3 + .5) / 3);
            writer.gameMode.useItemOn(writer, level, writer.getMainHandItem(), MAIN_HAND, new BlockHitResult(tip, Direction.UP, desk, false));
            if (node == '7') {
                RegistryAccess registry = level.registryAccess();
                CompoundTag saved = level.getBlockEntity(desk).saveWithFullMetadata(registry);
                level.removeBlockEntity(desk);
                ScriptDesk.Desk restored = (ScriptDesk.Desk) BlockEntity.loadStatic(desk, level.getBlockState(desk), saved, registry);
                level.setBlockEntity(Objects.requireNonNull(restored));
                check(Workshop.inspect(restored.sheet()).strokes().equals("147"), "desk stroke persistence");
                Patient other = new Patient(level, "OtherWriter");
                other.setPos(writer.position());
                other.gameMode.useItemOn(other, level, other.getMainHandItem(), MAIN_HAND, edge);
                check(other.getMainHandItem().isEmpty() && other.saw("cofire.bench.other"), "desk ownership");
            }
        }
        writer.setShiftKeyDown(false);
        writer.gameMode.useItemOn(writer, level, writer.getMainHandItem(), MAIN_HAND, edge);
        check(Workshop.inspect(writer.getMainHandItem()).strokes().equals("147852369"), "take sheet");
        Tests.seal(writer, desk.east());
        check(writer.getMainHandItem().isEmpty() && wallet.get(spirit) == 16, "seal desk sheet");
        writer.gameMode.useItemOn(writer, level, writer.getMainHandItem(), MAIN_HAND, edge);
        check(writer.getMainHandItem().is(ingredient("brush").getItem()), "recover brush");
        check(writer.saw("cofire.desk.passed"), "desk pickup hint");
        check(writer.getMainHandItem().getDamageValue() == 1, "one tip after completed sheet");
        click(writer, desk);
        writer.setItemInHand(MAIN_HAND, ingredient("ink_paper"));
        click(writer, desk);
        click(writer, desk);
        writer.gameMode.useItemOn(writer, level, writer.getMainHandItem(), MAIN_HAND, edge);
        check(!Workshop.inspect(writer.getMainHandItem()).strokes().isEmpty(), "unfinished sheet");
        click(writer, desk);
        writer.gameMode.useItemOn(writer, level, writer.getMainHandItem(), MAIN_HAND, edge);
        writer.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
        writer.gameMode.useItemOn(writer, level, writer.getMainHandItem(), MAIN_HAND, edge);
        check(writer.getMainHandItem().getDamageValue() == 2, "unfinished sheet charged once across reload");
        click(writer, desk);
        writer.setItemInHand(MAIN_HAND, ingredient("ink_paper"));
        click(writer, desk);
        level.destroyBlock(desk, true);
        for (String key : List.of("ink_paper", "brush", "script_desk")) {
            Item drop = ingredient(key).getItem();
            int count = level.getEntitiesOfClass(ItemEntity.class,
                            new AABB(desk).inflate(1)).stream().filter(e -> e.getItem().is(drop))
                    .mapToInt(e -> e.getItem().getCount()).sum();
            check(count == 1, "desk drop " + key + " " + count);
        }
        level.removeBlock(desk.west(), false);
        level.removeBlock(desk.east(), false);
    }

    private static void browse(ServerLevel level, BlockPos bath) {
        Patient reader = new Patient(level, "FormulaReader");
        ItemStack pot = ingredient("double_pot");
        reader.setItemInHand(MAIN_HAND, pot);
        BlockState water = level.getBlockState(bath);
        Registry<Formula> registry = level.registryAccess().lookupOrThrow(CofireResourceKeys.FORMULA);
        List<String> keys = registry.stream().map(f -> registry.getKey(f).toLanguageKey("formula_hint")).sorted().toList();
        Codec<Formula> codec = Formula.CODEC;
        RegistryOps<JsonElement> ops = level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        Formula dew = registry.getValue(Identifier.parse("cofire:dew"));
        JsonObject encoded = codec.encodeStart(ops, dew).getOrThrow().getAsJsonObject();
        check(codec.parse(ops, encoded).getOrThrow().conflict().orElseThrow().additional().size() == 1, "mixed conflict round trip");
        for (String invalid : List.of("cofire:sight", "cofire:purge", "cofire:restore")) {
            JsonObject copy = encoded.deepCopy();
            copy.getAsJsonObject("conflict").getAsJsonArray("additional").add(invalid);
            check(codec.parse(ops, copy).error().isPresent(), "invalid additional " + invalid);
        }
        encoded.getAsJsonObject("conflict").remove("additional");
        check(codec.parse(ops, encoded).getOrThrow().conflict().orElseThrow().additional().isEmpty(), "legacy single property");
        for (String key : keys) {
            reader.messages.clear();
            tap(reader, bath);
            check(reader.saw(key) && reader.saw("cofire.index.help") && !reader.saw("cofire.journal.stage1"), key);
        }
        reader.messages.clear();
        tap(reader, bath);
        check(reader.saw(keys.getFirst()), "wrap forward");
        reader.setShiftKeyDown(true);
        reader.messages.clear();
        tap(reader, bath);
        check(reader.saw(keys.getLast()), "wrap backward");
        reader.setShiftKeyDown(false);
        for (Item sample : List.of(Items.CARROT, Items.APPLE, Items.SUGAR, Items.BEDROCK)) {
            reader.messages.clear();
            reader.setItemInHand(OFF_HAND, new ItemStack(sample, 3));
            tap(reader, bath);
            check(reader.getOffhandItem().getCount() == 3 && reader.getOffhandItem().is(sample), "sample spent");
            if (sample == Items.CARROT) check(reader.saw("cofire.index.main") && reader.saw("cofire.index.remedy")
                    && reader.saw("formula_hint.cofire.vision"), "dual purpose");
            if (sample == Items.APPLE)
                check(reader.saw("cofire.index.adjunct") && reader.saw("formula_hint.cofire.spring"), "alternate dew");
            if (sample == Items.SUGAR) {
                check(reader.saw("cofire.index.catalyst"), "sugar catalyst");
                reader.messages.clear();
                tap(reader, bath);
                check(reader.saw("cofire.index.catalyst") && reader.saw("formula_hint.cofire.clear_lung"), "next sugar");
            }
            if (sample == Items.BEDROCK) check(reader.saw("cofire.index.none"), "unknown");
        }
        for (String name : List.of("snow_cup", "bell", "mirror_bean")) {
            for (int age : new int[]{0, 1, 3}) {
                ItemStack sample = ingredient(name);
                sample.set(MxtDataComponents.HERB_AGE, age);
                reader.setItemInHand(OFF_HAND, sample);
                ItemStack before = sample.copy();
                for (int n = 0; n < keys.size(); n++) {
                    reader.messages.clear();
                    tap(reader, bath);
                    if (reader.saw("formula_hint.cofire.dew")) break;
                }
                check(reader.saw("formula_hint.cofire.dew"), "dew lookup");
                String outcome = age == 0 ? "immature" : name.equals("mirror_bean") ? "clash" : age == 1 ? "steady" : name.equals("bell") ? "upgrade" : "clash";
                check(reader.saw("cofire.assay." + outcome), "forecast " + name + " " + age + " " + outcome);
                check(reader.saw("formula_remedy.cofire.dew") == outcome.equals("clash"), "remedy visibility");
                check(ItemStack.matches(before, reader.getOffhandItem()) && Workshop.inspect(pot).brewing() == 0, "sample mutation");
            }
        }
        reader.setItemInHand(OFF_HAND, ItemStack.EMPTY);
        reader.messages.clear();
        tap(reader, bath);
        check(reader.saw(keys.getFirst()) && level.getBlockState(bath) == water
                && Workshop.inspect(pot).batch().isEmpty(), "preserve full cursor and idle state");
    }

    private static ItemStack harvest(ServerLevel level, BlockPos pos, String plant) {
        Block block = BuiltInRegistries.BLOCK.getOptional(Identifier.parse("cofire:rbc/crop_" + plant)).orElseThrow();
        ItemStack seed = ingredient("sow_" + plant);
        check(seed.getItem() instanceof BlockItem b && b.getBlock() == block, "seed " + plant);
        IntegerProperty age = BlockStateProperties.AGE_3;
        AABB box = new AABB(pos);
        ItemStack herb = ItemStack.EMPTY;
        for (int stage : new int[]{0, 3}) {
            if (stage == 0) level.setBlockAndUpdate(pos, block.defaultBlockState());
            else {
                ResourceKey<Registry<ConfiguredFeature<?, ?>>> registry = Registries.CONFIGURED_FEATURE;
                ConfiguredFeature<?, ? extends Feature<?>> feature = level.registryAccess().lookupOrThrow(registry).getOrThrow(ResourceKey.create(registry,
                        Identifier.parse("cofire:rbc/plants/" + plant))).value();
                check(feature.place(level, level.getChunkSource().getGenerator(), level.getRandom(), pos), "place wild " + plant);
                BlockState wild = level.getBlockState(pos);
                check(wild.is(block) && wild.getValue(age) == 3 &&
                        !wild.getValue(BlockStateProperties.PERSISTENT), "wild state " + plant);
            }
            check(level.destroyBlock(pos, true), "break " + plant);
            List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, box);
            int seeds = 0;
            for (ItemEntity drop : drops) {
                ItemStack stack = drop.getItem();
                if (stack.is(seed.getItem())) seeds += stack.getCount();
                else {
                    check(stage == 3 && herb.isEmpty() && stack.getCount() == 1 && stack.getOrDefault(MxtDataComponents.HERB_AGE, 0) > 0, "aged " + plant);
                    String product = switch (plant) {
                        case "bell" -> "bell_herb";
                        case "herb_rift" -> "rift_grain";
                        default -> plant;
                    };
                    check(stack.is(ingredient(product).getItem()), "correct fruit " + plant);
                    herb = stack.copy();
                }
                drop.discard();
            }
            check(seeds == 1 && (stage == 0) == herb.isEmpty(), "harvest " + plant + " stage " + stage);
        }
        return herb;
    }

    private static ItemStack smeltSalt(ServerLevel level, BlockPos kiln, ItemStack brine) {

        level.setBlockAndUpdate(kiln, Blocks.FURNACE.defaultBlockState());
        FurnaceBlockEntity furnace = level.getBlockEntity(kiln, BlockEntityType.FURNACE).orElseThrow();
        furnace.setItem(0, brine);
        furnace.setItem(1, new ItemStack(Items.CHARCOAL));
        BlockEntityTicker<FurnaceBlockEntity> smelt = level.getBlockState(kiln).getTicker(level, BlockEntityType.FURNACE);
        for (int tick = 0; tick < 200; tick++) smelt.tick(level, kiln, level.getBlockState(kiln), furnace);
        ItemStack salt = furnace.removeItemNoUpdate(2);
        check(salt.is(ingredient("salt").getItem()) && salt.getCount() == 1 && furnace.isEmpty(), "shore brine furnace yield");
        level.removeBlock(kiln, false);
        return salt;
    }

    static ItemStack pickWild(ServerLevel level, BlockPos pos, String crop) {
        Patient picker = new Patient(level, "FieldPicker");
        picker.setPos(pos.getCenter());
        System.out.println("FIELD_PICK " + crop + " " + pos + " " + level.getBlockState(pos) + " soil=" + level.getBlockState(pos.below()));
        check(level.destroyBlock(pos, true, picker), "wild harvest " + pos);
        ItemStack herb = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos)).stream().map(ItemEntity::getItem)
                .filter(it -> it.is(ingredient(crop).getItem())).findFirst().orElseThrow().split(1);
        check(herb.getOrDefault(MxtDataComponents.HERB_AGE, 0) > 0, "wild age");
        return herb;
    }

    static void fieldBrew(ServerLevel level, ItemStack ginger, ItemStack moss, BlockPos sand) {
        Patient cook = new Patient(level, "FieldCook");
        Holder.Reference<RealmStage> rank = level.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE).getOrThrow(
                ResourceKey.create(MxtResourceKeys.REALM_STAGE, Identifier.parse("cofire:zhuji")));
        cook.getData(MxtAttachments.CULTIVATION).setRealmStage(rank);
        ResourceHolderAttachment wallet = cook.getData(SaturnAttachments.RESOURCE_HOLDER);
        Holder<Resource> qi = rank.value().aura().value().resource();
        wallet.set(qi, 28);
        Holder.Reference<WorldClock> clock = level.registryAccess().get(WorldClocks.OVERWORLD).orElseThrow();
        long day = level.getOverworldClockTime();
        BlockPos camp = sand.above(3);
        try {
            level.setBlockAndUpdate(camp, Blocks.CAMPFIRE.defaultBlockState());
            level.setBlockAndUpdate(camp.east(), Blocks.WATER_CAULDRON.defaultBlockState());
            for (ItemStack herb : List.of(ginger, moss)) {
                String formula = herb == ginger ? "stomach" : "travel";
                cook.setPos(sand.above().getCenter());
                level.getServer().clockManager().setTotalTicks(clock, 12000);
                cook.setItemInHand(MAIN_HAND, Items.GLASS_BOTTLE.getDefaultInstance());
                NatureChecks.tap(cook, sand);
                ItemStack salt = smeltSalt(level, camp.west(), cook.getMainHandItem().split(1));
                cook.setItemInHand(MAIN_HAND, ingredient("double_pot"));
                cook.setItemInHand(OFF_HAND, herb);
                tap(cook, camp);
                tap(cook, camp);
                cook.setItemInHand(OFF_HAND, salt);
                tap(cook, camp);
                cook.setItemInHand(OFF_HAND, Items.CHARCOAL.getDefaultInstance());
                tap(cook, camp);
                tap(cook, camp);
                tap(cook, camp.east());
                check(cook.getOffhandItem().has(MxtDataComponents.QUALITY) && cook.getOffhandItem().get(MxtDataComponents.PILL)
                        .pill().orElseThrow().is(Identifier.parse("cofire:" + formula)), "field brew " + formula);
                System.out.println("FIELD_BREW " + formula + " shore=" + sand + " remaining=" + wallet.get(qi));
            }
            check(wallet.get(qi) == 0, "field cost");
        } finally {
            level.getServer().clockManager().setTotalTicks(clock, day);
        }
    }

    static void run(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos camp = helper.absolutePos(new BlockPos(2, 1, 2));
        BlockPos cauldron = camp.east();
        level.setBlockAndUpdate(camp, Blocks.CAMPFIRE.defaultBlockState());
        level.setBlockAndUpdate(cauldron, Blocks.WATER_CAULDRON.defaultBlockState());
        browse(level, cauldron);
        BlockPos sand = camp.south(4);
        level.setBlockAndUpdate(sand, Blocks.SAND.defaultBlockState());
        check(!BrineGathering.wet(level, sand), "dry sand");
        level.setBlockAndUpdate(sand.east(2).below(), Blocks.WATER.defaultBlockState());
        check(BrineGathering.wet(level, sand), "wet sand two blocks away");
        Patient farmer = new Patient(level, "Farmer");
        farmer.setPos(sand.getCenter());
        farmer.setItemInHand(MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE));
        MinecraftServer server = level.getServer();
        Holder.Reference<WorldClock> clock = level.registryAccess().get(WorldClocks.OVERWORLD).orElseThrow();
        long day = level.getOverworldClockTime();
        Identifier originalBiome = level.getBiome(sand).unwrapKey().orElseThrow().identifier();
        CommandSourceStack source = server.createCommandSourceStack().withLevel(level).withPosition(sand.getCenter());
        try {
            server.getCommands().performPrefixedCommand(source, "fillbiome ~-4 ~-4 ~-4 ~4 ~4 ~4 minecraft:beach");
            for (int outside : new int[]{9999, 14000}) {
                server.clockManager().setTotalTicks(clock, outside);
                check(!NatureChecks.handled(farmer, sand) && farmer.getMainHandItem().is(Items.GLASS_BOTTLE), "brine time " + outside);
            }
            server.clockManager().setTotalTicks(clock, 10000);
            NatureChecks.tap(farmer, sand);
            check(farmer.getMainHandItem().is(ingredient("nature_brine").getItem()), "shore bottle");
        } finally {
            server.clockManager().setTotalTicks(clock, day);
            server.getCommands().performPrefixedCommand(source, "fillbiome ~-4 ~-4 ~-4 ~4 ~4 ~4 " + originalBiome);
        }
        ItemStack salt = smeltSalt(level, sand.west(), farmer.getMainHandItem().split(1));
        Registry<RealmStage> stages = level.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE);
        Holder.Reference<RealmStage> rank = stages.getOrThrow(ResourceKey.create(MxtResourceKeys.REALM_STAGE, Identifier.parse("cofire:zhuji")));
        Holder<Resource> qi = rank.value().aura().value().resource();
        List<Recipe> recipes = new ArrayList<>(ALTERNATIVES);
        recipes.addAll(List.of(
                new Recipe("stomach", "ginger", "salt", "minecraft:charcoal", 10),
                new Recipe("travel", "moss", "clear_dew", "minecraft:charcoal", 18),
                new Recipe("swamp_bile", "dry_rush", "snow_cup", "cool_powder", 9),
                new Recipe("pollen_wash", "mirror_kernel", "tidal_sprout", "clear_dew", 12),
                new Recipe("sweat_pill", "mirror_powder", "tidal_sprout", "cool_powder", 10),
                new Recipe("fire_shed", "echo_reed", "stone_crust", "clear_dew", 9),
                new Recipe("fire_shed", "echo_reed", "red_joint", "clear_dew", 9),
                new Recipe("march_food", "stone_crust", "dry_rush", "binding_gum", 9),
                new Recipe("brook_qi", "tidal_sprout", "bell", "clear_dew", 9),
                new Recipe("formula_2_rest", "shell_lotus", "snow_cup", "clear_dew", 8)));
        HashMap<String, ItemStack> harvests = new HashMap<>();
        for (Identifier key : BuiltInRegistries.BLOCK.keySet()) {
            if (!key.getNamespace().equals("cofire") || !key.getPath().startsWith("rbc/crop_")) continue;
            String name = key.getPath().substring("rbc/crop_".length());
            harvests.put(name, harvest(level, camp.west(), name));
        }
        check(harvests.size() == 84, "all crop drops");
        Map.of("ginger", "red_joint", "moss", "stone_crust", "tidal", "tidal_sprout", "rush", "dry_rush",
                "reed", "echo_reed", "herb_shell", "shell_lotus", "herb_glass", "glass_sedge").forEach((crop, product) -> {
            CraftingInput input = CraftingInput.of(1, 1, List.of(harvests.get(crop)));
            ItemStack output = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
                    .orElseThrow().value().assemble(input);
            check(output.getCount() == 1 && output.is(ingredient(product).getItem())
                    && !output.has(MxtDataComponents.HERB_AGE), "process harvest " + crop);
            harvests.put(product, output);
        });
        BlockPos plot = camp.west();
        farmer.setPos(camp.south().getCenter());
        level.setBlockAndUpdate(plot.below(), Blocks.STONE.defaultBlockState());
        farmer.setItemInHand(MAIN_HAND, ingredient("sow_ginger"));
        farmer.getMainHandItem().useOn(new UseOnContext(farmer, MAIN_HAND,
                new BlockHitResult(plot.below().getCenter().add(0, .5, 0), Direction.UP, plot.below(), false)));
        BlockState planted = level.getBlockState(plot);
        check(farmer.getMainHandItem().isEmpty() && planted.is(CofireBlocks.CROP_GINGER.get())
                && planted.getValue(BlockStateProperties.PERSISTENT)
                && SpiritHerbGrowthService.ageAt(level, plot, planted).orElseThrow() == 0, "planted at age zero");
        level.setBlockAndUpdate(plot, planted.setValue(BlockStateProperties.AGE_3, 3));
        level.destroyBlock(plot, true);
        List<ItemEntity> early = level.getEntitiesOfClass(ItemEntity.class, new AABB(plot));
        check(early.size() == 1 && early.getFirst().getItem().is(ingredient("sow_ginger").getItem()), "young ginger only returns seed");
        early.getFirst().discard();
        HashMap<String, ItemStack> doses = new HashMap<>();
        for (Recipe recipe : recipes) {
            Patient cook = new Patient(level, "Cook");
            cook.setPos(camp.south().getCenter());
            cook.getData(MxtAttachments.CULTIVATION).setRealmStage(rank);
            ResourceHolderAttachment resources = cook.getData(SaturnAttachments.RESOURCE_HOLDER);
            resources.set(qi, recipe.mana() - 1);
            ItemStack pot = ingredient("double_pot");
            cook.setItemInHand(MAIN_HAND, pot);
            cook.setItemInHand(OFF_HAND, harvests.containsKey(recipe.main()) ? harvests.get(recipe.main()).copy() : ingredient(recipe.main()));
            tap(cook, camp);
            check(Workshop.inspect(pot).brewing() == 0 && !cook.getOffhandItem().isEmpty()
                    && resources.get(qi) == recipe.mana() - 1, "insufficient mana " + recipe.key());
            resources.set(qi, 20);
            tap(cook, camp);
            check(resources.get(qi) == 20 - recipe.mana() && cook.getOffhandItem().isEmpty(), "opening " + recipe.key());
            tap(cook, camp);
            cook.setItemInHand(OFF_HAND, Items.DIRT.getDefaultInstance());
            tap(cook, camp);
            check(Workshop.inspect(pot).brewing() == 2 && cook.getOffhandItem().is(Items.DIRT), "wrong auxiliary " + recipe.key());
            ItemStack auxiliary = switch (recipe.auxiliary()) {
                case "red_joint", "stone_crust", "tidal_sprout", "dry_rush", "echo_reed" ->
                        harvests.get(recipe.auxiliary()).copy();
                case "salt" -> recipe.key().equals("stomach") ? salt : ingredient("salt");
                default -> ingredient(recipe.auxiliary());
            };
            cook.setItemInHand(OFF_HAND, auxiliary);
            tap(cook, camp);
            check(Workshop.inspect(pot).brewing() == 6 && cook.getOffhandItem().isEmpty(), "auxiliary " + recipe.key());
            cook.setItemInHand(OFF_HAND, ingredient(recipe.catalyst()));
            tap(cook, camp);
            check(Workshop.inspect(pot).brewing() == 3 && cook.getOffhandItem().isEmpty(), "catalyst " + recipe.key());
            tap(cook, camp);
            check(Workshop.inspect(pot).brewing() == 4, "condense " + recipe.key());
            tap(cook, cauldron);
            ItemStack out = cook.getOffhandItem();
            check(out.has(MxtDataComponents.QUALITY) && out.get(MxtDataComponents.PILL).pill().orElseThrow()
                    .is(Identifier.parse("cofire:" + recipe.key())), "output " + recipe.key());
            check(Workshop.inspect(pot).brewing() == 0, "reset");
            String route = recipe.route();
            CraftJournal journal = CraftJournal.of(cook);
            check(journal.trials(Identifier.parse("cofire:" + route)).successes() == 1, "trial " + route);
            if (!route.equals(recipe.key()))
                check(journal.trials(Identifier.parse("cofire:" + recipe.key())).successes() == 0, "separate trials " + route);
            if (route.equals("brook_qi_shore")) {
                List<HeatReading> trace = journal.trials(Identifier.parse("cofire:" + route)).lastHeat();
                check(trace.size() == 1 && trace.getFirst().temperature() == 400 && !trace.getFirst().burnt(), "campfire actual heat");
                cook.messages.clear();
                tap(cook, cauldron);
                check(!cook.saw("cofire.journal.last_heat"), "no heat from sibling formula");
                cook.messages.clear();
                tap(cook, cauldron);
                check(cook.saw("cofire.journal.last_heat") && cook.saw("cofire.pot.condense")
                        && !cook.saw("cofire.journal.last_success"), "route-specific heat lookup");
                // Collect a scorched second batch and browse both routes again.
                Workshop.begin(pot);
                pot.set(CofireDataComponents.FORMULA.get(), Identifier.parse("cofire:" + route));
                pot.set(CofireDataComponents.BREW.get(), 5);
                HeatReading.capture(pot, 2, 255, true);
                cook.setItemInHand(OFF_HAND, ItemStack.EMPTY);
                cook.messages.clear();
                tap(cook, cauldron);
                check(cook.saw("cofire.journal.last_success") && cook.getOffhandItem().is(MxtItems.ALCHEMY_DREGS.get()), "failure reference");
                CraftJournal.Trials counts = CraftJournal.of(cook).trials(Identifier.parse("cofire:" + route));
                JsonOps ops = JsonOps.INSTANCE;
                JsonObject encoded = CraftJournal.Trials.CODEC.encodeStart(ops, counts).getOrThrow().getAsJsonObject();
                check(counts.lastSuccess().equals(trace) && counts.lastHeat().equals(List.of(new HeatReading(2, 255, true)))
                        && CraftJournal.Trials.CODEC.parse(ops, encoded).getOrThrow().equals(counts), "preserve successful heat");
                encoded.remove("last_success");
                check(CraftJournal.Trials.CODEC.parse(ops, encoded).getOrThrow().lastSuccess().isEmpty(), "legacy heat history");
                cook.setItemInHand(OFF_HAND, out);
                for (boolean alternate : List.of(false, true)) {
                    cook.messages.clear();
                    tap(cook, cauldron);
                    check(cook.saw("cofire.journal.last_success") == alternate && cook.saw("cofire.journal.scorched") == alternate, "sibling heat isolation");
                }
            }
            doses.put(recipe.key(), out);
        }

        herbPairs(level, camp, cauldron, rank);
        Patient reader = new Patient(level, "PillReader");
        reader.setItemInHand(MAIN_HAND, ingredient("double_pot"));
        for (String route : List.of("brook_qi", "formula_2_rest", "formula_2_rest_pond", "brook_qi", "brook_qi_shore",
                "clear_lung", "clear_lung_oasis", "stone_skin", "stone_skin_ridge",
                "warm_breath", "warm_breath_root", "clear_mind", "clear_mind_snow")) {
            ItemStack pill = doses.get(route.replaceFirst("_(shore|pond|ridge|oasis|root|snow)$", "")).copy();
            reader.setItemInHand(OFF_HAND, pill);
            reader.messages.clear();
            tap(reader, cauldron);
            check(reader.saw("cofire.index.result") && reader.saw("formula_hint.cofire." + route)
                    && pill.getCount() == 1, "look up pill " + route);
            check(!reader.saw("cofire.journal.last_success") && !reader.saw("cofire.journal.last_heat")
                            && CraftJournal.of(reader).trials(Identifier.parse("cofire:" + route)).successes() == 0,
                    "received pill must not transfer research " + route);
        }

        for (int size = 1; size <= 2; size++) {
            Patient actor = new Patient(level, "Furnace");
            actor.setPos(camp.north(2).getCenter());
            actor.getData(MxtAttachments.CULTIVATION).setRealmStage(rank);
            actor.getData(SaturnAttachments.RESOURCE_HOLDER).set(qi, 20);
            BlockPos base = camp.above();
            BlockPos lid = base.above(size - 1);
            if (size == 1) rekindleLamp(actor, camp.north());
            actor.setItemInHand(MAIN_HAND, ingredient(size == 1 ? "lotus_furnace" : "great_furnace"));
            BlockPos obstruction = size == 1 ? camp : lid;
            level.setBlockAndUpdate(obstruction, Blocks.STONE.defaultBlockState());
            click(actor, camp);
            check(!actor.getMainHandItem().isEmpty() && level.isEmptyBlock(base), "blocked placement");
            if (size == 1) level.setBlockAndUpdate(camp, Blocks.CAMPFIRE.defaultBlockState());
            else level.removeBlock(lid, false);
            click(actor, camp);
            LotusFurnace.Batch batch = (LotusFurnace.Batch) level.getBlockEntity(base);
            check(batch != null && actor.getMainHandItem().isEmpty(), "place furnace " + size);
            relight(actor, camp);
            actor.setItemInHand(MAIN_HAND, ingredient("salt_glaze").copyWithCount(2));
            click(actor, base);
            click(actor, base);
            check(batch.glazed() && actor.getMainHandItem().getCount() == 1 && actor.saw("cofire.glaze.read"), "single coating");
            actor.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
            click(actor, lid);
            actor.setItemInHand(MAIN_HAND, ingredient("ginger").copyWithCount(size));
            click(actor, base);
            check(batch.stage() == 0 && actor.getMainHandItem().getCount() == size, "closed lid");
            ItemStack ginger = actor.getMainHandItem();
            actor.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
            click(actor, lid);
            actor.setItemInHand(MAIN_HAND, ginger);
            click(actor, base);
            check(batch.stage() == 1 && ginger.isEmpty(), "load furnace " + size);
            RegistryAccess registryAccess = level.registryAccess();
            CompoundTag saved = batch.saveWithFullMetadata(registryAccess);
            level.removeBlockEntity(base);
            batch = (LotusFurnace.Batch) BlockEntity.loadStatic(
                    base, level.getBlockState(base), saved, registryAccess);
            level.setBlockEntity(Objects.requireNonNull(batch));
            check(batch.glazed(), "glaze reload");
            BlockPos edge = base.relative(actor.getDirection().getOpposite(), size);
            level.setBlockAndUpdate(edge, Blocks.WATER.defaultBlockState());
            level.getBlockState(base).tick(level, base, level.getRandom());
            level.setBlockAndUpdate(edge, Blocks.AIR.defaultBlockState());
            check(!batch.glazed() && batch.stage() == 1, "water removes coating only");
            Patient visitor = new Patient(level, "Visitor");
            visitor.setPos(actor.position());
            click(visitor, lid);
            check(visitor.saw("cofire.bench.other") && batch.stage() == 1, "owner after reload");
            click(actor, lid);
            clickBody(actor, base);
            check(batch.stage() == 2, "extract");
            click(actor, lid);
            for (String key : List.of("salt", "minecraft:charcoal")) {
                actor.setItemInHand(MAIN_HAND, ingredient(key).copyWithCount(size));
                click(actor, base);
                check(actor.getMainHandItem().isEmpty(), "consume " + key);
            }
            click(actor, lid);
            clickBody(actor, base);
            check(batch.stage() == 4, "condense furnace");
            click(actor, lid);
            furnacePickup(level, actor, visitor, base, lid, batch, size, doses.get("stomach").getItem());
            Item furnaceItem = level.getBlockState(base).getBlock().asItem();
            level.destroyBlock(lid, true);
            check(level.getEntitiesOfClass(ItemEntity.class,
                            new AABB(base).inflate(4)).stream().filter(e -> e.getItem().is(furnaceItem))
                    .mapToInt(e -> e.getItem().getCount()).sum() == 1, "single furnace drop");
            check(level.isEmptyBlock(base) && level.getBlockState(camp).is(Blocks.CAMPFIRE), "remove furnace");
            level.setBlockAndUpdate(cauldron, Blocks.WATER_CAULDRON.defaultBlockState()
                    .setValue(LayeredCauldronBlock.LEVEL, 3));
            actor.setItemInHand(MAIN_HAND, ingredient(size == 1 ? "berry_still" : "great_still"));
            level.setBlockAndUpdate(camp, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
            click(actor, camp);
            check(actor.getMainHandItem().isEmpty(), "cold campfire still " + size);
            actor.setItemInHand(MAIN_HAND, ingredient("rough_7"));
            click(actor, base);
            check(actor.getMainHandItem().isEmpty(), "cold campfire ignition " + size);
            relight(actor, camp);
            for (Item item : List.of(Items.WHEAT, Items.SWEET_BERRIES)) {
                actor.setItemInHand(MAIN_HAND, new ItemStack(item, size));
                click(actor, base);
                check(actor.getMainHandItem().isEmpty(), "still input " + item);
                BerryStill.Brew brew = (BerryStill.Brew) level.getBlockEntity(base);
                check(brew.studyBonus(actor.getUUID(), level.getGameTime()) == (item == Items.WHEAT ? 0 : 1)
                        && brew.studyBonus(visitor.getUUID(), level.getGameTime()) == 0, "brewing credit");
                BlockState lit = level.getBlockState(camp);
                level.setBlockAndUpdate(camp, lit.setValue(CampfireBlock.LIT, false));
                check(brew.studyBonus(actor.getUUID(), level.getGameTime()) == 0, "cold brewing credit");
                level.setBlockAndUpdate(camp, lit);
            }
            level.getBlockState(base).tick(level, base, level.getRandom());
            check(((BerryStill.Brew) level.getBlockEntity(base)).studyBonus(actor.getUUID(), level.getGameTime()) == 0, "finished brewing credit");
            commissionWine(level, actor, base);
            Patient courier = wineCourier(level, base);
            courier.setItemInHand(MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE, size));
            Runnable rollback = snapshotStation(level, base);
            actor.setItemInHand(MAIN_HAND, new ItemStack(Items.PAPER));
            click(actor, base);
            rollback.run();
            click(courier, cauldron.above());
            check(actor.saw("cofire.still.revoked") && courier.saw("cofire.bench.other")
                    && courier.getMainHandItem().getCount() == size, "wine revocation");
            commissionWine(level, actor, base);
            BlockState ready = level.getBlockState(base);
            CompoundTag snapshot = level.getBlockEntity(base).saveWithFullMetadata(registryAccess);
            click(courier, cauldron.above());
            Item wine = ingredient("berry_wine").getItem();
            check(courier.getInventory().countItem(wine) == size, "wine count");
            level.setBlockAndUpdate(base, ready);
            level.removeBlockEntity(base);
            level.setBlockEntity(Objects.requireNonNull(BlockEntity.loadStatic(base, ready, snapshot, registryAccess)));
            visitor.setItemInHand(MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE, size));
            click(visitor, cauldron.above());
            check(visitor.getMainHandItem().getCount() == size && visitor.getInventory().countItem(wine) == 0
                    && visitor.saw("cofire.pot.settled")
                    && level.getBlockState(cauldron).getValue(LayeredCauldronBlock.LEVEL) == 3 - size, "wine rollback");
            level.destroyBlock(cauldron.above(), true);
            check(level.isEmptyBlock(base), "remove still");
            Block shelf = BuiltInRegistries.BLOCK.getOptional(Identifier.parse(size == 1 ? "cofire:drying_rack" : "cofire:wide_drying_rack")).orElseThrow();
            level.setBlockAndUpdate(base, shelf.defaultBlockState());
            DryingRack.Rack rack = (DryingRack.Rack) level.getBlockEntity(base);
            rackClaims(level, base, rack);
            for (int n = 0; n < size * 3; n++) {
                check(!rack.full(), "rack premature limit");
                rack.hang(actor, base.east(), UUID.randomUUID(), Items.PAPER.getDefaultInstance(), 80);
            }
            DryingRack.Rack restored = (DryingRack.Rack) BlockEntity.loadStatic(
                    base, level.getBlockState(base), rack.saveWithFullMetadata(registryAccess), registryAccess);
            check(restored.full() && restored.remaining().size() == size * 3, "rack capacity after reload");
            level.removeBlock(base, false);
        }
        deskTest(level, camp.above(3));
        Patient smith = new Patient(level, "FreeSmith");
        smith.setPos(camp.north().getCenter());
        BlockPos anvil = camp.above();
        level.setBlockAndUpdate(anvil, CofireBlocks.FORGE_BENCH.get().defaultBlockState());
        smith.setItemInHand(MAIN_HAND, new ItemStack(Items.IRON_INGOT, 3));
        smith.setItemInHand(OFF_HAND, new ItemStack(Items.STICK, 2));
        FormationWorldAttachment benchWards = level.getData(MxtAttachments.FORMATION_WORLD);
        BlockPos boundary = anvil.east(5);
        check(benchWards.put(boundary, WardTests.protection()), "protect bench");
        try {
            click(smith, anvil);
            check(smith.getMainHandItem().getCount() == 3 && smith.getOffhandItem().getCount() == 2, "protected free forge");
        } finally {
            benchWards.remove(boundary);
        }
        click(smith, anvil);
        ItemStack axe = smith.getOffhandItem();
        check(axe.is(Items.IRON_AXE) && smith.getMainHandItem().isEmpty(), "free forge axe");
        int durability = axe.getMaxDamage();
        for (String material : List.of("ringing_iron", "minecraft:amethyst_shard", "minecraft:diamond")) {
            smith.setItemInHand(MAIN_HAND, ingredient(material));
            click(smith, anvil);
            check(smith.getMainHandItem().isEmpty(), "inlay " + material);
        }
        smith.setItemInHand(MAIN_HAND, ingredient("minecraft:redstone"));
        click(smith, anvil);
        check(axe.getMaxDamage() > durability && smith.getMainHandItem().is(Items.REDSTONE), "temper cap");
        DataComponentType<ItemAttributeModifiers> modifiers = DataComponents.ATTRIBUTE_MODIFIERS;
        check(axe.get(modifiers).modifiers().stream().filter(m -> m.modifier().id().getNamespace().equals("cofire")).count() == 2,
                "retain both temper modifiers");
        roughWork(smith, anvil, axe);
        echoWork(smith, anvil);
        lensWork(smith, anvil);
        for (int side : new int[]{0, 2}) {
            smith.setItemInHand(MAIN_HAND, new ItemStack(Items.DIAMOND, side == 0 ? 2 : 3));
            smith.setItemInHand(OFF_HAND, new ItemStack(Items.STICK, side == 0 ? 1 : 2));
            smith.gameMode.useItemOn(smith, level, smith.getMainHandItem(), MAIN_HAND, new BlockHitResult(
                    anvil.getCenter().add((side - 1) * .34, .5, 0), Direction.UP, anvil, false));
            check(smith.getOffhandItem().is(side == 0 ? Items.DIAMOND_SWORD : Items.DIAMOND_PICKAXE), "shape " + side);
        }
        level.setBlockAndUpdate(camp, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        smith.setItemInHand(MAIN_HAND, new ItemStack(Items.REDSTONE, 2));
        click(smith, anvil);
        check(smith.getMainHandItem().getCount() == 2, "unlit bench");
        level.setBlockAndUpdate(camp, Blocks.CAMPFIRE.defaultBlockState());
        click(smith, anvil);
        click(smith, anvil);
        check(smith.getMainHandItem().isEmpty() && smith.getOffhandItem().get(modifiers).modifiers().stream()
                .filter(m -> m.modifier().id().getNamespace().equals("cofire")).count() == 2, "repeated redstone");
        level.removeBlock(anvil, false);
        Patient cold = new Patient(level, "Winter");
        cold.getData(MxtAttachments.CULTIVATION).setRealmStage(rank);
        ItemStack thaw = doses.get("stomach");
        ItemStack ward = doses.get("travel");
        check(PillService.check(cold, thaw).isPresent(), "thaw requires frost");
        cold.setRemainingFireTicks(100);
        cold.setTicksFrozen(100);
        check(PillService.check(cold, thaw).isPresent() && PillService.check(cold, ward).isPresent(), "burning blocks warmth");
        cold.clearFire();
        cold.consume(thaw);
        check(cold.getTicksFrozen() == 0 && PillService.toxicity(cold) == 5, "thaw once");
        cold.consume(ward);
        Holder.Reference<MobEffect> protection = level.registryAccess().lookupOrThrow(Registries.MOB_EFFECT)
                .getOrThrow(ResourceKey.create(Registries.MOB_EFFECT, Identifier.parse("cofire:frost_ward")));
        check(cold.getEffect(protection).getDuration() == 600, "thirty second frost ward");
        cold.setTicksFrozen(120);
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Pre(cold));
        check(cold.getTicksFrozen() == 0, "ward blocks renewed frost");
        cold.removeEffect(protection);
        cold.setTicksFrozen(100);
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Pre(cold));
        check(cold.getTicksFrozen() == 100, "no lingering ward");

        Patient patient = new Patient(level, "Apothecary");
        patient.setPos(camp.south().getCenter());
        patient.getData(MxtAttachments.CULTIVATION).setRealmStage(rank);
        ResourceHolderAttachment resources = patient.getData(SaturnAttachments.RESOURCE_HOLDER);
        resources.set(qi, 20);
        ItemStack poison = doses.get("swamp_bile");
        check(PillService.check(patient, poison).isPresent(), "healthy refused");
        patient.addEffect(new MobEffectInstance(MobEffects.POISON, 200));
        patient.consume(poison);
        check(!patient.hasEffect(MobEffects.POISON) && PillService.toxicity(patient) == 5, "poison removed");
        for (Holder<MobEffect> symptom : List.of(MobEffects.BLINDNESS, MobEffects.NAUSEA)) {
            String key = symptom == MobEffects.BLINDNESS ? "pollen_wash" : "sweat_pill";
            ItemStack pill = doses.get(key);
            level.setBlockAndUpdate(patient.blockPosition().above(2), Blocks.STONE.defaultBlockState());
            PillService.modify(patient, PillService.ModifyMode.SET, 0);
            check(PillService.check(patient, pill).isPresent(), "missing symptom " + key);
            patient.addEffect(new MobEffectInstance(symptom, 200));
            // Lighting can still be updating in this tick. A separate shaded box is checked below.
        }
        patient.setRemainingFireTicks(60);
        patient.consume(doses.get("fire_shed"));
        check(!patient.isOnFire(), "extinguish");

        ItemStack ration = doses.get("march_food");
        patient.getFoodData().setFoodLevel(10);
        patient.getFoodData().setSaturation(1);
        patient.consume(ration);
        check(patient.getFoodData().getFoodLevel() == 14 && patient.getFoodData().getSaturationLevel() == 1, "ration");
        Holder.Reference<MobEffect> sprintGate = level.registryAccess().lookupOrThrow(Registries.MOB_EFFECT)
                .getOrThrow(ResourceKey.create(Registries.MOB_EFFECT, Identifier.parse("cofire:digesting_ration")));
        check(patient.hasEffect(sprintGate) && PillService.check(patient, ration).isPresent(), "ration gate");
        patient.setSprinting(true);
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Pre(patient));
        check(!patient.isSprinting(), "sprint stopped");

        ItemStack brook = doses.get("brook_qi");
        patient.setOnGround(true);
        patient.consume(brook);
        check(AlchemyMedicines.treating(patient) && resources.get(qi) == 20, "pending brook");
        check(PillService.check(patient, brook).isPresent(), "brook reentry blocked");
        helper.runAfterDelay(40, () -> {
            patient.pulse();
            check(!AlchemyMedicines.treating(patient) && resources.get(qi) == 28, "brook completed");
            check(PillService.check(patient, brook).isPresent(), "brook cooldown");
        });

        Patient interrupted = new Patient(level, "Interrupted");
        interrupted.setPos(camp.south().getCenter());
        interrupted.getData(MxtAttachments.CULTIVATION).setRealmStage(rank);
        interrupted.getData(SaturnAttachments.RESOURCE_HOLDER).set(qi, 20);
        interrupted.setOnGround(true);
        interrupted.consume(brook);
        interrupted.setPos(interrupted.position().add(.25, 0, 0));
        interrupted.pulse();
        check(!AlchemyMedicines.treating(interrupted)
                && interrupted.getData(SaturnAttachments.RESOURCE_HOLDER).get(qi) == 20, "movement cancels");

        Patient healing = new Patient(level, "Healing");
        healing.getData(MxtAttachments.CULTIVATION).setRealmStage(rank);
        healing.setHealth(12);
        healing.consume(doses.get("formula_2_rest"));
        Patient interruptedHealing = new Patient(level, "Burning");
        interruptedHealing.getData(MxtAttachments.CULTIVATION).setRealmStage(rank);
        interruptedHealing.setHealth(12);
        interruptedHealing.consume(doses.get("formula_2_rest"));
        interruptedHealing.setRemainingFireTicks(20);
        interruptedHealing.pulse();
        check(!AlchemyMedicines.treating(interruptedHealing) && interruptedHealing.getHealth() == 12 && AlchemyMedicines.remainingPulses(interruptedHealing) == 0, "fire cancels");
        helper.runAfterDelay(80, () -> {
            healing.pulse();
            check(healing.getHealth() == 13 && AlchemyMedicines.remainingPulses(healing) == 2, "heal first");
        });
        helper.runAfterDelay(160, () -> {
            healing.pulse();
            check(healing.getHealth() == 14 && AlchemyMedicines.remainingPulses(healing) == 1, "heal second");
        });
        helper.runAfterDelay(240, () -> {
            healing.pulse();
            check(healing.getHealth() == 15 && !AlchemyMedicines.treating(healing) && AlchemyMedicines.remainingPulses(healing) == 0, "heal third");
        });
        helper.runAfterDelay(246, () -> {
            for (Holder<MobEffect> symptom : List.of(MobEffects.BLINDNESS, MobEffects.NAUSEA)) {
                String key = symptom == MobEffects.BLINDNESS ? "pollen_wash" : "sweat_pill";
                PillService.modify(patient, PillService.ModifyMode.SET, 0);
                patient.consume(doses.get(key));
                check(!patient.hasEffect(symptom), "symptom removed " + key);
            }
            helper.succeed();
        });
    }

    private static void lensWork(Patient smith, BlockPos anvil) {
        ServerLevel level = smith.level();
        BlockPos pot = anvil.east();
        BlockPos other = anvil.west();
        Map<BlockPos, BlockState> saved = Stream.of(pot, pot.below(), other, anvil.below())
                .collect(Collectors.toMap(pos -> pos, level::getBlockState));
        BiConsumer<BlockPos, Integer> hit = (pos, side) -> smith.gameMode.useItemOn(smith, level,
                smith.getMainHandItem(), MAIN_HAND, new BlockHitResult(pos.getCenter().add(side * .34, .5, 0), Direction.UP, pos, false));
        var tester = new Patient(level, "LensReader") {
            @Override
            public void sendSystemMessage(@NonNull Component message, boolean overlay) {
                this.messages.add(message);
            }
        };
        tester.setPos(smith.position());
        tester.setShiftKeyDown(true);
        smith.setShiftKeyDown(true);
        level.setBlockAndUpdate(pot.below(), Blocks.POLISHED_ANDESITE.defaultBlockState());
        level.setBlockAndUpdate(pot, Blocks.CAULDRON.defaultBlockState());
        Item lens = ingredient("clear_lens").getItem();
        for (String material : List.of("rough_9", "mirror_kernel", "mirror_bean", "lens", "herb_glow", "herb_star")) {
            smith.setItemInHand(MAIN_HAND, ingredient(material));
            smith.setItemInHand(OFF_HAND, ingredient("char"));
            hit.accept(pot, -1);
            hit.accept(pot, 1);
            check(smith.getOffhandItem().is(ingredient("char").getItem()), "wrong liquid");
            smith.setItemInHand(OFF_HAND, ingredient(material.equals("rough_9") ? "rough_5" : material.equals("lens") ? "drop" : "clear_dew"));
            hit.accept(pot, 1);
            check(!smith.getOffhandItem().isEmpty(), "missing grind");
            hit.accept(pot, -1);
            hit.accept(pot, 1);
            check(smith.getMainHandItem().is(lens) && smith.getOffhandItem().isEmpty(), "polish " + material);
        }
        smith.setShiftKeyDown(false);
        smith.setItemInHand(MAIN_HAND, ingredient("alloy"));
        smith.setItemInHand(OFF_HAND, new ItemStack(lens, 2));
        hit.accept(anvil, -1);
        hit.accept(anvil, 1);
        check(smith.getOffhandItem().getCount() == 2, "hot mount");
        level.setBlockAndUpdate(anvil.below(), Blocks.STONE.defaultBlockState());
        hit.accept(anvil, 1);
        check(smith.getOffhandItem().getCount() == 2, "missing west");
        hit.accept(anvil, -1);
        hit.accept(anvil, 1);
        check(smith.getOffhandItem().isEmpty() && smith.getMainHandItem().is(ingredient("arr_eye").getItem()), "mount");
        tester.setItemInHand(MAIN_HAND, smith.getMainHandItem().copy());
        level.setBlockAndUpdate(other, Blocks.WATER_CAULDRON.defaultBlockState());
        click(tester, pot);
        level.setBlockAndUpdate(pot, Blocks.WATER_CAULDRON.defaultBlockState());
        click(tester, other);
        check(tester.saw("cofire.lens.same"), "re-read first endpoint");
        click(tester, other);
        level.setBlockAndUpdate(pot, Blocks.CAULDRON.defaultBlockState());
        click(tester, pot);
        check(tester.saw("cofire.lens.different") && tester.getMainHandItem().getCount() == 1, "water mismatch");
        tester.messages.clear();
        level.setBlockAndUpdate(other, Blocks.FURNACE.defaultBlockState());
        click(tester, other);
        click(tester, pot);
        check(tester.saw("cofire.lens.mismatch"), "unlike endpoints");
        level.setBlockAndUpdate(pot, Blocks.FURNACE.defaultBlockState().setValue(
                BlockStateProperties.LIT, true));
        click(tester, pot);
        check(tester.saw("cofire.lens.different"), "compare lit furnaces");
        tester.messages.clear();
        level.setBlockAndUpdate(pot, Blocks.TARGET.defaultBlockState());
        level.setBlockAndUpdate(other, Blocks.TARGET.defaultBlockState());
        click(tester, pot);
        click(tester, other);
        check(tester.saw("cofire.lens.same"), "compare unpowered targets");
        click(tester, pot);
        level.setBlock(other, Blocks.TARGET.defaultBlockState().setValue(
                BlockStateProperties.POWER, 9), 2);
        click(tester, other);
        check(tester.saw("cofire.lens.different"), "compare target power");
        saved.forEach(level::setBlockAndUpdate);
    }

    private static void echoWork(Patient smith, BlockPos anvil) {
        ServerLevel level = smith.level();
        IntConsumer hit = side -> smith.gameMode.useItemOn(smith, level, smith.getMainHandItem(), MAIN_HAND,
                new BlockHitResult(anvil.getCenter().add(side * .34, .5, 0), Direction.UP, anvil, false));
        Item alloy = ingredient("alloy").getItem();
        for (String flux : List.of("echo_reed", "reed", "rough_1")) {
            ItemStack catalyst = ingredient(flux.equals("rough_1") ? "rough_2" : "char");
            ItemStack iron = ingredient(flux.equals("reed") ? "iron" : "ringing_iron");
            smith.setItemInHand(MAIN_HAND, iron);
            smith.setItemInHand(OFF_HAND, ingredient(flux));
            hit.accept(0);
            smith.getInventory().add(catalyst.copy());
            hit.accept(-1);
            hit.accept(1);
            check(!iron.isEmpty() && !smith.getOffhandItem().isEmpty(), "missing catalyst cannot start");
            hit.accept(0);
            hit.accept(1);
            check(!iron.isEmpty() && !smith.getOffhandItem().isEmpty(), "no skipped fold");
            hit.accept(-1);
            BlockState heat = level.getBlockState(anvil.below());
            level.setBlockAndUpdate(anvil.below(), Blocks.STONE.defaultBlockState());
            hit.accept(1);
            level.setBlockAndUpdate(anvil.below(), heat);
            hit.accept(1);
            check(!iron.isEmpty() && smith.getInventory().countItem(catalyst.getItem()) == 1, "cold seam resets");
            hit.accept(0);
            hit.accept(-1);
            hit.accept(1);
            check(smith.getMainHandItem().is(alloy) && smith.getMainHandItem().getCount() == 1
                    && smith.getOffhandItem().isEmpty() && smith.getInventory().countItem(catalyst.getItem()) == 0, "echo route " + flux);
            ItemStack sword = Items.IRON_SWORD.getDefaultInstance();
            smith.setItemInHand(OFF_HAND, sword);
            hit.accept(0);
            ItemAttributeModifiers mods = sword.get(DataComponents.ATTRIBUTE_MODIFIERS);
            check(smith.getMainHandItem().isEmpty() && mods.modifiers().stream()
                    .filter(m -> m.modifier().id().getNamespace().equals("cofire")).count() == 2
                    && sword.getOrDefault(CofireDataComponents.TEMPER.get(), 0) == 1, "echo edge");
        }
    }

    private static void repairArmor(Patient smith, BlockPos anvil, ItemStack axe) {
        ServerLevel level = smith.level();
        CraftingInput input = CraftingInput.of(1, 1, List.of(ingredient("beast_goat_a")));
        ItemStack parts = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
                .orElseThrow().value().assemble(input).copyWithCount(5);
        smith.setItemInHand(MAIN_HAND, parts);
        int damage = axe.getDamageValue();
        click(smith, anvil);
        check(parts.getCount() == 5 && axe.getDamageValue() == damage, "inlay rejected axe");
        BlockState fire = level.getBlockState(anvil.below());
        ItemStack helm = Items.IRON_HELMET.getDefaultInstance();
        helm.setDamageValue(10);
        smith.setItemInHand(OFF_HAND, helm);
        level.setBlockAndUpdate(anvil.below(), Blocks.STONE.defaultBlockState());
        click(smith, anvil);
        check(parts.getCount() == 5 && helm.getDamageValue() == 10, "cold armor repair");
        level.setBlockAndUpdate(anvil.below(), fire);
        for (Item item : List.of(Items.LEATHER_HELMET, Items.DIAMOND_CHESTPLATE, Items.IRON_LEGGINGS, Items.GOLDEN_BOOTS)) {
            ItemStack armor = item.getDefaultInstance();
            armor.set(CofireDataComponents.TEMPER.get(), 1);
            smith.setItemInHand(OFF_HAND, armor);
            int count = parts.getCount();
            click(smith, anvil);
            check(parts.getCount() == count, "inlay wasted on intact armor");
            int worn = item == Items.GOLDEN_BOOTS ? 1 : armor.getMaxDamage() - 1;
            armor.setDamageValue(worn);
            ItemStack expected = armor.copy();
            expected.setDamageValue(worn - Math.min(worn, Math.min(48, armor.getMaxDamage() / 8)));
            click(smith, anvil);
            check(parts.getCount() == count - 1 && ItemStack.matches(expected, smith.getOffhandItem()), "inlay " + item);
        }
    }

    private static void roughWork(Patient smith, BlockPos anvil, ItemStack axe) {
        ServerLevel level = smith.level();
        RecipeManager manager = level.getServer().getRecipeManager();
        int[] sizes = {4, 6, 4, 5, 5, 5, 5, 4, 4, 4, 7, 8, 8, 7, 10};
        HashSet<Item> seen = new HashSet<>();
        for (int n = 0; n < sizes.length; n++) {
            TagKey<Item> tag = CofireItemTags.rough(n);
            HolderSet.Named<Item> members = BuiltInRegistries.ITEM.getOrThrow(tag);
            check(members.size() == sizes[n], "rough inputs " + n);
            for (Holder<Item> holder : members) {
                check(seen.add(holder.value()), "duplicate rough input");
                if (n == 1) {
                    smith.setItemInHand(MAIN_HAND, holder.value().getDefaultInstance());
                    smith.setItemInHand(OFF_HAND, Items.COPPER_INGOT.getDefaultInstance());
                    smith.getInventory().add(ingredient("char"));
                    click(smith, anvil);
                    check(smith.getMainHandItem().is(ingredient("rough_1").getItem())
                            && smith.getOffhandItem().isEmpty(), "solder input " + holder);
                    continue;
                }
                CraftingInput input = CraftingInput.of(1, 1, List.of(holder.value().getDefaultInstance()));
                ItemStack output = manager.getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow().value().assemble(input);
                check(output.is(ingredient("rough_" + n).getItem()) && output.getCount() == 1, "rough output " + n);
            }
        }
        SingleRecipeInput coal = new SingleRecipeInput(Items.CHARCOAL.getDefaultInstance());
        ItemStack fuel = manager.getRecipeFor(RecipeType.SMELTING, coal, level).orElseThrow().value().assemble(coal);
        check(fuel.is(ingredient("char").getItem()), "charcoal refining");
        smith.setItemInHand(MAIN_HAND, ingredient("ore_night"));
        smith.setItemInHand(OFF_HAND, Items.COPPER_INGOT.getDefaultInstance());
        click(smith, anvil);
        check(smith.getMainHandItem().is(ingredient("ore_night").getItem()) && smith.getOffhandItem().is(Items.COPPER_INGOT), "missing fuel");
        smith.getInventory().add(fuel);
        click(smith, anvil);
        check(smith.getMainHandItem().is(ingredient("rough_1").getItem()) && smith.getOffhandItem().isEmpty()
                && smith.getInventory().countItem(ingredient("char").getItem()) == 0, "solder costs");
        smith.setItemInHand(OFF_HAND, axe);
        click(smith, anvil);
        check(!smith.getMainHandItem().isEmpty(), "no wasted solder");
        axe.setDamageValue(100);
        ItemAttributeModifiers before = axe.get(DataComponents.ATTRIBUTE_MODIFIERS);
        click(smith, anvil);
        check(axe.getDamageValue() == 100 - axe.getMaxDamage() / 4 && smith.getMainHandItem().isEmpty()
                && before.equals(axe.get(DataComponents.ATTRIBUTE_MODIFIERS)), "repair tempered axe");
        repairArmor(smith, anvil, axe);
    }
}
