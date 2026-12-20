package com.freshfish.mathmaster.network;

import com.freshfish.mathmaster.MathMaster;
import java.util.function.IntConsumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = MathMaster.MODID)
public record FairyValleyPhasePayload(int phase) implements CustomPacketPayload {
    public static final Type<FairyValleyPhasePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "fairy_valley_phase"));
    private static final StreamCodec<RegistryFriendlyByteBuf, FairyValleyPhasePayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, FairyValleyPhasePayload::phase, FairyValleyPhasePayload::new);
    private static IntConsumer client = value -> {};

    public static void setClientHandler(IntConsumer handler) { client = handler; }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(TYPE, CODEC,
                (payload, context) -> context.enqueueWork(() -> client.accept(payload.phase)));
    }

    @Override public Type<FairyValleyPhasePayload> type() { return TYPE; }
}
