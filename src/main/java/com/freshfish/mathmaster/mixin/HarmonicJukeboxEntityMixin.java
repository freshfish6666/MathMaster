package com.freshfish.mathmaster.mixin;

import com.freshfish.mathmaster.block.HarmonicJukebox;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(JukeboxBlockEntity.class)
abstract class HarmonicJukeboxEntityMixin {
    @Inject(method = "loadAdditional", at = @At("TAIL"))
    private void mathmaster$restoreFourierPlayback(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo callback) {
        if (tag.contains(JukeboxBlockEntity.TICKS_SINCE_SONG_STARTED_TAG_ID, CompoundTag.TAG_LONG)) {
            var jukebox = (JukeboxBlockEntity) (Object) this;
            HarmonicJukebox.restore(jukebox, registries, tag.getLong(JukeboxBlockEntity.TICKS_SINCE_SONG_STARTED_TAG_ID));
        }
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private static void mathmaster$finishFourierPlayback(Level level, BlockPos pos, BlockState state,
                                                         JukeboxBlockEntity jukebox, CallbackInfo callback) {
        if (level instanceof ServerLevel server && HarmonicJukebox.finishIfReady(server, jukebox)) callback.cancel();
    }
}
