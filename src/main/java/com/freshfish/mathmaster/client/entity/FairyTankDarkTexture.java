package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.FairyValleyTank;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class FairyTankDarkTexture {
    static final ResourceLocation SKIN = ResourceLocation.fromNamespaceAndPath(
            MathMaster.MODID, "textures/entity/fairy_valley_tank_dark.png");
    private static final int TILE_SIZE = 128;

    private FairyTankDarkTexture() {}

    static float[] project(int group, int paint, float[] vertices, int[] indices) {
        float[] uv = new float[indices.length * 2];
        for (int i = 0; i < indices.length; i += 3) {
            int a = indices[i], b = indices[i + 1], c = indices[i + 2];
            float nx = vertices[a + 3] + vertices[b + 3] + vertices[c + 3];
            float ny = vertices[a + 4] + vertices[b + 4] + vertices[c + 4];
            float nz = vertices[a + 5] + vertices[b + 5] + vertices[c + 5];
            int plane = Math.abs(ny) >= Math.max(Math.abs(nx), Math.abs(nz)) ? 1 : Math.abs(nx) >= Math.abs(nz) ? 0 : 2;
            // Project each triangle as a unit to keep the atlas seams on triangle edges.
            int tile = switch (plane) {
                case 0 -> nx < 0 ? 0 : 1;
                case 1 -> ny < 0 ? 5 : 2;
                default -> nz < 0 ? 4 : 3;
            };
            if (group == 0 && paint == 1) tile = 6;
            if (group == 2) tile = 7;
            for (int corner = i; corner < i + 3; corner++) {
                int point = indices[corner];
                float x = vertices[point], y = vertices[point + 1], z = vertices[point + 2];
                float u = plane == 0 ? (z + 2.4F) / 4.8F : (x + 1.2F) / 2.4F;
                float v = plane == 1 ? (2.4F - z) / 4.8F : (3F - y) / 3F;
                if (group == 2) {
                    u = (z - .97F) / 2.68F;
                    v = .5F + (plane == 1 ? x : y - (float) FairyValleyTank.BORE_Y) / .15F;
                }
                uv[corner * 2] = atlasCoordinate(u, tile % 4, 4);
                uv[corner * 2 + 1] = atlasCoordinate(v, tile / 4, 2);
            }
        }
        return uv;
    }

    private static float atlasCoordinate(float coordinate, int tile, int tiles) {
        return (tile * TILE_SIZE + 1.5F + Mth.clamp(coordinate, 0F, 1F) * (TILE_SIZE - 3)) / (TILE_SIZE * tiles);
    }
}
