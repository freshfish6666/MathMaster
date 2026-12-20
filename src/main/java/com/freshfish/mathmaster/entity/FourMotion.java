package com.freshfish.mathmaster.entity;

/** Client-side movement samples for Four's rig, stored per entity. */
public final class FourMotion {
    public static final float STRIDE_LENGTH = 1.18F;
    public static final float SIDE_STRIDE_LENGTH = .85F;
    private static final float START_PHASE = .55F;

    private double lastX;
    private double lastZ;
    private boolean hasPosition;
    private float previousPhase = START_PHASE;
    private float phase = START_PHASE;
    private float previousStride;
    private float stride;
    private float previousFollow;
    private float follow;
    private float followVelocity;
    private float previousLateral;
    private float lateral;
    private float previousLeap;
    private float leap;
    private float previousPlant;
    private float plant;
    private float previousPursuit;
    private float pursuit;

    public record Pose(float phase, float stride, float followThrough, float lateral, float leap, float plant,
                       float pursuit) {}

    void tick(double x, double z, boolean walkingAllowed, int strafe, int leapDirection, boolean planting,
              int walkDirection) {
        double distance = hasPosition && walkingAllowed ? Math.hypot(x - lastX, z - lastZ) : 0;
        hasPosition = true;
        lastX = x;
        lastZ = z;

        // Skip corrections and teleports. A fractional cycle keeps precision in long-lived worlds.
        float travel = distance > .003 && distance <= .65 ? (float) distance : 0F;
        previousPhase = phase % 1F;
        previousStride = stride;
        previousFollow = follow;
        previousLateral = lateral;
        previousLeap = leap;
        previousPlant = plant;
        previousPursuit = pursuit;
        lateral += Math.clamp(strafe - lateral, -.35F, .35F);
        float leapRate = leapDirection == 0 ? .44F : .36F;
        leap += Math.clamp(leapDirection - leap, -leapRate, leapRate);
        plant += Math.clamp((planting ? 1F : 0F) - plant, -.55F, .32F);
        pursuit += Math.clamp(walkDirection - pursuit, -.35F, .35F);
        float target = Math.clamp((travel - .003F) / .045F, 0F, 1F);
        stride += Math.clamp(target - stride, -.16F, .23F);
        phase = previousPhase + travel / (strafe == 0 ? STRIDE_LENGTH : SIDE_STRIDE_LENGTH);
        if (stride == 0F && previousStride == 0F) previousPhase = phase = START_PHASE;

        float side = (float) Math.sin(phase * Math.PI * 2);
        followVelocity = (followVelocity + .34F * (side * stride - follow)) * .55F;
        follow += followVelocity;
    }

    Pose sample(float partialTick) {
        float t = Math.clamp(partialTick, 0F, 1F);
        return new Pose(previousPhase + (phase - previousPhase) * t,
                previousStride + (stride - previousStride) * t,
                previousFollow + (follow - previousFollow) * t,
                previousLateral + (lateral - previousLateral) * t,
                previousLeap + (leap - previousLeap) * t,
                previousPlant + (plant - previousPlant) * t,
                previousPursuit + (pursuit - previousPursuit) * t);
    }
}
