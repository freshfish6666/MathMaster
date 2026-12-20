package com.freshfish.mathmaster.entity;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/** Sparse blood-red motes, using common particle APIs only; no client classes on the server. */
final class AlgebraCondemnedPhaseEffects {
    private static final DustParticleOptions BLOOD = new DustParticleOptions(new Vector3f(.65F,.025F,.035F),.65F);
    // Approximate mask, shoulders, arms, lower body and decorative wings in the accepted four-block model.
    // Local X is lateral, local Z is forward; no changes to the texture, geometry or hitbox.
    private static final double[][] ANCHORS = {{0,3.55,.3},{-.7,2.8,0},{.7,2.8,0},
            {-.9,1.6,0},{.9,1.6,0},{0,.65,0},{-2,2.6,-.25},{2,2.6,-.25},{0,2.15,.4}};

    private AlgebraCondemnedPhaseEffects() {}

    static void tick(AlgebraCondemnedEntity boss) {
        if (boss.level().isClientSide && boss.isAlive() && boss.isChargingSentenceServed() && !boss.isInvisible()) {
            float heat=boss.sentenceProgress(0);
            int count=8+(int)(32*heat*heat);
            double heading=boss.yBodyRot*Mth.DEG_TO_RAD;
            for(int i=0;i<count;i++) {
                double[] anchor=ANCHORS[Math.floorMod(boss.tickCount+i,ANCHORS.length)];
                double x=anchor[0]+(boss.getRandom().nextDouble()-.5)*.6;
                double z=anchor[2]+(boss.getRandom().nextDouble()-.5)*.4;
                boss.level().addParticle(ParticleTypes.FLAME,
                        boss.getX()+Math.cos(heading)*x-Math.sin(heading)*z,
                        boss.getY()+anchor[1]+(boss.getRandom().nextDouble()-.5)*.5,
                        boss.getZ()+Math.sin(heading)*x+Math.cos(heading)*z,0,.025+.025*heat,0);
            }
        }
        if (boss.level().isClientSide && boss.isAlive() && boss.isThirdPhase()
                && !boss.isInvisible() && boss.tickCount % 4 == 0) {
            var chest = boss.fireballChest();
            boss.level().addParticle(ParticleTypes.SMALL_FLAME,
                    chest.x + (boss.getRandom().nextDouble()-.5)*.16,
                    chest.y + (boss.getRandom().nextDouble()-.5)*.25,
                    chest.z + (boss.getRandom().nextDouble()-.5)*.16, 0,.015,0);
        }
        if (!boss.level().isClientSide || !boss.isAlive() || !boss.isSecondPhase()
                || boss.isRoaring() || boss.isInvisible() || boss.tickCount % 5 != 0) return;
        double yaw = boss.yBodyRot * Mth.DEG_TO_RAD;
        double sin = Math.sin(yaw), cos = Math.cos(yaw);
        for (int i=0; i<2; i++) {
            double[] anchor = ANCHORS[Math.floorMod(boss.tickCount / 5 * 2 + boss.getId() + i, ANCHORS.length)];
            double lateral = anchor[0] + (boss.getRandom().nextDouble()-.5)*.3;
            double forward = anchor[2] + (boss.getRandom().nextDouble()-.5)*.3;
            boss.level().addParticle(BLOOD,
                    boss.getX()+cos*lateral-sin*forward,
                    boss.getY()+anchor[1]+(boss.getRandom().nextDouble()-.5)*.25,
                    boss.getZ()+sin*lateral+cos*forward, 0,.012,0);
        }
    }
}
