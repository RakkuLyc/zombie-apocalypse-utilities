package com.rakku.zombieapocalypseutilities.gametest;

import com.rakku.zombieapocalypseutilities.ZombieApocalypseUtilities;
import com.rakku.zombieapocalypseutilities.core.ZauConfig;
import com.rakku.zombieapocalypseutilities.sun.SunImmunity;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Module C GameTests. A "never catches fire" test passes trivially at night or under a roof, so every test that
 * expects no fire also runs a positive control (an unprotected sun-sensitive mob that must burn) in the same setup.
 *
 * <p>Tests of one batch run at the same time and share the static {@link SunImmunity} state, so a test that changes
 * the state has its own batch, restored afterwards.
 */
@GameTestHolder(ZombieApocalypseUtilities.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SunImmunityGameTests {
    private static final String EMPTY = "empty";
    private static final String PROTECTED = "sunProtected";
    private static final String DISABLED = "sunDisabled";
    /** Long enough: at noon a sun-sensitive mob ignites with about 4% chance per tick. */
    private static final int WINDOW = 300;
    /**
     * For the test that waits for helmet wear: each burning check adds 0 or 1 damage, so about 2% per tick at noon. No wear
     * in 1200 ticks has a chance of the order of 1e-10, against about 0.2% in {@link #WINDOW}.
     */
    private static final int WEAR_TIMEOUT = 1200;

    @BeforeBatch(batch = PROTECTED)
    public static void beforeProtected(ServerLevel level) {
        SunImmunity.rebuild(); // the real path: config -> protected set
        noon(level);
    }

    @BeforeBatch(batch = DISABLED)
    public static void beforeDisabled(ServerLevel level) {
        SunImmunity.publish(false, Set.of(EntityType.ZOMBIE));
        noon(level);
    }

    @AfterBatch(batch = DISABLED)
    public static void afterDisabled(ServerLevel level) {
        SunImmunity.rebuild();
    }

    private static void noon(ServerLevel level) {
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
        level.setDayTime(6000);
        level.setWeatherParameters(24000, 0, false, false);
    }

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
            }
        }
    }

    @GameTest(template = EMPTY, batch = PROTECTED, timeoutTicks = WINDOW + 40)
    public static void protectedZombieNeverBurnsButUnprotectedPhantomDoes(GameTestHelper helper) {
        floor(helper);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 1, 1);
        Mob control = helper.spawnWithNoFreeWill(EntityType.PHANTOM, 1, 1, 2);
        AtomicBoolean zombieBurned = new AtomicBoolean();
        AtomicBoolean controlBurned = new AtomicBoolean();
        helper.onEachTick(() -> {
            zombieBurned.set(zombieBurned.get() || zombie.isOnFire());
            controlBurned.set(controlBurned.get() || control.isOnFire());
        });
        helper.runAtTickTime(WINDOW, () -> {
            helper.assertTrue(controlBurned.get(), "control phantom never burned: the test setup is not sunny enough, so the result means nothing");
            helper.assertFalse(zombieBurned.get(), "the protected zombie caught fire in the sun");
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY, batch = PROTECTED, timeoutTicks = WINDOW + 40)
    public static void protectedZombieKeepsItsHelmetIntact(GameTestHelper helper) {
        floor(helper);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 1, 1);
        ItemStack helmet = new ItemStack(Items.IRON_HELMET);
        zombie.setItemSlot(EquipmentSlot.HEAD, helmet);
        Mob control = helper.spawnWithNoFreeWill(EntityType.PHANTOM, 1, 1, 2);
        AtomicBoolean controlBurned = new AtomicBoolean();
        helper.onEachTick(() -> controlBurned.set(controlBurned.get() || control.isOnFire()));
        helper.runAtTickTime(WINDOW, () -> {
            helper.assertTrue(controlBurned.get(), "control phantom never burned: the sun is not shining in this test");
            helper.assertTrue(helmet.getDamageValue() == 0, "the sun wore the protected zombie's helmet: damage " + helmet.getDamageValue());
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY, batch = PROTECTED, timeoutTicks = 100)
    public static void protectedZombieStillBurnsFromOtherFire(GameTestHelper helper) {
        floor(helper);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 1, 1);
        zombie.igniteForSeconds(8.0F);
        helper.runAtTickTime(60, () -> {
            helper.assertTrue(zombie.isOnFire(), "fire from another source was put out (this is what Mob Sunscreen did)");
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY, batch = PROTECTED)
    public static void defaultListProtectsEveryListedTypeAndNothingElse(GameTestHelper helper) {
        for (String id : ZauConfig.DEFAULT_SUN_IMMUNE_MOBS) {
            EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(id));
            Mob mob = (Mob) type.create(helper.getLevel());
            helper.assertTrue(mob != null && SunImmunity.isProtected(mob), id + " is in the default list but is not protected");
        }
        for (EntityType<?> type : java.util.List.of(EntityType.HUSK, EntityType.CREEPER, EntityType.SPIDER, EntityType.PHANTOM)) {
            Mob mob = (Mob) type.create(helper.getLevel());
            helper.assertFalse(SunImmunity.isProtected(mob), type + " should not be protected by default");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = DISABLED, timeoutTicks = WEAR_TIMEOUT)
    public static void moduleSwitchedOffRestoresVanillaSunBehavior(GameTestHelper helper) {
        floor(helper);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 1, 1);
        ItemStack helmet = new ItemStack(Items.IRON_HELMET);
        zombie.setItemSlot(EquipmentSlot.HEAD, helmet);
        // wait for the wear instead of looking once after a fixed time: it is random, and a fixed window failed now and then
        helper.succeedWhen(() -> {
            BlockPos head = BlockPos.containing(zombie.getX(), zombie.getEyeY(), zombie.getZ());
            helper.assertTrue(helmet.getDamageValue() > 0, "with the module off the sun should wear the helmet like vanilla, but damage is 0"
                + " (day " + helper.getLevel().isDay() + ", sees sky " + helper.getLevel().canSeeSky(head)
                + ", light " + zombie.getLightLevelDependentMagicValue() + ", zombie ticks " + zombie.tickCount + ", alive " + zombie.isAlive() + ")");
        });
    }

    private SunImmunityGameTests() {}
}
