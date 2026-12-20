package com.freshfish.mathmaster.client.entity;

import java.util.EnumSet;
import net.minecraft.core.Direction;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** Generated additions only; vanilla SkeletonModel supplies the body and limbs. */
final class SkeletonDemonMesh {
    static void addTo(PartDefinition root) {
        PartDefinition head = root.getChild("head");
        PartDefinition body = root.getChild("body");
        // Split the original 12px legs at the knees; rest dimensions and hip pivots stay unchanged.
        PartDefinition right_leg = root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(0, 16)
                .addBox(-1F, 0F, -1F, 2F, 6F, 2F), PartPose.offset(-2F, 12F, 0F));
        PartDefinition left_leg = root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(0, 16).mirror()
                .addBox(-1F, 0F, -1F, 2F, 6F, 2F), PartPose.offset(2F, 12F, 0F));
        PartDefinition right_lower_leg = right_leg.addOrReplaceChild("right_lower_leg", CubeListBuilder.create().texOffs(64, 0).addBox(-1.000000F, 0.000000F, -1.000000F, 2.000000F, 6.000000F, 2.000000F),
                PartPose.offsetAndRotation(0.000000F, 6.000000F, 0.000000F, 0.000000F, 0.000000F, 0.000000F));
        PartDefinition left_lower_leg = left_leg.addOrReplaceChild("left_lower_leg", CubeListBuilder.create().texOffs(73, 0).mirror().addBox(-1.000000F, 0.000000F, -1.000000F, 2.000000F, 6.000000F, 2.000000F),
                PartPose.offsetAndRotation(0.000000F, 6.000000F, 0.000000F, 0.000000F, 0.000000F, 0.000000F));
        PartDefinition left_horn_0 = head.addOrReplaceChild("left_horn_0", CubeListBuilder.create().texOffs(82, 0).addBox(-1.300000F, -3.600000F, -1.300000F, 2.600000F, 3.600000F, 2.600000F),
                PartPose.offsetAndRotation(2.800000F, -7.500000F, 0.100000F, 0.100000F, 0.000000F, -0.350000F));
        PartDefinition left_horn_1 = head.addOrReplaceChild("left_horn_1", CubeListBuilder.create().texOffs(94, 0).addBox(-1.100000F, -3.300000F, -1.100000F, 2.200000F, 3.300000F, 2.200000F),
                PartPose.offsetAndRotation(4.000000F, -10.200000F, 0.500000F, 0.280000F, 0.000000F, -0.600000F));
        PartDefinition left_horn_2 = head.addOrReplaceChild("left_horn_2", CubeListBuilder.create().texOffs(104, 0).addBox(-0.850000F, -2.600000F, -0.850000F, 1.700000F, 2.600000F, 1.700000F),
                PartPose.offsetAndRotation(5.300000F, -12.400000F, 1.300000F, 0.550000F, 0.000000F, -0.850000F));
        PartDefinition left_horn_3 = head.addOrReplaceChild("left_horn_3", CubeListBuilder.create().texOffs(112, 0).addBox(-0.600000F, -2.100000F, -0.600000F, 1.200000F, 2.100000F, 1.200000F),
                PartPose.offsetAndRotation(6.800000F, -13.700000F, 2.200000F, 0.650000F, 0.000000F, -1.100000F));
        PartDefinition left_wing = body.addOrReplaceChild("left_wing", CubeListBuilder.create(),
                PartPose.offsetAndRotation(3.000000F, 2.000000F, 2.500000F, 0.000000F, 0.000000F, 0.000000F));
        PartDefinition left_wing_bone_0 = left_wing.addOrReplaceChild("left_wing_bone_0", CubeListBuilder.create().texOffs(118, 0).addBox(-0.750000F, 0.000000F, -0.750000F, 1.500000F, 10.000000F, 1.500000F),
                PartPose.offsetAndRotation(0.000000F, 0.000000F, 0.000000F, 0.000000F, 0.000000F, -2.214297F));
        PartDefinition left_wing_bone_1 = left_wing.addOrReplaceChild("left_wing_bone_1", CubeListBuilder.create().texOffs(64, 13).addBox(-0.750000F, 0.000000F, -0.750000F, 1.500000F, 11.401754F, 1.500000F),
                PartPose.offsetAndRotation(8.000000F, -6.000000F, 0.000000F, 0.000000F, 0.000000F, -0.909753F));
        PartDefinition left_wing_bone_2 = left_wing.addOrReplaceChild("left_wing_bone_2", CubeListBuilder.create().texOffs(71, 13).addBox(-0.750000F, 0.000000F, -0.750000F, 1.500000F, 9.219544F, 1.500000F),
                PartPose.offsetAndRotation(17.000000F, 1.000000F, 0.000000F, 0.000000F, 0.000000F, -0.218669F));
        PartDefinition left_wing_bone_3 = left_wing.addOrReplaceChild("left_wing_bone_3", CubeListBuilder.create().texOffs(78, 13).addBox(-0.750000F, 0.000000F, -0.750000F, 1.500000F, 11.180340F, 1.500000F),
                PartPose.offsetAndRotation(8.000000F, -6.000000F, 0.000000F, 0.000000F, 0.000000F, -0.179853F));
        PartDefinition left_wing_bone_4 = left_wing.addOrReplaceChild("left_wing_bone_4", CubeListBuilder.create().texOffs(85, 13).addBox(-0.750000F, 0.000000F, -0.750000F, 1.500000F, 9.055385F, 1.500000F),
                PartPose.offsetAndRotation(10.000000F, 5.000000F, 0.000000F, 0.000000F, 0.000000F, -0.110657F));
        PartDefinition left_wing_bone_5 = left_wing.addOrReplaceChild("left_wing_bone_5", CubeListBuilder.create().texOffs(92, 13).addBox(-0.750000F, 0.000000F, -0.750000F, 1.500000F, 10.295630F, 1.500000F),
                PartPose.offsetAndRotation(8.000000F, -6.000000F, 0.000000F, 0.000000F, 0.000000F, 0.507099F));
        PartDefinition left_wing_bone_6 = left_wing.addOrReplaceChild("left_wing_bone_6", CubeListBuilder.create().texOffs(99, 13).addBox(-0.750000F, 0.000000F, -0.750000F, 1.500000F, 7.071068F, 1.500000F),
                PartPose.offsetAndRotation(3.000000F, 3.000000F, 0.000000F, 0.000000F, 0.000000F, -0.141897F));
        PartDefinition left_wing_joint_0 = left_wing.addOrReplaceChild("left_wing_joint_0", CubeListBuilder.create().texOffs(106, 13).addBox(-1.000000F, -1.000000F, -1.000000F, 2.000000F, 2.000000F, 2.000000F),
                PartPose.offsetAndRotation(8.000000F, -6.000000F, 0.000000F, 0.000000F, 0.000000F, 0.000000F));
        PartDefinition left_wing_joint_1 = left_wing.addOrReplaceChild("left_wing_joint_1", CubeListBuilder.create().texOffs(115, 13).addBox(-1.000000F, -1.000000F, -1.000000F, 2.000000F, 2.000000F, 2.000000F),
                PartPose.offsetAndRotation(17.000000F, 1.000000F, 0.000000F, 0.000000F, 0.000000F, 0.000000F));
        PartDefinition left_membrane_0 = left_wing.addOrReplaceChild("left_membrane_0", CubeListBuilder.create().texOffs(64, 27).addBox(0.000000F, 0.000000F, 0.000000F, 6.000000F, 9.000000F, 0.000000F, EnumSet.of(Direction.NORTH, Direction.SOUTH)),
                PartPose.offsetAndRotation(4.000000F, -5.000000F, 0.400000F, 0.000000F, 0.000000F, 0.000000F));
        PartDefinition left_membrane_1 = left_wing.addOrReplaceChild("left_membrane_1", CubeListBuilder.create().texOffs(77, 27).addBox(0.000000F, 0.000000F, 0.000000F, 7.000000F, 9.000000F, 0.000000F, EnumSet.of(Direction.NORTH, Direction.SOUTH)),
                PartPose.offsetAndRotation(10.000000F, -4.000000F, 0.400000F, 0.000000F, 0.000000F, 0.000000F));
        PartDefinition right_horn_0 = head.addOrReplaceChild("right_horn_0", CubeListBuilder.create().texOffs(92, 27).addBox(-1.300000F, -3.600000F, -1.300000F, 2.600000F, 3.600000F, 2.600000F),
                PartPose.offsetAndRotation(-2.800000F, -7.500000F, 0.100000F, 0.100000F, 0.000000F, 0.350000F));
        PartDefinition right_horn_1 = head.addOrReplaceChild("right_horn_1", CubeListBuilder.create().texOffs(104, 27).addBox(-1.100000F, -3.300000F, -1.100000F, 2.200000F, 3.300000F, 2.200000F),
                PartPose.offsetAndRotation(-4.000000F, -10.200000F, 0.500000F, 0.280000F, 0.000000F, 0.600000F));
        PartDefinition right_horn_2 = head.addOrReplaceChild("right_horn_2", CubeListBuilder.create().texOffs(114, 27).addBox(-0.850000F, -2.600000F, -0.850000F, 1.700000F, 2.600000F, 1.700000F),
                PartPose.offsetAndRotation(-5.300000F, -12.400000F, 1.300000F, 0.550000F, 0.000000F, 0.850000F));
        PartDefinition right_horn_3 = head.addOrReplaceChild("right_horn_3", CubeListBuilder.create().texOffs(122, 27).addBox(-0.600000F, -2.100000F, -0.600000F, 1.200000F, 2.100000F, 1.200000F),
                PartPose.offsetAndRotation(-6.800000F, -13.700000F, 2.200000F, 0.650000F, 0.000000F, 1.100000F));
        PartDefinition right_wing = body.addOrReplaceChild("right_wing", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-3.000000F, 2.000000F, 2.500000F, 0.000000F, 0.000000F, 0.000000F));
        PartDefinition right_wing_bone_0 = right_wing.addOrReplaceChild("right_wing_bone_0", CubeListBuilder.create().texOffs(64, 37).addBox(-0.750000F, 0.000000F, -0.750000F, 1.500000F, 10.000000F, 1.500000F),
                PartPose.offsetAndRotation(0.000000F, 0.000000F, 0.000000F, 0.000000F, 0.000000F, 2.214297F));
        PartDefinition right_wing_bone_1 = right_wing.addOrReplaceChild("right_wing_bone_1", CubeListBuilder.create().texOffs(71, 37).addBox(-0.750000F, 0.000000F, -0.750000F, 1.500000F, 11.401754F, 1.500000F),
                PartPose.offsetAndRotation(-8.000000F, -6.000000F, 0.000000F, 0.000000F, 0.000000F, 0.909753F));
        PartDefinition right_wing_bone_2 = right_wing.addOrReplaceChild("right_wing_bone_2", CubeListBuilder.create().texOffs(78, 37).addBox(-0.750000F, 0.000000F, -0.750000F, 1.500000F, 9.219544F, 1.500000F),
                PartPose.offsetAndRotation(-17.000000F, 1.000000F, 0.000000F, 0.000000F, 0.000000F, 0.218669F));
        PartDefinition right_wing_bone_3 = right_wing.addOrReplaceChild("right_wing_bone_3", CubeListBuilder.create().texOffs(85, 37).addBox(-0.750000F, 0.000000F, -0.750000F, 1.500000F, 11.180340F, 1.500000F),
                PartPose.offsetAndRotation(-8.000000F, -6.000000F, 0.000000F, 0.000000F, 0.000000F, 0.179853F));
        PartDefinition right_wing_bone_4 = right_wing.addOrReplaceChild("right_wing_bone_4", CubeListBuilder.create().texOffs(92, 37).addBox(-0.750000F, 0.000000F, -0.750000F, 1.500000F, 9.055385F, 1.500000F),
                PartPose.offsetAndRotation(-10.000000F, 5.000000F, 0.000000F, 0.000000F, 0.000000F, 0.110657F));
        PartDefinition right_wing_bone_5 = right_wing.addOrReplaceChild("right_wing_bone_5", CubeListBuilder.create().texOffs(99, 37).addBox(-0.750000F, 0.000000F, -0.750000F, 1.500000F, 10.295630F, 1.500000F),
                PartPose.offsetAndRotation(-8.000000F, -6.000000F, 0.000000F, 0.000000F, 0.000000F, -0.507099F));
        PartDefinition right_wing_bone_6 = right_wing.addOrReplaceChild("right_wing_bone_6", CubeListBuilder.create().texOffs(106, 37).addBox(-0.750000F, 0.000000F, -0.750000F, 1.500000F, 7.071068F, 1.500000F),
                PartPose.offsetAndRotation(-3.000000F, 3.000000F, 0.000000F, 0.000000F, 0.000000F, 0.141897F));
        PartDefinition right_wing_joint_0 = right_wing.addOrReplaceChild("right_wing_joint_0", CubeListBuilder.create().texOffs(113, 37).addBox(-1.000000F, -1.000000F, -1.000000F, 2.000000F, 2.000000F, 2.000000F),
                PartPose.offsetAndRotation(-8.000000F, -6.000000F, 0.000000F, 0.000000F, 0.000000F, 0.000000F));
        PartDefinition right_wing_joint_1 = right_wing.addOrReplaceChild("right_wing_joint_1", CubeListBuilder.create().texOffs(64, 51).addBox(-1.000000F, -1.000000F, -1.000000F, 2.000000F, 2.000000F, 2.000000F),
                PartPose.offsetAndRotation(-17.000000F, 1.000000F, 0.000000F, 0.000000F, 0.000000F, 0.000000F));
        PartDefinition right_membrane_0 = right_wing.addOrReplaceChild("right_membrane_0", CubeListBuilder.create().texOffs(73, 51).mirror().addBox(0.000000F, 0.000000F, 0.000000F, 6.000000F, 9.000000F, 0.000000F, EnumSet.of(Direction.NORTH, Direction.SOUTH)),
                PartPose.offsetAndRotation(-10.000000F, -5.000000F, 0.400000F, 0.000000F, 0.000000F, 0.000000F));
        PartDefinition right_membrane_1 = right_wing.addOrReplaceChild("right_membrane_1", CubeListBuilder.create().texOffs(86, 51).mirror().addBox(0.000000F, 0.000000F, 0.000000F, 7.000000F, 9.000000F, 0.000000F, EnumSet.of(Direction.NORTH, Direction.SOUTH)),
                PartPose.offsetAndRotation(-17.000000F, -4.000000F, 0.400000F, 0.000000F, 0.000000F, 0.000000F));
    }
    private SkeletonDemonMesh() {}
}
