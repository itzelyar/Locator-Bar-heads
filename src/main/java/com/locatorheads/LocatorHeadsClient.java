package com.locatorheads;

import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.screens.Screen;

public final class LocatorHeadsClient implements ClientModInitializer {
    static Config config = new Config();

    @Override
    public void onInitializeClient() {
        config = Store.load("locatorheads", Config.class, Config::new);
        ClientPlayNetworking.registerGlobalReceiver(Distances.TYPE, (message, context) -> HeadsBar.learn(message));
    }

    static Screen options(Screen parent) {
        return new OptionsScreen(parent, List.of(
                OptionsScreen.Row.toggle("distance", () -> config.distance, on -> config.distance = on),
                OptionsScreen.Row.choice("numbers", Config.Size.class, () -> config.numbers, size -> config.numbers = size),
                OptionsScreen.Row.choice("heads", Config.Size.class, () -> config.heads, size -> config.heads = size),
                OptionsScreen.Row.choice("names", Config.Names.class, () -> config.names, names -> config.names = names),
                OptionsScreen.Row.toggle("behind", () -> config.behind, on -> config.behind = on)),
                () -> Store.save("locatorheads", config));
    }
}
