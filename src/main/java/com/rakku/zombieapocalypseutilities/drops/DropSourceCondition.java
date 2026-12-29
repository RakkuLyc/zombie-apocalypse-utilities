package com.rakku.zombieapocalypseutilities.drops;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;
import net.minecraft.world.phys.Vec3;

/**
 * Loot condition {@code zombieapocalypseutilities:drop_source}, put on every pool of the module E tables. It is true when
 * the zombie died in {@code dimension}, {@link ZombieDrops#isActive} says the drops of {@code mob} are on there (module
 * switch, {@code dropSources}, {@code dropDimensions}, module B replacing the mob), and the structure rules hold:
 * {@code inside} (if present) must contain the death position, and none of the {@code outside} structures may. Inside a
 * structure with its own monster list vanilla uses that list instead of the biome's, so the structure pools carry
 * {@code inside} and the biome pools carry {@code outside}. It reads cached state, then asks the structure manager only
 * when a structure rule exists.
 */
public record DropSourceCondition(ResourceLocation mob, ResourceKey<Level> dimension, Optional<StructureSpec> inside,
                                  List<StructureSpec> outside) implements LootItemCondition {

    /** The two ways vanilla tests "is this position in the structure" for monster lists (the structure's {@code bounding_box}). */
    public enum Box implements StringRepresentable {
        PIECE("piece"), FULL("full");

        public static final Codec<Box> CODEC = StringRepresentable.fromEnum(Box::values);
        private final String id;

        Box(String id) {
            this.id = id;
        }

        @Override
        public String getSerializedName() {
            return id;
        }
    }

    /** A structure and how its box is tested; the same two tests as {@code ChunkGenerator#getMobsAt}. */
    public record StructureSpec(ResourceLocation structure, Box box) {
        public static final Codec<StructureSpec> CODEC = com.mojang.serialization.codecs.RecordCodecBuilder.create(instance -> instance.group(
            ResourceLocation.CODEC.fieldOf("structure").forGetter(StructureSpec::structure),
            Box.CODEC.fieldOf("box").forGetter(StructureSpec::box)
        ).apply(instance, StructureSpec::new));
    }

    public static final MapCodec<DropSourceCondition> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
        ResourceLocation.CODEC.fieldOf("mob").forGetter(DropSourceCondition::mob),
        ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(DropSourceCondition::dimension),
        StructureSpec.CODEC.optionalFieldOf("inside").forGetter(DropSourceCondition::inside),
        StructureSpec.CODEC.listOf().optionalFieldOf("outside", List.of()).forGetter(DropSourceCondition::outside)
    ).apply(instance, DropSourceCondition::new));

    public static final LootItemConditionType TYPE = new LootItemConditionType(CODEC);

    @Override
    public LootItemConditionType getType() {
        return TYPE;
    }

    @Override
    public boolean test(LootContext context) {
        ServerLevel level = context.getLevel();
        if (level.dimension() != dimension) {
            return false;
        }
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(mob).orElse(null);
        if (type == null || !ZombieDrops.isActive(type, dimension.location())) {
            return false;
        }
        if (!inside.isEmpty() || !outside.isEmpty()) {
            Vec3 origin = context.getParamOrNull(LootContextParams.ORIGIN);
            if (origin == null) {
                if (inside.isPresent()) {
                    return false; // no position: cannot be inside anything
                }
            } else {
                BlockPos pos = BlockPos.containing(origin);
                if (inside.isPresent() && !isIn(level, pos, inside.get())) {
                    return false;
                }
                for (StructureSpec spec : outside) {
                    if (isIn(level, pos, spec)) {
                        return false;
                    }
                }
            }
        }
        ZombieDrops.logRoll(type, dimension.location());
        return true;
    }

    /** Whether {@code pos} is in the structure, tested as vanilla does for monster lists (piece or whole bounding box). */
    public static boolean isIn(ServerLevel level, BlockPos pos, StructureSpec spec) {
        Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(spec.structure());
        if (structure == null) {
            return false;
        }
        StructureManager manager = level.structureManager();
        LongSet references = manager.getAllStructuresAt(pos).get(structure);
        if (references == null || references.isEmpty()) {
            return false;
        }
        boolean[] found = {false};
        manager.fillStartsForStructure(structure, references, start -> {
            if (!found[0] && (spec.box() == Box.PIECE ? manager.structureHasPieceAt(pos, start) : start.getBoundingBox().isInside(pos))) {
                found[0] = true;
            }
        });
        return found[0];
    }
}
