package com.iafenvoy.cofire.item;

import com.iafenvoy.cofire.crafting.*;
import com.iafenvoy.cofire.registry.CofireDataComponents;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.cofire.registry.CofireResourceKeys;
import com.iafenvoy.cofire.registry.tag.CofireBlockTags;
import com.iafenvoy.cofire.talisman.RainLamp;
import com.iafenvoy.cofire.world.Flame;
import com.iafenvoy.mxt.api.TalismanBrush;
import com.iafenvoy.mxt.data.alchemy.SpiritHerb;
import com.iafenvoy.mxt.data.item.TalismanComponent;
import com.iafenvoy.mxt.registry.MxtDataComponents;
import com.iafenvoy.mxt.registry.MxtItems;
import com.iafenvoy.mxt.runtime.alchemy.SpiritHerbService;
import com.iafenvoy.mxt.runtime.item.QualityService;
import com.iafenvoy.saturn.data.cost.CostPayment;
import com.iafenvoy.saturn.data.cost.context.CostContext;
import com.iafenvoy.saturn.runtime.resulting.Result;
import com.iafenvoy.saturn.util.DefinitionText;
import com.iafenvoy.saturn.util.HolderHelper;
import com.iafenvoy.saturn.util.formula.FormulaContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

import java.util.List;
import java.util.Optional;
import java.util.StringJoiner;
import java.util.UUID;

public class PaperItem extends Item {
    public static final class Brush extends PaperItem implements TalismanBrush {
        public Brush(Properties properties) {
            super(properties, true);
        }

        @Override
        public boolean accepts(ItemStack brush, ItemStack pigment) {
            return pigment.is(CofireItems.SIG_INK.get()) || TalismanBrush.super.accepts(brush, pigment);
        }

        @Override
        public boolean overrideStackedOnOther(@NonNull ItemStack self, @NonNull Slot slot, @NonNull ClickAction click, @NonNull Player player) {
            return MxtItems.TALISMAN_BRUSH.get().overrideStackedOnOther(self, slot, click, player);
        }

        @Override
        public boolean overrideOtherStackedOnMe(@NonNull ItemStack self, @NonNull ItemStack other, @NonNull Slot slot, @NonNull ClickAction click,
                                                @NonNull Player player, @NonNull SlotAccess cursor) {
            return MxtItems.TALISMAN_BRUSH.get().overrideOtherStackedOnMe(self, other, slot, click, player, cursor);
        }
    }

