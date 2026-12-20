package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.FairyValleyFlower;
import com.freshfish.mathmaster.entity.FairyValleyFlowerPetalSpin;
import com.freshfish.mathmaster.entity.FairyValleyFlowerSweep;
import com.freshfish.mathmaster.entity.FairyValleyFlowerUltimate;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

public final class FairyValleyFlowerRenderer extends EntityRenderer<FairyValleyFlower> {
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(MathMaster.MODID,
            "models/entity/fairy_flower.mesh");
    private static final int[] PAINT = {0xFFFFB80F, 0xFFFFF5DB, 0xFF3D9E38, 0xFF4DB342, 0xFF0D0D0F};
    private static final int FRAME_COUNT = 73, GROUPS = 4;
    private final Part[] parts;
    private final FairyValleyFlowerBossMesh bossMesh;
    private final FairyValleyFlowerSweepWarning warning = new FairyValleyFlowerSweepWarning();
    private final FairyFlowerUltimateEffects ultimate = new FairyFlowerUltimateEffects();
    private final JointPose[][] motion = new JointPose[FRAME_COUNT][GROUPS];

    public FairyValleyFlowerRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = .29F;
        bossMesh = new FairyValleyFlowerBossMesh(context.getResourceManager());
        try (var in = new DataInputStream(new BufferedInputStream(context.getResourceManager().open(MODEL)))) {
            if (in.readInt() != 0x46464C31) throw new IOException("Invalid flower mesh");
            parts = new Part[in.readUnsignedShort()];
            if (in.readUnsignedShort() != FRAME_COUNT) throw new IOException("Invalid flower idle cycle");
            for (int i = 0; i < parts.length; i++) {
                int group = in.readUnsignedByte(), paint = in.readUnsignedByte();
                float[] vertices = new float[in.readUnsignedShort() * 6];
                int[] indices = new int[in.readUnsignedShort()];
                if (group >= GROUPS || paint >= PAINT.length || indices.length % 3 != 0)
                    throw new IOException("Invalid flower mesh part");
                for (int v = 0; v < vertices.length; v += 6) {
                    for (int c = 0; c < 3; c++) vertices[v + c] = in.readShort() * .001F;
                    for (int n = 3; n < 6; n++) vertices[v + n] = in.readByte() / 127F;
                }
                for (int index = 0; index < indices.length; index++) {
                    indices[index] = in.readUnsignedShort() * 6;
                    if (indices[index] >= vertices.length) throw new IOException("Invalid flower vertex index");
                }
                parts[i] = new Part(group, paint, vertices, indices);
            }
            for (var frame : motion) for (int group = 0; group < GROUPS; group++) {
                frame[group] = new JointPose(in.readFloat(), in.readFloat(), in.readFloat(),
                        new Quaternionf(in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat()));
            }
            if (in.read() != -1) throw new IOException("Trailing flower model data");
        } catch (IOException failure) {
            throw new IllegalStateException("Could not load " + MODEL, failure);
        }
    }

    @Override public ResourceLocation getTextureLocation(FairyValleyFlower entity) {
        return entity.isBossForm() ? FairyValleyFlowerBossMesh.TEXTURE : WHITE;
    }

    @Override public void render(FairyValleyFlower entity, float yaw, float partial, PoseStack poses,
                                 MultiBufferSource buffers, int light) {
        int overlay = OverlayTexture.pack(0, OverlayTexture.v(entity.hurtTime > 0 || entity.deathTime > 0));
        float bodyYaw = Mth.rotLerp(partial, entity.yRotO, entity.getYRot());
        float bend = 0, swingYaw = 0;
        float spinAge = -1;
        float ultimateAge = -1;
        float leafAge = -1;
        if (entity.isBossForm() && entity.isAlive() && entity.ultimateStarted() >= 0) {
            ultimateAge = Math.max(0, entity.level().getGameTime() - entity.ultimateStarted() + partial);
            bodyYaw = entity.ultimateYaw();
            ultimate.world(entity, ultimateAge, poses, buffers, light);
        } else if (entity.isBossForm() && entity.isAlive() && entity.leafSlashStarted() >= 0) {
            leafAge = Math.max(0, entity.level().getGameTime() - entity.leafSlashStarted() + partial);
            bodyYaw = entity.leafSlashYaw();
        } else if (entity.isBossForm() && entity.isAlive() && entity.petalSpinStarted() >= 0) {
            spinAge = Math.max(0, entity.level().getGameTime() - entity.petalSpinStarted() + partial);
            bodyYaw = entity.petalSpinYaw();
        } else if (entity.isBossForm() && entity.isAlive() && entity.sweepStarted() >= 0) {
            float age = Math.max(0, entity.level().getGameTime() - entity.sweepStarted() + partial);
            float start = FairyValleyFlowerSweep.sweepingHeadAngle(0, entity.sweepReversed());
            if (age >= FairyValleyFlowerSweep.LOCK_AGE) bodyYaw = entity.sweepYaw();
            if (age < FairyValleyFlowerSweep.WINDUP) {
                warning.render(entity, poses.last(), buffers, age);
                bend = ease((age - 4) / (FairyValleyFlowerSweep.WINDUP - 4));
                swingYaw = start * ease(age / 19);
            } else if (age < FairyValleyFlowerSweep.WINDUP + FairyValleyFlowerSweep.SWEEP) {
                bend = 1;
                swingYaw = FairyValleyFlowerSweep.sweepingHeadAngle(
                        (age - FairyValleyFlowerSweep.WINDUP) / FairyValleyFlowerSweep.SWEEP, entity.sweepReversed());
            } else {
                float recovery = (age - FairyValleyFlowerSweep.WINDUP - FairyValleyFlowerSweep.SWEEP) / FairyValleyFlowerSweep.RECOVERY;
                bend = 1 - ease(recovery);
                swingYaw = -start * (1 - ease(recovery * 1.22F));
            }
        }
        poses.pushPose();
        poses.mulPose(Axis.YP.rotationDegrees(-bodyYaw));
        var out = buffers.getBuffer(RenderType.entityCutoutNoCull(getTextureLocation(entity)));
        if (ultimateAge >= 0) {
            var rotation = new Quaternionf().rotateX(FairyValleyFlowerUltimate.pitch(ultimateAge) * Mth.DEG_TO_RAD);
            bossMesh.renderSpin(poses.last(), out, light, overlay, new FairyValleyFlowerPetalSpin.Frame(rotation, 0, 0));
            bossMesh.renderFaceGlow(poses.last(), buffers.getBuffer(FairyFlowerUltimateEffects.GLOW),
                    FairyFlowerUltimateEffects.intensity(ultimateAge), FairyFlowerStormVisuals.bodyLight(ultimateAge));
            FairyFlowerUltimateEffects.features(ultimateAge, poses, buffers);
        } else if (leafAge >= 0) {
            bossMesh.renderLeafSlash(poses.last(), out, light, overlay, leafAge, entity.leafFirstSide());
            float yawRadians = bodyYaw * Mth.DEG_TO_RAD;
            Vec3 eye = entityRenderDispatcher.camera.getPosition().subtract(entity.getPosition(partial))
                    .yRot(yawRadians);
            FairyFlowerLeafSlashEffect.render(poses.last(), buffers, eye, yawRadians, leafAge, entity.leafFirstSide());
        } else if (spinAge >= 0) {
            var frame = FairyValleyFlowerPetalSpin.frame(spinAge);
            bossMesh.renderSpin(poses.last(), out, light, overlay, frame);
            renderRimCue(poses.last(), buffers, frame, spinAge);
        } else if (entity.isBossForm()) bossMesh.render(poses.last(), out, light, overlay, bend, swingYaw);
        else renderSmallFlower(entity, partial, poses, out, light, overlay);
        poses.popPose();
        super.render(entity, yaw, partial, poses, buffers, light);
    }

    private static float ease(float progress) {
        float t = Mth.clamp(progress, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static void renderRimCue(PoseStack.Pose pose, MultiBufferSource buffers,
                                     FairyValleyFlowerPetalSpin.Frame frame, float age) {
        if (age >= FairyValleyFlowerPetalSpin.RECOVERY_START) return;
        boolean tilt = age >= FairyValleyFlowerPetalSpin.TILT_START;
        boolean warning = age < FairyValleyFlowerPetalSpin.WINDUP;
        float gain = warning ? ease((age + 4) / FairyValleyFlowerPetalSpin.WINDUP) : 1;
        var out = buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
        for (int i = 0; i < 24; i++) {
            double angle = i * Math.TAU / 24 + (tilt ? frame.lowAngle() : frame.spin());
            boolean low = tilt && (i < 3 || i > 21);
            if (tilt && !low) continue;
            int color = ((int) (gain * (low ? 235 : i % 3 == 0 ? 174 : 94)) << 24)
                    | (low ? 0xFFF0A1 : 0xFFA851);
            double radius = FairyValleyFlowerPetalSpin.RIM_RADIUS;
            Vec3 a = frame.direction(angle);
            Vec3 b = frame.direction(angle + .17);
            var center = FairyValleyFlowerPetalSpin.HEAD_PIVOT;
            rimVertex(out, pose, center.add(a.scale(radius - .11)), color);
            rimVertex(out, pose, center.add(a.scale(radius + .07)), color);
            rimVertex(out, pose, center.add(b.scale(radius + .07)), color);
            rimVertex(out, pose, center.add(b.scale(radius - .11)), color);
        }
    }

    private static void rimVertex(VertexConsumer out, PoseStack.Pose pose, Vec3 p, int color) {
        out.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(color).setUv(.5F, .5F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(pose, 0, 1, 0);
    }

    private void renderSmallFlower(FairyValleyFlower entity, float partial, PoseStack poses,
                                   VertexConsumer out, int light, int overlay) {
        float frame = ((entity.tickCount + partial) * 1.2F) % (FRAME_COUNT - 1);
        int key = Mth.floor(frame);
        float t = frame - key;
        for (int group = 0; group < GROUPS; group++) {
            poses.pushPose();
            JointPose a = motion[key][group], b = motion[key + 1][group];
            poses.translate(Mth.lerp(t, a.x, b.x), Mth.lerp(t, a.y, b.y), Mth.lerp(t, a.z, b.z));
            poses.mulPose(new Quaternionf(a.rotation).slerp(b.rotation, t));
            for (var part : parts) if (part.group == group) draw(poses.last(), out, part, light, overlay);
            poses.popPose();
        }
    }

    private static void draw(PoseStack.Pose pose, VertexConsumer out, Part part, int light, int overlay) {
        float[] vertices = part.vertices;
        for (int tri = 0; tri < part.indices.length; tri += 3) {
            for (int corner = 0; corner < 4; corner++) {
                int v = part.indices[tri + Math.min(corner, 2)];
                out.addVertex(pose, vertices[v], vertices[v + 1], vertices[v + 2]).setColor(PAINT[part.paint])
                        .setUv(.5F, .5F).setOverlay(overlay).setLight(light)
                        .setNormal(pose, vertices[v + 3], vertices[v + 4], vertices[v + 5]);
            }
        }
    }

    private record JointPose(float x, float y, float z, Quaternionf rotation) {}
    private record Part(int group, int paint, float[] vertices, int[] indices) {}
}
