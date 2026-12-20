package com.freshfish.mathmaster.mixin;

import com.freshfish.mathmaster.dimension.DimensionViewDistance;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerList.class)
public abstract class DimensionViewRefreshMixin {
    @Shadow @Final private MinecraftServer server;

    @Inject(method = "setViewDistance", at = @At("TAIL"))
    private void mathmaster$syncLimitedLevels(int distance, CallbackInfo ci) {
        // Replace the global radius broadcast with each limited dimension's radius.
        DimensionViewDistance.syncLimitedLevels(server);
    }
}
