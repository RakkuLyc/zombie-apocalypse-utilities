package com.rakku.zombieapocalypseutilities;

import com.rakku.zombieapocalypseutilities.breaking.BlockBreaking;
import com.rakku.zombieapocalypseutilities.building.BlockBuilding;
import com.rakku.zombieapocalypseutilities.core.ZauConfig;
import com.rakku.zombieapocalypseutilities.drops.ZombieDrops;
import com.rakku.zombieapocalypseutilities.horde.ZombieHorde;
import com.rakku.zombieapocalypseutilities.spawn.DaytimeZombies;
import com.rakku.zombieapocalypseutilities.spawn.ZombiesOnlySpawns;
import com.rakku.zombieapocalypseutilities.sun.SunImmunity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;

/** Mod entry point: registers the COMMON configuration and all six modules. Each module checks its own `enabled` switch when it acts. */
@Mod(ZombieApocalypseUtilities.MOD_ID)
public final class ZombieApocalypseUtilities {
    public static final String MOD_ID = "zombieapocalypseutilities";

    public ZombieApocalypseUtilities(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, ZauConfig.SPEC);
        DaytimeZombies.register(modBus);
        ZombiesOnlySpawns.register(modBus);
        SunImmunity.register(modBus);
        ZombieDrops.register(modBus);
        BlockBreaking.register(modBus);
        BlockBuilding.register(modBus);
        ZombieHorde.register(modBus);
    }
}
