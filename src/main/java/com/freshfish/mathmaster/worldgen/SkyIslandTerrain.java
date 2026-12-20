package com.freshfish.mathmaster.worldgen;

import java.util.ArrayList;
import java.util.OptionalInt;
import java.util.function.IntBinaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/** Generator-only height queries; no neighboring chunks are requested during world generation. */
public final class SkyIslandTerrain {
    public static final int CLEARANCE = 10, OUTER_RADIUS = 1024;
    private SkyIslandTerrain() {}

    public static BoundingBox solidBounds(StructureTemplate template, Rotation rotation) {
        var nbt = template.save(new CompoundTag());
        var palette = nbt.getList("palette", Tag.TAG_COMPOUND);
        var blocks = nbt.getList("blocks", Tag.TAG_COMPOUND);
        var positions = new ArrayList<BlockPos>();
        for (int i = 0; i < blocks.size(); i++) {
            var block = blocks.getCompound(i);
            String name = palette.getCompound(block.getInt("state")).getString("Name");
            if (name.equals("minecraft:air") || name.equals("minecraft:cave_air")
                    || name.equals("minecraft:void_air") || name.equals("minecraft:structure_void")) continue;
            var pos = block.getList("pos", Tag.TAG_INT);
            positions.add(StructureTemplate.transform(new BlockPos(pos.getInt(0), pos.getInt(1), pos.getInt(2)),
                    Mirror.NONE, rotation, BlockPos.ZERO));
        }
        return BoundingBox.encapsulatingPositions(positions).orElseThrow(() -> new IllegalArgumentException("Empty sky island"));
    }

    public static boolean outsideCenter(BoundingBox footprint) {
        long x = Math.max(footprint.minX(), Math.min(0, footprint.maxX()));
        long z = Math.max(footprint.minZ(), Math.min(0, footprint.maxZ()));
        return x * x + z * z > (long) OUTER_RADIUS * OUTER_RADIUS;
    }

    public static OptionalInt originY(BoundingBox footprint, int localBottom, int templateHeight,
                                      int minBuildHeight, int maxBuildHeight, IntBinaryOperator groundY) {
        int highest = minBuildHeight - 1;
        for (int x = footprint.minX(); x <= footprint.maxX(); x++)
            for (int z = footprint.minZ(); z <= footprint.maxZ(); z++)
                highest = Math.max(highest, groundY.applyAsInt(x, z));
        if (highest < 59) return OptionalInt.empty();
        int origin = highest + CLEARANCE - localBottom;
        return origin < minBuildHeight || origin + templateHeight > maxBuildHeight
                ? OptionalInt.empty() : OptionalInt.of(origin);
    }
}
