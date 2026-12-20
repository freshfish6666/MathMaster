package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.entity.AlgebraCondemnedEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Native Minecraft cuboids with independent neck, shoulder and wing-root animation pivots. */
public final class AlgebraCondemnedModel extends HierarchicalModel<AlgebraCondemnedEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath("mathmaster", "algebra_condemned"), "main");
    private static final String[] GROUPS = {"torso", "mask", "core", "left_arm", "right_arm",
            "left_wing", "right_wing", "lower_body"};
    private final ModelPart root;

    public AlgebraCondemnedModel(ModelPart root) {
        this.root = root;
        // Rebase the generated flat groups without moving any resting vertex or editing the asset.
        rebase("mask", 0, -22, -2);
        rebase("left_wing", -10, -21, 4);
        rebase("right_wing", 10, -21, 4);
        rebase("left_arm", -12, -18, -2);
        rebase("right_arm", 12, -18, -2);
    }

    private void rebase(String name, float x, float y, float z) {
        ModelPart part = root.getChild(name);
        float sin = (float)Math.sin(part.xRot), cos = (float)Math.cos(part.xRot);
        part.x += x; part.y += cos * y - sin * z; part.z += sin * y + cos * z;
        part.setInitialPose(part.storePose());
        part.getAllParts().skip(1).forEach(child -> {
            child.x -= x; child.y -= y; child.z -= z;
            child.setInitialPose(child.storePose());
        });
    }
    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        AlgebraCondemnedMesh.addTo(mesh.getRoot());
        return LayerDefinition.create(mesh, 256, 256);
    }
    @Override public ModelPart root() { return root; }
    @Override public void setupAnim(AlgebraCondemnedEntity entity, float swing, float amount,
            float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float partial = Mth.clamp(age - entity.tickCount, 0, 1);
        float elapsed = entity.roarElapsed(partial);
        // 12 ticks raising, 36 ticks strained hold, 12 ticks returning to the original hunched pose.
        float weight = elapsed < 0 || elapsed >= AlgebraCondemnedEntity.ROAR_DURATION ? 0
                : smooth(Math.min(elapsed / 12, (AlgebraCondemnedEntity.ROAR_DURATION - elapsed) / 12));
        float restElapsed = entity.chargeRestElapsed(partial);
        float restWeight = restElapsed < 0 ? 0 : smooth(Math.min(restElapsed / 6,
                (entity.restTotalTicks() - restElapsed) / 6));
        applyFlight(entity, age, yaw, pitch, entity.flightBlend(partial) * (1 - weight) * (1 - restWeight));
        applyCharge(entity);
        applyRest(restWeight);
        if (weight == 0) return;
        float strain = weight * Mth.sin(elapsed * 2.15F);
        float straighten = (-8 * weight + .7F * strain) * Mth.DEG_TO_RAD;
        for (String group : GROUPS) {
            if (group.equals("lower_body")) continue;
            ModelPart part = root.getChild(group);
            float y = part.y + 2, z = part.z - 3;
            part.y = -2 + Mth.cos(straighten) * y - Mth.sin(straighten) * z;
            part.z = 3 + Mth.sin(straighten) * y + Mth.cos(straighten) * z;
            part.xRot += straighten;
        }
        ModelPart head = root.getChild("mask");
        head.xRot += (-55 * weight + 1.6F * strain) * Mth.DEG_TO_RAD;
        head.yRot += .8F * weight * Mth.sin(elapsed * 1.37F) * Mth.DEG_TO_RAD;
        head.zRot += .6F * strain * Mth.DEG_TO_RAD;
        for (String side : new String[]{"left", "right"}) {
            float sign = side.equals("left") ? 1 : -1;
            ModelPart wing = root.getChild(side + "_wing");
            wing.zRot += sign * (52 * weight + 1.2F * strain) * Mth.DEG_TO_RAD;
            wing.yRot += sign * 12 * weight * Mth.DEG_TO_RAD;
            root.getChild(side + "_arm").zRot += sign * 12 * weight * Mth.DEG_TO_RAD;
        }
    }

    private void applyRest(float weight) {
        root.getChild("mask").xRot += 24 * weight * Mth.DEG_TO_RAD;
        for (String side : new String[]{"left", "right"}) {
            float sign = side.equals("left") ? 1 : -1;
            ModelPart wing = root.getChild(side + "_wing");
            wing.zRot -= sign * 18 * weight * Mth.DEG_TO_RAD;
            wing.yRot -= sign * 6 * weight * Mth.DEG_TO_RAD;
        }
    }

    private void applyCharge(AlgebraCondemnedEntity entity) {
        if (entity.chargePhase() == 0) return;
        float lean = (entity.chargePhase() == 1 ? -6 : Mth.clamp(entity.getXRot(), -40, 40)) * Mth.DEG_TO_RAD;
        for (String group : GROUPS) {
            ModelPart part = root.getChild(group);
            float y = part.y + 2, z = part.z - 3;
            part.y = -2 + Mth.cos(lean) * y - Mth.sin(lean) * z;
            part.z = 3 + Mth.sin(lean) * y + Mth.cos(lean) * z;
            part.xRot += lean;
        }
        for (String side : new String[]{"left", "right"}) {
            float sign = side.equals("left") ? 1 : -1;
            root.getChild(side + "_wing").zRot += sign * (entity.chargePhase() == 1 ? 12 : -18) * Mth.DEG_TO_RAD;
        }
    }

    private void applyFlight(AlgebraCondemnedEntity entity, float age, float yaw, float pitch, float weight) {
        if (weight <= 0) return;
        float phase = age * .12F + entity.getId() * .37F;
        float flap = Mth.sin(phase);
        float heading = entity.yBodyRot * Mth.DEG_TO_RAD;
        var velocity = entity.getDeltaMovement();
        float forward = (float)(-Mth.sin(heading) * velocity.x + Mth.cos(heading) * velocity.z);
        float sideways = (float)(Mth.cos(heading) * velocity.x + Mth.sin(heading) * velocity.z);
        float lean = Mth.clamp(forward / (float)AlgebraCondemnedEntity.FLIGHT_SPEED, -1, 1) * 4 * weight * Mth.DEG_TO_RAD;
        float bank = Mth.clamp(sideways / (float)AlgebraCondemnedEntity.FLIGHT_SPEED, -1, 1) * -3 * weight * Mth.DEG_TO_RAD;
        // Visual breathing only: never move the server hitbox to make the model bob.
        float bob = Mth.sin(phase - .7F) * .65F * weight;
        for (String group : GROUPS) {
            ModelPart part = root.getChild(group);
            float y = part.y + 2, z = part.z - 3;
            part.y = -2 + Mth.cos(lean) * y - Mth.sin(lean) * z;
            part.z = 3 + Mth.sin(lean) * y + Mth.cos(lean) * z;
            float x = part.x; y = part.y + 2;
            part.x = Mth.cos(bank) * x - Mth.sin(bank) * y;
            part.y = -2 + Mth.sin(bank) * x + Mth.cos(bank) * y + bob;
            part.xRot += lean; part.zRot += bank;
        }
        for (String side : new String[]{"left", "right"}) {
            float sign = side.equals("left") ? 1 : -1;
            ModelPart wing = root.getChild(side + "_wing");
            wing.zRot += sign * (16 + 20 * flap) * weight * Mth.DEG_TO_RAD;
            wing.yRot += sign * (8 + 8 * Mth.sin(phase + .6F)) * weight * Mth.DEG_TO_RAD;
            wing.xRot += 2 * Mth.sin(phase + .4F) * weight * Mth.DEG_TO_RAD;
            ModelPart arm = root.getChild(side + "_arm");
            arm.zRot += sign * (3 + 1.5F * Mth.sin(phase - .9F)) * weight * Mth.DEG_TO_RAD;
            arm.xRot += (5 + 2 * Mth.sin(phase - 1)) * weight * Mth.DEG_TO_RAD;
        }
        root.getChild("lower_body").xRot += (4 + 2 * Mth.sin(phase - 1.1F)) * weight * Mth.DEG_TO_RAD;
        ModelPart head = root.getChild("mask");
        head.yRot += Mth.clamp(yaw, -20, 20) * weight * Mth.DEG_TO_RAD;
        head.xRot += Mth.clamp(pitch, -15, 15) * weight * Mth.DEG_TO_RAD;
    }

    private static float smooth(float x) {
        float t = Mth.clamp(x, 0, 1);
        return t * t * (3 - 2 * t);
    }

    @Override public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, int color) {
        pose.pushPose();
        normalize(pose);
        for (String group : GROUPS) {
            boolean core = group.equals("core");
            root.getChild(group).render(pose, buffer, core ? LightTexture.FULL_BRIGHT : light,
                    core ? OverlayTexture.NO_OVERLAY : overlay, color);
        }
        pose.popPose();
    }

    /** Transparent atlas restricts this additive pass to the core and eye recesses. */
    public void renderPhaseGlow(PoseStack pose, VertexConsumer buffer, int color) {
        pose.pushPose();
        normalize(pose);
        root.getChild("core").render(pose, buffer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, color);
        root.getChild("mask").render(pose, buffer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, color);
        pose.popPose();
    }

    private static void normalize(PoseStack pose) {
        // Normalize the complete rotated cuboid envelope around the vanilla model's foot origin.
        pose.translate(0, 1.5, 0);
        pose.scale(AlgebraCondemnedMesh.SCALE_X, AlgebraCondemnedMesh.SCALE_Y, AlgebraCondemnedMesh.SCALE_Z);
        pose.translate(0, -1.5-AlgebraCondemnedMesh.Y_OFFSET/16, -AlgebraCondemnedMesh.Z_OFFSET/16);
    }
}
