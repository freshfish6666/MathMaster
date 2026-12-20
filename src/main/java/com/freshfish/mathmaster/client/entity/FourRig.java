package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.entity.FourMotion;
import com.freshfish.mathmaster.entity.FourPlasma;
import com.freshfish.mathmaster.entity.FourAerial;
import com.freshfish.mathmaster.entity.FourRailgun;
import com.freshfish.mathmaster.entity.FourSummon;
import com.freshfish.mathmaster.entity.FourSoulPalm;
import com.freshfish.mathmaster.entity.FourClaw;
import com.freshfish.mathmaster.entity.FourArmedArm;
import com.freshfish.mathmaster.entity.FourTrident;
import com.freshfish.mathmaster.entity.FourThrust;
import com.freshfish.mathmaster.entity.FourPortal;
import com.freshfish.mathmaster.entity.FourTempest;
import com.freshfish.mathmaster.entity.FourVolley;
import com.freshfish.mathmaster.entity.FourParry;
import com.freshfish.mathmaster.entity.FourSlam;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Small client-only rig for the authored Four mesh, in vanilla model coordinates. */
final class FourRig {
    private static final Vector3f ARMED_SHOULDER = vector(FourArmedArm.SHOULDER);
    private static final Vector3f ARMED_ELBOW = vector(FourArmedArm.ELBOW);
    private static final Vector3f ARMED_WRIST = vector(FourArmedArm.WRIST);
    private static final Vector3f ARMED_PALM = vector(FourArmedArm.PALM);
    private static final Vector3f TRIDENT_SHOULDER = new Vector3f(-.255F, -.765F, .036F);
    private static final Vector3f TRIDENT_ELBOW = new Vector3f(-.416F, -.485F, -.082F);
    private static final Vector3f TRIDENT_GRIP = new Vector3f(-.676F, -.438F, -.141F);
    private static final Vector3f TRIDENT_TIP = new Vector3f(-.679F, -1.608F, -.125F);
    private static final float SCALE = 1.5811316F;
    private static final float SOURCE_FLOOR = -0.95194966F;
    private static final float SOLE = 1.501F;
    private static final Vector3f STEP_AXIS = new Vector3f(1F, 0, 0);
    private static final float CONTACT = .60F;
    private static final float CYCLE = (float) (2 * Math.PI);
    private static final Vector3f NECK = point(0, -.085F, .615F);
    private static final Vector3f HAIR_ROOT = point(0, .015F, .63F);
    private static final Vector3f WAIST = point(0, -.060F, .205F);
    private static final Vector3f ARM_A = point(-.145F, -.025F, .52F);
    private static final Vector3f ARM_B = point(.145F, -.025F, .52F);
    private static final Vector3f RIGHT_WRIST = new Vector3f((float) FourRailgun.RIGHT_WRIST.x,
            (float) FourRailgun.RIGHT_WRIST.y, (float) FourRailgun.RIGHT_WRIST.z);
    private static final Vector3f RIGHT_ELBOW = new Vector3f(-.44F, -.412F, -.09F);
    private static final Vector3f RIGHT_PALM = new Vector3f(-.655F, .056F, -.129F);
    private static final Vector3f LEFT_ELBOW = mirror(RIGHT_ELBOW);
    private static final Vector3f LEFT_WRIST = mirror(RIGHT_WRIST);
    private static final ArmPose RIGHT_CLAP_OPEN = clapArm(true, false);
    private static final ArmPose RIGHT_CLAP_CLOSED = clapArm(true, true);
    private static final ArmPose LEFT_CLAP_OPEN = clapArm(false, false);
    private static final ArmPose LEFT_CLAP_CLOSED = clapArm(false, true);
    private static final ArmPose SOUL_CHAMBER = new ArmPose(
            new Quaternionf().rotateX(.58F).rotateZ(-.24F),
            new Quaternionf().rotateX(-1.59F).rotateY(-.22F).rotateZ(.33F),
            FourRailgun.rightPalmRotation(0).rotateY(.27F).rotateZ(.21F));
    private static final Leg SUPPORT = new Leg(
            point(-.090F, -.055F, .045F), point(-.096F, -.08F, -.43F), point(-.101F, -.033F, -.75F),
            Part.UPPER_A, Part.LOWER_A, Part.BOOT_A);
    private static final Leg FREE = new Leg(
            point(.090F, -.055F, .045F), point(.096F, -.08F, -.43F), point(.101F, -.033F, -.75F),
            Part.UPPER_B, Part.LOWER_B, Part.BOOT_B);

    private static final float[] LEG_HEIGHT = {-.952F, -.86F, -.75F, -.61F, -.43F, -.22F, -.12F, -.025F};
    private static final float[] LEG_X = {.104F, .103F, .101F, .099F, .096F, .089F, .088F, .09F};
    private static final float[] LEG_DEPTH = {-.100F, -.062F, -.033F, -.05F, -.08F, -.085F, -.09F, -.065F};
    private static final float[] LEG_RADIUS = {.105F, .086F, .052F, .06F, .067F, .071F, .080F, .085F};
    private static final float[] ARM_HEIGHT = {-.08F, .04F, .14F, .27F, .39F, .52F};
    private static final float[] ARM_X = {.41F, .395F, .35F, .28F, .22F, .145F};
    private static final float[] ARM_DEPTH = {-.115F, -.105F, -.06F, -.045F, -.03F, -.025F};

    enum Part { BODY, HEAD, HAIR, ARM_A, ARM_B, LAP, COAT, UPPER_A, LOWER_A, BOOT_A, UPPER_B, LOWER_B, BOOT_B,
        RIGHT_HAND, LEFT_HAND, RIGHT_FOREARM, LEFT_FOREARM, TRIDENT }

    record Binding(int[] joints, float[] weights, boolean sole) {
        Binding(Part first, Part second, float blend, boolean sole) {
            this(new int[]{first.ordinal(), second.ordinal()}, new float[]{1F - blend, blend}, sole);
        }
        Binding(Part first, Part second, float blend) { this(first, second, blend, false); }
        Binding(Part part) { this(new int[]{part.ordinal()}, new float[]{1F}, false); }
    }

    private record Leg(Vector3f hip, Vector3f knee, Vector3f ankle, Part upper, Part lower, Part boot) {}
    private record ArmPose(Quaternionf upper, Quaternionf forearm, Quaternionf hand) {}

    private final Matrix4f[] parts = new Matrix4f[Part.values().length];
    private final Vector3f a = new Vector3f();
    private final Vector3f b = new Vector3f();

    FourRig() {
        for (int i = 0; i < parts.length; i++) parts[i] = new Matrix4f();
    }

    private static ArmPose clapArm(boolean right, boolean closed) {
        // Solve the elbow from the wrist position so the palms meet near the chest.
        // The left palm descends onto the slightly lower, upward-facing right palm.
        float side = right ? -1F : 1F;
        var normal = new Vector3f(.80F, side * .60F, 0);
        var fingers = new Vector3f(0, -.34F, -1F);
        fingers.fma(-fingers.dot(normal), normal).normalize();
        var basis = new Matrix3f().setColumn(0, fingers.cross(normal, new Vector3f()))
                .setColumn(1, new Vector3f(fingers).negate()).setColumn(2, new Vector3f(normal).negate());
        Quaternionf hand = new Quaternionf().setFromNormalized(basis).mul(FourRailgun.rightPalmRotation(0));
        if (!right) hand = new Quaternionf(hand.x, -hand.y, -hand.z, hand.w);
        Vector3f shoulder = right ? ARM_A : ARM_B;
        Vector3f elbow = right ? RIGHT_ELBOW : LEFT_ELBOW;
        Vector3f wrist = right ? RIGHT_WRIST : LEFT_WRIST;
        Vector3f palm = right ? RIGHT_PALM : mirror(RIGHT_PALM);
        Vector3f handPoint = new Vector3f(side * (closed ? .043F : .28F),
                right ? -.43F : closed ? -.496F : -.54F, closed ? -.59F : -.50F);
        Vector3f bentWrist = handPoint.sub(hand.transform(palm.sub(wrist, new Vector3f())));
        Vector3f upper = elbow.sub(shoulder, new Vector3f());
        Vector3f lower = wrist.sub(elbow, new Vector3f());
        Vector3f reach = bentWrist.sub(shoulder, new Vector3f());
        float distance = reach.length();
        reach.div(distance);
        float along = (upper.lengthSquared() - lower.lengthSquared() + distance * distance) / (2F * distance);
        var pole = new Vector3f(side * .72F, .83F, .32F);
        pole.fma(-pole.dot(reach), reach).normalize();
        Vector3f bend = new Vector3f(reach).mul(along)
                .fma((float) Math.sqrt(Math.max(0, upper.lengthSquared() - along * along)), pole);
        return new ArmPose(new Quaternionf().rotationTo(upper, bend),
                new Quaternionf().rotationTo(lower, bentWrist.sub(shoulder, new Vector3f()).sub(bend)), hand);
    }

