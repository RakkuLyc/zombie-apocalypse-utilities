package com.rakku.zombieapocalypseutilities.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class InfoTextTest {
    @Test
    void listsVersionAndEveryModule() {
        List<String> lines = InfoText.lines("1.2.3", m -> m == ZauModule.SUN_IMMUNITY);
        assertEquals(1 + ZauModule.values().length, lines.size());
        assertEquals("Zombie Apocalypse Utilities 1.2.3", lines.get(0));
        assertTrue(lines.contains("Module C - Sun immunity: on"));
        assertTrue(lines.contains("Module A - Daytime zombies: off"));
        assertTrue(lines.contains("Module F - Zombie horde: off"));
    }
}
