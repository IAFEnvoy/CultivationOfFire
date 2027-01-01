package com.iafenvoy.cofire.registry;

import com.iafenvoy.cofire.CultivationOfFire;
import com.iafenvoy.cofire.block.BerryStill;
import com.iafenvoy.cofire.block.LotusFurnace;
import com.iafenvoy.cofire.block.VeinBlock;
import com.iafenvoy.cofire.block.VeinBlock.Tool;
import com.iafenvoy.cofire.block.VeinSite;
import com.iafenvoy.cofire.crafting.DryingRack;
import com.iafenvoy.cofire.crafting.Inkstone;
import com.iafenvoy.cofire.crafting.ScriptDesk;
import com.iafenvoy.cofire.forge.ForgeBench;
import com.iafenvoy.cofire.forge.ProofStand;
import com.iafenvoy.cofire.registry.tag.CofireBlockTags;
import com.iafenvoy.cofire.talisman.RainLamp;
import com.iafenvoy.mxt.data.alchemy.SpiritHerb;
import com.iafenvoy.mxt.runtime.alchemy.SpiritHerbGrowthService;
import com.iafenvoy.mxt.runtime.alchemy.SpiritHerbService;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jspecify.annotations.NonNull;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;

public final class CofireBlocks {
    public static final DeferredRegister.Blocks REGISTRY = DeferredRegister.createBlocks(CultivationOfFire.MOD_ID);

    public static final DeferredBlock<DryingRack> DRYING_RACK = register("drying_rack", p -> new DryingRack(p.strength(2).sound(SoundType.WOOD)));
    public static final DeferredBlock<DryingRack> WIDE_RACK = register("wide_drying_rack", p -> new DryingRack(p.noOcclusion().strength(2).sound(SoundType.WOOD)));
    public static final DeferredBlock<ForgeBench> FORGE_BENCH = register("forge_bench", p -> new ForgeBench(p.noOcclusion().strength(3).sound(SoundType.METAL)));
    public static final DeferredBlock<ProofStand> PROOF_STAND = register("proof_stand", p -> new ProofStand(p.noOcclusion().strength(2).sound(SoundType.WOOD)));
    public static final DeferredBlock<RainLamp> RAIN_LAMP = register("rain_lamp", RainLamp::new);
    public static final DeferredBlock<ScriptDesk> SCRIPT_DESK = register("script_desk",
            p -> new ScriptDesk(p.strength(2).noOcclusion().sound(SoundType.WOOD)
                    .pushReaction(PushReaction.BLOCK)));
    public static final DeferredBlock<ScriptDesk> LINGWEN_DESK = register("lingwen_desk", ScriptDesk::wide);
    public static final DeferredBlock<ScriptDesk> TIANYAN_DESK = register("tianyan_desk", ScriptDesk::wide);
    public static final DeferredBlock<ScriptDesk.Wing> DESK_WING = register("desk_wing", ScriptDesk.Wing::new);
    public static final DeferredBlock<BerryStill> BERRY_STILL = register("berry_still",
            p -> new BerryStill(p.strength(2.5F).sound(SoundType.COPPER).noOcclusion()
                    .pushReaction(PushReaction.BLOCK)));
    public static final DeferredBlock<BerryStill> GREAT_STILL = register("great_still",
            p -> new BerryStill(p.strength(3).sound(SoundType.COPPER).noOcclusion()
                    .pushReaction(PushReaction.BLOCK), 2));
    public static final DeferredBlock<LotusFurnace> LOTUS_FURNACE = register("lotus_furnace",
            p -> new LotusFurnace(p.strength(3).sound(SoundType.COPPER).noOcclusion()
                    .pushReaction(PushReaction.BLOCK)));
    public static final DeferredBlock<LotusFurnace.Large> GREAT_FURNACE = register("great_furnace",
            p -> new LotusFurnace.Large(p.strength(4).sound(SoundType.COPPER).noOcclusion()
                    .pushReaction(PushReaction.BLOCK)));
    public static final DeferredBlock<Block> BOLT_GLASS = register("ore_bolt", p -> new Block(p.strength(1.2F).sound(SoundType.GLASS)));
    public static final DeferredBlock<Inkstone> INKSTONE = register("inkstone", p -> new Inkstone(p.strength(2).sound(SoundType.STONE)));
    public static final DeferredBlock<Block> RINGING_ORE = register("ringing_ore", p -> new Block(p.strength(3, 3).requiresCorrectToolForDrops().sound(SoundType.STONE)));
    public static final DeferredBlock<Block> CINNABAR_ORE = register("cinnabar_ore", p -> new Block(p.strength(3, 3).requiresCorrectToolForDrops().sound(SoundType.STONE)));
    public static final DeferredBlock<Block> GLASS_SEDGE_PATCH = register("glass_sedge_patch", p -> new Herb(p.noCollision().noOcclusion().instabreak().sound(SoundType.GRASS)));
    public static final DeferredBlock<Block> BELL = register("bell", p -> new Herb(p.noCollision().noOcclusion().instabreak().sound(SoundType.GRASS)));
    public static final DeferredBlock<Block> SNOW_CUP = register("snow_cup", p -> new Herb(p.noCollision().noOcclusion().instabreak().sound(SoundType.GRASS)));
    public static final DeferredBlock<Block> MIRROR_BEAN = register("mirror_bean", p -> new Herb(p.noCollision().noOcclusion().instabreak().sound(SoundType.GRASS)));
    public static final DeferredBlock<Block> HERB_RIFT = register("herb_rift", p -> new Herb(p.noCollision().noOcclusion().instabreak().sound(SoundType.GRASS)));

