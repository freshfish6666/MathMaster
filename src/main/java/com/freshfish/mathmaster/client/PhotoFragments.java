package com.freshfish.mathmaster.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.model.pipeline.VertexConsumerWrapper;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Split posed model faces into moving pieces while keeping the original skin / armor UVs. */
final class PhotoFragments extends VertexConsumerWrapper {
    private final Matrix4f view;
    private final int pixels;
    private final int textureHeight;
    private final float age;
    private final float spread;
    private final Vector3f origin = new Vector3f(), across = new Vector3f(), down = new Vector3f();
    private final Vector3f corner = new Vector3f();
    private int vertex, piece;
    private float u0, v0, du;

    PhotoFragments(VertexConsumer out, Matrix4f view, int pixels, int textureHeight, float age, float spread) {
        super(out);
        this.view = view;
        this.pixels = pixels;
        this.textureHeight = textureHeight;
        this.age = age;
        this.spread = spread;
    }

    // ModelPart.Cube.compile submits a complete vertex per call. Each face is a rectangle,
    // so corners 0, 1 and 3 suffice, including mirrored limbs and slim arms.
    @Override
    public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int light,
                          float nx, float ny, float nz) {
        switch (vertex++ & 3) {
            case 0 -> {
                origin.set(x, y, z);
                u0 = u;
                v0 = v;
                return;
            }
            case 1 -> {
                across.set(x, y, z).sub(origin);
                du = u - u0;
                return;
            }
            case 2 -> { return; }
            default -> down.set(x, y, z).sub(origin);
        }

        float dv = v - v0;
        int cols = Math.max(1, Math.round(Math.abs(du) * 64 / pixels));
        int rows = Math.max(1, Math.round(Math.abs(dv) * textureHeight / pixels));
        across.div(cols);
        down.div(rows);
        du /= cols;
        dv /= rows;
        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < cols; col++) {
                int seed = Mth.murmurHash3Mixer(++piece);
                float angle = (seed & 1023) * Mth.TWO_PI / 1024 + age * .19F;
                float radius = (.07F + ((seed >>> 10) & 255) * .00115F) * spread;
                float fall = (.09F - ((seed >>> 18) & 255) * .002F) * spread;
                float inset = spread * (.15F + (seed >>> 26) * .002F);
                // Apply displacement in world axes. Turning the camera cannot move a piece.
                view.transformDirection(Mth.cos(angle) * radius, fall, Mth.sin(angle) * radius, corner);
                corner.add(origin).fma(col + inset, across).fma(row + inset, down);
                float width = 1 - 2 * inset;
                float left = u0 + col * du;
                float top = v0 + row * dv;
                parent.addVertex(corner.x, corner.y, corner.z, color, left, top, overlay, light, nx, ny, nz);
                corner.fma(width, across);
                parent.addVertex(corner.x, corner.y, corner.z, color, left + du, top, overlay, light, nx, ny, nz);
                corner.fma(width, down);
                parent.addVertex(corner.x, corner.y, corner.z, color, left + du, top + dv, overlay, light, nx, ny, nz);
                corner.fma(-width, across);
                parent.addVertex(corner.x, corner.y, corner.z, color, left, top + dv, overlay, light, nx, ny, nz);
            }
        }
    }
}
