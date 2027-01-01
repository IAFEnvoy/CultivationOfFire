package com.iafenvoy.cofiretest;

import com.iafenvoy.cofire.alchemy.BrineGathering;
import com.iafenvoy.cofire.registry.CofireBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.HashSet;
import java.util.TreeMap;


final class NaturalSurvey {
    private int cx, cz;

    private void locate(ServerLevel level, int area) {
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        Climate.Sampler sampler = level.getChunkSource().randomState().sampler();
        BiomeSource source = generator.getBiomeSource();
        int best = -1;
        for (int x = -256; x <= 256; x += 8)
            for (int z = -256; z <= 256; z += 8) {
                int score = 0;
                for (int dx = -4; dx <= 4; dx += 4)
                    for (int dz = -4; dz <= 4; dz += 4) {
                        Holder<Biome> biome = source.getNoiseBiome((x + dx) * 4, area == 1 ? 18 : -5, (z + dz) * 4, sampler);
                        if (biome.is(switch (area) {
                            case 0 -> Biomes.DRIPSTONE_CAVES;
                            case 1 -> Biomes.DARK_FOREST;
                            default -> Biomes.DEEP_DARK;
                        })) score++;
                    }
                if (score > best) {
                    best = score;
                    this.cx = x;
                    this.cz = z;
                }
                if (best == 9) break;
            }
        System.out.println("SURVEY_AREA area=" + area + " center=" + this.cx + "," + this.cz + " score=" + best);
    }

    private static BlockPos coast(ServerLevel level) {
        return coast(level, 72);
    }

    private static BlockPos coast(ServerLevel level, int ceiling) {
        BiomeSource source = level.getChunkSource().getGenerator().getBiomeSource();
        Climate.Sampler sampler = level.getChunkSource().randomState().sampler();
        for (int x = -128; x <= 128; x += 2)
            for (int z = -128; z <= 128; z += 2) {
                if (!source.getNoiseBiome(x * 4, 16, z * 4, sampler).is(Biomes.BEACH)) continue;
                LevelChunk chunk = level.getChunk(x, z);
                for (int i = 0; i < 16; i++)
                    for (int j = 0; j < 16; j++) {
                        BlockPos sand = new BlockPos(x * 16 + i, chunk.getHeight(Heightmap.Types.WORLD_SURFACE, i, j), z * 16 + j);
                        if (sand.getY() <= ceiling && level.getBlockState(sand).is(Blocks.SAND)
                                && level.getBiome(sand).is(Biomes.BEACH) && BrineGathering.wet(level, sand))
                            return sand;
                    }
            }
        throw new IllegalStateException("No wet beach sand");
    }

