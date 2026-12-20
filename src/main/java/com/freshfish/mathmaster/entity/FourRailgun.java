package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.init.ModSounds;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Electromagnetic cannon. The server owns aim, path and damage. */
public final class FourRailgun {
    public static final int TRACK_TICKS = 30;
    public static final int FIRE_TICK = TRACK_TICKS + 7;
    public static final int RECOVERY_TICKS = 8;
    public static final int BEAM_TICKS = 40;
    public static final int SHAKE_TICKS = 10;
    public static final double SHAKE_RADIUS = 16;
    public static final double BEAM_RADIUS = 1;
    private static final int COOLDOWN_TICKS = 60;
    private static final int RAISE_TICKS = 8;
    private static final Timing FIRST_FORM = new Timing(TRACK_TICKS, FIRE_TICK, RAISE_TICKS, RECOVERY_TICKS);
    private static final Timing ARMED_FORM = new Timing(23, 28, 5, 5);
    private static final Vec3 SHOULDER = new Vec3(-.2292646, -.82634, -.0395283);
    public static final Vec3 RIGHT_WRIST = new Vec3(-.615, -.034, -.117);
    private static final Vec3 PALM = new Vec3(-.655, .056, -.129);
    private static final Quaternionf PALM_FORWARD = palmForwardRotation();

    private final FourEntity owner;
    private Player target;
    private int elapsed = -1;
    private int cooldown;
    private float yaw;
    private float pitch;

    public record Timing(int track, int fire, int raise, int recovery) {}

    public static Timing timing(boolean armed) { return armed ? ARMED_FORM : FIRST_FORM; }

    FourRailgun(FourEntity owner) {
        this.owner = owner;
    }

    void tick() {
        Timing timing = timing(owner.isArmedForm());
        boolean fired = elapsed >= timing.fire();
        boolean airborne = owner.aerialStage() == FourAerial.CANNON;
        boolean canCharge = owner.canPursue()
                && (owner.hasCombatSupport() || airborne || FourDuel.leapDirection(owner.duelMotion()) != 0);
        if (fired ? !owner.isAlive() || owner.isChangingForm() : !canCharge) {
            if (elapsed >= 0) reset();
            return;
        }
        if (cooldown > 0) {
            int step = elapsed >= timing.fire() && elapsed < timing.fire() + timing.recovery() ? 1 : owner.attackCooldownStep();
            cooldown = Math.max(0, cooldown - step);
        }
        if (elapsed < 0) return;
        elapsed++;
        if (elapsed <= timing.track()) {
            if (!BossCombat.valid(owner, target, FourDuel.TARGET_RANGE + (airborne ? FourAerial.HEIGHT : 0))) {
                reset();
                return;
            }
            track(target.getBoundingBox().getCenter());
        }
        if (elapsed >= timing.fire() + BEAM_TICKS) {
            clear();
            return;
        }
        if (elapsed < timing.fire() + timing.recovery()) faceLockedDirection();
        if (elapsed == timing.fire()) {
            fire();
            cooldown = timing.recovery() + COOLDOWN_TICKS;
            target = null;
        }
        owner.setRailgunFrame(elapsed + 1);
    }

    boolean ready() {
        return elapsed < 0 && cooldown == 0;
    }

    void start(Player player) {
        if (owner.isArmedForm() && (owner.isPortalHandBusy() || owner.tridentFrame() != 0 || owner.thrustFrame() != 0)) return;
        target = player;
        elapsed = 0;
        owner.prepareDuelCast();
        track(target.getBoundingBox().getCenter());
        faceLockedDirection();
        owner.setRailgunFrame(1);
    }

    void reset() {
        clear();
        cooldown = COOLDOWN_TICKS;
    }

    private void clear() {
        elapsed = -1;
        target = null;
        owner.setRailgunFrame(0);
        owner.setRailgunPath(List.of());
    }

    private void track(Vec3 position) {
        Vec3 delta = position.subtract(owner.position().add(0, 2.25, 0));
        setAim(delta);
        // Correct the aim for the offset of the raised palm.
        for (int i = 0; i < 2; i++) {
            setAim(position.subtract(muzzle(owner.position(), yaw - owner.portalTorsoTurn(), yaw, pitch, 1, owner.isArmedForm())));
        }
    }

