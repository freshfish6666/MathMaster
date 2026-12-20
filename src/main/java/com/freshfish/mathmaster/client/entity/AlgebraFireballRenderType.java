package com.freshfish.mathmaster.client.entity;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderType;

/** Untextured, full-bright opaque geometry; the shared beam type supplies depth-tested glow. */
final class AlgebraFireballRenderType extends RenderType {
    static final RenderType SOLID = create("mathmaster_algebra_ember", DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS, 8192, false, false, CompositeState.builder()
                    .setShaderState(RENDERTYPE_LIGHTNING_SHADER)
                    .setTransparencyState(NO_TRANSPARENCY)
                    .setCullState(CULL)
                    .setWriteMaskState(COLOR_DEPTH_WRITE)
                    .createCompositeState(false));

    private AlgebraFireballRenderType() {
        super("mathmaster_algebra_ember", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS,
                8192, false, false, () -> {}, () -> {});
    }
}
