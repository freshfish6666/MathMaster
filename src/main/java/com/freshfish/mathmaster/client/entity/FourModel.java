package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.FourClaw;
import com.freshfish.mathmaster.entity.FourDisc;
import com.freshfish.mathmaster.entity.FourEntity;
import com.freshfish.mathmaster.entity.FourPortal;
import com.freshfish.mathmaster.entity.FourRailgun;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import net.minecraft.client.model.EntityModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Baked per-face UVs with client-side deformation through vanilla entity buffers. */
public final class FourModel extends EntityModel<FourEntity> {
    private static final ResourceLocation MESH = ResourceLocation.fromNamespaceAndPath(
            MathMaster.MODID, "models/entity/four.mesh.json");
    private static final ResourceLocation ARMED_MESH = ResourceLocation.fromNamespaceAndPath(
            MathMaster.MODID, "models/entity/four_armed.mesh.json");
    private final boolean armed;
    private final float[][] vertices;
    private final Surface[] vertexSurfaces;
    private final Surface[] surfaces;
    private final Surface[] trimAnchors;
    private final Surface[] soles;
    private final FourRig rig = new FourRig();
    private float groundOffset;

    private record SurfaceKey(float x, float y, float z, float nx, float ny, float nz) {}

    private record Surface(float[] rest, float[] posed, float[] rendered, FourRig.Binding binding) {
        Surface(SurfaceKey key, FourRig.Binding binding) {
            this(new float[]{key.x(), key.y(), key.z(), key.nx(), key.ny(), key.nz()}, new float[6], new float[6], binding);
            System.arraycopy(rest, 0, posed, 0, rest.length);
        }
    }

    public FourModel(ResourceManager resources, boolean armed) {
        this.armed = armed;
        ResourceLocation mesh = armed ? ARMED_MESH : MESH;
        try (var reader = resources.getResourceOrThrow(mesh).openAsReader()) {
            var data = JsonParser.parseReader(reader).getAsJsonObject();
            if (data.get("format").getAsInt() != 1) throw new IOException("Unsupported Four mesh format");
            var array = data.getAsJsonArray("vertices");
            if (array.isEmpty() || array.size() % 4 != 0 || array.size() > (armed ? 320_000 : 100_000))
                throw new IOException("Invalid Four mesh vertex count");
            vertices = new float[array.size()][8];
            vertexSurfaces = new Surface[vertices.length];
            for (int i = 0; i < vertices.length; i++) {
                var row = array.get(i).getAsJsonArray();
                if (row.size() != 8) throw new IOException("Invalid Four mesh vertex");
                for (int j = 0; j < 8; j++) {
                    float value = row.get(j).getAsFloat();
                    if (!Float.isFinite(value)) throw new IOException("Non-finite Four mesh vertex");
                    vertices[i][j] = value;
                }
            }
            FourRig.Binding[] weights = FourRigWeights.bindMesh(vertices, armed);
            var unique = new HashMap<SurfaceKey, Surface>();
            var poses = new ArrayList<Surface>();
            for (int i = 0; i < vertices.length; i++) {
                var binding = weights[i];
                float[] v = vertices[i];
                var key = new SurfaceKey(v[0], v[1], v[2], v[5], v[6], v[7]);
                vertexSurfaces[i] = unique.computeIfAbsent(key, value -> {
                    var surface = new Surface(value, binding);
                    poses.add(surface);
                    return surface;
                });
            }
            surfaces = poses.toArray(Surface[]::new);
            soles = poses.stream().filter(surface -> surface.binding().sole()).toArray(Surface[]::new);
            trimAnchors = new Surface[]{nearestSurface(-.40F, -.70F, -.19F),
                    nearestSurface(.40F, -.70F, -.19F), nearestSurface(0, -.35F, -.31F)};
        } catch (IOException | RuntimeException e) {
            throw new IllegalStateException("Cannot load MathMaster digit four mesh " + mesh, e);
        }
    }

    @Override public void setupAnim(FourEntity entity, float swing, float amount, float age, float yaw, float pitch) {
        setupPose(entity, age, yaw, pitch);
        for (Surface surface : surfaces) skin(surface);
        updateGroundOffset();
    }

    void setupEffectAnchors(FourEntity entity, float partial) {
        float yaw = Mth.rotLerp(partial, entity.yBodyRotO, entity.yBodyRot);
        float head = Mth.rotLerp(partial, entity.yHeadRotO, entity.getYHeadRot());
        setupPose(entity, entity.tickCount + partial, Mth.wrapDegrees(head - yaw), entity.getViewXRot(partial));
        for (Surface surface : trimAnchors) skin(surface);
        for (Surface surface : soles) skin(surface);
        updateGroundOffset();
    }

