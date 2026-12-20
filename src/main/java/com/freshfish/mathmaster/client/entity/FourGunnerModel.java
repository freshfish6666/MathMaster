package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.FourGunnerEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public final class FourGunnerModel extends HumanoidModel<FourGunnerEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "four_clone_3"), "main");

    public FourGunnerModel(ModelPart root) {
        super(root);
    }

    public static LayerDefinition createBodyLayer() {
        var mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0);
        var root = mesh.getRoot();
        var head = root.getChild("head");
        head.addOrReplaceChild("hair", CubeListBuilder.create()
                .texOffs(0, 50).addBox(-4.6F, -6.9F, .8F, 2, 10, 2)
                .texOffs(0, 50).mirror().addBox(2.6F, -6.9F, .8F, 2, 10, 2)
                .texOffs(8, 50).mirror(false).addBox(-3.5F, -6.8F, 3.7F, 7, 10, 2), PartPose.ZERO);
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 17).addBox(-4, 0, -2, 8, 12, 4)
                .texOffs(24, 17).addBox(-4, 1, -3.1F, 8, 7, 2)
                .texOffs(44, 17).addBox(-3, 1, 1.5F, 6, 8, 3)
                .texOffs(62, 17).addBox(-1, 2, 4.25F, 2, 4, 1), PartPose.ZERO);

        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(0, 34).addBox(-1, -2, -2, 4, 12, 4)
                .texOffs(16, 34).addBox(-1.5F, -2.1F, -2.5F, 5, 5, 5)
                .texOffs(36, 34).addBox(-1, 5.3F, -2.15F, 4, 5, 4), PartPose.offset(5, 2, 0));

        // Local +Y is the barrel axis, with the aperture centred on the shoulder axis.
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(64, 0).addBox(-2.5F, -2.3F, -2.5F, 5, 4, 5)
                .texOffs(84, 0).addBox(-3, .7F, -3, 6, 6, 6)
                .texOffs(108, 0).addBox(-2, 3.5F, -2, 4, 7, 4)
                .texOffs(64, 12).addBox(-3.15F, 4.3F, -.5F, 2, 6, 1)
                .texOffs(64, 12).addBox(1.15F, 4.3F, -.5F, 2, 6, 1)
                .texOffs(90, 12).addBox(-.5F, 3.35F, -2.55F, 1, 7, 1)
                .texOffs(94, 12).addBox(-.5F, 6.65F, 1.75F, 1, 5, 1)
                .texOffs(70, 12).addBox(-2.5F, 10.4F, -2.5F, 5, 2, 1)
                .texOffs(70, 12).addBox(-2.5F, 10.4F, 1.5F, 5, 2, 1)
                .texOffs(82, 12).addBox(-2.5F, 10.4F, -1.5F, 1, 2, 3)
                .texOffs(82, 12).addBox(1.5F, 10.4F, -1.5F, 1, 2, 3), PartPose.offset(-5, 2, 0));

        for (boolean left : new boolean[]{false, true}) {
            root.addOrReplaceChild(left ? "left_leg" : "right_leg", CubeListBuilder.create()
                    .texOffs(52, 26).addBox(-2, 0, -2, 4, 12, 4)
                    .texOffs(68, 26).addBox(-2.5F, 5, -2.5F, 5, 7, 5),
                    PartPose.offset(left ? 1.9F : -1.9F, 12, 0));
        }
        return LayerDefinition.create(mesh, 128, 64);
    }

    @Override
    public void setupAnim(FourGunnerEntity entity, float swing, float speed, float clock, float yaw, float pitch) {
        super.setupAnim(entity, swing, speed, clock, yaw, pitch);
        rightArm.z = 0;
        float partialTick = clock - entity.tickCount;
        float age = entity.cannonAge(partialTick);
        var phase = entity.cannonPhase();
        if (phase == FourGunnerEntity.Phase.IDLE) {
            rightArm.xRot *= .35F;
            return;
        }
        float raise = switch (phase) {
            case CHARGE -> Mth.clamp(age / 6, 0, 1);
            case RECOIL -> 1 - Mth.clamp((age - 4) / (FourGunnerEntity.RECOIL_TICKS - 4), 0, 1);
            default -> 1;
        };
        float recoil = phase == FourGunnerEntity.Phase.RECOIL ? Math.max(0, 1 - age / 5) : 0;
        rightArm.xRot = raise * (-Mth.HALF_PI + entity.cannonPitch() * Mth.DEG_TO_RAD) - .13F * recoil;
        float bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
        rightArm.yRot = raise * Mth.wrapDegrees(entity.cannonYaw() - bodyYaw) * Mth.DEG_TO_RAD;
        rightArm.zRot = 0;
        rightArm.z = 1.9F * recoil;
        leftArm.xRot = -.65F * raise;
        leftArm.yRot = .15F * raise;
    }
}
