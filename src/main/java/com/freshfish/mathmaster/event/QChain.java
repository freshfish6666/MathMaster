package com.freshfish.mathmaster.event;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.axiom.GeodesicSkill;
import com.freshfish.mathmaster.dimension.CourtAudience;
import com.freshfish.mathmaster.dimension.MirrorCurse;
import com.freshfish.mathmaster.entity.CityHuskFinale;
import com.freshfish.mathmaster.entity.FourSoulLock;
import com.freshfish.mathmaster.init.ModItems;
import com.freshfish.mathmaster.network.QChainPayload;
import com.freshfish.mathmaster.network.QChainPayload.Phase;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Server-owned, short lived pulls. No position, velocity or target is accepted from the use key. */
@EventBusSubscriber(modid = MathMaster.MODID)
public final class QChain {
    public static final int RANGE = 20;
    private static final Map<ServerPlayer, QChain> ACTIVE = new HashMap<>();
    private static final int COOLDOWN = 60;
    private static final int MAX_PULL_TICKS = 20;
    private static final double SPEED = 1.24;
    private final ServerLevel level;
    private final InteractionHand hand;
    private final ItemStack stack;
    private final QChainAnchor anchor;
    private final long start;
    private final int flight;
    private boolean latched;

    private QChain(ServerPlayer player, InteractionHand hand) {
        this.level = player.serverLevel();
        this.hand = hand;
        this.stack = player.getItemInHand(hand);
        this.anchor = QChainAnchor.aim(player);
        this.start = level.getGameTime();
        this.flight = Math.max(1, Mth.ceil(anchor.point().distanceTo(player.getEyePosition()) / 3));
    }

    private static boolean allowed(ServerPlayer player) {
        return player.isAlive() && !player.isRemoved() && !player.isSpectator() && !player.hasDisconnected()
                && !player.isSleeping() && !player.isPassenger() && !player.isChangingDimension()
                && !FourSoulLock.controlled(player) && !MirrorCurse.locked(player) && !CourtAudience.watching(player)
                && !CityHuskFinale.watching(player) && !GeodesicSkill.isFlying(player) && !PhotoAbility.dashing(player);
    }

    public static boolean cast(ServerPlayer player, InteractionHand hand) {
        if (ACTIVE.containsKey(player) || !allowed(player) || !player.getItemInHand(hand).is(ModItems.Q_CHAIN.get())
                || player.getCooldowns().isOnCooldown(ModItems.Q_CHAIN.get())) return false;
        var chain = new QChain(player, hand);
        ACTIVE.put(player, chain);
        chain.broadcast(player, Phase.CAST);
        chain.level.playSound(null, player, SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, .8F, 1.55F);
        player.awardStat(Stats.ITEM_USED.get(chain.stack.getItem()));
        return true;
    }

    public static void release(ServerPlayer player, long start) {
        var chain = ACTIVE.get(player);
        if (chain != null && chain.start == start) end(player);
    }

    private static void end(ServerPlayer player) {
        var chain = ACTIVE.remove(player);
        if (chain != null) chain.broadcast(player, Phase.REEL);
    }

    @SubscribeEvent
    public static void afterTick(ServerTickEvent.Post event) {
        if (ACTIVE.isEmpty()) return;
        for (var player : List.copyOf(ACTIVE.keySet())) tick(player);
    }

    public static void tick(ServerPlayer player) {
        var chain = ACTIVE.get(player);
        if (chain != null && !chain.advance(player)) end(player);
    }

    private boolean advance(ServerPlayer player) {
        long age = level.getGameTime() - start;
        // The final point of durability can break the item on contact. Finish that last pull.
        if (level != player.level() || !allowed(player) || age < 0 || age >= flight + MAX_PULL_TICKS
                || !(latched && stack.isEmpty()) && player.getItemInHand(hand) != stack) return false;
        if (age < flight) return true;
        if (!anchor.connected(player)) {
            if (latched && (anchor.pullSelf() || anchor.target().isAlive() && anchor.target().level() == level)) {
                impulse(anchor.moving(player), Vec3.ZERO);
            }
            return false;
        }
        var moving = anchor.moving(player);
        Vec3 gap = anchor.remaining(player);
        double distance = gap.length();
        if (distance < .22) {
            if (latched) impulse(moving, Vec3.ZERO);
            return false;
        }
        Vec3 step = gap.scale(Math.min(.72, SPEED / distance));
        var box = moving.getBoundingBox();
        var swept = box.expandTowards(step);
        if (!level.getWorldBorder().isWithinBounds(swept) || !QChainAnchor.loaded(level, swept)) return false;
        // Sweep the whole body, not just the line. Vanilla still resolves the actual movement.
        var allowed = Entity.collideBoundingBox(moving, step, box, level, List.of());
        if (allowed.distanceToSqr(step) > 1e-6) {
            if (latched) impulse(moving, Vec3.ZERO);
            return false;
        }
        if (!latched) {
            if (player.getCooldowns().isOnCooldown(ModItems.Q_CHAIN.get()) || stack.isEmpty()) return false;
            latched = true;
            stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
            player.getCooldowns().addCooldown(ModItems.Q_CHAIN.get(), COOLDOWN);
            Vec3 point = anchor.point();
            level.playSound(null, point.x, point.y, point.z, SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 1, .72F);
            broadcast(player, Phase.LATCH);
        }
        impulse(moving, step);
        return true;
    }

    private static void impulse(Entity entity, Vec3 velocity) {
        entity.setDeltaMovement(velocity);
        entity.hasImpulse = true;
        entity.hurtMarked = true;
    }

    private QChainPayload packet(ServerPlayer player, Phase phase) {
        int target = anchor.target() == null ? -1 : anchor.target().getId();
        return new QChainPayload(player.getId(), target, anchor.offset(), start, flight,
                hand == InteractionHand.OFF_HAND, phase);
    }

    private void broadcast(ServerPlayer player, Phase phase) {
        var packet = packet(player, phase);
        for (var viewer : level.players()) {
            if (viewer.distanceToSqr(player) < 64 * 64) packet.send(viewer);
        }
    }

    @SubscribeEvent
    public static void tracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof ServerPlayer player) {
            var chain = ACTIVE.get(player);
            if (chain != null) chain.packet(player, chain.latched ? Phase.LATCH : Phase.CAST).send(viewer);
        }
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) end(player);
    }

    @SubscribeEvent
    public static void changedLevel(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) end(player);
    }

    @SubscribeEvent
    public static void death(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) end(player);
    }
}
