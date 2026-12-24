package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.advancement.MathAdvancements;
import com.freshfish.mathmaster.axiom.GeodesicSkill;
import com.freshfish.mathmaster.axiom.PrismBeamSkill;
import com.freshfish.mathmaster.axiom.ReturnSkill;
import com.freshfish.mathmaster.network.FourSoulStatePayload;
import com.freshfish.mathmaster.network.FourClawControlPayload;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Temporary server-side control of the real player; the soul has no hitbox. */
@EventBusSubscriber(modid = MathMaster.MODID)
public final class FourSoulLock {
    private static final int DURATION = 60;
    private static final Map<ServerPlayer, Session> SESSIONS = new WeakHashMap<>();
    private record Hold(FourEntity owner, boolean stagger) {}
    private static final Map<ServerPlayer, Hold> GRIPS = new WeakHashMap<>();

    private static final class Session {
        final FourEntity owner;
        final ServerLevel level;
        final Vec3 origin;
        final Vec3 offset;
        final float yaw;
        long expires;
        boolean extendable;
        boolean extended;

        Session(ServerPlayer player, FourEntity owner, Vec3 outward) {
            this.owner = owner;
            level = player.serverLevel();
            origin = player.position();
            offset = outward.scale(2.8).add(0, .5, 0);
            yaw = player.getYRot();
            expires = level.getGameTime() + DURATION;
        }
    }

    private FourSoulLock() {}

    public static boolean active(ServerPlayer player) {
        Session state = SESSIONS.get(player);
        return state != null && valid(player, state) && state.expires > state.level.getGameTime();
    }

    public static boolean controlled(ServerPlayer player) { return active(player) || gripped(player); }

    public static boolean gripped(ServerPlayer player) {
        Hold hold = GRIPS.get(player);
        if (hold == null) return false;
        FourEntity owner = hold.owner();
        return player.isAlive() && !player.isRemoved() && owner.level() == player.level()
                && !player.isSpectator() && !player.isCreative() && !owner.isRemoved()
                && (hold.stagger() ? owner.isArmedForm() && owner.canPursue() : owner.canDuel());
    }

    static boolean grip(ServerPlayer player, FourEntity owner) {
        return hold(player, owner, false);
    }

    static boolean stagger(ServerPlayer player, FourEntity owner) {
        return hold(player, owner, true);
    }

    private static boolean hold(ServerPlayer player, FourEntity owner, boolean stagger) {
        if (controlled(player)) return false;
        suppressInput(player);
        GRIPS.put(player, new Hold(owner, stagger));
        return true;
    }

    static void syncGrip(ServerPlayer player, FourEntity owner, boolean recenter) {
        var direction = owner.getBoundingBox().getCenter().subtract(player.getEyePosition());
        float yaw = (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(direction.y, direction.horizontalDistance()));
        PacketDistributor.sendToPlayer(player, new FourClawControlPayload(player.position(), true, recenter, yaw, pitch));
    }

    static void releaseGrip(ServerPlayer player, FourEntity owner, Vec3 velocity) {
        Hold hold = GRIPS.get(player);
        if (hold == null || hold.owner() != owner) return;
        GRIPS.remove(player);
        if (!player.isAlive() || player.isRemoved() || player.level() != owner.level()) return;
        player.setDeltaMovement(velocity);
        player.resetFallDistance();
        player.hurtMarked = true;
        player.teleportTo(player.getX(), player.getY(), player.getZ());
        player.connection.send(new ClientboundSetEntityMotionPacket(player));
        PacketDistributor.sendToPlayer(player, new FourClawControlPayload(player.position(), false, false, 0, 0));
    }

    private static boolean valid(ServerPlayer player, Session state) {
        return player.isAlive() && !player.isRemoved() && player.serverLevel() == state.level
                && !player.isSpectator() && !player.isCreative()
                && state.owner.isAlive() && state.owner.level() == state.level;
    }

    static boolean belongsTo(ServerPlayer player, FourEntity owner) {
        Session state = SESSIONS.get(player);
        return state != null && state.owner == owner && active(player);
    }

