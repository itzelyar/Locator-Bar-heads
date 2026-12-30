package com.locatorheads;

import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.waypoints.WaypointTransmitter;

/** Minecraft only tells your game the direction of players that are more than 332 blocks away. This message has their distance too. */
record Distances(List<Entry> players) implements CustomPacketPayload {
    record Entry(UUID player, int blocks) {
        static final StreamCodec<ByteBuf, Entry> CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, Entry::player, ByteBufCodecs.VAR_INT, Entry::blocks, Entry::new);
    }

    static final Type<Distances> TYPE = new Type<>(Identifier.fromNamespaceAndPath("locatorheads", "distances"));
    static final StreamCodec<ByteBuf, Distances> CODEC = Entry.CODEC.apply(ByteBufCodecs.list()).map(Distances::new, Distances::players);

    @Override
    public Type<Distances> type() { return TYPE; }

    /** Once every second, and only about players that are on your locator bar anyway. */
    static void send(MinecraftServer server) {
        if (server.getTickCount() % 20 != 0) return;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!ServerPlayNetworking.canSend(player, TYPE)) continue;
            List<Entry> list = new ArrayList<>();
            for (ServerPlayer other : player.level().players()) {
                if (other != player && !WaypointTransmitter.doesSourceIgnoreReceiver(other, player)) list.add(new Entry(other.getUUID(), Math.round(other.distanceTo(player))));
            }
            if (!list.isEmpty()) ServerPlayNetworking.send(player, new Distances(list));
        }
    }
}
