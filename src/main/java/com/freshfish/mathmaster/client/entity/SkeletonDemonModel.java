package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.entity.SkeletonDemonEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.SkeletonModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.resources.ResourceLocation;

public final class SkeletonDemonModel extends SkeletonModel<SkeletonDemonEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath("mathmaster", "skeleton_demon"), "main");
    private final ModelPart root;

    public SkeletonDemonModel(ModelPart root) { super(root); this.root = root; }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0);
        createDefaultSkeletonMesh(mesh.getRoot());
        // Preserve the required hat node without an unused inflated head shell.
        mesh.getRoot().addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        SkeletonDemonMesh.addTo(mesh.getRoot());
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override public void setupAnim(SkeletonDemonEntity entity, float swing, float amount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        super.setupAnim(entity, swing, amount, age, yaw, pitch);
        SkeletonDemonPose.apply(root, age, entity.isNoGravity() && !entity.isPassenger());
    }
}