    private void setAim(Vec3 delta) {
        if (delta.lengthSqr() < 1e-6) return;
        yaw = (float) Math.toDegrees(Math.atan2(-delta.x, delta.z));
        pitch = (float) -Math.toDegrees(Math.atan2(delta.y, delta.horizontalDistance()));
    }

    private void faceLockedDirection() {
        float body = yaw - owner.portalTorsoTurn();
        owner.setYRot(body);
        owner.setYBodyRot(body);
        owner.setYHeadRot(yaw);
        owner.setXRot(pitch);
    }

    private void fire() {
        Vec3 direction = Vec3.directionFromRotation(pitch, yaw);
        Vec3 origin = muzzle(owner.position(), owner.yBodyRot, yaw, pitch, 1, owner.isArmedForm());
        List<Vec3> path = FourRailgunPath.trace(owner, origin, direction);
        owner.setRailgunPath(path);
        FourRailgunPath.damage(owner, path);
        owner.playSound(ModSounds.GEOMETRY_BEAM_FIRE.get(), .85F, 1.15F);
    }

    public static float poseStrength(float elapsed, Timing timing) {
        float amount = elapsed < timing.fire() ? elapsed / timing.raise()
                : 1 - (elapsed - timing.fire()) / timing.recovery();
        float t = Mth.clamp(amount, 0, 1);
        return t * t * (3 - 2 * t);
    }

    public static Quaternionf rightArmRotation(float pitch) {
        return new Quaternionf().rotateX((float) Math.toRadians(pitch - 84)).rotateZ(-.27F);
    }

    public static Quaternionf rightPalmRotation(float pitch) {
        return new Quaternionf().rotateX(pitch * Mth.DEG_TO_RAD).mul(PALM_FORWARD);
    }

    private static Quaternionf palmForwardRotation() {
        // The imported hand hangs palm-in. Map its palm and finger axes to
        // forward and up in the model before applying the current aim pitch.
        var normal = new Vector3f(.87F, -.39F, -.32F).normalize();
        var fingers = new Vector3f(-.25F, .95F, -.08F);
        fingers.fma(-fingers.dot(normal), normal).normalize();
        var rest = new Matrix3f().setColumn(0, fingers)
                .setColumn(1, normal.cross(fingers, new Vector3f())).setColumn(2, normal);
        var raised = new Matrix3f().setColumn(0, new Vector3f(0, -1, 0))
                .setColumn(1, new Vector3f(-1, 0, 0)).setColumn(2, new Vector3f(0, 0, -1));
        return new Quaternionf().setFromNormalized(raised.mul(rest.transpose()));
    }

    public static Vec3 muzzle(Vec3 feet, float yaw, float pitch, float strength) {
        return muzzle(feet, yaw, yaw, pitch, strength);
    }

    public static Vec3 muzzle(Vec3 feet, float bodyYaw, float aimYaw, float pitch, float strength) {
        return muzzle(feet, bodyYaw, aimYaw, pitch, strength, false);
    }

    public static Vec3 muzzle(Vec3 feet, float bodyYaw, float aimYaw, float pitch, float strength, boolean armed) {
        if (armed) {
            return FourArmedArm.muzzle(feet, bodyYaw, aimYaw, pitch, strength);
        }
        var turn = new Quaternionf().rotateY(Mth.wrapDegrees(aimYaw - bodyYaw) * Mth.DEG_TO_RAD);
        Quaternionf arm = new Quaternionf().rotateZ(-.10F).slerp(new Quaternionf(turn).mul(rightArmRotation(pitch)), strength);
        Vec3 wrist = SHOULDER.add(rotate(arm, RIGHT_WRIST.subtract(SHOULDER)));
        Quaternionf hand = new Quaternionf(arm).slerp(turn.mul(rightPalmRotation(pitch)), strength);
        Vec3 point = wrist.add(rotate(hand, PALM.subtract(RIGHT_WRIST)));
        return feet.add(new Vec3(point.x, 1.501 - point.y, -point.z).yRot(-bodyYaw * Mth.DEG_TO_RAD))
                .add(Vec3.directionFromRotation(pitch, aimYaw).scale(.095 * strength));
    }

    private static Vec3 rotate(Quaternionf rotation, Vec3 point) {
        var vector = rotation.transform(new Vector3f((float) point.x, (float) point.y, (float) point.z));
        return new Vec3(vector.x, vector.y, vector.z);
    }
}
