package com.iafenvoy.cofire.cultivation;

import com.iafenvoy.mxt.data.cultivation.RealmStage;
import com.iafenvoy.mxt.runtime.cultivation.CultivationService;
import com.iafenvoy.saturn.data.condition.EntityCondition;
import com.iafenvoy.saturn.data.context.condition.EntityConditionContext;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.LivingEntity;
import org.jspecify.annotations.NonNull;

/**
 * The target defines its own aura, threshold, requirements and costs in MXT.
 */
public record ReadyToAdvance(Holder<RealmStage> target) implements EntityCondition {
    public static final MapCodec<ReadyToAdvance> CODEC = RealmStage.CODEC.fieldOf("target")
            .xmap(ReadyToAdvance::new, ReadyToAdvance::target);

    @Override
    public boolean test(EntityConditionContext ctx) {
        if (!(ctx.entity() instanceof LivingEntity user)) return false;
        if (user.level().isClientSide()) return true;
        CultivationService.BreakthroughPreview preview = CultivationService.preview(user, this.target.value().aura(), ctx.formula());
        return preview.failure().isEmpty() && preview.nextRealm() != null && this.target.is(preview.nextRealm());
    }

    @Override
    public @NonNull MapCodec<ReadyToAdvance> codec() {
        return CODEC;
    }
}
