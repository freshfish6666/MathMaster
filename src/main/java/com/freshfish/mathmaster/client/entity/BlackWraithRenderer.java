package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.BlackWraith;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public final class BlackWraithRenderer extends EntityRenderer<BlackWraith> {
    private static final ResourceLocation SMOKE = ResourceLocation.fromNamespaceAndPath(
            MathMaster.MODID, "textures/entity/black_wraith/clouds.png");
    private static final ResourceLocation FISSURE = ResourceLocation.fromNamespaceAndPath(
            MathMaster.MODID, "textures/entity/black_wraith/face_fissure.png");
    // This layer blends low-alpha texels and still lets walls occlude the cloud.
    private static final RenderType CLOUD = RenderType.entityNoOutline(SMOKE);
    private static final RenderType FACE = RenderType.entityNoOutline(FISSURE);
    private static final float FACE_HEIGHT = 1.51F;
    private static final float FACE_DEPTH = .35F;
    private static final float FACE_WIDTH = .49F;
    private static final float FACE_LENGTH = .57F;
    // Each wisp has a world offset, width, height, peak opacity and atlas tile.
    private static final float[][] WISPS = {
            {0F, .77F, 0F, 1.84F, 1.73F, .96F, 0F},
            {-.27F, .88F, -.21F, 1.31F, 1.46F, .77F, 1F},
            {.25F, .76F, .22F, 1.45F, 1.43F, .83F, 2F},
            {.20F, 1.01F, -.24F, 1.18F, 1.23F, .75F, 3F},
            {-.19F, .68F, .28F, 1.40F, 1.38F, .76F, 2F},
            {-.25F, 1.02F, -.05F, 1.06F, .89F, .74F, 1F},
            {-.02F, 1.51F, -.02F, .90F, .86F, .95F, 0F},
            {.11F, 1.46F, .14F, .66F, .76F, .76F, 3F},
            {-.16F, 1.50F, -.10F, .66F, .70F, .75F, 2F},
            {.02F, 1.68F, -.01F, .67F, .63F, .50F, 1F},
            {-.18F, .38F, .04F, 1.05F, 1.01F, .63F, 3F},
            {.24F, .38F, -.04F, 1.14F, .98F, .56F, 1F},
            {.06F, .28F, .07F, .85F, 1.01F, .52F, 2F}
    };

    public BlackWraithRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(BlackWraith entity, float yaw, float partialTick, PoseStack poses,
                       MultiBufferSource buffers, int light) {
        if (!entity.isInvisible()) {
            float age = entity.tickCount + partialTick;
            int phase = entity.phaseTicks();
            float fold = phase > 0
                    ? Mth.clamp((BlackWraith.WINDUP_TICKS - phase + partialTick) / BlackWraith.WINDUP_TICKS, 0, 1)
                    : phase < 0 ? Mth.clamp((-phase - partialTick) / BlackWraith.ARRIVAL_TICKS, 0, 1) : 0;
            var mist = buffers.getBuffer(CLOUD);
            renderWake(entity, mist, poses, age, fold);
            renderBody(mist, poses, age, fold);
            renderFace(entity, buffers, poses, yaw, partialTick, age, fold);
        }
        super.render(entity, yaw, partialTick, poses, buffers, light);
    }

    private void renderBody(VertexConsumer buffer, PoseStack poses, float age, float fold) {
        float compression = 1 - .89F * fold;
        float bob = bob(age);
        for (int i = 0; i < WISPS.length; i++) {
            float[] wisp = WISPS[i];
            float curl = age * (.046F + i * .005F) + i * 2.28F;
            float x = (wisp[0] + Mth.cos(curl) * .092F) * compression;
            float y = wisp[1] + bob + Mth.sin(curl * 1.13F) * .069F;
            float z = (wisp[2] + Mth.sin(curl) * .086F) * compression;
            float swell = 1 + Mth.sin(curl + .74F) * .08F;
            float roll = i * 47F + Mth.sin(curl) * 37F;
            float opacity = wisp[5] * (1 - .88F * fold);
            puff(buffer, poses, x, y, z, wisp[3] * swell, wisp[4] * swell,
                    roll, compression, opacity, (int) wisp[6]);
        }
    }

    private void renderFace(BlackWraith entity, MultiBufferSource buffers, PoseStack poses,
                            float yaw, float partialTick, float age, float fold) {
        var view = entityRenderDispatcher.camera.getPosition().subtract(entity.getPosition(partialTick));
        float angle = yaw * Mth.DEG_TO_RAD;
        double facing = (-Mth.sin(angle) * view.x + Mth.cos(angle) * view.z)
                / Math.max(.001, view.horizontalDistance());
        float sideFade = Mth.clamp((float) facing * 3, 0, 1);
        if (sideFade == 0) return;
        float compression = 1 - .89F * fold;
        var stage = entity.rageStage();
        float agitation = stage == BlackWraith.RageStage.SCREAM ? 2.35F
                : stage == BlackWraith.RageStage.NONE ? 1 : 1.5F;
        poses.pushPose();
        poses.translate(0, FACE_HEIGHT + bob(age), 0);
        poses.mulPose(Axis.YP.rotationDegrees(-yaw));
        poses.translate(0, 0, FACE_DEPTH * compression);
        poses.scale(compression, 1, 1);
        var vapour = buffers.getBuffer(FACE);
        for (int i = 0; i < 2; i++) {
            float curl = age * (.095F + i * .041F) * agitation + i * 3.7F;
            float spread = 1 + (agitation - 1) * .28F + Mth.sin(curl * .83F) * .13F;
            float density = .77F - i * .14F + Mth.sin(curl * 1.24F) * .18F;
            poses.pushPose();
            poses.translate((i - .5F) * .048F + Mth.sin(curl) * .046F,
                    Mth.cos(curl * 1.12F) * .041F, i * .014F);
            poses.mulPose(Axis.ZP.rotationDegrees(Mth.sin(curl * .71F) * 16F));
            float left = i * .5F + .5F / 256;
            int alpha = (int) (255 * sideFade * density * (1 - fold));
            quad(vapour, poses.last(), FACE_WIDTH * spread, FACE_LENGTH, left, .5F / 128,
                    left + 127F / 256, 127.5F / 128, alpha);
            poses.popPose();
        }
        poses.popPose();
    }

    private static float bob(float age) {
        return Mth.sin(age * .11F) * .038F;
    }

    private void renderWake(BlackWraith entity, VertexConsumer buffer, PoseStack poses, float age, float fold) {
        var wake = entity.trailDelta();
        for (int i = 2; i >= 0; i--) {
            float size = 1F / (1 << i);
            float curl = age * .07F + i * 2.2F;
            double delay = 3 + i * 4.5;
            puff(buffer, poses, Mth.sin(curl) * .14 - wake.x * delay, .53 - i * .12 - wake.y * delay,
                    Mth.cos(curl) * .15 - wake.z * delay, 1.42F * size, 1.15F * size,
                    i * 67F + Mth.sin(curl) * 31F, 1 - .7F * fold, (.54F - i * .10F) * (1 - .8F * fold), i + 1);
        }
    }

    private void puff(VertexConsumer buffer, PoseStack poses, double x, double y, double z, float width,
                      float height, float roll, float compression, float opacity, int tile) {
        poses.pushPose();
        poses.translate(x, y, z);
        poses.mulPose(entityRenderDispatcher.cameraOrientation());
        poses.scale(compression, 1, 1);
        poses.mulPose(Axis.ZP.rotationDegrees(roll));
        float left = (tile % 2) * .5F + .5F / 256;
        float top = (tile / 2) * .5F + .5F / 256;
        float right = left + 127F / 256;
        float bottom = top + 127F / 256;
        quad(buffer, poses.last(), width, height, left, top, right, bottom, (int) (255 * opacity));
        poses.popPose();
    }

    private static void quad(VertexConsumer buffer, PoseStack.Pose pose, float width, float height,
                             float left, float top, float right, float bottom, int alpha) {
        float rx = width * .5F;
        float ry = height * .5F;
        vertex(buffer, pose, -rx, -ry, left, bottom, alpha);
        vertex(buffer, pose, rx, -ry, right, bottom, alpha);
        vertex(buffer, pose, rx, ry, right, top, alpha);
        vertex(buffer, pose, -rx, ry, left, top, alpha);
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float u, float v, int alpha) {
        buffer.addVertex(pose, x, y, 0).setColor(255, 255, 255, alpha).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 0, 1);
    }

    @Override public ResourceLocation getTextureLocation(BlackWraith entity) { return SMOKE; }
}
