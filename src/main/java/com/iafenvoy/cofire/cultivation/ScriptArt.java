package com.iafenvoy.cofire.cultivation;

import com.iafenvoy.cofire.crafting.*;
import com.iafenvoy.cofire.registry.CofireDataComponents;
import com.iafenvoy.cofire.talisman.FieldSigns;
import com.iafenvoy.cofire.world.WorldAccess;
import com.iafenvoy.mxt.data.talisman.Talisman;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import com.iafenvoy.mxt.runtime.spirit.SpiritSource;
import com.iafenvoy.mxt.runtime.talisman.TalismanService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

public final class ScriptArt {
    private record Mark(Identifier dimension, BlockPos pos, BlockState state, Direction face,
                        long end, Vec3 offset, UUID target, ItemStack scroll, double range) {
    }

    private static final Map<ServerPlayer, Mark> traces = new WeakHashMap<>(), seals = new WeakHashMap<>();

    private static boolean allowed(ServerPlayer p, BlockPos at) {
        return WorldAccess.allows(p.level(), p, at, FormationProtection.Action.INTERACT);
    }

    static boolean apply(ServerPlayer p, BlockHitResult hit, int move, boolean execute) {
        ServerLevel level = p.level();
        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        Direction face = hit.getDirection();
        ItemStack held = p.getMainHandItem();
        long now = level.getGameTime();
        if (!allowed(p, pos)) return false;
        if (move == 8) {
            Holder<Talisman> written = TalismanService.inscribed(held);
            if (seals.containsKey(p) || !state.isFaceSturdy(level, pos, face) || written == null
                    || !(written.value().type() instanceof FieldSigns.Ember ember)
                    || !TalismanService.ready(held) || !TalismanService.canFireFrom(p, held)) return false;
            LivingEntity mob = FieldSigns.aimedEnemy(p, ember.range());
            if (!(mob instanceof Enemy) || FormationProtection.prevented(level,
                    FormationProtection.Action.ATTACK_ENTITY, mob.blockPosition(), p.getUUID())) return false;
            if (execute) seals.put(p, new Mark(level.dimension().identifier(), pos, state, face, now + 100, Vec3.ZERO,
                    mob.getUUID(), held.split(1), ember.range()));
            return true;
        }
        pos = ScriptDesk.center(level, pos);
        if (pos == null || face != Direction.UP || !ScriptDesk.formed(level, pos) || !level.mayInteract(p, pos))
            return false;
        state = level.getBlockState(pos);
        ScriptDesk.Desk desk = level.getBlockEntity(pos) instanceof ScriptDesk.Desk d ? d : null;
        if (desk != null && !desk.ownedBy(p)) return false;
        ItemStack paper = desk == null ? held : desk.sheet();
        String path = paper.getOrDefault(CofireDataComponents.INK.get(), "");
        InkState ink = paper.get(CofireDataComponents.INK_STATE.get());
        if (ink == null || paper.getCount() != 1 || PaperStock.lookup(level.registryAccess(), paper).isEmpty()
                || Workshop.settled(level, paper) || path.isEmpty() || !ScriptPattern.valid(path)) return false;
        if (move == 6) {
            int i = path.length() - 1;
            int grid = ScriptGrid.size(path);
            while (i >= 0 && (grid == 3 && !Character.isDigit(path.charAt(i)) || path.charAt(i) == '/')) i--;
            if (i < 0) return false;
            int cell = path.charAt(i) - ScriptGrid.base(grid);
            double width = ScriptDesk.limit(state) > 3 ? 3 : 1;
            Vec3 offset = new Vec3(((cell % grid + .5) / grid - .5) * width, .53, ((cell / grid + .5) / grid - .5) * width);
            if (execute) traces.put(p, new Mark(level.dimension().identifier(), pos, state, face, now + 40,
                    offset, null, ItemStack.EMPTY, 0));
            return true;
        }
        ItemStack sac = p.getOffhandItem();
        if (!sac.is(Items.INK_SAC) || ink.dries() <= now ||
                paper.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains("cofire:wrist")) return false;
        if (execute) {
            sac.shrink(1);
            CustomData.update(DataComponents.CUSTOM_DATA, paper, t -> t.putBoolean("cofire:wrist", true));
            paper.set(CofireDataComponents.INK_STATE.get(), new InkState(ink.spent(), ink.blots(), ink.scrapes(),
                    ink.penalty(), ink.dries() + 40, ink.moisture(), ink.firstDry() > now ? ink.firstDry() + 40 : ink.firstDry()));
            if (desk != null) desk.setChanged();
        }
        return true;
    }

    public static void tick(PlayerTickEvent.Post e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            update(p, traces);
            update(p, seals);
        }
    }

    private static void update(ServerPlayer p, Map<ServerPlayer, Mark> map) {
        Mark mark = map.get(p);
        if (mark == null) return;
        ServerLevel level = p.level();
        BlockPos at = mark.pos;
        long now = level.getGameTime();
        if (!p.isAlive() || p.isSpectator() || !p.mayBuild() || !level.dimension().identifier().equals(mark.dimension)
                || !level.hasChunkAt(at) || level.getBlockState(at) != mark.state || now > mark.end) {
            map.remove(p);
            return;
        }
        boolean planted = mark.target != null;
        if (now == mark.end) {
            map.remove(p);
            if (!planted || !allowed(p, at) || !mark.state.isFaceSturdy(level, at, mark.face)
                    || !p.position().closerThan(at.getCenter(), 10)) return;
            LivingEntity mob = FieldSigns.aimedEnemy(p, mark.range);
            if (mob != null && mob.getUUID().equals(mark.target) && !FormationProtection.prevented(level, FormationProtection.Action.ATTACK_ENTITY, mob.blockPosition(), p.getUUID()))
                TalismanService.invokeOnUse(SpiritSource.of(p), mark.scroll);
        } else if (now % 4 == 0) {
            Vec3 point = planted ? at.getCenter().relative(mark.face, .52) :
                    at.getCenter().add(mark.offset);
            level.sendParticles(p, planted ? ParticleTypes.FLAME : ParticleTypes.END_ROD, false, false,
                    point.x, point.y, point.z, 1, 0, 0, 0, 0);
        }
    }
}
