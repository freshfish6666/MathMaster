package com.freshfish.mathmaster.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

/** Depth-tested weather geometry; the normal blue distance fog must not recolor the black wall. */
public final class ZenosDreamBlackFogRenderType extends RenderType {
    public static final RenderType CORE = create("mathmaster_dream_fog_core", DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS, 256, false, false, CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER).setCullState(NO_CULL)
                    .setWriteMaskState(COLOR_DEPTH_WRITE).createCompositeState(false));
    public static final RenderType CLOUDS = create("mathmaster_dream_fog_clouds", DefaultVertexFormat.POSITION_TEX_COLOR,
            VertexFormat.Mode.QUADS, 65536, false, false, CompositeState.builder()
                    .setShaderState(new ShaderStateShard(GameRenderer::getPositionTexColorShader))
                    .setTextureState(new TextureStateShard(ResourceLocation.withDefaultNamespace("textures/environment/clouds.png"), true, false))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY).setCullState(NO_CULL)
                    .setWriteMaskState(COLOR_WRITE).createCompositeState(false));
    private ZenosDreamBlackFogRenderType() {
        super("mathmaster_dream_fog", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 256, false, false, () -> {}, () -> {});
    }
}
