package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.FairyValleyLetter;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public final class FairyValleyLetterRenderer extends EntityRenderer<FairyValleyLetter> {
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(MathMaster.MODID,
            "models/entity/fairy_qxq.mesh");
    private static final float SCALE = .00080F;
    private static final int KEYFRAMES = 25;
    private static final int MINT = 0xFF5CE0AE, BRIGHT_MINT = 0xFF79EEBF;
    private static final int Q_SKIN = 0xFF642D48, X_SKIN = 0xFF76354C;
    private static final int TOOTH = 0xFFE9C9A2, CLAW = 0xFFAA777D;
    private final Piece[] letters = new Piece[3];

    public FairyValleyLetterRenderer(EntityRendererProvider.Context context, float shadow) {
        super(context);
        shadowRadius = shadow;
        try (var input = new DataInputStream(new BufferedInputStream(context.getResourceManager().open(MODEL)))) {
            if (input.readInt() != 0x46515831 || input.readUnsignedByte() != KEYFRAMES) throw new IOException("Invalid QXQ mesh");
            for (int part = 0; part < letters.length; part++) {
                int count = input.readUnsignedShort(), triangles = input.readUnsignedShort();
                if (triangles % 3 != 0) throw new IOException("Unaligned QXQ triangle data");
                var vertices = new float[count * 6];
                for (int i = 0; i < vertices.length; i += 6) {
                    for (int axis = 0; axis < 3; axis++) vertices[i + axis] = input.readShort() * SCALE;
                    for (int axis = 3; axis < 6; axis++) vertices[i + axis] = input.readByte() / 127F;
                }
                var indices = new int[triangles];
                for (int i = 0; i < indices.length; i++) {
                    indices[i] = input.readUnsignedShort() * 6;
                    if (indices[i] >= vertices.length) throw new IOException("QXQ mesh index out of bounds");
                }
                var motion = new float[KEYFRAMES * 6];
                for (int i = 0; i < motion.length; i++) motion[i] = input.readFloat() * (i % 6 < 3 ? SCALE : 1);
                letters[part] = new Piece(vertices, indices, motion);
            }
            if (input.read() != -1) throw new IOException("Trailing QXQ mesh data");
        } catch (IOException failure) {
            throw new IllegalStateException("Could not load " + MODEL, failure);
        }
    }

    @Override public ResourceLocation getTextureLocation(FairyValleyLetter entity) { return WHITE; }

    @Override public void render(FairyValleyLetter entity, float yaw, float partialTick, PoseStack poses,
                                 MultiBufferSource buffers, int light) {
        var sink = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
        int overlay = OverlayTexture.pack(0, OverlayTexture.v(entity.hurtTime > 0 || entity.deathTime > 0));
        float age = entity.tickCount + partialTick;
        poses.pushPose();
        poses.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot)));
        if (entity.form() == FairyValleyLetter.Form.QXQ) {
            renderTrio(entity, age, poses, sink, light, overlay);
        } else if (entity.form() == FairyValleyLetter.Form.Q) {
            renderQ(entity, age, poses, sink, light, overlay);
        } else {
            renderX(entity, age, poses, sink, light, overlay);
        }
        poses.popPose();
        super.render(entity, yaw, partialTick, poses, buffers, light);
    }

    private void renderTrio(FairyValleyLetter entity, float age, PoseStack poses, VertexConsumer sink, int light, int overlay) {
        float frame = (age * 1.2F) % (KEYFRAMES - 1);
        int current = Mth.floor(frame) * 6;
        float blend = frame - Mth.floor(frame);
        float pulling = entity.converting() ? .085F + .045F * Mth.sin(age * 1.7F) : 0;
        for (int i = 0; i < letters.length; i++) {
            var letter = letters[i];
            poses.pushPose();
            poses.translate(sample(letter, current, 0, blend) + (i - 1) * pulling, .108F + sample(letter, current, 1, blend),
                    sample(letter, current, 2, blend));
            poses.scale(sample(letter, current, 3, blend), sample(letter, current, 4, blend), sample(letter, current, 5, blend));
            draw(letter, poses.last(), sink, i == 1 ? BRIGHT_MINT : MINT, light, overlay);
            poses.popPose();
        }
    }

    private void renderQ(FairyValleyLetter entity, float age, PoseStack poses, VertexConsumer sink, int light, int overlay) {
        float squash = entity.windingUp() ? -.15F : entity.striking() ? .10F : Mth.sin(age * .64F) * .045F;
        poses.scale(1 - squash * .45F, 1 + squash, 1 - squash * .45F);
        poses.translate(-.058, .105, 0);
        draw(letters[0], poses.last(), sink, Q_SKIN, light, overlay);
        for (int i = 0; i < 10; i++) {
            double angle = Math.TAU * (i + .4) / 10;
            var outward = new Vec3(Math.cos(angle), Math.sin(angle), 0);
            Vec3 center = new Vec3(0, .378, .084).add(outward.scale(.26));
            double length = (i % 3 == 0 ? .113 : .081) + (entity.striking() ? .023 : 0);
            fang(poses.last(), sink, center, center.subtract(outward.scale(length)).add(0, 0, .064),
                    .041, TOOTH, light, overlay);
        }
        for (int side : new int[]{-1, 1}) {
            fang(poses.last(), sink, new Vec3(side * .31, .22, .076),
                    new Vec3(side * .46, .29 + Mth.sin(age * .3F + side) * .035F, .12), .053, CLAW, light, overlay);
        }
    }

    private void renderX(FairyValleyLetter entity, float age, PoseStack poses, VertexConsumer sink, int light, int overlay) {
        float spread = entity.windingUp() ? 1.12F : 1F;
        float pitch = entity.striking() ? 21F : entity.windingUp() ? -12F : Mth.sin(age * .48F) * 6;
        poses.translate(0, .32, 0);
        poses.mulPose(Axis.XP.rotationDegrees(pitch));
        poses.scale(1.55F * spread, 1.50F, 1.5F);
        poses.translate(0, -.267, 0);
        draw(letters[1], poses.last(), sink, X_SKIN, light, overlay);
        for (int horizontal : new int[]{-1, 1}) {
            for (int vertical : new int[]{-1, 1}) {
                Vec3 root = new Vec3(horizontal * .139, .26 + vertical * .132, .025);
                double curl = entity.windingUp() ? .021 : Mth.sin(age * .45F + horizontal * vertical) * .017;
                Vec3 knuckle = root.add(horizontal * (.096 + curl), vertical * .051, .039);
                Vec3 tip = knuckle.add(horizontal * .028, -vertical * .061, .095);
                fang(poses.last(), sink, root, knuckle.add(horizontal * .045, vertical * .014, .012),
                        .053, CLAW, light, overlay);
                fang(poses.last(), sink, knuckle, tip, .043, TOOTH, light, overlay);
            }
        }
        fang(poses.last(), sink, new Vec3(-.052, .271, .079), new Vec3(-.025, .228, .118), .023, TOOTH, light, overlay);
        fang(poses.last(), sink, new Vec3(.049, .269, .078), new Vec3(.023, .227, .115), .021, TOOTH, light, overlay);
    }

    private static float sample(Piece piece, int current, int element, float delta) {
        return Mth.lerp(delta, piece.motion[current + element], piece.motion[current + element + 6]);
    }

    private static void draw(Piece piece, PoseStack.Pose pose, VertexConsumer out, int color, int light, int overlay) {
        var data = piece.vertices;
        var indices = piece.indices;
        for (int i = 0; i < indices.length; i += 3) {
            for (int corner = 0; corner < 4; corner++) {
                int v = indices[i + Math.min(corner, 2)];
                out.addVertex(pose, data[v], data[v + 1], data[v + 2]).setColor(color).setUv(.5F, .5F)
                        .setOverlay(overlay).setLight(light).setNormal(pose, data[v + 3], data[v + 4], data[v + 5]);
            }
        }
    }

    private static void fang(PoseStack.Pose pose, VertexConsumer out, Vec3 root, Vec3 tip, double width,
                             int color, int light, int overlay) {
        Vec3 across = new Vec3(root.y - tip.y, tip.x - root.x, 0).normalize().scale(width);
        Vec3 left = root.add(across), right = root.subtract(across), ridge = root.add(0, 0, .045);
        triangle(pose, out, left, ridge, tip, color, light, overlay);
        triangle(pose, out, ridge, right, tip, color, light, overlay);
        triangle(pose, out, right, left, tip, color, light, overlay);
    }

    private static void triangle(PoseStack.Pose pose, VertexConsumer out, Vec3 a, Vec3 b, Vec3 c,
                                 int color, int light, int overlay) {
        Vec3 n = b.subtract(a).cross(c.subtract(a)).normalize();
        point(pose, out, a, n, color, light, overlay);
        point(pose, out, b, n, color, light, overlay);
        point(pose, out, c, n, color, light, overlay);
        point(pose, out, c, n, color, light, overlay);
    }

    private static void point(PoseStack.Pose pose, VertexConsumer out, Vec3 p, Vec3 n, int color, int light, int overlay) {
        out.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(color).setUv(.5F, .5F)
                .setOverlay(overlay).setLight(light).setNormal(pose, (float) n.x, (float) n.y, (float) n.z);
    }

    private record Piece(float[] vertices, int[] indices, float[] motion) {}
}
