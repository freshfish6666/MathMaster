package com.freshfish.mathmaster.axiom;

import com.freshfish.mathmaster.init.ModAttachments;
import com.freshfish.mathmaster.init.ModItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import top.theillusivec4.curios.api.CuriosApi;

/** Live accessory policy at successful activation; never rescales a running cooldown. */
public final class AlgebraRing {
    private AlgebraRing() {}
    public static boolean equipped(LivingEntity wearer) {
        return wearer != null && CuriosApi.getCuriosInventory(wearer).flatMap(h ->
                h.getStacksHandler("trinkets").map(slots -> {
                    var stacks = slots.getStacks();
                    for (int i = 0; i < stacks.getSlots(); i++)
                        if (h.isSlotActive("trinkets", i) && stacks.getStackInSlot(i).is(ModItems.ALGEBRA_RING.get())) return true;
                    return false;
                })).orElse(false);
    }
    public static boolean digitized(LivingEntity entity) {
        return entity.hasData(ModAttachments.ALGEBRA_DIGITIZATION)
                && entity.getData(ModAttachments.ALGEBRA_DIGITIZATION).active();
    }
    public static int fixedFee(Level level) {
        return fixedFee(level.dimension());
    }
    public static int fixedFee(net.minecraft.resources.ResourceKey<Level> dimension) {
        return Level.OVERWORLD.equals(dimension) ? 1 : Level.NETHER.equals(dimension) ? 2 : Level.END.equals(dimension) ? 3 : 0;
    }
    public static int reduceCooldown(boolean empowered, int ticks) {
        return empowered ? (int)Math.min(Integer.MAX_VALUE, ((long)Math.max(0, ticks) * 4 + 4) / 5) : ticks;
    }
    public static int cooldown(ServerPlayer player, int ticks) {
        return AxiomCooldownHandler.applyRingBypass(player, reduceCooldown(equipped(player), ticks));
    }
    public static int pollutionCost(ServerPlayer player, int original) { return original + (equipped(player) ? 1 : 0); }
}
