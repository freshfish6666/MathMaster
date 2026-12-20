package com.freshfish.mathmaster.mixin.client;

import com.freshfish.mathmaster.client.CityHuskCinematic;
import com.freshfish.mathmaster.client.CourtCinematic;
import com.freshfish.mathmaster.client.FourSoulView;
import com.freshfish.mathmaster.client.MirrorInfluence;
import com.freshfish.mathmaster.client.PhotoMotionClient;
import com.freshfish.mathmaster.event.PhotoAbility;
import com.freshfish.mathmaster.client.ZenithSky;
import com.freshfish.mathmaster.dimension.MirrorMeal;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
abstract class FourSoulPlayerMixin implements MirrorMeal.Local, PhotoAbility.Local {
    @Shadow private int autoJumpTime;

    @Inject(method = "aiStep", at = @At("HEAD"))
    private void mathmaster$clearQueuedJump(CallbackInfo ci) {
        if (FourSoulView.controlled() || CourtCinematic.active() || CityHuskCinematic.active() || MirrorInfluence.locked()
                || PhotoMotionClient.suppressJump()) autoJumpTime = 0;
    }

    @Override public double mathmaster$mirrorAge() { return ZenithSky.mirrorAge(0); }
    @Override public boolean mathmaster$photoDash() { return PhotoMotionClient.dashing(); }
}
