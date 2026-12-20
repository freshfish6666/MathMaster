package com.freshfish.mathmaster.client.entity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;

/** All positions are camera relative. Only the digits face the camera, never the path itself. */
final class MusicSequences {
    private static final FormattedCharSequence[][] NOTES = {
            notes(2, 4, 6, 8, 10, 12, 14, 16, 18, 20, 22, 24, 26, 28, 30),
            notes(1, 3, 6, 10, 15, 21, 28, 36, 45, 55, 66, 78, 91),
            notes(1, 1, 2, 3, 5, 8, 13, 21, 34, 55, 89, 144, 233, 377, 610, 987)
    };

    private MusicSequences() {}

    private static FormattedCharSequence[] notes(int... numbers) {
        var out = new FormattedCharSequence[numbers.length];
        for (int i = 0; i < numbers.length; ++i) {
            out[i] = FormattedCharSequence.forward(Integer.toString(numbers[i]), Style.EMPTY);
        }
        return out;
    }

    static void link(MultiBufferSource buffers, Vec3 start, Vec3 end, int voice, int color,
                     double ticks, double beatAge) {
        double length = start.distanceTo(end);
        if (length < .25 || length > 24 || Math.min(start.lengthSqr(), end.lengthSqr()) > 40 * 40) return;
        double step = Math.min(.78, length);
        double elapsed = ticks / 20.0;
        long head = Mth.lfloor(elapsed);
        // One immutable note leaves the box each second. A moving target only changes the end of the stream.
        for (int i = 0; ; ++i) {
            double t = (i + (elapsed - head)) * step / length;
            if (t >= 1) break;
            long index = head - i;
            double arc = Math.sin(Math.PI * t) * (Math.min(.52, .065 * length) + .075 * Math.sin(9 * t - ticks * .085));
            Vec3 p = start.lerp(end, t).add(0, arc, 0);
            if (p.lengthSqr() > 26 * 26 && (index & 1) != 0) continue;
            glyph(buffers, p, voice, index, color, .042F, pulse(beatAge, t));
        }
    }

    static void triangle(MultiBufferSource buffers, Matrix4fc body, Vec3 start, double age, double beatAge) {
        Vec3 top = joint(body, 0, -.07F, .28F);
        Vec3 left = joint(body, -.39F, .66F, .28F);
        double time = age / 20;
        long head = Mth.lfloor(time);
        for (int i = 0; i < 9; ++i) {
            double t = (i + (time - head)) / 3;
            Vec3 p = t < 1 ? start.lerp(top, t) : t < 2 ? top.lerp(left, t - 1) : left.lerp(start, t - 2);
            glyph(buffers, p, 1, head - i, 0xFFCB5F, .015F, pulse(beatAge, t / 3));
        }
    }

    static void spiral(MultiBufferSource buffers, Matrix4fc body, double age, double beatAge) {
        double time = age / 20;
        long head = Mth.lfloor(time);
        for (int i = 0; i < 9; ++i) {
            double t = (i + (time - head)) / 9;
            double turn = .78 + t * Math.TAU * 1.45;
            double r = .33 + Math.sin(t * Math.PI) * .20;
            var p = joint(body, (float) (Math.sin(turn) * r), (float) (.67 - t * 1.3), (float) (Math.cos(turn) * r));
            glyph(buffers, p, 2, head - i, 0xD49BFF, .019F, pulse(beatAge, t));
        }
    }

    static Vec3 joint(Matrix4fc pose, float x, float y, float z) {
        return new Vec3(pose.transformPosition(x, y, z, new Vector3f()));
    }

    private static float pulse(double beatAge, double fraction) {
        return (float) Math.max(0, 1 - Math.abs(beatAge - fraction * 8) / 2.5);
    }

    private static void glyph(MultiBufferSource buffers, Vec3 point, int voice, long index, int color,
                              float scale, float pulse) {
        double distance = point.length();
        if (distance < .65 || distance > 40) return;
        var mc = Minecraft.getInstance();
        var text = NOTES[voice][Math.floorMod(index, NOTES[voice].length)];
        float size = Math.min(scale * (1 + pulse * .19F), (float) distance * .011F);
        // Match 1.21.1 name tags. Flipping only Y keeps glyphs front-facing after camera rotation.
        var pose = new Matrix4f().translation((float) point.x, (float) point.y, (float) point.z)
                .rotate(mc.getEntityRenderDispatcher().cameraOrientation()).scale(size, -size, size);
        float x = -mc.font.width(text) / 2F;
        // Depth-tested text. Reserve the heavier outline for the bright travelling accent.
        if (pulse > .4F && distance < 20) {
            mc.font.drawInBatch8xOutline(text, x, -4, 0xFFFFFFFF, 0xFF000000 | (color & 0xFCFCFC) >> 2,
                    pose, buffers, LightTexture.FULL_BRIGHT);
        } else {
            mc.font.drawInBatch(text, x, -4, 0xFF000000 | color, true, pose, buffers,
                    Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        }
    }
}
