package com.freshfish.mathmaster.event;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.axiom.PrismBeamSkill;
import com.freshfish.mathmaster.entity.FairySpiderTank;
import com.freshfish.mathmaster.entity.FairyValleyLetter;
import com.freshfish.mathmaster.entity.FairyValleyTank;
import com.freshfish.mathmaster.entity.FiveEntity;
import com.freshfish.mathmaster.entity.NineEntity;
import com.freshfish.mathmaster.init.ModItems;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import top.theillusivec4.curios.api.CuriosApi;

/** A fresh pose starts after each action. Looking around does not move the player's feet. */
@EventBusSubscriber(modid = MathMaster.MODID)
public final class MannequinJoint {
    private static final int STILL_TICKS = 60;
    private static final double RANGE_MULTIPLIER = .3;
    private static final Map<ServerPlayer, Pose> POSES = new WeakHashMap<>();

    private MannequinJoint() {}

    private static final class Pose {
        Vec3 feet;
        int ticks;
        int mask;

        Pose(ServerPlayer player) { feet = player.position(); }
    }

    static boolean tick(Player wearer, int mask) {
        if (!(wearer instanceof ServerPlayer player)) return false;
        if (!player.isAlive() || player.isRemoved() || player.isSpectator() || player.isUsingItem()
                || player.swinging && player.swingTime <= 0 || !equipped(player) || PrismBeamSkill.phase(player) != 0) {
            POSES.remove(player);
            return false;
        }
        Pose pose = POSES.computeIfAbsent(player, Pose::new);
        pose.mask = mask;
        // Use the same anchor throughout a pose so even slow cumulative movement resets it.
        if (pose.feet.distanceToSqr(player.position()) > 1.e-8) {
            pose.feet = player.position();
            pose.ticks = 0;
        } else if (pose.ticks < STILL_TICKS) {
            pose.ticks++;
        }
        return pose.ticks == STILL_TICKS;
    }

    private static boolean equipped(ServerPlayer player) {
        var inventory = CuriosApi.getCuriosInventory(player).orElse(null);
        if (inventory == null) return false;
        var slot = inventory.getStacksHandler("trinkets").orElse(null);
        if (slot == null) return false;
        var stacks = slot.getStacks();
        for (int i = 0; i < stacks.getSlots(); i++) {
            if (stacks.getStackInSlot(i).is(ModItems.MANNEQUIN_JOINT.get()) && inventory.isSlotActive("trinkets", i)) {
                return true;
            }
        }
        return false;
    }

    static void interrupt(Player wearer) {
        if (!(wearer instanceof ServerPlayer player)) return;
        Pose pose = POSES.remove(player);
        if (pose != null && pose.ticks == STILL_TICKS) {
            FlowEffectHandler.updateDefenses(player, pose.mask, false);
        }
    }

    @SubscribeEvent
    public static void damage(LivingDamageEvent.Post event) {
        // Let resistance apply to the first hit, even when absorption takes the entire remainder.
        if (event.getEntity() instanceof ServerPlayer player
                && (event.getNewDamage() > 0 || event.getReduction(DamageContainer.Reduction.ABSORPTION) > 0)) {
            interrupt(player);
        }
    }

    @SubscribeEvent public static void attack(AttackEntityEvent event) { interrupt(event.getEntity()); }
    @SubscribeEvent public static void item(PlayerInteractEvent.RightClickItem event) { interrupt(event.getEntity()); }
    @SubscribeEvent public static void block(PlayerInteractEvent.RightClickBlock event) { interrupt(event.getEntity()); }
    @SubscribeEvent public static void mine(PlayerInteractEvent.LeftClickBlock event) { interrupt(event.getEntity()); }
    @SubscribeEvent public static void interact(PlayerInteractEvent.EntityInteract event) { interrupt(event.getEntity()); }
    @SubscribeEvent public static void interactAt(PlayerInteractEvent.EntityInteractSpecific event) { interrupt(event.getEntity()); }
    @SubscribeEvent public static void use(LivingEntityUseItemEvent.Start event) {
        if (event.getEntity() instanceof ServerPlayer player) interrupt(player);
    }
    @SubscribeEvent public static void leave(PlayerEvent.PlayerLoggedOutEvent event) { interrupt(event.getEntity()); }
    @SubscribeEvent public static void travel(PlayerEvent.PlayerChangedDimensionEvent event) { interrupt(event.getEntity()); }

    private static boolean concealed(Player player) {
        if (!(player instanceof ServerPlayer server)) return false;
        Pose pose = POSES.get(server);
        return pose != null && pose.ticks == STILL_TICKS;
    }

    /** Vanilla targeting multiplies its own visibility and preserves its minimum detection range. */
    @SubscribeEvent
    public static void visibility(LivingEvent.LivingVisibilityEvent event) {
        if (event.getEntity() instanceof Player player && concealed(player)
                && event.getLookingEntity() instanceof Mob mob && mob.getTarget() != player && ordinaryEnemy(mob)) {
            event.modifyVisibility(RANGE_MULTIPLIER);
        }
    }

    /** Only used for new candidates in hostile AI that bypasses vanilla TargetingConditions. */
    public static boolean withinSight(Mob mob, Player player, double range) {
        if (concealed(player) && ordinaryEnemy(mob)) range *= RANGE_MULTIPLIER;
        return mob.distanceToSqr(player) <= range * range;
    }

    /** Project bosses use non-hostile entity categories and their own targeting logic. */
    public static boolean ordinaryEnemy(Mob mob) {
        if (mob.getType().is(Tags.EntityTypes.BOSSES) || mob instanceof FiveEntity) return false;
        if (mob instanceof FairyValleyTank tank) return tank.canAttackInValley();
        if (mob instanceof FairySpiderTank spider) return spider.darkLook();
        if (mob instanceof FairyValleyLetter letter) return letter.hostile();
        if (mob instanceof NineEntity) return mob.getTarget() != null;
        return mob instanceof Enemy || mob.getType().getCategory() == MobCategory.MONSTER;
    }
}
