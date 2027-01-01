package com.iafenvoy.cofire.talisman;

import com.iafenvoy.cofire.block.LotusFurnace;
import com.iafenvoy.cofire.crafting.InkState;
import com.iafenvoy.cofire.forge.Forge;
import com.iafenvoy.cofire.item.WindBag;
import com.iafenvoy.cofire.registry.CofireDataComponents;
import com.iafenvoy.mxt.data.talisman.TalismanType;
import com.iafenvoy.mxt.data.talisman.TalismanUse;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.*;

public record FieldRite(String rite) implements TalismanType {
    public static final MapCodec<FieldRite> CODEC = Codec.STRING.fieldOf("rite").xmap(FieldRite::new, FieldRite::rite);

    @Override
    public MapCodec<FieldRite> codec() {
        return CODEC;
    }

    /**
     * Providers validate without side effects and supply a deferred server action.
     */
    public static final class Resolve extends Event {
        public final ServerPlayer player;
        public final String rite;
        private Runnable action;

        private Resolve(ServerPlayer player, String rite) {
            this.player = player;
            this.rite = rite;
        }

        public void accept(Runnable action) {
            if (this.action == null) this.action = Objects.requireNonNull(action);
        }
    }

    @Override
    public Plan plan(TalismanUse use) {
        if (!(use.user() instanceof ServerPlayer p) || !p.isAlive() || p.isSpectator()) return Plan.impossible();
        if (this.resolve(p) != null) return Plan.of(List.of(p));
        p.sendSystemMessage(Component.translatable("cofire.rite.unavailable"), false);
        return Plan.impossible();
    }

    @Override
    public void apply(TalismanUse use, Plan plan) {
        if (use.user() instanceof ServerPlayer p && plan.runnable() && plan.targets().contains(p)) {
            Runnable action = this.resolve(p);
            if (action != null) action.run();
        }
    }

