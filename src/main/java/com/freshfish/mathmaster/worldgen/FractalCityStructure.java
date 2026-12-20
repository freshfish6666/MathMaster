package com.freshfish.mathmaster.worldgen;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.block.FractalCurtainBlock;
import com.freshfish.mathmaster.block.entity.FractalCurtainBlockEntity;
import com.freshfish.mathmaster.init.ModBlocks;
import com.freshfish.mathmaster.init.ModStructures;
import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

public final class FractalCityStructure extends Structure {
    public static final MapCodec<FractalCityStructure> CODEC = simpleCodec(FractalCityStructure::new);
    private static final int RADIUS = FractalCityLayout.DISTRICT_CHUNKS / 2;
    private static final int LAST_TILE = FractalCityLayout.DISTRICT_CHUNKS - 1;
    private static final int DISTRICT_EDGE = FractalCityLayout.DISTRICT_CHUNKS * 16 - 1;
    private static final int BRIDGE_Y = FractalCityLayout.TEMPLATE_Y + 28;
    private static final String PUBLIC_DISTRICTS = "fractal_city/v4/";
    private static final String RESIDENTIAL_DISTRICTS = "fractal_city/v5/";

    private FractalCityStructure(StructureSettings settings) { super(settings); }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        var chunk = context.chunkPos();
        String family = FractalCityLayout.district(chunk);
        if (family == null) return Optional.empty();
        var manager = context.structureTemplateManager();
        String templates = districtTemplates(family);
        var origin = new BlockPos((chunk.x - RADIUS) * 16, FractalCityLayout.TEMPLATE_Y, (chunk.z - RADIUS) * 16);
        var pieces = new ArrayList<Tile>(FractalCityLayout.DISTRICT_CHUNKS * FractalCityLayout.DISTRICT_CHUNKS);
        for (int z = 0; z <= LAST_TILE; z++) {
            for (int x = 0; x <= LAST_TILE; x++) {
                var templateId = ResourceLocation.fromNamespaceAndPath(MathMaster.MODID,
                        templates + x + "_" + z);
                if (manager.get(templateId).isEmpty()) return Optional.empty();
                // Public connections have fixed sides and cannot rotate independently.
                pieces.add(new Tile(manager, templateId, Rotation.NONE, origin.offset(x * 16, 0, z * 16)));
            }
        }
        for (var shop : FractalCityShops.inDistrict(context.seed(), FractalCityLayout.cityOrigin(chunk), origin)) {
            if (manager.get(shop.building()).isEmpty() || manager.get(shop.path()).isEmpty()) {
                MathMaster.LOGGER.warn("Missing template for fractal city shop {}", shop.building());
                continue;
            }
            pieces.add(new Tile(manager, shop.path(), Rotation.NONE, shop.pathAnchor()));
            pieces.add(new Tile(manager, shop.building(), shop.rotation(), shop.buildingAnchor()));
        }
        var site = new BlockPos(chunk.getMiddleBlockX(), FractalCityLayout.STREET_Y, chunk.getMiddleBlockZ());
        return Optional.of(new GenerationStub(site, builder -> pieces.forEach(builder::addPiece)));
    }

    static String districtTemplates(String family) {
        String root = family.equals("courtyard") || family.equals("inverted") ? RESIDENTIAL_DISTRICTS : PUBLIC_DISTRICTS;
        return root + family + "/";
    }

    @Override
    public void afterPlace(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator,
                           RandomSource random, BoundingBox bounds, ChunkPos chunkPos, PiecesContainer pieces) {
        if (!(pieces.pieces().getFirst() instanceof Tile first) || !first.hasSharedBridgePorts()) return;
        BlockPos origin = first.templateAnchor();
        var start = new ChunkPos(origin.offset(RADIUS * 16, 0, RADIUS * 16));
        String family = FractalCityLayout.district(start);
        if (family == null) return;
        for (Port port : ports(family)) {
            for (int offset = -2; offset <= 2; offset++) {
                BlockPos feet = port.at(origin, offset);
                if (!bounds.isInside(feet) || !canOpenBridge(level, start, port.direction(), feet)) continue;
                level.setBlock(feet, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                level.setBlock(feet.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    private boolean canOpenBridge(WorldGenLevel level, ChunkPos start, Direction direction, BlockPos feet) {
        int neighborX = start.x + direction.getStepX() * FractalCityLayout.DISTRICT_CHUNKS;
        int neighborZ = start.z + direction.getStepZ() * FractalCityLayout.DISTRICT_CHUNKS;
        // The FEATURES step already has STRUCTURE_STARTS within eight chunks. Read the
        // actual neighboring start without generating or modifying the adjacent chunk.
        var neighbor = level.getChunk(neighborX, neighborZ, ChunkStatus.STRUCTURE_STARTS, false);
        if (neighbor == null) return false;
        var neighborStart = neighbor.getStartForStructure(this);
        if (neighborStart == null || !neighborStart.isValid()
                || !(neighborStart.getPieces().getFirst() instanceof Tile tile) || !tile.hasSharedBridgePorts()) return false;

        var opposite = feet.relative(direction);
        var edge = new ChunkPos(opposite);
        var existing = level.getChunk(edge.x, edge.z, ChunkStatus.CARVERS, false);
        // An already decorated edge may predate its newer structure start, for example
        // when structures had been disabled. Keep the guard if that edge never got its deck.
        return existing != null && (!existing.getPersistedStatus().isOrAfter(ChunkStatus.FEATURES)
                || existing.getBlockState(opposite.below()).is(Blocks.POLISHED_ANDESITE));
    }

    private static List<Port> ports(String district) {
        return switch (district) {
            case "workshop" -> List.of(new Port(Direction.EAST, 56), new Port(Direction.SOUTH, 56));
            case "station" -> List.of(new Port(Direction.WEST, 56), new Port(Direction.SOUTH, 56));
            case "courtyard" -> List.of(new Port(Direction.NORTH, 56), new Port(Direction.EAST, 49));
            case "inverted" -> List.of(new Port(Direction.NORTH, 56), new Port(Direction.WEST, 49));
            default -> List.of();
        };
    }

    private record Port(Direction direction, int center) {
        BlockPos at(BlockPos origin, int offset) {
            int edge = direction.getAxisDirection() == Direction.AxisDirection.POSITIVE ? DISTRICT_EDGE : 0;
            int along = center + offset;
            return direction.getAxis() == Direction.Axis.X
                    ? origin.offset(edge, BRIDGE_Y - origin.getY(), along)
                    : origin.offset(along, BRIDGE_Y - origin.getY(), edge);
        }
    }

    @Override public StructureType<?> type() { return ModStructures.FRACTAL_CITY.get(); }

    public static final class Tile extends TemplateStructurePiece {
        private Tile(StructureTemplateManager manager, ResourceLocation id, Rotation rotation, BlockPos anchor) {
            super(ModStructures.FRACTAL_CITY_TILE.get(), 0, manager, id, id.toString(), settings(rotation), anchor);
        }

        public Tile(StructurePieceSerializationContext context, CompoundTag tag) {
            super(ModStructures.FRACTAL_CITY_TILE.get(), tag, context.structureTemplateManager(),
                    id -> settings(Rotation.valueOf(tag.getString("Rot"))));
        }

        private boolean hasSharedBridgePorts() {
            return templateName.startsWith(MathMaster.MODID + ":" + PUBLIC_DISTRICTS)
                    || templateName.startsWith(MathMaster.MODID + ":" + RESIDENTIAL_DISTRICTS);
        }

        private BlockPos templateAnchor() {
            return templatePosition;
        }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator,
                                RandomSource random, BoundingBox box, ChunkPos chunk, BlockPos pivot) {
            super.postProcess(level, structures, generator, random, box, chunk, pivot);
            FractalCityRewards.bind(level, templateName, template, templatePosition, placeSettings.copy().setBoundingBox(box));
        }

        private static StructurePlaceSettings settings(Rotation rotation) {
            return new StructurePlaceSettings().setRotation(rotation).setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING)
                    .addProcessor(BlockIgnoreProcessor.STRUCTURE_BLOCK).setIgnoreEntities(true);
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            super.addAdditionalSaveData(context, tag);
            tag.putString("Rot", getRotation().name());
        }

        @Override
        protected void handleDataMarker(String name, BlockPos pos, ServerLevelAccessor level, RandomSource random, BoundingBox box) {
            String[] fields = name.split(" ");
            if (!box.isInside(pos) || fields.length != 8 || !fields[0].equals("curtain")) return;
            var direction = Direction.byName(fields[1]);
            if (direction == null || !direction.getAxis().isHorizontal()) return;
            BlockPos origin;
            BlockPos target;
            try {
                origin = markerOffset(fields, 2, pos);
                target = markerOffset(fields, 5, pos);
            } catch (NumberFormatException invalid) {
                return;
            }
            var shutter = ModBlocks.FRACTAL_CURTAIN.get().defaultBlockState()
                    .setValue(FractalCurtainBlock.FACING, getRotation().rotate(direction));
            level.setBlock(pos, shutter, Block.UPDATE_CLIENTS);
            if (level.getBlockEntity(pos) instanceof FractalCurtainBlockEntity curtain) curtain.link(origin, target);
        }

        private BlockPos markerOffset(String[] fields, int first, BlockPos pos) {
            var offset = new BlockPos(Integer.parseInt(fields[first]), Integer.parseInt(fields[first + 1]),
                    Integer.parseInt(fields[first + 2]));
            return pos.offset(StructureTemplate.transform(offset, Mirror.NONE, getRotation(), BlockPos.ZERO));
        }
    }
}
