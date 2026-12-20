package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.CityHusk;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;

final class CityHuskMesh {
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(
            MathMaster.MODID, "models/entity/city_husk.mesh");
    private static final int FLOATS_PER_VERTEX = 8;
    private static final int WEIGHT_BYTES_PER_VERTEX = 8;
    private static final int MAX_QUADS = 60_000;
    private final Map<String, Part> parts = new LinkedHashMap<>();
    private final Joint[] joints;
    private final Matrix4f[] transforms;
    private final CityHuskLeg leftLeg, rightLeg;

    CityHuskMesh(ResourceManager resources) {
        try (var in = new DataInputStream(new BufferedInputStream(resources.open(MODEL)))) {
            if (in.readInt() != 0x43484B32) throw new IOException("Invalid city husk mesh header");
            int count = in.readUnsignedShort();
            if (count < 1 || count > 64) throw new IOException("Invalid city husk part count");
            int jointCount = in.readUnsignedShort();
            if (jointCount < 1 || jointCount > 64) throw new IOException("Invalid city husk joint count");
            joints = new Joint[jointCount];
            transforms = new Matrix4f[jointCount];
            var jointNames = new HashSet<String>();
            for (int i = 0; i < jointCount; i++) {
                String name = in.readUTF();
                int parent = in.readByte();
                float x = in.readFloat(), y = in.readFloat(), z = in.readFloat();
                if (name.isBlank() || !jointNames.add(name) || parent >= i || parent < -1
                        || !Float.isFinite(x) || !Float.isFinite(y) || !Float.isFinite(z)) {
                    throw new IOException("Invalid city husk joint " + name);
                }
                joints[i] = new Joint(name, parent, x, y, z);
                transforms[i] = new Matrix4f();
            }
            leftLeg = leg("L");
            rightLeg = leg("R");
            int quads = 0;
            int vertices = 0;
            for (int i = 0; i < count; i++) {
                String name = in.readUTF();
                int vertexCount = in.readUnsignedShort(), quadCount = in.readUnsignedShort();
                vertices += vertexCount;
                quads += quadCount;
                if (name.isBlank() || parts.containsKey(name) || vertexCount < 3 || quadCount == 0
                        || quads > MAX_QUADS || vertices > MAX_QUADS * 4) {
                    throw new IOException("Invalid city husk mesh part " + name);
                }
                var data = new float[vertexCount * FLOATS_PER_VERTEX];
                var weights = new byte[vertexCount * WEIGHT_BYTES_PER_VERTEX];
                var center = new Vector3f();
                for (int j = 0; j < vertexCount; j++) {
                    int base = j * FLOATS_PER_VERTEX;
                    for (int k = 0; k < FLOATS_PER_VERTEX; k++) {
                        float value = in.readFloat();
                        if (!Float.isFinite(value)) throw new IOException("Invalid city husk vertex");
                        data[base + k] = value;
                    }
                    center.add(data[base], data[base + 1], data[base + 2]);
                    int total = 0;
                    int offset = j * WEIGHT_BYTES_PER_VERTEX;
                    for (int k = 0; k < WEIGHT_BYTES_PER_VERTEX; k += 2) {
                        int joint = in.readUnsignedByte(), weight = in.readUnsignedByte();
                        if (joint >= jointCount) throw new IOException("Invalid city husk vertex joint");
                        weights[offset + k] = (byte) joint;
                        weights[offset + k + 1] = (byte) weight;
                        total += weight;
                    }
                    if (total != 255) throw new IOException("Invalid city husk vertex weights");
                }
                var indices = new int[quadCount * 4];
                for (int j = 0; j < indices.length; j++) {
                    int vertex = in.readUnsignedShort();
                    if (vertex >= vertexCount) throw new IOException("Invalid city husk vertex index");
                    indices[j] = vertex * FLOATS_PER_VERTEX;
                }
                center.div(vertexCount);
                float fallAngle = Math.floorMod(name.hashCode(), 360) * Mth.DEG_TO_RAD;
                parts.put(name, new Part(data, weights, indices, new float[data.length], center,
                        Mth.cos(fallAngle), Mth.sin(fallAngle)));
            }
            if (in.read() != -1) throw new IOException("Trailing city husk mesh data");
        } catch (IOException error) {
            throw new IllegalStateException("Could not load " + MODEL, error);
        }
    }

    private CityHuskLeg leg(String side) throws IOException {
        var hip = joint("Thigh." + side);
        var knee = joint("Shin." + side);
        var foot = joint("Foot." + side);
        return CityHuskLeg.from(hip.y, hip.z, knee.y, knee.z, foot.y, foot.z);
    }

    private Joint joint(String name) throws IOException {
        for (var joint : joints) if (joint.name.equals(name)) return joint;
        throw new IOException("Missing city husk joint " + name);
    }

    void draw(CityHusk husk, float partialTick, PoseStack poses, VertexConsumer out, int light, int overlay) {
        var animation = CityHuskPose.at(husk, partialTick, leftLeg, rightLeg);
        animate(animation::rotate);
        drawParts(poses, out, light, overlay, husk.reassemblyFrame(), husk.wakingTicks(), partialTick, false);
    }

    void drawZero(float age, PoseStack poses, VertexConsumer out, int light, int overlay) {
        var animation = CityHuskZeroPose.at(age, leftLeg);
        animate(animation::rotate);
        drawParts(poses, out, light, overlay, -1, -1, 0, true);
    }