    private static Vector3f mirror(Vector3f point) {
        return new Vector3f(-point.x, point.y, point.z);
    }

    private static float clapContact(float frame, int contact) {
        return smooth(contact - 4, contact, frame) * (1F - smooth(contact, contact + 4, frame));
    }

    static Binding bindArmedArm(float x, float y, float z) {
        if (x <= .14F || y <= -.94F || y >= .24F || z >= .28F) return null;
        float centerX = y < ARMED_ELBOW.y
                ? valueAt(y, ARMED_SHOULDER.y, ARMED_ELBOW.y, ARMED_SHOULDER.x, ARMED_ELBOW.x)
                : valueAt(y, ARMED_ELBOW.y, ARMED_WRIST.y, ARMED_ELBOW.x, ARMED_WRIST.x);
        float centerZ = valueAt(y, ARMED_ELBOW.y, ARMED_WRIST.y, ARMED_ELBOW.z, ARMED_WRIST.z);
        float distance = (float) Math.hypot(x - centerX, z - centerZ);
        float glove = smooth(-.14F, -.055F, y);
        float sleeve = (1 - smooth(.09F, .17F, distance)) * smooth(-.94F, -.72F, y)
                * smooth(.14F, .26F, x) * (1 - smooth(.18F, .28F, z));
        // The glove sits outside the coat. Move the whole glove beyond the wrist
        // and blend the inner sleeve into the shoulder along the mesh edges.
        float hand = smooth(.365F, .435F, x) * (1 - smooth(.14F, .24F, y))
                * (1 - smooth(.13F, .22F, z));
        float weight = valueAt(glove, 0, 1, sleeve, hand);
        if (weight > .001F) {
            float wrist = glove;
            float elbow = smooth(-.51F, -.36F, y);
            return new Binding(new int[]{Part.BODY.ordinal(), Part.ARM_B.ordinal(), Part.LEFT_FOREARM.ordinal(),
                    Part.LEFT_HAND.ordinal()}, new float[]{1 - weight, weight * (1 - wrist) * (1 - elbow),
                    weight * (1 - wrist) * elbow, weight * wrist}, false);
        }
        return null;
    }

    static Binding bind(float x, float y, float z, boolean armed) {
        if (armed) {
            // The entire shaft, all three prongs and the closed fingers share the grip.
            if ((y < -.98F && x < -.435F && z < -.05F)
                    || (x < -.545F && z < .01F && (y > -.60F || x < -.58F))) {
                return new Binding(Part.TRIDENT);
            }
            // The inner shins meet at the center of the angled rest pose.
            // Blend continuously there so a split stance does not tear the armor.
            if (y > .72F && z < .18F && Math.abs(x) < .10F) {
                float left = smooth(-.10F, .10F, x);
                float shin = smooth(.72F, .96F, y);
                float boot = smooth(1.14F, 1.26F, y);
                if (shin < .999F) return new Binding(
                        new int[]{Part.COAT.ordinal(), Part.LOWER_A.ordinal(), Part.LOWER_B.ordinal()},
                        new float[]{1 - shin, shin * (1 - left), shin * left}, false);
                return new Binding(new int[]{Part.LOWER_A.ordinal(), Part.LOWER_B.ordinal(),
                        Part.BOOT_A.ordinal(), Part.BOOT_B.ordinal()},
                        new float[]{(1 - boot) * (1 - left), (1 - boot) * left, boot * (1 - left), boot * left}, false);
            }
            var arm = bindTridentArm(x, y, z);
            if (arm != null) return arm;
        }
        float height = (SOLE - y) / SCALE + SOURCE_FLOOR;
        float side = x / SCALE;
        float depth = z / SCALE;
        // Keep the portrait, grip and staff in the same rigid upper-body pose.
        if (armed && (y < -.20F || x < -.57F || (x > .40F && y < .18F))) {
            return new Binding(Part.BODY);
        }
        if (height > .58F) {
            return new Binding(Part.BODY, Part.HEAD, smooth(.58F, .685F, height));
        }
        if (!armed && height > .14F && depth > .065F && Math.abs(side) < .35F) {
            float hair = smooth(.065F, .17F, depth) * (1F - smooth(.53F, .59F, height))
                    * smooth(.14F, .24F, height);
            if (hair > 0F) return new Binding(Part.BODY, Part.HAIR, hair);
        }
        if (!armed && (height > -.085F || (x < -.54F && y < .16F))) {
            Part arm = side < 0 ? Part.ARM_A : Part.ARM_B;
            float distance = distance(Math.abs(side), depth, height, ARM_HEIGHT, ARM_X, ARM_DEPTH);
            float weight = (1F - smooth(.057F, .114F, distance)) * (1F - smooth(.41F, .55F, height));
            if (arm == Part.ARM_A) {
                float sleeve = smooth(.35F, .46F, -x) * smooth(-.67F, -.40F, y)
                        * (1F - smooth(.015F, .14F, z)) * (1F - smooth(.15F, .20F, y));
                weight = Math.max(weight, sleeve);
            }
            if (weight > .001F) {
                boolean right = arm == Part.ARM_A;
                Part forearm = right ? Part.RIGHT_FOREARM : Part.LEFT_FOREARM;
                Part handPart = right ? Part.RIGHT_HAND : Part.LEFT_HAND;
                float hand = smooth(-.055F, .036F, y) * smooth(.53F, .61F, Math.abs(x))
                        * (1F - smooth(-.04F, .03F, z));
                float lower = smooth(-.49F, -.32F, y);
                return new Binding(new int[]{Part.BODY.ordinal(), arm.ordinal(), forearm.ordinal(), handPart.ordinal()},
                        new float[]{1F - weight, weight * (1F - hand) * (1F - lower),
                                weight * (1F - hand) * lower, weight * hand}, false);
            }
        }
        if (height > .205F) return new Binding(Part.BODY);

        Leg leg = side < 0 ? SUPPORT : FREE;
        // Below the ankle blend only the boots remain, including the tips of the toes.
        if (height <= -.795F) {
            return new Binding(leg.lower(), leg.boot(), 1F, height < -.838F);
        }
        float legDistance = distance(Math.abs(side), depth, height, LEG_HEIGHT, LEG_X, LEG_DEPTH);
        float radius = valueAt(height, LEG_HEIGHT, LEG_RADIUS);
        float legWeight = 1F - smooth(radius, radius + .034F, legDistance);
        if (height < -.22F && legWeight > .05F) {
            if (height < -.675F) {
                float foot = 1F - smooth(-.795F, -.681F, height);
                return new Binding(leg.lower(), leg.boot(), foot);
            }
            return new Binding(leg.upper(), leg.lower(), 1F - smooth(-.493F, -.367F, height));
        }
        // The reconstructed hips and skirt share faces. Blend there, and
        // keep the trailing outer cloth separate from either leg.
        float inner = (1F - smooth(.115F, .182F, Math.abs(side)))
                * (1F - smooth(-.075F, .035F, depth));
        if (legWeight > .01F && height < -.028F) {
            return new Binding(inner > .35F ? Part.LAP : Part.COAT, leg.upper(),
                    legWeight * (1F - smooth(-.171F, -.028F, height)));
        }
        Part cloth = inner > .36F ? Part.LAP : Part.COAT;
        return new Binding(Part.BODY, cloth, 1F - smooth(-.035F, .205F, height));
    }

