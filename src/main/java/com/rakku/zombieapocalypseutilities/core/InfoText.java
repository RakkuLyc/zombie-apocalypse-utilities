package com.rakku.zombieapocalypseutilities.core;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Builds the lines shown by {@code /zau info}. Pure function (no Minecraft types) so JUnit can test it. */
public final class InfoText {
    public static List<String> lines(String modVersion, Predicate<ZauModule> enabled) {
        List<String> out = new ArrayList<>();
        out.add("Zombie Apocalypse Utilities " + modVersion);
        for (ZauModule m : ZauModule.values()) {
            out.add("Module " + m.letter + " - " + m.displayName + ": " + (enabled.test(m) ? "on" : "off"));
        }
        return out;
    }

    private InfoText() {}
}
