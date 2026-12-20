package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.client.PrismBeamRenderType;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;

/** Code-native original mesh. Rotating vertices stay inside the collision sphere of radius 1. */
public final class AlgebraFireballMesh {
    private static final float STEP = .28F, HALF = STEP / 2;
    private static final List<Ember> SHELL = createShell();
    private static final int[][] CORNERS={{-1,-1,-1},{1,-1,-1},{1,1,-1},{-1,1,-1},
            {-1,-1,1},{1,-1,1},{1,1,1},{-1,1,1}};
    private static final int[][] FACES={{0,3,2,1},{4,5,6,7},{0,4,7,3},{1,2,6,5},{0,1,5,4},{3,7,6,2}};
    private record Ember(float x, float y, float z, int seed) {}

    private AlgebraFireballMesh() {}

    private static List<Ember> createShell() {
        List<Ember> cells = new ArrayList<>();
        for (int x=-3; x<=3; x++) for (int y=-3; y<=3; y++) for (int z=-3; z<=3; z++) {
            float px=x*STEP, py=y*STEP, pz=z*STEP;
            float cx=Math.abs(px)+HALF, cy=Math.abs(py)+HALF, cz=Math.abs(pz)+HALF;
            if (px*px+py*py+pz*pz < .30F || cx*cx+cy*cy+cz*cz > 1) continue;
            int seed = (x+3)*71 + (y+3)*37 + (z+3)*17;
            // Broken shell exposes the white-hot core between voxel embers.
            if (seed % 7 != 0) cells.add(new Ember(px,py,pz,seed));
        }
        return List.copyOf(cells);
    }

    public static void render(PoseStack pose, MultiBufferSource buffers, float age) {
        // Switching shared RenderTypes ends the previous builder: finish each pass before acquiring the next.
        renderSolid(pose, buffers.getBuffer(AlgebraFireballRenderType.SOLID), age);
        renderGlow(pose, buffers.getBuffer(PrismBeamRenderType.BEAM), age);
    }

    public static void renderSolid(PoseStack pose, VertexConsumer solid, float age) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(age * 3));
        pose.mulPose(Axis.XP.rotationDegrees(age * 1.7F));
        cube(pose,solid,0,0,0,.31F,0xFFFFE7A0);
        for (Ember cell : SHELL) {
            float pulse = .5F + .5F * Mth.sin(age * .22F + cell.seed);
            float half = HALF * (.88F + .12F * pulse);
            int green = 45 + cell.seed % 60 + (int)(45*pulse);
            int red = 218 + cell.seed % 35;
            int color = 0xFF000000 | red<<16 | green<<8 | 12;
            cube(pose,solid,cell.x,cell.y,cell.z,half,color);
        }
        pose.popPose();
    }

    public static void renderGlow(PoseStack pose, VertexConsumer glow, float age) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(age * 3));
        pose.mulPose(Axis.XP.rotationDegrees(age * 1.7F));
        cube(pose,glow,0,0,0,.37F,0x65FF9B32);
        for (Ember cell : SHELL) {
            if (cell.seed % 3 != 0) continue;
            float pulse = .5F + .5F * Mth.sin(age * .22F + cell.seed);
            float half = HALF * (.88F + .12F * pulse);
            cube(pose,glow,cell.x,cell.y,cell.z,half,0x42FF751C);
        }
        pose.popPose();
    }

    private static void cube(PoseStack pose,VertexConsumer buffer,float x,float y,float z,float half,int color) {
        // CCW exterior winding: opaque cells retain normal back-face culling.
        var matrix=pose.last().pose();
        for(int[] face:FACES) for(int index:face) {
            int[] point=CORNERS[index];
            buffer.addVertex(matrix,x+point[0]*half,y+point[1]*half,z+point[2]*half).setColor(color);
        }
    }
}
