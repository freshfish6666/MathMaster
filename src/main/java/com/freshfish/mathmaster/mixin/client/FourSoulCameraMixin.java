package com.freshfish.mathmaster.mixin.client;

import com.freshfish.mathmaster.client.CourtCinematic;
import com.freshfish.mathmaster.client.FourSoulView;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
abstract class FourSoulCameraMixin {
    @Shadow private boolean detached;
    @Shadow protected abstract void setPosition(Vec3 position);
    @Shadow protected abstract void setRotation(float yaw, float pitch, float roll);

    @Inject(method = "setup", at = @At("RETURN"))
    private void mathmaster$separateCamera(BlockGetter level, Entity entity, boolean thirdPerson, boolean reverse,
                                          float partial, CallbackInfo ci) {
        Camera camera = (Camera) (Object) this;
        var view = FourSoulView.camera(camera, partial);
        if (view == null) {
            var shot = CourtCinematic.camera(camera, partial);
            if (shot == null) return;
            detached = true;
            setRotation(shot.yaw(), shot.pitch(), 0);
            setPosition(shot.position());
            return;
        }
        detached = thirdPerson || view.showBody();
        setRotation(view.yaw(), view.pitch(), view.roll());
        setPosition(view.position());
    }
}
