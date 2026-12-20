package com.freshfish.mathmaster.client;

import static com.freshfish.mathmaster.dimension.LunarFall.GIFT;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** One observer's patch of moonlight. All motion is sampled from the server timeline. */
final class LunarTide {
    private final BlockPos.MutableBlockPos surface = new BlockPos.MutableBlockPos();
    private int latest = -1;
    private double origin = Double.NaN;

    void tick(ClientLevel level, int age) {
        if (age <= latest) return;
        // Allow a small clock correction, but never catch up a missed cue on a late join.
        cue(level, age, GIFT - 58, SoundEvents.BEACON_ACTIVATE, .43F, .55F);
        cue(level, age, GIFT, SoundEvents.END_PORTAL_SPAWN, .29F, .64F);
        latest = age;
    }

    private void cue(ClientLevel level, int age, int at, SoundEvent sound, float gain, float pitch) {
        if (latest < at && age >= at && (age == at || latest >= at - 3 && age <= at + 2)) {
            Minecraft.getInstance().getSoundManager().play(new Rumble(level, sound, gain, pitch));
        }
    }

    private static final class Rumble extends AbstractTickableSoundInstance {
        private final ClientLevel level;

        Rumble(ClientLevel level, SoundEvent sound, float gain, float tone) {
            super(sound, SoundSource.WEATHER, SoundInstance.createUnseededRandom());
            this.level = level;
            relative = true;
            attenuation = SoundInstance.Attenuation.NONE;
            volume = gain;
            pitch = tone;
        }

        @Override public void tick() {
            if (level != Minecraft.getInstance().level || ZenithSky.moonlight(level, 0) <= 0) stop();
        }
    }

    void draw(RenderLevelStageEvent event, ClientLevel level, float age) {
        float t = age - GIFT;
        if (t < -48 || t >= 190) return;
        var camera = event.getCamera();
        Vec3 eye = camera.getPosition();
        if (eye.y < 76 && !level.canSeeSky(camera.getBlockPosition())) return;
        // Fix the west-to-east sweep to the ground, not the moving view. Reanchor on teleport.
        if (Double.isNaN(origin) || Math.abs(origin - eye.x) > 64) origin = eye.x;
        var mc = Minecraft.getInstance();
        var density = mc.options.particles().get();
        if (t >= 48 && density == ParticleStatus.MINIMAL) return;
        var buffers = mc.renderBuffers().bufferSource();
        var out = buffers.getBuffer(PrismBeamRenderType.SUNLIGHT);
        Matrix4f pose = event.getPoseStack().last().pose();
        if (t < 48) crest(level, out, pose, eye, t);
        if (density != ParticleStatus.MINIMAL) dust(level, out, pose, camera, t, density);
        buffers.endBatch(PrismBeamRenderType.SUNLIGHT);
    }

    private void crest(ClientLevel level, VertexConsumer out, Matrix4f pose, Vec3 eye, float t) {
        double front = origin + .85 * t;
        float fade = Mth.clamp((48 - Math.abs(t)) / 12, 0, 1);
        int first = Mth.floor(eye.z) - 30;
        double row = edge(front, first, t);
        for (int z = first; z <= first + 60; z++) {
            float dz = (float)(z - eye.z);
            float north = fade * Mth.clamp((30 - Math.abs(dz)) / 8, 0, 1);
            float south = fade * Mth.clamp((30 - Math.abs(dz + 1)) / 8, 0, 1);
            double next = edge(front, z + 1, t);
            for (int x = Mth.floor(row) - 8; x <= row + 3; x++) {
                var chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
                if (chunk == null) continue;
                int y = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                if (y < 75 || Math.abs(y - eye.y) > 48) continue;
                surface.set(x, y, z);
                var block = chunk.getBlockState(surface);
                if (!block.isCollisionShapeFullBlock(level, surface) && !block.getFluidState().isSource()) continue;
                float dy = (float)(y + (block.getFluidState().isEmpty() ? 1.018 : .905) - eye.y);
                float dx = (float)(x - eye.x);
                out.addVertex(pose, dx, dy, dz).setColor(silver((float)(x - row), north));
                out.addVertex(pose, dx + 1, dy, dz).setColor(silver((float)(x + 1 - row), north));
                out.addVertex(pose, dx + 1, dy, dz + 1).setColor(silver((float)(x + 1 - next), south));
                out.addVertex(pose, dx, dy, dz + 1).setColor(silver((float)(x - next), south));
            }
            row = next;
        }
    }

    private static double edge(double x, int z, float t) {
        return x + .72 * Math.sin(z * .33 + t * .04) + .33 * Math.sin(z * .69 - t * .07);
    }

    private static int silver(float x, float fade) {
        float rim = Math.max(0, 1 - Math.abs(x) / 1.25F);
        float wake = Math.max(0, 1 - Math.abs(x + 2) / 5);
        return (int)((105 * rim + 39 * wake) * fade) << 24 | 0xBBE7FF;
    }

    // A stable point per 3x3 cell. The passing crest releases these, including on a late join.
    private void dust(ClientLevel level, VertexConsumer out, Matrix4f pose, Camera camera, float t, ParticleStatus density) {
        Vec3 eye = camera.getPosition();
        int cx = Mth.floor(eye.x / 3), cz = Mth.floor(eye.z / 3);
        for (int u = cx - 7; u <= cx + 7; u++) {
            for (int v = cz - 7; v <= cz + 7; v++) {
                int seed = Mth.murmurHash3Mixer(u * 73428767 ^ v * 912931);
                if (density == ParticleStatus.DECREASED && seed < 0) continue;
                double x = u * 3 + (seed & 255) / 85.0, z = v * 3 + (seed >> 8 & 255) / 85.0;
                float dx = (float)(x - eye.x), dz = (float)(z - eye.z);
                float distance = dx * dx + dz * dz;
                if (distance > 400 || distance < 1) continue;
                float elapsed = t - (float)((x - origin) / .85) - (seed >> 16 & 31);
                float life = elapsed / (96 + (seed >> 21 & 31));
                if (life <= 0 || life >= 1) continue;
                var chunk = level.getChunkSource().getChunkNow(Mth.floor(x) >> 4, Mth.floor(z) >> 4);
                if (chunk == null) continue;
                int ground = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
                if (ground < 75 || Math.abs(ground - eye.y) > 32) continue;
                float phase = elapsed * .063F + (seed >>> 26);
                float dy = (float)(ground + 1.03 - eye.y) + life * (2.8F + (seed >>> 26) * .065F);
                dx += .27F * Mth.sin(phase);
                dz += .27F * Mth.cos(phase);
                float glow = Mth.sin(life * Mth.PI) * (.73F + .27F * Mth.cos(2 * phase))
                        * Math.min(1, (400 - distance) / 145) * Math.min(1, (190 - t) / 25);
                float size = .024F + .034F * glow;
                int color = (int)(235 * glow) << 24 | 0xE3F4FF;
                Vector3f up = camera.getUpVector(), left = camera.getLeftVector();
                tip(out, pose, dx, dy, dz, up, 1.62F * size, color);
                tip(out, pose, dx, dy, dz, left, size, color);
                tip(out, pose, dx, dy, dz, up, -1.62F * size, color);
                tip(out, pose, dx, dy, dz, left, -size, color);
            }
        }
    }

    private static void tip(VertexConsumer out, Matrix4f pose, float x, float y, float z, Vector3f axis, float r, int color) {
        out.addVertex(pose, x + axis.x * r, y + axis.y * r, z + axis.z * r).setColor(color);
    }
}
