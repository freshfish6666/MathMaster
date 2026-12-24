package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.dimension.DigitalDimension;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/** Draw into the completed world before NeoForge clears its depth attachment for the hand. */
final class PackSky {
    private PackSky() {}

    static void render(RenderLevelStageEvent event, ClientLevel level) {
        if (level == null || !DigitalDimension.LEVEL.equals(level.dimension())) return;
        var mc = Minecraft.getInstance();
        var camera = event.getCamera();
        var pos = camera.getBlockPosition();
        if (camera.getFluidInCamera() != FogType.NONE
                || level.effects().isFoggyAt(pos.getX(), pos.getZ()) || mc.gui.getBossOverlay().shouldCreateWorldFog()) return;
        if (camera.getEntity() instanceof LivingEntity viewer
                && (viewer.hasEffect(MobEffects.BLINDNESS) || viewer.hasEffect(MobEffects.DARKNESS))) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float opacity = 1 - ZenithSky.cloudedRain(level, partial, level.getRainLevel(partial));
        if (opacity <= 0) return;

        if (!PostWorldPass.canDraw(event)) return;
        try (var pass = new PostWorldPass()) {
            ZenithSky.prepareMirror(level, partial);
            // Set clip z = w. Only untouched background pixels pass the depth test,
            // even for a mountain beyond the moon quad's 32-block plane.
            var sky = new Matrix4f(event.getProjectionMatrix());
            sky.m02(sky.m03()).m12(sky.m13()).m22(sky.m23()).m32(sky.m33());
            RenderSystem.setProjectionMatrix(sky, RenderSystem.getVertexSorting());
            RenderSystem.enableBlend();
            RenderSystem.disableCull();
            RenderSystem.setShaderColor(1, 1, 1, opacity);
            var view = event.getModelViewMatrix();
            ZenithSky.drawAfterComposite(view, partial, sun(view, level.getTimeOfDay(partial)));
        }
    }

    private static MeshData sun(Matrix4f view, float day) {
        // Use the same untilted orbit as SolarEvent and its authoritative strike vectors.
        Matrix4f pose = new Matrix4f(view).rotateY(-Mth.HALF_PI).rotateX(day * Mth.TWO_PI);
        float r = ZenithSky.width(30);
        var mesh = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        mesh.addVertex(pose, -r, 100, -r).setUv(0, 0);
        mesh.addVertex(pose,  r, 100, -r).setUv(1, 0);
        mesh.addVertex(pose,  r, 100,  r).setUv(1, 1);
        mesh.addVertex(pose, -r, 100,  r).setUv(0, 1);
        return mesh.buildOrThrow();
    }
}