    // Wild crops
    public static final DeferredBlock<Block> CROP_HERB_STITCH = plant("herb_stitch", "earth");

    public static final DeferredBlock<Block> CROP_HERB_COOL = plant("herb_cool", "shore");
    public static final DeferredBlock<Block> CROP_HERB_PEPPER = plant("herb_pepper", "earth");
    public static final DeferredBlock<Block> CROP_HERB_SLEEP = plant("herb_sleep", "earth");
    public static final DeferredBlock<Block> CROP_HERB_STRAW = plant("herb_straw", "earth");
    public static final DeferredBlock<Block> CROP_HERB_EYE = plant("herb_eye", "earth");
    public static final DeferredBlock<Block> CROP_HERB_CUT = plant("herb_cut", "earth");
    public static final DeferredBlock<Block> CROP_HERB_MINT = plant("herb_mint", "shore");
    public static final DeferredBlock<Block> CROP_TIDAL = plant("tidal", "shore");
    public static final DeferredBlock<Block> CROP_SNOW = plant("snow", "cold");

    public static final DeferredBlock<Block> CROP_GINGER = plant("ginger", "rock");

    public static final DeferredBlock<Block> CROP_MOON = plant("moon", "earth");
    public static final DeferredBlock<Block> CROP_RUSH = plant("rush", "shore");
    public static final DeferredBlock<Block> CROP_LENS = plant("lens", "shore");
    public static final DeferredBlock<Block> CROP_CLOT_SEED = plant("clot_seed", "rock");
    public static final DeferredBlock<Block> CROP_BELL = plant("bell", "earth");
    public static final DeferredBlock<Block> CROP_PINE = plant("pine", "cold");
    public static final DeferredBlock<Block> CROP_REED = plant("reed", "shore");
    public static final DeferredBlock<Block> CROP_MOSS = plant("moss", "rock");
    public static final DeferredBlock<Block> CROP_ORCHID = plant("orchid", "shore");
    public static final DeferredBlock<Block> CROP_HERB_WILLOW = plant("herb_willow", "shore");
    public static final DeferredBlock<Block> CROP_HERB_LOTUS = plant("herb_lotus", "shore");
    public static final DeferredBlock<Block> CROP_HERB_FAN = plant("herb_fan", "rock");
    public static final DeferredBlock<Block> CROP_HERB_ICICLE = plant("herb_icicle", "cold");
    public static final DeferredBlock<Block> CROP_HERB_CINDER = plant("herb_cinder", "shore");
    public static final DeferredBlock<Block> CROP_HERB_WICK = plant("herb_wick", "shore");
    public static final DeferredBlock<Block> CROP_HERB_VEIL = plant("herb_veil", "rock");
    public static final DeferredBlock<Block> CROP_HERB_HUSH = plant("herb_hush", "earth");
    public static final DeferredBlock<Block> CROP_HERB_SPONGE = plant("herb_sponge", "shore");
    public static final DeferredBlock<Block> CROP_HERB_SALTB = plant("herb_saltb", "shore");
    public static final DeferredBlock<Block> CROP_HERB_GLASS = plant("herb_glass", "shore");
    public static final DeferredBlock<Block> CROP_HERB_TEAR = plant("herb_tear", "shore");
    public static final DeferredBlock<Block> CROP_HERB_BEAN = plant("herb_bean", "rock");
    public static final DeferredBlock<Block> CROP_HERB_THORN = plant("herb_thorn", "earth");
    public static final DeferredBlock<Block> CROP_HERB_HORN = plant("herb_horn", "rock");
    public static final DeferredBlock<Block> CROP_HERB_TONGUE = plant("herb_tongue", "shore");
    public static final DeferredBlock<Block> CROP_HERB_SCAB = plant("herb_scab", "rock");
    public static final DeferredBlock<Block> CROP_HERB_GRAFT = plant("herb_graft", "earth");
    public static final DeferredBlock<Block> CROP_HERB_SHELL = plant("herb_shell", "shore");
    public static final DeferredBlock<Block> CROP_HERB_ASH = plant("herb_ash", "shore");
    public static final DeferredBlock<Block> CROP_HERB_BARK = plant("herb_bark", "rock");
    public static final DeferredBlock<Block> CROP_HERB_SCALE = plant("herb_scale", "rock");
    public static final DeferredBlock<Block> CROP_HERB_SANDAL = plant("herb_sandal", "earth");
    public static final DeferredBlock<Block> CROP_HERB_DREAM = plant("herb_dream", "rock");
    public static final DeferredBlock<Block> CROP_HERB_FELT = plant("herb_felt", "earth");
    public static final DeferredBlock<Block> CROP_HERB_LIME = plant("herb_lime", "rock");
    public static final DeferredBlock<Block> CROP_HERB_OWL = plant("herb_owl", "rock");
    public static final DeferredBlock<Block> CROP_HERB_GLOW = plant("herb_glow", "rock");
    public static final DeferredBlock<Block> CROP_HERB_INKB = plant("herb_inkb", "rock");
    public static final DeferredBlock<Block> CROP_HERB_CLAY = plant("herb_clay", "shore");
    public static final DeferredBlock<Block> CROP_HERB_WIND = plant("herb_wind", "rock");
    public static final DeferredBlock<Block> CROP_HERB_FOX = plant("herb_fox", "shore");
    public static final DeferredBlock<Block> CROP_HERB_SEAM = plant("herb_seam", "rock");
    public static final DeferredBlock<Block> CROP_HERB_WAX = plant("herb_wax", "cold");
    public static final DeferredBlock<Block> CROP_HERB_COAL = plant("herb_coal", "rock");
    public static final DeferredBlock<Block> CROP_HERB_CHIME = plant("herb_chime", "rock");
    public static final DeferredBlock<Block> CROP_HERB_SAND = plant("herb_sand", "shore");
    public static final DeferredBlock<Block> CROP_HERB_MICA = plant("herb_mica", "rock");
    public static final DeferredBlock<Block> CROP_HERB_WOLF = plant("herb_wolf", "shore");
    public static final DeferredBlock<Block> CROP_HERB_WAKE = plant("herb_wake", "rock");
    public static final DeferredBlock<Block> CROP_HERB_PITH = plant("herb_pith", "cold");
    public static final DeferredBlock<Block> CROP_HERB_CRATER = plant("herb_crater", "rock");
    public static final DeferredBlock<Block> CROP_HERB_BLOOD = plant("herb_blood", "earth");
    public static final DeferredBlock<Block> CROP_HERB_NEST = plant("herb_nest", "rock");
    public static final DeferredBlock<Block> CROP_HERB_VENT = plant("herb_vent", "rock");
    public static final DeferredBlock<Block> CROP_HERB_MIRROR = plant("herb_mirror", "rock");
    public static final DeferredBlock<Block> CROP_HERB_CORAL = plant("herb_coral", "shore");
    public static final DeferredBlock<Block> CROP_HERB_BELLB = plant("herb_bellb", "rock");
    public static final DeferredBlock<Block> CROP_HERB_HINGE = plant("herb_hinge", "shore");
    public static final DeferredBlock<Block> CROP_HERB_FROST = plant("herb_frost", "shore");
    public static final DeferredBlock<Block> CROP_HERB_SUN = plant("herb_sun", "shore");
    public static final DeferredBlock<Block> CROP_HERB_ANCHOR = plant("herb_anchor", "shore");
    public static final DeferredBlock<Block> CROP_HERB_DROUGHT = plant("herb_drought", "shore");
    public static final DeferredBlock<Block> CROP_HERB_RIFT = plant("herb_rift", "rock");
    public static final DeferredBlock<Block> CROP_HERB_SEAL = plant("herb_seal", "rock");
    public static final DeferredBlock<Block> CROP_HERB_ECHO = plant("herb_echo", "shore");
    public static final DeferredBlock<Block> CROP_HERB_SHADE = plant("herb_shade", "rock");
    public static final DeferredBlock<Block> CROP_HERB_KILN = plant("herb_kiln", "rock");
    public static final DeferredBlock<Block> CROP_HERB_BANK = plant("herb_bank", "shore");
    public static final DeferredBlock<Block> CROP_HERB_STAR = plant("herb_star", "rock");
    public static final DeferredBlock<Block> CROP_HERB_BREATH = plant("herb_breath", "rock");
    public static final DeferredBlock<Block> CROP_HERB_ROOT = plant("herb_root", "rock");
    public static final DeferredBlock<Block> CROP_HERB_TWIN = plant("herb_twin", "shore");
    public static final DeferredBlock<Block> CROP_HERB_KNOT = plant("herb_knot", "shore");