    private static Binding bindTridentArm(float x, float y, float z) {
        if (x >= -.15F || y <= -.94F || y >= -.26F || z >= .17F) return null;
        float elbow = smooth(.33F, .49F, -x);
        float grip = smooth(.502F, .625F, -x);
        float centerY = valueAt(-x, .28F, .47F, -.67F, -.47F);
        float centerZ = valueAt(-x, .28F, .60F, .05F, -.14F);
        float distance = (float) Math.hypot(y - centerY, z - centerZ);
        float sleeve = (1 - smooth(.095F, .183F, distance)) * smooth(.17F, .32F, -x)
                * smooth(-.94F, -.72F, y);
        float hand = smooth(.49F, .58F, -x) * (1 - smooth(-.03F, .16F, z));
        float weight = Math.max(sleeve, hand);
        return weight <= .001F ? null : new Binding(
                new int[]{Part.BODY.ordinal(), Part.ARM_A.ordinal(), Part.RIGHT_FOREARM.ordinal(), Part.TRIDENT.ordinal()},
                new float[]{1 - weight, weight * (1 - elbow) * (1 - grip), weight * elbow * (1 - grip), weight * grip}, false);
    }

    void pose(FourMotion.Pose motion, float age, float yaw, float pitch, float restProgress, float cast,
              float summon, int aerial, float aerialTime, float gate, float gateYaw, float gatePitch,
              int plasma, float plasmaTime, float soulPalm, int claw, float clawAge, boolean clawRight, float clawYaw,
              Vec3 clawLook) {
        float raised = smooth(0, 8, summon) * (1F - smooth(FourSummon.SECOND_CLAP, FourSummon.END_TICK, summon));
        float leap = Math.abs(motion.leap()) * (1F - cast);
        float plant = motion.plant() * (1F - leap) * (1F - cast);
        boolean inAir = aerial >= FourAerial.RISE && aerial <= FourAerial.FALL || Math.abs(motion.leap()) > .04F;
        float heavy = aerial == FourAerial.STOMP ? smooth(0, 7, aerialTime) : 0;
        float recovery = aerial == FourAerial.REST
                ? smooth(0, 5, aerialTime) * (1F - smooth(FourAerial.REST_TICKS - 12, FourAerial.REST_TICKS, aerialTime)) : 0;
        if (plasma == FourPlasma.STUN) {
            recovery = smooth(0, 4, plasmaTime) * (1F - smooth(50, FourPlasma.STUN_TICKS, plasmaTime));
        }
        float lift = switch (plasma) {
            case FourPlasma.RISE -> smooth(0, 6, plasmaTime);
            case FourPlasma.CHARGE -> 1;
            case FourPlasma.BURST, FourPlasma.SHATTER -> 1 - smooth(0, 8, plasmaTime);
            default -> 0;
        };
        float lateral = motion.lateral();
        float sideStep = Math.abs(lateral);
        float moving = Math.max(sideStep, Math.abs(motion.pursuit()));
        float rest = smooth(0F, 1F, restProgress) * (1F - cast) * (1F - leap) * (1F - plant);
        float clawStrength = switch (claw) {
            case FourClaw.WINDUP_STAGE -> smooth(0, 9, clawAge);
            case FourClaw.SWEEP_STAGE, FourClaw.HOLD_STAGE -> 1;
            case FourClaw.RECOVERY_STAGE -> 1 - smooth(0, FourClaw.RECOVERY, clawAge);
            default -> 0;
        };
        float upperStill = Math.max(clawStrength, Math.max(gate, Math.max(cast, raised)));
        float gait = smooth(0F, 1F, motion.stride()) * (1F - rest) * (1F - leap) * (1F - plant)
                * (1F - upperStill * (1F - moving));
        float upperGait = gait * (1F - upperStill);
        float phase = motion.phase();
        float step = (float) Math.cos((phase - .05F) * CYCLE);
        float follow = motion.followThrough();
        float breath = (.5F + .5F * (float) Math.sin(age * .092F)) * (1F - .65F * gait) * (1F - cast);
        boolean watchingDuringPlasma = plasma == FourPlasma.RISE || plasma == FourPlasma.CHARGE;
        float glance = watchingDuringPlasma || clawLook != null ? 0 : (float) Math.sin(age * .041F) * (1F - cast);
        float charge = smooth(0, 10, soulPalm) * (1 - smooth(FourSoulPalm.STRIKE - 5, FourSoulPalm.STRIKE, soulPalm));
        float palm = smooth(FourSoulPalm.STRIKE - 5, FourSoulPalm.STRIKE, soulPalm)
                * (1 - smooth(FourSoulPalm.STRIKE + 2, FourSoulPalm.BLINK, soulPalm));
        float knee = smooth(FourSoulPalm.BLINK, FourSoulPalm.KICK - 2, soulPalm)
                * (1 - smooth(FourSoulPalm.KICK + 2, FourSoulPalm.END - 1, soulPalm));
        float kick = smooth(FourSoulPalm.KICK - 3, FourSoulPalm.KICK, soulPalm)
                * (1 - smooth(FourSoulPalm.KICK + 1, FourSoulPalm.KICK + 6, soulPalm));
        float hipDrop = (.082F + .010F * (float) Math.cos((phase - .05F) * 2F * CYCLE)) * upperGait
                + .095F * plant + .16F * heavy + .09F * recovery + .14F * charge + .055F * palm + .055F * knee;
        Vector3f waist = new Vector3f(WAIST).add(-.041F * plant - .075F * charge - .15F * knee,
                hipDrop, .075F * charge - .12F * palm);
        float leapLean = motion.leap() >= 0 ? .10F * leap : -.065F * leap;
        transform(Part.BODY, WAIST, new Vector3f(waist).sub(0, .018F * breath, 0),
                new Quaternionf().rotateX(-.031F * breath - .023F * rest + leapLean + .11F * plant + .21F * heavy + .15F * recovery)
                        .rotateY(.052F * step * upperGait - .34F * charge + .21F * palm + .56F * knee)
                        .rotateZ(.047F * rest + .020F * step * upperGait + .055F * plant - .20F * kick));
        float headPitch = watchingDuringPlasma ? clamp(pitch * .014F, -.58F, .78F)
                : clamp(pitch * (.008F + .008F * cast), -.10F - .24F * cast, .10F + .24F * cast);
        float headYaw = clamp(yaw * .011F, -.22F, .22F) + .083F * glance * (1F - gait)
                + .26F * charge - .17F * palm - .40F * knee;
        if (clawLook != null && clawLook.lengthSqr() > 1e-5) {
            headYaw = clamp((float) Math.atan2(-clawLook.x, clawLook.z), -1.05F, 1.05F);
            headPitch = clamp((float) Math.atan2(-clawLook.y, clawLook.horizontalDistance()), -.70F, .77F);
        }
        pivotChild(Part.HEAD, Part.BODY, NECK, new Quaternionf()
                .rotateY(headYaw)
                .rotateX(headPitch + .042F * rest + .014F * breath)
                .rotateZ(.025F * glance - .048F * rest));
        pivotChild(Part.HAIR, Part.HEAD, HAIR_ROOT, new Quaternionf()
                .rotateX(.022F * breath + .027F * rest + .036F * gait)
                .rotateZ(.065F * follow + .012F * glance));
        var cannonTurn = new Quaternionf().rotateY((float) Math.toRadians(yaw));
        Quaternionf rightArm = new Quaternionf()
                .rotationAxis(.14F * step * upperGait - .070F * rest + .18F * leap, STEP_AXIS)
                .rotateZ(-.10F - .037F * rest)
                .slerp(new Quaternionf(cannonTurn).mul(FourRailgun.rightArmRotation(pitch)), cast);
        Quaternionf leftArm = new Quaternionf()
                .rotationAxis(-.14F * step * upperGait - .098F * rest + .11F * leap, STEP_AXIS)
                .rotateZ(.10F + .064F * rest);
        float close = Math.max(clapContact(summon, FourSummon.FIRST_CLAP),
                clapContact(summon, FourSummon.SECOND_CLAP));
        Quaternionf rightHand = new Quaternionf(rightArm).slerp(cannonTurn.mul(FourRailgun.rightPalmRotation(pitch)), cast);
        Quaternionf leftHand = new Quaternionf(leftArm);
        if (aerial == FourAerial.STORM) {
            float raise = smooth(0, FourAerial.STORM_RAISE, aerialTime);
            float aim = smooth(FourAerial.STORM_CHARGE - FourAerial.STORM_POINT, FourAerial.STORM_CHARGE, aerialTime);
            var toward = FourRailgun.rightArmRotation(pitch);
            var up = new Quaternionf().rotateX(-2.86F).rotateZ(.16F);
            leftArm.slerp(up.slerp(new Quaternionf(toward.x, -toward.y, -toward.z, toward.w), aim), raise);
            var stormPalm = FourRailgun.rightPalmRotation(-90 + (90 + pitch) * aim);
            leftHand.slerp(new Quaternionf(stormPalm.x, -stormPalm.y, -stormPalm.z, stormPalm.w), raise);
        }
        if (gate > 0) {
            var turn = new Quaternionf().rotateY((float) Math.toRadians(gateYaw));
            var arm = FourRailgun.rightArmRotation(gatePitch);
            var gatePalm = FourRailgun.rightPalmRotation(gatePitch);
            leftArm.slerp(new Quaternionf(turn).mul(new Quaternionf(arm.x, -arm.y, -arm.z, arm.w)), gate);
            leftHand.slerp(turn.mul(new Quaternionf(gatePalm.x, -gatePalm.y, -gatePalm.z, gatePalm.w)), gate);
        }
        if (lift > 0) {
            var raise = new Quaternionf().rotateX(-2.55F).rotateZ(-.24F);
            var palmUp = FourRailgun.rightPalmRotation(-90);
            rightArm.slerp(raise, lift);
            leftArm.slerp(new Quaternionf(raise.x, -raise.y, -raise.z, raise.w), lift);
            rightHand.slerp(palmUp, lift);
            leftHand.slerp(new Quaternionf(palmUp.x, -palmUp.y, -palmUp.z, palmUp.w), lift);
        }
        Quaternionf palmElbow = null;
        Quaternionf leftElbow = null;
        if (charge > 0 || palm > 0) {
            palmElbow = new Quaternionf(rightArm).slerp(SOUL_CHAMBER.forearm(), charge)
                    .slerp(FourRailgun.rightArmRotation(13), palm);
            rightArm.slerp(SOUL_CHAMBER.upper(), charge).slerp(FourRailgun.rightArmRotation(13), palm);
            rightHand.slerp(SOUL_CHAMBER.hand(), charge).slerp(FourRailgun.rightPalmRotation(13), palm);
        }
        if (knee > 0) rightArm.rotateZ(-.48F * knee).rotateX(.30F * knee);
        if (clawStrength > 0) {
            ArmPose clawPose = clawArm(clawRight, claw, clawAge, clawYaw);
            Quaternionf upper = clawRight ? rightArm : leftArm;
            Quaternionf lower = new Quaternionf(upper).slerp(clawPose.forearm(), clawStrength);
            Quaternionf hand = clawRight ? rightHand : leftHand;
            upper.slerp(clawPose.upper(), clawStrength);
            hand.slerp(clawPose.hand(), clawStrength);
            if (clawRight) palmElbow = lower;
            else leftElbow = lower;
        }
        poseArm(true, rightArm, rightHand, raised, close, palmElbow);
        poseArm(false, leftArm, leftHand, raised, close, leftElbow);
        transform(Part.LAP, WAIST, waist, new Quaternionf().rotateX(-.097F * rest + .031F * follow));
        transform(Part.COAT, WAIST, waist, new Quaternionf()
                .rotateX(.048F * rest + .089F * gait + .012F * breath - .12F * leap - .25F * kick)
                .rotateY(.074F * follow + .021F * rest + .40F * kick).rotateZ(.047F * follow + .16F * knee));
        float stationaryCast = inAir ? 0 : cast * (1F - moving);
        float tuck = inAir ? Math.max(leap, .73F * Math.abs(motion.leap())) : leap;
        float travel = 1F + 2F * Math.min(0, motion.pursuit());
        poseLeg(SUPPORT, phase, gait, rest, hipDrop, .16F * charge, lateral, tuck, 0, travel);
        poseLeg(FREE, phase + .5F, gait, rest, hipDrop + .028F * stationaryCast,
                .23F * stationaryCast - .13F * charge - .10F * palm, lateral, tuck, .045F * plant + .065F * heavy, travel);
        if (knee > 0) poseSoulKick(hipDrop, knee, kick);
    }

