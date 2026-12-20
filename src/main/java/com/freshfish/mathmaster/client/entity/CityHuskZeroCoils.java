package com.freshfish.mathmaster.client.entity;

import static com.freshfish.mathmaster.client.entity.CityHuskZeroPose.ease;

import com.freshfish.mathmaster.entity.CityHusk;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import org.joml.Matrix4fc;
import org.joml.Vector3f;

/** A curved stem from the rift becomes a helix in the target bone's local frame. */
final class CityHuskZeroCoils {
    private static final int STEPS = 32;
    private static final int SIDES = 8;
    // Rest-space grip centers, winding radius, angle around the body, timing and stem width.
    private record Grip(String bone, float x, float y, float z, float radius, float angle,
                        int start, int release, float width) {}

    private static final Grip[] GRIPS = {
            new Grip("Shin.L", .44F, .61F, -.10F, .247F, .79F, 20, 65, .186F),
            new Grip("Shin.R", -.44F, .61F, -.10F, .247F, -.82F, 22, 62, .186F),
            new Grip("Torso", 0, 1.69F, -.135F, .528F, 3.04F, 24, 87, .208F),
            new Grip("Forearm.L", .77F, 1.45F, -.08F, .259F, 1.42F, 26, 68, .078F),
            new Grip("UpperArm.R", -.60F, 1.91F, -.25F, .267F, -2.1F, 28, 92, .082F),
            new Grip("Lintel.L", .51F, 2.12F, .01F, .386F, 2.16F, 30, 89, .076F),
            new Grip("Torso", -.31F, 2.03F, -.20F, .302F, -2.55F, 32, 90, .074F),
            new Grip("Pelvis", 0, 1.29F, -.12F, .484F, -.19F, 34, 78, .088F),
            new Grip("Forearm.R", -.823F, 1.34F, -.12F, .213F, -1.38F, 36, 100, .093F)
    };

    private final Vector3f[] path = vectors(STEPS + 1);
    private Vector3f[] ring = vectors(SIDES), previous = vectors(SIDES);
    private int[] tint = new int[SIDES], previousTint = new int[SIDES];

    private static Vector3f[] vectors(int count) {
        var values = new Vector3f[count];
        for (int i = 0; i < count; i++) values[i] = new Vector3f();
        return values;
    }

    static void draw(CityHuskMesh mesh, PoseStack.Pose pose, VertexConsumer out, float age) {
        var sweep = new CityHuskZeroCoils();
        for (var grip : GRIPS) {
            float length = ease(age, grip.start, grip.start + 14) * (1 - ease(age, grip.release, grip.release + 6));
            if (length < .01F) continue;
            sweep.trace(grip, mesh.transform(grip.bone), age, length);
            sweep.tube(pose, out, grip.width * Math.min(1, length * 4));
        }
    }

    private static Vector3f turn(Vector3f point, Grip grip, Matrix4fc bone, float t) {
        float angle = grip.angle + Math.copySign(6.9F * t, grip.angle);
        float r = grip.radius * (1.075F - .13F * t);
        float rise = grip.width > .1F ? .37F : .24F;
        point.set(grip.x + Mth.sin(angle) * r, grip.y + (t - .5F) * rise, grip.z + Mth.cos(angle) * r);
        return bone.transformPosition(point).mul(CityHusk.MODEL_SCALE);
    }

    private void trace(Grip grip, Matrix4fc bone, float age, float length) {
        float wave = .21F * Mth.sin(age * .24F + grip.angle * 3);
        var root = new Vector3f(1.89F * Mth.sin(grip.angle), -.04F, 1.89F * Mth.cos(grip.angle));
        var entry = turn(new Vector3f(), grip, bone, 0);
        var shoulder = new Vector3f(2.68F * Mth.sin(grip.angle + wave), .83F + entry.y * .58F,
                2.68F * Mth.cos(grip.angle + wave));
        // Match the tangent at first contact, including the rotation of the raised wrist.
        var control = turn(new Vector3f(), grip, bone, .04F).sub(entry).mul(-5).add(entry);
        for (int i = 0; i <= STEPS; i++) {
            float t = i * length / STEPS;
            if (t < .5F) {
                float v = 2 * t, u = 1 - v;
                path[i].set(root).mul(u * u * u).fma(3 * u * u * v, shoulder)
                        .fma(3 * u * v * v, control).fma(v * v * v, entry);
            } else {
                turn(path[i], grip, bone, t * 2 - 1);
            }
        }
    }

    private void tube(PoseStack.Pose pose, VertexConsumer out, float width) {
        var axis = new Vector3f();
        var side = new Vector3f(1, 0, 0);
        var up = new Vector3f();
        var normal = new Vector3f();
        for (int i = 0; i <= STEPS; i++) {
            axis.set(path[Math.min(i + 1, STEPS)]).sub(path[Math.max(0, i - 1)]);
            if (axis.lengthSquared() < 1e-9F) axis.set(0, 1, 0);
            else axis.normalize();
            // Transport the previous ring's frame to avoid flips at vertical tangents.
            side.fma(-side.dot(axis), axis);
            if (side.lengthSquared() < 1e-6F) {
                if (Math.abs(axis.y) < .9F) side.set(0, 1, 0);
                else side.set(1, 0, 0);
                side.fma(-side.dot(axis), axis);
            }
            axis.cross(side.normalize(), up);
            float t = (float) i / STEPS;
            float radius = width * (1 - .33F * t) * (1 - ease(t, .77F, 1));
            for (int j = 0; j < SIDES; j++) {
                float angle = j * Mth.TWO_PI / SIDES;
                normal.set(side).mul(Mth.cos(angle)).fma(Mth.sin(angle), up);
                ring[j].set(path[i]).fma(radius, normal);
                float facing = Math.max(0, normal.x * .67F + normal.y * .65F + normal.z * .35F);
                float shine = facing * facing * facing;
                tint[j] = 0xFF000000 | (int) (8 + 46 * shine) << 16
                        | (int) (5 + 28 * shine) << 8 | (int) (14 + 62 * shine);
            }
            if (i > 0) {
                for (int j = 0; j < SIDES; j++) {
                    int k = (j + 1) % SIDES;
                    vertex(pose, out, previous[j], previousTint[j]);
                    vertex(pose, out, previous[k], previousTint[k]);
                    vertex(pose, out, ring[k], tint[k]);
                    vertex(pose, out, ring[j], tint[j]);
                }
            }
            var oldRing = previous;
            previous = ring;
            ring = oldRing;
            var oldTint = previousTint;
            previousTint = tint;
            tint = oldTint;
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer out, Vector3f point, int color) {
        CityHuskZero.vertex(pose, out, point.x, Math.max(0, point.y), point.z, color);
    }
}
