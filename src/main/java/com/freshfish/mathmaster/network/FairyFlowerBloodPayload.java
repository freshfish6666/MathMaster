package com.freshfish.mathmaster.network;

import com.freshfish.mathmaster.MathMaster;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public record FairyFlowerBloodPayload() implements CustomPacketPayload {
    public static final FairyFlowerBloodPayload INSTANCE = new FairyFlowerBloodPayload();
    public static final Type<FairyFlowerBloodPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "fairy_flower_blood"));
    private static volatile Runnable clientHandler = () -> {};

    public static void setClientHandler(Runnable handler) { clientHandler = handler; }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(TYPE, StreamCodec.<RegistryFriendlyByteBuf, FairyFlowerBloodPayload>unit(INSTANCE),
                (payload, context) -> context.enqueueWork(clientHandler));
    }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