    // Mineral veins
    public static final DeferredBlock<Block> VEIN_SLAG = register("rbc_vein/slag", p -> vein(p, VeinSite.ANY, Tool.PICK1, CofireItems.ORE_SLAG));
    public static final DeferredBlock<Block> VEIN_SHELL = register("rbc_vein/shell", p -> vein(p, VeinSite.ANY, Tool.PICK2, CofireItems.ORE_SHELL));
    public static final DeferredBlock<Block> VEIN_SAND = register("rbc_vein/sand", p -> vein(p, VeinSite.ANY, Tool.BRUSH, CofireItems.ORE_SAND));
    public static final DeferredBlock<Block> VEIN_RED = register("rbc_vein/red", p -> vein(p, VeinSite.ANY, Tool.PICK2, CofireItems.ORE_RED));
    public static final DeferredBlock<Block> VEIN_WOOD = register("rbc_vein/wood", p -> vein(p, VeinSite.ANY, Tool.PICK2, CofireItems.ORE_WOOD));
    public static final DeferredBlock<Block> VEIN_WATER = register("rbc_vein/water", p -> vein(p, VeinSite.ANY, Tool.SHOVEL1, CofireItems.ORE_WATER));
    public static final DeferredBlock<Block> VEIN_EARTH = register("rbc_vein/earth", p -> vein(p, VeinSite.ANY, Tool.SHOVEL3, CofireItems.ORE_EARTH));
    public static final DeferredBlock<Block> VEIN_IRON = register("rbc_vein/iron", p -> vein(p, VeinSite.ANY, Tool.PICK3, CofireItems.ORE_IRON));
    public static final DeferredBlock<Block> VEIN_FIRE = register("rbc_vein/fire", p -> vein(p, VeinSite.ANY, Tool.SHEARS, CofireItems.ORE_FIRE));
    public static final DeferredBlock<Block> VEIN_LACE = register("rbc_vein/lace", p -> vein(p, VeinSite.ANY, Tool.SHEARS, CofireItems.ORE_LACE));
    public static final DeferredBlock<Block> VEIN_POLE = register("rbc_vein/pole", p -> vein(p, VeinSite.ANY, Tool.AXE1, CofireItems.ORE_POLE));
    public static final DeferredBlock<Block> VEIN_BLUE = register("rbc_vein/blue", p -> vein(p, VeinSite.VENTILATED, Tool.PICK3, CofireItems.ORE_BLUE));
    public static final DeferredBlock<Block> VEIN_GAP = register("rbc_vein/gap", p -> vein(p, VeinSite.ANY, Tool.STRING, CofireItems.ORE_GAP));
    public static final DeferredBlock<Block> VEIN_ROOT = register("rbc_vein/root", p -> vein(p, VeinSite.ANY, Tool.SHEARS, CofireItems.ORE_ROOT));
    public static final DeferredBlock<Block> VEIN_EMBER = register("rbc_vein/ember", p -> vein(p, VeinSite.COLD_FIRE, Tool.SHEARS, CofireItems.ORE_EMBER));
    public static final DeferredBlock<Block> VEIN_SPRING = register("rbc_vein/spring", p -> vein(p, VeinSite.ANY, Tool.AXE3, CofireItems.ORE_SPRING));
    public static final DeferredBlock<Block> VEIN_HOLLOW = register("rbc_vein/hollow", p -> vein(p, VeinSite.ANY, Tool.BOTTLE, CofireItems.ORE_HOLLOW));
    public static final DeferredBlock<Block> VEIN_FAULT = register("rbc_vein/fault", p -> vein(p, VeinSite.FAULT, Tool.PICK3, CofireItems.ORE_FAULT));
    public static final DeferredBlock<Block> VEIN_BOLT = register("rbc_vein/bolt", p -> vein(p, VeinSite.LIGHTNING, Tool.EMPTY, CofireItems.BOLT_GLASS));
    public static final DeferredBlock<Block> VEIN_RING = register("rbc_vein/ring", p -> vein(p, VeinSite.DIVERTED, Tool.PICK3, CofireItems.ORE_RING));
    public static final DeferredBlock<Block> VEIN_NIGHT = register("rbc_vein/night", p -> vein(p, VeinSite.NIGHT, Tool.COMPASS, CofireItems.ORE_NIGHT));
    public static final DeferredBlock<Block> VEIN_VOID = register("rbc_vein/void", p -> vein(p, VeinSite.ANY, Tool.SHEARS, CofireItems.ORE_VOID));
    public static final DeferredBlock<Block> VEIN_JOIN = register("rbc_vein/join", p -> vein(p, VeinSite.DOUBLE_FACE, Tool.PICK3, CofireItems.ORE_JOIN));
    public static final DeferredBlock<Block> VEIN_AXIS = register("rbc_vein/axis", p -> vein(p, VeinSite.PAIRED, Tool.AXE3, CofireItems.ORE_AXIS));

