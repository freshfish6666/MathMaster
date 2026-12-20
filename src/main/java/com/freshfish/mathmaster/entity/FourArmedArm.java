package com.freshfish.mathmaster.entity;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Left-arm joints measured on the armed mesh, shared by the rig and cannon muzzle. */
public final class FourArmedArm {
    public static final Vec3 SHOULDER = new Vec3(.267, -.797, .102);
    public static final Vec3 ELBOW = new Vec3(.334, -.438, .098);
    public static final Vec3 WRIST = new Vec3(.472, -.098, .038);
    public static final Vec3 PALM = new Vec3(.492, -.015, .028);

    public record Pose(Quaternionf upper, Quaternionf lower, Quaternionf hand) {}

    private FourArmedArm() {}

    public static Pose cast(float relativeYaw, float pitch, float strength) {
        var turn = new Quaternionf().rotateY(relativeYaw * Mth.DEG_TO_RAD);
        var upperDirection = new Vector3f(.40F, .14F, -1).normalize().rotateX(pitch * Mth.DEG_TO_RAD);
        var lowerDirection = new Vector3f(.16F, -.11F, -1).normalize().rotateX(pitch * Mth.DEG_TO_RAD);
        var upper = new Quaternionf().rotationTo(vector(ELBOW.subtract(SHOULDER)), turn.transform(upperDirection));
        var lower = new Quaternionf().rotationTo(vector(WRIST.subtract(ELBOW)), turn.transform(lowerDirection));
        var palm = FourRailgun.rightPalmRotation(pitch);
        var hand = turn.mul(new Quaternionf(palm.x, -palm.y, -palm.z, palm.w));
        return new Pose(new Quaternionf().slerp(upper, strength), new Quaternionf().slerp(lower, strength),
                new Quaternionf().slerp(hand, strength));
    }

    static Vec3 muzzle(Vec3 feet, float bodyYaw, float yaw, float pitch, float strength) {
        Pose pose = cast(Mth.wrapDegrees(yaw - bodyYaw), pitch, strength);
        Vec3 point = SHOULDER.add(rotate(pose.upper(), ELBOW.subtract(SHOULDER)))
                .add(rotate(pose.lower(), WRIST.subtract(ELBOW)))
                .add(rotate(pose.hand(), PALM.subtract(WRIST)));
        return feet.add(new Vec3(point.x, 1.525 - point.y, -point.z).yRot(-bodyYaw * Mth.DEG_TO_RAD))
                .add(Vec3.directionFromRotation(pitch, yaw).scale(.095 * strength));
    }

    private static Vec3 rotate(Quaternionf rotation, Vec3 value) {
        var result = rotation.transform(vector(value));
        return new Vec3(result.x, result.y, result.z);
    }

    private static Vector3f vector(Vec3 value) {
        return new Vector3f((float) value.x, (float) value.y, (float) value.z);
    }
}
