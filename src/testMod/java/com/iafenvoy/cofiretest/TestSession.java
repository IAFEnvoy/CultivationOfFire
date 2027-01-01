package com.iafenvoy.cofiretest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.GameType;
import org.jspecify.annotations.NonNull;

import java.util.UUID;

record TestSession(ServerPlayer player, EmbeddedChannel channel) {
    static TestSession scribe(ServerLevel world, BlockPos table) {
        TestSession session = open(world, new GameProfile(UUID.randomUUID(), "Scribe"));
        ServerPlayer player = session.player();
        player.connection.markClientLoaded();
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        player.setPos(table.south().getCenter());
        player.setOnGround(true);
        return session;
    }

    static TestSession open(ServerLevel level, GameProfile profile) {
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
        ServerPlayer player = new ServerPlayer(level.getServer(), level, profile, cookie.clientInformation());
        Connection link = new Connection(PacketFlow.SERVERBOUND);
        EmbeddedChannel channel = new EmbeddedChannel(link);
        new ServerGamePacketListenerImpl(level.getServer(), link, player, cookie) {
            @Override
            public void send(@NonNull Packet<?> packet) {
            }
        };
        return new TestSession(player, channel);
    }
}
