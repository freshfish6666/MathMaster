package com.freshfish.mathmaster.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderType;

/** Two-sided, additive, depth-tested glow; looking along the beam must not cull its inner faces. */
public final class PrismBeamRenderType extends RenderType {
    public static final RenderType BEAM = create("mathmaster_prism_beam", DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS, 1536, false, false, CompositeState.builder()
                    .setShaderState(RENDERTYPE_LIGHTNING_SHADER)
                    .setTransparencyState(LIGHTNING_TRANSPARENCY)
                    .setCullState(NO_CULL)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false));

    // The terrain fog used by the lightning shader would cut celestial trails off below the sky.
    // Keep depth testing so the world still occludes them.
    static final RenderType SUNLIGHT = solar("mathmaster_sunlight", LIGHTNING_TRANSPARENCY);
    static final RenderType METEOR = solar("mathmaster_meteor", TRANSLUCENT_TRANSPARENCY);

    private static RenderType solar(String name, TransparencyStateShard blend) {
        return create(name, DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 16384, false, false,
                CompositeState.builder().setShaderState(POSITION_COLOR_SHADER).setTransparencyState(blend)
                        .setCullState(NO_CULL).setWriteMaskState(COLOR_WRITE).createCompositeState(false));
    }

    private PrismBeamRenderType() {
        super("mathmaster_prism_beam", DefaultVertexFormat.POSITION_COLOR,
                VertexFormat.Mode.QUADS, 1536, false, false, () -> {}, () -> {});
    }
}
