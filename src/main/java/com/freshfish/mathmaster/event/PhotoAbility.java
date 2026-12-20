package com.freshfish.mathmaster.event;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.axiom.GeodesicSkill;
import com.freshfish.mathmaster.dimension.CourtAudience;
import com.freshfish.mathmaster.dimension.MirrorCurse;
import com.freshfish.mathmaster.entity.CityHuskFinale;
import com.freshfish.mathmaster.entity.FourSoulLock;
import com.freshfish.mathmaster.init.ModAttachments;
import com.freshfish.mathmaster.init.ModItems;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityInvulnerabilityCheckEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import top.theillusivec4.curios.api.CuriosApi;

/** Server authority for the Old Group Photo. The owner travels once, through vanilla movement packets. */
@EventBusSubscriber(modid = MathMaster.MODID)
public final class PhotoAbility {
    public static final int NORMAL = 0, RISING = 1, DASH = 2;
    private static final Map<ServerPlayer, Motion> ACTIVE = new WeakHashMap<>();

    private PhotoAbility() {}

    public interface Local {
        boolean mathmaster$photoDash();
    }

    public static boolean dashing(Player player) {
        if (player instanceof Local local) return local.mathmaster$photoDash();
        if (!(player instanceof ServerPlayer server)) return false;
        Motion motion = ACTIVE.get(server);
        return motion != null && motion.dash != null && motion.dash.active(now(player));
    }

    private static final class Motion {
        Jump jump;
        Dash dash;
        long protectedUntil;
        boolean spent;
        int pose;
    }

    private static final class Jump {
        final long start;
        final double floor, ordinary, allowance;
        double peak;
        boolean lifted, descending;

        Jump(ServerPlayer player) {
            start = now(player);
            floor = peak = player.getY();
            double speed = player.getDeltaMovement().y;
            ordinary = PhotoMotion.naturalHeight(speed, player.getGravity());
            allowance = PhotoMotion.extraHeight(speed, player.getGravity());
        }

        void observe(double y) {
            if (y < peak - 1.e-5) descending = true;
            if (!descending) peak = Math.max(peak, y);
        }
    }

    private record Dash(long start, Vec3 origin, Vec3 direction) {
        boolean active(long time) {
            return time >= start && time - start < PhotoMotion.DASH_TICKS;
        }
    }

    public static boolean equipped(Player player) {
        var inventory = CuriosApi.getCuriosInventory(player).orElse(null);
        if (inventory == null) return false;
        var trinkets = inventory.getStacksHandler("trinkets").orElse(null);
        if (trinkets == null) return false;
        var stacks = trinkets.getStacks();
        for (int i = 0; i < stacks.getSlots(); i++) {
            if (stacks.getStackInSlot(i).is(ModItems.OLD_GROUP_PHOTO.get()) && inventory.isSlotActive("trinkets", i)) {
                return true;
            }
        }
        return false;
    }

    public static boolean mobile(Player player) {
        return player.isAlive() && !player.isRemoved() && !player.isSpectator() && !player.isSleeping()
                && !player.isPassenger() && !player.getAbilities().flying && !player.isFallFlying()
                && !player.isInWater() && !player.isInLava() && !player.onClimbable()
                && !player.isAutoSpinAttack() && !player.hasEffect(MobEffects.LEVITATION);
    }

    private static boolean permitted(ServerPlayer player) {
        return mobile(player) && !FourSoulLock.controlled(player) && !MirrorCurse.locked(player)
                && !CourtAudience.watching(player) && !CityHuskFinale.watching(player)
                && !GeodesicSkill.isFlying(player) && equipped(player);
    }

    private static boolean grounded(ServerPlayer player) {
        return player.onGround() && PhotoMotion.supported(player);
    }

    private static long now(Player player) {
        return player.level().getGameTime();
    }

    public static int cooldown(Player player) {
        if (!player.hasData(ModAttachments.PHOTO_READY_AT)) return 0;
        return Math.clamp(player.getData(ModAttachments.PHOTO_READY_AT) - now(player), 0, PhotoMotion.COOLDOWN);
    }

    @SubscribeEvent
    public static void jump(LivingEvent.LivingJumpEvent event) {
        // handleMovePlayer calls jumpFromGround before accepting the first upward step.
        if (!(event.getEntity() instanceof ServerPlayer player) || !permitted(player) || !grounded(player)) return;
        var motion = ACTIVE.computeIfAbsent(player, p -> new Motion());
        if (motion.dash != null && motion.dash.active(now(player))) return;
        motion.jump = new Jump(player);
        motion.spent = false;
    }

    public static boolean requestLift(ServerPlayer player) {
        var motion = ACTIVE.get(player);
        if (motion == null || motion.jump == null || motion.dash != null || player.onGround() || !permitted(player)) return false;
        var jump = motion.jump;
        // Batched movement can arrive within one server tick. Require real ascent, not a client timer.
        if (jump.lifted || jump.descending || jump.peak <= jump.floor || now(player) - jump.start > 8) return false;
        jump.lifted = true;
        pose(player, motion, RISING);
        return true;
    }