    private void setupPose(FourEntity entity, float age, float yaw, float pitch) {
        float partialTick = age - entity.tickCount;
        var motion = entity.getMotionPose(partialTick);
        int frame = entity.railgunFrame();
        float cast = frame == 0 ? 0 : FourRailgun.poseStrength(frame - 1 + partialTick, FourRailgun.timing(armed));
        int portal = entity.portalFrame();
        float portalAge = portal - 1 + partialTick;
        float gate = portal == 0 ? 0 : FourPortal.poseStrength(portalAge, FourPortal.timing(armed));
        float bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
        float gateYaw = Mth.wrapDegrees(entity.portalAimYaw() - bodyYaw);
        if (armed) {
            float trident = entity.tridentFrame() == 0 ? -1 : entity.tridentFrame() - 1 + partialTick;
            if (entity.tempestStage() != 0) rig.poseTempest(entity.tempestStage(), entity.tempestFrame() + partialTick);
            else if (entity.thrustFrame() != 0) rig.poseThrust(entity.thrustFrame() - 1 + partialTick);
            else rig.poseArmed(motion, age, Math.max(cast, gate), gate > 0 ? gateYaw : yaw,
                        gate > 0 ? entity.portalAimPitch() : pitch, trident, gate > 0 ? FourPortal.toss(portalAge) : 0);
            if (entity.volleyFrame() != 0) rig.poseVolley(entity.volleyFrame() - 1 + partialTick, pitch);
            if (entity.parryStage() != 0) rig.poseParry(entity.parryStage(), entity.parryFrame() + partialTick);
            if (entity.summonFrame() != 0) rig.poseArmedSummon(entity.summonFrame() - 1 + partialTick);
            if (entity.slamStage() != 0) rig.poseSlam(entity.slamStage(), entity.slamFrame() + partialTick, entity.slamQuick());
            if (entity.discFrame() != 0) {
                float time = entity.discFrame() - 1 + partialTick;
                boolean second = entity.discDouble() && time >= FourDisc.SECOND - FourDisc.SECOND_WINDUP;
                rig.poseDisc(time - (second ? FourDisc.SECOND : FourDisc.FIRST), entity.discSide() * (second ? -1 : 1));
            }
        } else {
            int summon = entity.summonFrame();
            int aerial = entity.aerialStage();
            float aerialTime = entity.aerialFrame() + partialTick;
            float plasmaTime = entity.plasmaFrame() + partialTick;
            int clawStage = entity.clawStage();
            Vec3 clawLook = null;
            if (clawStage == FourClaw.HOLD_STAGE
                    && entity.level().getEntity(entity.clawTarget()) instanceof Player victim) {
                clawLook = victim.getEyePosition(partialTick).subtract(entity.getEyePosition(partialTick))
                        .yRot(bodyYaw * Mth.DEG_TO_RAD);
            }
            rig.pose(motion, age, yaw, pitch, entity.getRestProgress(partialTick), cast,
                    summon == 0 ? -1F : summon - 1 + partialTick, aerial, aerialTime, gate, gateYaw,
                    entity.portalAimPitch(), entity.plasmaStage(), plasmaTime,
                    entity.soulPalmFrame() == 0 ? -1F : entity.soulPalmFrame() - 1 + partialTick,
                    clawStage, entity.clawAge() + partialTick, entity.clawRight(),
                    Mth.wrapDegrees(entity.clawYaw() - bodyYaw), clawLook);
        }
    }

    private void skin(Surface surface) {
        rig.skin(surface.binding(), surface.rest(), surface.posed());
    }

    private void updateGroundOffset() {
        float sole = Float.NEGATIVE_INFINITY;
        for (Surface surface : soles) sole = Math.max(sole, surface.posed()[1]);
        groundOffset = FourRig.groundOffset(sole);
    }

    Vec3 clapCenter() {
        var point = rig.clapCenter();
        return new Vec3(point.x, 1.501F - point.y - groundOffset, -point.z);
    }

    Vec3 leftPalm() {
        var point = armed ? rig.armedPalm() : rig.leftPalm();
        return new Vec3(point.x, 1.501F - point.y - groundOffset, -point.z);
    }

    Vec3 tridentTip() {
        var tip = rig.tridentTip();
        return new Vec3(tip.x, 1.501F - tip.y - groundOffset, -tip.z);
    }

    Vec3 tridentGrip() {
        var grip = rig.tridentGrip();
        return new Vec3(grip.x, 1.501F - grip.y - groundOffset, -grip.z);
    }

    Vec3 rightPalm() {
        var point = rig.rightPalm();
        return new Vec3(point.x, 1.501F - point.y - groundOffset, -point.z);
    }

    Vec3 kickFoot() {
        var point = rig.kickFoot();
        return new Vec3(point.x, 1.501F - point.y - groundOffset, -point.z);
    }

    Vec3 trimGlow(int index) {
        float[] p = trimAnchors[index].posed();
        return new Vec3(p[0] + .035F * p[3], 1.501F - p[1] - groundOffset - .035F * p[4],
                -p[2] - .035F * p[5]);
    }

    private Surface nearestSurface(float x, float y, float z) {
        Surface nearest = surfaces[0];
        float best = Float.POSITIVE_INFINITY;
        for (Surface surface : surfaces) {
            float[] p = surface.rest();
            float dx = p[0] - x, dy = p[1] - y, dz = p[2] - z;
            float distance = dx * dx + dy * dy + dz * dz;
            if (distance < best) {
                best = distance;
                nearest = surface;
            }
        }
        return nearest;
    }

    @Override public void renderToBuffer(PoseStack pose, VertexConsumer sink, int light, int overlay, int color) {
        var current = pose.last();
        var position = new Vector3f();
        var normal = new Vector3f();
        // UV seams share the same transformed position and normal.
        for (Surface surface : surfaces) {
            float[] p = surface.posed();
            current.pose().transformPosition(p[0], p[1] + groundOffset, p[2], position);
            current.transformNormal(p[3], p[4], p[5], normal);
            float[] transformed = surface.rendered();
            transformed[0] = position.x;
            transformed[1] = position.y;
            transformed[2] = position.z;
            transformed[3] = normal.x;
            transformed[4] = normal.y;
            transformed[5] = normal.z;
        }
        for (int i = 0; i < vertices.length; i++) {
            float[] v = vertices[i];
            float[] p = vertexSurfaces[i].rendered();
            sink.addVertex(p[0], p[1], p[2], color, v[3], v[4], overlay, light, p[3], p[4], p[5]);
        }
    }
}
