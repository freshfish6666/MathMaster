package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.advancement.MathAdvancements;
import com.freshfish.mathmaster.event.MannequinJoint;
import com.freshfish.mathmaster.init.ModAttachments;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityInvulnerabilityCheckEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

@EventBusSubscriber(modid = MathMaster.MODID)
public final class CameraFlash {
    private static final int RANGE = 12;
    private static final int HUSK_IMMUNITY = 30 * 20;

    private CameraFlash() {}

    public static void fire(ServerPlayer player) {
        var level = player.serverLevel();
        Vec3 eye = player.getEyePosition();
        // The use packet updates yaw and pitch before the head pose catches up on the next player tick.
        Vec3 view = player.calculateViewVector(player.getXRot(), player.getYRot()).normalize();
        Vec3 lens = eye.add(view.scale(.65));
        level.sendParticles(ParticleTypes.FLASH, lens.x, lens.y, lens.z, 1, 0, 0, 0, 0);
        level.playSound(null, player, SoundEvents.TRIPWIRE_CLICK_ON, SoundSource.PLAYERS, .9F, 1.4F);
        level.playSound(null, player, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.PLAYERS, .55F, 1.85F);

        long now = level.getGameTime();
        for (var mob : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(RANGE))) {
            if (!mob.isAlive() || mob.distanceToSqr(player) > RANGE * RANGE
                    || mob.isInvisibleTo(player) || player.isAlliedTo(mob)) continue;
            if (mob instanceof CityHusk husk) {
                Long last = husk.getExistingDataOrNull(ModAttachments.CAMERA_FLASH_AT);
                if (husk.isScattered() || last != null && now - last < HUSK_IMMUNITY
                        || husk.homeCity() != null && !husk.inCity(player.blockPosition())) continue;
            } else if (!MannequinJoint.ordinaryEnemy(mob)) continue;
            if (!visible(player, eye, view, mob)) continue;

            mob.setData(ModAttachments.CAMERA_FLASH_AT, now);
            if (mob instanceof CityHusk husk) {
                CityHuskEncounter.assist(husk, player);
                if (husk.interruptForFlash(player)) {
                    MathAdvancements.award(player, "digital/flash");
                    level.playSound(null, husk, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.8F, .75F);
                    level.sendParticles(ParticleTypes.END_ROD, husk.getX(), husk.getEyeY(), husk.getZ(),
                            16, .45, .24, .45, .08);
                }
            }
            if (mob instanceof BlackWraith wraith) wraith.interruptForFlash(level);
            if (mob instanceof FittingMannequin mannequin) mannequin.interruptForFlash();
            mob.getNavigation().stop();
            mob.setDeltaMovement(Vec3.ZERO);
            mob.hasImpulse = true;
            sparks(level, mob);
        }
    }

    private static boolean visible(ServerPlayer player, Vec3 eye, Vec3 view, Mob mob) {
        var box = mob.getBoundingBox();
        var facing = new Vec3(mob.getX(), Mth.clamp(eye.y, box.minY, box.maxY), mob.getZ());
        return exposed(player, eye, view, facing) || exposed(player, eye, view, box.getCenter())
                || exposed(player, eye, view, mob.getEyePosition());
    }

    private static boolean exposed(ServerPlayer player, Vec3 eye, Vec3 view, Vec3 point) {
        Vec3 ray = point.subtract(eye);
        double forward = view.dot(ray);
        // cos²(45°) = 1/2. Use the same transparent windows as the mannequin's gaze.
        return forward > 0 && 2 * forward * forward + 1e-6 >= ray.lengthSqr()
                && FittingMannequinPursuit.clearSight(player, eye, point);
    }

    private static void sparks(ServerLevel level, Mob mob) {
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, mob.getX(), mob.getBoundingBox().maxY + .12,
                mob.getZ(), 5, .18, .07, .18, .025);
    }

    private static int duration(Mob mob) {
        if (mob instanceof CityHusk husk) {
            return husk.move() == CityHusk.Move.PRECISE_FLASH ? CityHusk.PRECISION_TICKS : CityHusk.FLASH_TICKS;
        }
        return mob instanceof FittingMannequin ? 6 * 20 : 3 * 20;
    }

    static boolean stunned(Mob mob) {
        Long start = mob.getExistingDataOrNull(ModAttachments.CAMERA_FLASH_AT);
        return start != null && mob.level().getGameTime() - start < duration(mob);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void holdStill(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof Mob mob) || !(mob.level() instanceof ServerLevel level)) return;
        Long start = mob.getExistingDataOrNull(ModAttachments.CAMERA_FLASH_AT);
        if (start == null) return;
        long age = level.getGameTime() - start;
        if (age >= duration(mob) || !mob.isAlive()) {
            if (mob instanceof CityHusk husk) husk.endFlash();
            if (!(mob instanceof CityHusk) || age >= HUSK_IMMUNITY) mob.removeData(ModAttachments.CAMERA_FLASH_AT);
            return;
        }
        // Several attacks run outside serverAiStep. Keep damage, effects and hurt timers ticking
        // while suspending movement and combat, without ever writing the mob's NoAI flag.
        event.setCanceled(true);
        mob.baseTick();
        mob.setDeltaMovement(Vec3.ZERO);
        if (age > 0 && age % 15 == 0 && mob.isAlive()) sparks(level, mob);
    }

    @SubscribeEvent
    public static void blockContact(EntityInvulnerabilityCheckEvent event) {
        // Slimes can deal contact damage from the player's own tick.
        var source = event.getSource();
        if (source.getDirectEntity() instanceof Mob mob && !mob.level().isClientSide()
                && (source.is(DamageTypes.MOB_ATTACK) || source.is(DamageTypes.MOB_ATTACK_NO_AGGRO))
                && stunned(mob)) event.setInvulnerable(true);
    }
}
