package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.SteveEntity;
import com.freshfish.mathmaster.entity.StevePhaseTransition;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

final class StevePhaseTransitionVisuals {
    static final RenderType GLOW = EffectType.GLOW;
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final double TAU = Math.PI * 2;
    static final double SWORD_LENGTH = 13.15;
    private static final ResourceLocation DIAMOND_OUTER =
            ResourceLocation.withDefaultNamespace("textures/models/armor/diamond_layer_1.png");
    private static final ResourceLocation DIAMOND_INNER =
            ResourceLocation.withDefaultNamespace("textures/models/armor/diamond_layer_2.png");
    private static final ResourceLocation LINGXU_OUTER =
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "textures/models/armor/lingxu_layer_1.png");
    private static final ResourceLocation LINGXU_INNER =
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "textures/models/armor/lingxu_layer_2.png");

    private final ItemRenderer items;
    private final HumanoidArmorModel<SteveEntity> outer;
    private final HumanoidArmorModel<SteveEntity> inner;
    private ItemStack oldSword;
    private final StevePhaseTransitionSword sword = new StevePhaseTransitionSword();

    StevePhaseTransitionVisuals(EntityRendererProvider.Context context) {
        items = context.getItemRenderer();
        outer = new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR));
        inner = new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR));
    }

    void render(SteveEntity steve, float partialTick, PoseStack stack, MultiBufferSource buffers) {
        float age = steve.phaseTransitionAge(partialTick);
        Vec3 toCamera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()
                .subtract(steve.getPosition(partialTick));
        Vec3 view = toCamera.multiply(1, 0, 1).normalize();
        if (view.lengthSqr() < 1e-4) {
            view = Vec3.directionFromRotation(0, steve.getYRot());
        }
        Vec3 right = UP.cross(view);
        if (age < 32) {
            shatter(steve, stack, buffers, age, right);
        }
        if (age >= StevePhaseTransition.PORTAL_OPEN && age < StevePhaseTransition.IMPACT) {
            Vec3 center = SteveBlackHoleVisuals.CENTER;
            Vec3 portalView = toCamera.subtract(center).normalize();
            SteveBlackHoleVisuals.render(stack, buffers, portalView.lengthSqr() > .01 ? portalView : view, age);
            if (age >= StevePhaseTransition.GEAR_RELEASE) {
                Vec3 bladeRight = right.yRot(Mth.sin(age * .035F) * .24F);
                sword.render(stack, buffers, center, bladeRight, SWORD_LENGTH, swordDepth(age, SWORD_LENGTH, center.y));
                flyArmor(stack, buffers, center, age);
            }
        }
        if (age >= StevePhaseTransition.ASCENT_START && age < StevePhaseTransition.IMPACT) {
            StevePhaseEnergy.render(stack, buffers, age, view);
        } else if (age >= StevePhaseTransition.IMPACT) {
            impact(stack, buffers, age, right);
        }
    }

    static double swordDepth(float age, double length, double portalY) {
        double half = length * .5;
        if (age < StevePhaseTransition.SWORD_DROP) {
            return half * StevePhaseTransition.ease((age - StevePhaseTransition.GEAR_RELEASE)
                    / (StevePhaseTransition.SWORD_DROP - StevePhaseTransition.GEAR_RELEASE));
        }
        double fall = Mth.clamp((age - StevePhaseTransition.SWORD_DROP)
                / (StevePhaseTransition.IMPACT - StevePhaseTransition.SWORD_DROP), 0, 1);
        return Mth.lerp(fall * fall, half, portalY - .20);
    }

    static Vec3 armorAt(int piece, Vec3 portal, float age) {
        float elapsed = Math.max(0, age - StevePhaseTransition.GEAR_RELEASE - piece * 2.2F);
        double flight = Mth.clamp(elapsed / 26F, 0, 1);
        double turn = piece * TAU / 4 + TAU * 1.18 * flight + Math.max(0, elapsed - 26) * .22;
        double ringHeight = piece < 2 ? 1.42 : .64;
        double gather = StevePhaseTransition.ease((age - StevePhaseTransition.SWORD_DROP)
                / (StevePhaseTransition.IMPACT - StevePhaseTransition.SWORD_DROP));
        double radius = Mth.lerp(StevePhaseTransition.ease((float) flight), 2.25, 1.38) * (1 - .87 * gather);
        double height = Mth.lerp(flight * flight * (3 - 2 * flight), portal.y - .13, ringHeight)
                + .13 * Math.sin(turn * 1.2) * flight;
        return new Vec3(radius * Math.cos(turn), height, radius * Math.sin(turn));
    }

    private void flyArmor(PoseStack stack, MultiBufferSource buffers, Vec3 center, float age) {
        for (int piece = 0; piece < 4; piece++) {
            float open = StevePhaseTransition.ease((age - StevePhaseTransition.GEAR_RELEASE - piece * 2.2F) / 4);
            if (open <= .01F) continue;
            Vec3 now = armorAt(piece, center, age);
            float tilt = (float) Math.sin(age * .13 + piece) * 23;
            renderArmor(stack, buffers, piece, now, age * 10 + piece * 86, tilt, .85F * open, true);
        }
    }

    private void shatter(SteveEntity steve, PoseStack stack, MultiBufferSource buffers, float age, Vec3 right) {
        if (age < 11) {
            float t = age / 11;
            for (int piece = 0; piece < 4; piece++) {
                double angle = piece * 1.72 + steve.getYRot() * Mth.DEG_TO_RAD;
                Vec3 part = new Vec3(Math.cos(angle) * t * 1.8, 1 + .33 * Math.sin(piece * 1.7) + 1.4 * t - 1.1 * t * t,
                        Math.sin(angle) * t * 1.8);
                renderArmor(stack, buffers, piece, part, piece * 72 + age * 25, age * 12, 1 - .65F * t, false);
            }
            stack.pushPose();
            stack.translate(.35 + 1.35 * t, 1 + .85 * t, -.40 - t);
            stack.mulPose(Axis.XP.rotationDegrees(35 + age * 24));
            stack.mulPose(Axis.YP.rotationDegrees(age * 27));
            stack.scale(1 - t * .55F, 1 - t * .55F, 1 - t * .55F);
            if (oldSword == null) {
                oldSword = new ItemStack(Items.DIAMOND_SWORD);
            }
            items.renderStatic(oldSword, ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    stack, buffers, steve.level(), steve.getId());
            stack.popPose();
        }
        var glow = buffers.getBuffer(GLOW);
        var matrix = stack.last().pose();
        float opacity = 1 - StevePhaseTransition.ease((age - 5) / 27);
        for (int i = 0; i < 42; i++) {
            double angle = i * 2.39996, time = age * (.028 + .008 * (i % 6));
            Vec3 part = new Vec3(Math.cos(angle) * time * (2.4 + .15 * (i % 7)),
                    .45 + .29 * (i % 5) + time * (1.05 + .18 * (i % 4)) - time * time * 1.33,
                    Math.sin(angle) * time * (2.4 + .15 * (i % 7)));
            spark(glow, matrix, part, right, (.038 + .018 * (i % 4)) * opacity,
                    i % 4 == 0 ? 0xE4FDFF : 0x3BCFEE, (int) (191 * opacity));
        }
    }

    private void renderArmor(PoseStack stack, MultiBufferSource buffers, int piece, Vec3 center, float yaw, float tilt,
                             float scale, boolean lingxu) {
        boolean leggings = piece == 2;
        var model = leggings ? inner : outer;
        model.setAllVisible(false);
        float pivot = switch (piece) {
            case 0 -> {
                model.head.visible = true;
                model.hat.visible = true;
                yield -.25F;
            }
            case 1 -> {
                model.body.visible = true;
                model.rightArm.visible = model.leftArm.visible = true;
                yield .33F;
            }
            case 2 -> {
                model.body.visible = true;
                model.rightLeg.visible = model.leftLeg.visible = true;
                yield .83F;
            }
            default -> {
                model.rightLeg.visible = model.leftLeg.visible = true;
                yield 1.29F;
            }
        };
        stack.pushPose();
        stack.translate(center.x, center.y, center.z);
        stack.mulPose(Axis.YP.rotationDegrees(yaw));
        stack.mulPose(Axis.ZP.rotationDegrees(tilt));
        stack.scale(-scale, -scale, scale);
        stack.translate(0, -pivot, 0);
        var texture = lingxu ? (leggings ? LINGXU_INNER : LINGXU_OUTER) : (leggings ? DIAMOND_INNER : DIAMOND_OUTER);
        model.renderToBuffer(stack, buffers.getBuffer(RenderType.armorCutoutNoCull(texture)),
                LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        if (lingxu) {
            model.renderToBuffer(stack, buffers.getBuffer(RenderType.armorEntityGlint()),
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        }
        stack.popPose();
    }

    private static void impact(PoseStack stack, MultiBufferSource buffers, float age, Vec3 right) {
        float elapsed = age - StevePhaseTransition.IMPACT, t = elapsed / (StevePhaseTransition.DURATION - StevePhaseTransition.IMPACT);
        double radius = .5 + 4.6 * StevePhaseTransition.ease(t * 1.12F);
        var buffer = buffers.getBuffer(GLOW);
        var matrix = stack.last().pose();
        Vec3 pivot = new Vec3(0, .14 + .15 * (1 - t), 0);
        for (int i = 0; i < 44; i++) {
            double a = i * TAU / 44, b = (i + 1) * TAU / 44;
            annulus(buffer, matrix, pivot, new Vec3(1, 0, 0), new Vec3(0, 0, 1),
                    radius, radius + .36 * (1 - t), a, b, 0xFF4869, (int) (147 * (1 - t)), 0);
        }
        for (int i = 0; i < 24; i++) {
            double a = i * 2.39996;
            double r = radius * (.43 + .13 * (i % 5));
            spark(buffer, matrix, new Vec3(r * Math.cos(a), .30 + (.28 + .17 * (i % 6)) * Math.sin(Math.PI * t), r * Math.sin(a)),
                    right, .05, 0xE794FF, (int) (190 * (1 - t)));
        }
    }

    private static Vec3 circle(Vec3 center, Vec3 right, Vec3 vertical, double radius, double angle) {
        return center.add(right.scale(radius * Math.cos(angle))).add(vertical.scale(radius * Math.sin(angle)));
    }

    private static void annulus(VertexConsumer buffer, Matrix4f matrix, Vec3 center, Vec3 right, Vec3 vertical,
                                double inside, double outside, double a, double b, int color, int innerAlpha, int outerAlpha) {
        quad(buffer, matrix, circle(center, right, vertical, inside, a), circle(center, right, vertical, inside, b),
                circle(center, right, vertical, outside, b), circle(center, right, vertical, outside, a),
                color, innerAlpha, innerAlpha, outerAlpha, outerAlpha);
    }

    private static void spark(VertexConsumer buffer, Matrix4f matrix, Vec3 center, Vec3 right, double scale,
                              int color, int alpha) {
        Vec3 width = right.scale(scale), height = UP.scale(scale * 1.42);
        quad(buffer, matrix, center.subtract(height), center.add(width), center.add(height), center.subtract(width),
                color, 0, alpha, alpha / 2, 0);
    }

    static void quad(VertexConsumer buffer, Matrix4f matrix, Vec3 a, Vec3 b, Vec3 c, Vec3 d,
                     int color, int alphaA, int alphaB, int alphaC, int alphaD) {
        vertex(buffer, matrix, a, color, alphaA);
        vertex(buffer, matrix, b, color, alphaB);
        vertex(buffer, matrix, c, color, alphaC);
        vertex(buffer, matrix, d, color, alphaD);
    }

    private static void vertex(VertexConsumer buffer, Matrix4f matrix, Vec3 point, int color, int alpha) {
        buffer.addVertex(matrix, (float) point.x, (float) point.y, (float) point.z).setColor(color | alpha << 24);
    }

    private static final class EffectType extends RenderType {
        static final RenderType GLOW = create("mathmaster_steve_phase_glow", DefaultVertexFormat.POSITION_COLOR,
                VertexFormat.Mode.QUADS, 8192, false, false, CompositeState.builder()
                        .setShaderState(POSITION_COLOR_SHADER).setTransparencyState(LIGHTNING_TRANSPARENCY)
                        .setCullState(NO_CULL).setDepthTestState(LEQUAL_DEPTH_TEST).setWriteMaskState(COLOR_WRITE)
                        .createCompositeState(false));

        private EffectType() {
            super("mathmaster_steve_phase", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS,
                    8192, false, false, () -> {}, () -> {});
        }
    }
}
