package com.iafenvoy.cofire.formation;

import com.iafenvoy.cofire.registry.CofireAttachments;
import com.iafenvoy.cofire.talisman.FieldSigns;
import com.iafenvoy.mxt.data.formation.Formation;
import com.iafenvoy.mxt.data.item.TalismanComponent;
import com.iafenvoy.mxt.data.talisman.TalismanType;
import com.iafenvoy.mxt.data.talisman.TalismanUse;
import com.iafenvoy.mxt.event.FormationEvent;
import com.iafenvoy.mxt.registry.MxtAttachments;
import com.iafenvoy.mxt.registry.MxtDataComponents;
import com.iafenvoy.mxt.registry.MxtResourceKeys;
import com.iafenvoy.mxt.runtime.formation.FormationInstance;
import com.iafenvoy.mxt.runtime.formation.FormationStructureValidator;
import com.iafenvoy.mxt.runtime.formation.FormationWorldAttachment;
import com.iafenvoy.mxt.runtime.formation.FormationWorldService;
import com.iafenvoy.mxt.runtime.item.QualityService;
import com.iafenvoy.mxt.runtime.world.AuraQueryCache;
import com.iafenvoy.saturn.registry.SaturnAttachments;
import com.iafenvoy.saturn.util.formula.FormulaContext;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.*;

public enum FormationRest implements TalismanType {
    INSTANCE;
    public static final MapCodec<FormationRest> CODEC = MapCodec.unit(INSTANCE);

    @Override
    public MapCodec<FormationRest> codec() {
        return CODEC;
    }