    public static <T extends Block> DeferredBlock<T> register(String path, Function<BlockBehaviour.Properties, T> factory) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("cofire", path));
        return REGISTRY.register(path, () -> factory.apply(BlockBehaviour.Properties.of().setId(key)));
    }

    private static DeferredBlock<Block> plant(String name, String soil) {
        return register("rbc/crop_" + name, p -> new Crop(p.noCollision().noOcclusion()
                .instabreak().sound(SoundType.GRASS).randomTicks(), soil));
    }

    private static VeinBlock vein(BlockBehaviour.Properties properties, VeinSite site, Tool tool, DeferredItem<Item> product) {
        properties.strength(3, 12).sound(SoundType.STONE);
        return new VeinBlock(tool.mineable() ? properties : properties.noLootTable(), tool, site, product);
    }

    private static final class Herb extends VegetationBlock {
        private static final VoxelShape SHORT = box(3, 0, 3, 13, 13, 13);
        private static final VoxelShape NORMAL = box(3, 0, 3, 13, 15, 13);
        private static final VoxelShape TALL = box(3, 0, 3, 13, 16, 13);

        @Override
        protected @NonNull VoxelShape getShape(BlockState state, @NonNull BlockGetter level, @NonNull BlockPos pos, @NonNull CollisionContext context) {
            if (state.is(SNOW_CUP.get())) return SHORT;
            return state.is(GLASS_SEDGE_PATCH.get()) ? TALL : NORMAL;
        }

        Herb(Properties props) {
            super(props);
        }

        public static final MapCodec<Herb> CODEC = simpleCodec(Herb::new);

        @Override
        protected @NonNull MapCodec<Herb> codec() {
            return CODEC;
        }

        @Override
        protected @NonNull InteractionResult useWithoutItem(@NonNull BlockState state, @NonNull Level level, @NonNull BlockPos pos, @NonNull Player player, @NonNull BlockHitResult hit) {
            if (level instanceof ServerLevel server) {
                SpiritHerbGrowthService.ageAt(server, pos, state).ifPresent(age ->
                        player.sendSystemMessage(Component.translatable("cofire.herb.age", (int) age)));
            }
            return InteractionResult.SUCCESS;
        }
    }

    public static final BooleanProperty POLLINATED = BooleanProperty.create("pollinated");
    public static final BooleanProperty CLIPPED =
            BooleanProperty.create("clipped");

    private static final class Crop extends Block {
        private static final VoxelShape[] STAGES = {
                box(5, 0, 5, 11, 4, 11), box(4, 0, 4, 12, 8, 12),
                box(3, 0, 3, 13, 13, 13), box(3, 0, 3, 13, 15, 13)
        };
        private final TagKey<Block> soil;

        Crop(Properties props, String soil) {
            super(props);
            this.soil = CofireBlockTags.plantSoil(soil);
            this.registerDefaultState(this.defaultBlockState().setValue(BlockStateProperties.AGE_3, 0)
                    .setValue(BlockStateProperties.PERSISTENT, false).setValue(CLIPPED, false).setValue(POLLINATED, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(BlockStateProperties.AGE_3, BlockStateProperties.PERSISTENT, CLIPPED, POLLINATED);
        }

        // MXT settles growth independently of random ticks. Harvest against actual age, even if the model lags.
        @Override
        protected @NonNull List<ItemStack> getDrops(BlockState state,
                                                    LootParams.@NonNull Builder params) {
            if (state.getValue(BlockStateProperties.PERSISTENT)) {
                BlockPos pos = BlockPos.containing(params.getParameter(LootContextParams.ORIGIN));
                ServerLevel server = params.getLevel();
                Optional<SpiritHerb.Growth> growth = SpiritHerbService.findBlock(server.registryAccess(), state).flatMap(h -> h.value().growth());
                double age = SpiritHerbGrowthService.ageAt(server, pos, state).orElse(0);
                boolean ripe = growth.isPresent() && age >= growth.get().matureAge();
                state = state.setValue(BlockStateProperties.AGE_3, ripe ? 3 : 0);
            }
            List<ItemStack> drops = super.getDrops(state, params);
            if (state.getValue(POLLINATED) && state.getValue(BlockStateProperties.PERSISTENT)
                    && state.getValue(BlockStateProperties.AGE_3) == 3) {
                for (ItemStack stack : drops) {
                    if (stack.is(this.asItem()) && stack.getCount() < stack.getMaxStackSize()) {
                        stack.grow(1);
                        break;
                    }
                }
            }
            return drops;
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            if (!context.getLevel().getBlockState(context.getClickedPos().below()).is(this.soil)) return null;
            return this.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true);
        }

        @Override
        protected @NonNull InteractionResult useWithoutItem(@NonNull BlockState state, @NonNull Level level, @NonNull BlockPos pos, @NonNull Player player, @NonNull BlockHitResult hit) {
            if (level instanceof ServerLevel server) {
                SpiritHerbService.findBlock(server.registryAccess(), state).flatMap(h -> h.value().growth()).ifPresent(growth ->
                        SpiritHerbGrowthService.ageAt(server, pos, state).ifPresent(age ->
                                player.sendSystemMessage(Component.translatable("cofire.herb.inspect", (int) age, growth.matureAge(),
                                        Component.translatable(age >= growth.matureAge() ? "cofire.herb.ready" : "cofire.herb.young")))));
            }
            return InteractionResult.SUCCESS;
        }

        @Override
        protected @NonNull VoxelShape getShape(BlockState state, @NonNull BlockGetter level, @NonNull BlockPos pos, @NonNull CollisionContext context) {
            return STAGES[state.getValue(BlockStateProperties.AGE_3)];
        }

        @Override
        protected void randomTick(@NonNull BlockState state, ServerLevel level, BlockPos pos, @NonNull RandomSource random) {
            if (!level.getBlockState(pos.below()).is(this.soil)) {
                level.removeBlock(pos, false);
                return;
            }
            if (!state.getValue(BlockStateProperties.PERSISTENT)) return;
            SpiritHerbService.findBlock(level.registryAccess(), state).flatMap(h -> h.value().growth()).ifPresent(growth ->
                    SpiritHerbGrowthService.ageAt(level, pos, state).ifPresent(age -> {
                        int stage = Math.clamp((int) ((age + 1e-6) * 3 / Math.max(1, growth.matureAge())), 0, 3);
                        if (stage != state.getValue(BlockStateProperties.AGE_3))
                            level.setBlockAndUpdate(pos, state.setValue(BlockStateProperties.AGE_3, stage));
                    }));
        }
    }
}