    static boolean canExtend(ServerPlayer player, FourEntity owner, int delay) {
        Session state = SESSIONS.get(player);
        return belongsTo(player, owner) && state.extendable && !state.extended
                && state.expires - state.level.getGameTime() > delay;
    }

    static boolean separate(ServerPlayer player, FourEntity owner, Vec3 outward, boolean repeat) {
        if (repeat) {
            if (!canExtend(player, owner, 0)) return false;
            Session state = SESSIONS.get(player);
            state.extended = true;
            state.expires = state.level.getGameTime() + DURATION;
            broadcast(player, state, FourSoulStatePayload.EXTEND, DURATION);
        } else {
            if (controlled(player)) return false;
            suppressInput(player);
            Session state = new Session(player, owner, outward);
            SESSIONS.put(player, state);
            broadcast(player, state, FourSoulStatePayload.SEPARATE, DURATION);
        }
        return true;
    }

    private static void suppressInput(ServerPlayer player) {
        GeodesicSkill.cancel(player);
        ReturnSkill.cancel(player);
        PrismBeamSkill.release(player);
        if (player.isPassenger()) player.stopRiding();
        player.stopUsingItem();
        player.setSprinting(false);
        player.setShiftKeyDown(false);
        player.setJumping(false);
        player.xxa = 0;
        player.zza = 0;
    }

    static void allowExtension(ServerPlayer player, FourEntity owner) {
        if (belongsTo(player, owner)) SESSIONS.get(player).extendable = true;
    }

    static void releaseOnKick(ServerPlayer player, FourEntity owner) {
        if (belongsTo(player, owner)) release(player, true);
    }

    private static void release(ServerPlayer player, boolean completed) {
        Session state = SESSIONS.remove(player);
        if (state == null || !player.isAlive() || player.isRemoved() || player.serverLevel() != state.level) return;
        if (!player.isSpectator() && !player.isCreative()) {
            // Align the client with the server-simulated body while preserving the kick impulse.
            player.teleportTo(player.getX(), player.getY(), player.getZ());
            player.connection.send(new ClientboundSetEntityMotionPacket(player));
        }
        // A mode change also ends the effect for observers. Losing the caster is not a completed return.
        broadcast(player, state, FourSoulStatePayload.RETURN, 0);
        if (completed && valid(player, state) && state.owner.hallChallenge().challenged()) {
            MathAdvancements.award(player, "end/soul");
        }
    }

    static void releaseSouls(FourEntity owner) {
        for (var entry : List.copyOf(SESSIONS.entrySet())) {
            if (entry.getValue().owner == owner) release(entry.getKey(), false);
        }
    }

    private static void broadcast(ServerPlayer player, Session state, byte action, int ticks) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, payload(player, state, action, ticks));
    }

    private static FourSoulStatePayload payload(ServerPlayer player, Session state, byte action, int ticks) {
        return new FourSoulStatePayload(player.getId(), action, ticks, state.origin, state.offset, state.yaw);
    }

    @SubscribeEvent
    public static void beforePlayerTick(PlayerTickEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (SESSIONS.containsKey(player) && !active(player)) release(player, true);
        Hold hold = GRIPS.get(player);
        if (hold != null && !gripped(player)) releaseGrip(player, hold.owner(), Vec3.ZERO);
    }

    @SubscribeEvent
    public static void tracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof ServerPlayer target
                && active(target)) {
            Session state = SESSIONS.get(target);
            PacketDistributor.sendToPlayer(viewer, payload(target, state, FourSoulStatePayload.SEPARATE,
                    (int) (state.expires - state.level.getGameTime())));
        }
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        SESSIONS.remove(event.getEntity());
        GRIPS.remove(event.getEntity());
    }

    @SubscribeEvent
    public static void dimensionChanged(PlayerEvent.PlayerChangedDimensionEvent event) {
        SESSIONS.remove(event.getEntity());
        GRIPS.remove(event.getEntity());
    }
}
