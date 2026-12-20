package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.dimension.CourtShow;
import com.freshfish.mathmaster.dimension.MirrorClock;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import org.lwjgl.opengl.GL30;

/** Sample a half-size world snapshot before the first HUD layer, leaving the reticle clear. */
@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class MirrorBlur {
    private static ShaderInstance shader;
    private static TextureTarget copy;

    private MirrorBlur() {}

    @SubscribeEvent
    public static void register(RegisterShadersEvent event) {
        shader = null;
        try {
            var id = ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "mirror_edges");
            event.registerShader(new ShaderInstance(event.getResourceProvider(), id,
                    DefaultVertexFormat.POSITION_TEX), loaded -> shader = loaded);
        } catch (IOException ex) {
            LogUtils.getLogger().warn("Could not load the moon mirror edge blur", ex);
        }
    }

    static void release() {
        if (copy == null) return;
        copy.destroyBuffers();
        copy = null;
        Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void edges(RenderGuiEvent.Pre event) {
        var mc = Minecraft.getInstance();
        if (shader == null || mc.screen != null || mc.getOverlay() != null) return;
        double age = ZenithSky.mirrorAge(event.getPartialTick().getGameTimeDeltaPartialTick(false));
        if (age < 0) return;
        float amount = (float)(CourtShow.ease(.12, .99, MirrorClock.strain(age)) * mc.options.screenEffectScale().get());
        if (amount < .01F) return;

        var main = mc.getMainRenderTarget();
        int w = Math.max(1, main.viewWidth / 2), h = Math.max(1, main.viewHeight / 2);
        var gui = event.getGuiGraphics();
        gui.flush();
        try {
            if (copy == null) copy = new TextureTarget(w, h, false, Minecraft.ON_OSX);
            else if (copy.width != w || copy.height != h) copy.resize(w, h, Minecraft.ON_OSX);
            if (copy.filterMode != GL30.GL_LINEAR) copy.setFilterMode(GL30.GL_LINEAR);
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.frameBufferId);
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, copy.frameBufferId);
            GlStateManager._glBlitFrameBuffer(0, 0, main.viewWidth, main.viewHeight,
                    0, 0, w, h, GL30.GL_COLOR_BUFFER_BIT, GL30.GL_LINEAR);
        } catch (RuntimeException ex) {
            LogUtils.getLogger().warn("Could not capture the world for moon mirror blur", ex);
            shader = null;
            release();
            return;
        } finally {
            main.bindWrite(true);
        }

        var previous = RenderSystem.getShader();
        int texture = RenderSystem.getShaderTexture(0);
        try {
            RenderSystem.disableDepthTest();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShader(() -> shader);
            RenderSystem.setShaderTexture(0, copy.getColorTextureId());
            shader.safeGetUniform("Blur").set(1F / w, 1F / h, amount);
            var mesh = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            mesh.addVertex(0, gui.guiHeight(), 0).setUv(0, 0);
            mesh.addVertex(gui.guiWidth(), gui.guiHeight(), 0).setUv(1, 0);
            mesh.addVertex(gui.guiWidth(), 0, 0).setUv(1, 1);
            mesh.addVertex(0, 0, 0).setUv(0, 1);
            BufferUploader.drawWithShader(mesh.buildOrThrow());
        } finally {
            RenderSystem.setShader(() -> previous);
            RenderSystem.setShaderTexture(0, texture);
            RenderSystem.disableBlend();
            RenderSystem.enableDepthTest();
        }
    }
}