    private static ArmPose clawArm(boolean right, int stage, float age, float relativeYaw) {
        float side = right ? -1 : 1;
        Vector3f shoulder = right ? ARM_A : ARM_B;
        Vector3f elbow = right ? RIGHT_ELBOW : LEFT_ELBOW;
        Vector3f wrist = right ? RIGHT_WRIST : LEFT_WRIST;
        float sweep = stage == FourClaw.SWEEP_STAGE ? clamp(age / FourClaw.SWEEP, 0, 1) : 0;
        boolean chamber = stage == FourClaw.WINDUP_STAGE || stage == FourClaw.SWEEP_STAGE;
        float lift = stage == FourClaw.HOLD_STAGE ? FourClaw.lift(age / FourClaw.HOLD) : stage == FourClaw.RECOVERY_STAGE ? 1 : 0;
        float turn = (chamber ? FourClaw.sweepYaw(relativeYaw, right, sweep) : relativeYaw) * (float) Math.PI / 180;
        float extension = chamber ? smooth(0, .75F, sweep) : 1;
        var upperDirection = new Vector3f(side * .68F, .58F, .27F).normalize()
                .lerp(new Vector3f(side * .40F, .18F - .57F * lift, -1).normalize(), extension).rotateY(turn);
        var lowerDirection = new Vector3f(side * .33F, -.88F, -.40F).normalize()
                .lerp(new Vector3f(side * .16F, -.04F - .76F * lift, -1).normalize(), extension).rotateY(turn);
        // Keep the elbow and wrist outside the torso while the palm sweeps inward.
        upperDirection.x = side * Math.max(side * upperDirection.x, .34F);
        lowerDirection.x = side * Math.max(side * lowerDirection.x, .12F);
        Quaternionf hand = FourRailgun.rightPalmRotation(chamber ? FourClaw.sweepPitch(sweep) : 6 - 46 * lift);
        if (!right) hand = new Quaternionf(hand.x, -hand.y, -hand.z, hand.w);
        return new ArmPose(new Quaternionf().rotationTo(elbow.sub(shoulder, new Vector3f()), upperDirection),
                new Quaternionf().rotationTo(wrist.sub(elbow, new Vector3f()), lowerDirection),
                new Quaternionf().rotateY(turn).mul(hand));
    }

    private void poseSoulKick(float hipDrop, float chamber, float extension) {
        Leg leg = FREE;
        var hip = new Vector3f(leg.hip()).add(0, hipDrop, 0);
        var thigh = new Quaternionf().rotateY(-.72F * chamber).rotateZ(-.30F * chamber)
                .rotateX((-1.43F - .19F * extension) * chamber);
        var calf = new Quaternionf(thigh).rotateX((1.48F - 1.40F * extension) * chamber);
        var foot = new Quaternionf(calf).rotateX(.12F * chamber);
        var knee = thigh.transform(new Vector3f(leg.knee()).sub(leg.hip())).add(hip);
        var ankle = calf.transform(new Vector3f(leg.ankle()).sub(leg.knee())).add(knee);
        transform(leg.upper(), leg.hip(), hip, thigh);
        transform(leg.lower(), leg.knee(), knee, calf);
        transform(leg.boot(), leg.ankle(), ankle, foot);
    }

