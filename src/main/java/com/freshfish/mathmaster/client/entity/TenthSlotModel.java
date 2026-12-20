package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.network.TenthSlotPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.TridentModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.model.pipeline.VertexConsumerWrapper;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The echo borrows Steve's elbow and knee joints, retaining the attacking player's own skin and arm width. */
public final class TenthSlotModel extends PlayerModel<AbstractClientPlayer> {
    private static TenthSlotModel wide, narrow;
    private static TridentModel trident;
    private final boolean thin;

    private TenthSlotModel(boolean thin) {
        super(SteveRig.player(Minecraft.getInstance().getEntityModels().bakeLayer(
                thin ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER), thin), thin);
        this.thin = thin;
        young = false;
    }

    public record Frame(float advance, float lift, float first, float second, float draw, float strike, float settle) {}
    private record Grip(Vector3f hand, Quaternionf weapon) {}

    public static Frame frame(int swing, float age) {
        float first = ease(age, 0, 5), second = ease(age, 4, 10);
        float t = Mth.clamp((age - 1.5F) / 8.5F, 0, 1);
        float lift = swing == 2 ? .76F * 4 * t * (1 - t) : 0;
        // The blade crosses the target at tick 10 with nonzero velocity, then carries through.
        float strike = swing == 3 ? ease(age, 6, 10.5F) : ease(age, 5.7F, 12.7F);
        return new Frame(.34F * first + .66F * second, lift, first, second,
                ease(age, 0, 5), strike, ease(age, 10, 13));
    }

    private static float ease(float age, float start, float end) {
        float t = Mth.clamp((age - start) / (end - start), 0, 1);
        return t * t * (3 - 2 * t);
    }

