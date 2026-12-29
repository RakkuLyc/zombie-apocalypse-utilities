package com.rakku.zombieapocalypseutilities.sun;

import com.mojang.logging.LogUtils;
import com.rakku.zombieapocalypseutilities.core.ConfigReload;
import com.rakku.zombieapocalypseutilities.core.MobLists;
import com.rakku.zombieapocalypseutilities.core.ZauConfig;
import com.rakku.zombieapocalypseutilities.core.ZauModule;
import java.util.Set;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import org.slf4j.Logger;

/**
 * Module C - sun immunity. The Mixin on {@code Mob#isSunBurnTick} asks {@link #isProtected(Mob)}, which is one
 * {@code volatile} read and one {@code Set.contains}. The set is resolved from the config, never inside the Mixin.
 *
 * <p>It is rebuilt when the server is about to start (every mod's entity types exist), when datapack tags load
 * (so {@code #tag} entries work) and when the config file is reloaded. It is not built while the config loads,
 * because other mods' entity types and the tags may not exist yet. Until the first build the set is empty, which
 * is the vanilla behavior.
 */
public final class SunImmunity {
    private static final Logger LOGGER = LogUtils.getLogger();

    /** The module switch and the protected types, published together so a reader never sees half of an update. */
    private record State(boolean enabled, Set<EntityType<?>> types) {}

    private static volatile State state = new State(false, Set.of());

    public static boolean isProtected(Mob mob) {
        State s = state;
        return s.enabled && s.types.contains(mob.getType());
    }

    /** Replaces the state directly. Used by the GameTests; the game itself uses {@link #rebuild}. */
    public static void publish(boolean enabled, Set<EntityType<?>> types) {
        state = new State(enabled, Set.copyOf(types));
    }

    /** Resolves the config into the protected set. Must run on the server thread, after the registries are final. */
    public static void rebuild() {
        boolean enabled = ZauConfig.isEnabled(ZauModule.SUN_IMMUNITY);
        Set<EntityType<?>> types = MobLists.resolve(LOGGER, "sunImmunity", "config", ZauConfig.SUN_IMMUNE_MOBS.get());
        publish(enabled, types);
        LOGGER.info("[sunImmunity] {}; {} entity types protected from the sun", enabled ? "enabled" : "disabled", types.size());
    }

    /** Hooks the rebuild events. Called once from the mod constructor. */
    public static void register(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener((ServerAboutToStartEvent e) -> rebuild());
        NeoForge.EVENT_BUS.addListener((TagsUpdatedEvent e) -> {
            if (e.getUpdateCause() == TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD) {
                rebuild();
            }
        });
        ConfigReload.register(modBus, SunImmunity::rebuild);
    }

    private SunImmunity() {}
}
