package com.iafenvoy.cofire.crafting;

import com.iafenvoy.cofire.item.PaperItem;
import com.iafenvoy.cofire.registry.CofireDataComponents;
import com.iafenvoy.cofire.registry.CofireItems;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Render only the local player's acknowledged strokes. No client input changes the outcome.
 */
public final class InkPreview {
    private static final DustParticleOptions PRIOR = new DustParticleOptions(0xB7A5FF, .30F);
    private static final DustParticleOptions WATER = new DustParticleOptions(0x35D9FF, .29F);
    private static final DustParticleOptions INK = new DustParticleOptions(0xB42017, .29F);
    private static final DustParticleOptions SMOKE = new DustParticleOptions(0x282237, .29F);
    private static final DustParticleOptions TIP = new DustParticleOptions(0xFFCD50, .42F);

    private static final DustParticleOptions FLOW = new DustParticleOptions(0x8CFFB9, .55F);
    private static final DustParticleOptions BLOCKED = new DustParticleOptions(0xFF531C, .55F);

    private static double edge(double coordinate) {
        return coordinate < .33 ? .035 : coordinate > .67 ? .965 : .5;
    }

    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.isPaused() || mc.player.tickCount % 3 != 0
                || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
        ItemStack held = mc.player.getMainHandItem();
        BlockPos pos = ScriptDesk.center(mc.level, hit.getBlockPos());
        if (pos == null) return;
        if (mc.level.getBlockEntity(pos) instanceof ScriptDesk.Desk desk) held = desk.sheet();
        if (!(held.getItem() instanceof PaperItem)) return;
        boolean water = held.is(CofireItems.BRUSH.get());
        if (water && mc.level.getGameTime() >= held.getOrDefault(CofireDataComponents.WATER_UNTIL.get(), 0L)) return;
        String path = held.getOrDefault(CofireDataComponents.INK.get(), "");
        if (path.length() > 12 || !ScriptPattern.valid(path)) return;
        FlowTrial proof = held.get(CofireDataComponents.TRIAL.get());
        boolean smoke = held.getOrDefault(CofireDataComponents.SMOKE_INK.get(), false);
        if (!smoke && proof != null && !proof.first().equals(path) && ScriptPattern.valid(proof.first())) {
            int same = 0;
            while (same < path.length() && same < proof.first().length() && path.charAt(same) == proof.first().charAt(same))
                same++;
            draw(mc, pos, proof.first(), INK, true, same);
        }
        draw(mc, pos, path, water ? WATER : smoke ? SMOKE : INK, false, 0);
    }

    private static void draw(Minecraft mc, BlockPos pos, String path, DustParticleOptions pigment, boolean prior, int start) {
        SplitFlow split = SplitFlow.read(path);
        SplitFlow.Trace trace = split == null ? null : split.trace();
        int bridge = path.indexOf('B');
        boolean loop = ScriptPattern.completeLoop(path);
        int frame = Math.floorMod(mc.player.tickCount / 3, 48);
        boolean desk = mc.level.getBlockState(pos).getBlock() instanceof ScriptDesk;
        for (Segment segment : segments(path)) {
            int i = segment.index();
            double x = segment.x(), z = segment.z(), endX = segment.endX(), endZ = segment.endZ();
            if (ScriptDesk.limit(mc.level.getBlockState(pos)) > 3) {
                x = x * 3 - 1;
                z = z * 3 - 1;
                endX = endX * 3 - 1;
                endZ = endZ * 3 - 1;
            } else if (desk) {
                x = DeskInkRenderer.paper(x);
                z = DeskInkRenderer.paper(z);
                endX = DeskInkRenderer.paper(endX);
                endZ = DeskInkRenderer.paper(endZ);
            }
            boolean broad = segment.broad();
            for (int j = i == 0 ? 4 : 1; j <= 4; j++) {
                if (i < start) continue;
                int sample = (i - 1) * 4 + j - 1;
                boolean pulse = loop && i > 0 && i <= 10 && (frame == sample || frame == sample + 6);
                if (ScriptPattern.drains(path)) {
                    int beat = i > 5 ? i - 4 : i;
                    pulse = beat > 0 && frame % 24 == (beat - 1) * 4 + j - 1;
                }
                SplitFlow.Trace.Light light = trace == null ? SplitFlow.Trace.Light.NONE : trace.light(i, j, mc.player.tickCount / 3);
                if (trace != null) pulse = light == SplitFlow.Trace.Light.MOVING;
                double rise = 0;
                if (bridge >= 0 && (i == bridge || i == bridge + 1)) {
                    rise = .16 * Math.sin(Math.PI * ((i - bridge) * 4 + j) / 8);
                    if (trace == null || trace.state() == SplitFlow.State.INCOMPLETE) pulse = true;
                }
                boolean returning = light == SplitFlow.Trace.Light.BLOCKED;
                DustParticleOptions color = prior ? PRIOR : returning ? BLOCKED : pulse ? FLOW : i == path.length() - 1 && j == 4 ? TIP : pigment;
                if (desk && color == pigment) continue;
                double px = pos.getX() + x + (endX - x) * j / 4, pz = pos.getZ() + z + (endZ - z) * j / 4;
                double py = pos.getY() + 1.035 + rise;
                if (broad) {
                    double length = Math.hypot(endX - x, endZ - z);
                    if (length > 0) {
                        double dx = .017 * (endZ - z) / length, dz = .017 * (x - endX) / length;
                        mc.level.addParticle(color, px + dx, py, pz + dz, 0, 0, 0);
                        px -= dx;
                        pz -= dz;
                    }
                }
                mc.level.addParticle(color, px, py, pz, 0, 0, 0);
            }
            if (!prior && loop && i == 9 && frame >= 36 && !path.endsWith("^"))
                mc.level.addParticle(BLOCKED, pos.getX() + endX, pos.getY() + 1.08, pos.getZ() + endZ, 0, 0, 0);
        }
    }

    record Segment(int index, double x, double z, double endX, double endZ, boolean broad) {
    }

    static List<Segment> segments(String path) {
        ArrayList<Segment> lines = new ArrayList<>();
        double x = 0, z = 0;
        for (int i = 0; i < path.length(); i++) {
            char token = path.charAt(i);
            if (token == '/') continue;
            if (token == '|') {
                int fork = path.charAt(1) - '1';
                x = (fork % 3 + .5) / 3;
                z = (fork / 3 + .5) / 3;
                continue;
            }
            if (i == 5 && (path.startsWith("2W") || path.startsWith("8W"))) {
                x = .5;
                z = .5;
                continue;
            }
            boolean broad = token == '!' || token == 'W';
            if (token == 'W' || token == 'B' || token == 'J') token = '5';
            if (token == '!') token = '^';
            int grid = ScriptGrid.size(path);
            int cell = token - ScriptGrid.base(grid);
            double endX = token == 'v' ? x : token == '^' ? edge(x) : (cell % grid + .5) / grid;
            double endZ = token == 'v' ? (path.startsWith("8W") ? .035 : .965) : token == '^' ? edge(z) : (cell / grid + .5) / grid;
            if (i == 0 || path.charAt(i - 1) == '/') {
                x = endX;
                z = endZ;
            }
            lines.add(new Segment(i, x, z, endX, endZ, broad));
            x = endX;
            z = endZ;
        }
        return lines;
    }
}
