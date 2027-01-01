package com.iafenvoy.cofire.item;

import com.iafenvoy.cofire.crafting.Workshop;
import com.iafenvoy.cofire.forge.BalancePlan;
import com.iafenvoy.cofire.registry.CofireDataComponents;
import com.iafenvoy.cofire.registry.CofireResourceKeys;
import com.iafenvoy.saturn.data.cost.CostPayment;
import com.iafenvoy.saturn.data.cost.context.CostContext;
import com.iafenvoy.saturn.runtime.resulting.Result;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.NonNull;

import java.util.UUID;

public final class SoundingPole extends Item {
    public record Rig(int phase, int west, int east, int beam, int fixes, long ready) {
        public static final Codec<Rig> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(1, 3).fieldOf("phase").forGetter(Rig::phase),
                Codec.intRange(0, 3).fieldOf("west").forGetter(Rig::west),
                Codec.intRange(0, 3).fieldOf("east").forGetter(Rig::east),
                Codec.intRange(-2, 2).fieldOf("beam").forGetter(Rig::beam),
                Codec.intRange(0, 2).fieldOf("fixes").forGetter(Rig::fixes),
                Codec.LONG.fieldOf("ready").forGetter(Rig::ready)
        ).apply(i, Rig::new));
    }

    public SoundingPole(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static Rig inspect(ItemStack stack) {
        return stack.get(CofireDataComponents.RIG.get());
    }

    private static boolean open(Level level, BlockPos pos) {
        if (level.isOutsideBuildHeight(pos) || !level.isLoaded(pos)) return false;
        BlockState state = level.getBlockState(pos);
        return state.getFluidState().is(FluidTags.WATER) && state.getCollisionShape(level, pos).isEmpty();
    }

    /**
     * 0 means dry. 7 is a lower bound, never an exact reading.
     */
    public static int depth(Level level, BlockPos feet) {
        BlockPos start = open(level, feet) ? feet : feet.below();
        int depth = 0;
        while (depth < 7 && open(level, start.below(depth))) depth++;
        return depth;
    }

    private static Entity origin(Player player) {
        return player.getVehicle() instanceof AbstractBoat boat ? boat : player;
    }

    public static int depth(Player player) {
        return depth(player.level(), origin(player).blockPosition());
    }

    @Override
    public @NonNull InteractionResult use(@NonNull Level level, @NonNull Player p, @NonNull InteractionHand hand) {
        if (level instanceof ServerLevel server && p instanceof ServerPlayer player) {
            int d = depth(p);
            player.sendSystemMessage(d == 0 ? Component.translatable("cofire.pole.none")
                    : d == 7 ? Component.translatable("cofire.pole.deep")
                    : Component.translatable("cofire.pole.depth", d), true);
            if (d > 0) {
                Entity origin = origin(p);
                if (origin instanceof AbstractBoat boat) {
                    // Keep the reading under the hull, but show the splash clear of the gunwale.
                    double yaw = Math.toRadians(boat.getYRot());
                    double reach = boat.getBbWidth() * .5 + .3;
                    server.sendParticles(ParticleTypes.SPLASH, boat.getX() - Math.cos(yaw) * reach,
                            boat.getY() + .42, boat.getZ() - Math.sin(yaw) * reach, 10, .08, .04, .08, .04);
                } else server.sendParticles(ParticleTypes.SPLASH, p.getX(), p.getY(), p.getZ(), 6, .2, .05, .2, .01);
            }
            p.getCooldowns().addCooldown(p.getItemInHand(hand), 10);
        }
        return InteractionResult.SUCCESS;
    }

    public static final class Blank extends Item {
        public Blank(Properties properties) {
            super(properties.stacksTo(1));
        }

        @Override
        public @NonNull InteractionResult onItemUseFirst(@NonNull ItemStack stack, UseOnContext ctx) {
            Level level = ctx.getLevel();
            Player p = ctx.getPlayer();
            if (p == null || ctx.getHand() != InteractionHand.MAIN_HAND || ctx.getClickedFace() != Direction.UP)
                return InteractionResult.PASS;
            BlockPos pos = ctx.getClickedPos();
            BlockState block = level.getBlockState(pos);
            boolean table = block.is(Blocks.FLETCHING_TABLE);
            if (!table && !block.is(Blocks.WATER_CAULDRON)) return InteractionResult.PASS;
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            if (p.isSpectator() || !p.mayBuild() || !level.mayInteract(p, pos) || stack.getCount() != 1
                    || p.getMainHandItem() != stack || !p.isWithinBlockInteractionRange(pos, 0))
                return InteractionResult.FAIL;
            if (Workshop.rejectSettled(ctx)) return InteractionResult.FAIL;
            Rig r = inspect(stack);
            BalancePlan plan = stack.get(CofireDataComponents.PROFILE.get());
            if (plan == null) {
                Identifier key = stack.getOrDefault(CofireDataComponents.DESIGN.get(), stack.getItem().builtInRegistryHolder().key().identifier());
                plan = level.registryAccess().lookupOrThrow(CofireResourceKeys.BALANCE_PLAN).getValue(key);
                if (plan == null) return this.hint(p, Component.translatable("cofire.balance.missing"));
            }
            long now = level.getGameTime();
            double x = ctx.getClickLocation().x - pos.getX() - .5, z = ctx.getClickLocation().z - pos.getZ() - .5;
            boolean middle = Math.max(Math.abs(x), Math.abs(z)) < .17;
            if (r == null) {
                if (!middle || !table) return this.hint(p, Component.translatable("cofire.balance.center"));
                if (!plan.costs().isEmpty() && CostPayment.pay(plan.costs(),
                        CostContext.of(p, "cofire:balance"))
                        instanceof Result.FailureResult<?>)
                    return this.hint(p, Component.translatable("cofire.balance.cost"));
                Workshop.begin(stack);
                stack.set(CofireDataComponents.PROFILE.get(), plan);
                stack.set(CofireDataComponents.RIG.get(), new Rig(1, 0, 0, 0, 0, now + plan.preparation()));
                return this.hint(p, Component.translatable("cofire.balance.start", plan.preparation(), plan.tension()));
            }
            if (!stack.has(CofireDataComponents.BATCH.get()) || r.phase() == 3 && (r.west() != plan.tension() || r.east() != plan.tension()))
                return this.hint(p, Component.translatable("cofire.balance.batch"));
            if (!stack.has(CofireDataComponents.PROFILE.get())) {
                if (!plan.costs().isEmpty()) return this.hint(p, Component.translatable("cofire.balance.legacy"));
                stack.set(CofireDataComponents.PROFILE.get(), plan);
            }
            if (table) {
                if (r.phase() == 3) return this.hint(p, Component.translatable("cofire.balance.ready"));
                if (r.phase() == 1 && now < r.ready())
                    return this.hint(p, Component.translatable("cofire.balance.setting", (r.ready() - now)));
                int west = r.west(), east = r.east(), beam = r.beam();
                if (!middle) {
                    int step = p.isShiftKeyDown() ? -1 : 1;
                    if (Math.abs(x) > Math.abs(z)) {
                        if (x < 0) west = Math.clamp(west + step, 0, 3);
                        else east = Math.clamp(east + step, 0, 3);
                    } else beam = Math.clamp(beam + (z < 0 ? -1 : 1), -2, 2);
                }
                if (r.phase() == 1 && middle) return this.hint(p, Component.translatable("cofire.balance.adjust"));
                long ready = r.phase() == 1 ? now + plan.assembly() : r.ready();
                stack.set(CofireDataComponents.RIG.get(), new Rig(2, west, east, beam, r.fixes(), ready));
                if (p instanceof ServerPlayer player)
                    player.sendSystemMessage(Component.translatable("cofire.balance.progress", west, east, beam, plan.tension(), plan.tension(), plan.beam(), Math.max(0, ready - now)), true);
                return InteractionResult.SUCCESS;
            }
            if (block.getValue(LayeredCauldronBlock.LEVEL) != 3)
                return this.hint(p, Component.translatable("cofire.balance.water"));
            if (r.phase() == 1) return this.hint(p, Component.translatable("cofire.balance.first"));
            if (now < r.ready()) return this.hint(p, Component.translatable("cofire.balance.wait", (r.ready() - now)));
            boolean loaded = r.phase() == 3;
            if (p.isShiftKeyDown() != loaded)
                return this.hint(p, loaded ? Component.translatable("cofire.balance.loaded") : Component.translatable("cofire.balance.unloaded"));
            int roll = r.west() - r.east();
            boolean pass = loaded ? r.beam() == plan.beam() : roll == 0 && r.west() == plan.tension();
            ((ServerLevel) level).sendParticles(ParticleTypes.SPLASH, pos.getX() + .5 + .12 * roll, pos.getY() + 1, pos.getZ() + .5, 10, .1, .04, .1, .02);
            if (pass && !loaded) {
                stack.set(CofireDataComponents.RIG.get(), new Rig(3, r.west(), r.east(), r.beam(), r.fixes(), now + plan.trial()));
                return this.hint(p, Component.translatable("cofire.balance.trial", plan.trial()));
            }
            if (!pass && Math.abs(roll) < 3 && r.fixes() < 2) {
                stack.set(CofireDataComponents.RIG.get(), new Rig(2, r.west(), r.east(), r.beam(), r.fixes() + 1, now + plan.repair()));
                return this.hint(p, loaded
                        ? Component.translatable("cofire.balance.beam", plan.beam(), r.fixes() + 1)
                        : Component.translatable("cofire.balance.tension", plan.tension(), r.fixes() + 1));
            }
            UUID batch = Workshop.begin(stack);
            ItemStack product = plan.make(pass, r.fixes());
            p.setItemInHand(ctx.getHand(), product);
            Workshop.finish(ctx, Workshop.Craft.FORGING, batch, product, pass);
            return this.hint(p, pass ? Component.translatable("cofire.balance.success", product.getHoverName()) : Component.translatable("cofire.balance.failed"));
        }

        private InteractionResult hint(Player p, Component text) {
            p.sendSystemMessage(Component.translatable("cofire.balance.title", text));
            return InteractionResult.SUCCESS;
        }
    }
}