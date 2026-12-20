package com.freshfish.mathmaster.advancement;

import net.minecraft.server.level.ServerPlayer;

/** Only successful projectile launches count toward a single firing sequence. */
public final class PrimeVolley {
    private int launched;

    public void launched(ServerPlayer player, int prime) {
        if (++launched == 3) MathAdvancements.award(player, "geometry/three_primes");
        if (prime == 23) MathAdvancements.award(player, "geometry/mental_math");
    }
}
