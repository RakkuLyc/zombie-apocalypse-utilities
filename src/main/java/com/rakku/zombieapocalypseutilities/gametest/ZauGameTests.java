package com.rakku.zombieapocalypseutilities.gametest;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.rakku.zombieapocalypseutilities.ZombieApocalypseUtilities;
import com.rakku.zombieapocalypseutilities.breaking.BlockBreaking;
import com.rakku.zombieapocalypseutilities.building.BlockBuilding;
import com.rakku.zombieapocalypseutilities.core.ZauConfig;
import com.rakku.zombieapocalypseutilities.core.ZauModule;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Stage 0 GameTests: the mod loads, the command exists and the defaults are as documented.
 * They only run in the `runGameTestServer` task (namespace enabled in build.gradle); nothing runs in a normal game.
 */
@GameTestHolder(ZombieApocalypseUtilities.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ZauGameTests {
    private static final String EMPTY = "empty";

    @GameTest(template = EMPTY)
    public static void zauInfoCommandIsRegistered(GameTestHelper helper) {
        var root = helper.getLevel().getServer().getCommands().getDispatcher().getRoot();
        helper.assertTrue(root.getChild("zau") != null, "command /zau is not registered");
        helper.assertTrue(root.getChild("zau").getChild("info") != null, "command /zau info is not registered");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void everyModuleIsEnabledByDefault(GameTestHelper helper) {
        for (ZauModule m : ZauModule.values()) {
            helper.assertTrue(ZauConfig.isEnabled(m), "module " + m.letter + " should default to enabled");
        }
        helper.succeed();
    }

    /**
     * The suite rereads run/config, so values left there by an older build or changed by hand would silently change what the
     * other tests run with. Delete run/config if this fails.
     */
    @GameTest(template = EMPTY)
    public static void theSuiteRunsOnTheDefaultConfiguration(GameTestHelper helper) {
        List<String> different = new ArrayList<>();
        collectChanged(ZauConfig.SPEC.getValues(), different);
        helper.assertTrue(different.isEmpty(), "run/config differs from the defaults (delete run/config): " + different);
        helper.succeed();
    }

    private static void collectChanged(UnmodifiableConfig values, List<String> different) {
        for (Object value : values.valueMap().values()) {
            if (value instanceof UnmodifiableConfig table) {
                collectChanged(table, different);
            } else if (value instanceof ModConfigSpec.ConfigValue<?> option && !option.get().equals(option.getDefault())) {
                different.add(String.join(".", option.getPath()) + " = " + option.get());
            }
        }
    }

    /** The tests of module D start from the defaults written in the code: they must be the ones a new config file gets. */
    @GameTest(template = EMPTY)
    public static void theCodeDefaultsOfModuleDAreTheConfigDefaults(GameTestHelper helper) {
        BlockBreaking.State b = BlockBreaking.State.defaults(Set.of());
        same(helper, "breakStartDay", b.startDay(), ZauConfig.BREAK_START_DAY.getDefault());
        same(helper, "damagePerHit", b.damagePerHit(), ZauConfig.DAMAGE_PER_HIT.getDefault());
        same(helper, "hardnessExponent", b.hardnessExponent(), ZauConfig.HARDNESS_EXPONENT.getDefault());
        same(helper, "lifeMultiplier", b.lifeMultiplier(), ZauConfig.LIFE_MULTIPLIER.getDefault());
        same(helper, "hitIntervalTicks", b.hitIntervalTicks(), ZauConfig.HIT_INTERVAL_TICKS.getDefault());
        same(helper, "stuckTicks", b.stuckTicks(), ZauConfig.STUCK_TICKS.getDefault());
        same(helper, "targetMemorySeconds", b.memoryTicks(), ZauConfig.TARGET_MEMORY_SECONDS.getDefault() * 20);
        same(helper, "damageExpirySeconds", b.expiryTicks(), ZauConfig.DAMAGE_EXPIRY_SECONDS.getDefault() * 20);
        same(helper, "maxHardness", b.maxHardness(), ZauConfig.MAX_HARDNESS.getDefault());
        same(helper, "respectMobGriefing", b.respectMobGriefing(), ZauConfig.RESPECT_MOB_GRIEFING.getDefault());
        same(helper, "dropItems", b.dropItems(), ZauConfig.DROP_BROKEN_BLOCKS.getDefault());
        same(helper, "breaking debugLog", b.debugLog(), ZauConfig.BREAKING_DEBUG_LOG.getDefault());
        // placedBlocks is left out on purpose: the code default is only the "*" entry, the config lists each dimension
        BlockBuilding.State s = BlockBuilding.State.defaults();
        same(helper, "buildStartDay", s.startDay(), ZauConfig.BUILD_START_DAY.getDefault());
        same(helper, "climb", s.climb(), ZauConfig.CLIMB.getDefault());
        same(helper, "bridge", s.bridge(), ZauConfig.BRIDGE.getDefault());
        same(helper, "cover", s.cover(), ZauConfig.COVER.getDefault());
        same(helper, "placedBlockLifetimeSeconds", s.lifetimeTicks(), ZauConfig.PLACED_BLOCK_LIFETIME_SECONDS.getDefault() * 20);
        same(helper, "maxBlocksPerMob", s.maxPerMob(), ZauConfig.MAX_BLOCKS_PER_MOB.getDefault());
        same(helper, "maxBlocksPerArea", s.maxPerArea(), ZauConfig.MAX_BLOCKS_PER_AREA.getDefault());
        same(helper, "areaRadius", s.areaRadius(), ZauConfig.AREA_RADIUS.getDefault());
        same(helper, "bridgeIntervalTicks", s.bridgeIntervalTicks(), ZauConfig.BRIDGE_INTERVAL_TICKS.getDefault());
        same(helper, "maxBridgeLength", s.maxBridgeLength(), ZauConfig.MAX_BRIDGE_LENGTH.getDefault());
        same(helper, "coverIntervalTicks", s.coverIntervalTicks(), ZauConfig.COVER_INTERVAL_TICKS.getDefault());
        helper.succeed();
    }

    private static void same(GameTestHelper helper, String key, Object inCode, Object inConfig) {
        helper.assertTrue(inCode.equals(inConfig), key + ": the code default is " + inCode + ", the config default is " + inConfig);
    }

    private ZauGameTests() {}
}
