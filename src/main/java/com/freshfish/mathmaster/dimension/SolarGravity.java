package com.freshfish.mathmaster.dimension;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.network.CrimsonMoonPayload;
import com.freshfish.mathmaster.network.LunarPayload;
import com.freshfish.mathmaster.network.SolarPayload;
import com.freshfish.mathmaster.network.ZenithPayload;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.DoubleUnaryOperator;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/** A client and its integrated server have distinct Level instances and independent clocks. */
@EventBusSubscriber(modid = MathMaster.MODID)
public final class SolarGravity {
    private record Field(long start, DoubleUnaryOperator gravity, CustomPacketPayload.Type<?> channel) {
        double factor(long now) {
            return gravity.applyAsDouble(now - start);
        }

        boolean supported(ServerPlayer player) {
            var connection = player.connection;
            return connection != null && connection.hasChannel(channel)
                    && (channel != SolarPayload.TYPE || connection.hasChannel(ZenithPayload.TYPE));
        }
    }

    private static final Map<Level, Field> ACTIVE = new ConcurrentHashMap<>();

    private SolarGravity() {}

    public static void begin(Level level, SolarPattern pattern, long startTick) {
        if (DigitalDimension.LEVEL.equals(level.dimension()) && (pattern == SolarPattern.TWINS || pattern == SolarPattern.TRIPLE)) {
            ACTIVE.put(level, new Field(startTick, pattern::gravity, SolarPayload.TYPE));
        } else {
            end(level);
        }
    }

    public static void beginMoon(Level level, long startTick) {
        if (DigitalDimension.LEVEL.equals(level.dimension())) {
            ACTIVE.put(level, new Field(startTick, LunarFall::gravity, LunarPayload.TYPE));
        } else {
            end(level);
        }
    }

    public static void beginCrimson(Level level, long startTick) {
        if (DigitalDimension.LEVEL.equals(level.dimension())) {
            ACTIVE.put(level, new Field(startTick, CrimsonMoon::gravity, CrimsonMoonPayload.TYPE));
        } else {
            end(level);
        }
    }

    public static void end(Level level) { ACTIVE.remove(level); }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof Level level) end(level);
    }

    public static double factor(Level level) {
        var field = ACTIVE.get(level);
        return field == null ? 1 : field.factor(level.getGameTime());
    }

    static double factor(Level level, long now) {
        var field = ACTIVE.get(level);
        return field == null ? 1 : field.factor(now);
    }

    private static double scale(Entity entity) {
        Level level = entity.level();
        if (level == null || ACTIVE.isEmpty()) return 1;
        var field = ACTIVE.get(level);
        if (field == null) return 1;
        double factor = field.factor(level.getGameTime());
        if (factor == 1 || entity.isNoGravity()) return 1;
        // Legacy clients simulate their own movement with ordinary gravity.
        if (entity instanceof ServerPlayer player && !field.supported(player)) return 1;
        return factor;
    }

    /** Compose with the original gravity, including custom attributes. Never edit a saved attribute. */
    public static double apply(Entity entity, double gravity) {
        return gravity > 0 && Double.isFinite(gravity) ? gravity * scale(entity) : gravity;
    }

    @SubscribeEvent
    public static void landing(LivingFallEvent event) {
        var living = event.getEntity();
        double factor = scale(living);
        // Living mounts forward their already adjusted distance to passengers. Keep raw fallDistance
        // intact for other mechanics, including mace attacks, and adjust only the landing calculation.
        if (factor < 1 && !(living.getVehicle() instanceof LivingEntity) && living.getGravity() > 0) {
            event.setDistance((float)(event.getDistance() * factor));
        }
    }
}