    private void poseArm(boolean right, Quaternionf upper, Quaternionf hand, float raised, float close,
                         Quaternionf forearm) {
        Quaternionf lower = forearm == null ? new Quaternionf(upper) : forearm;
        if (raised > 0F) {
            ArmPose open = right ? RIGHT_CLAP_OPEN : LEFT_CLAP_OPEN;
            ArmPose closed = right ? RIGHT_CLAP_CLOSED : LEFT_CLAP_CLOSED;
            upper.slerp(new Quaternionf(open.upper()).slerp(closed.upper(), close), raised);
            lower.slerp(new Quaternionf(open.forearm()).slerp(closed.forearm(), close), raised);
            hand.slerp(new Quaternionf(open.hand()).slerp(closed.hand(), close), raised);
        }
        Vector3f shoulder = right ? ARM_A : ARM_B;
        Vector3f elbow = right ? RIGHT_ELBOW : LEFT_ELBOW;
        Vector3f wrist = right ? RIGHT_WRIST : LEFT_WRIST;
        Vector3f bentElbow = upper.transform(elbow.sub(shoulder, new Vector3f())).add(shoulder);
        Vector3f bentWrist = lower.transform(wrist.sub(elbow, new Vector3f())).add(bentElbow);
        pivotChild(right ? Part.ARM_A : Part.ARM_B, Part.BODY, shoulder, upper);
        poseArmJoint(right ? Part.RIGHT_FOREARM : Part.LEFT_FOREARM, elbow, bentElbow, lower);
        poseArmJoint(right ? Part.RIGHT_HAND : Part.LEFT_HAND, wrist, bentWrist, hand);
    }

    private void poseArmJoint(Part part, Vector3f origin, Vector3f target, Quaternionf rotation) {
        parts[part.ordinal()].set(parts[Part.BODY.ordinal()])
                .translate(target).rotate(rotation).translate(-origin.x, -origin.y, -origin.z);
    }

    void poseArmed(FourMotion.Pose motion, float age, float cast, float castYaw, float pitch) {
        poseArmed(motion, age, cast, castYaw, pitch, -1);
    }

    void poseArmed(FourMotion.Pose motion, float age, float cast, float castYaw, float pitch, float trident) {
        poseArmed(motion, age, cast, castYaw, pitch, trident, 0);
    }

    void poseArmed(FourMotion.Pose motion, float age, float cast, float castYaw, float pitch, float trident, float toss) {
        float swing = trident < 0 ? 0 : FourTrident.ease(trident, 0, FourTrident.WINDUP - 2)
                * (1 - FourTrident.ease(trident, FourTrident.RELEASE, FourTrident.END));
        float sweep = FourTrident.ease(trident, FourTrident.WINDUP, FourTrident.SWEEP_END);
        float slash = FourTrident.ease(trident, FourTrident.RETURN_START, FourTrident.RELEASE);
        float twist = swing * (.29F - .55F * sweep + .46F * slash);
        float leap = Math.max(0F, motion.leap());
        float plant = motion.plant() * (1F - leap);
        float gait = smooth(0F, 1F, motion.stride()) * (1F - leap) * (1F - plant);
        float breath = .5F + .5F * (float) Math.sin(age * .092F);
        float hipDrop = .085F * gait + .08F * plant;
        float staffClearance = .015F + .015F * breath + .02F * gait;
        parts[Part.BODY.ordinal()].translation(-.03F * plant, .08F * plant - staffClearance + .055F * swing, 0)
                .rotateY(twist);
        FourArmedArm.Pose arm = FourArmedArm.cast(castYaw - FourPortal.TOSS_TURN * toss,
                Mth.lerp(toss, pitch, FourPortal.TOSS_PITCH), cast);
        Vector3f elbow = arm.upper().transform(ARMED_ELBOW.sub(ARMED_SHOULDER, new Vector3f())).add(ARMED_SHOULDER);
        Vector3f wrist = arm.lower().transform(ARMED_WRIST.sub(ARMED_ELBOW, new Vector3f())).add(elbow);
        pivotChild(Part.ARM_B, Part.BODY, ARMED_SHOULDER, arm.upper());
        poseArmJoint(Part.LEFT_FOREARM, ARMED_ELBOW, elbow, arm.lower());
        poseArmJoint(Part.LEFT_HAND, ARMED_WRIST, wrist, arm.hand());
        poseTrident(swing, sweep, slash, twist, 1 - FourTrident.ease(trident, 11, FourTrident.WINDUP));
        parts[Part.LAP.ordinal()].translation(0, -.5F * staffClearance, 0);
        transform(Part.COAT, WAIST, WAIST, new Quaternionf()
                .rotateX(.062F * gait).rotateY(.040F * motion.followThrough() + twist * .36F));
        float travel = 1F + 2F * Math.min(0, motion.pursuit());
        float step = FourTrident.ease(trident, 2, 12) * (1 - FourTrident.ease(trident, FourTrident.RELEASE, FourTrident.END));
        float lead = FourTrident.ease(trident, FourTrident.WINDUP - 1, FourTrident.SWEEP_END)
                * (1 - FourTrident.ease(trident, FourTrident.RELEASE, FourTrident.END));
        poseLeg(SUPPORT, motion.phase(), gait, 0, hipDrop + swing * .08F, .24F * step, 0, leap,
                .11F * step * (1 - FourTrident.ease(trident, 7, 12)), travel);
        poseLeg(FREE, motion.phase() + .5F, gait, 0, hipDrop + swing * .08F, -.27F * lead, 0, leap,
                .045F * plant + .085F * lead * (1 - FourTrident.ease(trident, 17, FourTrident.SWEEP_END)), travel);
    }

    void poseThrust(float frame) {
        float ready = FourTrident.ease(frame, 0, FourThrust.LOCK - 3)
                * (1 - FourTrident.ease(frame, FourThrust.RECOVERY + 3, FourThrust.END));
        float drive = FourTrident.ease(frame, FourThrust.DASH - 1, FourThrust.DASH + 1)
                * (1 - FourTrident.ease(frame, FourThrust.RECOVERY, FourThrust.RECOVERY + 8));
        float brake = FourTrident.ease(frame, FourThrust.RECOVERY, FourThrust.RECOVERY + 3)
                * (1 - FourTrident.ease(frame, FourThrust.RECOVERY + 4, FourThrust.END));
        float crouch = ready * .11F + brake * .06F;
        var body = parts[Part.BODY.ordinal()];
        body.translation(0, crouch - .024F, -.06F * drive)
                .rotateX((.10F + .10F * drive) * ready).rotateY(.075F * ready);
        var grip = new Vector3f(TRIDENT_GRIP).lerp(new Vector3f(-.20F, -.52F, .06F - .25F * drive), ready);
        var elbow = new Vector3f(TRIDENT_ELBOW).lerp(new Vector3f(-.45F, -.45F, .19F - .18F * drive), ready);
        var aim = body.getNormalizedRotation(new Quaternionf()).invert().transform(new Vector3f(0, -.025F, -1));
        var shaftDirection = TRIDENT_TIP.sub(TRIDENT_GRIP, new Vector3f()).normalize();
        var weapon = new Quaternionf().slerp(new Quaternionf().rotationTo(shaftDirection, aim.normalize()), ready);
        poseGrip(grip, elbow, weapon);

        var hold = weapon.transform(new Vector3f(.030F, -.69F, -.005F)).add(grip);
        var leftHand = new Quaternionf().slerp(new Quaternionf().rotationTo(0, 1, 0, -.18F, -.86F, -.46F), ready);
        var wrist = leftHand.transform(ARMED_PALM.sub(ARMED_WRIST, new Vector3f())).negate().add(hold);
        wrist.lerp(ARMED_WRIST, 1 - ready);
        var leftElbow = new Vector3f(ARMED_ELBOW).lerp(new Vector3f(.18F, -.34F, -.37F - .20F * drive), ready);
        poseLeftArm(leftElbow, wrist, leftHand);

        parts[Part.LAP.ordinal()].translation(0, .055F * ready, 0);
        transform(Part.COAT, WAIST, WAIST, new Quaternionf().rotateX((.12F + .19F * drive) * ready));
        float rightLift = .048F * ready * (1 - FourTrident.ease(frame, 6, 11)) + .034F * ready * drive;
        float leftLift = .057F * ready * (1 - FourTrident.ease(frame, 7, 13));
        poseLeg(SUPPORT, 0, 0, 0, crouch, ready * (.16F + .07F * drive - .09F * brake), 0, 0, rightLift, 1);
        poseLeg(FREE, 0, 0, 0, crouch, -ready * (.18F + .03F * drive + .09F * brake), 0, 0, leftLift, 1);
    }

