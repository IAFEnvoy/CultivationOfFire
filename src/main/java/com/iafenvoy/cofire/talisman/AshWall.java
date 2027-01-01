package com.iafenvoy.cofire.talisman;

import com.iafenvoy.cofire.registry.CofireBlocks;
import com.iafenvoy.cofire.registry.CofireControlEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

public final class AshWall extends MobEffect {
    public AshWall() {
        super(MobEffectCategory.BENEFICIAL, 0x837982);
    }

    public static void strike(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LightningBolt bolt) || bolt.tickCount != 1 ||
                !(bolt.level() instanceof ServerLevel level)) return;
        BlockPos rod = bolt.blockPosition().below();
        BlockState state = level.getBlockState(rod);
        if (!(state.getBlock() instanceof LightningRodBlock) || !state.getValue(LightningRodBlock.POWERED)) return;
        BlockPos sand = rod.below();
        if (!level.getBlockState(sand).is(Blocks.SAND)) return;
        // Leave the rod supported. The fused glass is collected by mining it.
        level.setBlockAndUpdate(sand, CofireBlocks.BOLT_GLASS.get().defaultBlockState());
    }

    private static final DustParticleOptions RIM = new DustParticleOptions(0xFFAF60, .42F);
    private static final DustParticleOptions SMOLDER = new DustParticleOptions(0xAF8171, .32F);

    public static void guard(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof LivingEntity user) || !user.hasEffect(CofireControlEffects.ASH_WALL) || !user.isAlive())
            return;
        Vec3 forward = Vec3.directionFromRotation(0, user.getYRot());
        Vec3 right = new Vec3(-forward.z, 0, forward.x);
        Vec3 center = user.position().add(forward.scale(1.5)).add(0, 1, 0);
        if (!(user.level() instanceof ServerLevel level)) {
            // The synced effect drives the outline locally. No particle packets per wall segment.
            if (user.tickCount % 3 != 0) return;
            for (int n = -8; n <= 8; n++) {
                Vec3 point = center.add(right.scale(n * 1.5 / 8));
                user.level().addParticle(n % 4 == 0 ? RIM : SMOLDER, point.x, point.y + 1, point.z, 0, 0, 0);
                if (n % 2 == 0) user.level().addParticle(ParticleTypes.ASH, point.x, point.y + .35, point.z, 0, 0, 0);
                if (Math.abs(n) == 8) {
                    for (int h = -5; h < 5; h++)
                        user.level().addParticle(h % 2 == 0 ? RIM : SMOLDER, point.x, point.y + h * .2, point.z, 0, 0, 0);
                }
            }
            return;
        }
        for (SmallFireball ball : level.getEntitiesOfClass(SmallFireball.class, user.getBoundingBox().inflate(5))) {
            if (ball.getType() != EntityType.SMALL_FIREBALL || ball.getOwner() == user || !ball.isAlive()) continue;
            Vec3 from = ball.position().subtract(center);
            Vec3 velocity = ball.getDeltaMovement();
            double speed = -velocity.dot(forward);
            if (speed <= 0) continue;
            double t = from.dot(forward) / speed;
            if (t < 0 || t > 1) continue;
            Vec3 hit = from.add(velocity.scale(t));
            if (Math.abs(hit.dot(right)) > 1.5 || Math.abs(hit.y) > 1) continue;
            ball.discard();
            user.removeEffect(CofireControlEffects.ASH_WALL);
            Vec3 point = center.add(hit);
            level.sendParticles(ParticleTypes.SMOKE, point.x, point.y, point.z, 16, .3, .35, .3, .04);
            break;
        }
    }
}
