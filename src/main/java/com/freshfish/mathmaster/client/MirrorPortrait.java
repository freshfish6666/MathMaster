package com.freshfish.mathmaster.client;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.logging.LogUtils;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/** A single local player pass with its own depth buffer. Never clone or temporarily edit the player. */
final class MirrorPortrait implements MultiBufferSource, AutoCloseable {
    private static final int SIZE = 384;
    private final List<ByteBufferBuilder> storage = new ArrayList<>();
    private final Map<RenderType, BufferBuilder> layers = new LinkedHashMap<>();
    private TextureTarget target;
    private boolean failed;

    int texture() { return failed || target == null ? -1 : target.getColorTextureId(); }

    @Override public VertexConsumer getBuffer(RenderType type) {
        return layers.computeIfAbsent(type, key -> {
            int i = layers.size();
            if (i == storage.size()) storage.add(new ByteBufferBuilder(16384));
            return new BufferBuilder(storage.get(i), key.mode(), key.format());
        });
    }

    private static boolean sheen(RenderType type) {
        return type == RenderType.armorEntityGlint() || type == RenderType.glint()
                || type == RenderType.glintTranslucent() || type == RenderType.entityGlint()
                || type == RenderType.entityGlintDirect();
    }

    private void flush(boolean glint) {
        int index = 0;
        for (var layer : layers.entrySet()) {
            var memory = storage.get(index++);
            var type = layer.getKey();
            if (sheen(type) != glint) continue;
            var mesh = layer.getValue().build();
            if (mesh == null) continue;
            if (type.sortOnUpload()) mesh.sortQuads(memory, VertexSorting.ORTHOGRAPHIC_Z);
            type.setupRenderState();
            try {
                // Fabulous can bind its world item target during setup. Keep even translucent
                // held items confined to this portrait without changing the graphics option.
                target.bindWrite(false);
                BufferUploader.drawWithShader(mesh);
            } finally {
                type.clearRenderState();
            }
        }
    }

    void capture(LocalPlayer player, float partial) {
        if (failed) return;
        var mc = Minecraft.getInstance();
        var shader = RenderSystem.getShader();
        var projection = new Matrix4f(RenderSystem.getProjectionMatrix());
        var sorting = RenderSystem.getVertexSorting();
        var stack = RenderSystem.getModelViewStack();
        var color = RenderSystem.getShaderColor().clone();
        int base = RenderSystem.getShaderTexture(0), overlay = RenderSystem.getShaderTexture(1);
        int light = RenderSystem.getShaderTexture(2);
        stack.pushMatrix();
        try {
            if (target == null) {
                target = new TextureTarget(SIZE, SIZE, true, Minecraft.ON_OSX);
                target.setClearColor(0,0,0,0);
            }
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            target.clear(Minecraft.ON_OSX);
            target.bindWrite(true);
            stack.identity();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(-1.4F,1.4F,-.44F,2.36F,-8,8),
                    VertexSorting.ORTHOGRAPHIC_Z);
            RenderSystem.setShaderColor(1,1,1,1);
            // World lighting is normally initialized only after LevelRenderer.renderSky.
            Lighting.setupLevel();
            var pose = new PoseStack();
            float body = Mth.rotLerp(partial,player.yBodyRotO,player.yBodyRot);
            float scale = 1 / Math.max(.01F,player.getScale());
            // Look into the mirror head-on. Preserve head/body differences and all vanilla layer poses.
            pose.translate(0,.96,0);
            pose.mulPose(Axis.XP.rotationDegrees(12));
            pose.translate(0,-.96,0);
            pose.mulPose(Axis.YP.rotationDegrees(body));
            pose.scale(scale,scale,scale);
            var renderer = mc.getEntityRenderDispatcher().getRenderer(player);
            var offset = renderer.getRenderOffset(player,partial);
            pose.translate(offset.x,offset.y,offset.z);
            renderer.render(player,body,partial,pose,this,LightTexture.FULL_BRIGHT);
            flush(false);
            flush(true);
        } catch (RuntimeException failure) {
            failed = true;
            LogUtils.getLogger().warn("Could not draw the local reflection, retaining the empty moon mirror", failure);
        } finally {
            layers.clear();
            mc.getMainRenderTarget().bindWrite(true);
            stack.popMatrix();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(projection,sorting);
            RenderSystem.setShader(() -> shader);
            RenderSystem.setShaderTexture(0,base);
            RenderSystem.setShaderTexture(1,overlay);
            RenderSystem.setShaderTexture(2,light);
            RenderSystem.setShaderColor(color[0],color[1],color[2],color[3]);
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(true);
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
        }
    }

    @Override public void close() {
        storage.forEach(ByteBufferBuilder::close);
        storage.clear();
        if (target != null) {
            target.destroyBuffers();
            target = null;
            Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
        }
    }
}
