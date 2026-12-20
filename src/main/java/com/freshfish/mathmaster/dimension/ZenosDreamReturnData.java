package com.freshfish.mathmaster.dimension;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.INBTSerializable;

/** Private player return point; deliberately not copied on death or sent to clients. */
public final class ZenosDreamReturnData implements INBTSerializable<CompoundTag> {
    private Point point;
    public Point point() { return point; }
    public void set(Point value) { point = value; }
    public void clear() { point = null; }

    public record Point(ResourceLocation dimension, double x, double y, double z, float yaw, float pitch) {
        public static Point capture(ServerPlayer player) {
            return new Point(player.level().dimension().location(), player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
        }
        private boolean valid() {
            return dimension != null && !dimension.equals(ZenosDream.ID)
                    && Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z)
                    && Math.abs(x) <= 30_000_000 && Math.abs(y) <= 30_000_000 && Math.abs(z) <= 30_000_000
                    && Float.isFinite(yaw) && Float.isFinite(pitch);
        }
    }
    @Override public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        if (point != null && point.valid()) {
            tag.putString("dimension", point.dimension().toString());
            tag.putDouble("x", point.x()); tag.putDouble("y", point.y()); tag.putDouble("z", point.z());
            tag.putFloat("yaw", point.yaw()); tag.putFloat("pitch", point.pitch());
        }
        return tag;
    }
    @Override public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        point = null;
        if (!tag.contains("dimension", Tag.TAG_STRING)) return;
        for (String key : new String[]{"x", "y", "z", "yaw", "pitch"}) if (!tag.contains(key, Tag.TAG_ANY_NUMERIC)) return;
        var candidate = new Point(ResourceLocation.tryParse(tag.getString("dimension")), tag.getDouble("x"), tag.getDouble("y"),
                tag.getDouble("z"), tag.getFloat("yaw"), tag.getFloat("pitch"));
        if (candidate.valid()) point = candidate;
    }
}
