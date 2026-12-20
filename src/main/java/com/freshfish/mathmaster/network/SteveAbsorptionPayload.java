package com.freshfish.mathmaster.network;

import com.freshfish.mathmaster.MathMaster;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public record SteveAbsorptionPayload() implements CustomPacketPayload {
    public static final SteveAbsorptionPayload INSTANCE = new SteveAbsorptionPayload();
    public static final Type<SteveAbsorptionPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "steve_absorption"));
    private static final StreamCodec<RegistryFriendlyByteBuf, SteveAbsorptionPayload> CODEC = StreamCodec.unit(INSTANCE);
    private static volatile Runnable clientHandler = () -> {};

    public static void setClientHandler(Runnable handler) {
        clientHandler = handler;
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(TYPE, CODEC,
                (payload, context) -> context.enqueueWork(clientHandler));
    }

    @Override public Type<SteveAbsorptionPayload> type() { return TYPE; }
}
