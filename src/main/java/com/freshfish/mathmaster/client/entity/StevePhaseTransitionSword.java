package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.MathMaster;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** The Lingxu blade is extruded from its item sprite and clipped at the mouth of the portal. */
final class StevePhaseTransitionSword {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "textures/item/lingxu_sword.png");
    private static final float THICKNESS = 1 / 32F;
    private List<Edge> spriteEdges;

    void render(PoseStack stack, MultiBufferSource buffers, Vec3 portal, Vec3 right, double length, double emerged) {
        if (emerged <= 0) {
            return;
        }
        var blade = new Blade(portal, right, right.cross(new Vec3(0, 1, 0)), length, emerged);
        var buffer = buffers.getBuffer(CinematicBlade.TYPE);
        var pose = stack.last();
        for (float z : new float[]{THICKNESS, -THICKNESS}) {
            surface(buffer, pose, portal.y, blade.point(0, 0, z), blade.point(0, 1, z),
                    blade.point(1, 1, z), blade.point(1, 0, z));
        }
        if (spriteEdges == null) {
            spriteEdges = readEdges();
        }
        for (Edge edge : spriteEdges) {
            surface(buffer, pose, portal.y,
                    blade.point(edge.u0, edge.v0, -THICKNESS).withUv(edge.u, edge.v),
                    blade.point(edge.u1, edge.v1, -THICKNESS).withUv(edge.u, edge.v),
                    blade.point(edge.u1, edge.v1, THICKNESS).withUv(edge.u, edge.v),
                    blade.point(edge.u0, edge.v0, THICKNESS).withUv(edge.u, edge.v));
        }
    }

    private static void surface(VertexConsumer buffer, PoseStack.Pose pose, double ceiling,
                                Point a, Point b, Point c, Point d) {
        if (Math.min(Math.min(a.pos.y, b.pos.y), Math.min(c.pos.y, d.pos.y)) >= ceiling) {
            return;
        }
        Vec3 normal = b.pos.subtract(a.pos).cross(c.pos.subtract(a.pos)).normalize();
        if (Math.max(Math.max(a.pos.y, b.pos.y), Math.max(c.pos.y, d.pos.y)) <= ceiling) {
            vertex(buffer, pose, a, normal);
            vertex(buffer, pose, b, normal);
            vertex(buffer, pose, c, normal);
            vertex(buffer, pose, d, normal);
            return;
        }
        Point[] corners = {a, b, c, d};
        List<Point> clipped = new ArrayList<>(5);
        Point last = d;
        for (Point next : corners) {
            boolean inside = next.pos.y <= ceiling, wasInside = last.pos.y <= ceiling;
            if (inside != wasInside) {
                double t = (ceiling - last.pos.y) / (next.pos.y - last.pos.y);
                clipped.add(new Point(last.pos.lerp(next.pos, t), (float) Mth.lerp(t, last.u, next.u),
                        (float) Mth.lerp(t, last.v, next.v)));
            }
            if (inside) {
                clipped.add(next);
            }
            last = next;
        }
        for (int i = 1; i + 1 < clipped.size(); i++) {
            vertex(buffer, pose, clipped.getFirst(), normal);
            vertex(buffer, pose, clipped.get(i), normal);
            vertex(buffer, pose, clipped.get(i + 1), normal);
            vertex(buffer, pose, clipped.get(i + 1), normal);
        }
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, Point point, Vec3 normal) {
        buffer.addVertex(pose.pose(), (float) point.pos.x, (float) point.pos.y, (float) point.pos.z)
                .setColor(255, 239, 255, 255).setUv(point.u, point.v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
    }

    private static List<Edge> readEdges() {
        var edges = new ArrayList<Edge>();
        try (var stream = Minecraft.getInstance().getResourceManager().open(TEXTURE);
             var image = NativeImage.read(stream)) {
            int width = image.getWidth(), height = image.getHeight();
            for (int row = 0; row < height; row++) {
                for (int col = 0; col < width; col++) {
                    if (!solid(image, col, row)) {
                        continue;
                    }
                    float u = col / (float) width, v = row / (float) height;
                    float u1 = (col + 1) / (float) width, v1 = (row + 1) / (float) height;
                    float centerU = (u + u1) * .5F, centerV = (v + v1) * .5F;
                    if (!solid(image, col - 1, row)) edges.add(new Edge(u, v, u, v1, centerU, centerV));
                    if (!solid(image, col + 1, row)) edges.add(new Edge(u1, v1, u1, v, centerU, centerV));
                    if (!solid(image, col, row - 1)) edges.add(new Edge(u1, v, u, v, centerU, centerV));
                    if (!solid(image, col, row + 1)) edges.add(new Edge(u, v1, u1, v1, centerU, centerV));
                }
            }
        } catch (IOException ignored) {
            // The two cutout faces remain available through the game's texture manager.
        }
        return edges;
    }

    private static boolean solid(NativeImage image, int x, int y) {
        return x >= 0 && y >= 0 && x < image.getWidth() && y < image.getHeight()
                && (image.getPixelRGBA(x, y) >>> 24) >= 128;
    }

    private record Blade(Vec3 portal, Vec3 right, Vec3 normal, double length, double emerged) {
        Point point(float u, float v, float z) {
            double side = (u + v - 1) * length * .5;
            double y = (1 - u + v) * length * .5 - emerged;
            return new Point(portal.add(right.scale(side)).add(0, y, 0).add(normal.scale(z * length)), u, v);
        }
    }

    private record Point(Vec3 pos, float u, float v) {
        Point withUv(float texU, float texV) {
            return new Point(pos, texU, texV);
        }
    }

    private record Edge(float u0, float v0, float u1, float v1, float u, float v) {}

    private static final class CinematicBlade extends RenderType {
        static final RenderType TYPE = create("mathmaster_steve_cinematic_blade", DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS, 8192, false, false, CompositeState.builder()
                        .setShaderState(RENDERTYPE_ENTITY_CUTOUT_NO_CULL_SHADER)
                        .setTextureState(new TextureStateShard(TEXTURE, false, false))
                        .setCullState(NO_CULL).setDepthTestState(NO_DEPTH_TEST).setWriteMaskState(COLOR_WRITE)
                        .setLightmapState(LIGHTMAP).setOverlayState(OVERLAY).createCompositeState(false));

        private CinematicBlade() {
            super("mathmaster_steve_cinematic_blade", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS,
                    8192, false, false, () -> {}, () -> {});
        }
    }
}
