package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.entity.AlgebraCondemnedEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Depth-tested red trajectory/arrowheads, drawn only from the server's locked path. */
@EventBusSubscriber(modid = "mathmaster", value = Dist.CLIENT)
public final class AlgebraCondemnedChargeWarning {
    private AlgebraCondemnedChargeWarning() {}
    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var mc = Minecraft.getInstance(); if (mc.level == null) return;
        PoseStack pose = event.getPoseStack(); pose.pushPose();
        Vec3 camera = event.getCamera().getPosition(); pose.translate(-camera.x, -camera.y, -camera.z);
        var buffers = mc.renderBuffers().bufferSource(); boolean drawn = false;
        for (var entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof AlgebraCondemnedEntity boss) || !boss.isAlive() || boss.chargePhase() != 1) continue;
            var path = boss.chargePath(); drawn = true;
            Vec3 side = new Vec3(-path.direction().z, 0, path.direction().x);
            for (int i = 0; i < 32; i++) {
                Vec3 a = path.point(i / 32.0).add(0, .15, 0), b = path.point((i + 1) / 32.0).add(0, .15, 0);
                PrismBeamRenderer.ray(pose, buffers, a, b, .15, 0x38FF1717);
                PrismBeamRenderer.ray(pose, buffers, a, b, .035, 0xD0FF3838);
            }
            for (double t : new double[]{.2, .4, .6, .8}) {
                Vec3 tip = path.point(t).add(0, .18, 0);
                Vec3 back = tip.subtract(path.direction().scale(.8));
                PrismBeamRenderer.ray(pose, buffers, back.add(side.scale(.55)), tip, .055, 0xD0FF3838);
                PrismBeamRenderer.ray(pose, buffers, back.subtract(side.scale(.55)), tip, .055, 0xD0FF3838);
            }
        }
        if (drawn) buffers.endBatch(PrismBeamRenderType.BEAM);
        pose.popPose();
    }
}
