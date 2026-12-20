package com.freshfish.mathmaster.dimension;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.init.ModItems;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import top.theillusivec4.curios.api.CuriosApi;

@EventBusSubscriber(modid = MathMaster.MODID)
public final class CelestialDial {
    public static final int DORMANT = 0, SUN = 1, MOON = 2;

    private CelestialDial() {}

    public static int phase(Player player) {
        if (!(player.level() instanceof ServerLevel level) || !DigitalDimension.LEVEL.equals(level.dimension())
                || !CourtProgress.get(level).skyAwakened() || ZenithEvents.inProgress(level)) return DORMANT;
        return phase(DigitalMusicRegions.at(level, player.blockPosition()), level.getTimeOfDay(0));
    }

    /** The inventory model uses this rule with the client's synchronized area and sky clock. */
    public static int phase(DigitalMusicArea area, float timeOfDay) {
        if (area == null || area == DigitalMusicArea.CAVES) return DORMANT;
        boolean moon = CourtShow.followMoon(timeOfDay);
        if (area == DigitalMusicArea.SEA) moon = !moon;
        return moon ? MOON : SUN;
    }

    public static int equippedPhase(Player player) {
        if (!DigitalDimension.LEVEL.equals(player.level().dimension()) || !player.isAlive() || player.isSpectator()) {
            return DORMANT;
        }
        var inventory = CuriosApi.getCuriosInventory(player).orElse(null);
        if (inventory == null) return DORMANT;
        var slots = inventory.getStacksHandler("trinkets").orElse(null);
        if (slots == null) return DORMANT;
        var stacks = slots.getStacks();
        for (int i = 0; i < stacks.getSlots(); i++) {
            if (stacks.getStackInSlot(i).is(ModItems.CELESTIAL_DIAL.get()) && inventory.isSlotActive("trinkets", i)) {
                return phase(player);
            }
        }
        return DORMANT;
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void critical(CriticalHitEvent event) {
        Player player = event.getEntity();
        // NeoForge fires on both sides, before resetting the attack cooldown. Only the server rolls.
        if (player.level().isClientSide()) return;
        int phase = equippedPhase(player);
        if (event.isVanillaCritical()) {
            if (phase == SUN && event.isCriticalHit()) event.setDamageMultiplier(event.getDamageMultiplier() * 1.2F);
        } else if (phase == MOON && !event.isCriticalHit() && event.getTarget() instanceof LivingEntity
                && player.getAttackStrengthScale(.5F) > .9F && player.onGround() && !player.isSprinting()
                && !player.onClimbable() && !player.isInWater() && !player.hasEffect(MobEffects.BLINDNESS)
                && !player.isPassenger() && player.getRandom().nextInt(10) == 0) {
            event.setCriticalHit(true);
            event.setDamageMultiplier(1.5F);
        }
    }
}
