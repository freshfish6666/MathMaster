package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.entity.FairyFlowerMusicBox;
import com.freshfish.mathmaster.entity.FairyValleyFlower;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public final class FairyFlowerMusicBoxRenderer extends EntityRenderer<FairyFlowerMusicBox> {
    public FairyFlowerMusicBoxRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = .36F;
    }

    @Override public ResourceLocation getTextureLocation(FairyFlowerMusicBox box) { return MusicBoxModel.WHITE; }

    @Override public boolean shouldRender(FairyFlowerMusicBox box, Frustum camera, double x, double y, double z) {
        if (super.shouldRender(box, camera, x, y, z)) return true;
        if (!box.isAlive() || box.distanceToSqr(x, y, z) > 48 * 48) return false;
        // Keep a connection crossing the screen even when the cabinet is just out of frame.
        for (int slot = -1; slot < 2; slot++) {
            var target = box.level().getEntity(slot < 0 ? box.ownerId() : box.linkId(slot));
            if (target != null && camera.isVisible(box.getBoundingBox().minmax(target.getBoundingBox()).inflate(1))) {
                return true;
            }
        }
        return false;
    }

    @Override public void render(FairyFlowerMusicBox box, float yaw, float partial, PoseStack poses,
                                 MultiBufferSource buffers, int light) {
        double beatAge = box.lastBeat() < 0 ? 20 : box.level().getGameTime() - box.lastBeat() + partial;
        float impulse = 1 - Mth.clamp((float) beatAge / 9, 0, 1);
        int overlay = OverlayTexture.pack(0, OverlayTexture.v(box.hurtTime > 0 || box.deathTime > 0));
        poses.pushPose();
        poses.mulPose(Axis.YP.rotationDegrees(-yaw));
        float size = 1 - .72F * Mth.clamp((box.deathTime + partial) / 20, 0, 1);
        poses.scale(size, size, size);
        MusicBoxModel.draw(poses, buffers, light, overlay, box.voice(), box.isAlive(), box.tickCount + partial, impulse);
        poses.popPose();

        if (box.isAlive()) {
            Vec3 eye = entityRenderDispatcher.camera.getPosition();
            Vec3 start = box.getPosition(partial).subtract(eye).add(0, .68, 0);
            // Each voice has a fixed seven-tick offset. A missed/late packet cannot renumber a note in flight.
            double ticks = box.level().getGameTime() + (double) partial - 7 * box.voice();
            if (box.level().getEntity(box.ownerId()) instanceof FairyValleyFlower flower && flower.isAlive()) {
                MusicSequences.link(buffers, start, endpoint(flower, partial, eye), box.voice(), 0xB7EFB1, ticks, beatAge);
            }
            for (int slot = 0; slot < 2; slot++) {
                if (box.level().getEntity(box.linkId(slot)) instanceof LivingEntity target && target.isAlive()) {
                    int color = target instanceof Player ? 0xE794FA : 0x87CCFC;
                    MusicSequences.link(buffers, start, endpoint(target, partial, eye), box.voice(), color, ticks, beatAge);
                }
            }
        }
        super.render(box, yaw, partial, poses, buffers, light);
    }

    private static Vec3 endpoint(LivingEntity target, float partial, Vec3 eye) {
        return target.getPosition(partial).subtract(eye).add(0, target.getBbHeight() * .62, 0);
    }
}
