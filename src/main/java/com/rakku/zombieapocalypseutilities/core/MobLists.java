package com.rakku.zombieapocalypseutilities.core;

import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import org.slf4j.Logger;

/**
 * Turns a config list in the {@link MobFilter} syntax into the entity types of this game, warning about the entries that
 * cannot be used. Kept apart from {@link MobFilter}, which has no Minecraft types so that JUnit can test it.
 */
public final class MobLists {
    /**
     * @param log     the logger of the calling module
     * @param module  its name in the log lines
     * @param list    what the list is called there ({@code config} or the key name)
     * @param entries the raw config entries
     */
    public static Set<EntityType<?>> resolve(Logger log, String module, String list, List<?> entries) {
        MobFilter filter = MobFilter.parse(entries);
        for (String bad : filter.invalidEntries()) {
            log.warn("[{}] ignoring {} entry {}", module, list, bad);
        }
        MobFilter.Result<EntityType<?>> result = filter.resolve(
            BuiltInRegistries.ENTITY_TYPE, MobLists::idOf, type -> type.getCategory().getSerializedName(), MobLists::inTag);
        for (String unmatched : result.unmatchedEntries()) {
            log.warn("[{}] {} entry {} matches no entity type (typo, or the mod is not installed?)", module, list, unmatched);
        }
        return result.selected();
    }

    private static String idOf(EntityType<?> type) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
    }

    private static boolean inTag(EntityType<?> type, String tag) {
        ResourceLocation id = ResourceLocation.tryParse(tag);
        return id != null && type.is(TagKey.create(Registries.ENTITY_TYPE, id));
    }

    private MobLists() {}
}
