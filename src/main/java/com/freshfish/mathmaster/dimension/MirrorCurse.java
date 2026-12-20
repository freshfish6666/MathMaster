package com.freshfish.mathmaster.dimension;

import static com.freshfish.mathmaster.dimension.MirrorClock.LOCK;
import static com.freshfish.mathmaster.dimension.MirrorClock.RELEASE;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.axiom.GeodesicSkill;
import com.freshfish.mathmaster.axiom.PrismBeamSkill;
import com.freshfish.mathmaster.axiom.ReturnSkill;
import com.freshfish.mathmaster.entity.FourSoulLock;
import com.freshfish.mathmaster.init.ModEntities;
import com.freshfish.mathmaster.network.MirrorPayload;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionKnockbackEvent;

/** A mirror captures its audience once. Death, reconnect and late arrival never reapply a partial lock. */
@EventBusSubscriber(modid = MathMaster.MODID)
public final class MirrorCurse {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "moon_mirror");
    private static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, ID);
    private static final Map<ServerPlayer, Exposure> ACTIVE = new WeakHashMap<>();

    private static final class Exposure {
        final ServerLevel level;
        final long start;
        long since;
        long lastTick;
        Vec3 feet;

        Exposure(ServerLevel level, long start) {
            this.level = level;
            this.start = since = start;
            lastTick = start - 1;
        }

        long now() { return Math.max(level.getGameTime(), lastTick); }

        boolean present(ServerPlayer player) {
            // Do not pull a player back when a command, portal or external effect moves them.
            return ready(level, player) && (feet == null || feet.distanceToSqr(player.position()) < .0001);
        }
    }

    private MirrorCurse() {}

    private static boolean ready(ServerLevel level, ServerPlayer player) {
        return level.getDifficulty() != Difficulty.PEACEFUL && ZenithEvents.eligible(level, player, MirrorPayload.TYPE)
                && !player.isCreative() && !player.isInvulnerable() && !player.getAbilities().invulnerable
                && !player.getAbilities().flying && !player.isFallFlying() && !player.isPassenger()
                && !player.isVehicle() && !player.isRemoved() && !FourSoulLock.controlled(player);
    }

    public static long since(ServerPlayer player) {
        Exposure state = ACTIVE.get(player);
        return state == null ? -1 : state.since;
    }

    public static int age(ServerPlayer player) {
        Exposure state = ACTIVE.get(player);
        return state == null ? -1 : MirrorClock.age(state.now(), state.start, state.since);
    }

    public static boolean locked(ServerPlayer player) {
        int age = age(player);
        return age >= LOCK && age < RELEASE;
    }

    static void tick(ServerLevel level, List<ServerPlayer> players, long now, long start) {
        if (now == start) {
            for (var player : players) {
                if (ready(level, player) && ZenithEvents.exposed(level, player)) {
                    ACTIVE.putIfAbsent(player, new Exposure(level, start));
                }
            }
        }
        // Damage can synchronously kill a participant and remove their session.
        for (var player : List.copyOf(ACTIVE.keySet())) {
            var state = ACTIVE.get(player);
            if (state == null || state.level != level || state.lastTick >= now) continue;
            if (state.start != start || !players.contains(player) || !state.present(player)) {
                end(player, true);
                continue;
            }
            state.lastTick = now;
            int age = MirrorClock.age(now, start, state.since);
            if (age == RELEASE) {
                if (state.feet != null) leaveMannequin(player, state);
                reset(player, state);
            } else if (age >= LOCK) {
                if (state.feet == null) freeze(player, state);
                player.setDeltaMovement(Vec3.ZERO);
                player.resetFallDistance();
                if ((age - LOCK) % 20 == 0) {
                    var type = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DAMAGE);
                    player.hurt(new DamageSource(type), 10);
                }
            } else {
                speed(player, age);
            }
        }
    }

    private static void speed(ServerPlayer player, int age) {
        var speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        double amount = MirrorClock.speed(age) - 1;
        var old = speed.getModifier(ID);
        if (amount == 0) {
            if (old != null) speed.removeModifier(ID);
        } else if (old == null || old.amount() != amount) {
            speed.addOrUpdateTransientModifier(new AttributeModifier(ID, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    private static void freeze(ServerPlayer player, Exposure state) {
        GeodesicSkill.cancel(player);
        PrismBeamSkill.cancel(player);
        ReturnSkill.cancel(player);
        player.stopUsingItem();
        if (player.containerMenu != player.inventoryMenu) player.closeContainer();
        player.setSprinting(false);
        player.setShiftKeyDown(false);
        player.setJumping(false);
        player.xxa = player.zza = 0;
        speed(player, LOCK);
        state.feet = player.position();
        // One authoritative alignment. The packet listener holds subsequent movement and rotation.
        player.connection.teleport(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
    }

    private static void leaveMannequin(ServerPlayer player, Exposure state) {
        var level = state.level;
        var doll = ModEntities.FITTING_MANNEQUIN.get().create(level);
        if (doll == null) return;
        var pos = state.feet;
        doll.moveTo(pos.x, pos.y, pos.z, player.getYRot(), 0);
        doll.yHeadRot = doll.yBodyRot = player.getYRot();
        EventHooks.finalizeMobSpawn(doll, level, level.getCurrentDifficultyAt(doll.blockPosition()), MobSpawnType.EVENT, null);
        if (doll.isSpawnCancelled() || doll.isRemoved() || !doll.prepareReflection() || !level.addFreshEntity(doll)) {
            doll.discard();
        }
    }

    /** A reset exactly ten seconds after opening leaves a full lock ending on the final sky tick. */
    static void finish(ServerLevel level, long now, long start) {
        for (var player : List.copyOf(ACTIVE.keySet())) {
            var state = ACTIVE.get(player);
            if (state != null && state.level == level && state.start == start && state.feet != null
                    && now - state.since == RELEASE && state.present(player)) {
                leaveMannequin(player, state);
                state.feet = null;
            }
        }
    }

    static void stop(ServerLevel level) {
        for (var player : List.copyOf(ACTIVE.keySet())) {
            if (ACTIVE.get(player).level == level) end(player, false);
        }
    }

    private static void end(ServerPlayer player, boolean notify) {
        var state = ACTIVE.remove(player);
        if (state == null) return;
        speed(player, -1);
        if (notify && player.level() == state.level) ZenithEvents.syncMirror(player, state.start);
    }

    private static void reset(ServerPlayer player, Exposure state) {
        state.since = state.now();
        state.feet = null;
        speed(player, 0);
        ZenithEvents.syncMirror(player, state.start);
    }

    private static boolean wake(ServerPlayer player) {
        int age = age(player);
        if (age < 0 || age >= LOCK) return false;
        if (age > 0) reset(player, ACTIVE.get(player));
        return true;
    }

    @SubscribeEvent
    public static void hurt(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && (event.getNewDamage() > 0
                || event.getReduction(DamageContainer.Reduction.ABSORPTION) > 0)) wake(player);
    }

    @SubscribeEvent
    public static void eat(LivingEntityUseItemEvent.Finish event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getItem().is(Items.ENCHANTED_GOLDEN_APPLE)) wake(player);
    }

    @SubscribeEvent
    public static void assist(PlayerInteractEvent.EntityInteract event) {
        if (event.getEntity() instanceof ServerPlayer helper && event.getTarget() instanceof ServerPlayer player
                && helper != player && helper.isAlive() && !helper.isSpectator() && !locked(helper)
                && helper.level() == player.level() && helper.distanceToSqr(player) <= 9
                && helper.hasLineOfSight(player) && wake(player)) {
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void knockback(LivingKnockBackEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && locked(player)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void explosion(ExplosionKnockbackEvent event) {
        if (event.getAffectedEntity() instanceof ServerPlayer player && locked(player)) event.setKnockbackVelocity(Vec3.ZERO);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void use(LivingEntityUseItemEvent.Start event) {
        if (event.getEntity() instanceof ServerPlayer player && locked(player)) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void attack(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && locked(player)) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void breakBlock(BlockEvent.BreakEvent event) {
        if (event.getPlayer() instanceof ServerPlayer player && locked(player)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) end(player, false);
    }

    @SubscribeEvent
    public static void changeLevel(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) end(player, false);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void death(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) end(player, true);
    }
}
