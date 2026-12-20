package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.SteveEntity;
import com.freshfish.mathmaster.entity.StevePhaseTransition;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

final class StevePhaseTwoAuraLayer extends RenderLayer<SteveEntity, SteveModel> {
    private static final ResourceLocation WHITE_PUPILS =
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "textures/entity/steve/white_pupils.png");
    // The two vanilla pupil texels are (10,12) and (13,12), on the fifth row of the face.
    private static final double PUPIL_Y = -3.5 / 16;
    private static final double PUPIL_X = 1.5 / 16;
    private static final Vec3 HORIZONTAL = new Vec3(1, 0, 0);
    private static final Vec3 VERTICAL = new Vec3(0, 1, 0);
    private final RenderType skinGlow;

    StevePhaseTwoAuraLayer(SteveRenderer renderer, ResourceLocation skin) {
        super(renderer);
        skinGlow = RenderType.eyes(skin);
    }

    @Override
    public void render(PoseStack stack, MultiBufferSource buffers, int light, SteveEntity steve, float stride,
                       float swing, float partialTick, float tick, float headYaw, float headPitch) {
        if (steve.isInvisible() || (!steve.isPhaseTransitioning() && !steve.isPhaseTwo())) {
            return;
        }
        float age = steve.phaseTransitionAge(partialTick);
        boolean radiating = age >= 0 && age < StevePhaseTransition.IMPACT;
        float energy = radiating ? StevePhaseEnergy.intensity(age) : 0;
        if (energy > 0) {
            int red = (int) Mth.clamp((123 + 26 * Mth.sin(age * .14F)) * energy, 0, 235);
            int tint = 0xFF000000 | (red << 16) | (red / 5 << 8) | red / 4;
            getParentModel().renderToBuffer(stack, buffers.getBuffer(skinGlow), LightTexture.FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY, tint);
        }

        var head = getParentModel().head;
        if (steve.isAlive()) {
            renderGlow(head, stack, buffers, age, energy);
        }
        renderPupils(head, stack, buffers);
    }

    static void renderPupils(ModelPart head, PoseStack stack, MultiBufferSource buffers) {
        head.render(stack, buffers.getBuffer(RenderType.entityCutoutNoCullZOffset(WHITE_PUPILS)),
                LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
    }

    static Vec3 pupil(double side) {
        return new Vec3(side * PUPIL_X, PUPIL_Y, -.290);
    }

    static void renderGlow(ModelPart head, PoseStack stack, MultiBufferSource buffers, float age, float energy) {
        stack.pushPose();
        head.translateAndRotate(stack);
        var glow = buffers.getBuffer(StevePhaseTransitionVisuals.GLOW);
        var pose = stack.last().pose();
        for (int side : new int[]{-1, 1}) {
            Vec3 eye = pupil(side);
            float breath = .89F + .11F * Mth.sin(age * .096F + side * .46F);
            double halo = .19 + .22 * energy;
            StevePhaseEnergy.glow(glow, pose, eye, HORIZONTAL.scale(halo), VERTICAL.scale(halo * .74),
                    0xC81D3D, (int) (breath * (62 + 46 * energy)));
            StevePhaseEnergy.glow(glow, pose, eye.add(0, 0, -.035), HORIZONTAL.scale(.095 + .07 * energy),
                    VERTICAL.scale(.072 + .05 * energy), 0xFF4A55, (int) (66 + 38 * energy));
            beam(glow, pose, eye, side, energy, breath);
        }
        stack.popPose();
    }

    private static void beam(VertexConsumer out, Matrix4f pose, Vec3 eye, int side, float energy, float breath) {
        double reach = (.71 + 3.1 * energy) * breath;
        double spread = .095 + .32 * energy;
        Vec3 last = eye;
        double lastWidth = .038;
        for (int i = 1; i <= 12; i++) {
            double part = i / 12.0, previous = (i - 1) / 12.0;
            Vec3 next = eye.add(side * spread * part * part * .48, -.04 * part, -reach * part);
            double width = .038 + spread * Math.sqrt(part);
            int from = beamAlpha(previous, energy, breath), to = beamAlpha(part, energy, breath);
            StevePhaseEnergy.softRibbon(out, pose, last, next, HORIZONTAL.scale(lastWidth),
                    HORIZONTAL.scale(width), 0xE62744, from, to);
            StevePhaseEnergy.softRibbon(out, pose, last, next, VERTICAL.scale(lastWidth * .86),
                    VERTICAL.scale(width * .86), 0xD82B4C, from, to);
            last = next;
            lastWidth = width;
        }
    }

    private static int beamAlpha(double part, float energy, float breath) {
        double ignition = .58 + .42 * Math.min(1, part * 5);
        return (int) ((47 + 54 * energy) * breath * ignition * (1 - part) * (1 - part));
    }
}