    // Attach the coils to the very same skinned pose used for the current frame.
    Matrix4fc transform(String name) {
        for (int i = 0; i < joints.length; i++) if (joints[i].name.equals(name)) return transforms[i];
        throw new IllegalArgumentException("Missing city husk joint " + name);
    }

    private void animate(BiConsumer<String, Matrix4f> rotate) {
        for (int i = 0; i < joints.length; i++) {
            var joint = joints[i];
            var transform = transforms[i];
            if (joint.parent < 0) transform.identity();
            else transform.set(transforms[joint.parent]);
            transform.translate(joint.x, joint.y, joint.z);
            rotate.accept(joint.name, transform);
            transform.translate(-joint.x, -joint.y, -joint.z);
        }
    }

    private void drawParts(PoseStack poses, VertexConsumer out, int light, int overlay, int frame,
                           int waking, float partialTick, boolean sinking) {
        var position = new Vector3f();
        var normal = new Vector3f();
        for (var part : parts.values()) {
            float scattered = waking >= 0 ? wakingScatter(part, waking + partialTick) : scatter(part, frame, partialTick);
            if (scattered >= .999F || !skin(part, position, normal, sinking)) continue;
            if (scattered > 0) scatterPart(poses, part, scattered);
            var pose = poses.last();
            var data = part.posed;
            for (int i : part.indices) {
                out.addVertex(pose, data[i], data[i + 1], data[i + 2]).setColor(0xFFFFFFFF)
                        .setUv(data[i + 3], data[i + 4]).setOverlay(overlay).setLight(light)
                        .setNormal(pose, data[i + 5], data[i + 6], data[i + 7]);
            }
            if (scattered > 0) poses.popPose();
        }
    }

    private static float wakingScatter(Part part, float age) {
        // Form the feet first. Let all parts settle before the roar.
        float height = Mth.clamp(part.center.y / 2.45F, 0, 1);
        float build = Mth.clamp((age - 8 - height * 58) / 28, 0, 1);
        return 1 - build * build * (3 - 2 * build);
    }

    private static float scatter(Part part, int frame, float partialTick) {
        if (frame < 0) return 0;
        int rebuildAt = CityHusk.DISASSEMBLE_TICKS + CityHusk.DEBRIS_TRAVEL_TICKS;
        float height = Mth.clamp(part.center.y / 2.45F, 0, 1);
        if (frame < CityHusk.DISASSEMBLE_TICKS) {
            float delay = (1 - height) * 3.5F;
            float fall = Mth.clamp((frame + partialTick - delay) / (CityHusk.DISASSEMBLE_TICKS - delay), 0, 1);
            return fall * fall;
        }
        if (frame < rebuildAt) return 1;
        float delay = height * 7;
        float build = Mth.clamp((frame - rebuildAt + partialTick - delay) / (CityHusk.REBUILD_TICKS - delay), 0, 1);
        return 1 - build * build * (3 - 2 * build);
    }

    private static void scatterPart(PoseStack poses, Part part, float amount) {
        var center = part.center;
        poses.pushPose();
        poses.translate(center.x + part.fallX * amount * .55F, Mth.lerp(amount, center.y, .08F),
                center.z + part.fallZ * amount * .55F);
        poses.mulPose(Axis.XP.rotationDegrees(part.fallX * amount * 115));
        poses.mulPose(Axis.ZP.rotationDegrees(part.fallZ * amount * 100));
        float scale = 1 - amount * .86F;
        poses.scale(scale, scale, scale);
        poses.translate(-center.x, -center.y, -center.z);
    }

    private boolean skin(Part part, Vector3f position, Vector3f normal, boolean sinking) {
        var source = part.vertices;
        var out = part.posed;
        boolean visible = !sinking;
        for (int i = 0; i < source.length; i += FLOATS_PER_VERTEX) {
            float px = 0, py = 0, pz = 0, nx = 0, ny = 0, nz = 0;
            int start = i / FLOATS_PER_VERTEX * WEIGHT_BYTES_PER_VERTEX;
            for (int j = start; j < start + WEIGHT_BYTES_PER_VERTEX; j += 2) {
                int weight = Byte.toUnsignedInt(part.weights[j + 1]);
                if (weight == 0) continue;
                float scale = weight / 255F;
                var transform = transforms[Byte.toUnsignedInt(part.weights[j])];
                transform.transformPosition(source[i], source[i + 1], source[i + 2], position);
                transform.transformDirection(source[i + 5], source[i + 6], source[i + 7], normal);
                px += position.x * scale;
                py += position.y * scale;
                pz += position.z * scale;
                nx += normal.x * scale;
                ny += normal.y * scale;
                nz += normal.z * scale;
            }
            normal.set(nx, ny, nz);
            if (normal.lengthSquared() > 1e-8F) normal.normalize();
            else normal.set(0, 1, 0);
            out[i] = px;
            // Keep submerged limbs below the opaque mouth but out of the room on the floor below.
            if (py > 0) visible = true;
            out[i + 1] = sinking ? Math.max(0, py) : py;
            out[i + 2] = pz;
            out[i + 3] = source[i + 3];
            out[i + 4] = source[i + 4];
            out[i + 5] = normal.x;
            out[i + 6] = normal.y;
            out[i + 7] = normal.z;
        }
        return visible;
    }

    private record Joint(String name, int parent, float x, float y, float z) {}
    private record Part(float[] vertices, byte[] weights, int[] indices, float[] posed,
                        Vector3f center, float fallX, float fallZ) {}
}