    private Runnable resolve(ServerPlayer p) {
        ServerLevel level = p.level();
        return switch (this.rite) {
            case "sg_pulse", "formula_8_combat" -> RiteConsent.prepare(p, this.rite.equals("formula_8_combat"));
            case "wind" -> level.isEmptyBlock(p.blockPosition().above()) ? this.start(p, p.blockPosition(), 100) : null;
            case "heat_seal", "sg_hold" -> {
                BlockHitResult hit = FieldSigns.aimBlock(p, 6);
                if (hit == null) yield null;
                BlockPos pos = hit.getBlockPos();
                BlockState state = level.getBlockState(pos);
                if (!(state.getBlock() instanceof LotusFurnace furnace)) yield null;
                if (this.rite.equals("sg_hold"))
                    yield furnace.holdFire(p, pos, state, false) ? () -> furnace.holdFire(p, pos, state, true) : null;
                yield furnace.art(p, pos, state, 3, false) ? () -> furnace.art(p, pos, state, 3, true) : null;
            }
            case "sg_fume" -> this.start(p, p.blockPosition(), 160);
            case "sg_rinse", "sg_scent", "sg_cork", "sg_clean", "sg_lock", "sg_rub", "sync_slip" ->
                    FieldWork.resolve(p, this.rite);
            case "sg_sort" -> {
                List<Integer> cracks = new ArrayList<>();
                for (int i = 0; i < 36 && cracks.size() < 4; i++) {
                    ItemStack stack = p.getInventory().getItem(i);
                    Forge billet = stack.get(CofireDataComponents.STATE.get());
                    if (billet != null && billet.cracks() > 0) cracks.add(i + 1);
                }
                yield cracks.isEmpty() ? null : () -> p.sendSystemMessage(Component.translatable("cofire.rite.crack", cracks.toString()), false);
            }
            case "sg_dry" -> {
                List<ItemStack> papers = new ArrayList<>();
                for (int i = 0; i < 36 && papers.size() < 4; i++) {
                    ItemStack stack = p.getInventory().getItem(i);
                    InkState ink = stack.get(CofireDataComponents.INK_STATE.get());
                    if (ink != null && ink.dries() > level.getGameTime()) papers.add(stack);
                }
                yield papers.isEmpty() ? null : () -> papers.forEach(stack -> {
                    DataComponentType<InkState> key = CofireDataComponents.INK_STATE.get();
                    InkState ink = stack.get(key);
                    stack.set(key, new InkState(ink.spent(), ink.blots(), ink.scrapes(), ink.penalty(), 0, ink.moisture(), ink.firstDry()));
                });
            }
            case "last_call" -> {
                BlockPos lamp = FieldSigns.lastLight(p);
                yield lamp != null && p.distanceToSqr(lamp.getCenter()) <= 256 ? this.start(p, lamp, 300) : null;
            }
            case "sg_star" -> p.getOffhandItem().is(Items.FILLED_MAP) ? this.start(p, p.blockPosition(), 600) : null;
            case "sg_shade" -> {
                ItemStack lamp = p.getOffhandItem();
                int slot = p.getInventory().getFreeSlot();
                if (slot < 0 || !(lamp.is(Items.LANTERN) || lamp.is(Items.SOUL_LANTERN) || lamp.is(Items.TORCH) || lamp.is(Items.SOUL_TORCH)))
                    yield null;
                yield () -> {
                    p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                    p.getInventory().setItem(slot, lamp);
                };
            }
            case "formula_9_survey" -> () -> {
                long count = level.players().stream().filter(q -> q.isAlive() && !q.isSpectator() && q.distanceToSqr(p) <= 100
                        && level.canSeeSky(q.blockPosition().above()) && (q == p || p.hasLineOfSight(q))
                        && (q.getMainHandItem().getItem() instanceof BannerItem || q.getOffhandItem().getItem() instanceof BannerItem)).count();
                p.sendSystemMessage(Component.translatable("cofire.rite.flags", count), false);
            };
            case "wake_mark" -> {
                Vec3 from = p.getEyePosition();
                BlockHitResult hit = level.clip(new ClipContext(from, from.add(p.getLookAngle().scale(6)), ClipContext.Block.COLLIDER, ClipContext.Fluid.SOURCE_ONLY, p));
                BlockPos at = hit.getBlockPos();
                yield hit.getType() == HitResult.Type.BLOCK && hit.getDirection() == Direction.UP
                        && water(p, at) ? this.start(p, at, 200) : null;
            }
            case "formula_7_survey" -> {
                BlockHitResult hit = FieldSigns.aimBlock(p, 6);
                yield p.onGround() && hit != null && level.getBlockState(hit.getBlockPos()).is(BlockTags.FENCES)
                        ? this.start(p, hit.getBlockPos(), 400) : null;
            }
            case "formula_6_combat" ->
                    this.start(p, p.blockPosition().relative(p.getDirection().getClockWise(), 3), 120);
            case "safe_exit" -> this.start(p, p.blockPosition(), 300);
            case "false_ember" -> {
                BlockHitResult hit = FieldSigns.aimBlock(p, 6);
                yield hit == null ? null : this.start(p, hit.getBlockPos().relative(hit.getDirection()), 160);
            }
            case "watch_thread" -> this.start(p, p.blockPosition(), 1200);
            default -> NeoForge.EVENT_BUS.post(new Resolve(p, this.rite)).action;
        };
    }

    private static boolean water(ServerPlayer p, BlockPos pos) {
        FluidState fluid = p.level().getFluidState(pos);
        return fluid.is(FluidTags.WATER) && fluid.isSource() && p.level().isEmptyBlock(pos.above());
    }

    private record Key(UUID owner, String rite) {
    }

    private record Mark(ServerPlayer player, ServerLevel world, BlockPos at, BlockPos origin, Direction facing,
                        long until) {
    }

    private static final Map<Key, Mark> ACTIVE = new HashMap<>();

    private Runnable start(ServerPlayer p, BlockPos at, int ticks) {
        return () -> ACTIVE.put(new Key(p.getUUID(), this.rite), new Mark(p, p.level(), at, p.blockPosition(), p.getDirection(), p.level().getGameTime() + ticks));
    }

    public static void stop(ServerStoppedEvent event) {
        ACTIVE.clear();
    }

    public static void fumes(MobEffectEvent.Applicable event) {
        MobEffectInstance effect = event.getEffectInstance();
        if (!effect.getEffect().equals(MobEffects.POISON) || effect.getAmplifier() != 0
                || effect.isInfiniteDuration()) return;
        LivingEntity target = event.getEntity();
        if (target.level().getEntitiesOfClass(AreaEffectCloud.class, target.getBoundingBox()).isEmpty()) return;
        for (Map.Entry<Key, Mark> e : ACTIVE.entrySet()) {
            Mark m = e.getValue();
            if (!e.getKey().rite.equals("sg_fume") || m.world != target.level() || m.until <= m.world.getGameTime())
                continue;
            for (int i = 1; i <= 3; i++) {
                BlockPos pos = m.at.relative(m.facing, i);
                if (!m.world.hasChunkAt(pos) || !m.world.isEmptyBlock(pos)) break;
                if (target.blockPosition().equals(pos)) {
                    event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
                    return;
                }
            }
        }
    }

