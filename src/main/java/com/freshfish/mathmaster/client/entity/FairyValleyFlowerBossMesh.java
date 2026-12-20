package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.FairyFlowerLeafSlash;
import com.freshfish.mathmaster.entity.FairyValleyFlowerPetalSpin;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

final class FairyValleyFlowerBossMesh {
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(MathMaster.MODID,
            "models/entity/fairy_flower_boss.mesh");
    static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(MathMaster.MODID,
            "textures/entity/fairy_flower_boss.png");
    private static final int FLOATS_PER_VERTEX = 8;
    // The curved stem joins behind the disk, offset from its center of rotation.
    private static final float STEM_JOIN_X = -1.35F, STEM_JOIN_Y = -.4F, STEM_JOIN_Z = -1.3F;
    private final float[] vertices;
    private final int[] indices;
    private final float[] posed;
    private final float[] bendWeights;
    private final float[] neckWeights;
    private final float[] headWeights;
    private final float[] faceWeights;
    private final float[] skyWeights;
    private final float[] leftLeafWeights, rightLeafWeights;

    FairyValleyFlowerBossMesh(ResourceManager resources) {
        try (var in = new DataInputStream(new BufferedInputStream(resources.open(MODEL)))) {
            if (in.readInt() != 0x46464231) throw new IOException("Invalid flower boss mesh header");
            int vertexCount = in.readInt();
            int indexCount = in.readInt();
            if (vertexCount < 3 || vertexCount > 65536 || indexCount < 3 || indexCount > 300000 || indexCount % 3 != 0) {
                throw new IOException("Invalid flower boss mesh sizes");
            }
            vertices = new float[vertexCount * FLOATS_PER_VERTEX];
            for (int i = 0; i < vertices.length; i++) {
                vertices[i] = in.readFloat();
                if (!Float.isFinite(vertices[i])) throw new IOException("Invalid flower boss vertex");
            }
            indices = new int[indexCount];
            for (int i = 0; i < indexCount; i++) {
                indices[i] = in.readUnsignedShort() * FLOATS_PER_VERTEX;
                if (indices[i] >= vertices.length) throw new IOException("Invalid flower boss index");
            }
            if (in.read() != -1) throw new IOException("Trailing flower boss mesh data");
            posed = vertices.clone();
            bendWeights = new float[vertexCount];
            neckWeights = new float[vertexCount];
            headWeights = new float[vertexCount];
            faceWeights = new float[vertexCount];
            skyWeights = new float[vertexCount];
            leftLeafWeights = new float[vertexCount];
            rightLeafWeights = new float[vertexCount];
            for (int i = 0; i < vertexCount; i++) {
                int vertex = i * FLOATS_PER_VERTEX;
                float x = vertices[vertex], y = vertices[vertex + 1], z = vertices[vertex + 2];
                bendWeights[i] = jointWeight(y, 1.25F, 7.2F);
                neckWeights[i] = jointWeight(y, 6.1F, 8.5F);
                // The lower petals extend below the stem joint in the original mesh.
                float petals = jointWeight(z, -1.05F, .25F) * jointWeight(y, 5.6F, 6.2F) * jointWeight(x, -2.8F, -2.1F);
                headWeights[i] = Math.max(jointWeight(y, 8.3F, 9F), petals);
                float face = mask(x, y, 1.30F, 8.52F, 1.28F, 1.18F) * .34F;
                float eyes = Math.max(mask(x, y, .712F, 8.627F, .48F, .55F),
                        mask(x, y, 1.737F, 8.409F, .47F, .54F));
                float wound = mask(x, y, 2.03F, 8.22F, .44F, .96F) * .48F;
                faceWeights[i] = Math.max(eyes, Math.max(face, wound)) * jointWeight(z, 1.42F, 2.02F);
                float slitLight = .17F + .55F * Math.max(0, vertices[vertex + 6])
                        + .28F * Math.abs(vertices[vertex + 5]);
                skyWeights[i] = slitLight * jointWeight(y, 1.1F, 7.2F);
                // Rest-pose attachment weights. The stem and the nearby lower petals keep their own vertices.
                leftLeafWeights[i] = jointWeight(-x, 1.45F, 2.44F) * jointWeight(z, .10F, .65F)
                        * jointWeight(y, 2.20F, 2.68F) * (1 - jointWeight(y, 5.82F, 6.22F));
                float belowPetals = 1 - jointWeight(y, 5.34F, 5.52F) * jointWeight(z, -.22F, 0);
                rightLeafWeights[i] = jointWeight(x, .13F, 1.1F) * jointWeight(y, 1.98F, 2.17F)
                        * (1 - jointWeight(y, 5.30F, 5.91F)) * belowPetals;
            }
        } catch (IOException failure) {
            throw new IllegalStateException("Could not load " + MODEL, failure);
        }
    }

