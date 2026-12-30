package com.locatorheads;

/** The settings. They are in config/locatorheads.json, and you can change them in Mod Menu. */
final class Config {
    enum Size { SMALL, BIG }

    enum Names { NEVER, TAB, ALWAYS }

    boolean distance = true;
    Size numbers = Size.SMALL;
    Size heads = Size.SMALL;
    Names names = Names.TAB;
    boolean behind = false;
}
