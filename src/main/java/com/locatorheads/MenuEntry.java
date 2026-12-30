package com.locatorheads;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/** The button with the settings in Mod Menu. This class is only used when you have Mod Menu. */
public final class MenuEntry implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() { return LocatorHeadsClient::options; }
}