    public static void draw(AbstractClientPlayer actor, TenthSlotPayload cue, Frame frame,
                            PoseStack pose, MultiBufferSource buffers, float alpha) {
        var skin = actor.getSkin();
        if (wide == null) {
            wide = new TenthSlotModel(false);
            narrow = new TenthSlotModel(true);
        }
        var model = skin.model() == PlayerSkin.Model.SLIM ? narrow : wide;
        var grip = model.animate(actor, cue.swing(), frame);
        int color = Math.round(255 * alpha) << 24 | 0xffffff;
        model.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucent(skin.texture(), false)),
                LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, color);
        pose.pushPose();
        pose.translate(grip.hand.x / 16, grip.hand.y / 16, grip.hand.z / 16);
        pose.mulPose(grip.weapon);
        weapon(actor, cue.weapon(), pose, buffers, color, alpha);
        pose.popPose();
    }

    private Grip animate(AbstractClientPlayer player, int swing, Frame f) {
        int side = player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        boolean overhead = swing == 1 || swing == 2;
        boolean thrust = swing == 3;
        float turn = overhead ? .22F * f.draw - .62F * f.strike
                : .62F * f.draw - (thrust ? 1.13F : 1.44F) * f.strike;
        float lean = overhead ? .08F - .18F * f.draw + .57F * f.strike
                : .1F + .24F * f.strike - .08F * f.settle;
        float drop = 1.7F + (swing == 2 ? 1.6F : .5F) * f.settle;
        Quaternionf torso = new Quaternionf().rotationY(turn * side).rotateX(lean);
        Vector3f neck = torso.transform(new Vector3f(0, -12, 0)).add(0, 12 + drop, 0);
        body.setPos(neck.x, neck.y, neck.z);
        body.setRotation(lean, turn * side, 0);
        head.setPos(neck.x, neck.y, neck.z);
        head.setRotation(.08F + lean * .38F, .22F * turn * side, 0);

        // Both legs share the same stride as the root. The leading foot stays planted during recovery.
        float travel = .98F * 16 / .9375F;
        leg(getLeg(side), drop, travel * (f.advance + .12F - .84F * f.first),
                2.1F * Mth.sin(f.first * Mth.PI) + f.lift * 3);
        leg(getLeg(-side), drop, travel * (f.advance - .12F - 1.13F * f.second),
                2.5F * Mth.sin(f.second * Mth.PI) + f.lift * 1.5F);

        // Grip targets use chest coordinates in skin pixels. -Y is the blade direction.
        float shoulder = thin ? 2.5F : 2;
        Vector3f main, free;
        Quaternionf tool;
        if (overhead) {
            float angle = 1.02F - 1.20F * f.draw + 2.23F * f.strike;
            tool = new Quaternionf().rotationX(angle).rotateZ(-side * .29F);
            var axis = tool.transform(new Vector3f(0, -1.85F, 0));
            var center = new Vector3f(0, shoulder + 2.1F - 1.9F * f.draw + 1.9F * f.settle,
                    -5.6F + .86F * Math.abs(Mth.sin(angle)));
            main = new Vector3f(center).add(axis);
            free = center.sub(axis);
        } else {
            float reach = f.strike;
            float x = thin ? -5.5F : -6;
            if (thrust) {
                main = new Vector3f(side * (x - .55F + 3.2F * reach), shoulder + 2 - 2.5F * f.draw,
                        -3.2F + f.draw - 5.6F * reach + 1.9F * f.settle);
                tool = new Quaternionf().rotationY(side * (-.14F - turn)).rotateX(1.62F - lean);
            } else {
                main = new Vector3f(side * (x - 1.25F + 7.35F * reach),
                        shoulder + 4.2F - 5.6F * f.draw + 4.7F * reach, -3.9F - 1.6F * f.draw + 1.72F * f.settle);
                tool = new Quaternionf().rotationY(side * (.95F - 1.37F * reach)).rotateX(.62F + 1.25F * reach)
                        .rotateY(-side * .86F);
            }
            free = new Vector3f(side * (4.2F + 3 * reach), shoulder + 2.5F + 2.5F * reach, -4.7F + 7.2F * reach);
        }
        Vector3f palm = arm(torso, neck, side, main, overhead);
        arm(torso, neck, -side, free, overhead);
        layers(player);
        return new Grip(palm, torso.mul(tool, new Quaternionf()));
    }

    private ModelPart getLeg(int side) { return side == 1 ? rightLeg : leftLeg; }

    private static void leg(ModelPart leg, float drop, float z, float lift) {
        // The shin and shoe share one cube. Keep its lower corner, not its centre, on the floor.
        float y = 11.55F - drop - lift, knee = 0, hip = 0;
        for (int step = 0; step < 4; step++) {
            knee = (float) Math.acos(Mth.clamp((y * y + z * z) / 72 - 1, -1, 1));
            hip = (float) Math.atan2(z, y) - knee * .5F;
            y = 12 - drop - lift - 2 * Math.abs(Mth.sin(hip + knee));
        }
        leg.setPos(leg.getInitialPose().x, 12 + drop, 0);
        leg.setRotation(hip, 0, 0);
        SteveRig.bend(leg, knee);
    }

    /** Four pixels from shoulder to elbow, then 4.5 to the palm. Solve in a plane through
     * the target and outward elbow, then carry the entire joint frame with the torso. */
    private Vector3f arm(Quaternionf torso, Vector3f neck, int side, Vector3f goal, boolean overhead) {
        var part = side == 1 ? rightArm : leftArm;
        float offset = thin ? .5F : 1;
        float span = 5 + offset - (overhead ? .95F : 0);
        Vector3f shoulder = new Vector3f(-side * span, thin ? 2.5F : 2, 0);
        Vector3f aim = new Vector3f(goal).sub(shoulder);
        float d = Mth.clamp(aim.length(), .51F, 8.49F);
        aim.normalize();
        Vector3f pole = new Vector3f(-side, .85F, .63F);
        pole.fma(-pole.dot(aim), aim).normalize();
        float cosine = Mth.clamp((d * d - 4.25F) / (8 * d), -1, 1);
        float sine = Mth.sqrt(1 - cosine * cosine);
        Vector3f y = new Vector3f(aim).mul(cosine).fma(sine, pole);
        Vector3f z = new Vector3f(pole).mul(cosine).fma(-sine, aim);
        Vector3f x = new Vector3f(aim).cross(pole);
        var turn = new Quaternionf().setFromNormalized(new Matrix3f(x, y, z));
        var rotation = torso.mul(turn, new Quaternionf()).getEulerAnglesZYX(new Vector3f());
        // The vanilla shoulder pivot is off centre by one pixel, or half a pixel for slim arms.
        var pivot = torso.transform(new Vector3f(shoulder).fma(side * offset, x)).add(neck);
        part.setPos(pivot.x, pivot.y, pivot.z);
        part.setRotation(rotation.x, rotation.y, rotation.z);
        SteveRig.bend(part, -(float) Math.acos(Mth.clamp((d * d - 36.25F) / 36, -1, 1)));
        return torso.transform(shoulder.fma(d, aim)).add(neck);
    }

    private void layers(AbstractClientPlayer actor) {
        hat.copyFrom(head);
        jacket.copyFrom(body);
        SteveRig.copyLimb(leftArm, leftSleeve);
        SteveRig.copyLimb(rightArm, rightSleeve);
        SteveRig.copyLimb(leftLeg, leftPants);
        SteveRig.copyLimb(rightLeg, rightPants);
        hat.visible = actor.isModelPartShown(PlayerModelPart.HAT);
        jacket.visible = actor.isModelPartShown(PlayerModelPart.JACKET);
        leftSleeve.visible = actor.isModelPartShown(PlayerModelPart.LEFT_SLEEVE);
        rightSleeve.visible = actor.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE);
        leftPants.visible = actor.isModelPartShown(PlayerModelPart.LEFT_PANTS_LEG);
        rightPants.visible = actor.isModelPartShown(PlayerModelPart.RIGHT_PANTS_LEG);
    }

    private static void weapon(AbstractClientPlayer actor, ItemStack stack, PoseStack pose,
                               MultiBufferSource buffers, int color, float alpha) {
        var mc = Minecraft.getInstance();
        if (stack.is(Items.TRIDENT)) {
            if (trident == null) trident = new TridentModel(mc.getEntityModels().bakeLayer(ModelLayers.TRIDENT));
            pose.translate(0, -14 / 16F, 0);
            trident.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucent(TridentModel.TEXTURE, false)),
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, color);
            return;
        }
        var renderer = mc.getItemRenderer();
        var model = renderer.getModel(stack, actor.level(), actor, actor.getId());
        // The diagonal of a generated handheld sprite runs from its bottom-left grip to its tip.
        // Put the handle 20% of the way up that line, and use the ghost's alpha on all its quads.
        pose.mulPose(Axis.ZP.rotationDegrees(-135));
        float scale = stack.is(Items.MACE) ? 1 : .85F;
        pose.scale(scale, scale, scale);
        pose.translate(-.20F, -.20F, -.5F);
        var type = RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS, false);
        var tinted = new VertexConsumerWrapper(buffers.getBuffer(type)) {
            @Override public VertexConsumer setColor(int r, int g, int b, int a) {
                return super.setColor(r, g, b, Math.round(a * alpha));
            }
        };
        for (var pass : model.getRenderPasses(stack, true)) {
            renderer.renderModelLists(pass, stack, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, pose, tinted);
        }
    }
}
