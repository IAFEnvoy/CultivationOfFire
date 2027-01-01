package com.iafenvoy.cofire.talisman;

import com.iafenvoy.cofire.formation.FormationRest;
import com.iafenvoy.mxt.data.formation.Formation;
import com.iafenvoy.mxt.data.talisman.TalismanType;
import com.iafenvoy.mxt.data.talisman.TalismanUse;
import com.iafenvoy.mxt.registry.MxtAttachments;
import com.iafenvoy.mxt.registry.MxtResourceKeys;
import com.iafenvoy.mxt.runtime.formation.FormationInstance;
import com.iafenvoy.mxt.runtime.formation.FormationStructureValidator;
import com.iafenvoy.mxt.runtime.formation.FormationWorldAttachment;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public enum FormationProbe implements TalismanType {
    INSTANCE;
    public static final MapCodec<FormationProbe> CODEC = MapCodec.unit(INSTANCE);

    @Override
    public MapCodec<FormationProbe> codec() {
        return CODEC;
    }

    // Only inspect candidate centers derived from the visible foot. Never scan the world's active arrays.
    public static Optional<Boolean> powered(ServerPlayer player) {
        BlockHitResult hit = FieldSigns.aimBlock(player, 6);
        if (hit == null) return Optional.empty();
        ServerLevel world = player.level();
        BlockPos foot = hit.getBlockPos();
        BlockState state = world.getBlockState(foot);
        FormationWorldAttachment active = world.getData(MxtAttachments.FORMATION_WORLD);
        boolean matched = false;
        for (Map.Entry<ResourceKey<Formation>, Formation> entry : world.registryAccess().lookupOrThrow(MxtResourceKeys.FORMATION).entrySet()) {
            Identifier id = entry.getKey().identifier();
            if (!id.getNamespace().equals("cofire")) continue;
            Formation definition = entry.getValue();
            for (Formation.RequiredBlock part : definition.structure()) {
                if (part.offset().equals(BlockPos.ZERO) || !state.equals(part.state())) continue;
                BlockPos center = foot.subtract(part.offset());
                if (definition.structure().stream().anyMatch(b -> !world.isLoaded(center.offset(b.offset())))) continue;
                if (!FormationStructureValidator.STRUCTURE.matches(world, center, definition)) continue;
                matched = true;
                FormationInstance instance = active.get(center).orElse(null);
                if (instance != null && !FormationRest.sleeping(world, center) && id.equals(instance.formation()) && (definition.lifetimeTicks() <= 0
                        || world.getGameTime() - instance.activatedAt() < definition.lifetimeTicks()))
                    return Optional.of(true);
            }
        }
        return matched ? Optional.of(false) : Optional.empty();
    }

    private static void tell(ServerPlayer player, String result) {
        player.sendSystemMessage(Component.translatable("talisman.cofire.probe." + result), false);
    }

    @Override
    public Plan plan(TalismanUse use) {
        if (!(use.user() instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator())
            return Plan.impossible();
        if (powered(player).isPresent()) return Plan.of(List.of(player));
        tell(player, "miss");
        return Plan.impossible();
    }

    @Override
    public void apply(TalismanUse use, Plan plan) {
        if (plan.runnable() && use.user() instanceof ServerPlayer player && plan.targets().contains(player))
            powered(player).ifPresent(on -> tell(player, on ? "on" : "off"));
    }
}