    private static float jointWeight(float height, float start, float end) {
        float t = Mth.clamp((height - start) / (end - start), 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static float mask(float x, float y, float cx, float cy, float rx, float ry) {
        float dx = (x - cx) / rx, dy = (y - cy) / ry;
        float t = Math.max(0, 1 - dx * dx - dy * dy);
        return t * t;
    }

    void renderFaceGlow(PoseStack.Pose pose, VertexConsumer out, float strength, float storm) {
        if (strength <= 0 && storm <= 0) return;
        for (int i = 0; i < indices.length; i += 3) {
            int a = indices[i], b = indices[i + 1], c = indices[i + 2];
            if (glowWeight(a, strength, storm) + glowWeight(b, strength, storm) + glowWeight(c, strength, storm) <= 0) continue;
            glow(pose, out, a, strength, storm);
            glow(pose, out, b, strength, storm);
            glow(pose, out, c, strength, storm);
            glow(pose, out, c, strength, storm);
        }
    }

    private float glowWeight(int i, float strength, float storm) {
        return Math.max(strength * faceWeights[i / FLOATS_PER_VERTEX], storm * skyWeights[i / FLOATS_PER_VERTEX] * .67F);
    }

    private void glow(PoseStack.Pose pose, VertexConsumer out, int i, float strength, float storm) {
        int alpha = (int) (172 * glowWeight(i, strength, storm));
        float tissue = faceWeights[i / FLOATS_PER_VERTEX];
        int color = tissue >= .40F ? 0xEF131B : 0xEC3E3C;
        out.addVertex(pose, posed[i] + posed[i + 5] * .012F, posed[i + 1] + posed[i + 6] * .012F,
                        posed[i + 2] + posed[i + 7] * .012F)
                .setColor(alpha << 24 | color).setUv(.5F, .5F)
                .setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(0xF000F0)
                .setNormal(pose, posed[i + 5], posed[i + 6], posed[i + 7]);
    }

    void render(PoseStack.Pose pose, VertexConsumer out, int light, int overlay, float bend, float swingYaw) {
        boolean animated = bend != 0 || swingYaw != 0;
        if (animated) poseSweep(bend, swingYaw);
        draw(animated ? posed : vertices, pose, out, light, overlay);
    }

    void renderSpin(PoseStack.Pose pose, VertexConsumer out, int light, int overlay,
                    FairyValleyFlowerPetalSpin.Frame frame) {
        var pivot = FairyValleyFlowerPetalSpin.HEAD_PIVOT;
        float px = (float) pivot.x, py = (float) pivot.y, pz = (float) pivot.z;
        var neckRotation = frame.rotation();
        var headRotation = new Quaternionf(neckRotation).rotateZ(frame.spin());
        var stemShift = neckRotation.transform(new Vector3f(STEM_JOIN_X, STEM_JOIN_Y, STEM_JOIN_Z))
                .sub(STEM_JOIN_X, STEM_JOIN_Y, STEM_JOIN_Z);
        var headPose = new Vector3f();
        System.arraycopy(vertices, 0, posed, 0, vertices.length);
        for (int i = 0; i < vertices.length; i += FLOATS_PER_VERTEX) {
            int vertex = i / FLOATS_PER_VERTEX;
            float neck = neckWeights[vertex], head = headWeights[vertex];
            if (neck == 0 && head == 0) continue;
            float x = vertices[i] - px, y = vertices[i + 1] - py, z = vertices[i + 2] - pz;
            headRotation.transform(headPose.set(x, y, z));
            posed[i] = px + Mth.lerp(head, x + neck * stemShift.x, headPose.x);
            posed[i + 1] = py + Mth.lerp(head, y + neck * stemShift.y, headPose.y);
            posed[i + 2] = pz + Mth.lerp(head, z + neck * stemShift.z, headPose.z);

            float nx = vertices[i + 5], ny = vertices[i + 6], nz = vertices[i + 7];
            headRotation.transform(headPose.set(nx, ny, nz));
            headPose.set(Mth.lerp(head, nx, headPose.x), Mth.lerp(head, ny, headPose.y),
                    Mth.lerp(head, nz, headPose.z));
            float length = headPose.length();
            if (length > .0001F) headPose.div(length);
            posed[i + 5] = headPose.x;
            posed[i + 6] = headPose.y;
            posed[i + 7] = headPose.z;
        }
        draw(posed, pose, out, light, overlay);
    }

    void renderLeafSlash(PoseStack.Pose pose, VertexConsumer out, int light, int overlay, float age, int firstSide) {
        System.arraycopy(vertices, 0, posed, 0, vertices.length);
        poseLeaf(-1, leftLeafWeights, age, firstSide);
        poseLeaf(1, rightLeafWeights, age, firstSide);
        draw(posed, pose, out, light, overlay);
    }

    private void poseLeaf(int side, float[] weights, float age, int firstSide) {
        var rest = FairyFlowerLeafSlash.rest(side);
        var blade = FairyFlowerLeafSlash.blade(side, firstSide, age);
        Vec3 source = rest.tip().subtract(rest.inner()), destination = blade.tip().subtract(blade.inner());
        float lengthScale = (float) (destination.length() / source.length());
        float widthScale = blade.widthScale();
        var axis = source.toVector3f().normalize();
        var rotation = new Quaternionf().rotationTo(axis, destination.toVector3f().normalize());
        // Spread horizontally across the sweep, around the edge shared with the hit trace.
        var span = new Vector3f((float) destination.z, 0, (float) -destination.x).normalize();
        var v = new Vector3f();
        for (int i = 0; i < vertices.length; i += FLOATS_PER_VERTEX) {
            float weight = weights[i / FLOATS_PER_VERTEX];
            if (weight == 0) continue;
            float x = vertices[i], y = vertices[i + 1], z = vertices[i + 2];
            v.set(x - (float) rest.inner().x, y - (float) rest.inner().y, z - (float) rest.inner().z);
            v.fma(v.dot(axis) * (lengthScale - 1), axis);
            rotation.transform(v);
            v.fma(v.dot(span) * (widthScale - 1), span);
            posed[i] = Mth.lerp(weight, x, (float) blade.inner().x + v.x);
            float posedY = Mth.lerp(weight, y, (float) blade.inner().y + v.y);
            posed[i + 2] = Mth.lerp(weight, z, (float) blade.inner().z + v.z);
            // Fold the low underside away from the ground without raising the cutting edge.
            float underside = 1 + Math.max(0, (.65F - posedY) / .65F);
            posed[i + 1] = underside > 1 ? .65F / underside : posedY;

            float nx = vertices[i + 5], ny = vertices[i + 6], nz = vertices[i + 7];
            v.set(nx, ny, nz);
            v.fma(v.dot(axis) * (1 / lengthScale - 1), axis);
            rotation.transform(v);
            v.fma(v.dot(span) * (1 / widthScale - 1), span);
            v.set(Mth.lerp(weight, nx, v.x), Mth.lerp(weight, ny, v.y) * underside * underside,
                    Mth.lerp(weight, nz, v.z));
            float length = Math.max(.0001F, v.length());
            posed[i + 5] = v.x / length;
            posed[i + 6] = v.y / length;
            posed[i + 7] = v.z / length;
        }
    }

    private void draw(float[] mesh, PoseStack.Pose pose, VertexConsumer out, int light, int overlay) {
        for (int i = 0; i < indices.length; i += 3) {
            vertex(mesh, pose, out, indices[i], light, overlay);
            vertex(mesh, pose, out, indices[i + 1], light, overlay);
            vertex(mesh, pose, out, indices[i + 2], light, overlay);
            // The entity render type submits quads. Repeat the last corner to preserve the triangle.
            vertex(mesh, pose, out, indices[i + 2], light, overlay);
        }
    }

    private void poseSweep(float bend, float swingYaw) {
        // Lower the rigid flower head while blending through the stalk to its fixed roots.
        float pitch = bend * 67 * Mth.DEG_TO_RAD;
        float yaw = -swingYaw * Mth.DEG_TO_RAD;
        float sinPitch = Mth.sin(pitch), cosPitch = Mth.cos(pitch);
        float sinYaw = Mth.sin(yaw), cosYaw = Mth.cos(yaw);
        for (int i = 0; i < vertices.length; i += FLOATS_PER_VERTEX) {
            float weight = bendWeights[i / FLOATS_PER_VERTEX];
            if (weight == 0) continue;
            float x = vertices[i], y = vertices[i + 1], z = vertices[i + 2];
            float dy = y - 9.6F, dz = z - .65F;
            float loweredX = x - 1.4F * bend;
            float loweredY = 9.6F - 6.85F * bend + dy * cosPitch - dz * sinPitch;
            float loweredZ = .65F + 3.77F * bend + dy * sinPitch + dz * cosPitch;
            posed[i] = Mth.lerp(weight, x, loweredX * cosYaw + loweredZ * sinYaw);
            posed[i + 1] = Mth.lerp(weight, y, loweredY);
            posed[i + 2] = Mth.lerp(weight, z, -loweredX * sinYaw + loweredZ * cosYaw);

            float nx = vertices[i + 5], ny = vertices[i + 6], nz = vertices[i + 7];
            float tiltedZ = ny * sinPitch + nz * cosPitch;
            float px = Mth.lerp(weight, nx, nx * cosYaw + tiltedZ * sinYaw);
            float py = Mth.lerp(weight, ny, ny * cosPitch - nz * sinPitch);
            float pz = Mth.lerp(weight, nz, -nx * sinYaw + tiltedZ * cosYaw);
            float length = Mth.sqrt(px * px + py * py + pz * pz);
            posed[i + 5] = px / Math.max(length, .0001F);
            posed[i + 6] = py / Math.max(length, .0001F);
            posed[i + 7] = pz / Math.max(length, .0001F);
        }
    }

    private void vertex(float[] mesh, PoseStack.Pose pose, VertexConsumer out, int offset, int light, int overlay) {
        out.addVertex(pose, mesh[offset], mesh[offset + 1], mesh[offset + 2]).setColor(0xFFFFFFFF)
                .setUv(mesh[offset + 3], mesh[offset + 4]).setOverlay(overlay).setLight(light)
                .setNormal(pose, mesh[offset + 5], mesh[offset + 6], mesh[offset + 7]);
    }
}
