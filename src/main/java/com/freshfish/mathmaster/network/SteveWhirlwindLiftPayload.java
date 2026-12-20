package com.freshfish.mathmaster.network;

import com.freshfish.mathmaster.MathMaster;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public record SteveWhirlwindLiftPayload(float driftX, float upwardSpeed, float driftZ) implements CustomPacketPayload {
    public static final float MAX_UPWARD_SPEED = .27F;
    public static final float MAX_DRIFT_PER_TICK = .16F;
    public static final Type<SteveWhirlwindLiftPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "steve_whirlwind_carry"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SteveWhirlwindLiftPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.FLOAT, SteveWhirlwindLiftPayload::driftX,
                    ByteBufCodecs.FLOAT, SteveWhirlwindLiftPayload::upwardSpeed,
                    ByteBufCodecs.FLOAT, SteveWhirlwindLiftPayload::driftZ,
                    SteveWhirlwindLiftPayload::new);

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(TYPE, CODEC, (payload, context) -> payload.apply(context.player()));
    }

    public void apply(Player player) {
        if (!player.isAlive() || player.isPassenger() || player.getAbilities().flying || player.isFallFlying()
                || !Float.isFinite(driftX) || !Float.isFinite(upwardSpeed) || !Float.isFinite(driftZ)) {
            return;
        }
        double x = Mth.clamp(driftX, -MAX_DRIFT_PER_TICK, MAX_DRIFT_PER_TICK);
        double z = Mth.clamp(driftZ, -MAX_DRIFT_PER_TICK, MAX_DRIFT_PER_TICK);
        if (x != 0 || z != 0) {
            // One collision-checked displacement. Sneaking or walking still uses the player's own velocity.
            player.move(MoverType.SELF, new Vec3(x, player.onGround() ? -1.0E-5 : 0, z));
        }
        Vec3 motion = player.getDeltaMovement();
        float speed = Mth.clamp(upwardSpeed, 0, MAX_UPWARD_SPEED);
        if (speed > 0 && speed > motion.y) {
            player.setDeltaMovement(motion.x, speed, motion.z);
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
