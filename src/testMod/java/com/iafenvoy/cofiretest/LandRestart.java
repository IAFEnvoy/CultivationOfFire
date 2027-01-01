package com.iafenvoy.cofiretest;

import com.iafenvoy.cofire.cultivation.LandSurvey;
import com.iafenvoy.cofire.registry.CofireAttachments;
import com.mojang.authlib.GameProfile;
import com.mojang.datafixers.util.Pair;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.tags.StructureTags;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.storage.PlayerDataStorage;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.BlockHitResult;

import java.util.Map;
import java.util.Optional;

import static net.minecraft.world.InteractionHand.MAIN_HAND;

final class LandRestart {
    private static BlockPos structure(ServerLevel level, HolderSet<Structure> types) {
        Pair<BlockPos, Holder<Structure>> hit = level.getChunkSource().getGenerator().findNearestMapStructure(level, types, BlockPos.ZERO, 80, false);
        if (hit == null) throw new IllegalStateException("missing structure " + types);
        LevelChunk chunk = level.getChunkAt(hit.getFirst());
        StructureStart start = chunk.getStartForStructure(hit.getSecond().value());
        if (start == null || !start.isValid()) throw new IllegalStateException("structure start " + hit);
        return start.getPieces().getFirst().getBoundingBox().getCenter();
    }

    private static BlockPos biome(ServerLevel level, int y, String pattern) {
        ServerChunkCache source = level.getChunkSource();
        BiomeSource biomes = source.getGenerator().getBiomeSource();
        for (int x = -2048; x <= 2048; x += 64)
            for (int z = -2048; z <= 2048; z += 64) {
                BlockPos pos = new BlockPos(x + 8, y, z + 8);
                Holder<Biome> sample = biomes.getNoiseBiome(pos.getX() >> 2, y >> 2, pos.getZ() >> 2, source.randomState().sampler());
                if (sample.unwrapKey().orElseThrow().identifier().getPath().matches(pattern)
                        && level.getBiome(pos).unwrapKey().orElseThrow().identifier().getPath().matches(pattern))
                    return pos;
            }
        throw new IllegalStateException("missing biome " + pattern);
    }

    private static void read(ServerPlayer p, BlockPos pos, Block marker, Item tool, String site, double rate) {
        ServerLevel level = p.level();
        level.getChunkAt(pos);
        level.setBlock(pos, marker.defaultBlockState(), 18);
        p.setPos(pos.above().getBottomCenter());
        p.setShiftKeyDown(true);
        p.setItemInHand(MAIN_HAND, tool.getDefaultInstance());
        p.gameMode.useItemOn(p, level, p.getMainHandItem(), MAIN_HAND, new BlockHitResult(pos.getCenter(), Direction.UP, pos, false));
        LandSurvey.Reading reading = p.getData(CofireAttachments.LAND_READING.get()).orElseThrow(() -> new IllegalStateException("no reading " + site + " " + pos));
        if (!reading.site().equals(site) || !reading.pos().pos().equals(pos) || LandSurvey.rate(p) != rate)
            throw new IllegalStateException("expected " + site + " at " + pos + " got " + reading);
        p.removeAllEffects();
        System.out.println("LAND_SITE " + site + " " + pos + " " + rate);
    }

    static void run(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        ServerLevelData data = server.getWorldData().overworldData();
        PlayerDataStorage storage = server.getPlayerList().getPlayerIo();
        NameAndId profile = NameAndId.createOffline("Surveyor");
        TestSession session = TestSession.open(level, new GameProfile(profile.id(), profile.name()));
        ServerPlayer p = session.player();
        try {
            p.connection.markClientLoaded();
            p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            Optional<CompoundTag> saved = storage.load(profile);
            if (saved.isPresent()) {
                p.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), saved.get()));
                LandSurvey.Reading reading = p.getData(CofireAttachments.LAND_READING.get()).orElseThrow();
                BlockPos pos = reading.pos().pos();
                Map<String, Long> slots = level.getChunkAt(pos).getData(CofireAttachments.LAND_SLOTS.get());
                if (!reading.site().equals("ridge") || LandSurvey.rate(p) != 1.15
                        || slots.getOrDefault("ridge/" + pos.asLong(), 0L) != reading.until())
                    throw new IllegalStateException("lost reading or cooldown");
                System.out.println("LAND_RESTORED ridge " + pos);
            } else {
                Registry<Structure> structures = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
                Holder.Reference<Structure> ruins = structures.get(Identifier.parse("minecraft:trail_ruins")).orElseThrow();
                read(p, structure(level, HolderSet.direct(ruins)), Blocks.MOSSY_STONE_BRICKS, Items.RECOVERY_COMPASS, "ruins", .7);
                read(p, structure(level, structures.getOrThrow(StructureTags.VILLAGE)), Blocks.LECTERN, Items.BOOK, "hall", 1);
                BlockPos sea = biome(level, 62, ".*ocean.*");
                level.setBlockAndUpdate(sea.below(), Blocks.WATER.defaultBlockState());
                read(p, sea, Blocks.MUD, Items.GLASS_BOTTLE, "shoal", 1.25);
                data.setGameTime(48000);
                read(p, biome(level, 200, ".*taiga.*"), Blocks.FLOWERING_AZALEA_LEAVES, Items.BRUSH, "grove", 1.25);
                data.setGameTime(144000);
                read(p, sea.atY(200), Blocks.CALCITE, Items.COMPASS, "flats", .8);
                read(p, new BlockPos(8, 270, 8), Blocks.LIGHTNING_ROD, Items.FEATHER, "ridge", 1.15);
                storage.save(p);
                System.out.println("LAND_SAVED six sites");
            }
            helper.succeed();
        } finally {
            session.channel().finishAndReleaseAll();
        }
    }
}
