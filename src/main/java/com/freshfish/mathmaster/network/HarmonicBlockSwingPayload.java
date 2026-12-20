package com.freshfish.mathmaster.network;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.event.HarmonicSwordAttack;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** A block tap can fire regardless of what the current server-side crosshair intersects. */
public enum HarmonicBlockSwingPayload implements CustomPacketPayload {
    INSTANCE;

    public static final Type<HarmonicBlockSwingPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "harmonic_block_swing"));

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE, StreamCodec.unit(INSTANCE), (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) HarmonicSwordAttack.swingAtBlock(player);
        });
    }

    @Override public Type<HarmonicBlockSwingPayload> type() { return TYPE; }
}