    void poseParry(int stage, float frame) {
        boolean guarding = stage == FourParry.GUARD;
        boolean countering = stage == FourParry.COUNTER;
        float ready = guarding ? FourTrident.ease(frame, 0, FourParry.READY)
                * (1 - FourTrident.ease(frame, FourParry.CLOSE, FourParry.EMPTY_END))
                : countering ? 1 : 1 - FourTrident.ease(frame, 1, FourParry.LINK_TICKS);
        float aim = countering ? FourTrident.ease(frame, 3, 5) : guarding ? 0 : 1;
        float shove = countering ? parryPunch(frame, 2) : 0;
        float stab = countering ? Math.max(parryPunch(frame, FourParry.FIRST), Math.max(
                parryPunch(frame, FourParry.SECOND), 1.25F * parryPunch(frame, FourParry.FINISHER))) : guarding ? 0 : 1.25F;
        var shaft = TRIDENT_TIP.sub(TRIDENT_GRIP, new Vector3f()).normalize();
        var direction = new Vector3f(1, 0, 0).lerp(new Vector3f(0, .43F, -1), aim).normalize();
        var weapon = new Quaternionf().slerp(new Quaternionf().rotationTo(shaft, direction), ready);
        var guardGrip = new Vector3f(-.48F, -.63F, -.38F - .22F * shove);
        var stabGrip = new Vector3f(-.35F + .13F * stab, -.28F, .095F - .65F * stab);
        var grip = new Vector3f(TRIDENT_GRIP).lerp(guardGrip.lerp(stabGrip, aim), ready);
        var guardElbow = new Vector3f(-.44F, -.52F, -.07F);
        var stabElbow = new Vector3f(-.49F + .12F * stab, -.51F, .12F - .38F * stab);
        var elbow = new Vector3f(TRIDENT_ELBOW).lerp(guardElbow.lerp(stabElbow, aim), ready);
        parts[Part.BODY.ordinal()].translate(0, 0, -.09F * stab * ready * aim);
        poseGrip(grip, elbow, weapon);

        var brace = new Vector3f(.46F, -.52F, -.24F - .08F * stab);
        var hand = new Quaternionf().slerp(new Quaternionf().rotationTo(0, 1, 0, -.40F, -.47F, -.79F), ready);
        var palm = weapon.transform(new Vector3f(shaft).mul(.73F)).add(grip).lerp(brace, aim);
        var wrist = new Vector3f(ARMED_WRIST).lerp(palm.sub(
                hand.transform(ARMED_PALM.sub(ARMED_WRIST, new Vector3f()))), ready);
        var leftElbow = new Vector3f(ARMED_ELBOW).lerp(new Vector3f(.43F, -.45F, -.12F - .07F * shove), ready);
        poseLeftArm(leftElbow, wrist, hand);
    }

    private static float parryPunch(float frame, int hit) {
        return FourTrident.ease(frame, Math.max(0, hit - 3), hit)
                * (1 - FourTrident.ease(frame, hit, hit + 4));
    }

    void poseArmedSummon(float frame) {
        float lift = FourTrident.ease(frame, 0, FourSummon.ARMED_RAISE)
                * (1 - FourTrident.ease(frame, FourSummon.ARMED_CALL, FourSummon.ARMED_END));
        float turn = CYCLE * FourTrident.ease(frame, FourSummon.ARMED_RAISE, FourSummon.ARMED_CALL);
        float swing = lift * FourTrident.ease(frame, 4, FourSummon.ARMED_RAISE);
        float x = Mth.sin(turn) * swing, z = Mth.cos(turn) * swing;
        var grip = new Vector3f(TRIDENT_GRIP).lerp(new Vector3f(-.49F + .10F * x, -1.06F, -.15F + .10F * z), lift);
        var elbow = new Vector3f(TRIDENT_ELBOW).lerp(new Vector3f(-.51F + .04F * x, -.83F, -.035F), lift);
        var weapon = new Quaternionf().rotateX(.19F * z).rotateZ(-.19F * x);
        poseGrip(grip, elbow, weapon);
    }

    private void poseLeftArm(Vector3f leftElbow, Vector3f wrist, Quaternionf leftHand) {
        var leftUpper = new Quaternionf().rotationTo(ARMED_ELBOW.sub(ARMED_SHOULDER, new Vector3f()),
                leftElbow.sub(ARMED_SHOULDER, new Vector3f()));
        var leftLower = new Quaternionf().rotationTo(ARMED_WRIST.sub(ARMED_ELBOW, new Vector3f()),
                wrist.sub(leftElbow, new Vector3f()));
        pivotChild(Part.ARM_B, Part.BODY, ARMED_SHOULDER, leftUpper);
        poseArmJoint(Part.LEFT_FOREARM, ARMED_ELBOW, leftElbow, leftLower);
        poseArmJoint(Part.LEFT_HAND, ARMED_WRIST, wrist, leftHand);
    }

    void poseSlam(int stage, float frame, boolean quick) {
        boolean sweeping = stage == FourSlam.SWEEP;
        float ready = sweeping ? FourTrident.ease(frame, 0, FourSlam.STRIKE - 2)
                : stage == FourSlam.IMPACT ? 1 - FourTrident.ease(frame, 3, FourSlam.IMPACT_TICKS)
                : stage == FourSlam.REST ? 1 - FourTrident.ease(frame, 0, 8) : 1;
        float lift = sweeping ? FourTrident.ease(frame, FourSlam.STRIKE - 2, FourSlam.STRIKE + 1)
                : 1;
        float overhead = switch (stage) {
            case FourSlam.RISE -> FourTrident.ease(frame, 0, FourSlam.riseTicks(quick));
            case FourSlam.AIM, FourSlam.DIVE, FourSlam.IMPACT -> 1;
            case FourSlam.FALL -> 1 - FourTrident.ease(frame, 0, 5);
            default -> 0;
        };
        float down = stage == FourSlam.DIVE ? FourTrident.ease(frame, 0, FourSlam.DIVE_TICKS)
                : stage == FourSlam.IMPACT ? 1 : 0;
        float coil = stage == FourSlam.AIM ? FourTrident.ease(frame, 0, FourSlam.aimTicks(quick) - 1)
                : stage == FourSlam.DIVE || stage == FourSlam.IMPACT ? 1 : 0;
        float plant = sweeping ? ready * (1 - lift) : 0;
        float snap = sweeping ? ready * lift * (1 - FourTrident.ease(frame, FourSlam.STRIKE, FourSlam.STRIKE + 4)) : 0;
        float crouch = .15F * plant + .20F * ready * down;
        parts[Part.BODY.ordinal()].translate(0, crouch, -.08F * snap)
                .rotateX(.14F * plant - .12F * snap + ready * (-.07F * overhead + .18F * down))
                .rotateY(.20F * plant - .23F * snap);
        var grip = new Vector3f(-.53F, -.14F, .10F).lerp(new Vector3f(-.43F, -1.02F, -.43F), lift)
                .lerp(new Vector3f(-.23F, -1.12F, -.17F + .19F * coil), overhead)
                .lerp(new Vector3f(-.22F, .085F, -.54F), down);
        grip.lerp(TRIDENT_GRIP, 1 - ready);
        var elbow = new Vector3f(-.48F, -.36F, .10F).lerp(new Vector3f(-.51F, -.82F, -.12F), lift)
                .lerp(new Vector3f(-.43F, -.90F, -.02F), overhead)
                .lerp(new Vector3f(-.38F, -.29F, -.33F), down);
        elbow.lerp(TRIDENT_ELBOW, 1 - ready);
        float pitch = Mth.lerp(lift, 2.38F, .36F);
        pitch = Mth.lerp(overhead, pitch, -.04F - .38F * coil);
        pitch = Mth.lerp(down, pitch, 2.83F);
        // Rotate through the front of the body as the blade changes from high guard to the strike.
        var shaft = TRIDENT_TIP.sub(TRIDENT_GRIP, new Vector3f()).normalize();
        var direction = new Vector3f(0, -Mth.cos(pitch), -Mth.sin(pitch))
                .rotateY(Mth.lerp(lift, .64F, -.36F) * (1 - overhead));
        var weapon = new Quaternionf().slerp(new Quaternionf().rotationTo(shaft, direction), ready);
        poseGrip(grip, elbow, weapon);

        float clasp = ready * overhead;
        var leftHand = new Quaternionf().slerp(new Quaternionf().rotationTo(0, 1, 0, -1, 0, 0), clasp);
        var palm = weapon.transform(shaft.mul(.18F)).add(grip);
        var wrist = new Vector3f(ARMED_WRIST).lerp(palm.sub(
                leftHand.transform(ARMED_PALM.sub(ARMED_WRIST, new Vector3f()))), clasp);
        var leftElbow = new Vector3f(.19F, -.98F, -.19F).lerp(new Vector3f(.24F, -.26F, -.35F), down);
        leftElbow.lerp(ARMED_ELBOW, 1 - clasp);
        poseLeftArm(leftElbow, wrist, leftHand);

        float tuck = ready * overhead * (1 - down);
        poseLeg(SUPPORT, 0, 0, 0, crouch, .10F * ready + .13F * plant, 0, .35F * tuck, .06F * tuck + .05F * snap, 1);
        poseLeg(FREE, 0, 0, 0, crouch, -.11F * ready - .11F * plant, 0, .52F * tuck, .10F * tuck, 1);
    }

