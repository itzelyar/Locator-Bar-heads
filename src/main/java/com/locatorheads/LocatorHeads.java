package com.locatorheads;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;

/** This part also runs on a server, if the server has the mod too. Then you see the exact distance of players that are very far away. */
public final class LocatorHeads implements ModInitializer {
    @Override
    public void onInitialize() {
        PayloadTypeRegistry.clientboundPlay().register(Distances.TYPE, Distances.CODEC);
        ServerTickEvents.END_SERVER_TICK.register(Distances::send);
    }
}