    public record Rest(BlockPos at, FormationInstance instance, UUID payer, long until) {
        public static final Codec<Rest> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("at").forGetter(Rest::at),
                FormationInstance.CODEC.fieldOf("instance").forGetter(Rest::instance),
                UUIDUtil.CODEC.fieldOf("payer").forGetter(Rest::payer),
                Codec.LONG.fieldOf("until").forGetter(Rest::until)
        ).apply(i, Rest::new));
    }

    private static List<Rest> rests(ServerLevel level) {
        AttachmentType<List<Rest>> key = CofireAttachments.FORMATION_RESTS.get();
        return level.hasData(key) ? level.getData(key) : List.of();
    }

    public static boolean sleeping(ServerLevel level, BlockPos at) {
        return rests(level).stream().anyMatch(rest -> rest.at.equals(at));
    }

    public static void reserve(FormationEvent.Activate event) {
        if (sleeping(event.getLevel(), event.getController())) event.setCanceled(true);
    }

    private static Rest target(ServerPlayer p, TalismanUse use) {
        ItemStack stack = p.getMainHandItem();
        TalismanComponent inscription = stack.get(MxtDataComponents.TALISMAN);
        if (inscription == null || inscription.talisman().filter(use.definition()::equals).isEmpty()) return null;
        BlockHitResult hit = FieldSigns.aimBlock(p, 6);
        if (hit == null) return null;
        ServerLevel level = p.level();
        BlockPos at = hit.getBlockPos();
        FormationInstance instance = level.getData(MxtAttachments.FORMATION_WORLD).get(at).orElse(null);
        if (instance == null || !instance.owners().contains(p) || sleeping(level, at)) return null;
        Identifier id = instance.formation();
        if (!id.getNamespace().equals("cofire") || !Set.of("ward", "garden", "firewatch", "blade").contains(id.getPath()))
            return null;
        Formation def = level.registryAccess().lookupOrThrow(MxtResourceKeys.FORMATION).getValue(id);
        if (def == null || !valid(level, at, instance, def)) return null;
        boolean low = QualityService.find(p.registryAccess(), stack).filter(q -> q.is(Identifier.parse("cofire:low"))).isPresent();
        return new Rest(at.immutable(), instance, p.getUUID(), level.getGameTime() + (low ? 100 : 200));
    }

    private static boolean valid(ServerLevel level, BlockPos at, FormationInstance instance,
                                 Formation def) {
        return (def.lifetimeTicks() <= 0 || level.getGameTime() - instance.activatedAt() < def.lifetimeTicks())
                && def.structure().stream().allMatch(b -> level.isLoaded(at.offset(b.offset())))
                && FormationStructureValidator.STRUCTURE.matches(level, at, def);
    }

    @Override
    public Plan plan(TalismanUse use) {
        if (!(use.user() instanceof ServerPlayer p) || p.isSpectator() || !p.isAlive()) return Plan.impossible();
        if (target(p, use) != null) return Plan.of(List.of(p));
        p.sendSystemMessage(Component.translatable("talisman.cofire.rest.miss"), true);
        return Plan.impossible();
    }

    @Override
    public void apply(TalismanUse use, Plan plan) {
        if (!(use.user() instanceof ServerPlayer p) || !plan.runnable() || !plan.targets().contains(p)) return;
        Rest rest = target(p, use);
        if (rest == null) return;
        ServerLevel level = p.level();
        // Blade has no passive protection or aura. Keep its normal lifetime and teardown hooks running.
        if (!rest.instance.formation().equals(BladeArray.ID)) {
            level.getData(MxtAttachments.FORMATION_WORLD).remove(rest.at);
            AuraQueryCache.invalidateFormationZones(level);
        }
        ArrayList<Rest> next = new ArrayList<>(rests(level));
        next.add(rest);
        level.setData(CofireAttachments.FORMATION_RESTS.get(), List.copyOf(next));
        p.sendSystemMessage(Component.translatable("talisman.cofire.rest.start", (rest.until - level.getGameTime()) / 20));
    }

    public static void tick(LevelTickEvent.Pre event) {
        if (event.getLevel() instanceof ServerLevel level) advance(level);
    }

    public static void advance(ServerLevel level) {
        List<Rest> list = rests(level);
        if (list.isEmpty()) return;
        FormationWorldAttachment world = level.getData(MxtAttachments.FORMATION_WORLD);
        AttachmentType<List<Rest>> key = CofireAttachments.FORMATION_RESTS.get();
        for (Rest rest : list) {
            boolean blade = rest.instance.formation().equals(BladeArray.ID);
            if (level.getGameTime() < rest.until && (!blade || world.get(rest.at).isPresent())) continue;
            List<Rest> remaining = rests(level).stream().filter(r -> r != rest).toList();
            if (remaining.isEmpty()) level.removeData(key);
            else level.setData(key, remaining);
            if (!blade) resume(level, rest);
        }
    }

    private static void resume(ServerLevel level, Rest rest) {
        Player p = level.getPlayerByUUID(rest.payer);
        FormationWorldAttachment world = level.getData(MxtAttachments.FORMATION_WORLD);
        Identifier id = rest.instance.formation();
        Formation def = level.registryAccess().lookupOrThrow(MxtResourceKeys.FORMATION).getValue(id);
        if (world.get(rest.at).isPresent()) return;
        // Let MXT reserve, recheck claims, run activation vetoes and collect the current fee.
        // Restore the original clock, owners and reserves only if the opening beat left this instance alive.
        boolean paid = false;
        if (p instanceof ServerPlayer player && player.isAlive() && !player.isSpectator()
                && def != null && valid(level, rest.at, rest.instance, def)) {
            Optional<FormationInstance> raised = FormationWorldService.activate(level, rest.at, id, def,
                    player.getData(SaturnAttachments.RESOURCE_HOLDER), FormulaContext.of(player), rest.payer).getData();
            if (raised.isPresent()) {
                if (world.get(rest.at).orElse(null) != raised.get()) return;
                world.remove(rest.at);
                paid = world.put(rest.at, rest.instance);
                AuraQueryCache.invalidateFormationZones(level);
            }
        }
        if (!paid && world.put(rest.at, rest.instance)) FormationWorldService.deactivate(level, rest.at);
        if (p != null)
            p.sendSystemMessage(Component.translatable(paid ? "talisman.cofire.rest.resume" : "talisman.cofire.rest.end"));
    }
}
