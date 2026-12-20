package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.FourDuelistEntity;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public final class FourDuelistModel extends PlayerModel<FourDuelistEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "four_clone_4"), "main");

    public FourDuelistModel(ModelPart root) {
        super(root, true);
    }

    public static LayerDefinition createBodyLayer() {
        var mesh = CaptiveGirlModel.createMesh();
        var leftArm = mesh.getRoot().getChild("left_arm");
        leftArm.addOrReplaceChild("pauldron", CubeListBuilder.create()
                .texOffs(64, 0).addBox(-1.6F, -2.4F, -2.5F, 5, 4, 5)
                .texOffs(84, 0).addBox(2.2F, .4F, -2.05F, 2, 4, 4)
                .texOffs(96, 0).addBox(-1.2F, 7, -2.25F, 4, 2, 4), PartPose.ZERO);
        return LayerDefinition.create(mesh, 128, 64);
    }

    @Override
    public void setupAnim(FourDuelistEntity entity, float swing, float speed, float clock, float yaw, float pitch) {
        super.setupAnim(entity, swing, speed, clock, yaw, pitch);
        float age = entity.tridentAge(clock - entity.tickCount);
        switch (entity.tridentPhase()) {
            case WINDUP -> {
                float raise = Mth.clamp(age / 8, 0, 1);
                rightArm.xRot = Mth.lerp(raise, rightArm.xRot, -2.67F);
                rightArm.yRot = -.16F * raise;
                rightArm.zRot = .16F * raise;
                leftArm.xRot = -.44F * raise;
            }
            case RELEASE -> {
                float release = Mth.clamp(age / FourDuelistEntity.RELEASE_TICKS, 0, 1);
                rightArm.xRot = Mth.lerp(release, -1.72F, rightArm.xRot);
            }
            case STAB -> {
                float thrust = age <= 5 ? age / 5 : 1 - Mth.clamp((age - 5) / 4, 0, 1);
                rightArm.xRot = Mth.lerp(thrust, rightArm.xRot, -1.42F);
                rightArm.yRot = -.11F * thrust;
                leftArm.xRot = .24F * thrust;
            }
            default -> { }
        }
        // PlayerModel copies these overlays before the custom arm pose is applied.
        rightSleeve.copyFrom(rightArm);
        leftSleeve.copyFrom(leftArm);
    }
}
