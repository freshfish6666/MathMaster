package com.freshfish.mathmaster.block.entity;

import com.freshfish.mathmaster.init.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class FractalCurtainBlockEntity extends BlockEntity {
    private Link link;

    public FractalCurtainBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FRACTAL_CURTAIN.get(), pos, state);
    }

    public Link link() { return link; }

    public void link(BlockPos origin, BlockPos target) {
        link = new Link(origin.immutable(), target.immutable());
        setChanged();
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        link = tag.contains("Origin", Tag.TAG_LONG) && tag.contains("Target", Tag.TAG_LONG)
                ? new Link(BlockPos.of(tag.getLong("Origin")), BlockPos.of(tag.getLong("Target"))) : null;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (link != null) {
            tag.putLong("Origin", link.origin().asLong());
            tag.putLong("Target", link.target().asLong());
        }
    }

    public record Link(BlockPos origin, BlockPos target) {}
}
