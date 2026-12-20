package com.freshfish.mathmaster.network;

import com.freshfish.mathmaster.MathMaster;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Plays the absorption effect for a player whose permanent qualification was just saved. */
public record FourPowerPayload() implements CustomPacketPayload {
    public static final Type<FourPowerPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "four_power_absorbed"));
    public static final FourPowerPayload INSTANCE = new FourPowerPayload();
    private static final StreamCodec<RegistryFriendlyByteBuf, FourPowerPayload> CODEC = StreamCodec.unit(INSTANCE);
    private static volatile Consumer<FourPowerPayload> handler = payload -> {};

    public static void setClientHandler(Consumer<FourPowerPayload> clientHandler) { handler = clientHandler; }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(TYPE, CODEC,
                (payload, context) -> context.enqueueWork(() -> handler.accept(payload)));
    }

    @Override public Type<FourPowerPayload> type() { return TYPE; }
}
