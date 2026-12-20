package com.freshfish.mathmaster.mixin.client;

import com.freshfish.mathmaster.client.CityHuskCinematic;
import com.freshfish.mathmaster.client.GeodesicClientController;
import com.freshfish.mathmaster.client.FourClawView;
import com.freshfish.mathmaster.client.MirrorInfluence;
import com.freshfish.mathmaster.client.PhotoMotionClient;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
abstract class GeodesicTravelMixin {
    @Inject(method = "travel", at = @At("HEAD"), cancellable = true)
    private void mathmaster$geodesicTravel(Vec3 input, CallbackInfo callback) {
        Player player = (Player) (Object) this;
        if (CityHuskCinematic.hold(player) || FourClawView.holdLocalBody(player) || MirrorInfluence.hold(player)
                || GeodesicClientController.travel(player) || PhotoMotionClient.travel(player)) callback.cancel();
    }
}
