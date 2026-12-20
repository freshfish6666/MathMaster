package com.freshfish.mathmaster.dimension;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.advancement.MathAdvancements;
import com.freshfish.mathmaster.entity.AlgebraCondemnedEntity;
import com.freshfish.mathmaster.entity.FairyValleyFlower;
import com.freshfish.mathmaster.entity.FourEntity;
import com.freshfish.mathmaster.entity.GeometryHolderEntity;
import com.freshfish.mathmaster.entity.SteveEntity;
import com.freshfish.mathmaster.network.CrimsonMoonPayload;
import com.freshfish.mathmaster.network.LunarPayload;
import com.freshfish.mathmaster.network.MirrorPayload;
import com.freshfish.mathmaster.network.SolarPayload;
import com.freshfish.mathmaster.network.SoleMoonPayload;
import com.freshfish.mathmaster.network.ZenithPayload;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.WeakHashMap;
import java.util.function.LongFunction;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** One transient event per digital sky. The court awakening remains the only persistent unlock. */
@EventBusSubscriber(modid = MathMaster.MODID)
public final class ZenithEvents {
    private static final Map<ServerLevel, ZenithEvents> LEVELS = new WeakHashMap<>();
    private static final int BOSS_RANGE = 48;
    private ZenithPayload active;
    private SolarEvent solar;
    private MoonEvent moon;
    private long lastTick = Long.MIN_VALUE;

    enum Night {
        MOONFALL("moonfall", LunarFall.DURATION, LunarPayload.STOP, LunarPayload::new),
        SOLE_MOON("solemoon", SoleMoon.DURATION, SoleMoonPayload.STOP, SoleMoonPayload::new),
        MIRROR("mirror", MirrorClock.DURATION, MirrorPayload.STOP, start -> new MirrorPayload(start, -1)),
        CRIMSON("crimson", CrimsonMoon.DURATION, CrimsonMoonPayload.STOP, CrimsonMoonPayload::new);

        final String command;
        final int duration;
        final CustomPacketPayload stop;
        final LongFunction<CustomPacketPayload> payload;

        Night(String command, int duration, CustomPacketPayload stop, LongFunction<CustomPacketPayload> payload) {
            this.command = command;
            this.duration = duration;
            this.stop = stop;
            this.payload = payload;
        }

        static Night roll(long seed, long now) {
            return roll(seed, now, true, true, true, true);
        }

        static Night roll(long seed, long now, boolean fall, boolean sole, boolean mirror, boolean crimson) {
            // Weight in multiples of five. Appending each new branch preserves legacy draws.
            var draw = new SplittableRandom(seed ^ (now * 0xD1342543DE82EF95L + 0xC8A84A847F56DCD9L));
            int first = sole ? 4 : 0, second = first + (fall ? 9 : 0), third = second + (mirror ? 6 : 0);
            int pick = draw.nextInt(third + (crimson ? 1 : 0));
            if (pick < first) return SOLE_MOON;
            if (pick < second) return MOONFALL;
            return pick < third ? MIRROR : CRIMSON;
        }
    }

    private record MoonEvent(Night pattern, long startTick) {}

    private interface Cue {
        boolean request(ZenithEvents sky, ServerPlayer player, List<ServerPlayer> players, long now, CourtProgress court);
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        var zenith = Commands.literal("zenith").requires(source -> source.hasPermission(2));
        for (var pattern : SolarPattern.values()) {
            zenith.then(Commands.literal(pattern.command()).executes(context ->
                    command(context.getSource(), pattern.command(), "unavailable",
                            (sky, player, players, now, court) -> sky.request(player, players, now, court, pattern))));
        }
        for (var night : Night.values()) {
            zenith.then(Commands.literal(night.command).executes(context ->
                    command(context.getSource(), night.command, night.command + ".unavailable",
                            (sky, player, players, now, court) -> sky.requestMoon(player, players, now, court, night))));
        }
        event.getDispatcher().register(Commands.literal("mathmaster").requires(source -> source.hasPermission(2)).then(zenith));
    }

    private static int command(CommandSourceStack source, String success, String failure, Cue cue) {
        var player = source.getPlayer();
        var level = source.getLevel();
        if (player == null || !DigitalDimension.LEVEL.equals(level.dimension()) || player.level() != level
                || !cue.request(LEVELS.computeIfAbsent(level, key -> new ZenithEvents()), player,
                        level.players(), level.getGameTime(), CourtProgress.get(level))) {
            source.sendFailure(Component.translatable("commands.mathmaster.zenith." + failure));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("commands.mathmaster.zenith." + success), false);
        return 1;
    }

