package com.rakku.zombieapocalypseutilities.core;

import com.rakku.zombieapocalypseutilities.ZombieApocalypseUtilities;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/** What every module does when this mod's config file changes while a world is running. */
public final class ConfigReload {
    /**
     * Runs {@code rebuild} on the server thread after a reload of this mod's config. The file watcher calls the event from
     * its own thread, and the rebuilds read registries and replace state the game is using. Without a server nothing runs.
     */
    public static void register(IEventBus modBus, Runnable rebuild) {
        modBus.addListener((ModConfigEvent.Reloading e) -> {
            if (!ZombieApocalypseUtilities.MOD_ID.equals(e.getConfig().getModId())) {
                return;
            }
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            if (server != null) {
                server.execute(rebuild);
            }
        });
    }

    private ConfigReload() {}
}
