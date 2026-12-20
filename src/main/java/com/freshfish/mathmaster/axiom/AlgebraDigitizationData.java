package com.freshfish.mathmaster.axiom;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.common.util.INBTSerializable;

/** Loaded-player time only; independent of digital pollution potion effects. */
public final class AlgebraDigitizationData implements INBTSerializable<CompoundTag> {
    public static final int DURATION = 200;
    private int remaining, fee;
    public boolean active() { return remaining > 0; }
    public int remaining() { return remaining; }
    public void begin(int fee) { if (!active()) { remaining = DURATION; this.fee = Math.clamp(fee, 0, 3); } }
    /** Clear before the caller applies pollution, so lethal/reentrant callbacks cannot charge twice. */
    public int tick() { if (remaining <= 0 || --remaining > 0) return -1; int cost = fee; clear(); return cost; }
    public void clear() { remaining = fee = 0; }
    @Override public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        var tag = new CompoundTag(); tag.putInt("remaining", remaining); tag.putInt("fee", fee); return tag;
    }
    @Override public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        remaining = Math.clamp(tag.getInt("remaining"), 0, DURATION);
        fee = remaining > 0 ? Math.clamp(tag.getInt("fee"), 0, 3) : 0;
    }
}
