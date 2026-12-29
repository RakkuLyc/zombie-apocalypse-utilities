package com.rakku.zombieapocalypseutilities.building;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import org.junit.jupiter.api.Test;

class PlacedBlockChoiceTest {
    private static final List<String> DEFAULTS = List.of(
        "minecraft:overworld=minecraft:dirt", "minecraft:the_nether=minecraft:netherrack", "minecraft:the_end=minecraft:end_stone",
        "*=minecraft:dirt");

    @Test
    void eachDimensionGetsItsOwnBlock() {
        var parsed = PlacedBlockChoice.parse(DEFAULTS);
        assertEquals(List.of(), parsed.invalid());
        assertEquals("minecraft:dirt", PlacedBlockChoice.blockFor(parsed.blocks(), "minecraft:overworld"));
        assertEquals("minecraft:netherrack", PlacedBlockChoice.blockFor(parsed.blocks(), "minecraft:the_nether"));
        assertEquals("minecraft:end_stone", PlacedBlockChoice.blockFor(parsed.blocks(), "minecraft:the_end"));
    }

    @Test
    void anUnlistedDimensionUsesTheStarEntry() {
        var parsed = PlacedBlockChoice.parse(DEFAULTS);
        assertEquals("minecraft:dirt", PlacedBlockChoice.blockFor(parsed.blocks(), "twilightforest:twilight_forest"));
    }

    @Test
    void withoutAStarEntryAnUnlistedDimensionHasNoBlock() {
        var parsed = PlacedBlockChoice.parse(List.of("minecraft:overworld=minecraft:dirt"));
        assertNull(PlacedBlockChoice.blockFor(parsed.blocks(), "minecraft:the_nether"));
    }

    @Test
    void badEntriesAreReportedAndTheRestStillWorks() {
        var parsed = PlacedBlockChoice.parse(List.of("minecraft:overworld", "=minecraft:dirt", "minecraft:the_nether=", "minecraft:the end=minecraft:dirt",
            "minecraft:the_nether=Netherrack", "a:b:c=minecraft:dirt", "minecraft:the_end=minecraft:end_stone"));
        assertEquals(6, parsed.invalid().size());
        assertEquals("minecraft:end_stone", PlacedBlockChoice.blockFor(parsed.blocks(), "minecraft:the_end"));
        assertNull(PlacedBlockChoice.blockFor(parsed.blocks(), "minecraft:overworld"));
    }

    @Test
    void aLaterEntryForTheSameDimensionWins() {
        var parsed = PlacedBlockChoice.parse(List.of("minecraft:overworld=minecraft:dirt", "minecraft:overworld=minecraft:cobblestone"));
        assertEquals("minecraft:cobblestone", PlacedBlockChoice.blockFor(parsed.blocks(), "minecraft:overworld"));
    }

    @Test
    void spacesAroundTheEqualsSignAreIgnored() {
        var parsed = PlacedBlockChoice.parse(List.of(" minecraft:overworld = minecraft:dirt "));
        assertEquals(List.of(), parsed.invalid());
        assertEquals("minecraft:dirt", PlacedBlockChoice.blockFor(parsed.blocks(), "minecraft:overworld"));
    }
}
