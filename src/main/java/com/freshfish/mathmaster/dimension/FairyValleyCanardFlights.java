package com.freshfish.mathmaster.dimension;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.FairyCanardJet;
import com.freshfish.mathmaster.entity.FairyCanardRaid;
import com.freshfish.mathmaster.init.ModEntities;
import com.freshfish.mathmaster.worldgen.FairyValleyLayout;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.level.ModifyCustomSpawnersEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

@EventBusSubscriber(modid = MathMaster.MODID)
public final class FairyValleyCanardFlights {
    private static final Map<ServerLevel, Flights> LEVELS = new WeakHashMap<>();
    private static final int[] APPROACH_TICKS = {42, 32, 24, 16, 10};

    private FairyValleyCanardFlights() {}

    public enum EggLaunch { STARTED, BUSY, NO_ROUTE }

    public static EggLaunch launchFromEgg(ServerLevel level, Vec3 anchor) {
        var pos = BlockPos.containing(anchor);
        long region = FairyValleyLayout.region(pos.getX(), pos.getZ());
        var flights = LEVELS.computeIfAbsent(level, ignored -> new Flights());
        if (flights.active.containsKey(region)) return EggLaunch.BUSY;
        var run = launch(level, anchor, region, FairyValleyPhases.isInValley(level, pos));
        if (run == null) return EggLaunch.NO_ROUTE;
        flights.active.put(region, run);
        return EggLaunch.STARTED;
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) LEVELS.remove(level);
    }

    @SubscribeEvent
    public static void registerNaturalFlyovers(ModifyCustomSpawnersEvent event) {
        if (DigitalDimension.LEVEL.equals(event.getLevel().dimension())) {
            event.addCustomSpawner(FairyValleyCanardFlights::tryNaturalFlight);
        }
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.tickRateManager().runsNormally()) return;
        var flights = LEVELS.get(level);
        if (flights == null) return;
        flights.active.values().removeIf(run -> run.advance(level));
        if (flights.active.isEmpty()) LEVELS.remove(level);
    }

    private static int tryNaturalFlight(ServerLevel level, boolean spawnEnemies, boolean spawnFriendlies) {
        if (!spawnFriendlies || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING) || level.random.nextInt(1100) != 0) return 0;
        var visitors = new ArrayList<ServerPlayer>();
        for (var player : level.players()) {
            if (player.isAlive() && !player.isSpectator() && FairyValleyPhases.isInValley(player) && isSurfaceTarget(level, player)) {
                visitors.add(player);
            }
        }
        if (visitors.isEmpty()) return 0;
        var flights = LEVELS.computeIfAbsent(level, ignored -> new Flights());
        int first = level.random.nextInt(visitors.size());
        for (int i = 0; i < visitors.size(); i++) {
            var player = visitors.get((first + i) % visitors.size());
            long region = FairyValleyLayout.region(player.getBlockX(), player.getBlockZ());
            if (flights.active.containsKey(region)) continue;
            var run = launch(level, player.position(), region, true);
            if (run == null) continue;
            flights.active.put(region, run);
            return 1;
        }
        return 0;
    }

    private static boolean isSurfaceTarget(ServerLevel level, ServerPlayer player) {
        var chunk = level.getChunkSource().getChunkNow(player.getBlockX() >> 4, player.getBlockZ() >> 4);
        if (chunk == null || player.getAbilities().flying) return false;
        int surface = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, player.getBlockX() & 15, player.getBlockZ() & 15) + 1;
        if (player.getY() < surface - .85) return false;
        AABB feet = player.getBoundingBox();
        AABB support = new AABB(feet.minX + .025, feet.minY - .16, feet.minZ + .025,
                feet.maxX - .025, feet.minY + .01, feet.maxZ - .025);
        return !level.noBlockCollision(player, support);
    }

    private static Run launch(ServerLevel level, Vec3 anchor, long region, boolean inValley) {
        double startYaw = level.random.nextDouble() * Math.TAU;
        double preferredAltitude = anchor.y + 16 + level.random.nextInt(9);
        for (int halfTicks : APPROACH_TICKS) {
            for (int sector = 0; sector < 12; sector++) {
                double yaw = startYaw + sector * Math.TAU / 12;
                var heading = new Vec3(Math.cos(yaw), 0, Math.sin(yaw));
                double altitude = Math.max(preferredAltitude, routeFloor(level, anchor, heading, halfTicks));
                if (altitude > anchor.y + 24 || altitude >= level.getMaxBuildHeight() - 2) continue;
                return begin(level, anchor, heading, altitude, halfTicks, region, inValley);
            }
        }
        return null;
    }

    private static Run begin(ServerLevel level, Vec3 anchor, Vec3 heading, double altitude, int halfTicks, long region,
                             boolean inValley) {
        var jet = ModEntities.FAIRY_CANARD_JET.get().create(level);
        if (jet == null) return null;
        boolean dark = inValley && FairyValleyPhases.get(level).unveiled(region);
        jet.plan(anchor, heading, altitude, halfTicks, inValley, !dark);
        if (!dark || level.getDifficulty() == Difficulty.PEACEFUL) {
            return level.addFreshEntity(jet) ? new Run(jet, null, 0) : null;
        }
        var raid = ModEntities.FAIRY_CANARD_RAID.get().create(level);
        if (raid == null) return null;
        raid.setPos(anchor);
        if (!level.addFreshEntity(raid)) return null;
        raid.announce(level);
        return new Run(jet, raid, FairyCanardRaid.WARNING_TICKS - halfTicks);
    }

    private static double routeFloor(ServerLevel level, Vec3 anchor, Vec3 heading, int halfTicks) {
        double floor = Double.NEGATIVE_INFINITY;
        for (int sample = -halfTicks; sample <= halfTicks; sample++) {
            Vec3 point = anchor.add(heading.scale(sample * FairyCanardJet.SPEED));
            int x = Mth.floor(point.x), z = Mth.floor(point.z);
            var chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
            if (chunk == null || !level.getWorldBorder().isWithinBounds(x, z)) return Double.POSITIVE_INFINITY;
            floor = Math.max(floor, chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15) + 3.25);
        }
        return floor;
    }

    private static final class Flights {
        private final Map<Long, Run> active = new HashMap<>();
    }

    private static final class Run {
        private final FairyCanardJet jet;
        private final FairyCanardRaid raid;
        private int launchDelay;

        private Run(FairyCanardJet jet, FairyCanardRaid raid, int launchDelay) {
            this.jet = jet;
            this.raid = raid;
            this.launchDelay = launchDelay;
        }

        private boolean advance(ServerLevel level) {
            if (raid != null && !raid.isRemoved()) raid.advance(level);
            if (launchDelay > 0) {
                if (--launchDelay == 0 && (!level.hasChunkAt(jet.blockPosition()) || !level.addFreshEntity(jet))) {
                    jet.discard();
                    raid.discard();
                }
            } else if (!jet.isRemoved()) {
                jet.advance(level);
            }
            return jet.isRemoved() && (raid == null || raid.isRemoved());
        }
    }
}
