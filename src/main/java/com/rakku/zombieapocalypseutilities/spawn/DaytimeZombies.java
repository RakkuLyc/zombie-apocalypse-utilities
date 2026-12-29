package com.rakku.zombieapocalypseutilities.spawn;

import com.mojang.logging.LogUtils;
import com.rakku.zombieapocalypseutilities.core.ConfigReload;
import com.rakku.zombieapocalypseutilities.core.ZauConfig;
import com.rakku.zombieapocalypseutilities.core.ZauModule;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.ServerLevelAccessor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import org.slf4j.Logger;

/**
 * Module A - daytime zombies. Vanilla stops zombies from spawning in daylight with two independent checks, and both
 * must be opened:
 * <ol>
 *   <li>the entity type's placement rule ({@code Monster.checkMonsterSpawnRules}: "is it dark enough?") - fired as
 *       {@link MobSpawnEvent.SpawnPlacementCheck};</li>
 *   <li>the instance's rule ({@code PathfinderMob.checkSpawnRules}: the light-based walk value must be {@code >= 0},
 *       which fails in daylight) - fired as {@link MobSpawnEvent.PositionCheck}.</li>
 * </ol>
 * Answering SUCCEED skips the vanilla checks, so the ones that still matter are redone here (difficulty, valid floor,
 * no collision). Only {@code minecraft:zombie} and only {@link MobSpawnType#NATURAL} spawns are touched, and a check that
 * another mod has already answered (FAIL or SUCCEED) is left as it is.
 *
 * <p>The first check fires for every entity type at every spawn attempt, so the handler leaves as early as it can
 * and reads the settings from one cached {@code volatile} record, never from the config file.
 */
public final class DaytimeZombies {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int MAX_BLOCK_LIGHT_UNLIT = 7;

    /** The settings, published together. Defaults to "off" until the server has started. */
    private record State(boolean enabled, int chance, boolean allowInLitAreas, boolean debugLog) {}

    private static volatile State state = new State(false, 0, false, false);

    /** Reads the config into the cached state. Safe to call from any thread after the config has loaded. */
    public static void rebuild() {
        publish(ZauConfig.isEnabled(ZauModule.DAYTIME_ZOMBIES), ZauConfig.DAY_ZOMBIE_CHANCE.get(),
            ZauConfig.DAY_ZOMBIE_IN_LIT_AREAS.get(), ZauConfig.DAY_ZOMBIE_DEBUG_LOG.get());
    }

    /** Replaces the settings directly. Used by the GameTests; the game itself uses {@link #rebuild}. */
    public static void publish(boolean enabled, int chance, boolean allowInLitAreas, boolean debugLog) {
        state = new State(enabled, chance, allowInLitAreas, debugLog);
    }

    /** Hooks the events. Called once from the mod constructor. */
    public static void register(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(DaytimeZombies::onPlacementCheck);
        NeoForge.EVENT_BUS.addListener(DaytimeZombies::onPositionCheck);
        NeoForge.EVENT_BUS.addListener((ServerAboutToStartEvent e) -> rebuild());
        ConfigReload.register(modBus, DaytimeZombies::rebuild);
    }

    /** Check 1: may a zombie spawn at this place? */
    private static void onPlacementCheck(MobSpawnEvent.SpawnPlacementCheck event) {
        if (event.getEntityType() != EntityType.ZOMBIE || event.getSpawnType() != MobSpawnType.NATURAL
            || event.getResult() != MobSpawnEvent.SpawnPlacementCheck.Result.DEFAULT) {
            return;
        }
        State s = state;
        if (!s.enabled || s.chance <= 0) {
            return;
        }
        if (event.getDefaultResult()) {
            return; // vanilla already accepts (night, caves)
        }
        ServerLevelAccessor level = event.getLevel();
        BlockPos pos = event.getPos();
        if (!level.getLevel().isDay() || level.getDifficulty() == Difficulty.PEACEFUL || !lightAllows(s, level, pos)) {
            return;
        }
        // The floor check of vanilla (block below must accept spawns), minus the darkness part.
        if (!Mob.checkMobSpawnRules(EntityType.ZOMBIE, level, event.getSpawnType(), pos, event.getRandom())) {
            return;
        }
        if (event.getRandom().nextInt(100) >= s.chance) {
            return;
        }
        event.setResult(MobSpawnEvent.SpawnPlacementCheck.Result.SUCCEED);
        if (s.debugLog) {
            LOGGER.info("[daytimeZombies] check 1 accepted a zombie at {}", pos);
        }
    }

    /** Check 2: may this zombie instance stay here? */
    private static void onPositionCheck(MobSpawnEvent.PositionCheck event) {
        Mob mob = event.getEntity();
        if (mob.getType() != EntityType.ZOMBIE || event.getSpawnType() != MobSpawnType.NATURAL
            || event.getResult() != MobSpawnEvent.PositionCheck.Result.DEFAULT) {
            return;
        }
        State s = state;
        if (!s.enabled || s.chance <= 0) {
            return;
        }
        ServerLevelAccessor level = event.getLevel();
        if (!level.getLevel().isDay() || level.getDifficulty() == Difficulty.PEACEFUL || !lightAllows(s, level, mob.blockPosition())) {
            return;
        }
        if (!mob.checkSpawnObstruction(level)) {
            return; // no liquid or entity in the way; vanilla's spawner checks the blocks
        }
        event.setResult(MobSpawnEvent.PositionCheck.Result.SUCCEED);
        if (s.debugLog) {
            LOGGER.info("[daytimeZombies] check 2 accepted a zombie at {}", mob.blockPosition());
        }
    }

    private static boolean lightAllows(State s, ServerLevelAccessor level, BlockPos pos) {
        return s.allowInLitAreas || level.getBrightness(LightLayer.BLOCK, pos) <= MAX_BLOCK_LIGHT_UNLIT;
    }

    private DaytimeZombies() {}
}
