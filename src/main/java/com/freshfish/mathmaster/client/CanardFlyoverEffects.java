package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.FairyCanardJet;
import com.freshfish.mathmaster.init.ModSounds;
import com.freshfish.mathmaster.init.ModValleyWorldgen;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class CanardFlyoverEffects {
    private static final int[] COLORS = {0xFF5677, 0xFFA343, 0xFFE55F, 0x67F6A4, 0x65C8FF, 0xB88FFF};
    private static final Map<FairyCanardJet, FlightEffects> EFFECTS = new HashMap<>();

    private CanardFlyoverEffects() {}

    @SubscribeEvent public static void setup(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ModValleyWorldgen.CANARD_PLUME.get(), sprites ->
                (type, level, x, y, z, r, g, b) -> new Plume(level, x, y, z, (float) r, (float) g, (float) b, sprites));
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        EFFECTS.keySet().removeIf(jet -> jet.isRemoved() || jet.level() != mc.level);
        if (mc.level == null || mc.player == null || mc.isPaused()) return;
        for (var entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof FairyCanardJet jet)) continue;
            var effects = EFFECTS.computeIfAbsent(jet, key -> {
                if (!jet.isSilent()) mc.getSoundManager().play(new Engine(jet));
                return new FlightEffects(jet.position());
            });
            Vec3 now = jet.position(), previous = effects.previous;
            effects.previous = now;
            if (jet.festive() && now.distanceToSqr(previous) > .04 && now.distanceToSqr(previous) < 50) {
                emit(mc.level, jet, previous, now);
            }
        }
    }

    private static void emit(ClientLevel level, FairyCanardJet jet, Vec3 previous, Vec3 now) {
        Vec3 forward = Vec3.directionFromRotation(0, jet.getYRot());
        Vec3 side = new Vec3(forward.z, 0, -forward.x);
        Vec3 nozzle = forward.scale(-2.85);
        int steps = Math.min(12, Mth.ceil(now.distanceTo(previous) / .39));
        for (int i = 1; i <= steps; i++) {
            Vec3 center = previous.lerp(now, (double) i / steps).add(nozzle);
            for (int sign = -1; sign <= 1; sign += 2) {
                int color = COLORS[(jet.tickCount / 3 + (sign > 0 ? 2 : 0)) % COLORS.length];
                Vec3 point = center.add(side.scale(sign * .37));
                level.addAlwaysVisibleParticle(ModValleyWorldgen.CANARD_PLUME.get(), point.x, point.y, point.z,
                        (color >> 16 & 255) / 255.0, (color >> 8 & 255) / 255.0, (color & 255) / 255.0);
            }
        }
    }

    private static final class FlightEffects {
        private Vec3 previous;
        private FlightEffects(Vec3 previous) { this.previous = previous; }
    }

    private static final class Engine extends AbstractTickableSoundInstance {
        private final FairyCanardJet jet;
        private Engine(FairyCanardJet jet) {
            super(ModSounds.FAIRY_JET_FLYOVER.get(), SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
            this.jet = jet;
            looping = true;
            delay = 0;
            volume = 1.6F;
            locate();
        }

        private void locate() {
            x = jet.getX();
            y = jet.getY();
            z = jet.getZ();
        }

        @Override public void tick() {
            var mc = Minecraft.getInstance();
            var listener = mc.getCameraEntity();
            if (jet.isRemoved() || jet.level() != mc.level || listener == null || jet.isSilent()) {
                stop();
                return;
            }
            locate();
            Vec3 relative = listener.getEyePosition().subtract(jet.position());
            Vec3 forward = Vec3.directionFromRotation(0, jet.getYRot());
            float approaching = (float) forward.dot(relative.normalize());
            pitch = Mth.lerp(.27F, pitch, 1 + approaching * .17F);
            volume = 1.7F + 1F * (1F - Mth.clamp((float) relative.length() / 60, 0, 1));
        }
    }

    private static final class Plume extends TextureSheetParticle {
        private Plume(ClientLevel level, double x, double y, double z, float r, float g, float b, SpriteSet sprites) {
            super(level, x, y, z);
            hasPhysics = false;
            xd = (random.nextDouble() - .5) * .026;
            yd = .012 + random.nextDouble() * .016;
            zd = (random.nextDouble() - .5) * .026;
            friction = .994F;
            lifetime = 60 + random.nextInt(16);
            setColor(r, g, b);
            setAlpha(.72F);
            pickSprite(sprites);
        }

        @Override public void tick() {
            super.tick();
            float remaining = Mth.clamp((lifetime - age) / (lifetime * .67F), 0, 1);
            setAlpha(.72F * remaining * remaining);
        }

        @Override public float getQuadSize(float partialTick) {
            return .27F + 1.12F * Mth.clamp((age + partialTick) / 49F, 0, 1);
        }

        @Override public int getLightColor(float partialTick) { return LightTexture.FULL_BRIGHT; }
        @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
    }
}
