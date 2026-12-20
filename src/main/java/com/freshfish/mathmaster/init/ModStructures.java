package com.freshfish.mathmaster.init;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.worldgen.UnfinishedNetherGatewayStructure;
import com.freshfish.mathmaster.worldgen.GeometrySanctuaryStructure;
import com.freshfish.mathmaster.worldgen.GeometrySanctuaryPoolElement;
import com.freshfish.mathmaster.worldgen.SubstitutionScaffoldStructure;
import com.freshfish.mathmaster.worldgen.CorruptedSkyIslandStructure;
import com.freshfish.mathmaster.worldgen.FractalCityStructure;
import com.freshfish.mathmaster.worldgen.ReturningCourtStructure;
import com.freshfish.mathmaster.worldgen.ZeroWellStructure;
import com.freshfish.mathmaster.worldgen.WastelandRuinStructure;
import com.freshfish.mathmaster.worldgen.CollatzTreehouseStructure;
import com.freshfish.mathmaster.worldgen.HallStructureRewards;
import com.freshfish.mathmaster.worldgen.MathematicsHallStructure;
import com.freshfish.mathmaster.worldgen.SkyIslandRewards;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElementType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModStructures {
    public static final DeferredRegister<StructureType<?>> STRUCTURE_TYPES =
            DeferredRegister.create(Registries.STRUCTURE_TYPE, MathMaster.MODID);
    public static final DeferredHolder<StructureType<?>, StructureType<UnfinishedNetherGatewayStructure>>
            UNFINISHED_NETHER_GATEWAY = STRUCTURE_TYPES.register("unfinished_nether_gateway",
                    () -> () -> UnfinishedNetherGatewayStructure.CODEC);
    public static final DeferredHolder<StructureType<?>, StructureType<GeometrySanctuaryStructure>>
            GEOMETRY_SANCTUARY = STRUCTURE_TYPES.register("geometry_sanctuary", () -> () -> GeometrySanctuaryStructure.CODEC);
    public static final DeferredHolder<StructureType<?>, StructureType<SubstitutionScaffoldStructure>>
            SUBSTITUTION_SCAFFOLD = STRUCTURE_TYPES.register("substitution_scaffold", () -> () -> SubstitutionScaffoldStructure.CODEC);
    public static final DeferredHolder<StructureType<?>, StructureType<CorruptedSkyIslandStructure>>
            CORRUPTED_SKY_ISLAND = STRUCTURE_TYPES.register("digitally_corrupted_sky_island", () -> () -> CorruptedSkyIslandStructure.CODEC);
    public static final DeferredHolder<StructureType<?>, StructureType<MathematicsHallStructure>>
            MATHEMATICS_HALL = STRUCTURE_TYPES.register("mathematics_hall", () -> () -> MathematicsHallStructure.CODEC);
    public static final DeferredHolder<StructureType<?>, StructureType<FractalCityStructure>>
            FRACTAL_CITY = STRUCTURE_TYPES.register("fractal_city", () -> () -> FractalCityStructure.CODEC);
    public static final DeferredHolder<StructureType<?>, StructureType<ReturningCourtStructure>>
            RETURNING_COURT = STRUCTURE_TYPES.register("returning_court", () -> () -> ReturningCourtStructure.CODEC);
    public static final DeferredHolder<StructureType<?>, StructureType<ZeroWellStructure>>
            ZERO_WELL = STRUCTURE_TYPES.register("zero_well", () -> () -> ZeroWellStructure.CODEC);
    public static final DeferredHolder<StructureType<?>, StructureType<WastelandRuinStructure>>
            WASTELAND_RUIN = STRUCTURE_TYPES.register("wasteland_ruin", () -> () -> WastelandRuinStructure.CODEC);
    public static final DeferredHolder<StructureType<?>, StructureType<CollatzTreehouseStructure>>
            COLLATZ_TREEHOUSE = STRUCTURE_TYPES.register("collatz_treehouse", () -> () -> CollatzTreehouseStructure.CODEC);
    public static final DeferredRegister<StructurePieceType> PIECE_TYPES =
            DeferredRegister.create(Registries.STRUCTURE_PIECE, MathMaster.MODID);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> FRACTAL_CITY_TILE =
            PIECE_TYPES.register("fractal_city_tile", () -> FractalCityStructure.Tile::new);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> RETURNING_COURT_TILE =
            PIECE_TYPES.register("returning_court_tile", () -> ReturningCourtStructure.Tile::new);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> ZERO_WELL_TILE =
            PIECE_TYPES.register("zero_well_tile", () -> ZeroWellStructure.Tile::new);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> WASTELAND_RUIN_PIECE =
            PIECE_TYPES.register("wasteland_ruin", () -> WastelandRuinStructure.Piece::new);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> COLLATZ_TREEHOUSE_TILE =
            PIECE_TYPES.register("collatz_treehouse_tile", () -> CollatzTreehouseStructure.Tile::new);
    public static final DeferredRegister<StructureProcessorType<?>> PROCESSOR_TYPES =
            DeferredRegister.create(Registries.STRUCTURE_PROCESSOR, MathMaster.MODID);
    public static final DeferredHolder<StructureProcessorType<?>, StructureProcessorType<SkyIslandRewards>>
            SKY_ISLAND_REWARDS = PROCESSOR_TYPES.register("sky_island_rewards", () -> () -> SkyIslandRewards.CODEC);
    public static final DeferredHolder<StructureProcessorType<?>, StructureProcessorType<HallStructureRewards>>
            HALL_STRUCTURE_REWARDS = PROCESSOR_TYPES.register("hall_structure_rewards", () -> () -> HallStructureRewards.CODEC);
    public static final DeferredRegister<StructurePoolElementType<?>> POOL_ELEMENT_TYPES =
            DeferredRegister.create(Registries.STRUCTURE_POOL_ELEMENT, MathMaster.MODID);
    public static final DeferredHolder<StructurePoolElementType<?>, StructurePoolElementType<GeometrySanctuaryPoolElement>>
            GEOMETRY_SANCTUARY_ELEMENT = POOL_ELEMENT_TYPES.register("geometry_sanctuary_pool_element",
                    () -> () -> GeometrySanctuaryPoolElement.CODEC);

    private ModStructures() {}
}
