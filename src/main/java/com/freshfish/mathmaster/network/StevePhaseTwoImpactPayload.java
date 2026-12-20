package com.freshfish.mathmaster.network;

import com.freshfish.mathmaster.MathMaster;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public record StevePhaseTwoImpactPayload() implements CustomPacketPayload {
    public static final StevePhaseTwoImpactPayload INSTANCE = new StevePhaseTwoImpactPayload();
    public static final Type<StevePhaseTwoImpactPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "steve_phase_two_impact"));
    private static final StreamCodec<RegistryFriendlyByteBuf, StevePhaseTwoImpactPayload> CODEC = StreamCodec.unit(INSTANCE);

    private static Runnable onImpact = () -> {};

    public static void setClientHandler(Runnable handler) {
        onImpact = handler;
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(TYPE, CODEC, (payload, context) -> context.enqueueWork(onImpact));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
