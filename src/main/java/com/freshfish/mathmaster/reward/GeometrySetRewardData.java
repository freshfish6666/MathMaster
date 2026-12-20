package com.freshfish.mathmaster.reward;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.common.util.INBTSerializable;

/** Two openings form one pair. State belongs to the opener, never to the traded bag. */
public final class GeometrySetRewardData implements INBTSerializable<CompoundTag> {
    private boolean secondInPair;
    private boolean prismGuaranteed;

    public boolean isPrismGuaranteed() { return secondInPair && prismGuaranteed; }

    public void recordOpening(boolean receivedPrism) {
        if (secondInPair) {
            secondInPair = false;
            prismGuaranteed = false;
        } else {
            secondInPair = true;
            prismGuaranteed = !receivedPrism;
        }
    }

    @Override public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("second_in_pair", secondInPair);
        tag.putBoolean("prism_guaranteed", prismGuaranteed);
        return tag;
    }

    @Override public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        secondInPair = tag.getBoolean("second_in_pair");
        prismGuaranteed = secondInPair && tag.getBoolean("prism_guaranteed");
    }
}
