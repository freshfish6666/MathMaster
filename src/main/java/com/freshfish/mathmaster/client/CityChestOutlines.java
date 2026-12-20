package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.dimension.DigitalDimension;
import com.freshfish.mathmaster.item.BlackWraithShardItem;
import com.freshfish.mathmaster.network.CityChestScanPayload;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.List;
import java.util.OptionalDouble;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class CityChestOutlines {
    private static ClientLevel world;
    private static long endsAt;
    private static List<BlockPos> chests = List.of();

    private CityChestOutlines() {}

    public static void register() {
        CityChestScanPayload.setClientHandler(scan -> {
            var level = Minecraft.getInstance().level;
            if (level == null || !level.dimension().equals(DigitalDimension.LEVEL)) return;
            world = level;
            endsAt = level.getGameTime() + Math.min(scan.ticks(), BlackWraithShardItem.DURATION);
            chests = scan.chests();
        });
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (world != null && (mc.level != world || mc.player == null || !mc.player.isAlive()
                || mc.player.isSpectator() || world.getGameTime() >= endsAt)) {
            world = null;
            chests = List.of();
        }
    }

    @SubscribeEvent
    public static void draw(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || CityHuskCinematic.active()) return;
        var mc = Minecraft.getInstance();
        var gold = CityHuntClient.gold();
        if (mc.level == null || mc.player == null) return;
        float alpha = world == mc.level ? Math.min(1, (endsAt - world.getGameTime()) / 10F) : 0;
        if (gold.isEmpty() && (chests.isEmpty() || alpha <= 0)) return;
        var camera = event.getCamera().getPosition();
        var pose = new PoseStack();
        // AFTER_LEVEL runs after the world view matrix was popped, before rendering the player's hand.
        pose.mulPose(event.getModelViewMatrix());
        var buffers = mc.renderBuffers().bufferSource();
        for (var layer : Outline.LAYERS) {
            var lines = buffers.getBuffer(layer);
            boolean hidden = layer == Outline.HIDDEN;
            for (BlockPos pos : gold) {
                // Beyond view distance the confirmed site remains visible without requesting a chunk.
                if (mc.level.hasChunkAt(pos) && !mc.level.getBlockState(pos).is(Blocks.CHEST)) continue;
                double x = pos.getX() - camera.x, y = pos.getY() - camera.y, z = pos.getZ() - camera.z;
                // Project distant sites along the same sight line inside even the two-chunk far plane.
                double scale = Math.min(1, 96 / Math.sqrt(x * x + y * y + z * z + 1));
                LevelRenderer.renderLineBox(pose, lines, (x + .055) * scale, y * scale, (z + .055) * scale,
                        (x + .945) * scale, (y + .89) * scale, (z + .945) * scale,
                        1F, hidden ? .82F : .93F, hidden ? .42F : .64F, hidden ? .9F : 1F);
            }
            for (BlockPos pos : chests) {
                if (alpha <= 0 || gold.contains(pos)
                        || pos.distToCenterSqr(mc.player.position()) > BlackWraithShardItem.RADIUS * BlackWraithShardItem.RADIUS
                        || !world.getBlockState(pos).is(Blocks.CHEST)) continue;
                double x = pos.getX() - camera.x, y = pos.getY() - camera.y, z = pos.getZ() - camera.z;
                LevelRenderer.renderLineBox(pose, lines, x + .055, y, z + .055, x + .945, y + .89, z + .945,
                        hidden ? .75F : .44F, hidden ? .59F : .96F, 1F, alpha * (hidden ? .85F : 1F));
            }
            buffers.endBatch(layer);
        }
    }

    private static final class Outline extends RenderType {
        static final RenderType HIDDEN = layer("hidden", GREATER_DEPTH_TEST);
        static final List<RenderType> LAYERS = List.of(HIDDEN, layer("visible", LEQUAL_DEPTH_TEST));

        static RenderType layer(String name, DepthTestStateShard depth) {
            return create("mathmaster_chest_" + name, DefaultVertexFormat.POSITION_COLOR_NORMAL,
                    VertexFormat.Mode.LINES, 4096, false, false, CompositeState.builder()
                            .setShaderState(RENDERTYPE_LINES_SHADER)
                            .setLineState(new LineStateShard(OptionalDouble.empty()))
                            .setDepthTestState(depth).setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                            .setWriteMaskState(COLOR_WRITE).setCullState(NO_CULL).createCompositeState(false));
        }

        private Outline() {
            super("mathmaster_chest_lines", DefaultVertexFormat.POSITION_COLOR_NORMAL,
                    VertexFormat.Mode.LINES, 4096, false, false, () -> {}, () -> {});
        }
    }
}
