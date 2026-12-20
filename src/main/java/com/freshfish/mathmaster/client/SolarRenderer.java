package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.client.CourtMotion.Pass;
import com.freshfish.mathmaster.client.CourtMotion.V;
import com.freshfish.mathmaster.dimension.SolarPattern;
import com.freshfish.mathmaster.network.SolarPayload;
import com.mojang.math.Axis;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/** Marks use the server's clock, including the last stationary warning before a strike. */
final class SolarRenderer implements CourtMotion.Sink {
    private final MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
    private final Matrix4f pose;
    private final V eye;
    private VertexConsumer vertices;
    private RenderType current;

    private SolarRenderer(RenderLevelStageEvent event) {
        pose = event.getPoseStack().last().pose();
        eye = vector(event.getCamera().getPosition());
    }

    static void draw(RenderLevelStageEvent event, ClientLevel level, SolarPayload state,
                     SolarPayload previous, long updated) {
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double age = level.getGameTime() - state.startTick() + (double)partial;
        boolean outdoors = (state.pattern().waves() > 0 || state.pattern() == SolarPattern.BLESSING)
                && level.canSeeSky(event.getCamera().getBlockPosition());
        if (age < 0 || age >= state.pattern().duration() || !outdoors && state.marks().isEmpty() && state.lofts().isEmpty()) return;
        var frame = new SolarRenderer(event);
        int falling = 0;
        for (var mark : state.marks()) if (mark.meteor() && mark.tick() > age) falling++;
        var effects = new SolarEffects(frame, age, frame.eye, state.pattern(), falling);
        if (outdoors) {
            double angle = level.getTimeOfDay(partial)*Math.TAU;
            effects.sky(new V(-Math.sin(angle),Math.cos(angle),0));
        }
        double lerp = Math.clamp((level.getGameTime() - updated + (double)partial)/4, 0, 1);
        for (var mark : state.marks()) {
            V point = vector(mark.point());
            if (!mark.meteor() && age < mark.tick() - state.pattern().lock() && previous != null && lerp < 1) {
                for (var old : previous.marks()) {
                    if (!old.meteor() && old.tick() == mark.tick() && old.point().distanceToSqr(mark.point()) < 64) {
                        point = vector(old.point()).mix(point, lerp);
                    }
                }
            }
            effects.impact(mark.meteor(),mark.tick(),mark.index(),point,vector(mark.direction()),mark.radius());
        }
        for (var block : state.lofts()) {
            var flight = effects.loft(block.tick(), block.index(), vector(block.origin()), vector(block.direction()));
            if (flight == null) continue;
            // End the glow run before the block renderer takes ownership of the shared buffer.
            if (frame.current != null) frame.buffers.endBatch(frame.current);
            frame.current = null;
            var pose = event.getPoseStack();
            pose.pushPose();
            try {
                V relative = flight.center().minus(frame.eye);
                pose.translate(relative.x(), relative.y(), relative.z());
                pose.mulPose(Axis.YP.rotation((float)flight.yaw()));
                pose.mulPose(Axis.ZP.rotation((float)flight.roll()));
                float scale = (float)flight.scale();
                pose.scale(scale, scale, scale);
                pose.translate(-.5, -.5, -.5);
                Minecraft.getInstance().getBlockRenderer().renderSingleBlock(Blocks.GRASS_BLOCK.defaultBlockState(),
                        pose, frame.buffers, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            } finally {
                pose.popPose();
            }
        }
        if (frame.current != null) frame.buffers.endBatch(frame.current);
    }

    private static V vector(Vec3 v) { return new V(v.x,v.y,v.z); }

    @Override public void quad(Pass pass, int color, V a, V b, V c, V d) {
        RenderType type = pass == Pass.INK ? PrismBeamRenderType.METEOR : PrismBeamRenderType.SUNLIGHT;
        if (type != current) {
            if (current != null) buffers.endBatch(current);
            current = type;
            vertices = buffers.getBuffer(type);
        }
        vertex(a,color);
        vertex(b,color);
        vertex(c,color);
        vertex(d,color);
    }

    private void vertex(V p, int color) {
        vertices.addVertex(pose, (float)(p.x()-eye.x()), (float)(p.y()-eye.y()), (float)(p.z()-eye.z())).setColor(color);
    }
}