    void poseVolley(float frame, float pitch) {
        float strength = FourTrident.ease(frame, 0, 10) * (1 - FourTrident.ease(frame, FourVolley.LAST, FourVolley.END));
        var grip = new Vector3f(TRIDENT_GRIP).lerp(new Vector3f(-.39F, -.62F, -.36F), strength);
        var elbow = new Vector3f(TRIDENT_ELBOW).lerp(new Vector3f(-.49F, -.59F, -.13F), strength);
        float angle = pitch * Mth.DEG_TO_RAD;
        var forward = new Vector3f(0, Mth.sin(angle), -Mth.cos(angle));
        var shaft = TRIDENT_TIP.sub(TRIDENT_GRIP, new Vector3f()).normalize();
        var weapon = new Quaternionf().slerp(new Quaternionf().rotationTo(shaft, forward), strength);
        poseGrip(grip, elbow, weapon);
    }

    void poseDisc(float frame, int side) {
        float windup = FourTrident.ease(frame, -7, -3);
        float release = FourTrident.ease(frame, -3, 1);
        float ready = windup * (1 - FourTrident.ease(frame, 1, 6));
        if (ready <= 0) return;
        float angle = side * Mth.lerp(release, -.70F, 1.22F);
        float pitch = Mth.lerp(release, .37F, .035F);
        var direction = new Vector3f(-Mth.sin(angle) * Mth.cos(pitch), -Mth.sin(pitch), -Mth.cos(angle) * Mth.cos(pitch));
        var shaft = TRIDENT_TIP.sub(TRIDENT_GRIP, new Vector3f()).normalize();
        var grip = new Vector3f(TRIDENT_GRIP).lerp(new Vector3f(
                -.33F - .22F * side * release, -.53F + .13F * release, -.29F - .25F * release), ready);
        var elbow = new Vector3f(TRIDENT_ELBOW).lerp(new Vector3f(
                -.48F - .08F * side * release, -.54F, -.09F - .13F * release), ready);
        poseGrip(grip, elbow, new Quaternionf().slerp(new Quaternionf().rotationTo(shaft, direction), ready));
    }

    void poseTempest(int stage, float frame) {
        float plant = stage == FourTempest.STOMP ? FourTrident.ease(frame, 0, FourTempest.PLANT) : 0;
        float air = stage == FourTempest.RISE ? FourTrident.ease(frame, 0, 7)
                : stage == FourTempest.CHARGE || stage == FourTempest.LIVE ? 1
                : stage == FourTempest.FALL ? 1 - FourTrident.ease(frame, 0, 9) : 0;
        float land = stage == FourTempest.REST ? 1 - FourTrident.ease(frame, 0, 11) : 0;
        float crouch = .14F * plant + .10F * land;
        parts[Part.BODY.ordinal()].translation(0, crouch - .035F * air, 0).rotateX(.13F * plant - .065F * air);
        var grip = new Vector3f(TRIDENT_GRIP).lerp(new Vector3f(-.48F, -1.10F, -.18F), air);
        var elbow = new Vector3f(TRIDENT_ELBOW).lerp(new Vector3f(-.53F, -.85F, -.075F), air);
        poseGrip(grip, elbow, new Quaternionf().rotateZ(-.13F * air).rotateX(.085F * air));
        pivotChild(Part.ARM_B, Part.BODY, ARMED_SHOULDER, new Quaternionf().rotateZ(-.46F * air));
        var leftElbow = new Vector3f(ARMED_ELBOW).lerp(new Vector3f(.47F, -.47F, .12F), air);
        poseArmJoint(Part.LEFT_FOREARM, ARMED_ELBOW, leftElbow, new Quaternionf().rotateZ(-.27F * air));
        var wrist = new Vector3f(ARMED_WRIST).lerp(new Vector3f(.67F, -.17F, .075F), air);
        poseArmJoint(Part.LEFT_HAND, ARMED_WRIST, wrist, new Quaternionf().rotateZ(-.23F * air));
        parts[Part.LAP.ordinal()].translation(0, .03F * plant, 0);
        transform(Part.COAT, WAIST, WAIST, new Quaternionf().rotateX(.16F * air));
        float stomp = plant * (1 - FourTrident.ease(frame, 4, FourTempest.PLANT));
        poseLeg(SUPPORT, 0, 0, 0, crouch, -.08F * plant, 0, .48F * air, .16F * stomp, 1);
        poseLeg(FREE, 0, 0, 0, crouch, .08F * plant, 0, .64F * air, 0, 1);
    }

    private void poseTrident(float swing, float sweep, float slash, float twist, float drawBack) {
        var shaft = parts[Part.TRIDENT.ordinal()];
        if (swing == 0) {
            shaft.set(parts[Part.BODY.ordinal()]);
            parts[Part.ARM_A.ordinal()].set(shaft);
            parts[Part.RIGHT_FOREARM.ordinal()].set(shaft);
            return;
        }
        float angle = Mth.DEG_TO_RAD * (Mth.lerp(sweep, 70, -70) + 47 * drawBack + 125 * slash) - twist;
        float elevation = Mth.DEG_TO_RAD * (Mth.lerp(sweep, 12, -18) + 34 * drawBack + 58 * slash);
        float flat = Mth.cos(elevation);
        var direction = new Vector3f(-Mth.sin(angle) * flat, -Mth.sin(elevation), -Mth.cos(angle) * flat);
        var grip = new Vector3f(TRIDENT_GRIP).lerp(new Vector3f(
                Mth.lerp(sweep, -.64F, -.38F) - .16F * slash,
                Mth.lerp(sweep, -.55F, -.47F) - .13F * slash,
                Mth.lerp(sweep, .12F, -.48F) - .045F * slash - .12F * (1 - drawBack) * (1 - sweep)), swing);
        var elbow = new Vector3f(TRIDENT_ELBOW).lerp(new Vector3f(
                -.45F + .11F * sweep, -.51F + .015F * sweep, .10F - .22F * sweep), swing);
        var weapon = new Quaternionf().slerp(new Quaternionf().rotationTo(0, -1, 0,
                direction.x, direction.y, direction.z), swing);
        poseGrip(grip, elbow, weapon);
    }

