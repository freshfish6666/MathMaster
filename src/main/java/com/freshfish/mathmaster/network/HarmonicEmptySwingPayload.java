package com.freshfish.mathmaster.network;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.event.HarmonicSwordAttack;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Requests an empty swing. Heading, charge, held sword and eligibility all come from the server. */
public enum HarmonicEmptySwingPayload implements CustomPacketPayload {
    INSTANCE;

    public static final Type<HarmonicEmptySwingPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "harmonic_empty_swing"));

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE, StreamCodec.unit(INSTANCE), (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) HarmonicSwordAttack.swingInAir(player);
        });
    }

    @Override public Type<HarmonicEmptySwingPayload> type() { return TYPE; }
}
