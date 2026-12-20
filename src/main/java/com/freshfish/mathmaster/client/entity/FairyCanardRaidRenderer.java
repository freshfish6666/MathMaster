package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.FairyCanardRaid;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import java.util.WeakHashMap;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

public final class FairyCanardRaidRenderer extends EntityRenderer<FairyCanardRaid> {
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    private static final ResourceLocation PLUME = ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "textures/particle/canard_plume.png");
    private static final RenderType SOLID_COLOR = RenderType.entityTranslucentEmissive(WHITE, false);
    private static final RenderType CLOUD = RenderType.entityTranslucentEmissive(PLUME, false);
    private final WeakHashMap<FairyCanardRaid, Terrain> terrain = new WeakHashMap<>();

    public FairyCanardRaidRenderer(EntityRendererProvider.Context context) { super(context); }
    @Override public ResourceLocation getTextureLocation(FairyCanardRaid raid) { return WHITE; }

    @Override public void render(FairyCanardRaid raid, float yaw, float partial, PoseStack poses, MultiBufferSource buffers, int light) {
        var level = (ClientLevel) raid.level();
        var ground = terrain.get(raid);
        if (ground == null || raid.tickCount - ground.sampleTick >= 12) {
            ground = sample(level, raid);
            terrain.put(raid, ground);
        }
        float time = raid.raidAge() - FairyCanardRaid.WARNING_TICKS + partial;
        var solid = buffers.getBuffer(SOLID_COLOR);
        int shade = time >= 0 ? 0xA9EB142A : 0x9DDA1425;
        int edge = time >= 0 ? 0xEAFE6144 : 0xE9FF473E;
        if (time < FairyCanardRaid.BOMBARDMENT_TICKS) {
            for (var patch : ground.patches) {
                horizontal(solid, poses.last(), patch.x, patch.y, patch.z, patch.x + 1, patch.z + 1, patch.edge ? edge : shade);
            }
        }
        for (int index = 0; index < ground.strikes.length; index++) {
            var point = ground.strikes[index];
            float age = time - index * 3;
            if (point == null || age < -13 || age > 17) continue;
            if (age < 0) {
                float height = -age / 13F;
                float y = (float) point.y + 23 * height * (1.6F - .6F * height);
                billboard(solid, poses, point.x, y + .92, point.z, .13F, 1.46F, 0xAFFF552B);
                billboard(solid, poses, point.x, y, point.z, .26F, .41F, 0xFBEFBB84);
            } else {
                ring(solid, poses.last(), point, age);
                for (int spark = 0; spark < 8; spark++) {
                    double theta = spark * Math.TAU / 8 + index * .71;
                    double radius = age * (.13 + spark * .012);
                    double y = point.y + .55 + age * (.25 + (spark % 3) * .042) - age * age * .014;
                    int alpha = Mth.clamp((int) (240 - age * 13), 0, 255);
                    billboard(solid, poses, point.x + Math.cos(theta) * radius, Math.max(point.y, y),
                            point.z + Math.sin(theta) * radius, .07F, .18F, alpha << 24 | 0xFFB756);
                }
            }
        }
        var cloud = buffers.getBuffer(CLOUD);
        for (int index = 0; index < ground.strikes.length; index++) {
            var point = ground.strikes[index];
            float age = time - index * 3;
            if (point == null || age < 0 || age >= 29) continue;
            int smoke = (int) (170 * (1 - age / 29)) << 24 | 0x443132;
            for (int layer = 0; layer < 3; layer++) {
                double angle = index * .97 + layer * 2.2;
                float spread = .38F + age * (.09F + layer * .015F);
                float y = (float) point.y + .58F + layer * .38F + age * (.07F + layer * .055F);
                billboard(cloud, poses, point.x + Math.cos(angle) * spread * .63, y,
                        point.z + Math.sin(angle) * spread * .63, spread, spread * 1.08F, smoke);
            }
            if (age < 9) {
                int heat = (int) (240 * (1 - age / 9)) << 24 | (age < 2 ? 0xFFF0BD : 0xFF782D);
                billboard(cloud, poses, point.x, point.y + .55 + age * .11, point.z,
                        .55F + age * .16F, .55F + age * .20F, heat);
            }
        }
    }

    private static Terrain sample(ClientLevel level, FairyCanardRaid raid) {
        var patches = new ArrayList<Patch>();
        int radius = FairyCanardRaid.RADIUS;
        for (int x = raid.getBlockX() - radius; x <= raid.getBlockX() + radius; x++) {
            for (int z = raid.getBlockZ() - radius; z <= raid.getBlockZ() + radius; z++) {
                double dx = x + .5 - raid.getX(), dz = z + .5 - raid.getZ();
                double distance = dx * dx + dz * dz;
                if (distance > radius * radius) continue;
                double y = surface(level, x, z, raid.getBlockY());
                if (Double.isFinite(y)) patches.add(new Patch((float) (x - raid.getX()), (float) (y - raid.getY()),
                        (float) (z - raid.getZ()), distance > (radius - 1.05) * (radius - 1.05)));
            }
        }
        var strikes = new Vec3[FairyCanardRaid.STRIKES];
        for (int i = 0; i < strikes.length; i++) {
            var point = raid.strike(i);
            double y = surface(level, Mth.floor(point.x), Mth.floor(point.z), raid.getBlockY());
            if (Double.isFinite(y)) strikes[i] = new Vec3(point.x, y, point.z).subtract(raid.position());
        }
        return new Terrain(raid.tickCount, patches, strikes);
    }

    private static double surface(ClientLevel level, int x, int z, int anchorY) {
        var chunk = level.getChunkSource().getChunk(x >> 4, z >> 4, ChunkStatus.FULL, false);
        if (chunk == null) return Double.NaN;
        int top = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15);
        var pos = new BlockPos.MutableBlockPos();
        for (int y = top; y >= Math.max(top - 14, anchorY - 35); y--) {
            pos.set(x, y, z);
            var state = chunk.getBlockState(pos);
            if (state.is(BlockTags.LEAVES)) continue;
            if (!state.getFluidState().isEmpty() && state.getCollisionShape(level, pos).isEmpty()) {
                return y + state.getFluidState().getHeight(level, pos) + .025;
            }
            var shape = state.getCollisionShape(level, pos);
            if (!shape.isEmpty()) return y + shape.max(Direction.Axis.Y) + .025;
        }
        return Double.NaN;
    }

    private static void ring(VertexConsumer out, PoseStack.Pose pose, Vec3 point, float age) {
        float radius = .45F + age * .22F;
        int color = Mth.clamp((int) (230 - 13 * age), 0, 255) << 24 | 0xFF7134;
        float y = (float) point.y + .09F + age * .028F;
        for (int i = 0; i < 24; i++) {
            double a = i * Math.TAU / 24, b = (i + 1) * Math.TAU / 24;
            ringPoint(out, pose, point, a, radius, y, color);
            ringPoint(out, pose, point, a, radius + .13F, y, color);
            ringPoint(out, pose, point, b, radius + .13F, y, color);
            ringPoint(out, pose, point, b, radius, y, color);
        }
    }

    private static void ringPoint(VertexConsumer out, PoseStack.Pose pose, Vec3 point, double angle, float radius, float y, int color) {
        vertex(out, pose, (float) (point.x + Math.cos(angle) * radius), y,
                (float) (point.z + Math.sin(angle) * radius), .5F, .5F, color);
    }

    private static void horizontal(VertexConsumer out, PoseStack.Pose pose, float x1, float y, float z1, float x2, float z2, int color) {
        vertex(out, pose, x1, y, z1, 0, 0, color);
        vertex(out, pose, x1, y, z2, 0, 1, color);
        vertex(out, pose, x2, y, z2, 1, 1, color);
        vertex(out, pose, x2, y, z1, 1, 0, color);
    }

    private void billboard(VertexConsumer out, PoseStack poses, double x, double y, double z, float half, float height, int color) {
        poses.pushPose();
        poses.translate(x, y, z);
        poses.mulPose(entityRenderDispatcher.cameraOrientation());
        var pose = poses.last();
        vertex(out, pose, -half, -height, 0, 0, 1, color);
        vertex(out, pose, half, -height, 0, 1, 1, color);
        vertex(out, pose, half, height, 0, 1, 0, color);
        vertex(out, pose, -half, height, 0, 0, 0, color);
        poses.popPose();
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose, float x, float y, float z, float u, float v, int color) {
        out.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }

    private record Patch(float x, float y, float z, boolean edge) {}
    private record Terrain(int sampleTick, List<Patch> patches, Vec3[] strikes) {}
}
