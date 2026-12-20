package com.freshfish.mathmaster.entity;

import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** The visible blade and the server hit samples use the same bounded spectrum. */
public final class HarmonicWaveShape {
    public static final float NORMAL_HALF_WIDTH = .86F;
    public static final float SPLIT_HALF_WIDTH = .42F;
    public static final float EMPOWERED_HALF_WIDTH = 1.62F;
    private HarmonicWaveShape() {}

    public static int pack(List<ResourceLocation> species) {
        int packed = 0;
        for (int i = 0; i < Math.min(4, species.size()); i++) {
            int code = 1 + Math.floorMod(species.get(i).toString().hashCode(), 255);
            packed |= code << (8 * i);
        }
        return packed;
    }

    public static Vec3 offset(Vec3 forward, Vec3 right, Vec3 up, int spectrum, boolean empowered, double width, double t) {
        double envelope = 1 - t * t;
        double height = .16 * Math.sin(Math.PI * (t + 1) * .5);
        for (int i = 0; i < 4; i++) {
            int code = spectrum >>> (8 * i) & 255;
            if (code == 0) continue;
            double phase = (code & 15) * (Math.PI / 8);
            double frequency = 1 + i + (code >>> 4) / 16.0;
            height += Math.sin(frequency * Math.PI * t + phase) * (0.10 / (1 + i * .42)) * envelope;
        }
        if (empowered) height *= 1.28;
        return right.scale(t * width).add(up.scale(height)).add(forward.scale(-t * t * width * .33));
    }
}