    private void poseGrip(Vector3f grip, Vector3f elbow, Quaternionf weapon) {
        var upper = new Quaternionf().rotationTo(TRIDENT_ELBOW.sub(TRIDENT_SHOULDER, new Vector3f()),
                elbow.sub(TRIDENT_SHOULDER, new Vector3f()));
        var forearm = new Quaternionf().rotationTo(TRIDENT_GRIP.sub(TRIDENT_ELBOW, new Vector3f()),
                grip.sub(elbow, new Vector3f()));
        pivotChild(Part.ARM_A, Part.BODY, TRIDENT_SHOULDER, upper);
        poseArmJoint(Part.RIGHT_FOREARM, TRIDENT_ELBOW, elbow, forearm);
        poseArmJoint(Part.TRIDENT, TRIDENT_GRIP, grip, weapon);
    }

    Vector3f tridentTip() { return parts[Part.TRIDENT.ordinal()].transformPosition(TRIDENT_TIP, a); }

    Vector3f tridentGrip() { return parts[Part.TRIDENT.ordinal()].transformPosition(TRIDENT_GRIP, a); }

    private void poseLeg(Leg leg, float phase, float gait, float rest, float hipDrop, float rearOffset,
                         float lateral, float leap, float extraLift, float travel) {
        phase %= 1F;
        boolean free = leg == FREE;
        float sideStep = Math.abs(lateral);
        float strideLength = FourMotion.STRIDE_LENGTH
                + (FourMotion.SIDE_STRIDE_LENGTH - FourMotion.STRIDE_LENGTH) * sideStep;
        float swing = Math.max(0F, (phase - CONTACT) / (1F - CONTACT));
        float halfContact = strideLength * CONTACT * .5F;
        // During contact the ankle travels back one block in model space per block walked.
        float depth = strideLength * phase - halfContact;
        if (phase > CONTACT) {
            depth = halfContact * (1F - 2F * smooth(0F, 1F, swing))
                    + strideLength * (1F - CONTACT) * swing * (1F - swing) * (1F - 2F * swing);
        }
        float lift = (float) Math.sin(swing * Math.PI);
        var hip = new Vector3f(leg.hip()).add(0, hipDrop, 0);
        var thighVector = new Vector3f(leg.knee()).sub(leg.hip());
        var calfVector = new Vector3f(leg.ankle()).sub(leg.knee());

        // Solve the knee in the sagittal plane so the stance foot stays at sole height.
        float y = leg.ankle().y - hip.y - .125F * lift * lift * gait - (free ? .13F : .17F) * leap - extraLift;
        float z = leg.ankle().z - hip.z + depth * gait * (1F - sideStep) * travel + rearOffset
                + (free ? .065F : -.055F) * sideStep * gait + (free ? .11F : -.075F) * leap;
        float sideOffset = -.78F * lateral * depth * gait;
        float sideRoll = (float) -Math.atan2(sideOffset, y);
        y = (float) Math.hypot(y, sideOffset);
        float upper = (float) Math.hypot(thighVector.y, thighVector.z);
        float lower = (float) Math.hypot(calfVector.y, calfVector.z);
        float reach = clamp((float) Math.hypot(y, z), upper - lower + .001F, upper + lower - .00001F);
        float axis = (float) Math.atan2(z, y);
        float upperAngle = axis - (float) Math.acos(clamp(
                (upper * upper + reach * reach - lower * lower) / (2F * upper * reach), -1F, 1F));
        float lowerAngle = axis + (float) Math.acos(clamp(
                (lower * lower + reach * reach - upper * upper) / (2F * lower * reach), -1F, 1F));
        float thighPitch = upperAngle - (float) Math.atan2(thighVector.z, thighVector.y);
        float calfPitch = lowerAngle - (float) Math.atan2(calfVector.z, calfVector.y);

        float restThigh = -(free ? .12F : .027F) * rest;
        float restRoll = (free ? .124F : -.019F) * rest;
        Quaternionf thigh = new Quaternionf().rotateZ(sideRoll)
                .rotateAxis(thighPitch + restThigh, STEP_AXIS).rotateZ(restRoll);
        Quaternionf calf = new Quaternionf(thigh).rotateAxis(
                calfPitch - thighPitch + (free ? .16F : .039F) * rest, STEP_AXIS);
        float rollOff = .16F * (float) Math.sin(swing * CYCLE) * lift * gait;
        Quaternionf foot = new Quaternionf().rotationAxis(rollOff + (free ? .12F : 0F) * rest, STEP_AXIS);
        Vector3f knee = thigh.transform(thighVector).add(hip);
        Vector3f ankle = calf.transform(calfVector).add(knee);
        transform(leg.upper(), leg.hip(), hip, thigh);
        transform(leg.lower(), leg.knee(), knee, calf);
        transform(leg.boot(), leg.ankle(), ankle, foot);
    }

    Vector3f clapCenter() {
        parts[Part.RIGHT_HAND.ordinal()].transformPosition(RIGHT_PALM, a);
        parts[Part.LEFT_HAND.ordinal()].transformPosition(-RIGHT_PALM.x, RIGHT_PALM.y, RIGHT_PALM.z, b);
        return a.add(b).mul(.5F);
    }

    Vector3f leftPalm() {
        return parts[Part.LEFT_HAND.ordinal()].transformPosition(-RIGHT_PALM.x, RIGHT_PALM.y, RIGHT_PALM.z, a);
    }

    Vector3f armedPalm() {
        return parts[Part.LEFT_HAND.ordinal()].transformPosition(ARMED_PALM, a);
    }

    Vector3f rightPalm() {
        return parts[Part.RIGHT_HAND.ordinal()].transformPosition(RIGHT_PALM, a);
    }

    Vector3f kickFoot() {
        return parts[FREE.boot().ordinal()].transformPosition(FREE.ankle(), a);
    }

    void skin(Binding binding, float[] rest, float[] result) {
        int[] joints = binding.joints();
        float[] weights = binding.weights();
        a.zero();
        for (int i = 0; i < joints.length; i++) {
            parts[joints[i]].transformPosition(rest[0], rest[1], rest[2], b);
            a.fma(weights[i], b);
        }
        result[0] = a.x;
        result[1] = a.y;
        result[2] = a.z;
        a.zero();
        for (int i = 0; i < joints.length; i++) {
            parts[joints[i]].transformDirection(rest[3], rest[4], rest[5], b);
            a.fma(weights[i], b);
        }
        a.normalize();
        result[3] = a.x;
        result[4] = a.y;
        result[5] = a.z;
    }

    static float groundOffset(float sole) {
        if (!Float.isFinite(sole)) return 0F;
        return clamp(SOLE - sole, -.09F, .065F);
    }

    private void pivotChild(Part part, Part parent, Vector3f center, Quaternionf rotation) {
        parts[part.ordinal()].set(parts[parent.ordinal()])
                .translate(center).rotate(rotation).translate(-center.x, -center.y, -center.z);
    }

    private void transform(Part part, Vector3f origin, Vector3f target, Quaternionf rotation) {
        parts[part.ordinal()].translation(target).rotate(rotation).translate(-origin.x, -origin.y, -origin.z);
    }

    private static Vector3f point(float x, float depth, float height) {
        return new Vector3f(x * SCALE, SOLE - (height - SOURCE_FLOOR) * SCALE, depth * SCALE);
    }

    private static Vector3f vector(Vec3 point) { return new Vector3f((float) point.x, (float) point.y, (float) point.z); }

    private static float valueAt(float value, float min, float max, float from, float to) {
        float t = clamp((value - min) / (max - min), 0, 1);
        return from + (to - from) * t;
    }

    private static float distance(float x, float z, float height, float[] heights, float[] sides, float[] depths) {
        float dx = x - valueAt(height, heights, sides);
        float dz = z - valueAt(height, heights, depths);
        return (float) Math.sqrt(dx * dx + dz * dz);
    }

    private static float valueAt(float height, float[] heights, float[] values) {
        for (int i = 1; i < heights.length; i++) {
            if (height <= heights[i]) {
                float t = clamp((height - heights[i - 1]) / (heights[i] - heights[i - 1]), 0F, 1F);
                return values[i - 1] + t * (values[i] - values[i - 1]);
            }
        }
        return values[values.length - 1];
    }

    private static float smooth(float min, float max, float value) {
        float t = clamp((value - min) / (max - min), 0F, 1F);
        return t * t * (3F - 2F * t);
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
