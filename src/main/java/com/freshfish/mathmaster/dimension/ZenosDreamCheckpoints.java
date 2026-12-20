package com.freshfish.mathmaster.dimension;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.FiveEntity;
import com.freshfish.mathmaster.pollution.PollutionExposure;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Shared checkpoints and a latched, loaded-tick water return; no per-player stage or custom packets. */
@EventBusSubscriber(modid = MathMaster.MODID)
public final class ZenosDreamCheckpoints {
    public static final int WATER_DELAY = 60;
    public static final double ACTIVATION_RADIUS = 5;
    private static final String WATER_TICKS = "mathmaster_zenos_dream_water_return_ticks";
    private ZenosDreamCheckpoints() {}

    @SubscribeEvent public static void playerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) { ZenosDreamParkour.playerTick(player); tick(player); }
    }
    @SubscribeEvent public static void entityTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof LivingEntity entity && !(entity instanceof Player)) tick(entity);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        event.getEntity().getPersistentData().remove(WATER_TICKS);
    }
    @SubscribeEvent public static void changed(PlayerEvent.PlayerChangedDimensionEvent event) {
        event.getEntity().getPersistentData().remove(WATER_TICKS);
    }

    private static void tick(LivingEntity entity) {
        if (!(entity.level() instanceof ServerLevel level)) return;
        var tag = entity.getPersistentData();
        if (!ZenosDream.isDream(level) || !entity.isAlive() || entity.isRemoved() || entity instanceof FiveEntity) {
            tag.remove(WATER_TICKS);
            return;
        }
        var progress = ZenosDreamProgress.get(level);
        if (entity instanceof ServerPlayer && !progress.secondActivated()
                && level.getEntity(FiveEntity.DREAM_UUID) instanceof FiveEntity five && five.isAlive()
                && entity.position().distanceToSqr(FiveEntity.DREAM_POSITION.add(0, FiveEntity.PLATFORM_HEIGHT, 0))
                    <= ACTIVATION_RADIUS * ACTIVATION_RADIUS) progress.activateSecond();

        int remaining = tag.getInt(WATER_TICKS);
        if (remaining <= 0) {
            if (PollutionExposure.touchesPollutedWater(entity)) tag.putInt(WATER_TICKS, WATER_DELAY);
            return;
        }
        if (remaining > 1) {
            tag.putInt(WATER_TICKS, Math.min(remaining, WATER_DELAY) - 1);
            return;
        }
        Vec3 target = progress.arrival(); // Resolve on expiry, so a newly activated point takes effect immediately.
        var chunk = new ChunkPos(net.minecraft.core.BlockPos.containing(target));
        // Radius 2 reaches entity-ticking status even when no player is near the destination.
        level.getChunkSource().addRegionTicket(TicketType.POST_TELEPORT, chunk, 2, entity.getId());
        // Do not land on an absent entity platform while its original saved actor is still loading.
        if (progress.parkourCheckpoint() == 0 && progress.secondActivated() && ZenosDreamFive.ensure(level) == null) return;
        entity.stopRiding();
        if (entity.teleportTo(level, target.x, target.y, target.z, Set.of(), entity.getYRot(), entity.getXRot())
                && entity.position().distanceToSqr(target) < 1.0E-6) {
            entity.setDeltaMovement(Vec3.ZERO);
            entity.resetFallDistance();
            if (entity instanceof Mob mob) mob.getNavigation().stop();
            tag.remove(WATER_TICKS);
        }
    }
}
