package com.freshfish.mathmaster.entity;

import net.minecraft.world.Difficulty;

/** Base damage before native mitigation; identical in all phases. */
public final class AlgebraCondemnedDamage {
    public static final float CONTACT = 10F, CHARGE = 18F;
    public static final float CHARGE_HARD = 30F;
    public static final float FIREBALL_DIRECT = 16F, FIREBALL_EXPLOSION = 24F;
    public static final float ORBIT_FIREBALL = 15F, SENTENCE_SERVED = 32F;

    private AlgebraCondemnedDamage() {}

    public static float charge(Difficulty difficulty) {
        return difficulty == Difficulty.HARD ? CHARGE_HARD : CHARGE;
    }
}
