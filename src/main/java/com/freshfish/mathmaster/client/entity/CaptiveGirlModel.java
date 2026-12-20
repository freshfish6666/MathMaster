package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.MathMaster;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.PathfinderMob;

/** Vanilla Alex body with small head-only hair locks matching the approved reference. */
public final class CaptiveGirlModel<T extends PathfinderMob> extends PlayerModel<T> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "captive_girl"), "main");

    public CaptiveGirlModel(ModelPart root) {
        super(root, true);
    }

    public static LayerDefinition createBodyLayer() {
        return LayerDefinition.create(createMesh(), 64, 64);
    }

    static MeshDefinition createMesh() {
        var mesh = PlayerModel.createMesh(CubeDeformation.NONE, true);
        var head = mesh.getRoot().getChild("head");
        // These children rotate with the head; all torso/arm/leg geometry and UVs stay vanilla.
        head.addOrReplaceChild("left_side_lock", CubeListBuilder.create().texOffs(48, 8)
                .addBox(-4.65F, -4.9F, -4.55F, 1.2F, 3.5F, .65F), PartPose.ZERO);
        head.addOrReplaceChild("right_side_lock", CubeListBuilder.create().texOffs(50, 8)
                .addBox(3.45F, -5.2F, -4.55F, 1.2F, 3.8F, .65F), PartPose.ZERO);
        head.addOrReplaceChild("left_lock_tip", CubeListBuilder.create().texOffs(48, 11)
                .addBox(-4.4F, -1.6F, -4.35F, 1.05F, 1.2F, .65F), PartPose.ZERO);
        head.addOrReplaceChild("right_lock_tip", CubeListBuilder.create().texOffs(50, 11)
                .addBox(3.35F, -1.6F, -4.35F, 1.05F, 1.2F, .65F), PartPose.ZERO);
        head.addOrReplaceChild("right_side_tuft", CubeListBuilder.create().texOffs(48, 8)
                .addBox(4.1F, -7.8F, -.7F, .7F, 4.1F, 1.2F), PartPose.ZERO);
        head.addOrReplaceChild("left_back_lock", CubeListBuilder.create().texOffs(50, 8)
                .addBox(-4.7F, -5.7F, 2.6F, 1F, 4.6F, 1F), PartPose.ZERO);
        return mesh;
    }
}
