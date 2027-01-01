package com.iafenvoy.cofire.client;

import com.iafenvoy.cofire.talisman.RainLamp;
import com.iafenvoy.cofire.world.Flame;
import com.iafenvoy.cofire.world.FlameGift;
import com.iafenvoy.cofire.world.FloatingFlame;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import org.jspecify.annotations.NonNull;

public final class FlameRenderer implements BlockEntityRenderer<RainLamp.Seed, FlameRenderer.State> {
    private static final Identifier SHEET = Identifier.parse("cofire:textures/entity/spirit_flame.png");

    public static final class State extends BlockEntityRenderState {
        private int tint;
        private float time, size;
    }

    @Override
    public @NonNull State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(RainLamp.@NonNull Seed lamp, @NonNull State state, float partial, @NonNull Vec3 camera, CrumblingOverlay overlay) {
        BlockEntityRenderState.extractBase(lamp, state, overlay);
        state.size = 0;
        Level level = lamp.getLevel();
        if (level == null || lamp.flameId() == null || !RainLamp.visible(lamp.getBlockState())) return;
        Flame flame = Flame.lookup(level.registryAccess(), lamp.flameId()).orElse(null);
        if (flame == null) return;
        state.tint = flame.color();
        state.size = RainLamp.lit(lamp.getBlockState()) ? .68f : .38f;
        state.time = ((level.getGameTime() + lamp.getBlockPos().hashCode()) & 1023) + partial;
    }

    @Override
    public void submit(State state, @NonNull PoseStack poses, @NonNull SubmitNodeCollector collector, @NonNull CameraRenderState camera) {
        if (state.size > 0) draw(poses, collector, .5f, .6875f, .5f, state.size, state.tint, state.time);
    }

    public static final class Floating extends EntityRenderer<FloatingFlame, Floating.View> {
        public Floating(EntityRendererProvider.Context context) {
            super(context);
        }

        public static final class View extends EntityRenderState {
            private int color;
        }

        @Override
        public @NonNull View createRenderState() {
            return new View();
        }

        @Override
        public void extractRenderState(@NonNull FloatingFlame entity, @NonNull View state, float partial) {
            super.extractRenderState(entity, state, partial);
            state.color = Flame.lookup(entity.level().registryAccess(), entity.flameId()).map(Flame::color).orElse(0xaaaaaa);
        }

        @Override
        public void submit(@NonNull View state, @NonNull PoseStack poses, @NonNull SubmitNodeCollector collector, @NonNull CameraRenderState camera) {
            super.submit(state, poses, collector, camera);
            if (!state.isInvisible) draw(poses, collector, 0, .095f * (float) Math.sin(state.ageInTicks * .10), 0,
                    .82f, state.color, state.ageInTicks);
        }
    }

    public static void aroundPlayer(RenderPlayerEvent.Post<?> event) {
        AvatarRenderState state = event.getRenderState();
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || state.isInvisible || state.isSpectator || state.distanceToCameraSq > 1024
                || !(level.getEntity(state.id) instanceof Player player) || !player.isAlive()) return;
        Flame flame = FlameGift.active(player).flatMap(key -> Flame.lookup(level.registryAccess(), key)).orElse(null);
        if (flame == null) return;
        float time = state.ageInTicks;
        double angle = time * .055 + state.id;
        float radius = state.boundingBoxWidth * .5f + .32f;
        draw(event.getPoseStack(), event.getSubmitNodeCollector(), radius * (float) Math.cos(angle),
                state.boundingBoxHeight * .62f + .1f * (float) Math.sin(angle * 2),
                radius * (float) Math.sin(angle), .38f, flame.color(), time);
    }

    private static void draw(PoseStack poses, SubmitNodeCollector collector, float x, float y, float z,
                             float size, int tint, float time) {
        int frame = (int) (time / 2) & 7;
        float v = (frame >> 1) * .25f;
        int core = ARGB.srgbLerp(.72f, tint | 0xff000000, 0xfffff7db);
        collector.submitCustomGeometry(poses, RenderTypes.eyes(SHEET), (pose, out) -> {
            for (int side = -1; side <= 1; side += 2) {
                for (int facing = -1; facing <= 1; facing += 2) {
                    float d = facing * size * .354f;
                    for (int layer = 0; layer < 2; layer++) {
                        float u = (frame & 1) * .5f + layer * .25f;
                        int color = layer == 0 ? tint | 0xff000000 : core;
                        vertex(out, pose, x - d, y, z - side * d, u, v + .25f, color);
                        vertex(out, pose, x + d, y, z + side * d, u + .25f, v + .25f, color);
                        vertex(out, pose, x + d, y + size, z + side * d, u + .25f, v, color);
                        vertex(out, pose, x - d, y + size, z - side * d, u, v, color);
                    }
                }
            }
        });
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose, float x, float y, float z,
                               float u, float v, int color) {
        out.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(0xf000f0).setNormal(pose, 0, 1, 0);
    }
}
