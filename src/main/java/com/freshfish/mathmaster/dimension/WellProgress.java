package com.freshfish.mathmaster.dimension;

import com.freshfish.mathmaster.block.WellSocketBlock;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Shared per well. The other sockets can be in unloaded chunks. Keys are the inward-facing directions. */
public final class WellProgress extends SavedData {
    private static final Factory<WellProgress> FACTORY = new Factory<>(WellProgress::new, WellProgress::load);
    private final Map<BlockPos, EnumMap<Direction, WellProjection>> wells = new HashMap<>();

    public static WellProgress get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, "mathmaster_zero_wells");
    }

    public int count(BlockPos well) {
        var slots = wells.get(well);
        return slots == null ? 0 : slots.size();
    }

    public WellProjection projection(BlockPos well, Direction facing) {
        var slots = wells.get(well);
        return slots == null ? WellProjection.EMPTY : slots.getOrDefault(facing, WellProjection.EMPTY);
    }

    public enum Result { PROJECTED, DUPLICATE, OCCUPIED }

    public Result project(BlockPos well, Direction facing, WellProjection artifact) {
        if (!facing.getAxis().isHorizontal() || artifact == WellProjection.EMPTY) {
            throw new IllegalArgumentException("Expected an inward-facing socket and an artifact");
        }
        var slots = wells.computeIfAbsent(well.immutable(), key -> new EnumMap<>(Direction.class));
        if (slots.containsValue(artifact)) return Result.DUPLICATE;
        if (slots.containsKey(facing)) return Result.OCCUPIED;
        slots.put(facing, artifact);
        setDirty();
        return Result.PROJECTED;
    }

    static WellProgress load(CompoundTag tag, HolderLookup.Provider provider) {
        var data = new WellProgress();
        for (Tag entry : tag.getList("wells", Tag.TAG_COMPOUND)) {
            var nbt = (CompoundTag) entry;
            if (!nbt.contains("center", Tag.TAG_LONG)) continue;
            var slots = new EnumMap<Direction, WellProjection>(Direction.class);
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                var name = nbt.getString(facing.getSerializedName());
                var artifact = WellSocketBlock.PROJECTION.getValue(name).orElse(WellProjection.EMPTY);
                if (artifact != WellProjection.EMPTY && !slots.containsValue(artifact)) slots.put(facing, artifact);
            }
            if (!slots.isEmpty()) data.wells.putIfAbsent(BlockPos.of(nbt.getLong("center")), slots);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        var list = new ListTag();
        wells.forEach((well, slots) -> {
            var nbt = new CompoundTag();
            nbt.putLong("center", well.asLong());
            slots.forEach((facing, artifact) -> nbt.putString(facing.getSerializedName(), artifact.getSerializedName()));
            list.add(nbt);
        });
        tag.put("wells", list);
        return tag;
    }
}