    static void run(GameTestHelper helper) {
        if ("1".equals(System.getenv("COFIRE_FIELD_WIND"))) {
            ServerLevel world = helper.getLevel();
            BiomeSource source = world.getChunkSource().getGenerator().getBiomeSource();
            Climate.Sampler sampler = world.getChunkSource().randomState().sampler();
            int loaded = 0;
            for (int x = -160; x <= 160; x += 2)
                for (int z = -160; z <= 160; z += 2) {
                    Holder<Biome> biome = source.getNoiseBiome(x * 4, 24, z * 4, sampler);
                    if (!biome.unwrapKey().orElseThrow().identifier().getPath().contains("taiga")) continue;
                    if (++loaded > 48) throw new IllegalStateException("No exposed taiga fern");
                    LevelChunk chunk = world.getChunk(x, z);
                    for (int i = 0; i < 16; i++)
                        for (int j = 0; j < 16; j++) {
                            int y = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, i, j);
                            if (y < 88) continue;
                            BlockPos fern = new BlockPos(x * 16 + i, y, z * 16 + j);
                            if (!world.getBlockState(fern).is(Blocks.FERN)) continue;
                            NatureChecks.fieldWind(world, fern, coast(world, 64));
                            helper.succeed();
                            return;
                        }
                }
            helper.fail("No high taiga");
            return;
        }
        if ("1".equals(System.getenv("COFIRE_FIELD_CORE"))) {
            ServerLevel level = helper.getLevel();
            BiomeSource source = level.getChunkSource().getGenerator().getBiomeSource();
            Climate.Sampler sampler = level.getChunkSource().randomState().sampler();
            for (int x = -768; x <= 768; x += 8)
                for (int z = -768; z <= 768; z += 8) {
                    Holder<Biome> biome = source.getNoiseBiome(x * 4, 18, z * 4, sampler);
                    if (!biome.unwrapKey().orElseThrow().identifier().getPath().matches(".*(desert|savanna|badlands|jungle).*"))
                        continue;
                    LevelChunk chunk = level.getChunk(x, z);
                    BlockPos site = new BlockPos(x * 16, chunk.getHeight(Heightmap.Types.WORLD_SURFACE, 0, 0) + 1, z * 16);
                    if (site.getY() >= 88 && level.getBiome(site).is(biome.unwrapKey().orElseThrow()) && level.getBlockState(site.below()).isSolid()) {
                        AlchemyExpansionTests.fieldCore(helper, site, coast(level));
                        return;
                    }
                }
            helper.fail("No exposed hot biome at Y 88 or above");
            return;
        }
        NaturalSurvey survey = new NaturalSurvey();
        ServerLevel level = helper.getLevel();
        helper.onEachTick(new Runnable() {
            final TreeMap<String, Integer> blocks = new TreeMap<>(), chunks = new TreeMap<>();
            int index;
            final boolean field = "1".equals(System.getenv("COFIRE_FIELD_BREW"));
            ItemStack ginger, moss;
            BlockPos pending;
            String crop;

            void track(BlockPos pos, String name) {
                this.pending = pos.immutable();
                this.crop = name;
                level.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
            }

            @Override
            public void run() {
                if (this.pending != null) {
                    if (!level.isPositionEntityTicking(this.pending)) return;
                    try {
                        ItemStack harvested = AlchemyExpansionTests.pickWild(level, this.pending, this.crop);
                        if (this.crop.equals("ginger")) this.ginger = harvested;
                        else this.moss = harvested;
                    } finally {
                        level.setChunkForced(this.pending.getX() >> 4, this.pending.getZ() >> 4, false);
                        this.pending = null;
                    }
                }
                int n = this.index % 256;
                if (n == 0) survey.locate(level, this.index / 256);
                LevelChunk chunk = level.getChunk(survey.cx + n % 16 - 8, survey.cz + n / 16 - 8);
                if (this.field) {
                    BlockPos start = new BlockPos(chunk.getPos().getMinBlockX(), level.getMinY(), chunk.getPos().getMinBlockZ());
                    for (LevelChunkSection section : chunk.getSections()) {
                        if (section.getStates().maybeHas(state -> state.is(CofireBlocks.CROP_GINGER.get()) || state.is(CofireBlocks.CROP_MOSS.get()))) {
                            for (BlockPos pos : BlockPos.betweenClosed(start, start.offset(15, 15, 15))) {
                                BlockState state = chunk.getBlockState(pos);
                                if (this.ginger == null && state.is(CofireBlocks.CROP_GINGER.get())) {
                                    this.track(pos, "ginger");
                                    return;
                                }
                                if (this.moss == null && state.is(CofireBlocks.CROP_MOSS.get())) {
                                    this.track(pos, "moss");
                                    return;
                                }
                            }
                        }
                        start = start.above(16);
                    }
                    if (this.ginger != null && this.moss != null) {
                        AlchemyExpansionTests.fieldBrew(level, this.ginger, this.moss, coast(level));
                        helper.succeed();
                        return;
                    }
                    if (++this.index == 768) helper.fail("Missing wild plants " + this.ginger + " " + this.moss);
                    return;
                }
                HashSet<String> found = new HashSet<>();
                for (LevelChunkSection section : chunk.getSections()) {
                    if (section.hasOnlyAir()) continue;
                    section.getStates().count((state, count) -> {
                        Identifier id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
                        String path = id.getPath();
                        if (id.getNamespace().equals("cofire") && (path.startsWith("rbc/crop_") || path.startsWith("rbc_vein/"))) {
                            this.blocks.merge(path, count, Integer::sum);
                            found.add(path);
                        }
                    });
                }
                found.forEach(key -> this.chunks.merge(key, 1, Integer::sum));
                if (++this.index % 256 != 0) return;
                System.out.println("SURVEY_COUNTS end=" + this.index + " blocks=" + this.blocks + " chunks=" + this.chunks);
                for (String prefix : new String[]{"rbc/crop_", "rbc_vein/"})
                    if (this.blocks.keySet().stream().noneMatch(key -> key.startsWith(prefix)))
                        helper.fail("No " + prefix + " in area " + (this.index / 256 - 1));
                this.blocks.clear();
                this.chunks.clear();
                if (this.index == 768) helper.succeed();
            }
        });
    }
}
