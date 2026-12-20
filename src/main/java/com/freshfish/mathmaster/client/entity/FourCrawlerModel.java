package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.FourCrawlerEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public final class FourCrawlerModel extends EntityModel<FourCrawlerEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "four_clone_2"), "main");

    private final ModelPart root;
    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart frontLeft;
    private final ModelPart frontRight;
    private final ModelPart rearLeft;
    private final ModelPart rearRight;

    public FourCrawlerModel(ModelPart root) {
        this.root = root;
        body = root.getChild("body");
        head = body.getChild("head");
        frontLeft = body.getChild("front_left");
        frontRight = body.getChild("front_right");
        rearLeft = body.getChild("rear_left");
        rearRight = body.getChild("rear_right");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition body = mesh.getRoot().addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 17).addBox(-4, -3, -4, 8, 5, 10)
                .texOffs(36, 17).addBox(-3.5F, -2.8F, 3, 7, 2, 6), PartPose.offset(0, 16, 0));
        PartDefinition head = body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4, -4, -4, 8, 8, 8)
                .texOffs(32, 0).addBox(-4, -4, -4, 8, 8, 8, new CubeDeformation(.25F)),
                PartPose.offset(0, -1, -5));
        head.addOrReplaceChild("hair_left", CubeListBuilder.create()
                .texOffs(40, 34).addBox(-1, 0, -1, 2, 6, 2), PartPose.offset(-3.65F, -.75F, -2.3F));
        head.addOrReplaceChild("hair_right", CubeListBuilder.create()
                .texOffs(40, 34).mirror().addBox(-1, 0, -1, 2, 6, 2), PartPose.offset(3.65F, -1.1F, -1.9F));
        head.addOrReplaceChild("hair_back", CubeListBuilder.create()
                .texOffs(48, 34).addBox(-3, 0, 0, 6, 6, 2), PartPose.offsetAndRotation(0, -2, 3.2F, .42F, 0, 0));
        addFrontLeg(body, "front_left", -4.45F);
        addFrontLeg(body, "front_right", 4.45F);
        addRearLeg(body, "rear_left", -3.6F);
        addRearLeg(body, "rear_right", 3.6F);
        return LayerDefinition.create(mesh, 64, 64);
    }

    private static void addFrontLeg(PartDefinition body, String name, float x) {
        PartDefinition arm = body.addOrReplaceChild(name, CubeListBuilder.create()
                .texOffs(36, 25).addBox(-1.5F, -.5F, -1.5F, 3, 5, 3),
                PartPose.offset(x, -.1F, -2.9F));
        arm.addOrReplaceChild("forearm", CubeListBuilder.create()
                .texOffs(48, 25).addBox(-1.5F, 0, -1.5F, 3, 5, 3)
                .texOffs(0, 34).addBox(-1.5F, 3.1F, -2.9F, 3, 2, 3),
                PartPose.offset(0, 3.9F, 0));
    }

    private static void addRearLeg(PartDefinition body, String name, float x) {
        PartDefinition leg = body.addOrReplaceChild(name, CubeListBuilder.create()
                .texOffs(12, 33).addBox(-1.5F, -.5F, -2, 3, 4, 4),
                PartPose.offset(x, .6F, 5.05F));
        leg.addOrReplaceChild("boot", CubeListBuilder.create()
                .texOffs(26, 33).addBox(-1.5F, 0, -2.6F, 3, 5, 4),
                PartPose.offset(0, 3.0F, .15F));
    }

    @Override
    public void setupAnim(FourCrawlerEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float partialTick = ageInTicks - entity.tickCount;
        float age = entity.stanceAge(partialTick);
        switch (entity.stance()) {
            case CRAWL -> {
                float stride = Mth.cos(limbSwing * .9F) * Math.min(1F, limbSwingAmount) * .69F;
                body.y += Mth.sin(ageInTicks * .22F) * .21F - Math.abs(stride) * .36F;
                body.zRot = stride * .09F;
                head.xRot = .20F + Mth.clamp(headPitch, -25F, 30F) * Mth.DEG_TO_RAD;
                head.yRot = Mth.clamp(netHeadYaw, -30F, 30F) * Mth.DEG_TO_RAD;
                limbs(-.10F + stride, -.10F - stride, .30F - stride, .30F + stride, -.29F, -.59F);
            }
            case WINDUP -> {
                float crouch = Mth.clamp(age / FourCrawlerEntity.WINDUP_TICKS, 0F, 1F);
                body.y += crouch;
                body.z += 1.1F * crouch;
                head.xRot = .18F - .48F * crouch;
                limbs(-.10F - .45F * crouch, -.10F - .45F * crouch, .30F + .47F * crouch,
                        .30F + .47F * crouch, -.29F + 1.45F * crouch, -.59F + .11F * crouch);
            }
            case POUNCE -> {
                body.xRot = .13F - Math.min(age, 8F) * .028F;
                body.y -= .6F;
                head.xRot = -.16F;
                limbs(-1.22F, -.99F, .99F, 1.17F, -.15F, .08F);
            }
            case RECOVER -> {
                float fade = 1F - Mth.clamp(age / FourCrawlerEntity.RECOVERY_TICKS, 0F, 1F);
                body.y += 1.35F * fade;
                body.xRot = -.15F * fade;
                head.xRot = .19F + .22F * fade;
                limbs(-.10F - .51F * fade, -.10F - .44F * fade, .30F + .54F * fade,
                        .30F + .47F * fade, -.29F + .64F * fade, -.59F);
            }
        }
    }

    private void limbs(float frontLeftPitch, float frontRightPitch, float rearLeftPitch, float rearRightPitch,
                       float forearm, float boot) {
        frontLeft.xRot = frontLeftPitch;
        frontRight.xRot = frontRightPitch;
        rearLeft.xRot = rearLeftPitch;
        rearRight.xRot = rearRightPitch;
        frontLeft.getChild("forearm").xRot = forearm;
        frontRight.getChild("forearm").xRot = forearm;
        rearLeft.getChild("boot").xRot = boot;
        rearRight.getChild("boot").xRot = boot;
    }

    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer vertices, int light, int overlay, int color) {
        root.render(pose, vertices, light, overlay, color);
    }
}