    public static void knock(LivingKnockBackEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        Mark mark = ACTIVE.remove(new Key(p.getUUID(), "watch_thread"));
        if (mark == null || mark.player != p || mark.until <= p.level().getGameTime()) return;
        for (ServerPlayer q : p.level().players())
            if (q != p && q.distanceToSqr(p) <= 64 && q.hasLineOfSight(p) && q.isAlliedTo(p))
                q.sendSystemMessage(Component.translatable("cofire.rite.push", p.getDisplayName()), true);
    }

    public static void tick(ServerTickEvent.Post event) {
        ACTIVE.entrySet().removeIf(entry -> {
            Mark m = entry.getValue();
            ServerPlayer p = m.player;
            ServerLevel level = p.level();
            long left = m.until - level.getGameTime();
            BlockPos at = m.at;
            if (level != m.world || left <= 0 || event.getServer().getPlayerList().getPlayer(entry.getKey().owner) != p || !p.isAlive()
                    || !level.hasChunkAt(at) || (!entry.getKey().rite.equals("sg_star") && p.distanceToSqr(at.getCenter()) > 256))
                return true;
            switch (entry.getKey().rite) {
                case "sg_fume" -> {
                    if (left % 5 == 0) for (int i = 1; i <= 3; i++) {
                        BlockPos pos = at.relative(m.facing, i);
                        if (!level.hasChunkAt(pos) || !level.isEmptyBlock(pos)) break;
                        level.sendParticles(ParticleTypes.CLOUD, pos.getX() + .5, pos.getY() + .8, pos.getZ() + .5, 2, .2, .2, .2, 0);
                    }
                }
                case "last_call" -> {
                    if (left % 8 == 0)
                        level.sendParticles(p, ParticleTypes.END_ROD, false, false, at.getX() + .5, at.getY() + 1, at.getZ() + .5, 3, .1, .3, .1, 0);
                }
                case "sg_star" -> {
                    if (!p.getOffhandItem().is(Items.FILLED_MAP)) return true;
                    if (left % 5 == 0) for (int i = 1; i <= 5; i++)
                        level.sendParticles(p, ParticleTypes.END_ROD, false, false, p.getX(), p.getY() + 1, p.getZ() - i * .5, 1, 0, 0, 0, 0);
                }
                case "wind" -> {
                    if (left % 10 == 0) {
                        Direction side = WindBag.inlet(level, at.above());
                        p.sendSystemMessage(Component.translatable("cofire.wind." + (side == null ? "calm" : side.getName())), true);
                    }
                }
                case "wake_mark" -> {
                    if (!water(p, at) || !level.getEntitiesOfClass(AbstractBoat.class, new AABB(at).inflate(.15)).isEmpty())
                        return true;
                    if (left % 5 == 0)
                        level.sendParticles(ParticleTypes.SPLASH, at.getX() + .5, at.getY() + 1, at.getZ() + .5, 4, .22, 0, .12, 0);
                }
                case "formula_7_survey" -> {
                    if (!level.getBlockState(at).is(BlockTags.FENCES)) return true;
                    BlockPos delta = at.subtract(m.origin);
                    if (left % 10 == 0)
                        p.sendSystemMessage(Component.translatable("cofire.rite.offset", delta.getX(), delta.getY(), delta.getZ()), true);
                }
                case "formula_6_combat" -> {
                    if (left % 10 == 0) level.playSound(null, at, SoundEvents.GRASS_STEP, SoundSource.PLAYERS, 1, 1);
                }
                case "false_ember" -> {
                    if (!level.isEmptyBlock(at)) return true;
                    if (left % 4 == 0)
                        level.sendParticles(ParticleTypes.FLAME, at.getX() + .5, at.getY() + .2, at.getZ() + .5, 3, .12, .05, .12, .01);
                }
                case "safe_exit" -> {
                    if (left % 6 == 0) for (int i = 1; i <= 6; i++) {
                        BlockPos pos = at.relative(m.facing, i);
                        if (!level.hasChunkAt(pos) || !level.isEmptyBlock(pos)) break;
                        level.sendParticles(ParticleTypes.END_ROD, pos.getX() + .5, pos.getY() + .1, pos.getZ() + .5, 1, 0, 0, 0, 0);
                    }
                }
            }
            return false;
        });
    }
}