    public static boolean requestDash(ServerPlayer player, float yaw) {
        if (!Float.isFinite(yaw) || cooldown(player) > 0 || !permitted(player)) return false;
        var motion = ACTIVE.computeIfAbsent(player, p -> new Motion());
        if (motion.spent && !grounded(player)) return false;
        long start = now(player);
        motion.spent = true;
        motion.dash = new Dash(start, player.position(), PhotoMotion.direction(yaw));
        motion.protectedUntil = start + PhotoMotion.DASH_TICKS;
        if (motion.jump != null) motion.jump.descending = true;
        player.setData(ModAttachments.PHOTO_READY_AT, start + PhotoMotion.COOLDOWN);
        pose(player, motion, DASH);
        return true;
    }

    /** Queued packets can finish all six moves before the server clock advances six times. */
    public static void endDash(ServerPlayer player) {
        Motion motion = ACTIVE.get(player);
        if (motion == null || motion.dash == null) return;
        motion.dash = null;
        pose(player, motion, NORMAL);
    }

    /** Reject prediction through a closed wall, a changed heading or a vertical displacement. */
    public static boolean validateDash(ServerPlayer player, Vec3 destination) {
        var motion = ACTIVE.get(player);
        if (motion == null || motion.dash == null || !motion.dash.active(now(player))) return true;
        if (!Double.isFinite(destination.lengthSqr())) return true; // vanilla invalid-packet handling
        Dash dash = motion.dash;
        Vec3 current = player.position();
        Vec3 step = destination.subtract(current);
        double progress = current.subtract(dash.origin).dot(dash.direction);
        double forward = step.dot(dash.direction);
        // The previous vanilla position may be up to 2e-4 blocks out of date. A positive Y delta,
        // however small, would let vanilla reset the fall distance.
        double tolerance = progress == 0 ? 2.1e-4 : 1.e-5;
        if (permitted(player) && destination.y == dash.origin.y && step.y == 0 && forward >= -tolerance
                && forward <= 1 + tolerance && progress + forward <= PhotoMotion.DASH_TICKS + 2.1e-4
                && step.distanceToSqr(dash.direction.scale(forward)) <= tolerance * tolerance
                && PhotoMotion.sweep(player, step).distanceToSqr(step) < 1.e-10) return true;
        motion.protectedUntil = 0;
        endDash(player);
        return false;
    }

    /** Only sample the accepted path, including multiple movement packets in a single server tick. */
    public static void moved(ServerPlayer player) {
        Motion motion = ACTIVE.get(player);
        if (motion != null && motion.jump != null) motion.jump.observe(player.getY());
    }

    private static void pose(ServerPlayer player, Motion motion, int pose) {
        if (motion.pose == pose) return;
        motion.pose = pose;
        if (pose == NORMAL) player.removeData(ModAttachments.PHOTO_POSE);
        else player.setData(ModAttachments.PHOTO_POSE, pose);
    }

    public static void tick(ServerPlayer player) {
        if (player.hasData(ModAttachments.PHOTO_READY_AT) && cooldown(player) == 0) {
            player.removeData(ModAttachments.PHOTO_READY_AT);
        }
        Motion motion = ACTIVE.get(player);
        if (motion == null) return;
        if (!player.isAlive() || player.isRemoved()) {
            clear(player);
            return;
        }
        long time = now(player);
        if (time < motion.protectedUntil && !permitted(player)) motion.protectedUntil = 0;
        if (motion.dash != null && time >= motion.protectedUntil) endDash(player);
        if (motion.dash != null) return;
        if (grounded(player)) {
            motion.spent = false;
            motion.jump = null;
            pose(player, motion, NORMAL);
            if (time >= motion.protectedUntil) ACTIVE.remove(player);
            return;
        }
        Jump jump = motion.jump;
        if (jump != null) {
            if (!mobile(player) || !jump.lifted && time - jump.start > 8) {
                motion.jump = null;
            } else if (!jump.descending && jump.lifted && time - jump.start <= 32 && permitted(player)) {
                return;
            }
        }
        pose(player, motion, NORMAL);
        if (!motion.spent && motion.jump == null && time >= motion.protectedUntil) ACTIVE.remove(player);
    }

    @SubscribeEvent
    public static void dodge(EntityInvulnerabilityCheckEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        var motion = ACTIVE.get(player);
        if (motion != null && now(player) < motion.protectedUntil && permitted(player)) {
            event.setInvulnerable(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void landing(LivingFallEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Motion motion = ACTIVE.get(player);
        if (motion == null || motion.jump == null || !motion.jump.lifted) return;
        Jump jump = motion.jump;
        motion.jump = null;
        // Only the extra rise of this jump. Keep the raw distance for maces, and let SolarGravity
        // scale the remaining fall at NORMAL priority. Never clear a fall by dashing off a cliff.
        double extra = Math.clamp(jump.peak - jump.floor - jump.ordinary, 0.0, jump.allowance);
        event.setDistance((float)Math.max(0, event.getDistance() - extra));
    }

    @SubscribeEvent
    public static void leave(EntityLeaveLevelEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) clear(player);
    }

    private static void clear(ServerPlayer player) {
        if (ACTIVE.remove(player) != null && player.hasData(ModAttachments.PHOTO_POSE)) player.removeData(ModAttachments.PHOTO_POSE);
    }
}
