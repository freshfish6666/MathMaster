package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.init.ModEntities;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Second-phase sustained pool skill; owns only the four balls still orbiting the Boss. */
public final class AlgebraCondemnedOrbitFireballs {
    public static final int COUNT = 4, WAIT_TICKS = 200, SHOT_INTERVAL = 100, COOLDOWN = 1000;
    public static final double RADIUS = 3, HEIGHT = 2.15, ANGULAR_SPEED = Math.PI * 2 / 100;
    private final AlgebraCondemnedEntity boss;
    private final List<AlgebraOrbitFireballEntity> held = new ArrayList<>();
    private Player target;
    private int elapsed, nextShot, cooldown;
    private long startTime;

    AlgebraCondemnedOrbitFireballs(AlgebraCondemnedEntity boss) { this.boss = boss; }

    public static Vec3 orbitCenter(Vec3 bossFeet, double age, int slot) {
        double angle = age * ANGULAR_SPEED + slot * Math.PI / 2;
        return bossFeet.add(Math.cos(angle) * RADIUS, HEIGHT, Math.sin(angle) * RADIUS);
    }

    private boolean valid(Player player) {
        return BossCombat.valid(boss, player, AlgebraCondemnedEntity.SKILL_TARGET_RADIUS);
    }

    boolean start(Player player) {
        if (!(boss.level() instanceof ServerLevel level) || cooldown > 0 || isActive()
                || !boss.isSecondPhase() || !boss.isAlive() || boss.isNoAi() || boss.isPassenger()
                || !boss.isNoGravity() || boss.isRoaring() || boss.isRestingAfterCharge() || !valid(player)) return false;
        cancel();
        long start = level.getGameTime();
        List<AlgebraOrbitFireballEntity> created = new ArrayList<>();
        for (int slot = 0; slot < COUNT; slot++) {
            var ball = ModEntities.ALGEBRA_ORBIT_FIREBALL.get().create(level);
            if (ball == null) { created.forEach(AlgebraOrbitFireballEntity::discard); cooldown = 20; return false; }
            ball.beginOrbit(boss, slot, start);
            created.add(ball);
            if (!ball.loadedAndInside(ball.getBoundingBox()) || !level.addFreshEntity(ball)) {
                created.forEach(AlgebraOrbitFireballEntity::discard);
                cooldown = 20;
                return false;
            }
        }
        // Commit all four before checking contact: a cancelled join cannot leave a partial attack.
        held.addAll(created);
        target = player; elapsed = 0; nextShot = WAIT_TICKS; startTime = start; cooldown = COOLDOWN;
        AlgebraCondemnedAudio.Cue.ORBIT_SUMMON.play(boss);
        updateOrbit();
        return true;
    }

    public boolean isActive() { return held.stream().anyMatch(ball -> !ball.isRemoved() && !ball.isFlying()); }

    void tick() {
        if (cooldown > 0) cooldown--;
        if (!boss.isAlive() || boss.isNoAi() || boss.isPassenger() || !boss.isNoGravity()) { cancel(); return; }
        held.removeIf(ball -> ball.isRemoved() || ball.isFlying());
        if (held.isEmpty()) {
            target = null;
            if (cooldown == 0 && boss.isSecondPhase() && !boss.isRoaring() && !boss.isRestingAfterCharge()) {
                Player player = boss.pickAttackTarget(p -> true);
                if (player != null) start(player);
            }
            return;
        }
        if (!valid(target)) {
            target = boss.pickAttackTarget(p -> true);
            if (target == null) { cancel(); return; }
        }
        elapsed++;
        // Boss travel has already run, so collision follows the same current body center as rendering.
        updateOrbit();
        held.removeIf(AlgebraOrbitFireballEntity::isRemoved);
        if (!held.isEmpty() && elapsed >= nextShot) {
            // Each emitted ball is a new attack; it never redirects one already in flight.
            Player shotTarget = boss.pickAttackTarget(p -> true);
            if (shotTarget == null) { cancel(); return; }
            var ball = held.removeFirst();
            if (!ball.launchAt(shotTarget)) ball.discard();
            nextShot = elapsed + SHOT_INTERVAL;
        }
        if (held.isEmpty()) target = null;
    }

    private void updateOrbit() {
        for (var ball : held) if (!ball.isRemoved())
            ball.orbitTo(orbitCenter(boss.position(), boss.level().getGameTime() - startTime, ball.orbitSlot()));
    }

    void cancel() {
        held.forEach(ball -> { if (!ball.isFlying()) ball.discard(); });
        held.clear(); target = null; elapsed = 0; nextShot = 0;
    }

    void resetAfterLoad() { cancel(); cooldown = 0; startTime = 0; }
}
