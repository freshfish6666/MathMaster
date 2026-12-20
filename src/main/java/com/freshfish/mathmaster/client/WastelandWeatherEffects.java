package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.dimension.DigitalDimension;
import com.freshfish.mathmaster.dimension.DigitalWastelandWeather;
import com.freshfish.mathmaster.dimension.DigitalWastelandWeather.Kind;
import com.freshfish.mathmaster.dimension.DigitalWastelandWeather.Period;
import com.freshfish.mathmaster.init.ModValleyWorldgen;
import com.freshfish.mathmaster.mixin.client.BiomeManagerSeedAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Vector3f;

@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class WastelandWeatherEffects {
    private static final Direction[] SIDES = {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};
    private static final DustParticleOptions BLOOD_SPLASH = new DustParticleOptions(new Vector3f(0.57F, 0.09F, 0.12F), 0.53F);
    private static ClientLevel world;
    private static Period period;
    private static long cycle;
    private static long lastTick;
    private static float previousExposure;
    private static float exposure;
    private static boolean sheltered;

    private WastelandWeatherEffects() {}

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        var level = mc.level;
        if (level == null || !DigitalDimension.LEVEL.equals(level.dimension())) {
            reset(null);
            return;
        }
        if (world != level) reset(level);
        if (mc.isPaused()) return;

        long time = level.getGameTime();
        long preceding = lastTick == Long.MIN_VALUE ? time - 1 : Math.max(lastTick, time - 20);
        lastTick = Math.max(lastTick, time);
        long currentCycle = DigitalWastelandWeather.cycle(time);
        if (cycle != currentCycle) {
            long seed = ((BiomeManagerSeedAccess) level.getBiomeManager()).mathmaster$getBiomeZoomSeed();
            cycle = currentCycle;
            period = DigitalWastelandWeather.period(seed, cycle);
        }

        var view = mc.getCameraEntity();
        if (period == null || period.strength(time - period.start()) <= 0 || view == null || view.level() != level) {
            exposure = previousExposure = 0;
            return;
        }
        var camera = mc.gameRenderer.getMainCamera();
        boolean cameraReady = camera.isInitialized() && camera.getEntity() == view;
        var eye = cameraReady ? camera.getPosition() : view.getEyePosition();
        var center = BlockPos.containing(eye);
        if (!DigitalWastelandWeather.isWasteland(level, center) || (cameraReady && camera.getFluidInCamera() != FogType.NONE)) {
            exposure = previousExposure = 0;
            return;
        }

        sheltered = !DigitalWastelandWeather.isExposed(level, center);
        previousExposure = exposure;
        // Only hush the local storm. Its deterministic calendar keeps advancing under the moon.
        float target = sheltered && !nearOpenAir(level, center) ? 0 : edgeFade(level, center)*(1-ZenithSky.calm(level,0));
        exposure = Mth.approach(exposure, target, 0.12F);
        if (exposure <= 0) return;

        float falling = fallingStrength(level, 1);
        var particles = mc.options.particles().get();
        if (falling > 0.01F) {
            if (period.kind() == Kind.ASH) scatterAsh(level, center, particles, falling, time - period.start());
            if (period.kind() == Kind.BLOOD_RAIN) scatterRain(level, center, particles, falling);
        }
        if (time > preceding) playWeatherSounds(level, eye, preceding, time, falling);
    }

    private static boolean nearOpenAir(ClientLevel level, BlockPos center) {
        for (Direction side : SIDES) {
            if (DigitalWastelandWeather.isExposed(level, center.relative(side, 6))
                    || DigitalWastelandWeather.isExposed(level, center.relative(side, 10))) return true;
        }
        return false;
    }

    private static float edgeFade(ClientLevel level, BlockPos center) {
        for (int distance = 4; distance <= 12; distance += 4) {
            for (Direction side : SIDES) {
                if (!DigitalWastelandWeather.isWasteland(level, center.relative(side, distance))) {
                    return (distance - 4) / 8.0F;
                }
            }
        }
        return 1;
    }

    private static void scatterAsh(ClientLevel level, BlockPos center, ParticleStatus particles, float amount, long age) {
        var random = level.random;
        var pos = new BlockPos.MutableBlockPos();
        float gust = Mth.sin(age * 0.029F);
        int budget = particles == ParticleStatus.MINIMAL ? 5 : particles == ParticleStatus.DECREASED ? 13 : 27;
        int count = Mth.ceil(budget * amount);
        for (int i = 0; i < count; i++) {
            pos.setWithOffset(center, random.nextInt(29) - 14, random.nextInt(15) - 3, random.nextInt(29) - 14);
            if (!DigitalWastelandWeather.isExposed(level, pos)) continue;
            double speed = 0.085 + 0.044 * gust + 0.038 * random.nextFloat();
            level.addParticle(ModValleyWorldgen.WASTELAND_ASH.get(), pos.getX() + random.nextDouble(),
                    pos.getY() + random.nextDouble(), pos.getZ() + random.nextDouble(),
                    period.windX() * speed, -0.028 - random.nextDouble() * 0.055, period.windZ() * speed);
        }
        if (gust <= 0.58F || particles == ParticleStatus.MINIMAL) return;
        for (int i = 0; i < (particles == ParticleStatus.ALL ? 8 : 4) * amount; i++) {
            pos.setWithOffset(center, random.nextInt(29) - 14, 0, random.nextInt(29) - 14);
            if (!DigitalWastelandWeather.isWasteland(level, pos)) continue;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ());
            if (Math.abs(y - center.getY()) > 5) continue;
            level.addParticle(ModValleyWorldgen.WASTELAND_ASH.get(), pos.getX() + random.nextDouble(),
                    y + 0.12 + 0.35 * random.nextDouble(), pos.getZ() + random.nextDouble(),
                    period.windX() * 0.22, 0.009, period.windZ() * 0.22);
        }
    }

    private static void scatterRain(ClientLevel level, BlockPos center, ParticleStatus particles, float amount) {
        if (particles == ParticleStatus.MINIMAL) return;
        var random = level.random;
        var pos = new BlockPos.MutableBlockPos();
        int count = Mth.ceil((particles == ParticleStatus.ALL ? 9 : 4) * amount);
        for (int i = 0; i < count; i++) {
            pos.setWithOffset(center, random.nextInt(19) - 9, 0, random.nextInt(19) - 9);
            if (!DigitalWastelandWeather.isWasteland(level, pos)) continue;
            int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ());
            if (Math.abs(top - center.getY()) > 7) continue;
            var surface = pos.setY(top - 1);
            var state = level.getBlockState(surface);
            var shape = state.getCollisionShape(level, surface);
            double x = random.nextDouble(), z = random.nextDouble();
            if (!shape.isEmpty()) {
                double height = shape.max(Direction.Axis.Y, x, z);
                if (height > 0) level.addParticle(BLOOD_SPLASH, surface.getX() + x, surface.getY() + height + 0.015,
                        surface.getZ() + z, (x - 0.5) * 0.1, 0.045, (z - 0.5) * 0.1);
            }
            if (i == 0 && random.nextInt(4) == 0 && top >= center.getY() + 1) dripAtEave(level, surface);
        }
    }

    private static void dripAtEave(ClientLevel level, BlockPos roof) {
        if (!level.getBlockState(roof.below()).isAir()) return;
        for (Direction side : SIDES) {
            var edge = roof.relative(side).below();
            if (!DigitalWastelandWeather.isExposed(level, edge) || !level.getBlockState(edge).isAir()) continue;
            level.addParticle(ModValleyWorldgen.BLOOD_DRIP.get(), roof.getX() + 0.5 + side.getStepX() * 0.53,
                    roof.getY() - 0.04, roof.getZ() + 0.5 + side.getStepZ() * 0.53, 0, 0, 0);
            return;
        }
    }

    private static void playWeatherSounds(ClientLevel level, Vec3 eye, long previous, long time, float falling) {
        float muffling = sheltered ? 0.49F : 1.0F;
        if (period.thunderBetween(previous, time)) {
            sound(level, eye.add(period.windX() * 7, 4, period.windZ() * 7), SoundEvents.LIGHTNING_BOLT_THUNDER,
                    0.52F * exposure * muffling, period.kind() == Kind.DRY_THUNDER ? 0.74F : 0.64F);
        }
        long age = time - period.start();
        if (falling < 0.12F) return;
        if (period.kind() == Kind.BLOOD_RAIN && age % 20 < time - previous) {
            sound(level, eye, sheltered ? SoundEvents.WEATHER_RAIN_ABOVE : SoundEvents.WEATHER_RAIN,
                    0.18F * falling * muffling, 0.83F);
        }
        if (period.kind() == Kind.ASH && age % 72 < time - previous) {
            sound(level, eye, SoundEvents.BREEZE_IDLE_AIR, 0.18F * falling * muffling, 0.65F);
            if (!sheltered && age % 144 < time - previous) {
                sound(level, eye, SoundEvents.SUSPICIOUS_SAND_FALL, 0.11F * falling, 0.91F);
            }
        }
    }

    private static void sound(ClientLevel level, Vec3 pos, SoundEvent sound, float volume, float pitch) {
        level.playLocalSound(pos.x, pos.y, pos.z, sound, SoundSource.WEATHER, volume, pitch, false);
    }

    private static float age(ClientLevel level, float partialTick) {
        return (level.getGameTime() - period.start()) + partialTick;
    }

    private static float localExposure(ClientLevel level, float partialTick) {
        return world == level && period != null ? Mth.lerp(partialTick, previousExposure, exposure) : 0;
    }

    private static float shade(ClientLevel level, float partialTick) {
        float local = localExposure(level, partialTick);
        return local > 0 ? local * period.strength(age(level, partialTick)) * (sheltered ? 0.58F : 1) : 0;
    }

    private static float fallingStrength(ClientLevel level, float partialTick) {
        float local = localExposure(level, partialTick);
        return local > 0 ? local * period.fallingStrength(age(level, partialTick)) : 0;
    }

    static float bloodRain(ClientLevel level, float partialTick) {
        return period != null && period.kind() == Kind.BLOOD_RAIN ? fallingStrength(level, partialTick) : 0;
    }

    static float fogEnd(ClientLevel level, float far, float partialTick) {
        return period != null && period.kind() == Kind.ASH ? Mth.lerp(shade(level, partialTick), far, Math.min(72, far)) : far;
    }

    private static float flash(ClientLevel level, float partialTick) {
        float local = localExposure(level, partialTick);
        return local > 0 && !Minecraft.getInstance().options.hideLightningFlash().get()
                ? local * period.flash(age(level, partialTick)) * (sheltered ? 0.43F : 1) : 0;
    }

    public static float cloudCover(ClientLevel level, float partialTick) {
        return 0.75F * shade(level, partialTick);
    }

    public static float cloudShade(ClientLevel level, float partialTick) {
        return Math.min(1.0F, 1.0F - 0.54F * shade(level, partialTick) + 0.35F * flash(level, partialTick));
    }

    public static Vec3 skyColor(ClientLevel level, Vec3 color, float partialTick) {
        float amount = shade(level, partialTick);
        if (amount > 0) {
            double gray = color.x * 0.3 + color.y * 0.55 + color.z * 0.15;
            Vec3 overcast = switch (period.kind()) {
                case ASH -> new Vec3(gray * 0.66, gray * 0.63, gray * 0.58);
                case BLOOD_RAIN -> new Vec3(gray * 0.54, gray * 0.44, gray * 0.48);
                case DRY_THUNDER -> new Vec3(gray * 0.48, gray * 0.52, gray * 0.61);
            };
            color = color.lerp(overcast, amount);
        }
        float lightning = flash(level, partialTick);
        return lightning > 0 ? color.lerp(new Vec3(0.72, 0.75, 0.83), 0.44F * lightning) : color;
    }

    static void lightmap(ClientLevel level, float partialTick, int sky, Vector3f colors) {
        float skyWeight = sky / 15.0F;
        float shade = shade(level, partialTick) * skyWeight;
        float flash = flash(level, partialTick) * skyWeight;
        colors.mul(1 - 0.22F * shade + 0.18F * flash, 1 - 0.25F * shade + 0.21F * flash,
                1 - 0.27F * shade + 0.25F * flash);
    }

    @SubscribeEvent
    public static void fogColor(ViewportEvent.ComputeFogColor event) {
        var camera = event.getCamera();
        if (camera.getFluidInCamera() != FogType.NONE || !(camera.getEntity().level() instanceof ClientLevel level)
                || !DigitalWastelandWeather.isWasteland(level, camera.getBlockPosition())) return;
        if (camera.getEntity() instanceof LivingEntity living
                && (living.hasEffect(MobEffects.BLINDNESS) || living.hasEffect(MobEffects.DARKNESS))) return;
        float shade = shade(level, (float) event.getPartialTick());
        if (shade <= 0) return;
        float gray = 0.3F * event.getRed() + 0.55F * event.getGreen() + 0.15F * event.getBlue();
        event.setRed(Mth.lerp(shade, event.getRed(), gray * (period.kind() == Kind.BLOOD_RAIN ? 0.82F : 0.87F)));
        event.setGreen(Mth.lerp(shade, event.getGreen(), gray * (period.kind() == Kind.BLOOD_RAIN ? 0.71F : 0.83F)));
        event.setBlue(Mth.lerp(shade, event.getBlue(), gray * (period.kind() == Kind.BLOOD_RAIN ? 0.75F : 0.81F)));
    }

    @SubscribeEvent
    public static void disconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        reset(null);
    }

    private static void reset(ClientLevel level) {
        world = level;
        period = null;
        lastTick = cycle = Long.MIN_VALUE;
        exposure = previousExposure = 0;
        sheltered = false;
    }
}
