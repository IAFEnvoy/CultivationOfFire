package com.iafenvoy.cofire.cultivation;

import com.iafenvoy.cofire.registry.CofireResourceKeys;
import com.iafenvoy.mxt.attachment.TechniqueAttachment;
import com.iafenvoy.mxt.data.cultivation.Technique;
import com.iafenvoy.mxt.data.progression.Progression;
import com.iafenvoy.mxt.registry.MxtAttachments;
import com.iafenvoy.mxt.runtime.progression.ProgressionService;
import com.iafenvoy.saturn.attachment.ResourceHolderAttachment;
import com.iafenvoy.saturn.data.resource.Resource;
import com.iafenvoy.saturn.event.AbilityUseEvent;
import com.iafenvoy.saturn.registry.SaturnAttachments;
import com.iafenvoy.saturn.runtime.resource.ResourceService;
import com.iafenvoy.saturn.util.formula.FormulaContext;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

public final class ArtPractice {
    private static final Identifier HEARTH = CofireResourceKeys.HEARTH.identifier();

    public static void paid(AbilityUseEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getPaidCosts().getOrDefault(HEARTH, 0d) <= 0)
            return;
        TechniqueAttachment spirit = p.getData(MxtAttachments.TECHNIQUE);
        ResourceHolderAttachment resources = p.getData(SaturnAttachments.RESOURCE_HOLDER);
        for (Holder<Technique> art : spirit.learnedTechniques()) {
            if (!art.unwrapKey().orElseThrow().identifier().getNamespace().equals("cofire")) continue;
            Technique definition = art.value();
            Holder<Resource> mastery = definition.masteryResource().orElse(null);
            if (mastery == null) continue;
            Holder<Progression> current = spirit.techniqueLevels().current(art).orElse(null);
            if (current == null || current.value().next().isEmpty()) continue;
            if (ProgressionService.grantedAbilities(definition, current, p.registryAccess()).contains(event.getAbility())) {
                ResourceService.change(resources, mastery, 1, FormulaContext.of(p).withResource(mastery));
                return;
            }
        }
    }
}
