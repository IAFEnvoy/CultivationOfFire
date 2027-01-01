package com.iafenvoy.cofire.cultivation;

import com.iafenvoy.cofire.registry.tag.CofireRealmStageTags;
import com.iafenvoy.mxt.attachment.CultivationAttachment;
import com.iafenvoy.mxt.data.aura.Aura;
import com.iafenvoy.mxt.data.cultivation.RealmStage;
import com.iafenvoy.mxt.event.TerminalCultivationEvent;
import net.minecraft.core.Holder;

public final class FinalPractice {
    public static final int LIMIT = 3000;

    private FinalPractice() {
    }

    public static boolean applies(CultivationAttachment spirit, Holder<Aura> aura) {
        if (aura == null) return false;
        Holder<RealmStage> current = spirit.realmStage(aura);
        return current != null && current.is(CofireRealmStageTags.FINAL_PRACTICE) && current.value().nextRealm().isEmpty()
                && current.value().minorStages() > 0;
    }

    public static void limit(TerminalCultivationEvent event) {
        if (applies(event.cultivation, event.aura)) event.offer(LIMIT);
    }
}
