package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.advancement.MathAdvancements;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.windcharge.WindCharge;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MaceItem;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ExplosionKnockbackEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Vanilla keeps the last impulse for 40 ticks, even across landings. Only count the original jump. */
@EventBusSubscriber(modid = MathMaster.MODID)
final class SteveMimic {
    private static final Map<ServerPlayer, Launch> LAUNCHES = new WeakHashMap<>();

    private static final class Launch {
        final int chargeId;
        final int takeoffUntil;
        final double startY;
        boolean airborne;

        Launch(ServerPlayer player, WindCharge charge) {
            chargeId = charge.getId();
            takeoffUntil = player.tickCount + 10; // Allow the client's first movement packet to arrive.
            startY = player.getY();
        }

        boolean valid(ServerPlayer player) {
            return player.currentExplosionCause instanceof WindCharge charge && charge.getId() == chargeId
                    && charge.level() == player.level() && player.isAlive() && !player.isSpectator() && !player.isCreative()
                    && !player.isPassenger() && !player.isInWater() && !player.isInLava() && !player.onClimbable()
                    && !player.getAbilities().flying && !player.isFallFlying();
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void impulse(ExplosionKnockbackEvent event) {
        if (event.getAffectedEntity() instanceof ServerPlayer player
                && event.getExplosion().getDirectSourceEntity() instanceof WindCharge charge
                && charge.getOwner() == player && event.getKnockbackVelocity().y > 0
                && !player.isCreative() && !player.isSpectator() && !MathAdvancements.completed(player, "digital/mimic")) {
            LAUNCHES.put(player, new Launch(player, charge));
        }
    }

    @SubscribeEvent
    public static void track(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Launch launch = LAUNCHES.get(player);
        if (launch == null) return;
        if (!launch.valid(player) || (launch.airborne ? player.onGround() : player.tickCount > launch.takeoffUntil)) {
            LAUNCHES.remove(player);
        } else if (!player.onGround() && player.getY() > launch.startY) {
            launch.airborne = true;
        }
    }

    static void hit(ServerPlayer player) {
        Launch launch = LAUNCHES.get(player);
        if (launch != null && launch.airborne && launch.valid(player) && !player.onGround()
                && player.getMainHandItem().is(Items.MACE) && MaceItem.canSmashAttack(player)) {
            LAUNCHES.remove(player);
            MathAdvancements.award(player, "digital/mimic");
        }
    }
}
