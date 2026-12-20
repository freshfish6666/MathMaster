package com.freshfish.mathmaster.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.serialization.MapCodec;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.SpriteSourceType;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.metadata.MetadataSectionSerializer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceMetadata;

/** Reuses the resource pack's end-stone pixels; vanilla's interpolated atlas ticker does the animation. */
public final class PollutedEndStoneSpriteSource implements SpriteSource {
    public static final ResourceLocation TYPE_ID = ResourceLocation.fromNamespaceAndPath("mathmaster", "polluted_end_stone");
    public static final ResourceLocation SPRITE = ResourceLocation.fromNamespaceAndPath("mathmaster", "block/digitally_polluted_end_stone");
    private static final ResourceLocation BASE = ResourceLocation.withDefaultNamespace("block/end_stone");
    public static final MapCodec<PollutedEndStoneSpriteSource> CODEC = MapCodec.unit(PollutedEndStoneSpriteSource::new);
    public static final SpriteSourceType TYPE = new SpriteSourceType(CODEC);
    static final int FRAME_TICKS = 160, FRAME_COUNT = 4;
    private static final int[][] OFFSETS = {{3, 2, 0}, {0, 4, 9}, {4, 0, 16}, {6, 3, 4}};

    @Override public SpriteSourceType type() { return TYPE; }

    @Override public void run(ResourceManager resources, Output output) {
        // A pack may explicitly replace our sprite (including its own animation), as with a normal block texture.
        var override = resources.getResource(TEXTURE_ID_CONVERTER.idToFile(SPRITE));
        if (override.isPresent()) {
            output.add(SPRITE, override.get());
            return;
        }
        resources.getResource(TEXTURE_ID_CONVERTER.idToFile(BASE)).ifPresent(resource ->
                output.add(SPRITE, loader -> loader.loadSprite(SPRITE, resource, PollutedEndStoneSpriteSource::animate)));
    }

    static SpriteContents animate(ResourceLocation id, FrameSize size, NativeImage original, ResourceMetadata metadata) {
        try (original) {
            int width = size.width(), height = size.height();
            NativeImage frames = new NativeImage(width, Math.multiplyExact(height, FRAME_COUNT), false);
            try {
                int columns = original.getWidth() / width;
                int[] first = {-1};
                metadata.getSection(AnimationMetadataSection.SERIALIZER).ifPresent(animation -> animation.forEachFrame((index, ticks) -> {
                    if (first[0] < 0) first[0] = index;
                }));
                int index = Math.max(0, first[0]);
                if (index >= columns * (original.getHeight() / height)) index = 0;
                int ox = index % columns * width, oy = index / columns * height;
                for (int frame = 0; frame < FRAME_COUNT; frame++)
                    for (int y = 0; y < height; y++) for (int x = 0; x < width; x++)
                        frames.setPixelRGBA(x, frame * height + y, color(original.getPixelRGBA(ox + x, oy + y), frame));
                var animation = new AnimationMetadataSection(List.of(), width, height, FRAME_TICKS, true);
                ResourceMetadata animatedMetadata = new ResourceMetadata() {
                    @SuppressWarnings("unchecked")
                    @Override public <T> Optional<T> getSection(MetadataSectionSerializer<T> serializer) {
                        return serializer == AnimationMetadataSection.SERIALIZER
                                ? Optional.of((T) animation) : metadata.getSection(serializer);
                    }
                };
                return new SpriteContents(id, size, frames, animatedMetadata);
            } catch (RuntimeException | Error failure) {
                frames.close();
                throw failure;
            }
        }
    }

    private static int color(int abgr, int frame) {
        // NativeImage uses ABGR here. Keep every pixel/alpha/UV; apply the same mild transform to the entire face.
        int r = abgr & 255, g = abgr >>> 8 & 255, b = abgr >>> 16 & 255;
        double luma = (54 * r + 183 * g + 19 * b) / 256.0;
        return abgr & 0xff000000
                | channel(r, luma, OFFSETS[frame][0])
                | channel(g, luma, OFFSETS[frame][1]) << 8
                | channel(b, luma, OFFSETS[frame][2]) << 16;
    }
    private static int channel(int value, double luma, int offset) {
        return Math.clamp((int) Math.round((luma + (value - luma) * 1.06) * 1.025 + offset), 0, 255);
    }
}