    private boolean idle() { return active == null && moon == null; }

    static boolean inProgress(ServerLevel level) {
        var sky = LEVELS.get(level);
        return sky != null && !sky.idle();
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void afterCourt(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !DigitalDimension.LEVEL.equals(level.dimension())
                || !level.tickRateManager().runsNormally()) return;
        long now = level.getGameTime();
        var sky = LEVELS.computeIfAbsent(level, key -> new ZenithEvents());
        if (sky.idle() && (now % 20 != 0 || level.players().isEmpty())) return;
        sky.tick(level, level.players(), now, CourtProgress.get(level));
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            LEVELS.remove(level);
            MirrorCurse.stop(level);
        }
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) { syncCrimson(event); }

    @SubscribeEvent
    public static void changeLevel(PlayerEvent.PlayerChangedDimensionEvent event) { syncCrimson(event); }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent event) { syncCrimson(event); }

    // Level and time have already been sent. At high IQ the first exposure can tick before
    // the next 20-tick heartbeat, so send the original clock immediately on entry.
    private static void syncCrimson(PlayerEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var level = player.serverLevel();
        var sky = LEVELS.get(level);
        if (sky != null && sky.moon != null && sky.moon.pattern() == Night.CRIMSON
                && connected(level, player, CrimsonMoonPayload.TYPE)) {
            PacketDistributor.sendToPlayer(player, new CrimsonMoonPayload(sky.moon.startTick()));
        }
    }

    /** A manual cue bypasses only the random opportunity. The caller is the only possible subject. */
    boolean request(ServerPlayer player, List<ServerPlayer> players, long now, CourtProgress court) {
        return request(player, players, now, court, SolarPattern.GAZE);
    }

    boolean request(ServerPlayer player, List<ServerPlayer> players, long now, CourtProgress court, SolarPattern pattern) {
        var level = player.serverLevel();
        if (!idle() || !DigitalDimension.LEVEL.equals(level.dimension()) || !players.contains(player)
                || !eligible(level, player) || !exposed(level, player) || !clearSky(level, players, court, 0, false)
                || pattern != SolarPattern.GAZE && !player.connection.hasChannel(SolarPayload.TYPE)) return false;
        begin(level, players, now, player, pattern);
        return true;
    }

    boolean requestMoon(ServerPlayer player, List<ServerPlayer> players, long now, CourtProgress court) {
        return requestMoon(player, players, now, court, Night.MOONFALL);
    }

    boolean requestMoon(ServerPlayer player, List<ServerPlayer> players, long now, CourtProgress court, Night pattern) {
        var level = player.serverLevel();
        if (!idle() || !DigitalDimension.LEVEL.equals(level.dimension()) || !players.contains(player)
                || !eligible(level, player, pattern.stop.type()) || !exposed(level, player)
                || !clearSky(level, players, court, 0, true)) return false;
        beginMoon(level, players, now, pattern);
        return true;
    }

    private void beginMoon(ServerLevel level, List<ServerPlayer> players, long now, Night pattern) {
        // The environment handler reads this same sky clock, never a second pollution timer.
        LEVELS.put(level, this);
        lastTick = now;
        moon = new MoonEvent(pattern, now);
        if (pattern == Night.MOONFALL) SolarGravity.beginMoon(level, now);
        if (pattern == Night.CRIMSON) SolarGravity.beginCrimson(level, now);
        if (pattern == Night.MIRROR) MirrorCurse.tick(level, players, now, now);
        broadcastMoon(level, players, pattern.payload.apply(now));
    }

    private void begin(ServerLevel level, List<ServerPlayer> players, long now, ServerPlayer target, SolarPattern pattern) {
        LEVELS.put(level, this);
        lastTick = now;
        active = new ZenithPayload(now, target.getId(), true);
        solar = pattern != SolarPattern.GAZE && target.connection.hasChannel(SolarPayload.TYPE) ? new SolarEvent(pattern) : null;
        SolarGravity.begin(level, solar == null ? SolarPattern.GAZE : pattern, active.startTick());
        broadcast(level, players, active, true);
    }

    private boolean clearSky(ServerLevel level, List<ServerPlayer> players, CourtProgress court, long age, boolean night) {
        // The moon's altitude is the inverse of the sun's. Allow the disc to sink lower after opening.
        double height = Math.cos(level.getTimeOfDay(0) * Math.TAU) * (night ? -1 : 1);
        return court.skyAwakened() && !court.showing() && !players.isEmpty()
                && height >= (idle() ? .4 : .15)
                && (age % 20 != 0 && (solar == null || !solar.impactDue(age)) || !nearBoss(level, players));
    }

    void tick(ServerLevel level, List<ServerPlayer> players, long now, CourtProgress court) {
        if (now == lastTick || !DigitalDimension.LEVEL.equals(level.dimension())) return;
        lastTick = now;
        if (idle()) {
            if (ZenithClock.due(level.getSeed(), now) && clearSky(level, players, court, 0, false)) {
                var target = choose(level, players, now);
                if (target != null) begin(level, players, now, target, SolarPattern.roll(level.getSeed(), now));
            } else if (ZenithClock.moonDue(level.getSeed(), now) && clearSky(level, players, court, 0, true)) {
                boolean fall = moonAudience(level, players, Night.MOONFALL, true);
                boolean sole = moonAudience(level, players, Night.SOLE_MOON, true);
                boolean mirror = moonAudience(level, players, Night.MIRROR, true);
                boolean crimson = moonAudience(level, players, Night.CRIMSON, true);
                if (fall || sole || mirror || crimson) {
                    Night pattern = Night.roll(level.getSeed(), now, fall, sole, mirror, crimson);
                    beginMoon(level, players, now, pattern);
                }
            }
            return;
        }
        if (moon != null) {
            long age = now - moon.startTick();
            Night pattern = moon.pattern();
            boolean interrupted = age < 0 || !clearSky(level, players, court, age, true)
                    || !moonAudience(level, players, pattern, false);
            if (interrupted || age >= pattern.duration) {
                if (pattern == Night.MIRROR) {
                    if (!interrupted && age == pattern.duration) MirrorCurse.finish(level, now, moon.startTick());
                    MirrorCurse.stop(level);
                }
                moon = null;
                if (pattern == Night.MOONFALL || pattern == Night.CRIMSON) SolarGravity.end(level);
                broadcastMoon(level, players, pattern.stop);
                return;
            }
            if (pattern == Night.MOONFALL && age == LunarFall.GIFT) SkyBlessing.MOON.apply(level, players);
            if (pattern == Night.CRIMSON) SkyBlessing.crimsonPulse(level, players, (int)age);
            if (pattern == Night.MIRROR) MirrorCurse.tick(level, players, now, moon.startTick());
            if (age % 20 == 0) broadcastMoon(level, players, pattern.payload.apply(moon.startTick()));
            return;
        }
        long age = now - active.startTick();
        int duration = solar == null ? ZenithClock.DURATION : solar.pattern().duration();
        if (age < 0 || age >= duration || !clearSky(level, players, court, age, false)) {
            stop(level, players);
            return;
        }
        // Keep the original subject. Cover makes the eye search, not jump to another player.
        for (var player : players) {
            if (player.getId() != active.targetId() || !eligible(level, player)) continue;
            boolean heartbeat = age % 20 == 0;
            if (age % 5 == 0) {
                boolean visible = exposed(level, player);
                if (visible != active.visible()) {
                    active = new ZenithPayload(active.startTick(), active.targetId(), visible);
                    heartbeat = true;
                }
            }
            boolean changed = solar != null && solar.tick(level, players, player, (int)age);
            if (solar != null && solar.pattern() == SolarPattern.TRIPLE && age % 5 == 0
                    && age >= SolarPattern.THIRD_FULL && age <= SolarPattern.THIRD_FADE) {
                observeSuns(level, players);
            }
            if (heartbeat || changed) broadcast(level, players, active, heartbeat);
            return;
        }
        stop(level, players);
    }

    private static void observeSuns(ServerLevel level, List<ServerPlayer> players) {
        // Match the solar plane used by the sky renderer. Any observer can look up, not just the target.
        double angle = level.getTimeOfDay(0) * Math.TAU;
        double x = -Math.sin(angle), y = Math.cos(angle);
        for (var observer : players) {
            if (!eligible(level, observer) || !observer.connection.hasChannel(SolarPayload.TYPE)) continue;
            var view = observer.getLookAngle();
            if (view.x * x + view.y * y >= Math.cos(Math.PI / 4) && exposed(level, observer)) {
                MathAdvancements.award(observer, "digital/three_body");
            }
        }
    }

    private static boolean moonAudience(ServerLevel level, List<ServerPlayer> players, Night pattern, boolean opening) {
        // No fixed subject. Taking shelter or losing one observer cannot cancel the tide for everyone else.
        for (var player : players) {
            if (eligible(level, player, pattern.stop.type()) && (!opening || exposed(level, player))) return true;
        }
        return false;
    }

    private static void broadcastMoon(ServerLevel level, List<ServerPlayer> players, CustomPacketPayload state) {
        for (var player : players) {
            if (!connected(level, player, state.type())) continue;
            if (state instanceof MirrorPayload reflection && reflection.startTick() >= 0) {
                syncMirror(player, reflection.startTick());
            } else {
                PacketDistributor.sendToPlayer(player, state);
            }
        }
    }

    static void syncMirror(ServerPlayer player, long start) {
        if (connected(player.serverLevel(), player, MirrorPayload.TYPE)) {
            PacketDistributor.sendToPlayer(player, new MirrorPayload(start, MirrorCurse.since(player)));
        }
    }

    private void stop(ServerLevel level, List<ServerPlayer> players) {
        if (active == null) return;
        active = null;
        solar = null;
        SolarGravity.end(level);
        broadcast(level, players, ZenithPayload.STOP, true);
    }

    private void broadcast(ServerLevel level, List<ServerPlayer> players, ZenithPayload state, boolean heartbeat) {
        for (var player : players) {
            if (!connected(level, player, ZenithPayload.TYPE)) continue;
            // Keep legacy clients on the existing heartbeat and send the shared clock before local marks.
            boolean supports = solar != null && player.connection.hasChannel(SolarPayload.TYPE);
            if (heartbeat || supports) PacketDistributor.sendToPlayer(player, state);
            if (supports) PacketDistributor.sendToPlayer(player, solar.snapshot(player, state.startTick()));
        }
    }

    private static boolean connected(ServerLevel level, ServerPlayer player, CustomPacketPayload.Type<?> channel) {
        return player.level() == level && !(player instanceof FakePlayer) && player.connection != null
                && !player.hasDisconnected() && player.connection.hasChannel(channel);
    }

    static boolean eligible(ServerLevel level, ServerPlayer player) {
        return eligible(level, player, ZenithPayload.TYPE);
    }

    static boolean eligible(ServerLevel level, ServerPlayer player, CustomPacketPayload.Type<?> channel) {
        return player.isAlive() && !player.isSpectator() && !player.isSleeping() && !player.isChangingDimension()
                && connected(level, player, channel);
    }

    static boolean exposed(ServerLevel level, LivingEntity entity) {
        return entity.getEyeY() >= surfaceY(level, entity);
    }

    /** Raw environmental level. Equipment and competing sources are resolved once by PollutionExposure. */
    public static int crimsonPollution(ServerPlayer player) {
        var level = player.serverLevel();
        if (!DigitalDimension.LEVEL.equals(level.dimension())) return 0;
        var sky = LEVELS.get(level);
        if (sky == null || sky.moon == null || sky.moon.pattern() != Night.CRIMSON) return 0;
        // EntityTick.Post can run before LevelTick.Post, while the effect itself ticks after it.
        long age = Math.max(sky.lastTick, level.getGameTime()) - sky.moon.startTick();
        return CrimsonMoon.active(age) && !player.isCreative() && eligible(level, player, CrimsonMoonPayload.TYPE)
                && exposed(level, player) ? CrimsonMoon.POLLUTION : 0;
    }

    static int surfaceY(ServerLevel level, LivingEntity entity) {
        if (entity.getY() < 76) return Integer.MAX_VALUE;
        int x = entity.getBlockX(), z = entity.getBlockZ();
        var chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
        return chunk == null ? Integer.MAX_VALUE : chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) + 1;
    }

    private static ServerPlayer choose(ServerLevel level, List<ServerPlayer> players, long now) {
        var random = new SplittableRandom(level.getSeed() ^ now);
        ServerPlayer selected = null;
        int count = 0;
        for (var player : players) {
            if (eligible(level, player) && exposed(level, player) && random.nextInt(++count) == 0) selected = player;
        }
        return selected;
    }

    private static boolean nearBoss(ServerLevel level, List<ServerPlayer> players) {
        for (var player : players) {
            if (!eligible(level, player) && !eligible(level, player, LunarPayload.TYPE)
                    && !eligible(level, player, SoleMoonPayload.TYPE) && !eligible(level, player, MirrorPayload.TYPE)
                    && !eligible(level, player, CrimsonMoonPayload.TYPE)) continue;
            if (!level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(BOSS_RANGE),
                    mob -> mob.isAlive() && mob.distanceToSqr(player) <= BOSS_RANGE * BOSS_RANGE
                            && (mob instanceof SteveEntity || mob instanceof FairyValleyFlower flower && flower.isBossForm()
                            || mob instanceof FourEntity four && four.isFighting() || mob instanceof GeometryHolderEntity
                            || mob instanceof AlgebraCondemnedEntity || mob.getType().is(Tags.EntityTypes.BOSSES)))
                    .isEmpty()) return true;
        }
        return false;
    }
}