    public static boolean screened(Level level, BlockPos table) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos near = table.relative(side, ScriptDesk.reach(level.getBlockState(table)));
            if (level.isLoaded(near) && level.getBlockState(near).is(CofireBlockTags.WIND_SCREEN)) return true;
        }
        return false;
    }

    private static Component dryingHint(int humidity, boolean exposed) {
        return switch (humidity) {
            case 0 -> Component.translatable("cofire.paper.too_dry");
            case 4 -> Component.translatable("cofire.paper.too_wet");
            default -> Component.translatable("cofire.paper.seconds", InkState.drySeconds(humidity, exposed));
        };
    }

    private final boolean practice;

    public PaperItem(Properties properties) {
        this(properties, false);
    }

    private PaperItem(Properties properties, boolean practice) {
        super(properties);
        this.practice = practice;
    }

    @Override
    public @NonNull InteractionResult onItemUseFirst(@NonNull ItemStack held, UseOnContext ctx) {
        if (ctx.getLevel().getBlockState(ctx.getClickedPos()).getBlock() instanceof ScriptDesk)
            return InteractionResult.PASS;
        return this.draw(ctx, ctx.getItemInHand(), null);
    }

    public InteractionResult draw(UseOnContext ctx, ItemStack paper, ItemStack deskPen) {
        Player player = ctx.getPlayer();
        if (player == null || ctx.getHand() != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        BlockPos pos = ctx.getClickedPos();
        BlockState block = ctx.getLevel().getBlockState(pos);
        boolean adjust = !this.practice && block.getBlock() instanceof Inkstone && player.isShiftKeyDown();
        boolean grind = !this.practice && block.is(Blocks.GRINDSTONE);
        boolean dip = this.practice && block.is(Blocks.WATER_CAULDRON);
        boolean seal = !this.practice && block.getBlock() instanceof DryingRack;
        if (!adjust && !grind && !dip && !seal && (ctx.getClickedFace() != Direction.UP || !ScriptDesk.table(block)))
            return InteractionResult.PASS;
        if (!(ctx.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        ItemStack brush = deskPen == null ? player.getOffhandItem() : deskPen;
        if (paper.getCount() != 1 || !player.mayBuild() || !level.mayInteract(player, pos))
            return InteractionResult.FAIL;
        if (Workshop.settled(level, paper)) {
            player.sendSystemMessage(Component.translatable("cofire.rack.duplicate"));
            return InteractionResult.FAIL;
        }
        long now = level.getGameTime();
        if (adjust) return Inkstone.adjust(level, pos, player, paper);
        if (this.practice && (dip || now >= paper.getOrDefault(CofireDataComponents.WATER_UNTIL.get(), 0L))) {
            paper.remove(CofireDataComponents.INK.get());
            paper.remove(CofireDataComponents.INK_STATE.get());
            if (dip) paper.set(CofireDataComponents.WATER_UNTIL.get(), now + 1200);
            else paper.remove(CofireDataComponents.WATER_UNTIL.get());
            player.sendSystemMessage(Component.translatable(dip ? "cofire.paper.practice" : "cofire.paper.dry"));
            return InteractionResult.SUCCESS;
        }
        Vec3 point = ctx.getClickLocation();
        double u = point.x - pos.getX(), v = point.z - pos.getZ();
        if (!grind && !seal && !(u >= 0 && u <= 1 && v >= 0 && v <= 1 && Math.abs(point.y - pos.getY() - 1) < .001))
            return InteractionResult.FAIL;
        int x = Math.clamp((int) ((point.x - pos.getX()) * 3), 0, 2);
        int z = Math.clamp((int) ((point.z - pos.getZ()) * 3), 0, 2);
        int grid = deskPen != null && level.getBlockEntity(pos) instanceof ScriptDesk.Desk desk ? desk.grid() : 3;
        char zone = (char) ('1' + x + 3 * z);
        char node = player.isShiftKeyDown() ? zone : ScriptGrid.node(u, v, grid);
        String path = paper.getOrDefault(CofireDataComponents.INK.get(), "");
        if (!seal && !grind && !adjust && !dip && !path.isEmpty() && ScriptGrid.size(path) != grid) {
            player.sendSystemMessage(Component.translatable("cofire.desk.grid", grid, grid));
            return InteractionResult.FAIL;
        }
        Registry<ScriptPattern> patterns = ctx.getLevel().registryAccess().lookupOrThrow(CofireResourceKeys.SCRIPT_PATTERN);
        Optional<PaperStock> stock = PaperStock.lookup(level.registryAccess(), paper);
        if (!this.practice && stock.isEmpty()) {
            player.sendSystemMessage(Component.translatable("cofire.paper.source"));
            return InteractionResult.FAIL;
        }
        int capacity = stock.map(s -> s.limit(paper)).orElse(12);
        InkState ink = paper.getOrDefault(CofireDataComponents.INK_STATE.get(), new InkState(SplitFlow.ink(path), 0, 0, 0, 0));
        if (ink.moisture().size() > ink.spent() || ink.spent() < SplitFlow.ink(path) || ink.left(capacity) < 0 || !path.isEmpty() && !ScriptPattern.valid(path))
            return InteractionResult.FAIL;

        FlowTrial trialState = paper.get(CofireDataComponents.TRIAL.get());
        Optional<Identifier> edge = Workshop.pressedEdge(paper);
        ItemStack material = player.getOffhandItem();
        boolean press = !this.practice && !seal && !grind && player.isShiftKeyDown() && (node == '4' || node == '6')
                && (edge.isPresent() && path.isEmpty() || !material.isEmpty()
                && patterns.stream().anyMatch(p -> p.edging().filter(material::is).isPresent()));
        if (grind || press) {
            if (!path.isEmpty() || trialState != null || edge.isPresent() || ink.spent() != 0) {
                player.sendSystemMessage(Component.translatable(edge.isPresent() ? "cofire.paper.pressed" : "cofire.paper.blank"));
                return InteractionResult.SUCCESS;
            }
            if (material.getCount() != 1 || patterns.stream().noneMatch(p -> p.edging().filter(material::is).isPresent())) {
                player.sendSystemMessage(Component.translatable("cofire.paper.catalyst"));
                return InteractionResult.SUCCESS;
            }
            int bevel = Workshop.bevel(material);
            if (grind) {
                Direction facing = block.getValue(BlockStateProperties.HORIZONTAL_FACING);
                double side = facing.getAxis() == Direction.Axis.Z ? u : v;
                if (!(u >= 0 && u <= 1 && v >= 0 && v <= 1 && Math.abs(side - .5) >= .04)) {
                    player.sendSystemMessage(Component.translatable("cofire.paper.axis"));
                    return InteractionResult.SUCCESS;
                }
                int next = bevel | (side < .5 ? 1 : 2);
                if (next != bevel) {
                    material.set(CofireDataComponents.BEVEL.get(), next);
                    level.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, .5F, 1.3F);
                }
                player.sendSystemMessage(Component.translatable(next == 3 ? "cofire.paper.both" : "cofire.paper.other"));
                return InteractionResult.SUCCESS;
            }
            if (bevel != 3 || DryingRack.find(level, pos) == null) {
                player.sendSystemMessage(Component.translatable("cofire.paper.grind"));
                return InteractionResult.SUCCESS;
            }
            Workshop.begin(paper);
            paper.set(CofireDataComponents.EDGE.get(), material.getItem().builtInRegistryHolder().key().identifier());
            material.shrink(1);
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, .6F, .8F);
            player.sendSystemMessage(Component.translatable("cofire.paper.bound"));
            return InteractionResult.SUCCESS;
        }
        if (seal) {
            if (trialState == null || !trialState.current(path) || trialState.design().isEmpty()
                    || !trialState.dimension().equals(level.dimension().identifier()) || !trialState.table().closerThan(pos, 2.1)
                    || !level.hasChunkAt(trialState.table()) || ScriptGrid.size(path) > ScriptDesk.limit(level.getBlockState(trialState.table()))) {
                player.sendSystemMessage(Component.translatable("cofire.paper.test"));
                return InteractionResult.SUCCESS;
            }
            DryingRack.Rack target = DryingRack.find(level, trialState.table());
            if (target == null || !pos.equals(target.getBlockPos()) || target.full() || !level.mayInteract(player, trialState.table())) {
                player.sendSystemMessage(Component.translatable("cofire.paper.clip"));
                return InteractionResult.SUCCESS;
            }
            String checked = path;
            List<ScriptPattern> matches = patterns.stream().filter(p -> p.routes().contains(checked)).toList();
            if (matches.size() != 1 || !matches.getFirst().inscription().is(trialState.design().orElseThrow())) {
                player.sendSystemMessage(Component.translatable("cofire.paper.changed"));
                return InteractionResult.FAIL;
            }
            ScriptPattern pattern = matches.getFirst();
            if (!pattern.accepts(paper) || !pattern.bound(paper)) return InteractionResult.FAIL;
            if (!pattern.edging().flatMap(HolderHelper::idOptional).equals(edge)) {
                player.sendSystemMessage(Component.translatable("cofire.paper.wrong_edge"));
                return InteractionResult.SUCCESS;
            }
            if (!pattern.conditions().isEmpty()) {
                FormulaContext context = FormulaContext.of(player);
                if (pattern.conditions().stream().anyMatch(c -> !c.test(player, context))) {
                    String requirement = pattern.requirement();
                    player.sendSystemMessage(requirement.startsWith("cofire.paper.")
                            ? Component.translatable(requirement) : Component.literal(requirement));
                    return InteractionResult.SUCCESS;
                }
            }
            if (CostPayment.pay(pattern.costs(), CostContext.of(player, "cofire:inscription")) instanceof Result.FailureResult<?>) {
                player.sendSystemMessage(Component.translatable("cofire.paper.cost"));
                return InteractionResult.SUCCESS;
            }
            ItemStack result = MxtItems.TALISMAN.get().getDefaultInstance();
            result.set(MxtDataComponents.TALISMAN, new TalismanComponent(Optional.of(pattern.inscription()), TalismanComponent.TriggerMode.FIRE));
            if (!pattern.grades().isEmpty()) QualityService.set(result, pattern.grades().get(ink.grade()));
            UUID batch = Workshop.begin(paper);
            player.setItemInHand(ctx.getHand(), ItemStack.EMPTY);
            target.hang(player, trialState.table(), batch, result, pattern.dryTicks());
            return InteractionResult.SUCCESS;
        }
        int dryCells = 0;
        boolean reveal = false;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos near = pos.relative(side, ScriptDesk.reach(block));
            if (!level.hasChunkAt(near)) continue;
            Flame flame = RainLamp.active(level, near);
            if (flame != null) {
                // Bits 0..8 follow the desk grid from north-west to south-east.
                dryCells |= !flame.directionalDrying() ? 0x1ff : switch (side) {
                    case NORTH -> 0b000_000_111;
                    case SOUTH -> 0b111_000_000;
                    case WEST -> 0b001_001_001;
                    case EAST -> 0b100_100_100;
                    default -> 0;
                };
                reveal |= flame.reveal();
            }
        }
        boolean showers = level.isRainingAt(pos.above()) && !TravelParty.underCape(player) && !TravelParty.sheltered(player, pos);
        boolean rain = showers && !FieldRemedy.protectedPaper(paper, player, false);
        int baseHumidity = stock.map(PaperStock::moisture).orElse(2) + paper.getOrDefault(CofireDataComponents.DILUTION.get(), 0)
                + (rain ? 2 : 0);
        int heated = Math.clamp(baseHumidity - 1, 0, 4);
        int ambient = Math.clamp(baseHumidity, 0, 4);
        int humidity = (dryCells & (1 << (zone - '1'))) != 0 ? heated : ambient;
        if (path.isEmpty() && player.isShiftKeyDown() && node == '5') {
            patterns.listElements().filter(h -> ScriptGrid.size(h.value().strokes()) == grid).filter(h -> this.practice || h.value().accepts(paper)).forEach(entry -> player.sendSystemMessage(
                    DefinitionText.nameOrId(entry.value().inscription()).copy()
                            .append(" " + ScriptGrid.display(entry.value().strokes()))));
            player.sendSystemMessage(Component.translatable("cofire.paper.north"));
            boolean exposed = rain && !screened(level, pos);
            if (dryCells == 0 || dryCells == 0x1ff) {
                player.sendSystemMessage(Component.translatable("cofire.paper.uniform", humidity, dryingHint(humidity, exposed)));
            } else {
                StringJoiner cells = new StringJoiner(", ");
                for (int i = 0; i < 9; i++) if ((dryCells & (1 << i)) != 0) cells.add(Integer.toString(i + 1));
                player.sendSystemMessage(Component.translatable("cofire.paper.edges", cells.toString(), heated, dryingHint(heated, exposed),
                        ambient, dryingHint(ambient, exposed)));
            }
            return InteractionResult.SUCCESS;
        }
        DryingRack.Rack rack = this.practice ? null : DryingRack.find(level, pos);
        if (!this.practice && !player.isShiftKeyDown() && path.isEmpty() && (rack == null || rack.full())) {
            player.sendSystemMessage(Component.translatable(rack == null ? "cofire.paper.line" : "cofire.paper.full"));
            return InteractionResult.SUCCESS;
        }
        if (!this.practice && trialState != null && trialState.attempts() == 2 && trialState.current(path)
                && (!player.isShiftKeyDown() || node != '5')) {
            player.sendSystemMessage(Component.translatable("cofire.paper.final"));
            return InteractionResult.SUCCESS;
        }
        if (player.isShiftKeyDown()) {
            if (node == '5') {
                String route = path;
                List<ScriptPattern> options = patterns.listElements().map(Holder.Reference::value).filter(p -> p.routes().stream().anyMatch(r -> r.startsWith(route))).toList();
                List<ScriptPattern> matches = options.stream().filter(p -> p.routes().contains(route)).toList();
                if (matches.size() > 1) {
                    player.sendSystemMessage(Component.translatable("cofire.paper.duplicate"));
                    return InteractionResult.FAIL;
                }
                if (!this.practice) {
                    if (rack == null) {
                        player.sendSystemMessage(Component.translatable("cofire.paper.station"));
                        return InteractionResult.SUCCESS;
                    }
                    if (!matches.isEmpty()) {
                        ScriptPattern recipe = matches.getFirst();
                        if (!recipe.accepts(paper) || !recipe.bound(paper)) return InteractionResult.FAIL;
                        if (recipe.sample().isPresent() && !material.is(recipe.sample().get())) {
                            player.sendSystemMessage(Component.translatable("cofire.paper.sample").append(recipe.sample().get().value().getDefaultInstance().getHoverName()));
                            return InteractionResult.SUCCESS;
                        }
                    }
                    boolean repeat = trialState != null && trialState.current(route);
                    int attempts = trialState == null ? 1 : trialState.attempts() + (repeat ? 0 : 1);
                    if (attempts > 2 || attempts == 2 && matches.isEmpty()) return spoil(ctx, paper);
                    Optional<Identifier> design = matches.stream().findFirst().flatMap(p -> HolderHelper.idOptional(p.inscription()));
                    FlowTrial proof = new FlowTrial(trialState == null ? route : trialState.first(), route, attempts, false, design,
                            pos.immutable(), level.dimension().identifier());
                    paper.set(CofireDataComponents.TRIAL.get(), proof);
                    if (attempts == 2)
                        player.sendSystemMessage(Component.translatable("cofire.paper.history", ScriptGrid.display(proof.first()), ScriptGrid.display(route)));
                    if (design.isPresent()) {
                        player.sendSystemMessage(Component.translatable(deskPen == null ? "cofire.paper.passed" : "cofire.desk.passed", attempts));
                        return InteractionResult.SUCCESS;
                    }
                    player.sendSystemMessage(Component.translatable("cofire.paper.retry"));
                } else if (matches.size() == 1) {
                    player.sendSystemMessage(Component.translatable("cofire.paper.clear").append(
                            DefinitionText.nameOrId(matches.getFirst().inscription())));
                    paper.remove(CofireDataComponents.INK.get());
                    paper.remove(CofireDataComponents.INK_STATE.get());
                    return InteractionResult.SUCCESS;
                }
                if (route.startsWith("2W") || route.startsWith("8W")) {
                    player.sendSystemMessage(Component.translatable(route.endsWith("v") && route.length() == 5 ?
                            "cofire.paper.single" : route.length() == 9 ? "cofire.paper.shared" : route.startsWith("8W") ? "cofire.paper.north_out" : "cofire.paper.south_out"));
                    return InteractionResult.SUCCESS;
                }
                if (route.contains("J")) {
                    player.sendSystemMessage(Component.translatable("cofire.paper.backflow"));
                    return InteractionResult.SUCCESS;
                }
                SplitFlow flow = SplitFlow.read(route);
                if (flow != null && patterns.stream().anyMatch(ScriptPattern::split)) {
                    player.sendSystemMessage(Component.translatable(switch (flow.test()) {
                        case SHORT -> "cofire.paper.short";
                        case UNEVEN -> "cofire.paper.uneven";
                        case NARROW -> "cofire.paper.narrow";
                        case INCOMPLETE -> "cofire.paper.incomplete";
                        case PASS -> "cofire.paper.direction";
                    }));
                    return InteractionResult.SUCCESS;
                }
                String problem = ScriptPattern.diagnosis(route);
                if (problem != null && patterns.stream().anyMatch(ScriptPattern::enclosure) &&
                        options.stream().allMatch(ScriptPattern::enclosure)) {
                    player.sendSystemMessage(Component.translatable(problem));
                    return InteractionResult.SUCCESS;
                }
                if (reveal && options.isEmpty()) {
                    int good = patterns.stream().flatMap(p -> p.routes().stream()).mapToInt(r -> commonPrefix(route, r)).max().orElse(0);
                    player.sendSystemMessage(Component.translatable("cofire.paper.reverse", (good + 1)));
                }
                player.sendSystemMessage(Component.translatable(options.isEmpty() ? "cofire.paper.undo" : "cofire.paper.continue"));
            } else if (grid > 3 && node == '1' && !path.isEmpty()) {
                String lifted = path + "/";
                if (!ScriptPattern.valid(lifted) || !this.practice && patterns.stream()
                        .noneMatch(pattern -> pattern.strokes().startsWith(lifted))) {
                    player.sendSystemMessage(Component.translatable("cofire.paper.no_lift"));
                    return InteractionResult.SUCCESS;
                }
                path = lifted;
                player.sendSystemMessage(Component.translatable("cofire.paper.new_run"));
            } else if (!path.isEmpty()) {
                boolean wet = now < ink.dries();

                if (!this.practice && !path.endsWith("|") && !path.endsWith("/") && (wet && ink.blots() != 0 || !wet && (ink.scrapes() != 0 || ink.left(capacity) < 2 || !brush.is(CofireItems.BRUSH.get())))) {
                    player.sendSystemMessage(Component.translatable(wet ? "cofire.paper.blot" : "cofire.paper.scrape"));
                    return InteractionResult.SUCCESS;
                }
                if (this.practice) ink = new InkState(SplitFlow.ink(path.substring(0, path.length() - 1)), 0, 0, 0, 0);
                else if (!path.endsWith("|") && !path.endsWith("/")) {
                    if (!wet) brush.hurtAndBreak(1, player, EquipmentSlot.OFFHAND);
                    ink = ink.erase(wet);
                }
                path = path.substring(0, path.length() - 1);
            }
        } else {
            if (path.endsWith("|") && node == path.charAt(1)) return InteractionResult.SUCCESS;
            if (path.endsWith("W") && node == '5' || path.endsWith("v") && node != '5')
                return InteractionResult.SUCCESS;
            boolean same = !path.isEmpty() && path.charAt(path.length() - 1) == node;
            if (path.endsWith("^") || path.endsWith("!") || same && !ScriptPattern.outward(node, u, v))
                return InteractionResult.SUCCESS;
            String fork = path + "|";
            boolean lift = path.length() >= 3 && node == path.charAt(1) && !path.contains("|") &&
                    patterns.stream().filter(ScriptPattern::split).flatMap(p -> p.routes().stream()).anyMatch(r -> r.startsWith(fork));
            boolean wide = same && path.contains("|") && (this.practice || brush.is(CofireItems.BRUSH.get()));
            boolean down = (path.equals("2") || path.equals("8")) && node == '5' && (this.practice || brush.is(CofireItems.BRUSH.get()))
                    && patterns.stream().anyMatch(p -> ScriptPattern.drains(p.strokes()));
            boolean drain = same && (path.startsWith("2W") && (node == '7' || node == '9') || path.startsWith("8W") && (node == '1' || node == '3'));
            String bridge = path + "B";
            boolean crossing = node == '5' && path.contains("|") && patterns.stream()
                    .flatMap(p -> p.bridges().stream()).anyMatch(r -> r.startsWith(bridge));
            if (crossing && ink.firstDry() == 0) {
                player.sendSystemMessage(Component.translatable("cofire.paper.legacy"));
                return InteractionResult.SUCCESS;
            }
            boolean layered = crossing && patterns.stream().anyMatch(p -> p.layered(paper) && p.acceptsInk(paper)
                    && p.bridges().stream().anyMatch(route -> route.startsWith(bridge)));
            String trial = path + (crossing ? (!layered && now < ink.firstDry() ? 'J' : 'B') : lift ? '|' : wide ? '!' : down ? 'W' : drain ? 'v' : same ? '^' : node);
            if (!this.practice && patterns.stream().anyMatch(p -> p.routes().contains(trial) && !p.acceptsInk(paper))) {
                player.sendSystemMessage(Component.translatable("cofire.paper.pigment"));
                return InteractionResult.SUCCESS;
            }
            if (!this.practice && patterns.stream().anyMatch(p -> p.routes().contains(trial) && !p.accepts(paper))) {
                player.sendSystemMessage(Component.translatable("cofire.paper.base"));
                return InteractionResult.SUCCESS;
            }
            if (!this.practice && patterns.stream().anyMatch(p -> p.routes().stream().anyMatch(r -> r.startsWith(trial)))
                    && patterns.stream().noneMatch(p -> p.edging().flatMap(HolderHelper::idOptional).equals(edge)
                    && p.routes().stream().anyMatch(r -> r.startsWith(trial)))) {
                player.sendSystemMessage(Component.translatable("cofire.paper.edge"));
                return InteractionResult.SUCCESS;
            }
            if (humidity == 0) player.sendSystemMessage(Component.translatable("cofire.paper.parched"));
            else if (humidity == 4) player.sendSystemMessage(Component.translatable("cofire.paper.rain"));
            else if (ink.left(capacity) == 0) player.sendSystemMessage(Component.translatable("cofire.paper.empty"));
            else if (ScriptPattern.valid(trial)) {
                if (!this.practice) {
                    List<ScriptPattern> complete = patterns.stream().filter(p -> p.routes().contains(trial)).toList();
                    if (complete.size() == 1 && !complete.getFirst().bound(paper)) {
                        Optional<Holder<Item>> binder = complete.getFirst().binder();
                        if (paper.has(CofireDataComponents.BINDER.get()) || binder.isEmpty())
                            return InteractionResult.FAIL;
                        if (!material.is(binder.get())) {
                            player.sendSystemMessage(Component.translatable("cofire.paper.binder").append(binder.get().value().getDefaultInstance().getHoverName()));
                            return InteractionResult.SUCCESS;
                        }
                        Optional<Holder<SpiritHerb>> herb = SpiritHerbService.find(player.registryAccess(), material);
                        if (herb.isPresent() && herb.get().value().growth().filter(g ->
                                SpiritHerbService.age(material, herb.get().value()) < g.matureAge()).isPresent()) {
                            player.sendSystemMessage(Component.translatable("cofire.paper.young"));
                            return InteractionResult.SUCCESS;
                        }
                        paper.set(CofireDataComponents.BINDER.get(), binder.get().unwrapKey().orElseThrow().identifier());
                        material.shrink(1);
                    }
                }
                if (!lift && showers && !rain) FieldRemedy.protectedPaper(paper, player, true);
                if (!lift) ink = ink.stroke(humidity, now, rain && !screened(level, pos), path.isEmpty());
                path = trial;
                if (crossing)
                    player.sendSystemMessage(Component.translatable(layered ? "cofire.paper.layer_cross" : path.endsWith("J") ? "cofire.paper.join" : "cofire.paper.bridge"));
                if (crossing && path.endsWith("J") && !this.practice && ink.blots() == 0)
                    player.sendSystemMessage(Component.translatable("cofire.paper.rescue"));
                if (drain && path.length() == 5)
                    player.sendSystemMessage(Component.translatable("cofire.paper.outlet"));
                if (lift) player.sendSystemMessage(Component.translatable("cofire.paper.lift", path.substring(1, 2)));
            } else player.sendSystemMessage(Component.translatable("cofire.paper.broken"));
        }
        if (!this.practice && trialState != null && !path.equals(paper.getOrDefault(CofireDataComponents.INK.get(), ""))) {
            if (trialState.attempts() == 2) return spoil(ctx, paper);
            paper.set(CofireDataComponents.TRIAL.get(), trialState.invalidate());
        }
        if (!path.isEmpty()) {
            if (!this.practice) Workshop.begin(paper);
            String current = path;
            if (current.contains("|") && patterns.stream().flatMap(p -> p.bridges().stream())
                    .anyMatch(route -> route.startsWith(current + "B"))) {
                long remaining = ink.firstDry() - now;
                boolean layered = patterns.stream().anyMatch(p -> p.layered(paper) && p.acceptsInk(paper)
                        && p.bridges().stream().anyMatch(route -> route.startsWith(current + "B")));
                player.sendSystemMessage(ink.firstDry() == 0 ? Component.translatable("cofire.paper.legacy")
                        : layered ? Component.translatable("cofire.paper.layer_ready")
                        : remaining > 0 ? Component.translatable("cofire.paper.bridge_wait", (remaining + 19) / 20)
                        : Component.translatable("cofire.paper.bridge_ready"));
            }
            CraftJournal journal = CraftJournal.of(player);
            List<@NotNull String> hints = patterns.stream()
                    .filter(p -> HolderHelper.idOptional(p.inscription()).flatMap(id -> journal.find(Workshop.Craft.INSCRIPTION, id)).isPresent())
                    .flatMap(p -> p.routes().stream())
                    .filter(r -> r.startsWith(current) && r.length() > current.length())
                    .map(r -> r.substring(current.length(), current.length() + 1)).distinct().sorted().toList();
            if (current.startsWith("5") && !current.contains("|") && patterns.stream().filter(ScriptPattern::split)
                    .flatMap(p -> p.routes().stream()).anyMatch(r -> r.startsWith(current + "|")))
                player.sendSystemMessage(Component.translatable("cofire.paper.branch", current.substring(1, 2)));
            if (!hints.isEmpty()) {
                MutableComponent choices = Component.empty();
                boolean first = true;
                for (String hint : hints) {
                    if (!first) choices.append(Component.translatable("cofire.paper.or"));
                    first = false;
                    choices.append("/".equals(hint) ? Component.translatable("cofire.paper.raise") : "B".equals(hint) ? Component.translatable("cofire.paper.wait") : Component.literal(ScriptGrid.display(hint)));
                }
                player.sendSystemMessage(Component.translatable("cofire.paper.hint", choices));
            }
        }
        paper.set(CofireDataComponents.INK_STATE.get(), ink);
        paper.set(CofireDataComponents.INK.get(), path);
        if (player instanceof ServerPlayer server)
            server.sendSystemMessage(Component.translatable(this.practice ? "cofire.paper.water" : "cofire.paper.ink", ScriptGrid.display(path), humidity, ink.left(capacity)), true);
        return InteractionResult.SUCCESS;
    }

    private static InteractionResult spoil(UseOnContext ctx, ItemStack paper) {
        ItemStack waste = CofireItems.WASTE_PAPER.get().getDefaultInstance();
        UUID batch = Workshop.begin(paper);
        paper.shrink(1);
        ctx.getPlayer().setItemInHand(ctx.getHand(), waste);
        Workshop.finish(ctx, Workshop.Craft.INSCRIPTION, batch, waste, false);
        ctx.getPlayer().sendSystemMessage(Component.translatable("cofire.paper.spent"));
        return InteractionResult.SUCCESS;
    }

    private static int commonPrefix(String a, String b) {
        int n = 0;
        while (n < a.length() && n < b.length() && a.charAt(n) == b.charAt(n)) n++;
        return n;
    }
}

