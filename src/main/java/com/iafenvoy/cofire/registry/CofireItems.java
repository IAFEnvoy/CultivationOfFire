package com.iafenvoy.cofire.registry;

import com.iafenvoy.cofire.CultivationOfFire;
import com.iafenvoy.cofire.crafting.CombatTools;
import com.iafenvoy.cofire.crafting.CraftTools;
import com.iafenvoy.cofire.crafting.GuardTools;
import com.iafenvoy.cofire.crafting.MovementTools;
import com.iafenvoy.cofire.cultivation.PracticeNotes;
import com.iafenvoy.cofire.forge.Forge;
import com.iafenvoy.cofire.item.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jspecify.annotations.NonNull;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;

import static com.iafenvoy.cofire.registry.CofireDataComponents.*;

public final class CofireItems {
    public static final DeferredRegister.Items REGISTRY = DeferredRegister.createItems(CultivationOfFire.MOD_ID);
    static final Map<Identifier, String> GROUPS = new LinkedHashMap<>();
    public static final DeferredItem<Item> WASTE_PAPER = REGISTRY.registerSimpleItem("waste_paper");
    public static final DeferredItem<FlameEgg> FLAME_EGG = register("flame_egg", "flames", FlameEgg::new);
    public static final DeferredItem<Item> FIRE_VIAL = REGISTRY.registerSimpleItem("fire_vial", p -> p.stacksTo(1));

