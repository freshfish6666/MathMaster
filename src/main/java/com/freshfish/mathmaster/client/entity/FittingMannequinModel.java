package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.FittingMannequin;
import com.freshfish.mathmaster.entity.FittingMannequin.Variant;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;

public final class FittingMannequinModel extends EntityModel<FittingMannequin> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "fitting_mannequin"), "main");
    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart neck;
    private final ModelPart neckSocket;
    private final ModelPart apron;
    private final ModelPart apronHem;
    private final ModelPart scarf;
    private final ModelPart scarfEnd;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart rightElbow;
    private final ModelPart leftElbow;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;
    private final ModelPart rightKnee;
    private final ModelPart leftKnee;

    public FittingMannequinModel(ModelPart root) {
        body = root.getChild("body");
        head = body.getChild("head");
        neck = body.getChild("neck");
        neckSocket = body.getChild("neck_socket");
        apron = body.getChild("apron");
        apronHem = body.getChild("apron_hem");
        scarf = body.getChild("scarf");
        scarfEnd = body.getChild("scarf_end");
        rightArm = body.getChild("right_arm");
        leftArm = body.getChild("left_arm");
        rightElbow = rightArm.getChild("right_elbow");
        leftElbow = leftArm.getChild("left_elbow");
        rightLeg = body.getChild("right_leg");
        leftLeg = body.getChild("left_leg");
        rightKnee = rightLeg.getChild("right_knee");
        leftKnee = leftLeg.getChild("left_knee");
    }

    public static LayerDefinition createLayer() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        var body = part(root, "body", 0, 0, -3.5F, -1, -2, 7, 4, 4, 0, 6.5F, 0);
        part(body, "waist", 32, 0, -2.5F, -2.2F, -1.85F, 5, 1, 4, 0, 0, 0);
        part(body, "abdomen", 64, 0, -3.25F, -8.8F, -2, 6, 7, 4, .25F, 0, 0);
        part(body, "chest", 96, 0, -4, -12, -2.6F, 8, 5, 5, 0, 0, 0);
        part(body, "neck", 0, 16, -1.5F, -14.1F, -1.5F, 3, 3, 3, 0, 0, 0);
        part(body, "neck_socket", 64, 32, -1, -12.7F, -1, 2, 2, 2, 0, 0, 0);
        part(body, "apron", 0, 112, -2.5F, -8.8F, -2.85F, 5, 7, 1, 0, 0, 0);
        part(body, "apron_hem", 32, 112, -2.65F, 0, -2.75F, 5, 4, 1, .1F, -1.85F, 0);
        part(body, "scarf", 64, 112, -1.65F, -13.4F, -1.82F, 3, 2, 4, 0, 0, 0);
        part(body, "scarf_end", 96, 112, -.8F, 0, -1, 2, 5, 1, -1, -12.2F, -2.18F);
        var head = part(body, "head", 32, 16, -2.5F, -5.8F, -2.3F, 5, 5, 5, 0, -13.5F, 0);
        part(head, "chin", 64, 16, -2, -1.8F, -2.45F, 4, 2, 4, 0, 0, 0);
        part(head, "crown", 96, 16, -2, -6, -1.8F, 4, 1, 4, 0, 0, 0);
        part(head, "nose", 0, 32, -.5F, -3.1F, -2.65F, 1, 2, 1, 0, 0, 0);

        var rightArm = part(body, "right_arm", 32, 32, -1.4F, -.5F, -1.4F, 3, 6, 3, -4.7F, -11, 0);
        var leftArm = part(body, "left_arm", 32, 80, -1.6F, -.5F, -1.4F, 3, 6, 3, 4.7F, -11, 0);
        part(rightArm, "right_elbow_pin", 64, 32, -1, 5.4F, -1, 2, 2, 2, 0, 0, 0);
        part(leftArm, "left_elbow_pin", 64, 32, -1, 5.4F, -1, 2, 2, 2, 0, 0, 0);
        var rightElbow = part(rightArm, "right_elbow", 96, 32, -1.2F, .3F, -1.2F, 2, 5, 3, 0, 6.2F, 0);
        var leftElbow = part(leftArm, "left_elbow", 64, 80, -.8F, .3F, -1.2F, 2, 5, 3, 0, 6.2F, 0);
        part(rightElbow, "right_hand", 0, 48, -1.2F, 5.2F, -1.1F, 2, 3, 2, 0, 0, 0);
        part(leftElbow, "left_hand", 96, 80, -.8F, 5.2F, -1.1F, 2, 3, 2, 0, 0, 0);
        part(rightElbow, "right_thumb", 32, 48, .6F, 5.3F, -1.25F, 1, 2, 1, 0, 0, 0);
        part(leftElbow, "left_thumb", 32, 48, -1.6F, 5.3F, -1.25F, 1, 2, 1, 0, 0, 0);

        var rightLeg = part(body, "right_leg", 64, 48, -1.55F, 0, -1.65F, 3, 7, 3, -1.9F, 2, 0);
        var leftLeg = part(body, "left_leg", 0, 96, -1.45F, 0, -1.65F, 3, 7, 3, 1.9F, 2, 0);
        part(rightLeg, "right_knee_pin", 96, 48, -1, 6.75F, -1, 2, 2, 2, 0, 0, 0);
        part(leftLeg, "left_knee_pin", 96, 48, -1, 6.75F, -1, 2, 2, 2, 0, 0, 0);
        var rightKnee = part(rightLeg, "right_knee", 0, 64, -1.35F, .4F, -1.3F, 3, 6, 3, 0, 7.4F, 0);
        var leftKnee = part(leftLeg, "left_knee", 32, 96, -1.65F, .4F, -1.3F, 3, 6, 3, 0, 7.4F, 0);
        part(rightKnee, "right_foot", 32, 64, -1.4F, 6.1F, -2.65F, 3, 2, 4, 0, 0, 0);
        part(leftKnee, "left_foot", 64, 96, -1.6F, 6.1F, -2.65F, 3, 2, 4, 0, 0, 0);
        return LayerDefinition.create(mesh, 128, 128);
    }

    private static PartDefinition part(PartDefinition parent, String name, int u, int v,
                                       float x, float y, float z, int w, int h, int d, float px, float py, float pz) {
        return parent.addOrReplaceChild(name, CubeListBuilder.create().texOffs(u, v).addBox(x, y, z, w, h, d),
                PartPose.offset(px, py, pz));
    }

    @Override
    public void setupAnim(FittingMannequin entity, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
        Variant variant = entity.variant();
        boolean brokenLeg = variant == Variant.BROKEN_LEG;
        boolean crawler = variant == Variant.CRAWLER;
        head.visible = neck.visible = variant != Variant.HEADLESS;
        neckSocket.visible = variant == Variant.HEADLESS;
        rightElbow.visible = variant != Variant.BROKEN_ARM;
        leftKnee.visible = !brokenLeg && !crawler;
        rightKnee.visible = !crawler;
        apron.visible = apronHem.visible = variant == Variant.WORK_APRON;
        scarf.visible = scarfEnd.visible = variant == Variant.STRIPED_KNIT;

        int stride = entity.strideFrame();
        double phase = (stride - 1) * 2 * Math.PI / FittingMannequin.STRIDE_FRAMES;
        float swing = (float) Math.sin(phase);
        boolean charging = stride > 0;

        body.resetPose();
        body.xRot = charging ? .30F : 0;
        body.zRot = brokenLeg ? .12F + (charging ? .12F * swing : 0) : 0;
        head.xRot = -body.xRot + .06F;
        head.zRot = .075F;
        rightArm.xRot = charging ? -.34F - .30F * swing : -.20F;
        leftArm.xRot = charging ? -.21F + .22F * swing : -.01F;
        rightArm.zRot = charging ? .19F : .15F;
        leftArm.zRot = charging ? -.16F : -.18F;
        rightElbow.xRot = charging ? -.51F : -.20F;
        leftElbow.xRot = charging ? -.33F : -.11F;
        rightLeg.xRot = charging ? swing * (brokenLeg ? .41F : .76F) : .02F;
        leftLeg.xRot = brokenLeg ? .16F - (charging ? .32F * swing : 0) : charging ? -swing * .76F : -.035F;
        rightLeg.zRot = leftLeg.zRot = 0;
        rightKnee.xRot = charging ? Math.max(0, -swing) * .54F : 0;
        leftKnee.xRot = charging ? Math.max(0, swing) * .54F : 0;
        apronHem.xRot = charging ? .22F + .17F * swing : 0;
        scarfEnd.xRot = charging ? .23F + .22F * swing : .05F;
        switch (variant) {
            case CRAWLER -> crawl(charging ? swing : 0);
            case HANDSTAND -> handstand(charging ? swing : 0);
            case FLAILING -> flail(charging ? swing : 0, charging ? (float) Math.sin(phase * 2 + .67) : 0);
            default -> { }
        }
        float compression = entity.blinkCompression(age - entity.tickCount);
        body.yRot += compression * compression * 3.9F;
        body.zRot += compression * .32F;
        head.yRot = -compression * .68F;
        rightArm.yRot = compression * .52F;
        leftArm.yRot = -compression * .52F;
    }

    private void crawl(float swing) {
        body.y = 17.85F + .20F * Math.abs(swing);
        body.z = 6.6F;
        body.xRot = 1.38F;
        body.zRot = .055F * swing;
        head.xRot = -1.05F;
        head.zRot = .12F;
        rightArm.xRot = -2.26F + .30F * swing;
        leftArm.xRot = -2.26F - .30F * swing;
        rightArm.zRot = .18F;
        leftArm.zRot = -.16F;
        rightElbow.xRot = -.32F - .42F * swing;
        leftElbow.xRot = -.32F + .42F * swing;
        rightLeg.xRot = .27F;
        leftLeg.xRot = .44F;
        rightLeg.zRot = .11F;
        leftLeg.zRot = -.24F;
    }

    private void handstand(float swing) {
        body.y = -1.24F - .34F * Math.abs(swing);
        body.xRot = .045F * swing;
        body.zRot = (float) Math.PI + .07F * swing;
        head.xRot = .10F;
        rightArm.xRot = 3.10F + .26F * swing;
        leftArm.xRot = 3.10F - .26F * swing;
        rightArm.zRot = -.10F;
        leftArm.zRot = .10F;
        rightElbow.xRot = .02F + .15F * Math.max(0, swing);
        leftElbow.xRot = .02F + .15F * Math.max(0, -swing);
        rightLeg.xRot = -.14F + .21F * swing;
        leftLeg.xRot = .35F - .26F * swing;
        rightLeg.zRot = .10F;
        leftLeg.zRot = -.12F;
        rightKnee.xRot = .18F;
        leftKnee.xRot = .38F;
    }

    private void flail(float swing, float twitch) {
        body.xRot = .19F + .19F * twitch;
        body.zRot = -.10F + .28F * swing;
        head.xRot = .12F - body.xRot;
        head.zRot = .21F - .24F * swing;
        rightArm.xRot = -.70F + 1.16F * swing;
        leftArm.xRot = -.59F - .68F * twitch;
        rightArm.zRot = .70F + .44F * twitch;
        leftArm.zRot = -.95F + .56F * swing;
        rightElbow.xRot = -.85F + .52F * twitch;
        leftElbow.xRot = -.54F - .50F * swing;
        rightLeg.xRot = .82F * swing;
        leftLeg.xRot = -.68F * swing + .26F * twitch;
        rightLeg.zRot = .08F;
        leftLeg.zRot = -.12F * twitch;
        leftKnee.xRot = .20F + .64F * Math.max(0, swing);
    }

    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, int color) {
        body.render(pose, buffer, light, overlay, color);
    }
}
