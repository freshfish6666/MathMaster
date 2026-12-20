package com.freshfish.mathmaster.entity;

import java.util.function.Predicate;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

/** Server-owned encounter recovery; unloaded time never grants healing or loads chunks. */
final class BossCombat {
    static final int RECOVERY_DELAY = 1200, RECOVERY_INTERVAL = 20;
    private static final String SAVE_KEY = "MathMasterBossCombat";
    private final int firstRecoveryTick;
    private int idleTicks;
    private boolean engaged;

    BossCombat() {
        this(RECOVERY_DELAY + RECOVERY_INTERVAL);
    }

    BossCombat(int firstRecoveryTick) {
        this.firstRecoveryTick = firstRecoveryTick;
    }

    static boolean valid(Mob boss, LivingEntity target, double radius) {
        return target instanceof Player player && player.isAlive() && !player.isRemoved()
                && player.level() == boss.level() && !player.isCreative() && !player.isSpectator()
                && boss.canAttack(player) && boss.distanceToSqr(player) <= radius * radius;
    }

    static Player randomTarget(Mob boss, double radius, Predicate<Player> condition) {
        var candidates = boss.level().players().stream()
                .filter(p -> valid(boss, p, radius) && condition.test(p)).toList();
        return candidates.isEmpty() ? null : candidates.get(boss.getRandom().nextInt(candidates.size()));
    }

    boolean engaged() { return engaged; }
    void damaged() { idleTicks = 0; engaged = true; }

    void tick(Mob boss, double radius) {
        if (!canRecover(boss)) return;
        boolean fighting = valid(boss, boss.getTarget(), radius);
        if (!fighting && boss.getTarget() != null) boss.setTarget(null);
        // Visible nearby participants count even while a skill temporarily owns movement/AI.
        if (!fighting) fighting = boss.level().players().stream()
                .anyMatch(p -> valid(boss, p, radius) && boss.hasLineOfSight(p));
        if (recoveryDue(fighting)) boss.heal(boss.getMaxHealth() * .01F);
    }

    void tickRecovery(Mob boss, boolean fighting, float ceiling) {
        if (!canRecover(boss) || !recoveryDue(fighting)) return;
        float remaining = ceiling - boss.getHealth();
        if (remaining <= 0F) return;
        boss.heal(Math.min(boss.getMaxHealth() * .01F, remaining));
        // The heal event can increase the requested amount.
        if (boss.getHealth() > ceiling) boss.setHealth(ceiling);
    }

    private boolean recoveryDue(boolean fighting) {
        if (fighting) {
            damaged();
            return false;
        }
        if (++idleTicks < firstRecoveryTick) return false;
        idleTicks = firstRecoveryTick - RECOVERY_INTERVAL;
        return true;
    }

    private static boolean canRecover(Mob boss) {
        return !boss.level().isClientSide && boss.isAlive() && !boss.isRemoved() && !boss.isNoAi();
    }

    void save(CompoundTag tag) {
        var state = new CompoundTag();
        state.putInt("IdleTicks", idleTicks);
        state.putBoolean("Engaged", engaged);
        tag.put(SAVE_KEY, state);
    }

    void load(CompoundTag tag) {
        var state = tag.getCompound(SAVE_KEY);
        idleTicks = Mth.clamp(state.getInt("IdleTicks"), 0, firstRecoveryTick - 1);
        engaged = state.getBoolean("Engaged");
    }
}
