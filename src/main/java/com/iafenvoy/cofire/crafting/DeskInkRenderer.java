package com.iafenvoy.cofire.crafting;

import com.iafenvoy.cofire.registry.CofireDataComponents;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NonNull;

import java.util.List;

public final class DeskInkRenderer implements BlockEntityRenderer<ScriptDesk.Desk, DeskInkRenderer.State> {
    private static final Identifier PAPER = Identifier.parse("cofire:textures/block/desk_paper.png");

    public static final class State extends BlockEntityRenderState {
        private int color, grid;
        private boolean wide, sheet, pen;
        private String path = "";
        private List<InkPreview.Segment> lines = List.of();
    }

    @Override
    public @NonNull State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(ScriptDesk.@NonNull Desk desk, @NonNull State state, float partial, @NonNull Vec3 camera, CrumblingOverlay overlay) {
        BlockEntityRenderState.extractBase(desk, state, overlay);
        state.wide = ScriptDesk.limit(desk.getBlockState()) > 3 && ScriptDesk.formed(desk.getLevel(), desk.getBlockPos());
        state.grid = desk.grid();
        state.sheet = !desk.sheet().isEmpty();
        state.pen = desk.penLoaded();
        String path = desk.sheet().getOrDefault(CofireDataComponents.INK.get(), "");
        state.color = desk.sheet().getOrDefault(CofireDataComponents.SMOKE_INK.get(), false) ? 0xFF282237 : 0xFFB22A24;
        if (path.equals(state.path)) return;
        state.path = path;
        state.lines = path.length() <= 12 && ScriptPattern.valid(path) ? InkPreview.segments(path) : List.of();
    }

    @Override
    public void submit(State state, @NonNull PoseStack poses, @NonNull SubmitNodeCollector collector, @NonNull CameraRenderState camera) {
        List<InkPreview.Segment> lines = state.lines;
        if (lines.isEmpty() && !state.wide) return;
        int light = state.lightCoords, color = state.color;
        boolean wide = state.wide, sheet = state.sheet, pen = state.pen;
        int grid = state.grid;
        collector.submitCustomGeometry(poses, RenderTypes.entityCutout(PAPER, false), (pose, vertices) -> {
            if (wide) {
                if (sheet) rect(vertices, pose, -.96F, -.96F, 1.96F, 1.96F, 1.003F, light, 0xFFFFF6E4);
                int rule = sheet ? 0xFFA4876C : 0xFF997F60;
                for (int i = 0; i <= grid; i++) {
                    float c = Math.clamp(-1 + 3F * i / grid, -.945F, 1.945F);
                    rect(vertices, pose, c - .005F, -.95F, c + .005F, 1.95F, 1.006F, light, rule);
                    rect(vertices, pose, -.95F, c - .005F, 1.95F, c + .005F, 1.006F, light, rule);
                }
                if (pen) {
                    rect(vertices, pose, -.6F, 1.96F, .32F, 1.99F, 1.008F, light, 0xFF513324);
                    rect(vertices, pose, .32F, 1.96F, .43F, 1.99F, 1.008F, light, 0xFF251F23);
                }
            }
            float y = wide ? 1.01F : .952F;
            for (InkPreview.Segment line : lines) {
                float x = surface(line.x(), wide), z = surface(line.z(), wide);
                float u = surface(line.endX(), wide), v = surface(line.endZ(), wide);
                float radius = (line.broad() ? .028F : .016F) * (wide ? 1.7F : 1);
                float length = (float) Math.hypot(u - x, v - z);
                float dx = length == 0 ? radius : radius * (u - x) / length;
                float dz = length == 0 ? 0 : radius * (v - z) / length;
                vertex(vertices, pose, x - dx - dz, z - dz + dx, y, light, color);
                vertex(vertices, pose, u + dx - dz, v + dz + dx, y, light, color);
                vertex(vertices, pose, u + dx + dz, v + dz - dx, y, light, color);
                vertex(vertices, pose, x - dx + dz, z - dz - dx, y, light, color);
            }
        });
    }

    // The sheet occupies the middle twelve texels. Scale the grid with the outlets so the last stroke retains its length.
    static float paper(double p) {
        return (float) Math.clamp(.125 + .75 * p, .155, .845);
    }

    private static float surface(double p, boolean wide) {
        return wide ? (float) Math.clamp(3 * p - 1, -.91, 1.91) : paper(p);
    }

    private static void rect(VertexConsumer out, PoseStack.Pose pose, float x, float z, float u, float v, float y, int light, int color) {
        vertex(out, pose, x, z, y, light, color);
        vertex(out, pose, x, v, y, light, color);
        vertex(out, pose, u, v, y, light, color);
        vertex(out, pose, u, z, y, light, color);
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose, float x, float z, float y, int light, int color) {
        out.addVertex(pose, x, y, z).setColor(color).setUv((x + 1) / 3, (z + 1) / 3)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
    }
}