    public static <T extends Item> DeferredItem<T> register(String path, Function<Properties, T> factory) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("cofire", path));
        return REGISTRY.register(path, () -> factory.apply(new Properties().setId(key)));
    }

    private static DeferredItem<BlockItem> registerBlockItem(DeferredBlock<? extends Block> block) {
        return register(block.getId().getPath(), p -> new BlockItem(block.get(), p.useBlockDescriptionPrefix()));
    }

    public static final DeferredItem<Item> REED_PAPER = REGISTRY.registerSimpleItem("reed_paper");
    public static final DeferredItem<Item> CINNABAR_MATERIAL = REGISTRY.registerSimpleItem("cinnabar");
    public static final DeferredItem<Item> SEDGE = REGISTRY.registerSimpleItem("glass_sedge");
    public static final DeferredItem<Item> SPRIG = register("sprig", properties -> new Item(properties) {
        @Override
        public @NonNull InteractionResult onItemUseFirst(@NonNull ItemStack stack, @NonNull UseOnContext ctx) {
            if (!ctx.getLevel().getBlockState(ctx.getClickedPos()).is(Blocks.WATER_CAULDRON))
                return InteractionResult.PASS;
            if (!ctx.getLevel().isClientSide()) {
                long now = ctx.getLevel().getGameTime();
                if (!stack.has(EXPIRY.get())) stack.set(EXPIRY.get(), now + 12000);
                long remaining = stack.get(EXPIRY.get()) - now;
                if (ctx.getPlayer() != null)
                    ctx.getPlayer().sendSystemMessage(remaining <= 0 ? Component.translatable("cofire.medicine.gone") : Component.translatable("cofire.medicine.left", remaining / 20));
            }
            return InteractionResult.SUCCESS;
        }
    });
    public static final DeferredItem<Item> BRUSH = register("brush", properties -> new PaperItem.Brush(properties.durability(3)));
    public static final DeferredItem<Item> CLOTH = REGISTRY.registerSimpleItem("cloth");
    public static final DeferredItem<Item> SILK = register("sig_silk", "formations", Item::new);
    public static final DeferredItem<Item> SILK_INK = register("ink_silk", properties -> new PaperItem(properties.stacksTo(1)));
    public static final DeferredItem<Item> FOIL = register("trace_foil", "materials", Item::new);
    public static final DeferredItem<Item> TRACING = register("ink_foil", properties -> new PaperItem(properties.stacksTo(1)));
    public static final DeferredItem<Item> PAPER = register("ink_paper", properties -> new PaperItem(properties.stacksTo(1)));
    public static final DeferredItem<Item> MANUAL = register("manual", properties -> new ManualItem(properties.stacksTo(1)));
    public static final DeferredItem<Item> IRON = REGISTRY.registerSimpleItem("ringing_iron");
    public static final DeferredItem<Item> BILLET = register("billet", properties -> new BilletItem(properties.stacksTo(1).component(STATE.get(), Forge.NEW).component(PLAN.get(), Identifier.parse("cofire:iron"))));
    public static final DeferredItem<Item> KNIFE = register("knife", "tools", properties -> new Item(properties.sword(ToolMaterial.IRON, 2, -1.8F)));
    public static final DeferredItem<Item> SWORD = register("smoke_sword", properties -> new Item(properties.sword(ToolMaterial.IRON, 4, -2.4F)));
    public static final DeferredItem<Item> BERRY_WINE = register("berry_wine", properties -> new Item(properties
            .food(new FoodProperties.Builder().nutrition(2).saturationModifier(.2F).alwaysEdible().build(),
                    Consumables.defaultDrink()
                            .onConsume(new ApplyStatusEffectsConsumeEffect(
                                    new MobEffectInstance(MobEffects.SPEED, 600)))
                            .build()).usingConvertsTo(net.minecraft.world.item.Items.GLASS_BOTTLE).stacksTo(16)));
    public static final DeferredItem<Item> POT = register("double_pot", properties -> new PotItem(properties.stacksTo(1), true));
    public static final DeferredItem<Item> PAN = register("single_pan", properties -> new PotItem(properties.stacksTo(1), false));
    public static final DeferredItem<Item> SCRAP = REGISTRY.registerSimpleItem("scrap");
    public static final DeferredItem<Item> OIL = register("quench_oil", properties -> new Item(properties.stacksTo(16)));

    // Processed herbs without legacy aliases.
    public static final DeferredItem<Item> TIDAL_SPROUT = register("tidal_sprout", Item::new);
    public static final DeferredItem<Item> DRY_RUSH = register("dry_rush", Item::new);
    public static final DeferredItem<Item> ECHO_REED = register("echo_reed", Item::new);
    public static final DeferredItem<Item> RED_JOINT = register("red_joint", Item::new);
    public static final DeferredItem<Item> STONE_CRUST = register("stone_crust", Item::new);
    public static final DeferredItem<Item> SHELL_LOTUS = register("shell_lotus", Item::new);
    public static final DeferredItem<Item> CLEAR_DEW = register("clear_dew", Item::new);
    public static final DeferredItem<Item> BINDING_GUM = register("binding_gum", Item::new);
    public static final DeferredItem<Item> MIRROR_KERNEL = register("mirror_kernel", Item::new);
    public static final DeferredItem<Item> MIRROR_POWDER = register("mirror_powder", Item::new);

    // Animals
    public static final DeferredItem<Item> BEAST_CARP_A = register("beast_carp_a", 64, "animals");
    public static final DeferredItem<Item> BEAST_CARP_B = register("beast_carp_b", 64, "animals");
    public static final DeferredItem<Item> BEAST_BOAR_A = register("beast_boar_a", 64, "animals");
    public static final DeferredItem<Item> BEAST_BOAR_B = register("beast_boar_b", 64, "animals");
    public static final DeferredItem<Item> BEAST_BEE_A = register("beast_bee_a", 64, "animals");
    public static final DeferredItem<Item> BEAST_BEE_B = register("beast_bee_b", 64, "animals");
    public static final DeferredItem<Item> BEAST_OTTER_A = register("beast_otter_a", 64, "animals");
    public static final DeferredItem<Item> BEAST_OTTER_B = register("beast_otter_b", 64, "animals");
    public static final DeferredItem<Item> BEAST_GOAT_A = register("beast_goat_a", 64, "animals");
    public static final DeferredItem<Item> BEAST_GOAT_B = register("beast_goat_b", 64, "animals");
    public static final DeferredItem<Item> BEAST_MOTH_A = register("beast_moth_a", 64, "animals");
    public static final DeferredItem<Item> BEAST_MOTH_B = register("beast_moth_b", 64, "animals");
    public static final DeferredItem<Item> BEAST_CRANE_A = register("beast_crane_a", 64, "animals");
    public static final DeferredItem<Item> BEAST_CRANE_B = register("beast_crane_b", 64, "animals");
    public static final DeferredItem<Item> BEAST_LIZARD_A = register("beast_lizard_a", 64, "animals");
    public static final DeferredItem<Item> BEAST_LIZARD_B = register("beast_lizard_b", 64, "animals");
    public static final DeferredItem<Item> BEAST_VIPER_A = register("beast_viper_a", 64, "animals");
    public static final DeferredItem<Item> BEAST_VIPER_B = register("beast_viper_b", 64, "animals");
    public static final DeferredItem<Item> BEAST_DEER_A = register("beast_deer_a", 64, "animals");
    public static final DeferredItem<Item> BEAST_DEER_B = register("beast_deer_b", 64, "animals");
    public static final DeferredItem<Item> BEAST_SILK_A = register("beast_silk_a", 64, "animals");
    public static final DeferredItem<Item> BEAST_SILK_B = register("beast_silk_b", 64, "animals");
    public static final DeferredItem<Item> BEAST_CLAM_A = register("beast_clam_a", 64, "animals");
    public static final DeferredItem<Item> BEAST_CLAM_B = register("beast_clam_b", 64, "animals");
    public static final DeferredItem<Item> BEAST_WOLF_A = register("beast_wolf_a", 64, "animals");
    public static final DeferredItem<Item> BEAST_WOLF_B = register("beast_wolf_b", 64, "animals");
    public static final DeferredItem<Item> BEAST_RAY_A = register("beast_ray_a", 64, "animals");
    public static final DeferredItem<Item> BEAST_RAY_B = register("beast_ray_b", 64, "animals");
    public static final DeferredItem<Item> BEAST_TURTLE_A = register("beast_turtle_a", 64, "animals");
    public static final DeferredItem<Item> BEAST_TURTLE_B = register("beast_turtle_b", 64, "animals");
    public static final DeferredItem<Item> BEAST_SPIDER_A = register("beast_spider_a", 64, "animals");
    public static final DeferredItem<Item> BEAST_SPIDER_B = register("beast_spider_b", 64, "animals");
    public static final DeferredItem<Item> BEAST_BEAR_A = register("beast_bear_a", 64, "animals");
    public static final DeferredItem<Item> BEAST_BEAR_B = register("beast_bear_b", 64, "animals");
    public static final DeferredItem<Item> BEAST_WHALE_A = register("beast_whale_a", 64, "animals");
    public static final DeferredItem<Item> BEAST_WHALE_B = register("beast_whale_b", 64, "animals");
    public static final DeferredItem<Item> BEAST_WYRM_A = register("beast_wyrm_a", 64, "animals");
    public static final DeferredItem<Item> BEAST_WYRM_B = register("beast_wyrm_b", 64, "animals");
    public static final DeferredItem<Item> BEAST_STAG_A = register("beast_stag_a", 64, "animals");
    public static final DeferredItem<Item> BEAST_STAG_B = register("beast_stag_b", 64, "animals");

    // Arms
    public static final DeferredItem<Item> ARMS_REED_CUFF = register("arms_reed_cuff", 1, "arms");
    public static final DeferredItem<Item> ARMS_FROST_HAT = register("arms_frost_hat", 1, "arms");
    public static final DeferredItem<Item> ARMS_STELE_MAIL = register("arms_stele_mail", 1, "arms");
    public static final DeferredItem<Item> ARMS_HUSH_MASK = register("arms_hush_mask", 1, "arms");
    public static final DeferredItem<Item> ARMS_CANAL_MANTLE = register("arms_canal_mantle", 1, "arms");
    public static final DeferredItem<Item> ARMS_ANCHOR_BOOTS = register("arms_anchor_boots", "arms", properties -> new Item(properties.equippable(EquipmentSlot.FEET).durability(12)));
    public static final DeferredItem<Item> ARMS_BONE_HELM = register("arms_bone_helm", 1, "arms");
    public static final DeferredItem<Item> ARMS_SCALE_SKIRT = register("arms_scale_skirt", 1, "arms");
    public static final DeferredItem<Item> ARMS_FLOAT_CLOAK = register("arms_float_cloak", 1, "arms");
    public static final DeferredItem<Item> ARMS_SEAM_GUARD = register("arms_seam_guard", 1, "arms");
    public static final DeferredItem<Item> ARMS_OATH_PLATE = register("arms_oath_plate", 1, "arms");
    public static final DeferredItem<Item> ARMS_KIN_ROBE = register("arms_kin_robe", 1, "arms");
    public static final DeferredItem<Item> ARMS_ARC_MAIL = register("arms_arc_mail", 1, "arms");
    public static final DeferredItem<Item> ARMS_CHAR_GLOVES = register("arms_char_gloves", 1, "arms");
    public static final DeferredItem<Item> ARMS_RETREAT_SHOES = register("arms_retreat_shoes", 1, "arms");

    // Formations
    public static final DeferredItem<Item> SIG_BRUSH = register("sig_brush", 64, "formations");
    public static final DeferredItem<Item> SIG_INK = register("sig_ink", 64, "formations");
    public static final DeferredItem<Item> ARR_BASE = register("arr_base", 64, "formations");
    public static final DeferredItem<Item> ARR_FLAG = register("arr_flag", 64, "formations");
    public static final DeferredItem<Item> ARR_PLATE = register("arr_plate", 64, "formations");
    public static final DeferredItem<Item> ARR_EYE = register("arr_eye", 64, "formations");
    public static final DeferredItem<Item> ARR_LINK = register("arr_link", 64, "formations");

    // Society

    // Materials
    public static final DeferredItem<Item> DROP = register("drop", 64, "materials");
    public static final DeferredItem<Item> RESIN = register("resin", 64, "materials");
    public static final DeferredItem<Item> EMBER_CORE = register("ember_core", 64, "materials");
    public static final DeferredItem<Item> MARROW = register("marrow", 64, "materials");
    public static final DeferredItem<Item> CLAY = register("clay", 64, "materials");
    public static final DeferredItem<Item> BEE_BREAD = register("bee_bread", 64, "materials");

    // Herbs
    public static final DeferredItem<Item> HERB_STITCH = register("herb_stitch", 64, "herbs");
    public static final DeferredItem<Item> HERB_COOL = register("herb_cool", 64, "herbs");
    public static final DeferredItem<Item> HERB_PEPPER = register("herb_pepper", 64, "herbs");
    public static final DeferredItem<Item> HERB_SLEEP = register("herb_sleep", 64, "herbs");
    public static final DeferredItem<Item> HERB_STRAW = register("herb_straw", 64, "herbs");
    public static final DeferredItem<Item> HERB_EYE = register("herb_eye", 64, "herbs");
    public static final DeferredItem<Item> HERB_CUT = register("herb_cut", 64, "herbs");
    public static final DeferredItem<Item> HERB_MINT = register("herb_mint", 64, "herbs");
    public static final DeferredItem<Item> TIDAL = register("tidal", 64, "herbs");
    public static final DeferredItem<Item> SNOW = register("snow", 64, "herbs");
    public static final DeferredItem<Item> GINGER = register("ginger", 64, "herbs");
    public static final DeferredItem<Item> MOON = register("moon", 64, "herbs");
    public static final DeferredItem<Item> RUSH = register("rush", 64, "herbs");
    public static final DeferredItem<Item> LENS = register("lens", 64, "herbs");
    public static final DeferredItem<Item> CLOT_SEED = register("clot_seed", 64, "herbs");
    public static final DeferredItem<Item> BELL_HERB = register("bell_herb", 64, "herbs", "bell");
    public static final DeferredItem<Item> PINE = register("pine", 64, "herbs");
    public static final DeferredItem<Item> REED = register("reed", 64, "herbs");
    public static final DeferredItem<Item> MOSS = register("moss", 64, "herbs");
    public static final DeferredItem<Item> ORCHID = register("orchid", 64, "herbs");
    public static final DeferredItem<Item> HERB_WILLOW = register("herb_willow", 64, "herbs");
    public static final DeferredItem<Item> HERB_LOTUS = register("herb_lotus", 64, "herbs");
    public static final DeferredItem<Item> HERB_FAN = register("herb_fan", 64, "herbs");
    public static final DeferredItem<Item> HERB_ICICLE = register("herb_icicle", 64, "herbs");
    public static final DeferredItem<Item> HERB_CINDER = register("herb_cinder", 64, "herbs");
    public static final DeferredItem<Item> HERB_WICK = register("herb_wick", 64, "herbs");
    public static final DeferredItem<Item> HERB_VEIL = register("herb_veil", 64, "herbs");
    public static final DeferredItem<Item> HERB_HUSH = register("herb_hush", 64, "herbs");
    public static final DeferredItem<Item> HERB_SPONGE = register("herb_sponge", 64, "herbs");
    public static final DeferredItem<Item> HERB_SALTB = register("herb_saltb", 64, "herbs");
    public static final DeferredItem<Item> HERB_GLASS = register("herb_glass", 64, "herbs");
    public static final DeferredItem<Item> HERB_TEAR = register("herb_tear", 64, "herbs");
    public static final DeferredItem<Item> HERB_BEAN = register("herb_bean", 64, "herbs");
    public static final DeferredItem<Item> HERB_THORN = register("herb_thorn", 64, "herbs");
    public static final DeferredItem<Item> HERB_HORN = register("herb_horn", 64, "herbs");
    public static final DeferredItem<Item> HERB_TONGUE = register("herb_tongue", 64, "herbs");
    public static final DeferredItem<Item> HERB_SCAB = register("herb_scab", 64, "herbs");
    public static final DeferredItem<Item> HERB_GRAFT = register("herb_graft", 64, "herbs");
    public static final DeferredItem<Item> HERB_SHELL = register("herb_shell", 64, "herbs");
    public static final DeferredItem<Item> HERB_ASH = register("herb_ash", 64, "herbs");
    public static final DeferredItem<Item> HERB_BARK = register("herb_bark", 64, "herbs");
    public static final DeferredItem<Item> HERB_SCALE = register("herb_scale", 64, "herbs");
    public static final DeferredItem<Item> HERB_SANDAL = register("herb_sandal", 64, "herbs");
    public static final DeferredItem<Item> HERB_DREAM = register("herb_dream", 64, "herbs");
    public static final DeferredItem<Item> HERB_FELT = register("herb_felt", 64, "herbs");
    public static final DeferredItem<Item> HERB_LIME = register("herb_lime", 64, "herbs");
    public static final DeferredItem<Item> HERB_OWL = register("herb_owl", 64, "herbs");
    public static final DeferredItem<Item> HERB_GLOW = register("herb_glow", 64, "herbs");
    public static final DeferredItem<Item> HERB_INKB = register("herb_inkb", 64, "herbs");
    public static final DeferredItem<Item> HERB_CLAY = register("herb_clay", 64, "herbs");
    public static final DeferredItem<Item> HERB_WIND = register("herb_wind", 64, "herbs");
    public static final DeferredItem<Item> HERB_FOX = register("herb_fox", 64, "herbs");
    public static final DeferredItem<Item> HERB_SEAM = register("herb_seam", 64, "herbs");
    public static final DeferredItem<Item> HERB_WAX = register("herb_wax", 64, "herbs");
    public static final DeferredItem<Item> HERB_COAL = register("herb_coal", 64, "herbs");
    public static final DeferredItem<Item> HERB_CHIME = register("herb_chime", 64, "herbs");
    public static final DeferredItem<Item> HERB_SAND = register("herb_sand", 64, "herbs");
    public static final DeferredItem<Item> HERB_MICA = register("herb_mica", 64, "herbs");
    public static final DeferredItem<Item> HERB_WOLF = register("herb_wolf", 64, "herbs");
    public static final DeferredItem<Item> HERB_WAKE = register("herb_wake", 64, "herbs");
    public static final DeferredItem<Item> HERB_PITH = register("herb_pith", 64, "herbs");
    public static final DeferredItem<Item> HERB_CRATER = register("herb_crater", 64, "herbs");
    public static final DeferredItem<Item> HERB_BLOOD = register("herb_blood", 64, "herbs");
    public static final DeferredItem<Item> HERB_NEST = register("herb_nest", 64, "herbs");
    public static final DeferredItem<Item> HERB_VENT = register("herb_vent", 64, "herbs");
    public static final DeferredItem<Item> HERB_MIRROR = register("herb_mirror", 64, "herbs");
    public static final DeferredItem<Item> HERB_CORAL = register("herb_coral", 64, "herbs");
    public static final DeferredItem<Item> HERB_BELLB = register("herb_bellb", 64, "herbs");
    public static final DeferredItem<Item> HERB_HINGE = register("herb_hinge", 64, "herbs");
    public static final DeferredItem<Item> HERB_FROST = register("herb_frost", 64, "herbs");
    public static final DeferredItem<Item> HERB_SUN = register("herb_sun", 64, "herbs");
    public static final DeferredItem<Item> HERB_ANCHOR = register("herb_anchor", 64, "herbs");
    public static final DeferredItem<Item> HERB_DROUGHT = register("herb_drought", 64, "herbs");
    public static final DeferredItem<Item> RIFT_GRAIN = register("rift_grain", 64, "herbs", "herb_rift");
    public static final DeferredItem<Item> HERB_SEAL = register("herb_seal", 64, "herbs");
    public static final DeferredItem<Item> HERB_ECHO = register("herb_echo", 64, "herbs");
    public static final DeferredItem<Item> HERB_SHADE = register("herb_shade", 64, "herbs");
    public static final DeferredItem<Item> HERB_KILN = register("herb_kiln", 64, "herbs");
    public static final DeferredItem<Item> HERB_BANK = register("herb_bank", 64, "herbs");
    public static final DeferredItem<Item> HERB_STAR = register("herb_star", 64, "herbs");
    public static final DeferredItem<Item> HERB_BREATH = register("herb_breath", 64, "herbs");
    public static final DeferredItem<Item> HERB_ROOT = register("herb_root", 64, "herbs");
    public static final DeferredItem<Item> HERB_TWIN = register("herb_twin", 64, "herbs");
    public static final DeferredItem<Item> HERB_KNOT = register("herb_knot", 64, "herbs");

    // Lore
    public static final DeferredItem<Item> FIELD_NOTES = register("field_notes", 1, "lore");
    public static final DeferredItem<Item> TEXT_PRACTICE = register("text_practice", "lore", PracticeNotes::new);
    public static final DeferredItem<Item> TEXT_TRAVEL = register("text_travel", 64, "lore");
    public static final DeferredItem<Item> TEXT_FLORA = register("text_flora", 64, "lore");
    public static final DeferredItem<Item> PLAN_ROPE = register("plan_rope", 64, "lore");
    public static final DeferredItem<Item> PLAN_FLUTE = register("plan_flute", 64, "lore");
    public static final DeferredItem<Item> PLAN_BAG = register("plan_bag", 64, "lore");
    public static final DeferredItem<Item> PLAN_PAULDRON = register("plan_pauldron", 64, "lore");
    public static final DeferredItem<Item> TEXT_ABILITY = register("text_ability", 64, "lore");
    public static final DeferredItem<Item> TEXT_PILL = register("text_pill", 64, "lore");
    public static final DeferredItem<Item> TEXT_TALISMAN = register("text_talisman", 64, "lore");
    public static final DeferredItem<Item> TEXT_FRAGMENT = register("text_fragment", 64, "lore");
    public static final DeferredItem<Item> TEXT_CACHE = register("text_cache", 64, "lore");
    public static final DeferredItem<Item> TEXT_FAUNA = register("text_fauna", 64, "lore");
    public static final DeferredItem<Item> PLAN_DUAL = register("plan_dual", 64, "lore");
    public static final DeferredItem<Item> PLAN_KNIFE = register("plan_knife", 64, "lore");
    public static final DeferredItem<Item> PLAN_SWORD = register("plan_sword", 64, "lore");
    public static final DeferredItem<Item> PLAN_MIRROR = register("plan_mirror", 64, "lore");
    public static final DeferredItem<Item> PLAN_RETURN_BELL = register("plan_return_bell", 64, "lore");
    public static final DeferredItem<Item> PLAN_PLATE = register("plan_plate", 64, "lore");
    public static final DeferredItem<Item> PLAN_NEEDLE = register("plan_needle", 64, "lore");
    public static final DeferredItem<Item> PLAN_CAGE = register("plan_cage", 64, "lore");
    public static final DeferredItem<Item> TEXT_BLUEPRINT = register("text_blueprint", 64, "lore");
    public static final DeferredItem<Item> TEXT_FORMATION = register("text_formation", 64, "lore");
    public static final DeferredItem<Item> TEXT_GLOSS = register("text_gloss", 64, "lore");
    public static final DeferredItem<Item> TEXT_KILN = register("text_kiln", 64, "lore");

    // Alchemy
    public static final DeferredItem<Item> POULTICE_0 = register("poultice_0", "alchemy", properties -> new FieldRemedy(properties, 0));
    public static final DeferredItem<Item> POULTICE_1 = register("poultice_1", "alchemy", CoolingDew::new);
    public static final DeferredItem<Item> POULTICE_2 = register("poultice_2", "alchemy", properties -> new FieldRemedy(properties, 2));
    public static final DeferredItem<Item> POULTICE_3 = register("poultice_3", "alchemy", properties -> new FieldRemedy(properties, 3));
    public static final DeferredItem<Item> POULTICE_4 = register("poultice_4", "alchemy", properties -> new FieldRemedy(properties, 4));
    public static final DeferredItem<Item> POULTICE_5 = register("poultice_5", "alchemy", properties -> new FieldRemedy(properties, 5));
    public static final DeferredItem<Item> POULTICE_6 = register("poultice_6", "alchemy", properties -> new FieldRemedy(properties, 6));
    public static final DeferredItem<Item> POULTICE_7 = register("poultice_7", "alchemy", properties -> new FieldRemedy(properties, 7));

    // Materials
    public static final DeferredItem<Item> ORE_SLAG = register("ore_slag", 64, "materials");
    public static final DeferredItem<Item> ORE_SHELL = register("ore_shell", 64, "materials");
    public static final DeferredItem<Item> ORE_SAND = register("ore_sand", 64, "materials");
    public static final DeferredItem<Item> ORE_RED = register("ore_red", 64, "materials");
    public static final DeferredItem<Item> ORE_WOOD = register("ore_wood", 64, "materials");
    public static final DeferredItem<Item> ORE_WATER = register("ore_water", 64, "materials");
    public static final DeferredItem<Item> ORE_EARTH = register("ore_earth", 64, "materials");
    public static final DeferredItem<Item> ORE_IRON = register("ore_iron", 64, "materials");
    public static final DeferredItem<Item> ORE_FIRE = register("ore_fire", 64, "materials");
    public static final DeferredItem<Item> ORE_LACE = register("ore_lace", 64, "materials");
    public static final DeferredItem<Item> ORE_POLE = register("ore_pole", 64, "materials");
    public static final DeferredItem<Item> ORE_BLUE = register("ore_blue", 64, "materials");
    public static final DeferredItem<Item> ORE_GAP = register("ore_gap", 64, "materials");
    public static final DeferredItem<Item> ORE_ROOT = register("ore_root", 64, "materials");
    public static final DeferredItem<Item> ORE_EMBER = register("ore_ember", 64, "materials");
    public static final DeferredItem<Item> ORE_SPRING = register("ore_spring", 64, "materials");
    public static final DeferredItem<Item> ORE_HOLLOW = register("ore_hollow", 64, "materials");
    public static final DeferredItem<Item> ORE_FAULT = register("ore_fault", 64, "materials");
    public static final DeferredItem<Item> BOLT_GLASS = register("bolt_glass", 64, "materials", "ore_bolt");
    public static final DeferredItem<Item> ORE_RING = register("ore_ring", 64, "materials");
    public static final DeferredItem<Item> ORE_NIGHT = register("ore_night", 64, "materials");
    public static final DeferredItem<Item> ORE_VOID = register("ore_void", 64, "materials");
    public static final DeferredItem<Item> ORE_JOIN = register("ore_join", 64, "materials");
    public static final DeferredItem<Item> ORE_AXIS = register("ore_axis", 64, "materials");
    public static final DeferredItem<Item> NATURE_SPRING = register("nature_spring", 64, "materials");
    public static final DeferredItem<Item> NATURE_DEW = register("nature_dew", 64, "materials");
    public static final DeferredItem<Item> NATURE_BRINE = register("nature_brine", 64, "materials");
    public static final DeferredItem<Item> NATURE_MIST = register("nature_mist", 64, "materials");
    public static final DeferredItem<Item> NATURE_HEAT = register("nature_heat", 64, "materials");
    public static final DeferredItem<Item> NATURE_MILK = register("nature_milk", 64, "materials");
    public static final DeferredItem<Item> NATURE_WIND = register("nature_wind", 64, "materials");
    public static final DeferredItem<Item> NATURE_ICE = register("nature_ice", 64, "materials");
    public static final DeferredItem<Item> NATURE_FLAME = register("nature_flame", 64, "materials");
    public static final DeferredItem<Item> NATURE_HONEY = register("nature_honey", 64, "materials");
    public static final DeferredItem<Item> NATURE_SONG = register("nature_song", 64, "materials");
    public static final DeferredItem<Item> NATURE_LIGHT = register("nature_light", 64, "materials");
    public static final DeferredItem<Item> NATURE_VEIN = register("nature_vein", 64, "materials");
    public static final DeferredItem<Item> NATURE_SMOKE = register("nature_smoke", 64, "materials");
    public static final DeferredItem<Item> NATURE_CLOUD = register("nature_cloud", 64, "materials");
    public static final DeferredItem<Item> NATURE_THUNDER = register("nature_thunder", 64, "materials");
    public static final DeferredItem<Item> NATURE_SOLAR = register("nature_solar", 64, "materials");
    public static final DeferredItem<Item> NATURE_FLOOD = register("nature_flood", 64, "materials");
    public static final DeferredItem<Item> NATURE_SKY = register("nature_sky", 64, "materials");
    public static final DeferredItem<Item> NATURE_TIDE = register("nature_tide", 64, "materials");
    public static final DeferredItem<Item> NATURE_DAWN = register("nature_dawn", 64, "materials");
    public static final DeferredItem<Item> NATURE_CALM = register("nature_calm", 64, "materials");
    public static final DeferredItem<Item> SEAL_CLAY = register("seal_clay", "materials", SealClay::new);
    public static final DeferredItem<Item> EBB_REED = register("ebb_reed", 64, "materials");
    public static final DeferredItem<Item> COOL_POWDER = register("cool_powder", "materials", Item::new);
    public static final DeferredItem<Item> WARM_OIL = register("warm_oil", 64, "materials");
    public static final DeferredItem<Item> BIND_GUM = register("bind_gum", 64, "materials");
    public static final DeferredItem<Item> CLEAR_LENS = register("clear_lens", 64, "materials");
    public static final DeferredItem<Item> LINING_HIDE = REGISTRY.registerSimpleItem("lining_hide");
    public static final DeferredItem<Item> HIDE = register("hide", 64, "materials");
    public static final DeferredItem<Item> COIL = register("coil", 64, "materials");
    public static final DeferredItem<Item> TIMBER = register("timber", 64, "materials");
    public static final DeferredItem<Item> MOON_SILK = register("moon_silk", 64, "materials", "cloth");
    public static final DeferredItem<Item> SLING = register("sling", 64, "materials");
    public static final DeferredItem<Item> COOL_WRAP = register("cool_wrap", 64, "materials");
    public static final DeferredItem<Item> SLEEP_ROLL = register("sleep_roll", 64, "materials");
    public static final DeferredItem<Item> CASE_LINER = register("case_liner", 64, "materials");
    public static final DeferredItem<Item> RED_PAD = register("red_pad", 64, "materials");
    public static final DeferredItem<Item> SENTRY_WICK = register("sentry_wick", 64, "materials");
    public static final DeferredItem<Item> FIELD_DRESSING = register("field_dressing", 64, "materials");
    public static final DeferredItem<Item> DOCK_OIL = register("dock_oil", 64, "materials");
    public static final DeferredItem<Item> SALT_GLAZE = register("salt_glaze", 64, "materials");
    public static final DeferredItem<Item> PURE_DEW = register("pure_dew", 64, "materials");
    public static final DeferredItem<Item> VENOM_PASTE = register("venom_paste", 64, "materials");
    public static final DeferredItem<Item> ALLOY = register("alloy", 64, "materials");
    public static final DeferredItem<Item> SCALE_CORD = register("scale_cord", 64, "materials");
    public static final DeferredItem<Item> SHARD = REGISTRY.registerSimpleItem("shard");

    static {
        GROUPS.put(SHARD.getId(), "materials");
    }

    public static final DeferredItem<Item> CELL = register("cell", 64, "materials");
    public static final DeferredItem<Item> STAMP_SAND = register("stamp_sand", 64, "materials");
    public static final DeferredItem<Item> BELLOWS_BAG = register("bellows_bag", 64, "materials");
    public static final DeferredItem<Item> COAL_CAP = register("coal_cap", "materials", FlameGuard::new);
    public static final DeferredItem<Item> JOINT = register("joint", 64, "materials");
    public static final DeferredItem<Item> EMBER_BEAD = register("ember_bead", 64, "materials");
    public static final DeferredItem<Item> MARROW_SALT = register("marrow_salt", 64, "materials");
    public static final DeferredItem<Item> SPARE_CAST = register("spare_cast", 64, "materials");
    public static final DeferredItem<Item> REED_FLOAT = register("reed_float", 64, "materials");
    public static final DeferredItem<Item> PULSE_RIBBON = register("pulse_ribbon", 64, "materials");
    public static final DeferredItem<Item> SPLIT_LAMP = register("split_lamp", 64, "materials");
    public static final DeferredItem<Item> SIGNAL_TAB = register("signal_tab", 64, "materials");
    public static final DeferredItem<Item> ECHO_SHUTTLE = register("echo_shuttle", 64, "materials");
    public static final DeferredItem<Item> FLOOD_PIN = register("flood_pin", 64, "materials");
    public static final DeferredItem<Item> STRIDE_CORE = register("stride_core", 64, "materials");
    public static final DeferredItem<Item> RIFT_FOIL = register("rift_foil", 64, "materials");
    public static final DeferredItem<Item> RETURN_VIAL = register("return_vial", 64, "materials");
    public static final DeferredItem<Item> SKY_FLUX = register("sky_flux", 64, "materials");
    public static final DeferredItem<Item> OATH_WAX = register("oath_wax", 64, "materials");
    public static final DeferredItem<Item> TWIN_PLATE = register("twin_plate", 64, "materials");
    public static final DeferredItem<Item> WARD_SILK = register("ward_silk", 64, "materials");
    public static final DeferredItem<Item> THUNDER_SAND = register("thunder_sand", 64, "materials");

    // Treasures
    public static final DeferredItem<Item> FIND_MOON_SILT = find(FieldFind.Kind.MOON_SILT, FieldFind::new);
    public static final DeferredItem<Item> FIND_BEE_WAX = find(FieldFind.Kind.BEE_WAX, FieldFind::new);
    public static final DeferredItem<Item> FIND_CLIFF_SILK = find(WaymarkFind.Kind.CLIFF_SILK, WaymarkFind::new);
    public static final DeferredItem<Item> FIND_SALT_HEART = find(FieldFind.Kind.SALT_HEART, FieldFind::new);
    public static final DeferredItem<Item> FIND_EMBER_FEATHER = find(FieldFind.Kind.EMBER_FEATHER, FieldFind::new);
    public static final DeferredItem<Item> FIND_WELL_ECHO = find(FieldFind.Kind.WELL_ECHO, FieldFind::new);
    public static final DeferredItem<Item> FIND_PALE_MOTH = find(WaymarkFind.Kind.PALE_MOTH, WaymarkFind::new);
    public static final DeferredItem<Item> FIND_MIRROR_RAIN = find(FieldFind.Kind.MIRROR_RAIN, FieldFind::new);
    public static final DeferredItem<Item> FIND_RIVER_GLASS = find(FieldFind.Kind.RIVER_GLASS, FieldFind::new);
    public static final DeferredItem<Item> FIND_BELL_DEW = register("find_bell_dew", 64, "treasures");
    public static final DeferredItem<Item> FIND_STEP_JADE = register("find_step_jade", 64, "treasures");
    public static final DeferredItem<Item> FIND_TIDE_MARROW = find(FieldFind.Kind.TIDE_MARROW, FieldFind::new);
    public static final DeferredItem<Item> FIND_RIFT_FROST = find(WaymarkFind.Kind.RIFT_FROST, WaymarkFind::new);
    public static final DeferredItem<Item> FIND_HOLLOW_SEED = find(FieldFind.Kind.HOLLOW_SEED, FieldFind::new);
    public static final DeferredItem<Item> FIND_VOW_GOLD = find(WaymarkFind.Kind.VOW_GOLD, WaymarkFind::new);
    public static final DeferredItem<Item> FIND_DAWN_SILK = find(WaymarkFind.Kind.DAWN_SILK, WaymarkFind::new);
    public static final DeferredItem<Item> FIND_SKY_IRON = find(WaymarkFind.Kind.SKY_IRON, WaymarkFind::new);
    public static final DeferredItem<Item> FIND_CLEAR_ASH = find(FieldFind.Kind.CLEAR_ASH, FieldFind::new);

    // Materials
    public static final DeferredItem<Item> SALT = register("salt", 64, "materials");
    public static final DeferredItem<Item> PAPER_ITEM = register("paper", 64, "materials");
    public static final DeferredItem<Item> INK = register("ink", 64, "materials");
    public static final DeferredItem<Item> IRON_ITEM = register("iron", 64, "materials");
    public static final DeferredItem<Item> PEG = register("peg", "materials", Item::new);
    public static final DeferredItem<Item> CHAR = register("char", 64, "materials");
    public static final DeferredItem<Item> CORD = register("cord", "materials", Item::new);
    public static final DeferredItem<Item> RATION = register("ration", 64, "materials");

    // Treasures
    public static final DeferredItem<Item> RELIC_MEASURE = register("relic_measure", 64, "treasures");
    public static final DeferredItem<Item> RELIC_MUD = register("relic_mud", 64, "treasures");
    public static final DeferredItem<Item> RELIC_COMB = register("relic_comb", 64, "treasures");
    public static final DeferredItem<Item> RELIC_LEAF = register("relic_leaf", 64, "treasures");
    public static final DeferredItem<Item> RELIC_ROPE = register("relic_rope", 64, "treasures");
    public static final DeferredItem<Item> RELIC_MOULD = register("relic_mould", 64, "treasures");
    public static final DeferredItem<Item> RELIC_ASH = register("relic_ash", 64, "treasures");
    public static final DeferredItem<Item> RELIC_HEART = register("relic_heart", 64, "treasures");
    public static final DeferredItem<Item> RELIC_SCAR = register("relic_scar", 64, "treasures");
    public static final DeferredItem<Item> RELIC_CLAY = register("relic_clay", 64, "treasures");
    public static final DeferredItem<Item> RELIC_JAR = register("relic_jar", 64, "treasures");
    public static final DeferredItem<Item> RELIC_SHUTTLE = register("relic_shuttle", 64, "treasures");
    public static final DeferredItem<Item> RELIC_STAR = register("relic_star", 64, "treasures");

    // Materials
    public static final DeferredItem<Item> ROUGH_0 = register("rough_0", "materials", LimeMortar::new);
    public static final DeferredItem<Item> ROUGH_1 = register("rough_1", 64, "materials");
    public static final DeferredItem<Item> ROUGH_2 = register("rough_2", 64, "materials");
    public static final DeferredItem<Item> ROUGH_3 = register("rough_3", 64, "materials");
    public static final DeferredItem<Item> ROUGH_4 = register("rough_4", 64, "materials");
    public static final DeferredItem<Item> ROUGH_5 = register("rough_5", 64, "materials");
    public static final DeferredItem<Item> ROUGH_6 = register("rough_6", "materials", SoilPaste::new);
    public static final DeferredItem<Item> ROUGH_7 = register("rough_7", 64, "materials");
    public static final DeferredItem<Item> ROUGH_8 = register("rough_8", "materials", WindBag::new);
    public static final DeferredItem<Item> ROUGH_9 = register("rough_9", 64, "materials");
    public static final DeferredItem<Item> ROUGH_10 = register("rough_10", 64, "materials");
    public static final DeferredItem<Item> ROUGH_11 = register("rough_11", "materials", CargoLining::new);
    public static final DeferredItem<Item> ROUGH_12 = register("rough_12", 64, "materials");
    public static final DeferredItem<Item> ROUGH_13 = register("rough_13", 64, "materials");
    public static final DeferredItem<Item> ROUGH_14 = register("rough_14", "materials", TracePaste::new);

    // Society
    public static final DeferredItem<Item> OINTMENT_PACK = register("ointment_pack", 64, "society");
    public static final DeferredItem<Item> GUISE_SCENT = register("guise_scent", 64, "society");

    // Tools
    public static final DeferredItem<Item> G_STAFF = register("g_staff", 1, "tools");
    public static final DeferredItem<Item> G_WRAP = register("g_wrap", 1, "tools");
    public static final DeferredItem<Item> G_WATCH = register("g_watch", 1, "tools");
    public static final DeferredItem<Item> G_COMB = register("g_comb", 1, "tools");
    public static final DeferredItem<Item> G_TAG = register("g_tag", 1, "tools");
    public static final DeferredItem<Item> G_RULE = register("g_rule", 1, "tools");
    public static final DeferredItem<Item> REED_PROBE = register("reed_probe", 1, "tools");
    public static final DeferredItem<Item> ROPE = register("rope", 1, "tools");
    public static final DeferredItem<Item> FLUTE = register("flute", 1, "tools");
    public static final DeferredItem<Item> BAG = register("bag", 1, "tools");
    public static final DeferredItem<Item> PAULDRON = register("pauldron", 1, "tools");
    public static final DeferredItem<Item> G_PIKE = register("g_pike", "tools", CombatTools.Pike::new);
    public static final DeferredItem<Item> PIKE_BLANK = register("pike_blank", Coldwork::new);
    public static final DeferredItem<Item> G_SHOES = register("g_shoes", "tools", MovementTools.Pattens::new);
    public static final DeferredItem<Item> SHOES_BLANK = register("shoes_blank", Coldwork::new);
    public static final DeferredItem<Item> G_APRON = register("g_apron", 1, "tools");
    public static final DeferredItem<Item> G_DISC = register("g_disc", 1, "tools");
    public static final DeferredItem<Item> G_CANDLE = register("g_candle", "tools", CraftTools.WindLamp::new);
    public static final DeferredItem<Item> CANDLE_BLANK = register("candle_blank", Coldwork::new);
    public static final DeferredItem<Item> G_CHALK = register("g_chalk", "tools", CraftTools.ReturnBrush::new);
    public static final DeferredItem<Item> CHALK_BLANK = register("chalk_blank", Coldwork::new);
    public static final DeferredItem<Item> G_DEW = register("g_dew", "tools", p -> new CraftTools.Probe(p, true));
    public static final DeferredItem<Item> G_SHADE = register("g_shade", "tools", p -> new CraftTools.GardenTool(p, false));
    public static final DeferredItem<Item> G_SHADEGLASS = register("g_shadeglass", 1, "tools");
    public static final DeferredItem<Item> G_WICK = register("g_wick", "tools", CraftTools.WatchLamp::new);
    public static final DeferredItem<Item> WICK_BLANK = register("wick_blank", Coldwork::new);
    public static final DeferredItem<Item> SPLIT_TONGS = register("split_tongs", 1, "tools");
    public static final DeferredItem<Item> DUAL = register("dual", 1, "tools");
    public static final DeferredItem<Item> SWORD_ITEM = register("sword", 1, "tools");
    public static final DeferredItem<Item> MIRROR = register("mirror", 1, "tools");
    public static final DeferredItem<Item> RETURN_BELL = register("return_bell", 1, "tools");
    public static final DeferredItem<Item> PLATE = register("plate", 1, "tools");
    public static final DeferredItem<Item> CAGE = register("cage", 1, "tools");
    public static final DeferredItem<Item> G_NET = register("g_net", "tools", CraftTools.MoonNet::new);
    public static final DeferredItem<Item> G_BLADE = register("g_blade", 1, "tools");
    public static final DeferredItem<Item> G_AXE = register("g_axe", 1, "tools");
    public static final DeferredItem<Item> G_BOW = register("g_bow", "tools", CombatTools.SignalBow::new);
    public static final DeferredItem<Item> BOW_BLANK = register("bow_blank", Coldwork::new);
    public static final DeferredItem<Item> G_SWALLOW = register("g_swallow", "tools", CombatTools.Swallow::new);
    public static final DeferredItem<Item> SWALLOW_BLANK = register("swallow_blank", Coldwork::new);
    public static final DeferredItem<Item> G_CAPE = register("g_cape", "tools", CraftTools.RainCape::new);
    public static final DeferredItem<Item> G_GLOVE = register("g_glove", 1, "tools");
    public static final DeferredItem<Item> G_BRACE = register("g_brace", "tools", CraftTools.PillarRing::new);
    public static final DeferredItem<Item> G_CHIME = register("g_chime", "tools", CraftTools.ThresholdChime::new);
    public static final DeferredItem<Item> THRESHOLD_BLANK = register("threshold_blank", Coldwork::new);
    public static final DeferredItem<Item> G_SONAR = register("g_sonar", 1, "tools");
    public static final DeferredItem<Item> G_MASK = register("g_mask", "tools", CraftTools.DustMask::new);
    public static final DeferredItem<Item> MASK_BLANK = register("mask_blank", Coldwork::new);
    public static final DeferredItem<Item> G_TONG = register("g_tong", 1, "tools");
    public static final DeferredItem<Item> G_POLLEN = register("g_pollen", "tools", p -> new CraftTools.GardenTool(p, true));
    public static final DeferredItem<Item> G_SATCHEL = register("g_satchel", "tools", properties -> new SaltSatchel(properties.durability(12)));
    public static final DeferredItem<Item> G_SCROLLCASE = register("g_scrollcase", "tools", p -> new SaltSatchel(p.durability(12), true));
    public static final DeferredItem<Item> G_STAMP = register("g_stamp", 1, "tools");
    public static final DeferredItem<Item> G_REED = register("g_reed", "tools", p -> new CraftTools.Probe(p, false));
    public static final DeferredItem<Item> G_SHUTTER = register("g_shutter", 1, "tools");
    public static final DeferredItem<Item> G_MAT = register("g_mat", "tools", CraftTools.MeditationMat::new);
    public static final DeferredItem<Item> MAT_BLANK = register("mat_blank", Coldwork::new);
    public static final DeferredItem<Item> G_FAN = register("g_fan", 1, "tools");
    public static final DeferredItem<Item> G_FORD = register("g_ford", 1, "tools");
    public static final DeferredItem<Item> G_FORK = register("g_fork", "tools", GuardTools.Fork::new);
    public static final DeferredItem<Item> FORK_BLANK = register("fork_blank", Coldwork::new);
    public static final DeferredItem<Item> G_HAMMER = register("g_hammer", "tools", GuardTools.Hammer::new);
    public static final DeferredItem<Item> HAMMER_BLANK = register("hammer_blank", Coldwork::new);
    public static final DeferredItem<Item> G_PERCH = register("g_perch", "tools", MovementTools.Perch::new);
    public static final DeferredItem<Item> PERCH_BLANK = register("perch_blank", Coldwork::new);
    public static final DeferredItem<Item> G_SHEAR = register("g_shear", "tools", CraftTools.Raincutter::new);
    public static final DeferredItem<Item> SHEAR_BLANK = register("shear_blank", Coldwork::new);
    public static final DeferredItem<Item> G_KITE = register("g_kite", "tools", MovementTools.Kite::new);
    public static final DeferredItem<Item> KITE_BLANK = register("kite_blank", Coldwork::new);
    public static final DeferredItem<Item> G_VEIL = register("g_veil", 1, "tools");
    public static final DeferredItem<Item> G_COAT = register("g_coat", 1, "tools");
    public static final DeferredItem<Item> G_SHIELD = register("g_shield", "tools", GuardTools.Shield::new);
    public static final DeferredItem<Item> SHIELD_BLANK = register("shield_blank", Coldwork::new);
    public static final DeferredItem<Item> G_BEAM = register("g_beam", 1, "tools");
    public static final DeferredItem<Item> G_SIEVE = register("g_sieve", 1, "tools");
    public static final DeferredItem<Item> G_POT = register("g_pot", 1, "tools");
    public static final DeferredItem<Item> G_QUIVER = register("g_quiver", "tools", CraftTools.ReadyQuiver::new);
    public static final DeferredItem<Item> QUIVER_BLANK = register("quiver_blank", Coldwork::new);
    public static final DeferredItem<Item> G_TRAIL = register("g_trail", 1, "tools");
    public static final DeferredItem<Item> G_BASIN = register("g_basin", 1, "tools");
    public static final DeferredItem<Item> G_LAMP = register("g_lamp", 1, "tools");
    public static final DeferredItem<Item> G_LEGACY = register("g_legacy", 1, "tools");
    public static final DeferredItem<Item> G_RAFT = register("g_raft", 1, "tools");
    public static final DeferredItem<Item> G_CHAIN = register("g_chain", 1, "tools");
    public static final DeferredItem<Item> G_STEP = register("g_step", "tools", MovementTools.Cloudrest::new);
    public static final DeferredItem<Item> STEP_BLANK = register("step_blank", Coldwork::new);
    public static final DeferredItem<Item> G_DRUM = register("g_drum", 1, "tools");
    public static final DeferredItem<Item> G_FAULT = register("g_fault", "tools", CraftTools.StrataMirror::new);
    public static final DeferredItem<Item> FAULT_BLANK = register("fault_blank", Coldwork::new);
    public static final DeferredItem<Item> G_VAULT = register("g_vault", 1, "tools");
    public static final DeferredItem<Item> G_SILENCE = register("g_silence", "tools", properties -> new SilenceBanner(properties.durability(12)));
    public static final DeferredItem<Item> G_QUIET = register("g_quiet", 1, "tools");
    public static final DeferredItem<Item> G_HEART = register("g_heart", "tools", CombatTools.Tidebreaker::new);
    public static final DeferredItem<Item> HEART_BLANK = register("heart_blank", Coldwork::new);
    public static final DeferredItem<Item> G_VOW = register("g_vow", 1, "tools");
    public static final DeferredItem<Item> SWITCH_STAFF = register("switch_staff", 1, "tools");
    public static final DeferredItem<Item> G_SKIFF = register("g_skiff", 1, "tools");
    public static final DeferredItem<Item> G_SHELL = register("g_shell", "tools", MovementTools.Robe::new);
    public static final DeferredItem<Item> SHELL_BLANK = register("shell_blank", Coldwork::new);
    public static final DeferredItem<Item> G_SEAL = register("g_seal", 1, "tools");
    public static final DeferredItem<Item> G_BLOOM = register("g_bloom", 1, "tools");
    public static final DeferredItem<Item> G_BALANCE = register("g_balance", 1, "tools");
    public static final DeferredItem<Item> G_RELAY = register("g_relay", 1, "tools");
    public static final DeferredItem<Item> PULSE_BOOTS = register("pulse_boots", 1, "tools");
    public static final DeferredItem<Item> STILL_SHORE = register("still_shore", 1, "tools");
    public static final DeferredItem<Item> RETURN_SPINDLE = register("return_spindle", 1, "tools");
    public static final DeferredItem<Item> G_LOCK = register("g_lock", 1, "tools");
    public static final DeferredItem<Item> G_SAIL = register("g_sail", "tools", properties -> new WindSail(properties.durability(12)));
    public static final DeferredItem<Item> G_VENT = register("g_vent", 1, "tools");
    public static final DeferredItem<Item> G_ATLAS = register("g_atlas", 1, "tools");
    public static final DeferredItem<Item> G_ANCHOR = register("g_anchor", "tools", MovementTools.Bell::new);
    public static final DeferredItem<Item> ANCHOR_BLANK = register("anchor_blank", Coldwork::new);
    public static final DeferredItem<Item> G_BRIDGE = register("g_bridge", 1, "tools");
    public static final DeferredItem<Item> G_WARD = register("g_ward", 1, "tools");
    public static final DeferredItem<Item> EVAC_FLAG = register("evac_flag", 1, "tools");
    public static final DeferredItem<Item> ASH_LENS = register("ash_lens", 1, "tools");

    // Travel
    public static final DeferredItem<Item> TRAVEL_MUD_LAMP = travel("mud_lamp");
    public static final DeferredItem<Item> TRAVEL_WAX_CASE = travel("wax_case");
    public static final DeferredItem<Item> TRAVEL_CLIFF_SAIL = travel("cliff_sail");
    public static final DeferredItem<Item> TRAVEL_BRINE_JAR = travel("brine_jar");
    public static final DeferredItem<Item> TRAVEL_FIRE_KITE = travel("fire_kite");
    public static final DeferredItem<Item> TRAVEL_ECHO_BUCKET = travel("echo_bucket");
    public static final DeferredItem<Item> TRAVEL_MOTH_COAT = travel("moth_coat");
    public static final DeferredItem<Item> TRAVEL_RAIN_STEP = travel("rain_step");
    public static final DeferredItem<Item> TRAVEL_GLASS_SKIFF = travel("glass_skiff");
    public static final DeferredItem<Item> TRAVEL_LISTENING_RING = travel("listening_ring");
    public static final DeferredItem<Item> TRAVEL_JADE_LITTER = travel("jade_litter");
    public static final DeferredItem<Item> TRAVEL_MARROW_BOX = travel("marrow_box");
    public static final DeferredItem<Item> TRAVEL_FROST_COMPASS = travel("frost_compass");
    public static final DeferredItem<Item> TRAVEL_SEED_CASK = travel("seed_cask");
    public static final DeferredItem<Item> TRAVEL_OATH_CABIN = travel("oath_cabin");
    public static final DeferredItem<Item> TRAVEL_DAWN_SCROLL = travel("dawn_scroll");
    public static final DeferredItem<Item> TRAVEL_SKY_ANCHOR = travel("sky_anchor");
    public static final DeferredItem<Item> TRAVEL_ASH_FAN = travel("ash_fan");

    // Treasures
    public static final DeferredItem<Item> ARMS_WAKE_GOURD = register("arms_wake_gourd", 1, "treasures");
    public static final DeferredItem<Item> ARMS_MOON_LOOP = register("arms_moon_loop", 1, "treasures");
    public static final DeferredItem<Item> ARMS_CINDER_DING = register("arms_cinder_ding", 1, "treasures");
    public static final DeferredItem<Item> ARMS_RECALL_BELL = register("arms_recall_bell", 1, "treasures");
    public static final DeferredItem<Item> ARMS_RIPPLE_FAN = register("arms_ripple_fan", 1, "treasures");
    public static final DeferredItem<Item> ARMS_TWIN_MIRROR = register("arms_twin_mirror", 1, "treasures");
    public static final DeferredItem<Item> BOOT_BLANK = register("boot_blank", "materials", properties -> new Item(properties.stacksTo(1)));
    public static final DeferredItem<Item> PAGODA_BLANK = register("pagoda_blank", "materials", properties -> new Item(properties.stacksTo(1)));
    public static final DeferredItem<Item> ARMS_MIND_PAGODA = register("arms_mind_pagoda", "treasures", properties -> new MindPagoda(properties.durability(12)));
    public static final DeferredItem<Item> ARMS_HEEL_SEAL = register("arms_heel_seal", 1, "treasures");
    public static final DeferredItem<Item> ARMS_ECHO_ORB = register("arms_echo_orb", 1, "treasures");
    public static final DeferredItem<Item> ARMS_FORD_BANNER = register("arms_ford_banner", 1, "treasures");
    public static final DeferredItem<Item> ARMS_WATCH_WHEEL = register("arms_watch_wheel", 1, "treasures");
    public static final DeferredItem<Item> ARMS_SHORE_CENSER = register("arms_shore_censer", 1, "treasures");
    public static final DeferredItem<Item> ARMS_VOLT_VASE = register("arms_volt_vase", 1, "treasures");
    public static final DeferredItem<Item> ARMS_BRINK_PARASOL = register("arms_brink_parasol", 1, "treasures");
    public static final DeferredItem<Item> CHIME_BLANK = register("chime_blank", "materials", properties -> new Item(properties.stacksTo(1)));
    public static final DeferredItem<Item> ARMS_PEAK_CHIME = register("arms_peak_chime", "treasures", properties -> new PeakChime(properties.durability(12)));

    // Arms
    public static final DeferredItem<Item> ARMS_BANK_HOOK = register("arms_bank_hook", "arms", properties -> new ShoreHook(properties.sword(ToolMaterial.IRON, 2, -1.8F)));
    public static final DeferredItem<Item> ARMS_SALT_MACES = register("arms_salt_maces", 1, "arms");
    public static final DeferredItem<Item> EMBER_SABRE = register("ember_sabre", 1, "arms");
    public static final DeferredItem<Item> ARMS_KILN_AXE = register("arms_kiln_axe", 1, "arms");
    public static final DeferredItem<Item> ARMS_SPIDER_BOW = register("arms_spider_bow", "arms", properties -> new SpiderBow(properties.durability(12)));
    public static final DeferredItem<Item> SOUL_SHEARS = register("soul_shears", 1, "arms");
    public static final DeferredItem<Item> ARMS_TIDE_HALBERD = register("arms_tide_halberd", 1, "arms");
    public static final DeferredItem<Item> ARMS_BEAT_AXES = register("arms_beat_axes", 1, "arms");
    public static final DeferredItem<Item> MIRROR_CUT = register("mirror_cut", 1, "arms");
    public static final DeferredItem<Item> ARMS_STRIDE_LANCE = register("arms_stride_lance", 1, "arms");
    public static final DeferredItem<Item> ARMS_COIL_BLADE = register("arms_coil_blade", 1, "arms");
    public static final DeferredItem<Item> ARMS_RIFT_SABER = register("arms_rift_saber", 1, "arms");
    public static final DeferredItem<Item> ARMS_RELAY_SCYTHE = register("arms_relay_scythe", 1, "arms");
    public static final DeferredItem<Item> ARMS_WATCH_BLADES = register("arms_watch_blades", 1, "arms");
    public static final DeferredItem<Item> ARMS_JOIN_MAUL = register("arms_join_maul", 1, "arms");
    public static final DeferredItem<Item> ARMS_SPARK_STING = register("arms_spark_sting", 1, "arms");
    public static final DeferredItem<Item> GROUND_SPEAR = register("ground_spear", 1, "arms");
    public static final DeferredItem<Item> ARMS_CLOUD_GLAIVE = register("arms_cloud_glaive", 1, "arms");
    public static final DeferredItem<Item> ARMS_FLASH_WHIP = register("arms_flash_whip", 1, "arms");

    // Workshop and field tools
    public static final DeferredItem<Item> DEW_PROBE_BLANK = register("dew_probe_blank", Coldwork::new);
    public static final DeferredItem<Item> REED_PROBE_BLANK = register("reed_probe_blank", Coldwork::new);
    public static final DeferredItem<Item> CAPE_BLANK = register("cape_blank", Coldwork::new);
    public static final DeferredItem<Item> SCROLLCASE_BLANK = register("scrollcase_blank", Coldwork::new);
    public static final DeferredItem<Item> SHADE_BLANK = register("shade_blank", Coldwork::new);
    public static final DeferredItem<Item> POLLEN_BLANK = register("pollen_blank", Coldwork::new);
    public static final DeferredItem<Item> GLOVE_BLANK = register("glove_blank", Coldwork::new);
    public static final DeferredItem<Item> BRACE_BLANK = register("brace_blank", Coldwork::new);
    public static final DeferredItem<Item> NET_BLANK = register("net_blank", Coldwork::new);
    public static final DeferredItem<Item> HOOK_BLANK = register("hook_blank", Coldwork::new);
    public static final DeferredItem<Item> SCALE_BLANK = register("scale_blank", Coldwork::new);
    public static final DeferredItem<Item> NEEDLE_BLANK = register("needle_blank", Coldwork::new);
    public static final DeferredItem<Item> SATCHEL_BLANK = register("satchel_blank", Coldwork::new);
    public static final DeferredItem<Item> SAIL_BLANK = register("sail_blank", Coldwork::new);
    public static final DeferredItem<Item> HOOK_FRAME = register("hook_frame", Item::new);
    public static final DeferredItem<Item> SCALE_FRAME = register("scale_frame", Item::new);
    public static final DeferredItem<Item> NEEDLE_FRAME = register("needle_frame", Item::new);
    public static final DeferredItem<Item> G_HOOK = register("g_hook", "tools", CraftTools.BoatHook::new);
    public static final DeferredItem<Item> G_SCALE = register("g_scale", "tools", CraftTools.TravelScale::new);
    public static final DeferredItem<Item> NEEDLE = register("needle", "tools", CraftTools.FlowNeedle::new);
    public static final DeferredItem<Item> OPTIC_BLANK = register("optic_blank", p -> new Optics(p.stacksTo(1)));
    public static final DeferredItem<Item> SHADEGLASS = register("shadeglass", p -> new Optics.Reader(p, false));
    public static final DeferredItem<Item> SONAR = register("sonar", p -> new Optics.Reader(p, true));
    public static final DeferredItem<Item> GLASS_CHIP = register("glass_chip", Item::new);
    public static final DeferredItem<Item> G_KEEL = register("g_keel", "tools", KeelStone::new);
    public static final DeferredItem<Item> KEEL_BLANK = register("keel_blank", SoundingPole.Blank::new);
    public static final DeferredItem<Item> KEEL_FRAME = register("keel_frame", Item::new);
    public static final DeferredItem<Item> G_BUOY = register("g_buoy", "tools", RouteBuoy::new);
    public static final DeferredItem<Item> BUOY_BLANK = register("buoy_blank", SoundingPole.Blank::new);
    public static final DeferredItem<Item> BUOY_FRAME = register("buoy_frame", Item::new);
    public static final DeferredItem<Item> G_POLE = register("g_pole", "tools", SoundingPole::new);
    public static final DeferredItem<Item> G_PLUMB = register("g_plumb", "tools", PlumbLine::new);
    public static final DeferredItem<Item> POLE_FRAME = register("pole_frame", Item::new);
    public static final DeferredItem<Item> PLUMB_BLANK = register("plumb_blank", SoundingPole.Blank::new);
    public static final DeferredItem<Item> POLE_BLANK = register("pole_blank", SoundingPole.Blank::new);

    // Block items
    public static final DeferredItem<BlockItem> DRYING_RACK = registerBlockItem(CofireBlocks.DRYING_RACK);
    public static final DeferredItem<BlockItem> WIDE_DRYING_RACK = registerBlockItem(CofireBlocks.WIDE_RACK);
    public static final DeferredItem<BlockItem> FORGE_BENCH = registerBlockItem(CofireBlocks.FORGE_BENCH);
    public static final DeferredItem<BlockItem> PROOF_STAND = registerBlockItem(CofireBlocks.PROOF_STAND);
    public static final DeferredItem<BlockItem> RAIN_LAMP = registerBlockItem(CofireBlocks.RAIN_LAMP);
    public static final DeferredItem<BlockItem> LINGWEN_DESK = registerBlockItem(CofireBlocks.LINGWEN_DESK);
    public static final DeferredItem<BlockItem> TIANYAN_DESK = registerBlockItem(CofireBlocks.TIANYAN_DESK);
    public static final DeferredItem<BlockItem> DESK_WING = registerBlockItem(CofireBlocks.DESK_WING);
    public static final DeferredItem<BlockItem> SCRIPT_DESK = registerBlockItem(CofireBlocks.SCRIPT_DESK);
    public static final DeferredItem<BlockItem> BERRY_STILL = registerBlockItem(CofireBlocks.BERRY_STILL);
    public static final DeferredItem<BlockItem> GREAT_STILL = registerBlockItem(CofireBlocks.GREAT_STILL);
    public static final DeferredItem<BlockItem> LOTUS_FURNACE = registerBlockItem(CofireBlocks.LOTUS_FURNACE);
    public static final DeferredItem<BlockItem> GREAT_FURNACE = registerBlockItem(CofireBlocks.GREAT_FURNACE);
    public static final DeferredItem<BlockItem> ORE_BOLT = registerBlockItem(CofireBlocks.BOLT_GLASS);
    public static final DeferredItem<BlockItem> INKSTONE = registerBlockItem(CofireBlocks.INKSTONE);
    public static final DeferredItem<BlockItem> RINGING_ORE = registerBlockItem(CofireBlocks.RINGING_ORE);
    public static final DeferredItem<BlockItem> CINNABAR_ORE = registerBlockItem(CofireBlocks.CINNABAR_ORE);
    public static final DeferredItem<BlockItem> GLASS_SEDGE_PATCH = registerBlockItem(CofireBlocks.GLASS_SEDGE_PATCH);
    public static final DeferredItem<BlockItem> BELL = registerBlockItem(CofireBlocks.BELL);
    public static final DeferredItem<BlockItem> SNOW_CUP = registerBlockItem(CofireBlocks.SNOW_CUP);
    public static final DeferredItem<BlockItem> MIRROR_BEAN = registerBlockItem(CofireBlocks.MIRROR_BEAN);
    public static final DeferredItem<BlockItem> HERB_RIFT = registerBlockItem(CofireBlocks.HERB_RIFT);

    // Seeds
    public static final DeferredItem<BlockItem> SOW_HERB_STITCH = seed(CofireBlocks.CROP_HERB_STITCH);
    public static final DeferredItem<BlockItem> SOW_HERB_COOL = seed(CofireBlocks.CROP_HERB_COOL);
    public static final DeferredItem<BlockItem> SOW_HERB_PEPPER = seed(CofireBlocks.CROP_HERB_PEPPER);
    public static final DeferredItem<BlockItem> SOW_HERB_SLEEP = seed(CofireBlocks.CROP_HERB_SLEEP);
    public static final DeferredItem<BlockItem> SOW_HERB_STRAW = seed(CofireBlocks.CROP_HERB_STRAW);
    public static final DeferredItem<BlockItem> SOW_HERB_EYE = seed(CofireBlocks.CROP_HERB_EYE);
    public static final DeferredItem<BlockItem> SOW_HERB_CUT = seed(CofireBlocks.CROP_HERB_CUT);
    public static final DeferredItem<BlockItem> SOW_HERB_MINT = seed(CofireBlocks.CROP_HERB_MINT);
    public static final DeferredItem<BlockItem> SOW_TIDAL = seed(CofireBlocks.CROP_TIDAL);
    public static final DeferredItem<BlockItem> SOW_SNOW = seed(CofireBlocks.CROP_SNOW);
    public static final DeferredItem<BlockItem> SOW_GINGER = seed(CofireBlocks.CROP_GINGER);
    public static final DeferredItem<BlockItem> SOW_MOON = seed(CofireBlocks.CROP_MOON);
    public static final DeferredItem<BlockItem> SOW_RUSH = seed(CofireBlocks.CROP_RUSH);
    public static final DeferredItem<BlockItem> SOW_LENS = seed(CofireBlocks.CROP_LENS);
    public static final DeferredItem<BlockItem> SOW_CLOT_SEED = seed(CofireBlocks.CROP_CLOT_SEED);
    public static final DeferredItem<BlockItem> SOW_BELL = seed(CofireBlocks.CROP_BELL);
    public static final DeferredItem<BlockItem> SOW_PINE = seed(CofireBlocks.CROP_PINE);
    public static final DeferredItem<BlockItem> SOW_REED = seed(CofireBlocks.CROP_REED);
    public static final DeferredItem<BlockItem> SOW_MOSS = seed(CofireBlocks.CROP_MOSS);
    public static final DeferredItem<BlockItem> SOW_ORCHID = seed(CofireBlocks.CROP_ORCHID);
    public static final DeferredItem<BlockItem> SOW_HERB_WILLOW = seed(CofireBlocks.CROP_HERB_WILLOW);
    public static final DeferredItem<BlockItem> SOW_HERB_LOTUS = seed(CofireBlocks.CROP_HERB_LOTUS);
    public static final DeferredItem<BlockItem> SOW_HERB_FAN = seed(CofireBlocks.CROP_HERB_FAN);
    public static final DeferredItem<BlockItem> SOW_HERB_ICICLE = seed(CofireBlocks.CROP_HERB_ICICLE);
    public static final DeferredItem<BlockItem> SOW_HERB_CINDER = seed(CofireBlocks.CROP_HERB_CINDER);
    public static final DeferredItem<BlockItem> SOW_HERB_WICK = seed(CofireBlocks.CROP_HERB_WICK);
    public static final DeferredItem<BlockItem> SOW_HERB_VEIL = seed(CofireBlocks.CROP_HERB_VEIL);
    public static final DeferredItem<BlockItem> SOW_HERB_HUSH = seed(CofireBlocks.CROP_HERB_HUSH);
    public static final DeferredItem<BlockItem> SOW_HERB_SPONGE = seed(CofireBlocks.CROP_HERB_SPONGE);
    public static final DeferredItem<BlockItem> SOW_HERB_SALTB = seed(CofireBlocks.CROP_HERB_SALTB);
    public static final DeferredItem<BlockItem> SOW_HERB_GLASS = seed(CofireBlocks.CROP_HERB_GLASS);
    public static final DeferredItem<BlockItem> SOW_HERB_TEAR = seed(CofireBlocks.CROP_HERB_TEAR);
    public static final DeferredItem<BlockItem> SOW_HERB_BEAN = seed(CofireBlocks.CROP_HERB_BEAN);
    public static final DeferredItem<BlockItem> SOW_HERB_THORN = seed(CofireBlocks.CROP_HERB_THORN);
    public static final DeferredItem<BlockItem> SOW_HERB_HORN = seed(CofireBlocks.CROP_HERB_HORN);
    public static final DeferredItem<BlockItem> SOW_HERB_TONGUE = seed(CofireBlocks.CROP_HERB_TONGUE);
    public static final DeferredItem<BlockItem> SOW_HERB_SCAB = seed(CofireBlocks.CROP_HERB_SCAB);
    public static final DeferredItem<BlockItem> SOW_HERB_GRAFT = seed(CofireBlocks.CROP_HERB_GRAFT);
    public static final DeferredItem<BlockItem> SOW_HERB_SHELL = seed(CofireBlocks.CROP_HERB_SHELL);
    public static final DeferredItem<BlockItem> SOW_HERB_ASH = seed(CofireBlocks.CROP_HERB_ASH);
    public static final DeferredItem<BlockItem> SOW_HERB_BARK = seed(CofireBlocks.CROP_HERB_BARK);
    public static final DeferredItem<BlockItem> SOW_HERB_SCALE = seed(CofireBlocks.CROP_HERB_SCALE);
    public static final DeferredItem<BlockItem> SOW_HERB_SANDAL = seed(CofireBlocks.CROP_HERB_SANDAL);
    public static final DeferredItem<BlockItem> SOW_HERB_DREAM = seed(CofireBlocks.CROP_HERB_DREAM);
    public static final DeferredItem<BlockItem> SOW_HERB_FELT = seed(CofireBlocks.CROP_HERB_FELT);
    public static final DeferredItem<BlockItem> SOW_HERB_LIME = seed(CofireBlocks.CROP_HERB_LIME);
    public static final DeferredItem<BlockItem> SOW_HERB_OWL = seed(CofireBlocks.CROP_HERB_OWL);
    public static final DeferredItem<BlockItem> SOW_HERB_GLOW = seed(CofireBlocks.CROP_HERB_GLOW);
    public static final DeferredItem<BlockItem> SOW_HERB_INKB = seed(CofireBlocks.CROP_HERB_INKB);
    public static final DeferredItem<BlockItem> SOW_HERB_CLAY = seed(CofireBlocks.CROP_HERB_CLAY);
    public static final DeferredItem<BlockItem> SOW_HERB_WIND = seed(CofireBlocks.CROP_HERB_WIND);
    public static final DeferredItem<BlockItem> SOW_HERB_FOX = seed(CofireBlocks.CROP_HERB_FOX);
    public static final DeferredItem<BlockItem> SOW_HERB_SEAM = seed(CofireBlocks.CROP_HERB_SEAM);
    public static final DeferredItem<BlockItem> SOW_HERB_WAX = seed(CofireBlocks.CROP_HERB_WAX);
    public static final DeferredItem<BlockItem> SOW_HERB_COAL = seed(CofireBlocks.CROP_HERB_COAL);
    public static final DeferredItem<BlockItem> SOW_HERB_CHIME = seed(CofireBlocks.CROP_HERB_CHIME);
    public static final DeferredItem<BlockItem> SOW_HERB_SAND = seed(CofireBlocks.CROP_HERB_SAND);
    public static final DeferredItem<BlockItem> SOW_HERB_MICA = seed(CofireBlocks.CROP_HERB_MICA);
    public static final DeferredItem<BlockItem> SOW_HERB_WOLF = seed(CofireBlocks.CROP_HERB_WOLF);
    public static final DeferredItem<BlockItem> SOW_HERB_WAKE = seed(CofireBlocks.CROP_HERB_WAKE);
    public static final DeferredItem<BlockItem> SOW_HERB_PITH = seed(CofireBlocks.CROP_HERB_PITH);
    public static final DeferredItem<BlockItem> SOW_HERB_CRATER = seed(CofireBlocks.CROP_HERB_CRATER);
    public static final DeferredItem<BlockItem> SOW_HERB_BLOOD = seed(CofireBlocks.CROP_HERB_BLOOD);
    public static final DeferredItem<BlockItem> SOW_HERB_NEST = seed(CofireBlocks.CROP_HERB_NEST);
    public static final DeferredItem<BlockItem> SOW_HERB_VENT = seed(CofireBlocks.CROP_HERB_VENT);
    public static final DeferredItem<BlockItem> SOW_HERB_MIRROR = seed(CofireBlocks.CROP_HERB_MIRROR);
    public static final DeferredItem<BlockItem> SOW_HERB_CORAL = seed(CofireBlocks.CROP_HERB_CORAL);
    public static final DeferredItem<BlockItem> SOW_HERB_BELLB = seed(CofireBlocks.CROP_HERB_BELLB);
    public static final DeferredItem<BlockItem> SOW_HERB_HINGE = seed(CofireBlocks.CROP_HERB_HINGE);
    public static final DeferredItem<BlockItem> SOW_HERB_FROST = seed(CofireBlocks.CROP_HERB_FROST);
    public static final DeferredItem<BlockItem> SOW_HERB_SUN = seed(CofireBlocks.CROP_HERB_SUN);
    public static final DeferredItem<BlockItem> SOW_HERB_ANCHOR = seed(CofireBlocks.CROP_HERB_ANCHOR);
    public static final DeferredItem<BlockItem> SOW_HERB_DROUGHT = seed(CofireBlocks.CROP_HERB_DROUGHT);
    public static final DeferredItem<BlockItem> SOW_HERB_RIFT = seed(CofireBlocks.CROP_HERB_RIFT);
    public static final DeferredItem<BlockItem> SOW_HERB_SEAL = seed(CofireBlocks.CROP_HERB_SEAL);
    public static final DeferredItem<BlockItem> SOW_HERB_ECHO = seed(CofireBlocks.CROP_HERB_ECHO);
    public static final DeferredItem<BlockItem> SOW_HERB_SHADE = seed(CofireBlocks.CROP_HERB_SHADE);
    public static final DeferredItem<BlockItem> SOW_HERB_KILN = seed(CofireBlocks.CROP_HERB_KILN);
    public static final DeferredItem<BlockItem> SOW_HERB_BANK = seed(CofireBlocks.CROP_HERB_BANK);
    public static final DeferredItem<BlockItem> SOW_HERB_STAR = seed(CofireBlocks.CROP_HERB_STAR);
    public static final DeferredItem<BlockItem> SOW_HERB_BREATH = seed(CofireBlocks.CROP_HERB_BREATH);
    public static final DeferredItem<BlockItem> SOW_HERB_ROOT = seed(CofireBlocks.CROP_HERB_ROOT);
    public static final DeferredItem<BlockItem> SOW_HERB_TWIN = seed(CofireBlocks.CROP_HERB_TWIN);
    public static final DeferredItem<BlockItem> SOW_HERB_KNOT = seed(CofireBlocks.CROP_HERB_KNOT);

    private static DeferredItem<Item> travel(String kind) {
        String path = "travel_" + kind;
        return register(path, "travel", p -> new TravelGear(p.durability(12), kind));
    }

    private static <K extends Enum<K>> DeferredItem<Item> find(K kind, BiFunction<Properties, K, Item> factory) {
        String path = "find_" + kind.name().toLowerCase(Locale.ROOT);
        return register(path, "treasures", p -> factory.apply(p, kind));
    }

    private static void categorize(String path, String group, String oldPath) {
        Identifier id = Identifier.parse("cofire:" + path);
        GROUPS.put(id, group);
        REGISTRY.addAlias(Identifier.parse("cofire:rbc/" + oldPath), id);
    }

    private static DeferredItem<BlockItem> seed(DeferredBlock<Block> crop) {
        String path = "sow_" + crop.getId().getPath().substring("rbc/crop_".length());
        return register(path, "seeds", p -> new BlockItem(crop.get(), p.useItemDescriptionPrefix()));
    }

    private static <T extends Item> DeferredItem<T> register(String path, String group, Function<Properties, T> factory) {
        categorize(path, group, path);
        return register(path, factory);
    }

    private static DeferredItem<Item> register(String path, int size, String group) {
        return register(path, size, group, path);
    }

    private static DeferredItem<Item> register(String path, int size, String group, String oldPath) {
        categorize(path, group, oldPath);
        return REGISTRY.registerSimpleItem(path, p -> size == 1 ? p.durability(12) : p.stacksTo(size));
    }
}

