package com.rakku.zombieapocalypseutilities.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import java.util.function.BiPredicate;
import org.junit.jupiter.api.Test;

class MobFilterTest {
    /** A tiny stand-in for an entity type: id, category and tags. */
    private record Mob(String id, String category, Set<String> tags) {}

    private static final List<Mob> MOBS = List.of(
        new Mob("minecraft:zombie", "monster", Set.of("minecraft:zombies")),
        new Mob("minecraft:husk", "monster", Set.of("minecraft:zombies")),
        new Mob("minecraft:skeleton", "monster", Set.of("minecraft:skeletons")),
        new Mob("minecraft:cow", "creature", Set.of()),
        new Mob("iceandfire:fire_dragon", "monster", Set.of()),
        new Mob("iceandfire:hippogryph", "creature", Set.of()));

    private static final BiPredicate<Mob, String> IN_TAG = (m, tag) -> m.tags().contains(tag);

    private static Set<String> ids(List<?> entries) {
        MobFilter.Result<Mob> r = MobFilter.parse(entries).resolve(MOBS, Mob::id, Mob::category, IN_TAG);
        return r.selected().stream().map(Mob::id).collect(java.util.stream.Collectors.toSet());
    }

    @Test
    void exactId() {
        assertEquals(Set.of("minecraft:zombie"), ids(List.of("minecraft:zombie")));
    }

    @Test
    void namespaceWildcard() {
        assertEquals(Set.of("iceandfire:fire_dragon", "iceandfire:hippogryph"), ids(List.of("iceandfire:*")));
    }

    @Test
    void starAloneIsEverything() {
        assertEquals(MOBS.size(), ids(List.of("*")).size());
    }

    @Test
    void starMinusAllowedModKeepsThatModsMobs() {
        // module B: replacedMobs = ["*"] minus allowedMobs = ["iceandfire:*"]
        Set<String> replaced = new java.util.HashSet<>(ids(List.of("*")));
        replaced.removeAll(ids(List.of("iceandfire:*")));
        assertEquals(Set.of("minecraft:zombie", "minecraft:husk", "minecraft:skeleton", "minecraft:cow"), replaced);
    }

    @Test
    void wildcardInsideThePath() {
        assertEquals(Set.of("iceandfire:fire_dragon"), ids(List.of("*:*dragon")));
    }

    @Test
    void category() {
        assertEquals(Set.of("minecraft:zombie", "minecraft:husk", "minecraft:skeleton", "iceandfire:fire_dragon"),
            ids(List.of("@monster")));
    }

    @Test
    void tag() {
        assertEquals(Set.of("minecraft:zombie", "minecraft:husk"), ids(List.of("#minecraft:zombies")));
    }

    @Test
    void exclusionBeatsInclusionInAnyOrder() {
        assertEquals(Set.of("minecraft:zombie", "minecraft:skeleton", "iceandfire:fire_dragon"),
            ids(List.of("@monster", "!minecraft:husk")));
        assertEquals(Set.of("minecraft:zombie", "minecraft:skeleton", "iceandfire:fire_dragon"),
            ids(List.of("!minecraft:husk", "@monster")));
    }

    @Test
    void exclusionOfNamespaceAndTag() {
        assertEquals(Set.of("minecraft:skeleton"), ids(List.of("@monster", "!iceandfire:*", "!#minecraft:zombies")));
    }

    @Test
    void onlyExclusionsSelectNothing() {
        assertEquals(Set.of(), ids(List.of("!minecraft:zombie")));
    }

    @Test
    void emptyListSelectsNothing() {
        assertEquals(Set.of(), ids(List.of()));
    }

    @Test
    void junkEntriesAreReportedAndIgnoredNotThrown() {
        List<Object> entries = List.of("minecraft:zombie", "zombie", "Minecraft:Husk", "", "!", "@", "#nonamespace", 42, "@Monster");
        MobFilter f = MobFilter.parse(entries);
        assertEquals(8, f.invalidEntries().size());
        assertTrue(f.invalidEntries().get(0).startsWith("zombie "));
        assertEquals(Set.of("minecraft:zombie"), ids(entries));
    }

    @Test
    void entriesThatMatchNothingAreReportedExclusionsToo() {
        MobFilter.Result<Mob> r = MobFilter.parse(List.of("minecraft:zombie", "othermod:thing", "!othermod:other"))
            .resolve(MOBS, Mob::id, Mob::category, IN_TAG);
        assertEquals(List.of("othermod:thing", "!othermod:other"), r.unmatchedEntries());
    }

    @Test
    void anExclusionOfAMobThatNothingIncludedIsNotReported() {
        MobFilter.Result<Mob> r = MobFilter.parse(List.of("minecraft:zombie", "!minecraft:husk"))
            .resolve(MOBS, Mob::id, Mob::category, IN_TAG);
        assertEquals(List.of(), r.unmatchedEntries());
    }

    @Test
    void whitespaceAroundAnEntryIsTolerated() {
        assertEquals(Set.of("minecraft:zombie"), ids(List.of("  minecraft:zombie  ")));
    }
}
