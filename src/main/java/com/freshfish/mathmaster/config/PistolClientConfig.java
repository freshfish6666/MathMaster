package com.freshfish.mathmaster.config;
import net.neoforged.neoforge.common.ModConfigSpec;
/** Visual camera impulse only; never changes aim or projectile direction. */
public final class PistolClientConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue CAMERA_KICK;
    static {
        var b=new ModConfigSpec.Builder();
        CAMERA_KICK=b.comment("Enable the prime pistol's small visual camera kick.").define("prime_pistol_camera_kick",true);
        SPEC=b.build();
    }
    private PistolClientConfig() {}
}
