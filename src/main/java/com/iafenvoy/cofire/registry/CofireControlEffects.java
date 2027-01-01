package com.iafenvoy.cofire.registry;

import com.iafenvoy.cofire.CultivationOfFire;
import com.iafenvoy.cofire.alchemy.AlchemyMedicines;
import com.iafenvoy.cofire.talisman.AshWall;
import com.iafenvoy.cofire.talisman.FeatherFall;
import com.iafenvoy.cofire.talisman.LandSigns;
import com.iafenvoy.cofire.talisman.TideSurvey;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class CofireControlEffects {
    private CofireControlEffects() {
    }

    public static final DeferredRegister<MobEffect> REGISTRY = DeferredRegister.create(Registries.MOB_EFFECT, CultivationOfFire.MOD_ID);
    public static final DeferredHolder<MobEffect, AlchemyMedicines.RationEffect> DIGESTING_RATION = REGISTRY.register("digesting_ration", AlchemyMedicines.RationEffect::new);
    public static final DeferredHolder<MobEffect, AlchemyMedicines.FrostWard> FROST_WARD = REGISTRY.register("frost_ward", AlchemyMedicines.FrostWard::new);
    public static final DeferredHolder<MobEffect, AshWall> ASH_WALL = REGISTRY.register("ash_wall", AshWall::new);
    public static final DeferredHolder<MobEffect, FeatherFall> FEATHER = REGISTRY.register("feather", FeatherFall::new);
    public static final DeferredHolder<MobEffect, LandSigns> VENT = REGISTRY.register("vent",
            () -> new LandSigns(0xb5dfc4, 6, ParticleTypes.CLOUD, LandSigns::vent));
    public static final DeferredHolder<MobEffect, LandSigns> SEEP = REGISTRY.register("seep",
            () -> new LandSigns(0x498fbc, 8, ParticleTypes.DRIPPING_WATER, LandSigns::seep));
    public static final DeferredHolder<MobEffect, LandSigns> MUD_EDGE = REGISTRY.register("mud_edge",
            () -> new LandSigns(0xa97442, 8, ParticleTypes.WAX_ON, LandSigns::mudEdge));
    public static final DeferredHolder<MobEffect, TideSurvey> TIDE_SURVEY = REGISTRY.register("tide_survey", TideSurvey::new);
    public static final DeferredHolder<MobEffect, MobEffect> QUIET_STEP = REGISTRY.register("quiet_step",
            () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0x549f90) {
            });

    public static boolean mufflesSteps(LivingEntity entity) {
        return entity.hasEffect(QUIET_STEP) || entity.hasEffect(SILENCE);
    }

    public static final DeferredHolder<MobEffect, MobEffect> SILENCE = REGISTRY.register("silence",
            () -> new MobEffect(MobEffectCategory.HARMFUL, 0x74688b) {
            });
    public static final DeferredHolder<MobEffect, MobEffect> PIN = REGISTRY.register("pin",
            () -> new MobEffect(MobEffectCategory.HARMFUL, 0x77a8ac) {
            }
                    .addAttributeModifier(Attributes.MOVEMENT_SPEED, Identifier.parse("cofire:pin"), -1,
                            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
}
