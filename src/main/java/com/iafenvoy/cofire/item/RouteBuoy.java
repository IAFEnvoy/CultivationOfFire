package com.iafenvoy.cofire.item;

import com.iafenvoy.cofire.cultivation.RealmAccess;
import com.iafenvoy.cofire.registry.CofireResourceKeys;
import com.iafenvoy.cofire.registry.tag.CofireRealmStageTags;
import com.iafenvoy.cofire.voyage.VoyageRule;
import com.iafenvoy.saturn.data.cost.CostPayment;
import com.iafenvoy.saturn.data.cost.context.CostContext;
import com.iafenvoy.saturn.runtime.resulting.Result;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.NonNull;

import java.util.Map;
import java.util.WeakHashMap;

public final class RouteBuoy extends Item {
    private static final Map<ServerPlayer, Mark> MARKS = new WeakHashMap<>();

    private record Mark(ServerLevel world, ItemStack held, PlayerTeam team, Vec3 origin, Vec3 forward, long start,
                        VoyageRule rule) {
        boolean valid(ServerPlayer p) {
            long age = this.world.getGameTime() - this.start;
            return p.level() == this.world && p.isAlive() && !p.isRemoved() && !p.isSpectator()
                    && p.getTeam() == this.team && p.getMainHandItem() == this.held && !this.held.isEmpty()
                    && age >= 0 && age < this.rule.lifetime() && this.world.isLoaded(BlockPos.containing(this.origin));
        }

        boolean visible(ServerPlayer viewer) {
            return viewer.level() == this.world && !viewer.isSpectator() && viewer.getTeam() == this.team
                    && viewer.position().distanceToSqr(this.origin) <= this.rule.radius() * this.rule.radius();
        }

        void draw(ServerPlayer viewer) {
            Vec3 side = new Vec3(-this.forward.z, 0, this.forward.x);
            for (int i = 0; i <= 6; i++) this.point(viewer, this.origin.add(this.forward.scale(i / 6.0)), 0x52dfd3);
            for (int i = 1; i <= 3; i++) {
                Vec3 tip = this.origin.add(this.forward.scale(1 - i * .125));
                Vec3 offset = side.scale(i / 9.0);
                this.point(viewer, tip.add(offset), 0xffd16a);
                this.point(viewer, tip.subtract(offset), 0xffd16a);
            }
        }

        void point(ServerPlayer viewer, Vec3 pos, int color) {
            this.world.sendParticles(viewer, new DustParticleOptions(color, .6f), viewer.position().distanceToSqr(pos) > 30 * 30, false, pos.x, pos.y, pos.z, 1, 0, 0, 0, 0);
        }
    }

    public RouteBuoy(Properties properties) {
        super(properties.durability(12));
    }

    public static void onServerStopped(ServerStoppedEvent e) {
        MARKS.clear();
    }

    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent e) {
        MARKS.remove(e.getEntity());
    }

    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        MARKS.remove(e.getEntity());
    }

    public static void onPlayerTickPost(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer owner)) return;
        Mark active = MARKS.get(owner);
        if (active == null) return;
        if (!active.valid(owner)) {
            MARKS.remove(owner);
            return;
        }
        if ((owner.level().getGameTime() - active.start()) % 5 == 0)
            for (ServerPlayer viewer : owner.level().players()) if (active.visible(viewer)) active.draw(viewer);
    }

    public static boolean visibleTo(ServerPlayer owner, ServerPlayer viewer) {
        Mark active = MARKS.get(owner);
        return active != null && active.valid(owner) && active.visible(viewer);
    }

    @Override
    public @NonNull InteractionResult onItemUseFirst(@NonNull ItemStack stack, UseOnContext ctx) {
        Player player = ctx.getPlayer();
        if (player == null || !player.isShiftKeyDown() || ctx.getHand() != InteractionHand.MAIN_HAND)
            return InteractionResult.PASS;
        if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        ServerLevel world = p.level();
        BlockPos pos = ctx.getClickedPos();
        if (!p.isAlive() || p.isSpectator() || p.getMainHandItem() != stack || !world.isLoaded(pos)
                || !p.isWithinBlockInteractionRange(pos, 0) || !world.mayInteract(p, pos)
                || p.getCooldowns().isOnCooldown(stack)) return InteractionResult.FAIL;
        if (!stack.isDamageableItem() || stack.getDamageValue() >= stack.getMaxDamage())
            return hint(p, Component.translatable("cofire.buoy.worn"));
        PlayerTeam team = p.getTeam();
        if (team == null) return hint(p, Component.translatable("cofire.buoy.team"));
        if (!RealmAccess.matches(p, CofireRealmStageTags.ROUTE_MARKER))
            return hint(p, Component.translatable("cofire.buoy.realm"));
        Mark old = MARKS.get(p);
        if (old != null && old.valid(p)) return hint(p, Component.translatable("cofire.buoy.active"));
        VoyageRule rule = world.registryAccess().lookupOrThrow(CofireResourceKeys.ROUTE_MARKER).getValue(stack.getItem().builtInRegistryHolder().key().identifier());
        if (rule == null) return hint(p, Component.translatable("cofire.buoy.missing"));
        Vec3 at = ctx.getClickLocation().add(Vec3.atLowerCornerOf(ctx.getClickedFace().getUnitVec3i()).scale(.12));
        if (!world.isLoaded(BlockPos.containing(at)) || !p.position().closerThan(at, 8)) return InteractionResult.FAIL;
        if (!rule.costs().isEmpty() && CostPayment.pay(rule.costs(), CostContext.of(p, "cofire:route_marker")) instanceof Result.FailureResult<?>)
            return hint(p, Component.translatable("cofire.buoy.cost"));
        stack.setDamageValue(stack.getDamageValue() + 1);
        p.getCooldowns().addCooldown(stack, rule.cooldown());
        Mark mark = new Mark(world, stack, team, at, Vec3.directionFromRotation(0, p.getYRot()), world.getGameTime(), rule);
        MARKS.put(p, mark);
        return hint(p, Component.translatable("cofire.buoy.visible", rule.lifetime()));
    }

    private static InteractionResult hint(ServerPlayer p, Component text) {
        p.sendSystemMessage(Component.translatable("cofire.buoy.title", text), true);
        return InteractionResult.SUCCESS;
    }
}