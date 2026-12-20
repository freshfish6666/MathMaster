package com.freshfish.mathmaster.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Third-phase ordinary action: a stationary, counterable three-second spherical blast. */
public final class AlgebraCondemnedSentenceServed {
    public static final int WINDUP_TICKS = 60, COOLDOWN = 1000;
    public static final double RADIUS = 10;
    private final AlgebraCondemnedEntity boss;
    private int elapsed, cooldown;
    private Vec3 origin;

    AlgebraCondemnedSentenceServed(AlgebraCondemnedEntity boss) { this.boss = boss; }

    public static boolean contains(Vec3 center, AABB box) {
        double dx = Math.max(box.minX-center.x, Math.max(0, center.x-box.maxX));
        double dy = Math.max(box.minY-center.y, Math.max(0, center.y-box.maxY));
        double dz = Math.max(box.minZ-center.z, Math.max(0, center.z-box.maxZ));
        return dx*dx+dy*dy+dz*dz <= RADIUS*RADIUS+1e-9;
    }

    boolean start(Player target) {
        if (!(boss.level() instanceof ServerLevel) || cooldown>0 || !boss.isThirdPhase()
                || !boss.canFlyNormally() || target==null || !target.isAlive() || target.level()!=boss.level()
                || target.isCreative() || target.isSpectator() || !boss.canAttack(target)
                || !contains(boss.sentenceCenter(), target.getBoundingBox())) return false;
        origin = boss.position(); elapsed = 0; cooldown = COOLDOWN;
        boss.getNavigation().stop(); boss.setDeltaMovement(Vec3.ZERO);
        boss.syncSentenceServed(boss.level().getGameTime());
        return true;
    }

    void beforeTick() {
        if(cooldown>0) cooldown--;
        if(origin==null) return;
        if(!boss.isAlive() || boss.isNoAi() || boss.isPassenger() || !boss.isNoGravity() || boss.isRoaring()
                || !boss.isThirdPhase() || boss.position().distanceToSqr(origin)>1e-8
                || !AlgebraCondemnedTerrain.loadedAndInside(boss,boss.getBoundingBox())) { cancel(); return; }
        elapsed++; boss.setDeltaMovement(Vec3.ZERO);
    }

    void afterTick() {
        if(origin==null || elapsed<WINDUP_TICKS) return;
        Vec3 center = boss.sentenceCenter();
        cancel(); // Clear state before native damage callbacks: never release twice or after a reload.
        if(!(boss.level() instanceof ServerLevel level) || !boss.isAlive()) return;
        boss.startSentenceRest();
        var nativeSource = boss.damageSources().explosion(boss,boss);
        DamageSource source = new DamageSource(nativeSource.typeHolder(),boss,boss,center) {
            @Override public boolean scalesWithDifficulty() { return false; }
        };
        for(Player player:level.getEntitiesOfClass(Player.class,AABB.ofSize(center,RADIUS*2,RADIUS*2,RADIUS*2).inflate(1e-6),
                p->p.isAlive() && !p.isCreative() && !p.isSpectator() && contains(center,p.getBoundingBox())))
            player.hurt(source,AlgebraCondemnedDamage.SENTENCE_SERVED);
        // Visual self-detonation only: no native terrain blast, self-damage, or secondary fire damage.
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER,center.x,center.y,center.z,1,0,0,0,0);
        level.sendParticles(ParticleTypes.FLAME,center.x,center.y,center.z,100,2,2,2,.15);
        AlgebraCondemnedAudio.Cue.SENTENCE_RELEASE.play(boss, center);
        level.gameEvent(GameEvent.EXPLODE,center,GameEvent.Context.of(boss));
    }

    void cancel() {
        if(origin==null && !boss.isChargingSentenceServed()) return;
        origin=null; elapsed=0; boss.syncSentenceServed(Long.MIN_VALUE); boss.setDeltaMovement(Vec3.ZERO);
    }

    void resetAfterLoad() { cancel(); cooldown = 0; }
}
